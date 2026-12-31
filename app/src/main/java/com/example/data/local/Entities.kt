package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vault_apks",
    indices = [Index(value = ["sha256Hash"], unique = true), Index(value = ["packageName"])],
)
data class VaultApkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val storedFilePath: String,
    val splitFilePathsRaw: String = "",
    val isSplitBundle: Boolean = false,
    val iconPath: String? = null,
    val abisRaw: String = "",
    val permissionsRaw: String = "",
    val signatureSha256: String = "",
    val signatureSubject: String = "",
    val signatureIssuer: String = "",
    val signatureScheme: String = "Unknown",
    val signatureValidUntil: Long = 0L,
    val isDebugSigned: Boolean = false,
    val signatureStatus: String = "UNREADABLE",
    val category: String = "OTHER",
    val executionMode: String = "NATIVE",
    val displayModeOverride: String? = null,
    val installedStatus: String = "NOT_INSTALLED",
    val installedVersionName: String? = null,
    val installedVersionCode: Long? = null,
    val installedCertSha256: String? = null,
    val importedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null,
    val lastVerifiedAt: Long? = null,
    val integrityValid: Boolean = true,
    val originalFileName: String = "",
    val compatibilityNotes: String = "",
)

@Entity(
    tableName = "install_history",
    indices = [Index(value = ["packageName"]), Index(value = ["timestamp"])],
)
data class InstallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val apkId: Long? = null,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val eventType: String,
    val message: String,
    val errorCode: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "virtual_profiles")
data class VirtualProfileEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val workspacePath: String,
    val dataSizeBytes: Long = 0L,
    val cacheSizeBytes: Long = 0L,
    val isolatedPrefsEnabled: Boolean = true,
    val backupEnabled: Boolean = false,
    val displayMode: String = "FULL_SCREEN",
    val compatibilityScore: Int = 0,
    val compatibilitySummary: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
