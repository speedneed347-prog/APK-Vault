package com.example.feature

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.DeviceAuthCapability
import com.example.domain.model.ActiveLaunchSession
import com.example.domain.model.AppCategory
import com.example.domain.model.DisplayMode
import com.example.domain.model.ExecutionMode
import com.example.domain.model.HistoryEventType
import com.example.domain.model.HistoryRecord
import com.example.domain.model.ImportCandidate
import com.example.domain.model.InstallStatus
import com.example.domain.model.LibraryFilter
import com.example.domain.model.SortOption
import com.example.domain.model.StorageReport
import com.example.domain.model.VaultApk
import com.example.domain.model.VaultSettings
import com.example.domain.model.VirtualProfile
import com.example.feature.installation.InstallEvent
import com.example.feature.installation.InstallEventBus
import com.example.ui.theme.ThemeMode
import com.example.virtualization.api.CompatibilityReport
import com.example.virtualization.api.DeviceVirtualizationReport
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class LibraryQueryState(
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.RECENT_IMPORT,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val category: AppCategory = AppCategory.ALL,
    val isGridView: Boolean = true,
)

data class VaultUiStats(
    val totalApks: Int = 0,
    val installedCount: Int = 0,
    val updatesCount: Int = 0,
    val virtualWorkspaceCount: Int = 0,
    val conflictCount: Int = 0,
)

class VaultViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    val packageController = container.packageController
    val securityAuth = container.securityAuth

    val settings: StateFlow<VaultSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, VaultSettings())

    val apks: StateFlow<List<VaultApk>> = repo.apks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryRecord>> = repo.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHistory: StateFlow<List<HistoryRecord>> = repo.recentHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val virtualProfiles: StateFlow<List<VirtualProfile>> = repo.virtualProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installEvent: StateFlow<InstallEvent> = InstallEventBus.latestEvent

    private val _libraryQuery = MutableStateFlow(LibraryQueryState())
    val libraryQuery: StateFlow<LibraryQueryState> = _libraryQuery.asStateFlow()

    val filteredApks: StateFlow<List<VaultApk>> = combine(apks, _libraryQuery) { list, q ->
        val searched = if (q.searchQuery.isBlank()) list else {
            val needle = q.searchQuery.trim().lowercase()
            list.filter {
                it.appName.lowercase().contains(needle) ||
                    it.packageName.lowercase().contains(needle) ||
                    it.versionName.lowercase().contains(needle)
            }
        }
        val categorized = if (q.category == AppCategory.ALL) searched else searched.filter { it.category == q.category }
        val filtered = when (q.filter) {
            LibraryFilter.ALL -> categorized
            LibraryFilter.INSTALLED -> categorized.filter {
                it.installedStatus == InstallStatus.INSTALLED ||
                    it.installedStatus == InstallStatus.UPDATE_AVAILABLE ||
                    it.installedStatus == InstallStatus.DOWNGRADE
            }
            LibraryFilter.NOT_INSTALLED -> categorized.filter { it.installedStatus == InstallStatus.NOT_INSTALLED }
            LibraryFilter.UPDATES -> categorized.filter { it.installedStatus == InstallStatus.UPDATE_AVAILABLE }
            LibraryFilter.SPLIT -> categorized.filter { it.isSplitBundle }
            LibraryFilter.CONFLICTS -> categorized.filter {
                it.installedStatus == InstallStatus.SIGNATURE_MISMATCH ||
                    it.installedStatus == InstallStatus.CORRUPTED ||
                    !it.integrityValid
            }
        }
        when (q.sortOption) {
            SortOption.RECENT_IMPORT -> filtered.sortedByDescending { it.importedAt }
            SortOption.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
            SortOption.NAME_DESC -> filtered.sortedByDescending { it.appName.lowercase() }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.fileSizeBytes }
            SortOption.RECENT_OPEN -> filtered.sortedByDescending { it.lastOpenedAt ?: 0L }
            SortOption.INSTALL_STATUS -> filtered.sortedBy { it.installedStatus.ordinal }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<VaultUiStats> = combine(apks, virtualProfiles) { list, profiles ->
        VaultUiStats(
            totalApks = list.size,
            installedCount = list.count {
                it.installedStatus == InstallStatus.INSTALLED ||
                    it.installedStatus == InstallStatus.UPDATE_AVAILABLE ||
                    it.installedStatus == InstallStatus.DOWNGRADE
            },
            updatesCount = list.count { it.installedStatus == InstallStatus.UPDATE_AVAILABLE },
            virtualWorkspaceCount = profiles.size,
            conflictCount = list.count {
                it.installedStatus == InstallStatus.SIGNATURE_MISMATCH ||
                    it.installedStatus == InstallStatus.CORRUPTED ||
                    !it.integrityValid
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VaultUiStats())

    private val _storageReport = MutableStateFlow<StorageReport?>(null)
    val storageReport: StateFlow<StorageReport?> = _storageReport.asStateFlow()

    private val _importCandidates = MutableStateFlow<List<ImportCandidate>>(emptyList())
    val importCandidates: StateFlow<List<ImportCandidate>> = _importCandidates.asStateFlow()

    private val _isInspecting = MutableStateFlow(false)
    val isInspecting: StateFlow<Boolean> = _isInspecting.asStateFlow()

    private val _isVerifying = MutableStateFlow(false)
    val isVerifying: StateFlow<Boolean> = _isVerifying.asStateFlow()

    private val _deviceReport = MutableStateFlow<DeviceVirtualizationReport>(
        container.virtualizationEngine.compatibilityManager.generateDeviceReport()
    )
    val deviceReport: StateFlow<DeviceVirtualizationReport> = _deviceReport.asStateFlow()

    private val _activeSessions = MutableStateFlow<List<ActiveLaunchSession>>(emptyList())
    val activeSessions: StateFlow<List<ActiveLaunchSession>> = _activeSessions.asStateFlow()

    private val _askModeTargetApk = MutableStateFlow<VaultApk?>(null)
    val askModeTargetApk: StateFlow<VaultApk?> = _askModeTargetApk.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private var lockEvaluated = false

    init {
        refreshInstalledStates()
        refreshStorage()
        observeInstallEvents()
        viewModelScope.launch {
            settings.collect { current ->
                if (!lockEvaluated) {
                    lockEvaluated = true
                    if (current.biometricLockEnabled && securityAuth.checkCapability().canAuthenticate) {
                        _isUnlocked.value = false
                    }
                }
            }
        }
    }

    private fun observeInstallEvents() {
        viewModelScope.launch {
            InstallEventBus.events.collect { event ->
                when (event) {
                    is InstallEvent.Success -> {
                        refreshInstalledStates()
                        repo.logEvent(
                            apkId = null,
                            packageName = event.packageName,
                            appName = apks.value.firstOrNull { it.packageName == event.packageName }?.appName ?: event.packageName,
                            versionName = apks.value.firstOrNull { it.packageName == event.packageName }?.versionName ?: "",
                            eventType = if (event.isUninstall) HistoryEventType.UNINSTALLED else HistoryEventType.INSTALLED,
                            message = event.message,
                        )
                        _messages.tryEmit(event.message)
                    }
                    is InstallEvent.Failure -> {
                        repo.logEvent(
                            apkId = null,
                            packageName = event.packageName,
                            appName = apks.value.firstOrNull { it.packageName == event.packageName }?.appName ?: event.packageName,
                            versionName = "",
                            eventType = HistoryEventType.ERROR,
                            message = event.message,
                            errorCode = event.statusCode.toString(),
                        )
                    }
                    else -> Unit
                }
            }
        }
    }

    fun observeApk(id: Long): StateFlow<VaultApk?> =
        repo.observeApkById(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun observeHistoryFor(packageName: String): StateFlow<List<HistoryRecord>> =
        repo.observeHistoryForPackage(packageName).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun assessApkCompatibility(apk: VaultApk): CompatibilityReport =
        container.virtualizationEngine.compatibilityManager.assessApk(apk)

    fun checkAuthCapability(): DeviceAuthCapability = securityAuth.checkCapability()

    fun setUnlocked(unlocked: Boolean) {
        _isUnlocked.value = unlocked
    }

    fun refreshInstalledStates() {
        viewModelScope.launch {
            repo.refreshAllInstalledStates()
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            _storageReport.value = repo.computeStorageReport()
        }
    }

    fun refreshDiagnostics() {
        _deviceReport.value = container.virtualizationEngine.compatibilityManager.generateDeviceReport()
    }

    // Query updates
    fun updateSearch(query: String) { _libraryQuery.value = _libraryQuery.value.copy(searchQuery = query) }
    fun updateSort(option: SortOption) { _libraryQuery.value = _libraryQuery.value.copy(sortOption = option) }
    fun updateFilter(filter: LibraryFilter) { _libraryQuery.value = _libraryQuery.value.copy(filter = filter) }
    fun updateCategory(category: AppCategory) { _libraryQuery.value = _libraryQuery.value.copy(category = category) }
    fun toggleGridView() { _libraryQuery.value = _libraryQuery.value.copy(isGridView = !_libraryQuery.value.isGridView) }

    // Import workflow
    fun inspectPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isInspecting.value = true
            val results = repo.inspectCandidateUris(uris)
            _importCandidates.value = results + _importCandidates.value
            _isInspecting.value = false
        }
    }

    fun commitCandidate(candidate: ImportCandidate, onSuccess: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            repo.commitImportCandidate(candidate)
                .onSuccess { imported ->
                    _importCandidates.value = _importCandidates.value.filterNot {
                        it.sha256Hash == candidate.sha256Hash && it.uriString == candidate.uriString
                    }
                    refreshStorage()
                    _messages.tryEmit("Imported ${imported.appName} v${imported.versionName} into Vault.")
                    onSuccess?.invoke(imported.id)
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Import failed.")
                }
        }
    }

    fun commitAllValidCandidates() {
        viewModelScope.launch {
            val valid = _importCandidates.value.filter { it.isValid && !it.isDuplicate }
            var added = 0
            valid.forEach { candidate ->
                if (repo.commitImportCandidate(candidate).isSuccess) {
                    added++
                }
            }
            _importCandidates.value = _importCandidates.value.filterNot { c ->
                valid.any { it.sha256Hash == c.sha256Hash && it.uriString == c.uriString }
            }
            refreshStorage()
            _messages.tryEmit("Imported $added package(s) into Vault.")
        }
    }

    fun dismissCandidate(candidate: ImportCandidate) {
        runCatching { File(candidate.tempFilePath).delete() }
        candidate.splitTempPaths.forEach { runCatching { File(it).delete() } }
        _importCandidates.value = _importCandidates.value.filterNot {
            it.uriString == candidate.uriString && it.tempFilePath == candidate.tempFilePath
        }
    }

    fun clearImportCandidates() {
        _importCandidates.value.forEach { c ->
            runCatching { File(c.tempFilePath).delete() }
            c.splitTempPaths.forEach { runCatching { File(it).delete() } }
        }
        _importCandidates.value = emptyList()
    }

    // Native install & launch
    fun startInstall(apk: VaultApk) {
        viewModelScope.launch {
            if (settings.value.verifySha256OnInstall) {
                InstallEventBus.emit(InstallEvent.Preparing(apk.packageName, "Verifying SHA-256 integrity…"))
                val valid = repo.verifyApkIntegrity(apk.id).getOrDefault(false)
                if (!valid) {
                    InstallEventBus.emit(
                        InstallEvent.Failure(
                            packageName = apk.packageName,
                            statusCode = -99,
                            message = "SHA-256 integrity verification failed before install.",
                            recoveryHint = "Delete this corrupted record and re-import the original APK.",
                        )
                    )
                    return@launch
                }
            }
            val baseFile = File(apk.storedFilePath)
            val splitFiles = apk.splitFilePaths.map { File(it) }
            packageController.installApkSession(apk.packageName, baseFile, splitFiles)
        }
    }

    fun resetInstallEvent() {
        InstallEventBus.reset()
    }

    fun uninstallApk(apk: VaultApk) {
        packageController.uninstallPackage(apk.packageName)
            .onFailure { _messages.tryEmit(it.message ?: "Unable to launch Android uninstall.") }
    }

    fun requestLaunchApp(apk: VaultApk) {
        val effectiveMode = apk.displayModeOverride ?: settings.value.defaultDisplayMode
        if (effectiveMode == DisplayMode.ASK_EVERY_TIME) {
            _askModeTargetApk.value = apk
        } else {
            executeLaunch(apk, effectiveMode)
        }
    }

    fun confirmAskModeLaunch(mode: DisplayMode) {
        val target = _askModeTargetApk.value ?: return
        _askModeTargetApk.value = null
        executeLaunch(target, mode)
    }

    fun dismissAskModeDialog() {
        _askModeTargetApk.value = null
    }

    fun executeLaunch(apk: VaultApk, mode: DisplayMode) {
        packageController.launchInstalledApp(apk.packageName, mode)
            .onSuccess { note ->
                viewModelScope.launch { repo.markLaunched(apk, note) }
                _activeSessions.value = listOf(
                    ActiveLaunchSession(
                        packageName = apk.packageName,
                        appName = apk.appName,
                        launchMode = mode,
                        launchedAt = System.currentTimeMillis(),
                        notes = note,
                    )
                ) + _activeSessions.value.filterNot { it.packageName == apk.packageName }.take(14)
                _messages.tryEmit(note)
            }
            .onFailure { err ->
                _messages.tryEmit(err.message ?: "Failed to launch ${apk.appName}.")
            }
    }

    fun openSystemAppInfo(packageName: String) {
        packageController.openSystemAppDetails(packageName)
            .onFailure { _messages.tryEmit("Unable to open system App Info.") }
    }

    fun getUnknownSourcesIntent(): Intent = packageController.buildUnknownSourcesSettingsIntent()

    fun supportsFreeformWindows(): Boolean = packageController.supportsFreeformWindowing()

    fun canRequestPackageInstalls(): Boolean = packageController.canRequestPackageInstalls()

    // Management
    fun deleteApk(apk: VaultApk, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            repo.deleteApk(apk)
                .onSuccess {
                    refreshStorage()
                    _messages.tryEmit("Removed ${apk.appName} from Vault.")
                    onDone?.invoke()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to remove APK.") }
        }
    }

    fun exportApk(apk: VaultApk, uri: Uri) {
        viewModelScope.launch {
            repo.exportApkToUri(apk, uri)
                .onSuccess { _messages.tryEmit("Exported ${apk.appName} APK successfully.") }
                .onFailure { _messages.tryEmit(it.message ?: "Export failed.") }
        }
    }

    fun exportMetadataBackup(uri: Uri) {
        viewModelScope.launch {
            repo.exportMetadataBackup(uri)
                .onSuccess { _messages.tryEmit("Exported Vault metadata backup JSON.") }
                .onFailure { _messages.tryEmit(it.message ?: "Backup export failed.") }
        }
    }

    fun verifySingle(id: Long) {
        viewModelScope.launch {
            _isVerifying.value = true
            repo.verifyApkIntegrity(id)
                .onSuccess { ok ->
                    _messages.tryEmit(if (ok) "SHA-256 integrity verified." else "Integrity check FAILED!")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Verification error.") }
            _isVerifying.value = false
        }
    }

    fun verifyAll() {
        viewModelScope.launch {
            _isVerifying.value = true
            val (passed, failed) = repo.verifyAllIntegrity()
            _isVerifying.value = false
            _messages.tryEmit("Integrity scan complete: $passed passed, $failed failed.")
        }
    }

    fun clearIconCache() {
        viewModelScope.launch {
            val freed = repo.clearIconCache()
            refreshStorage()
            _messages.tryEmit("Cleared icon cache (${com.example.core.Formatters.formatBytes(freed)} freed).")
        }
    }

    fun cleanOrphans() {
        viewModelScope.launch {
            val count = repo.cleanOrphanFiles()
            refreshStorage()
            _messages.tryEmit("Cleaned $count orphan folder(s) and staging temp files.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _messages.tryEmit("Cleared installation history.")
        }
    }

    fun setAppDisplayMode(id: Long, mode: DisplayMode?) {
        viewModelScope.launch { repo.setDisplayModeOverride(id, mode) }
    }

    fun setAppExecutionMode(id: Long, mode: ExecutionMode) {
        viewModelScope.launch { repo.setExecutionMode(id, mode) }
    }

    fun setAppCategory(id: Long, category: AppCategory) {
        viewModelScope.launch { repo.setCategory(id, category) }
    }

    // Virtual workspaces (honestly metadata-only)
    fun createVirtualWorkspace(apk: VaultApk) {
        viewModelScope.launch {
            repo.createVirtualWorkspace(apk)
                .onSuccess {
                    refreshStorage()
                    _messages.tryEmit("Staged isolated metadata workspace for ${apk.appName} (Safe Mode).")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to create workspace.") }
        }
    }

    fun clearVirtualCache(packageName: String) {
        viewModelScope.launch {
            repo.clearVirtualCache(packageName)
                .onSuccess {
                    refreshStorage()
                    _messages.tryEmit("Cleared workspace cache.")
                }
        }
    }

    fun resetVirtualWorkspace(packageName: String) {
        viewModelScope.launch {
            repo.resetVirtualWorkspace(packageName)
                .onSuccess {
                    refreshStorage()
                    _messages.tryEmit("Reset virtual workspace directories for $packageName.")
                }
        }
    }

    fun removeVirtualWorkspace(packageName: String) {
        viewModelScope.launch {
            repo.removeVirtualWorkspace(packageName)
                .onSuccess {
                    refreshStorage()
                    _messages.tryEmit("Removed virtual workspace.")
                }
        }
    }

    fun clearSessionList() {
        _activeSessions.value = emptyList()
    }

    fun getActiveInstallerSessionsCount(): Int = packageController.getActiveInstallerSessions().size

    // Settings mutations
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { repo.preferences.setThemeMode(mode) } }
    fun setDefaultExecutionMode(mode: ExecutionMode) { viewModelScope.launch { repo.preferences.setDefaultExecutionMode(mode) } }
    fun setDefaultDisplayMode(mode: DisplayMode) { viewModelScope.launch { repo.preferences.setDefaultDisplayMode(mode) } }
    fun setConfirmBeforeInstall(enabled: Boolean) { viewModelScope.launch { repo.preferences.setConfirmBeforeInstall(enabled) } }
    fun setVerifySha256OnInstall(enabled: Boolean) { viewModelScope.launch { repo.preferences.setVerifySha256OnInstall(enabled) } }
    fun setStrictSignatureCheck(enabled: Boolean) { viewModelScope.launch { repo.preferences.setStrictSignatureCheck(enabled) } }
    fun setAutoBackupMetadata(enabled: Boolean) { viewModelScope.launch { repo.preferences.setAutoBackupMetadata(enabled) } }
    fun setNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { repo.preferences.setNotificationsEnabled(enabled) } }
    fun setBiometricLockEnabled(enabled: Boolean) { viewModelScope.launch { repo.preferences.setBiometricLockEnabled(enabled) } }
    fun setShowCompatWarnings(enabled: Boolean) { viewModelScope.launch { repo.preferences.setShowCompatWarnings(enabled) } }
    fun completeOnboarding() { viewModelScope.launch { repo.preferences.setOnboardingCompleted(true) } }

    fun postMessage(msg: String) { _messages.tryEmit(msg) }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(container) as T
        }
    }
}
