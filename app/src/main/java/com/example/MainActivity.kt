package com.example

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.ui.AskDisplayModeDialog
import com.example.feature.VaultViewModel
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.SplashScreen
import com.example.feature.dashboard.WelcomeScreen
import com.example.feature.importer.ImportScreen
import com.example.feature.installation.InstallScreen
import com.example.feature.installation.RunningAppsScreen
import com.example.feature.installation.VirtualLibraryScreen
import com.example.feature.library.AppDetailScreen
import com.example.feature.library.LibraryScreen
import com.example.feature.settings.DiagnosticsScreen
import com.example.feature.settings.DisplaySettingsScreen
import com.example.feature.settings.HistoryScreen
import com.example.feature.settings.SecurityCenterScreen
import com.example.feature.settings.SettingsHubScreen
import com.example.feature.settings.StorageManagerScreen
import com.example.ui.theme.ApkVaultTheme

object VaultRoutes {
    const val DASHBOARD = "dashboard"
    const val LIBRARY = "library"
    const val IMPORT = "import"
    const val SETTINGS = "settings"
    const val APP_DETAIL = "app_detail/{apkId}"
    const val INSTALL = "install/{apkId}"
    const val VIRTUAL_LIBRARY = "virtual_library"
    const val RUNNING_APPS = "running_apps"
    const val DISPLAY_SETTINGS = "display_settings"
    const val STORAGE_MANAGER = "storage_manager"
    const val SECURITY_CENTER = "security_center"
    const val HISTORY = "history"
    const val DIAGNOSTICS = "diagnostics"

    fun appDetail(id: Long) = "app_detail/$id"
    fun install(id: Long) = "install/$id"
}

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    TopLevelDestination(VaultRoutes.DASHBOARD, "Vault", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    TopLevelDestination(VaultRoutes.LIBRARY, "Library", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy, "nav_library"),
    TopLevelDestination(VaultRoutes.IMPORT, "Import", Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload, "nav_import"),
    TopLevelDestination(VaultRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels {
        VaultViewModel.Factory((application as ApkVaultApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
            var showSplash by remember { mutableStateOf(true) }

            ApkVaultTheme(themeMode = settings.themeMode) {
                when {
                    showSplash -> SplashScreen(onFinished = { showSplash = false })
                    !settings.onboardingCompleted -> WelcomeScreen(onGetStarted = { viewModel.completeOnboarding() })
                    !isUnlocked -> VaultLockGate(
                        viewModel = viewModel,
                        onUnlocked = { viewModel.setUnlocked(true) },
                    )
                    else -> ApkVaultRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun VaultLockGate(
    viewModel: VaultViewModel,
    onUnlocked: () -> Unit,
) {
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val legacyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            errorMsg = "Authentication cancelled."
        }
    }

    val triggerAuth = {
        errorMsg = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            viewModel.securityAuth.authenticateWithPrompt(
                onSuccess = onUnlocked,
                onError = { errorMsg = it },
            )
        } else {
            val intent = viewModel.securityAuth.createLegacyCredentialIntent()
            if (intent != null) {
                legacyLauncher.launch(intent)
            } else {
                onUnlocked()
            }
        }
    }

    LaunchedEffect(Unit) { triggerAuth() }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Filled.Fingerprint,
                contentDescription = "Vault Locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
            Text("APK Vault Locked", style = MaterialTheme.typography.headlineMedium)
            Text(
                errorMsg ?: "Verify your identity to access your packages.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { triggerAuth() }, modifier = Modifier.testTag("unlock_vault_button")) {
                Text("Unlock")
            }
        }
    }
}

@Composable
private fun ApkVaultRoot(viewModel: VaultViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apks by viewModel.apks.collectAsStateWithLifecycle()
    val filteredApks by viewModel.filteredApks.collectAsStateWithLifecycle()
    val libraryQuery by viewModel.libraryQuery.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val storageReport by viewModel.storageReport.collectAsStateWithLifecycle()
    val virtualProfiles by viewModel.virtualProfiles.collectAsStateWithLifecycle()
    val candidates by viewModel.importCandidates.collectAsStateWithLifecycle()
    val isInspecting by viewModel.isInspecting.collectAsStateWithLifecycle()
    val isVerifying by viewModel.isVerifying.collectAsStateWithLifecycle()
    val installEvent by viewModel.installEvent.collectAsStateWithLifecycle()
    val deviceReport by viewModel.deviceReport.collectAsStateWithLifecycle()
    val activeSessions by viewModel.activeSessions.collectAsStateWithLifecycle()
    val askTarget by viewModel.askModeTargetApk.collectAsStateWithLifecycle()

    var canInstallUnknownApps by remember { mutableStateOf(viewModel.canRequestPackageInstalls()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallUnknownApps = viewModel.canRequestPackageInstalls()
                viewModel.refreshInstalledStates()
                viewModel.refreshStorage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = TopDestinations.any { it.route == currentRoute }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(VaultRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = VaultRoutes.DASHBOARD,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    composable(VaultRoutes.DASHBOARD) {
                        DashboardScreen(
                            apks = apks,
                            stats = stats,
                            storageReport = storageReport,
                            recentHistory = recentHistory,
                            onImportClick = { navigateTopLevel(VaultRoutes.IMPORT) },
                            onOpenLibrary = { navigateTopLevel(VaultRoutes.LIBRARY) },
                            onOpenVirtual = { navController.navigate(VaultRoutes.VIRTUAL_LIBRARY) },
                            onOpenStorage = { navController.navigate(VaultRoutes.STORAGE_MANAGER) },
                            onOpenHistory = { navController.navigate(VaultRoutes.HISTORY) },
                            onOpenSecurity = { navController.navigate(VaultRoutes.SECURITY_CENTER) },
                            onOpenDiagnostics = { navController.navigate(VaultRoutes.DIAGNOSTICS) },
                            onApkClick = { id -> navController.navigate(VaultRoutes.appDetail(id)) },
                            onRefresh = {
                                viewModel.refreshInstalledStates()
                                viewModel.refreshStorage()
                                viewModel.postMessage("Refreshed package statuses & storage stats.")
                            },
                        )
                    }

                    composable(VaultRoutes.LIBRARY) {
                        LibraryScreen(
                            apks = filteredApks,
                            query = libraryQuery,
                            onSearchChange = viewModel::updateSearch,
                            onSortChange = viewModel::updateSort,
                            onFilterChange = viewModel::updateFilter,
                            onCategoryChange = viewModel::updateCategory,
                            onToggleGrid = viewModel::toggleGridView,
                            onImportClick = { navigateTopLevel(VaultRoutes.IMPORT) },
                            onApkClick = { id -> navController.navigate(VaultRoutes.appDetail(id)) },
                            onQuickLaunch = viewModel::requestLaunchApp,
                            onQuickInstall = { id -> navController.navigate(VaultRoutes.install(id)) },
                        )
                    }

                    composable(VaultRoutes.IMPORT) {
                        ImportScreen(
                            candidates = candidates,
                            isInspecting = isInspecting,
                            onPickFiles = viewModel::inspectPickedUris,
                            onCommitCandidate = { c -> viewModel.commitCandidate(c) },
                            onCommitAll = viewModel::commitAllValidCandidates,
                            onDismissCandidate = viewModel::dismissCandidate,
                            onClearAll = viewModel::clearImportCandidates,
                            onOpenExisting = { id -> navController.navigate(VaultRoutes.appDetail(id)) },
                        )
                    }

                    composable(VaultRoutes.SETTINGS) {
                        SettingsHubScreen(
                            settings = settings,
                            onSetTheme = viewModel::setThemeMode,
                            onSetDefaultExecution = viewModel::setDefaultExecutionMode,
                            onSetConfirmBeforeInstall = viewModel::setConfirmBeforeInstall,
                            onSetNotifications = viewModel::setNotificationsEnabled,
                            onSetCompatWarnings = viewModel::setShowCompatWarnings,
                            onExportMetadataBackup = viewModel::exportMetadataBackup,
                            onOpenDisplaySettings = { navController.navigate(VaultRoutes.DISPLAY_SETTINGS) },
                            onOpenSecurityCenter = { navController.navigate(VaultRoutes.SECURITY_CENTER) },
                            onOpenStorageManager = { navController.navigate(VaultRoutes.STORAGE_MANAGER) },
                            onOpenVirtualLibrary = { navController.navigate(VaultRoutes.VIRTUAL_LIBRARY) },
                            onOpenRunningApps = { navController.navigate(VaultRoutes.RUNNING_APPS) },
                            onOpenHistory = { navController.navigate(VaultRoutes.HISTORY) },
                            onOpenDiagnostics = { navController.navigate(VaultRoutes.DIAGNOSTICS) },
                        )
                    }

                    composable(
                        route = VaultRoutes.APP_DETAIL,
                        arguments = listOf(navArgument("apkId") { type = NavType.LongType }),
                    ) { entry ->
                        val id = entry.arguments?.getLong("apkId") ?: 0L
                        val apk by viewModel.observeApk(id).collectAsStateWithLifecycle()
                        val pkgHistory by viewModel.observeHistoryFor(apk?.packageName ?: "").collectAsStateWithLifecycle()
                        val compat = remember(apk) { apk?.let { viewModel.assessApkCompatibility(it) } }
                        AppDetailScreen(
                            apk = apk,
                            history = pkgHistory,
                            compatReport = compat,
                            globalDefaultDisplay = settings.defaultDisplayMode,
                            onBack = { navController.popBackStack() },
                            onInstallClick = { navController.navigate(VaultRoutes.install(it.id)) },
                            onLaunchClick = viewModel::requestLaunchApp,
                            onUninstallClick = viewModel::uninstallApk,
                            onOpenSystemInfo = viewModel::openSystemAppInfo,
                            onVerifyIntegrity = viewModel::verifySingle,
                            onExportApk = viewModel::exportApk,
                            onDeleteFromVault = { target ->
                                viewModel.deleteApk(target) { navController.popBackStack() }
                            },
                            onSetDisplayOverride = viewModel::setAppDisplayMode,
                            onSetCategory = viewModel::setAppCategory,
                            onStageVirtualWorkspace = viewModel::createVirtualWorkspace,
                            onCopyMessage = viewModel::postMessage,
                        )
                    }

                    composable(
                        route = VaultRoutes.INSTALL,
                        arguments = listOf(navArgument("apkId") { type = NavType.LongType }),
                    ) { entry ->
                        val id = entry.arguments?.getLong("apkId") ?: 0L
                        val apk by viewModel.observeApk(id).collectAsStateWithLifecycle()
                        InstallScreen(
                            apk = apk,
                            installEvent = installEvent,
                            canInstallUnknownApps = canInstallUnknownApps,
                            confirmBeforeInstall = settings.confirmBeforeInstall,
                            onBack = { navController.popBackStack() },
                            onOpenUnknownSourcesSettings = {
                                runCatching { context.startActivity(viewModel.getUnknownSourcesIntent()) }
                            },
                            onStartInstall = viewModel::startInstall,
                            onLaunchInstalled = viewModel::requestLaunchApp,
                            onResetInstallEvent = viewModel::resetInstallEvent,
                        )
                    }

                    composable(VaultRoutes.VIRTUAL_LIBRARY) {
                        VirtualLibraryScreen(
                            deviceReport = deviceReport,
                            profiles = virtualProfiles,
                            onBack = { navController.popBackStack() },
                            onClearCache = viewModel::clearVirtualCache,
                            onResetWorkspace = viewModel::resetVirtualWorkspace,
                            onRemoveWorkspace = viewModel::removeVirtualWorkspace,
                            onOpenDiagnostics = { navController.navigate(VaultRoutes.DIAGNOSTICS) },
                        )
                    }

                    composable(VaultRoutes.RUNNING_APPS) {
                        RunningAppsScreen(
                            sessions = activeSessions,
                            activeInstallerSessions = viewModel.getActiveInstallerSessionsCount(),
                            onBack = { navController.popBackStack() },
                            onOpenSystemInfo = viewModel::openSystemAppInfo,
                            onClearSessions = viewModel::clearSessionList,
                        )
                    }

                    composable(VaultRoutes.DISPLAY_SETTINGS) {
                        DisplaySettingsScreen(
                            currentMode = settings.defaultDisplayMode,
                            supportsFreeform = viewModel.supportsFreeformWindows(),
                            onSelectMode = viewModel::setDefaultDisplayMode,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(VaultRoutes.STORAGE_MANAGER) {
                        StorageManagerScreen(
                            report = storageReport,
                            isVerifying = isVerifying,
                            onBack = { navController.popBackStack() },
                            onRefresh = viewModel::refreshStorage,
                            onVerifyAll = viewModel::verifyAll,
                            onClearIconCache = viewModel::clearIconCache,
                            onCleanOrphans = viewModel::cleanOrphans,
                        )
                    }

                    composable(VaultRoutes.SECURITY_CENTER) {
                        SecurityCenterScreen(
                            settings = settings,
                            authCapability = viewModel.checkAuthCapability(),
                            canInstallUnknownApps = canInstallUnknownApps,
                            onSetBiometricLock = viewModel::setBiometricLockEnabled,
                            onSetVerifySha256 = viewModel::setVerifySha256OnInstall,
                            onSetStrictSignature = viewModel::setStrictSignatureCheck,
                            onTestPrompt = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    viewModel.securityAuth.authenticateWithPrompt(
                                        onSuccess = { viewModel.postMessage("Authentication succeeded.") },
                                        onError = { viewModel.postMessage(it) },
                                    )
                                } else {
                                    viewModel.postMessage("BiometricPrompt API requires Android 11+.")
                                }
                            },
                            onOpenUnknownSources = {
                                runCatching { context.startActivity(viewModel.getUnknownSourcesIntent()) }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(VaultRoutes.HISTORY) {
                        HistoryScreen(
                            history = history,
                            onClearHistory = viewModel::clearHistory,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(VaultRoutes.DIAGNOSTICS) {
                        DiagnosticsScreen(
                            report = deviceReport,
                            onRefresh = viewModel::refreshDiagnostics,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }

    askTarget?.let { target ->
        AskDisplayModeDialog(
            appName = target.appName,
            supportsFreeform = viewModel.supportsFreeformWindows(),
            onSelect = viewModel::confirmAskModeLaunch,
            onDismiss = viewModel::dismissAskModeDialog,
        )
    }
}
