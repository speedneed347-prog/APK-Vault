package com.example.feature.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DeviceAuthCapability
import com.example.core.Formatters
import com.example.core.ui.KeyValueRow
import com.example.core.ui.StatusPill
import com.example.core.ui.VaultCard
import com.example.core.ui.VaultTopBar
import com.example.domain.model.DisplayMode
import com.example.domain.model.ExecutionMode
import com.example.domain.model.HistoryEventType
import com.example.domain.model.HistoryRecord
import com.example.domain.model.StorageReport
import com.example.domain.model.VaultSettings
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.ThemeMode
import com.example.virtualization.api.DeviceVirtualizationReport
import com.example.virtualization.api.DiagnosticStatus

@Composable
fun SettingsHubScreen(
    settings: VaultSettings,
    onSetTheme: (ThemeMode) -> Unit,
    onSetDefaultExecution: (ExecutionMode) -> Unit,
    onSetConfirmBeforeInstall: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetCompatWarnings: (Boolean) -> Unit,
    onExportMetadataBackup: (android.net.Uri) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenStorageManager: () -> Unit,
    onOpenVirtualLibrary: () -> Unit,
    onOpenRunningApps: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportMetadataBackup(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Vault Settings", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Display modes, security policies, storage, and diagnostics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Navigation links to dedicated management screens
        item {
            VaultCard {
                SettingsNavRow(Icons.Filled.DisplaySettings, "App Display Modes", settings.defaultDisplayMode.label, onOpenDisplaySettings, "settings_nav_display")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.Security, "Security Center", if (settings.biometricLockEnabled) "Vault lock ON" else "Signature & SHA-256 checks", onOpenSecurityCenter, "settings_nav_security")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.Storage, "Storage Manager", "Disk gauge, integrity scan & cleanup", onOpenStorageManager, "settings_nav_storage")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.Memory, "Virtual App Library", "Safe Mode • Isolated workspaces", onOpenVirtualLibrary, "settings_nav_virtual")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.PlayArrow, "Running & Active Tasks", "Installer sessions & launch log", onOpenRunningApps, "settings_nav_running")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.History, "Installation History", "Full persistent audit log", onOpenHistory, "settings_nav_history")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsNavRow(Icons.Filled.BugReport, "About & Diagnostics", "Feasibility assessment & licenses", onOpenDiagnostics, "settings_nav_diagnostics")
            }
        }

        // Theme Selection
        item {
            VaultCard {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Global Preferences
        item {
            VaultCard {
                Text("Installation & Execution", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                SettingsToggleRow(
                    title = "Confirm Before Install",
                    subtitle = "Require explicit pre-install summary screen",
                    checked = settings.confirmBeforeInstall,
                    onCheckedChange = onSetConfirmBeforeInstall,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Compatibility Warnings",
                    subtitle = "Highlight ABI, SDK, and debug-signed warnings",
                    checked = settings.showCompatibilityWarnings,
                    onCheckedChange = onSetCompatWarnings,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsToggleRow(
                    title = "Notification Preferences",
                    subtitle = "Surface status alerts for imports and installs",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onSetNotifications,
                )
                Spacer(Modifier.height(10.dp))
                Text("Default Execution Mode", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                ExecutionMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSetDefaultExecution(mode) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.defaultExecutionMode == mode, onClick = { onSetDefaultExecution(mode) })
                        Spacer(Modifier.width(6.dp))
                        Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { backupLauncher.launch("apk-vault-metadata-backup.json") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Export Metadata Backup (JSON)")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun DisplaySettingsScreen(
    currentMode: DisplayMode,
    supportsFreeform: Boolean,
    onSelectMode: (DisplayMode) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val vaultColors = LocalVaultColors.current

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VaultTopBar("Display Mode Settings", "Global launch preference", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                VaultCard {
                    DisplayMode.entries.forEach { mode ->
                        val desc = when (mode) {
                            DisplayMode.FULL_SCREEN -> "Standard native Android activity launch."
                            DisplayMode.FLOATING_WINDOW -> "Passes official ActivityOptions launch bounds for OS freeform windows when supported."
                            DisplayMode.ASK_EVERY_TIME -> "Prompts Full Screen vs Freeform request each time you launch an app."
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 10.dp)
                                .testTag("display_mode_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.Top,
                        ) {
                            RadioButton(selected = currentMode == mode, onClick = { onSelectMode(mode) })
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                VaultCard(
                    containerColor = if (supportsFreeform) vaultColors.verifiedContainer.copy(alpha = 0.4f) else vaultColors.cautionContainer.copy(alpha = 0.4f),
                ) {
                    Text("Device Freeform Capability", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (supportsFreeform) {
                            "This device advertises android.software.freeform_window_management. Freeform launch bounds are supported natively by Android WindowManager."
                        } else {
                            "This device does NOT advertise android.software.freeform_window_management. Native apps cannot be drawn inside a fake in-app window; Android controls whether freeform resizing is allowed (check Developer Options → 'Enable freeform windows' on Android 10+)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun StorageManagerScreen(
    report: StorageReport?,
    isVerifying: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onVerifyAll: () -> Unit,
    onClearIconCache: () -> Unit,
    onCleanOrphans: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VaultTopBar("Storage Manager", "Real StatFs & Vault disk breakdown", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (report != null) {
                val usedFraction = if (report.deviceTotalBytes > 0L) {
                    ((report.deviceTotalBytes - report.deviceAvailableBytes).toFloat() / report.deviceTotalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f

                item {
                    VaultCard {
                        Text("Device Internal Storage", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { usedFraction }, modifier = Modifier.fillMaxWidth().height(10.dp))
                        Spacer(Modifier.height(8.dp))
                        KeyValueRow("Available", Formatters.formatBytes(report.deviceAvailableBytes))
                        KeyValueRow("Total", Formatters.formatBytes(report.deviceTotalBytes))
                    }
                }

                item {
                    VaultCard {
                        Text("APK Vault Breakdown", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        KeyValueRow("Vaulted APKs (${report.apkFileCount})", Formatters.formatBytes(report.vaultApksBytes))
                        KeyValueRow("Extracted Icon Cache", Formatters.formatBytes(report.iconsCacheBytes))
                        KeyValueRow("Virtual Workspaces", Formatters.formatBytes(report.virtualProfilesBytes))
                        KeyValueRow("Room Database", Formatters.formatBytes(report.databaseBytes))
                        KeyValueRow("Orphan Folders", report.orphanFileCount.toString())
                    }
                }
            }

            item {
                VaultCard {
                    Text("Maintenance Tools", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onVerifyAll,
                        enabled = !isVerifying,
                        modifier = Modifier.fillMaxWidth().testTag("storage_verify_all"),
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isVerifying) "Verifying Hashes…" else "Verify All SHA-256 Hashes")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onClearIconCache, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Icons")
                        }
                        OutlinedButton(onClick = onCleanOrphans, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clean Temp")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRefresh, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Refresh Disk Stats")
                    }
                }
            }
        }
    }
}

@Composable
fun SecurityCenterScreen(
    settings: VaultSettings,
    authCapability: DeviceAuthCapability,
    canInstallUnknownApps: Boolean,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetVerifySha256: (Boolean) -> Unit,
    onSetStrictSignature: (Boolean) -> Unit,
    onTestPrompt: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val vaultColors = LocalVaultColors.current

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VaultTopBar("Security Center", "Integrity, signatures & Vault Lock", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Biometric & Device Lock", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(authCapability.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Lock Vault on Launch",
                        subtitle = "Uses native Android BiometricPrompt / screen lock",
                        checked = settings.biometricLockEnabled,
                        onCheckedChange = onSetBiometricLock,
                        enabled = authCapability.canAuthenticate,
                    )
                    if (authCapability.canAuthenticate) {
                        OutlinedButton(onClick = onTestPrompt, modifier = Modifier.fillMaxWidth()) {
                            Text("Test Authentication Prompt")
                        }
                    }
                }
            }

            item {
                VaultCard {
                    Text("Verification Policies", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Verify SHA-256 Before Install",
                        subtitle = "Re-hash vaulted APK prior to opening PackageInstaller",
                        checked = settings.verifySha256OnInstall,
                        onCheckedChange = onSetVerifySha256,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "Strict Signature Checks",
                        subtitle = "Flag mismatches between vaulted APK and installed app",
                        checked = settings.strictSignatureCheck,
                        onCheckedChange = onSetStrictSignature,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Install Unknown Apps", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (canInstallUnknownApps) "Allowed in Android Settings" else "Not granted yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canInstallUnknownApps) vaultColors.verified else vaultColors.caution,
                            )
                        }
                        OutlinedButton(onClick = onOpenUnknownSources) {
                            Text("Manage")
                        }
                    }
                }
            }

            item {
                VaultCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text("Privacy & Security Guarantees", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Zero network tracking or telemetry\n" +
                            "• No hidden API bypasses, root, or process injection\n" +
                            "• Zip-slip path traversal protection on split archives\n" +
                            "• All APK storage lives inside app-private filesDir\n" +
                            "• Native installs always use Android user confirmation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    history: List<HistoryRecord>,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var selectedType by remember { mutableStateOf<HistoryEventType?>(null) }
    val visible = remember(history, selectedType) {
        if (selectedType == null) history else history.filter { it.eventType == selectedType }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VaultTopBar(
            title = "Installation History",
            subtitle = "${history.size} recorded event(s)",
            onBack = onBack,
            actions = {
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) { Text("Clear") }
                }
            },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(selected = selectedType == null, onClick = { selectedType = null }, label = { Text("All") })
            }
            items(HistoryEventType.entries) { type ->
                FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(type.label) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (visible.isEmpty()) {
                item {
                    VaultCard {
                        Text("No events recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(visible, key = { it.id }) { rec ->
                    VaultCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${rec.eventType.label} • ${rec.appName}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(Formatters.formatRelativeTime(rec.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(rec.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(rec.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    report: DeviceVirtualizationReport,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val vaultColors = LocalVaultColors.current

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VaultTopBar("About & Diagnostics", "APK Vault v1.0.0 (com.apkvault.manager)", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                VaultCard {
                    Text("Device Environment", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Model", "${Build.MANUFACTURER} ${Build.MODEL}")
                    KeyValueRow("Android OS", "${report.androidRelease} (API ${report.androidApiLevel})")
                    KeyValueRow("ABIs", report.supportedAbis.joinToString(", "), monospace = true)
                    KeyValueRow("Freeform Windows", if (report.supportsFreeformWindows) "Advertised" else "Not advertised")
                    KeyValueRow("Play Services", if (report.hasPlayServicesInstalled) "Installed" else "Not detected")
                    KeyValueRow("AVF/pKVM Perm", if (report.hasManageVirtualMachinePerm) "Granted" else "Denied (normal app)")
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Re-run Diagnostics") }
                }
            }

            item {
                VaultCard {
                    Text("Technical Feasibility Checks", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    report.checks.forEach { check ->
                        val (icon, tint) = when (check.status) {
                            DiagnosticStatus.PASS -> Icons.Filled.CheckCircle to vaultColors.verified
                            DiagnosticStatus.WARN -> Icons.Filled.Warning to vaultColors.caution
                            DiagnosticStatus.BLOCKED -> Icons.Filled.Error to MaterialTheme.colorScheme.error
                        }
                        Row(modifier = Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(check.title, style = MaterialTheme.typography.titleSmall)
                                Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("→ ${check.recommendation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item {
                VaultCard {
                    Text("Evaluated Open-Source Frameworks", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    report.frameworksEvaluated.forEach { fw ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(fw.name, style = MaterialTheme.typography.titleSmall)
                            Text("${fw.license} • ${fw.androidSupport}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(fw.verdict, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
