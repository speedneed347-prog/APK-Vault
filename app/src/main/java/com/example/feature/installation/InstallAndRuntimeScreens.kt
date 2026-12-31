package com.example.feature.installation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.ui.AppIconThumbnail
import com.example.core.ui.KeyValueRow
import com.example.core.ui.SafeModeBadge
import com.example.core.ui.StatusPill
import com.example.core.ui.VaultCard
import com.example.core.ui.VaultTopBar
import com.example.domain.model.ActiveLaunchSession
import com.example.domain.model.InstallStatus
import com.example.domain.model.VaultApk
import com.example.domain.model.VirtualProfile
import com.example.ui.theme.LocalVaultColors
import com.example.virtualization.api.DeviceVirtualizationReport

@Composable
fun InstallScreen(
    apk: VaultApk?,
    installEvent: InstallEvent,
    canInstallUnknownApps: Boolean,
    confirmBeforeInstall: Boolean,
    onBack: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onStartInstall: (VaultApk) -> Unit,
    onLaunchInstalled: (VaultApk) -> Unit,
    onResetInstallEvent: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val vaultColors = LocalVaultColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        VaultTopBar(
            title = "Native Installer",
            subtitle = "Android PackageInstaller Session API",
            onBack = {
                onResetInstallEvent()
                onBack()
            },
        )

        if (apk == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("APK not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconThumbnail(apk.iconPath, apk.appName, size = 56.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(apk.appName, style = MaterialTheme.typography.titleLarge)
                            Text(apk.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("v${apk.versionName} (${apk.versionCode}) • ${Formatters.formatBytes(apk.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    KeyValueRow("Bundle Type", if (apk.isSplitBundle) "Split (${apk.splitFilePaths.size + 1} APKs)" else "Single APK")
                    KeyValueRow("SHA-256", Formatters.formatShortHash(apk.sha256Hash, 10, 8), monospace = true)
                    KeyValueRow("Certificate", apk.signatureStatus.label)
                    KeyValueRow("Confirmation", if (confirmBeforeInstall) "User approval required" else "System prompt only")
                }
            }

            if (!canInstallUnknownApps) {
                item {
                    VaultCard(
                        containerColor = vaultColors.cautionContainer.copy(alpha = 0.55f),
                        borderColor = vaultColors.caution,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = vaultColors.caution)
                            Text("Permission Required", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Android requires you to allow APK Vault to install unknown apps before opening a PackageInstaller session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onOpenUnknownSourcesSettings,
                            modifier = Modifier.fillMaxWidth().testTag("install_open_unknown_sources"),
                        ) {
                            Text("Grant Install Permission")
                        }
                    }
                }
            }

            if (apk.installedStatus == InstallStatus.SIGNATURE_MISMATCH) {
                item {
                    VaultCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        borderColor = MaterialTheme.colorScheme.error,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text("Signature Conflict Detected", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "The installed version of ${apk.packageName} uses a different signing certificate. Android PackageInstaller will reject an in-place update unless the existing app is uninstalled first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            // Live PackageInstaller State Card
            item {
                VaultCard {
                    Text("Session Status", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    when (installEvent) {
                        is InstallEvent.Idle -> {
                            Text(
                                "Ready to create a legitimate Android PackageInstaller session. Android will show the system install confirmation sheet before completing.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { onStartInstall(apk) },
                                enabled = canInstallUnknownApps && apk.integrityValid,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("install_commit_button"),
                            ) {
                                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (apk.installedStatus == InstallStatus.UPDATE_AVAILABLE) "Install Update" else "Start Native Install")
                            }
                        }

                        is InstallEvent.Preparing -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(installEvent.step, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        is InstallEvent.Streaming -> {
                            Text("Writing ${installEvent.fileName}… ${(installEvent.progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { installEvent.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        is InstallEvent.PendingUserAction -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Column {
                                    Text("Waiting for Android Confirmation", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Approve or cancel the system installer prompt to finish.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        is InstallEvent.Success -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = vaultColors.verified)
                                Text("Installation Succeeded", style = MaterialTheme.typography.titleMedium, color = vaultColors.verified)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(installEvent.message, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { onLaunchInstalled(apk) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Launch ${apk.appName}")
                            }
                        }

                        is InstallEvent.Failure -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Install Failed (Code ${installEvent.statusCode})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(installEvent.message, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("Recovery: ${installEvent.recoveryHint}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onStartInstall(apk) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry Install")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VirtualLibraryScreen(
    deviceReport: DeviceVirtualizationReport,
    profiles: List<VirtualProfile>,
    onBack: () -> Unit,
    onClearCache: (String) -> Unit,
    onResetWorkspace: (String) -> Unit,
    onRemoveWorkspace: (String) -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val vaultColors = LocalVaultColors.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_virtual_engine) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        VaultTopBar(
            title = "Virtual App Library",
            subtitle = deviceReport.availability.label,
            onBack = onBack,
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp)),
                ) {
                    AsyncImage(
                        model = R.drawable.img_virtual_engine,
                        contentDescription = "Modular virtualization architecture illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            item {
                VaultCard(
                    containerColor = vaultColors.cautionContainer.copy(alpha = 0.5f),
                    borderColor = vaultColors.caution,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SafeModeBadge("Execution Unavailable")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = deviceReport.technicalSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpenDiagnostics, modifier = Modifier.fillMaxWidth()) {
                        Text("Read Full Feasibility Report")
                    }
                }
            }

            item {
                VaultCard {
                    Text("8-Module Virtualization Architecture", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    deviceReport.modules.forEach { mod ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mod.moduleName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(mod.responsibility, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                text = mod.statusLabel,
                                containerColor = if (mod.backedByRealRuntime) vaultColors.verifiedContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (mod.backedByRealRuntime) vaultColors.onVerifiedContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Text("Isolated Metadata Workspaces (${profiles.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (profiles.isEmpty()) {
                item {
                    VaultCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Text(
                            "No virtual workspaces staged yet. Open any APK in Library → Details and tap 'Stage' to allocate an isolated per-app metadata folder (data/cache/prefs/files) without faking execution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(profiles, key = { it.packageName }) { profile ->
                    VaultCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = vaultColors.caution)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.appName, style = MaterialTheme.typography.titleMedium)
                                Text(profile.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                text = "Score ${profile.compatibilityScore}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        KeyValueRow("Data / Cache", "${Formatters.formatBytes(profile.dataSizeBytes)} / ${Formatters.formatBytes(profile.cacheSizeBytes)}")
                        Text(
                            profile.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { onClearCache(profile.packageName) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cache")
                            }
                            OutlinedButton(onClick = { onResetWorkspace(profile.packageName) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                            OutlinedButton(onClick = { onRemoveWorkspace(profile.packageName) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Drop")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun RunningAppsScreen(
    sessions: List<ActiveLaunchSession>,
    activeInstallerSessions: Int,
    onBack: () -> Unit,
    onOpenSystemInfo: (String) -> Unit,
    onClearSessions: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        VaultTopBar(
            title = "Running & Active Tasks",
            subtitle = "Real PackageInstaller & Native Launch Log",
            onBack = onBack,
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                VaultCard {
                    KeyValueRow("Virtual Guest Processes", "0 (Engine in Safe Mode)")
                    KeyValueRow("Active PackageInstaller Sessions", activeInstallerSessions.toString())
                    KeyValueRow("Tracked Native Launches", sessions.size.toString())
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Android does not allow third-party apps to list or kill other apps' processes without root/system privileges. This view tracks real PackageInstaller sessions and apps launched from APK Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (sessions.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent Native Launch Sessions", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onClearSessions) { Text("Clear") }
                    }
                }
                items(sessions, key = { "${it.packageName}_${it.launchedAt}" }) { session ->
                    VaultCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.appName, style = MaterialTheme.typography.titleSmall)
                                Text(session.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${session.launchMode.label} • ${Formatters.formatRelativeTime(session.launchedAt)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            OutlinedButton(onClick = { onOpenSystemInfo(session.packageName) }) {
                                Text("App Info")
                            }
                        }
                    }
                }
            }
        }
    }
}
