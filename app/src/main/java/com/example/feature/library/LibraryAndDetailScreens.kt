package com.example.feature.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.ui.AppIconThumbnail
import com.example.core.ui.EmptyVaultView
import com.example.core.ui.InstallStatusPill
import com.example.core.ui.KeyValueRow
import com.example.core.ui.SafeModeBadge
import com.example.core.ui.StatusPill
import com.example.core.ui.VaultCard
import com.example.core.ui.VaultTopBar
import com.example.domain.model.AppCategory
import com.example.domain.model.DisplayMode
import com.example.domain.model.HistoryRecord
import com.example.domain.model.InstallStatus
import com.example.domain.model.LibraryFilter
import com.example.domain.model.SortOption
import com.example.domain.model.VaultApk
import com.example.feature.LibraryQueryState
import com.example.ui.theme.LocalVaultColors
import com.example.virtualization.api.CompatibilityReport
import com.example.virtualization.api.DiagnosticStatus

@Composable
fun LibraryScreen(
    apks: List<VaultApk>,
    query: LibraryQueryState,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onCategoryChange: (AppCategory) -> Unit,
    onToggleGrid: () -> Unit,
    onImportClick: () -> Unit,
    onApkClick: (Long) -> Unit,
    onQuickLaunch: (VaultApk) -> Unit,
    onQuickInstall: (Long) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("APK Library", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${apks.size} package(s) matching filters",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.testTag("library_sort_button")) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort APKs")
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        option.label,
                                        color = if (query.sortOption == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    onSortChange(option)
                                    sortMenuOpen = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleGrid, modifier = Modifier.testTag("library_toggle_layout")) {
                    Icon(
                        imageVector = if (query.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = "Toggle grid or list view",
                    )
                }
            }
        }

        // Search
        OutlinedTextField(
            value = query.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search name, package, or version") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("library_search_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryFilter.entries) { filter ->
                FilterChip(
                    selected = query.filter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                )
            }
        }

        // Category Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AppCategory.entries) { cat ->
                FilterChip(
                    selected = query.category == cat,
                    onClick = { onCategoryChange(cat) },
                    label = { Text(cat.label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (apks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyVaultView(
                    title = "No Packages Found",
                    description = if (query.searchQuery.isNotBlank() || query.filter != LibraryFilter.ALL) {
                        "Try adjusting your search query or filter chips."
                    } else {
                        "Import APKs or split bundles to start organizing your Vault library."
                    },
                    actionLabel = "Import APK",
                    onAction = onImportClick,
                )
            }
        } else if (query.isGridView) {
            val rows = remember(apks) { apks.chunked(2) }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rows) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { apk ->
                            VaultCard(
                                modifier = Modifier.weight(1f).testTag("library_card_${apk.id}"),
                                onClick = { onApkClick(apk.id) },
                            ) {
                                AppIconThumbnail(apk.iconPath, apk.appName, size = 46.dp)
                                Spacer(Modifier.height(10.dp))
                                Text(apk.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    apk.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "v${apk.versionName} • ${Formatters.formatBytes(apk.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                InstallStatusPill(apk.installedStatus)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${apk.executionMode.shortLabel} • ${apk.displayModeOverride?.shortLabel ?: "Global Mode"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(apks, key = { it.id }) { apk ->
                    VaultCard(
                        modifier = Modifier.fillMaxWidth().testTag("library_row_${apk.id}"),
                        onClick = { onApkClick(apk.id) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconThumbnail(apk.iconPath, apk.appName, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(apk.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(apk.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    InstallStatusPill(apk.installedStatus)
                                    Text(
                                        "v${apk.versionName} • ${Formatters.formatBytes(apk.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (apk.installedStatus == InstallStatus.INSTALLED || apk.installedStatus == InstallStatus.DOWNGRADE) {
                                IconButton(onClick = { onQuickLaunch(apk) }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open ${apk.appName}", tint = MaterialTheme.colorScheme.primary)
                                }
                            } else {
                                IconButton(onClick = { onQuickInstall(apk.id) }) {
                                    Icon(Icons.Filled.InstallMobile, contentDescription = "Install ${apk.appName}", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    apk: VaultApk?,
    history: List<HistoryRecord>,
    compatReport: CompatibilityReport?,
    globalDefaultDisplay: DisplayMode,
    onBack: () -> Unit,
    onInstallClick: (VaultApk) -> Unit,
    onLaunchClick: (VaultApk) -> Unit,
    onUninstallClick: (VaultApk) -> Unit,
    onOpenSystemInfo: (String) -> Unit,
    onVerifyIntegrity: (Long) -> Unit,
    onExportApk: (VaultApk, android.net.Uri) -> Unit,
    onDeleteFromVault: (VaultApk) -> Unit,
    onSetDisplayOverride: (Long, DisplayMode?) -> Unit,
    onSetCategory: (Long, AppCategory) -> Unit,
    onStageVirtualWorkspace: (VaultApk) -> Unit,
    onCopyMessage: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val vaultColors = LocalVaultColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null && apk != null) {
            onExportApk(apk, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        VaultTopBar(
            title = apk?.appName ?: "Package Details",
            subtitle = apk?.packageName,
            onBack = onBack,
            actions = {
                if (apk != null) {
                    IconButton(onClick = { onVerifyIntegrity(apk.id) }, modifier = Modifier.testTag("detail_verify")) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify SHA-256")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove from Vault", tint = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )

        if (apk == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Package not found in Vault.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        val isInstalled = apk.installedStatus == InstallStatus.INSTALLED ||
            apk.installedStatus == InstallStatus.UPDATE_AVAILABLE ||
            apk.installedStatus == InstallStatus.DOWNGRADE

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Header Card
            item {
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconThumbnail(apk.iconPath, apk.appName, size = 68.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(apk.appName, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                apk.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                InstallStatusPill(apk.installedStatus)
                                if (apk.isSplitBundle) {
                                    StatusPill(
                                        text = "SPLIT (${apk.splitFilePaths.size + 1})",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                if (apk.isDebugSigned) {
                                    SafeModeBadge("Debug Signed")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isInstalled && apk.installedStatus != InstallStatus.UPDATE_AVAILABLE) {
                            Button(
                                onClick = { onLaunchClick(apk) },
                                modifier = Modifier.weight(1f).testTag("detail_open_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open")
                            }
                        } else {
                            Button(
                                onClick = { onInstallClick(apk) },
                                modifier = Modifier.weight(1f).testTag("detail_install_button"),
                            ) {
                                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (apk.installedStatus == InstallStatus.UPDATE_AVAILABLE) "Update" else "Install")
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                val fileName = Formatters.sanitizeFileName("${apk.appName}-${apk.versionName}.apk")
                                exportLauncher.launch(fileName)
                            },
                            modifier = Modifier.weight(1f).testTag("detail_export_button"),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                    }

                    if (isInstalled) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onOpenSystemInfo(apk.packageName) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("App Info")
                            }
                            OutlinedButton(
                                onClick = { onUninstallClick(apk) },
                                modifier = Modifier.weight(1f).testTag("detail_uninstall_button"),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Uninstall")
                            }
                        }
                    }
                }
            }

            // Package Metadata & Integrity
            item {
                VaultCard {
                    Text("Package Metadata", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Version", "${apk.versionName} (${apk.versionCode})")
                    KeyValueRow("Installed Version", apk.installedVersionName?.let { "$it (${apk.installedVersionCode})" } ?: "Not installed")
                    KeyValueRow("Size", Formatters.formatBytes(apk.fileSizeBytes))
                    KeyValueRow("Min SDK", Formatters.formatSdkName(apk.minSdk))
                    KeyValueRow("Target SDK", Formatters.formatSdkName(apk.targetSdk))
                    KeyValueRow("Architectures", apk.abis.joinToString(", ").ifBlank { "Pure DEX (Universal)" }, monospace = true)
                    KeyValueRow(
                        "Integrity",
                        if (apk.integrityValid) "Verified" else "Corrupted / Missing",
                    )
                    KeyValueRow(
                        "File SHA-256",
                        Formatters.formatShortHash(apk.sha256Hash, 10, 8),
                        monospace = true,
                        trailing = {
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "APK SHA-256", apk.sha256Hash)
                                    onCopyMessage("Copied SHA-256 hash")
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy SHA-256", modifier = Modifier.size(18.dp))
                            }
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            TextButton(onClick = { showCategoryMenu = true }) {
                                Text(apk.category.label)
                            }
                            DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                                AppCategory.entries.filter { it != AppCategory.ALL }.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            onSetCategory(apk.id, cat)
                                            showCategoryMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Signature Info
            item {
                VaultCard {
                    Text("Signature & Certificate", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Status", apk.signatureStatus.label)
                    KeyValueRow("Scheme", apk.signatureScheme)
                    KeyValueRow("Subject DN", apk.signatureSubject)
                    KeyValueRow("Issuer DN", apk.signatureIssuer)
                    KeyValueRow("Valid Until", Formatters.formatDateTime(apk.signatureValidUntil))
                    KeyValueRow(
                        "Cert SHA-256",
                        if (apk.signatureSha256.isNotBlank()) Formatters.formatShortHash(Formatters.formatFingerprintColon(apk.signatureSha256), 11, 8) else "Missing",
                        monospace = true,
                        trailing = if (apk.signatureSha256.isNotBlank()) {
                            {
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, "Cert SHA-256", Formatters.formatFingerprintColon(apk.signatureSha256))
                                        onCopyMessage("Copied certificate fingerprint")
                                    }
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy fingerprint", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                    )
                }
            }

            // Display Mode Override & Virtual Workspace
            item {
                VaultCard {
                    Text("Launch & Display Mode Override", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Global default: ${globalDefaultDisplay.label}. Native freeform requests depend on OS support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = apk.displayModeOverride == null,
                            onClick = { onSetDisplayOverride(apk.id, null) },
                            label = { Text("Use Global") },
                        )
                        DisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = apk.displayModeOverride == mode,
                                onClick = { onSetDisplayOverride(apk.id, mode) },
                                label = { Text(mode.shortLabel) },
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Virtual Workspace (Safe Mode)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Creates isolated metadata folders only (does not execute bytecode inside host).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { onStageVirtualWorkspace(apk) }, modifier = Modifier.testTag("detail_stage_virtual")) {
                            Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stage")
                        }
                    }
                }
            }

            // Compatibility Diagnostics
            if (compatReport != null) {
                item {
                    VaultCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Compatibility Diagnostics", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                text = "Score ${compatReport.score}/100",
                                containerColor = if (compatReport.nativeInstallReady) vaultColors.verifiedContainer else vaultColors.cautionContainer,
                                contentColor = if (compatReport.nativeInstallReady) vaultColors.onVerifiedContainer else vaultColors.onCautionContainer,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        compatReport.checks.forEach { check ->
                            val icon = when (check.status) {
                                DiagnosticStatus.PASS -> Icons.Filled.CheckCircle
                                DiagnosticStatus.WARN -> Icons.Filled.Warning
                                DiagnosticStatus.BLOCKED -> Icons.Filled.Error
                            }
                            val tint = when (check.status) {
                                DiagnosticStatus.PASS -> vaultColors.verified
                                DiagnosticStatus.WARN -> vaultColors.caution
                                DiagnosticStatus.BLOCKED -> MaterialTheme.colorScheme.error
                            }
                            Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(check.title, style = MaterialTheme.typography.titleSmall)
                                    Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Declared Permissions
            item {
                VaultCard {
                    Text("Requested Permissions (${apk.permissions.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (apk.permissions.isEmpty()) {
                        Text("No runtime or install-time permissions declared.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        apk.permissions.take(40).forEach { perm ->
                            Text(
                                text = perm.removePrefix("android.permission."),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                        if (apk.permissions.size > 40) {
                            Text(
                                "+ ${apk.permissions.size - 40} more permission(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Package History
            if (history.isNotEmpty()) {
                item {
                    VaultCard {
                        Text("Package Activity Log", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        history.take(10).forEach { record ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(record.eventType.label, style = MaterialTheme.typography.titleSmall)
                                    Text(record.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(Formatters.formatRelativeTime(record.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showDeleteConfirm && apk != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove from Vault?") },
            text = {
                Text("Deletes the vaulted APK copy (${Formatters.formatBytes(apk.fileSizeBytes)}) and cached icon from APK Vault. This does not uninstall the app from Android.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteFromVault(apk)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
