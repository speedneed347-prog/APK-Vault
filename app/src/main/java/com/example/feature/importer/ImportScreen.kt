package com.example.feature.importer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.ui.AppIconThumbnail
import com.example.core.ui.KeyValueRow
import com.example.core.ui.StatusPill
import com.example.core.ui.VaultCard
import com.example.domain.model.ImportCandidate
import com.example.ui.theme.LocalVaultColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportScreen(
    candidates: List<ImportCandidate>,
    isInspecting: Boolean,
    onPickFiles: (List<Uri>) -> Unit,
    onCommitCandidate: (ImportCandidate) -> Unit,
    onCommitAll: () -> Unit,
    onDismissCandidate: (ImportCandidate) -> Unit,
    onClearAll: () -> Unit,
    onOpenExisting: (Long) -> Unit,
) {
    val vaultColors = LocalVaultColors.current
    val safMultiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onPickFiles(uris)
    }

    val validNewCount = candidates.count { it.isValid && !it.isDuplicate }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Import Packages", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Storage Access Framework • Real ZIP, SHA-256 & X.509 validation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // SAF Picker Card
        item {
            VaultCard(
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text("Select APK or Split Bundle", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Supports single .apk files, multiple selections, and .apks / .xapk / .zip split package bundles. Every file is inspected before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            safMultiLauncher.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/zip",
                                    "application/octet-stream",
                                    "*/*",
                                )
                            )
                        },
                        enabled = !isInspecting,
                        modifier = Modifier.weight(1f).testTag("import_pick_files"),
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick APK(s)")
                    }
                    FilledTonalButton(
                        onClick = {
                            safMultiLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream",
                                    "*/*",
                                )
                            )
                        },
                        enabled = !isInspecting,
                        modifier = Modifier.weight(1f).testTag("import_pick_bundle"),
                    ) {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Split Bundle")
                    }
                }
            }
        }

        if (isInspecting) {
            item {
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Column {
                            Text("Inspecting Package Structure…", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Computing SHA-256 hash, reading manifest, ABIs, permissions, and signing certificate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (candidates.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Inspection Queue (${candidates.size})", style = MaterialTheme.typography.titleMedium)
                    Row {
                        if (validNewCount > 1) {
                            TextButton(onClick = onCommitAll, modifier = Modifier.testTag("import_all_valid")) {
                                Text("Save All ($validNewCount)")
                            }
                        }
                        TextButton(onClick = onClearAll) {
                            Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            items(candidates, key = { "${it.uriString}_${it.tempFilePath}" }) { candidate ->
                VaultCard(
                    borderColor = when {
                        !candidate.isValid -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        candidate.hasSignatureConflict -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                        candidate.isDuplicate -> vaultColors.caution.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        if (candidate.isValid) {
                            AppIconThumbnail(candidate.iconPath, candidate.appName, size = 48.dp)
                        } else {
                            Icon(
                                Icons.Filled.Error,
                                contentDescription = "Invalid APK",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (candidate.isValid) candidate.appName else candidate.originalFileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (candidate.isValid) candidate.packageName else candidate.errorMessage ?: "Invalid APK",
                                style = if (candidate.isValid) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                                color = if (candidate.isValid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                        }
                        IconButton(onClick = { onDismissCandidate(candidate) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss candidate", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (candidate.isValid) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (candidate.isSplitBundle) {
                                StatusPill(
                                    text = "Split (${candidate.splitTempPaths.size + 1} APKs)",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            if (candidate.isDuplicate) {
                                StatusPill(
                                    text = "Duplicate",
                                    containerColor = vaultColors.cautionContainer,
                                    contentColor = vaultColors.onCautionContainer,
                                    icon = Icons.Filled.Warning,
                                )
                            }
                            if (candidate.hasVersionConflict) {
                                StatusPill(
                                    text = "Version Conflict",
                                    containerColor = vaultColors.cautionContainer,
                                    contentColor = vaultColors.onCautionContainer,
                                    icon = Icons.Filled.Warning,
                                )
                            }
                            if (candidate.hasSignatureConflict) {
                                StatusPill(
                                    text = "Signer Mismatch",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    icon = Icons.Filled.Error,
                                )
                            }
                            if (candidate.abiCompatible && candidate.sdkCompatible && !candidate.hasSignatureConflict) {
                                StatusPill(
                                    text = "Verified Structure",
                                    containerColor = vaultColors.verifiedContainer,
                                    contentColor = vaultColors.onVerifiedContainer,
                                    icon = Icons.Filled.VerifiedUser,
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        KeyValueRow("Version", "${candidate.versionName} (${candidate.versionCode})")
                        KeyValueRow("Size", Formatters.formatBytes(candidate.fileSizeBytes))
                        KeyValueRow("SDK", "min ${candidate.minSdk} / target ${candidate.targetSdk}")
                        KeyValueRow("ABIs", candidate.abis.joinToString(", ").ifBlank { "Pure DEX" }, monospace = true)
                        KeyValueRow("SHA-256", Formatters.formatShortHash(candidate.sha256Hash, 10, 8), monospace = true)
                        KeyValueRow("Certificate", candidate.signatureInfo?.status?.label ?: "Unknown")

                        if (!candidate.warningMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = candidate.warningMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = vaultColors.caution,
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (candidate.isDuplicate && candidate.existingApkId != null) {
                                OutlinedButton(
                                    onClick = { onOpenExisting(candidate.existingApkId) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Open Existing")
                                }
                            } else {
                                Button(
                                    onClick = { onCommitCandidate(candidate) },
                                    modifier = Modifier.weight(1f).testTag("commit_candidate_button"),
                                ) {
                                    Text(if (candidate.hasVersionConflict) "Save Version" else "Save to Vault")
                                }
                            }
                        }
                    }
                }
            }
        } else if (!isInspecting) {
            item {
                VaultCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Text("Security Gate Checklist", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Validates ZIP integrity & AndroidManifest.xml\n" +
                            "• Blocks zip-slip path traversal inside split bundles\n" +
                            "• Computes streaming SHA-256 digest before saving\n" +
                            "• Inspects X.509 signing certificate & debug keys\n" +
                            "• Flags duplicates, version conflicts, and signer mismatches\n" +
                            "• Never installs APKs silently without your confirmation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
