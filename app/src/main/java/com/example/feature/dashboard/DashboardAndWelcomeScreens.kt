package com.example.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.ui.AppIconThumbnail
import com.example.core.ui.EmptyVaultView
import com.example.core.ui.InstallStatusPill
import com.example.core.ui.SafeModeBadge
import com.example.core.ui.SectionHeader
import com.example.core.ui.StatusPill
import com.example.core.ui.VaultCard
import com.example.core.ui.VaultMetricCard
import com.example.domain.model.HistoryRecord
import com.example.domain.model.InstallStatus
import com.example.domain.model.StorageReport
import com.example.domain.model.VaultApk
import com.example.feature.VaultUiStats
import com.example.ui.theme.LocalVaultColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.85f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "splash_alpha",
    )
    LaunchedEffect(Unit) {
        started = true
        delay(850L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.scale(scale).alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "APK Vault",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "APK Vault",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "VERIFIED PACKAGE & RUNTIME MANAGER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_vault_hero)
    } else null
    val vaultColors = LocalVaultColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_vault_hero,
                    contentDescription = "APK Vault crystalline storage illustration",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
                            )
                        )
                )
                StatusPill(
                    text = "v1.0 • Safe Architecture",
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    icon = Icons.Filled.VerifiedUser,
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "Your Personal\nAndroid APK Vault",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Import, verify, organize, install, and audit your APK and split bundle packages with real Android PackageInstaller APIs and honest virtualization diagnostics.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            WelcomeFeatureRow(
                icon = Icons.Filled.VerifiedUser,
                accent = vaultColors.verified,
                title = "Real SHA-256 & Signature Inspection",
                subtitle = "Validates ZIP structure, extracts X.509 certificates, and detects duplicates or version conflicts before installation.",
            )
            Spacer(Modifier.height(12.dp))
            WelcomeFeatureRow(
                icon = Icons.Filled.SystemUpdateAlt,
                accent = MaterialTheme.colorScheme.primary,
                title = "Native PackageInstaller (Single & Split)",
                subtitle = "Uses official Android install sessions with user confirmation, ABI checks, and freeform window launch options.",
            )
            Spacer(Modifier.height(12.dp))
            WelcomeFeatureRow(
                icon = Icons.Filled.Memory,
                accent = vaultColors.caution,
                title = "Honest Virtualization Diagnostics",
                subtitle = "Includes modular virtualization APIs and real device compatibility checks. Host-process hooking is disabled for OS safety.",
            )
        }

        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onGetStarted,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("welcome_get_started"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Enter APK Vault", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
) {
    VaultCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DashboardScreen(
    apks: List<VaultApk>,
    stats: VaultUiStats,
    storageReport: StorageReport?,
    recentHistory: List<HistoryRecord>,
    onImportClick: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVirtual: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onApkClick: (Long) -> Unit,
    onRefresh: () -> Unit,
) {
    val vaultColors = LocalVaultColors.current
    val recentlyImported = remember(apks) { apks.sortedByDescending { it.importedAt }.take(6) }
    val recentlyOpened = remember(apks) { apks.filter { it.lastOpenedAt != null }.sortedByDescending { it.lastOpenedAt }.take(4) }
    val updatesAvailable = remember(apks) { apks.filter { it.installedStatus == InstallStatus.UPDATE_AVAILABLE } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "APK Vault",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Native PackageInstaller • Safe Diagnostics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("dashboard_refresh")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh installed status")
                    }
                    IconButton(onClick = onOpenSecurity, modifier = Modifier.testTag("dashboard_security")) {
                        Icon(Icons.Filled.Security, contentDescription = "Security Center", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Primary Metrics 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    VaultMetricCard(
                        label = "Vaulted APKs",
                        value = stats.totalApks.toString(),
                        subtitle = if (stats.updatesCount > 0) "${stats.updatesCount} update(s)" else "Verified store",
                        icon = Icons.Filled.Inventory2,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).testTag("metric_total_apks"),
                        onClick = onOpenLibrary,
                    )
                    VaultMetricCard(
                        label = "Installed Apps",
                        value = stats.installedCount.toString(),
                        subtitle = "Native OS UID",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = vaultColors.verified,
                        modifier = Modifier.weight(1f).testTag("metric_installed"),
                        onClick = onOpenLibrary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    VaultMetricCard(
                        label = "Virtual Profiles",
                        value = stats.virtualWorkspaceCount.toString(),
                        subtitle = "Metadata only",
                        icon = Icons.Filled.Memory,
                        accentColor = vaultColors.caution,
                        modifier = Modifier.weight(1f).testTag("metric_virtual"),
                        onClick = onOpenVirtual,
                    )
                    VaultMetricCard(
                        label = "Free Storage",
                        value = storageReport?.let { Formatters.formatBytes(it.deviceAvailableBytes) } ?: "—",
                        subtitle = storageReport?.let { "Vault: ${Formatters.formatBytes(it.vaultApksBytes)}" } ?: "Scanning",
                        icon = Icons.Filled.Storage,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).testTag("metric_storage"),
                        onClick = onOpenStorage,
                    )
                }
            }
        }

        // Quick Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onImportClick,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_import_button"),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import APK", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenVirtual,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_virtual_button"),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Engine Status", maxLines = 1)
                }
            }
        }

        // Virtualization Honest Status Banner
        item {
            VaultCard(
                containerColor = vaultColors.cautionContainer.copy(alpha = 0.45f),
                borderColor = vaultColors.caution.copy(alpha = 0.45f),
                onClick = onOpenDiagnostics,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafeModeBadge("Safe Mode")
                    Text(
                        text = "Feasibility Report",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Native PackageInstaller is active for full OS-isolated installs. Host-process APK virtualization is disabled on Android 12–17 to avoid unsafe hidden APIs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Updates Available banner
        if (updatesAvailable.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Updates Available (${updatesAvailable.size})", "Library", onOpenLibrary)
                    updatesAvailable.take(3).forEach { apk ->
                        DashboardCompactApkRow(apk = apk, onClick = { onApkClick(apk.id) })
                    }
                }
            }
        }

        // App Grid / Empty State
        if (apks.isEmpty()) {
            item {
                VaultCard {
                    EmptyVaultView(
                        title = "Vault Is Empty",
                        description = "Import your own APK, APKS, or XAPK files using the Android Storage Access Framework. Every file is SHA-256 verified and signature-inspected.",
                        actionLabel = "Import First APK",
                        onAction = onImportClick,
                    )
                }
            }
        } else {
            item {
                SectionHeader("Recently Imported", "View All", onOpenLibrary)
            }
            item {
                val rows = recentlyImported.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { apk ->
                                DashboardGridApkCard(
                                    apk = apk,
                                    onClick = { onApkClick(apk.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Recently Opened Horizontal Row
        if (recentlyOpened.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Recently Opened")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentlyOpened, key = { it.id }) { apk ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(148.dp)
                                    .clickable { onApkClick(apk.id) },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    AppIconThumbnail(apk.iconPath, apk.appName, size = 40.dp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(apk.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = apk.lastOpenedAt?.let { Formatters.formatRelativeTime(it) } ?: "Never",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Activity History
        if (recentHistory.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Recent Activity", "Full Log", onOpenHistory)
                    VaultCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        recentHistory.take(4).forEachIndexed { idx, record ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.eventType.label} • ${record.appName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = record.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatRelativeTime(record.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun DashboardGridApkCard(
    apk: VaultApk,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VaultCard(
        modifier = modifier.testTag("dashboard_apk_card_${apk.id}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            AppIconThumbnail(apk.iconPath, apk.appName, size = 44.dp)
            if (apk.isSplitBundle) {
                StatusPill(
                    text = "SPLIT",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = apk.appName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "v${apk.versionName} • ${Formatters.formatBytes(apk.fileSizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        InstallStatusPill(apk.installedStatus)
    }
}

@Composable
private fun DashboardCompactApkRow(apk: VaultApk, onClick: () -> Unit) {
    VaultCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIconThumbnail(apk.iconPath, apk.appName, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(apk.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${apk.installedVersionName ?: "?"} → v${apk.versionName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            InstallStatusPill(apk.installedStatus)
        }
    }
}
