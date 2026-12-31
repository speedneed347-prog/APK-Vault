package com.example.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import com.example.core.ApkInspector
import com.example.core.Formatters
import com.example.data.local.ApkVaultDatabase
import com.example.data.local.InstallHistoryEntity
import com.example.data.local.VaultApkEntity
import com.example.data.local.VaultPreferences
import com.example.domain.model.AppCategory
import com.example.domain.model.DisplayMode
import com.example.domain.model.ExecutionMode
import com.example.domain.model.HistoryEventType
import com.example.domain.model.HistoryRecord
import com.example.domain.model.ImportCandidate
import com.example.domain.model.InstallStatus
import com.example.domain.model.SignatureStatus
import com.example.domain.model.StorageReport
import com.example.domain.model.VaultApk
import com.example.domain.model.VaultSettings
import com.example.domain.model.VirtualProfile
import com.example.virtualization.runtime.FeasibilityVirtualizationEngine
import com.example.virtualization.runtime.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val LIST_SEPARATOR = "\u001F"

class VaultRepository(
    private val context: Context,
    private val db: ApkVaultDatabase,
    val preferences: VaultPreferences,
    val inspector: ApkInspector,
    val virtualizationEngine: FeasibilityVirtualizationEngine,
) {
    private val apkDao = db.vaultApkDao()
    private val historyDao = db.installHistoryDao()
    private val profileDao = db.virtualProfileDao()

    private val vaultApksDir: File
        get() = File(context.filesDir, "vault_apks").apply { mkdirs() }

    private val iconsDir: File
        get() = File(context.filesDir, "vault_icons").apply { mkdirs() }

    val apks: Flow<List<VaultApk>> = apkDao.observeAll().map { list -> list.map { it.toDomain() } }
    val history: Flow<List<HistoryRecord>> = historyDao.observeAll().map { list -> list.map { it.toDomain() } }
    val recentHistory: Flow<List<HistoryRecord>> = historyDao.observeRecent(8).map { list -> list.map { it.toDomain() } }
    val virtualProfiles: Flow<List<VirtualProfile>> = profileDao.observeAll().map { list -> list.map { it.toDomain() } }
    val settings: Flow<VaultSettings> = preferences.settings

    fun observeApkById(id: Long): Flow<VaultApk?> = apkDao.observeById(id).map { it?.toDomain() }
    fun observeHistoryForPackage(packageName: String): Flow<List<HistoryRecord>> =
        historyDao.observeForPackage(packageName).map { list -> list.map { it.toDomain() } }

    suspend fun getApkById(id: Long): VaultApk? = apkDao.getById(id)?.toDomain()

    suspend fun inspectCandidateUris(uris: List<Uri>): List<ImportCandidate> = withContext(Dispatchers.IO) {
        uris.map { uri ->
            val candidate = inspector.inspectUri(uri)
            if (!candidate.isValid) return@map candidate

            val existingByHash = apkDao.getBySha256(candidate.sha256Hash)
            val existingByPkg = apkDao.getByPackageName(candidate.packageName)
            val installedCert = inspector.getInstalledCertSha256(candidate.packageName)
            val highestStored = existingByPkg.firstOrNull()

            val sigConflict = (installedCert != null &&
                candidate.signatureInfo?.sha256Fingerprint?.isNotBlank() == true &&
                !installedCert.equals(candidate.signatureInfo.sha256Fingerprint, ignoreCase = true)) ||
                (highestStored != null &&
                    highestStored.signatureSha256.isNotBlank() &&
                    candidate.signatureInfo?.sha256Fingerprint?.isNotBlank() == true &&
                    !highestStored.signatureSha256.equals(candidate.signatureInfo.sha256Fingerprint, ignoreCase = true))

            val versionConflict = highestStored != null && existingByHash == null &&
                highestStored.versionCode != candidate.versionCode

            candidate.copy(
                isDuplicate = existingByHash != null,
                existingApkId = existingByHash?.id,
                existingVersionCode = highestStored?.versionCode,
                hasVersionConflict = versionConflict,
                hasSignatureConflict = sigConflict,
            )
        }
    }

    suspend fun commitImportCandidate(candidate: ImportCandidate): Result<VaultApk> = withContext(Dispatchers.IO) {
        runCatching {
            require(candidate.isValid) { candidate.errorMessage ?: "Invalid APK candidate." }
            val existing = apkDao.getBySha256(candidate.sha256Hash)
            if (existing != null) {
                throw IllegalStateException("Duplicate APK already stored in Vault (${existing.appName} v${existing.versionName}).")
            }

            val srcBase = File(candidate.tempFilePath)
            require(srcBase.exists()) { "Staged APK file no longer exists. Please select the file again." }

            val targetDir = File(vaultApksDir, candidate.sha256Hash.take(16)).apply { mkdirs() }
            val destBase = File(targetDir, "base.apk")
            srcBase.copyTo(destBase, overwrite = true)
            srcBase.delete()

            val destSplits = candidate.splitTempPaths.mapIndexedNotNull { index, splitPath ->
                val src = File(splitPath)
                if (!src.exists()) return@mapIndexedNotNull null
                val dest = File(targetDir, "split_$index.apk")
                src.copyTo(dest, overwrite = true)
                src.delete()
                dest.absolutePath
            }

            val sig = candidate.signatureInfo
            val category = inspector.guessCategory(candidate.appName, candidate.packageName)
            val now = System.currentTimeMillis()
            val entity = VaultApkEntity(
                packageName = candidate.packageName,
                appName = candidate.appName,
                versionName = candidate.versionName,
                versionCode = candidate.versionCode,
                minSdk = candidate.minSdk,
                targetSdk = candidate.targetSdk,
                fileSizeBytes = candidate.fileSizeBytes,
                sha256Hash = candidate.sha256Hash,
                storedFilePath = destBase.absolutePath,
                splitFilePathsRaw = destSplits.joinToString(LIST_SEPARATOR),
                isSplitBundle = destSplits.isNotEmpty(),
                iconPath = candidate.iconPath,
                abisRaw = candidate.abis.joinToString(LIST_SEPARATOR),
                permissionsRaw = candidate.permissions.joinToString(LIST_SEPARATOR),
                signatureSha256 = sig?.sha256Fingerprint ?: "",
                signatureSubject = sig?.subjectDn ?: "Unknown",
                signatureIssuer = sig?.issuerDn ?: "Unknown",
                signatureScheme = sig?.signatureScheme ?: "Unknown",
                signatureValidUntil = sig?.validUntilMillis ?: 0L,
                isDebugSigned = sig?.isDebugSigned ?: false,
                signatureStatus = (sig?.status ?: SignatureStatus.UNREADABLE).name,
                category = category.name,
                executionMode = ExecutionMode.NATIVE.name,
                importedAt = now,
                lastVerifiedAt = now,
                integrityValid = true,
                originalFileName = candidate.originalFileName,
                compatibilityNotes = candidate.warningMessage ?: "",
            )

            val newId = apkDao.insert(entity)
            logEvent(
                apkId = newId,
                packageName = candidate.packageName,
                appName = candidate.appName,
                versionName = candidate.versionName,
                eventType = HistoryEventType.IMPORTED,
                message = "Imported ${if (destSplits.isNotEmpty()) "split bundle (${destSplits.size + 1} APKs)" else "single APK"} • SHA-256 ${Formatters.formatShortHash(candidate.sha256Hash)}.",
            )
            refreshInstalledStateForId(newId)
            apkDao.getById(newId)!!.toDomain()
        }
    }

    suspend fun refreshAllInstalledStates() = withContext(Dispatchers.IO) {
        apkDao.getAll().forEach { refreshInstalledState(it) }
    }

    suspend fun refreshInstalledStateForId(id: Long) = withContext(Dispatchers.IO) {
        apkDao.getById(id)?.let { refreshInstalledState(it) }
    }

    private suspend fun refreshInstalledState(entity: VaultApkEntity) {
        val pm = context.packageManager
        val installedInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(entity.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(entity.packageName, 0)
            }
        }.getOrNull()

        if (installedInfo == null) {
            apkDao.updateInstalledState(entity.id, InstallStatus.NOT_INSTALLED.name, null, null, null)
            return
        }

        val installedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            installedInfo.versionCode.toLong()
        }
        val installedCert = inspector.getInstalledCertSha256(entity.packageName)

        val status = when {
            !entity.integrityValid -> InstallStatus.CORRUPTED
            installedCert != null && entity.signatureSha256.isNotBlank() &&
                !installedCert.equals(entity.signatureSha256, ignoreCase = true) -> InstallStatus.SIGNATURE_MISMATCH
            entity.versionCode > installedVersionCode -> InstallStatus.UPDATE_AVAILABLE
            entity.versionCode < installedVersionCode -> InstallStatus.DOWNGRADE
            else -> InstallStatus.INSTALLED
        }

        apkDao.updateInstalledState(
            id = entity.id,
            status = status.name,
            installedVersionName = installedInfo.versionName,
            installedVersionCode = installedVersionCode,
            installedCert = installedCert,
        )
    }

    suspend fun verifyApkIntegrity(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = apkDao.getById(id) ?: error("APK record not found.")
            val file = File(entity.storedFilePath)
            val valid = if (!file.exists()) {
                false
            } else if (entity.isSplitBundle) {
                // Split bundle hashes originally target the archive file; verify base + splits exist and parse cleanly
                val baseOk = inspector.inspectZipStructure(file).let { it.isValidZip && it.hasManifest }
                val splitsOk = entity.splitFilePathsRaw
                    .split(LIST_SEPARATOR)
                    .filter { it.isNotBlank() }
                    .all { File(it).exists() }
                baseOk && splitsOk
            } else {
                val computed = inspector.computeSha256(file)
                computed.equals(entity.sha256Hash, ignoreCase = true)
            }
            apkDao.updateIntegrity(id, valid, System.currentTimeMillis())
            refreshInstalledStateForId(id)
            logEvent(
                apkId = id,
                packageName = entity.packageName,
                appName = entity.appName,
                versionName = entity.versionName,
                eventType = if (valid) HistoryEventType.VERIFIED else HistoryEventType.ERROR,
                message = if (valid) "Integrity check passed." else "Integrity check FAILED: file missing or hash mismatch.",
            )
            valid
        }
    }

    suspend fun verifyAllIntegrity(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val all = apkDao.getAll()
        var passed = 0
        var failed = 0
        all.forEach { entity ->
            val ok = verifyApkIntegrity(entity.id).getOrDefault(false)
            if (ok) passed++ else failed++
        }
        passed to failed
    }

    suspend fun exportApkToUri(apk: VaultApk, destinationUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(apk.storedFilePath)
            require(source.exists()) { "Source APK file not found in Vault storage." }
            val output = context.contentResolver.openOutputStream(destinationUri)
                ?: error("Unable to open destination file for writing.")
            output.use { out ->
                FileInputStream(source).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            logEvent(
                apkId = apk.id,
                packageName = apk.packageName,
                appName = apk.appName,
                versionName = apk.versionName,
                eventType = HistoryEventType.EXPORTED,
                message = "Exported original APK (${Formatters.formatBytes(source.length())}).",
            )
        }
    }

    suspend fun deleteApk(apk: VaultApk): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val baseFile = File(apk.storedFilePath)
            val parent = baseFile.parentFile
            if (parent != null && parent.canonicalPath.startsWith(vaultApksDir.canonicalPath)) {
                parent.deleteRecursively()
            } else {
                baseFile.delete()
            }
            apk.splitFilePaths.forEach { File(it).delete() }
            apk.iconPath?.let { File(it).delete() }
            apkDao.deleteById(apk.id)
            logEvent(
                apkId = null,
                packageName = apk.packageName,
                appName = apk.appName,
                versionName = apk.versionName,
                eventType = HistoryEventType.DELETED,
                message = "Removed APK from Vault storage (${Formatters.formatBytes(apk.fileSizeBytes)} freed).",
            )
        }
    }

    suspend fun markLaunched(apk: VaultApk, note: String) {
        apkDao.updateLastOpened(apk.id, System.currentTimeMillis())
        logEvent(
            apkId = apk.id,
            packageName = apk.packageName,
            appName = apk.appName,
            versionName = apk.versionName,
            eventType = HistoryEventType.LAUNCHED,
            message = note,
        )
    }

    suspend fun setDisplayModeOverride(id: Long, mode: DisplayMode?) {
        apkDao.updateDisplayModeOverride(id, mode?.name)
    }

    suspend fun setExecutionMode(id: Long, mode: ExecutionMode) {
        apkDao.updateExecutionMode(id, mode.name)
    }

    suspend fun setCategory(id: Long, category: AppCategory) {
        apkDao.updateCategory(id, category.name)
    }

    suspend fun logEvent(
        apkId: Long?,
        packageName: String,
        appName: String,
        versionName: String,
        eventType: HistoryEventType,
        message: String,
        errorCode: String? = null,
    ) {
        historyDao.insert(
            InstallHistoryEntity(
                apkId = apkId,
                packageName = packageName,
                appName = appName,
                versionName = versionName,
                eventType = eventType.name,
                message = message,
                errorCode = errorCode,
                timestamp = System.currentTimeMillis(),
            )
        )
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun computeStorageReport(): StorageReport = withContext(Dispatchers.IO) {
        val stat = StatFs(context.filesDir.absolutePath)
        val total = stat.totalBytes
        val avail = stat.availableBytes
        val vaultBytes = dirSize(vaultApksDir)
        val iconBytes = dirSize(iconsDir)
        val virtualBytes = virtualizationEngine.getTotalWorkspaceBytes()
        val dbFile = context.getDatabasePath(ApkVaultDatabase.DB_NAME)
        val dbBytes = if (dbFile.exists()) dbFile.length() else 0L

        val trackedDirs = apkDao.getAll().mapNotNull { File(it.storedFilePath).parentFile?.name }.toSet()
        val orphanCount = vaultApksDir.listFiles()?.count { it.isDirectory && it.name !in trackedDirs } ?: 0

        StorageReport(
            deviceTotalBytes = total,
            deviceAvailableBytes = avail,
            vaultApksBytes = vaultBytes,
            iconsCacheBytes = iconBytes,
            virtualProfilesBytes = virtualBytes,
            databaseBytes = dbBytes,
            apkFileCount = trackedDirs.size,
            orphanFileCount = orphanCount,
        )
    }

    suspend fun clearIconCache(): Long = withContext(Dispatchers.IO) {
        val size = dirSize(iconsDir)
        iconsDir.listFiles()?.forEach { it.delete() }
        size
    }

    suspend fun cleanOrphanFiles(): Int = withContext(Dispatchers.IO) {
        val trackedDirs = apkDao.getAll().mapNotNull { File(it.storedFilePath).parentFile?.name }.toSet()
        var removed = 0
        vaultApksDir.listFiles()?.forEach { child ->
            if (child.isDirectory && child.name !in trackedDirs) {
                if (child.deleteRecursively()) removed++
            }
        }
        inspector.clearStaging()
        removed
    }

    suspend fun createVirtualWorkspace(apk: VaultApk): Result<VirtualProfile> =
        virtualizationEngine.appManager.registerWorkspace(apk)

    suspend fun clearVirtualCache(packageName: String): Result<Long> =
        virtualizationEngine.storageManager.clearWorkspaceCache(packageName)

    suspend fun resetVirtualWorkspace(packageName: String): Result<Unit> {
        val result = virtualizationEngine.storageManager.resetWorkspaceData(packageName)
        if (result.isSuccess) {
            logEvent(
                apkId = null,
                packageName = packageName,
                appName = packageName,
                versionName = "",
                eventType = HistoryEventType.VIRTUAL_PROFILE_RESET,
                message = "Reset isolated virtual workspace metadata directory.",
            )
        }
        return result
    }

    suspend fun removeVirtualWorkspace(packageName: String): Result<Unit> =
        virtualizationEngine.appManager.removeWorkspace(packageName)

    suspend fun exportMetadataBackup(destinationUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val all = apkDao.getAll()
            val sb = StringBuilder()
            sb.append("{\n  \"exportedAt\": ${System.currentTimeMillis()},\n  \"vaultCount\": ${all.size},\n  \"packages\": [\n")
            all.forEachIndexed { i, e ->
                val comma = if (i < all.lastIndex) "," else ""
                sb.append(
                    "    {\"packageName\": \"${e.packageName}\", \"appName\": \"${e.appName.replace("\"", "\\\"")}\", " +
                        "\"versionName\": \"${e.versionName}\", \"versionCode\": ${e.versionCode}, " +
                        "\"sha256\": \"${e.sha256Hash}\", \"certSha256\": \"${e.signatureSha256}\"}$comma\n"
                )
            }
            sb.append("  ]\n}\n")
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open backup destination.")
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

private fun VaultApkEntity.toDomain(): VaultApk = VaultApk(
    id = id,
    packageName = packageName,
    appName = appName,
    versionName = versionName,
    versionCode = versionCode,
    minSdk = minSdk,
    targetSdk = targetSdk,
    fileSizeBytes = fileSizeBytes,
    sha256Hash = sha256Hash,
    storedFilePath = storedFilePath,
    splitFilePaths = splitFilePathsRaw.split(LIST_SEPARATOR).filter { it.isNotBlank() },
    isSplitBundle = isSplitBundle,
    iconPath = iconPath,
    abis = abisRaw.split(LIST_SEPARATOR).filter { it.isNotBlank() },
    permissions = permissionsRaw.split(LIST_SEPARATOR).filter { it.isNotBlank() },
    signatureSha256 = signatureSha256,
    signatureSubject = signatureSubject,
    signatureIssuer = signatureIssuer,
    signatureScheme = signatureScheme,
    signatureValidUntil = signatureValidUntil,
    isDebugSigned = isDebugSigned,
    signatureStatus = runCatching { SignatureStatus.valueOf(signatureStatus) }.getOrDefault(SignatureStatus.UNREADABLE),
    category = runCatching { AppCategory.valueOf(category) }.getOrDefault(AppCategory.OTHER),
    executionMode = runCatching { ExecutionMode.valueOf(executionMode) }.getOrDefault(ExecutionMode.NATIVE),
    displayModeOverride = displayModeOverride?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() },
    installedStatus = runCatching { InstallStatus.valueOf(installedStatus) }.getOrDefault(InstallStatus.NOT_INSTALLED),
    installedVersionName = installedVersionName,
    installedVersionCode = installedVersionCode,
    installedCertSha256 = installedCertSha256,
    importedAt = importedAt,
    lastOpenedAt = lastOpenedAt,
    lastVerifiedAt = lastVerifiedAt,
    integrityValid = integrityValid,
    originalFileName = originalFileName,
    compatibilityNotes = compatibilityNotes,
)

private fun InstallHistoryEntity.toDomain(): HistoryRecord = HistoryRecord(
    id = id,
    apkId = apkId,
    packageName = packageName,
    appName = appName,
    versionName = versionName,
    eventType = runCatching { HistoryEventType.valueOf(eventType) }.getOrDefault(HistoryEventType.ERROR),
    message = message,
    errorCode = errorCode,
    timestamp = timestamp,
)
