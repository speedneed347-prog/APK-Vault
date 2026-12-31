package com.example.domain.model

import com.example.ui.theme.ThemeMode

enum class ExecutionMode(val label: String, val shortLabel: String) {
    NATIVE("Native Android Install", "Native"),
    VIRTUAL_STAGED("Virtual Workspace (Staged)", "Virtual"),
}

enum class DisplayMode(val label: String, val shortLabel: String) {
    FULL_SCREEN("Full Screen", "Full Screen"),
    FLOATING_WINDOW("Floating / Freeform Window", "Windowed"),
    ASK_EVERY_TIME("Ask Every Time", "Ask"),
}

enum class InstallStatus(val label: String) {
    NOT_INSTALLED("Not Installed"),
    INSTALLED("Installed"),
    UPDATE_AVAILABLE("Update Available"),
    DOWNGRADE("Older Version"),
    SIGNATURE_MISMATCH("Signature Mismatch"),
    CORRUPTED("Corrupted"),
}

enum class HistoryEventType(val label: String) {
    IMPORTED("Imported"),
    INSTALLED("Installed"),
    UPDATED("Updated"),
    UNINSTALLED("Uninstalled"),
    LAUNCHED("Launched"),
    EXPORTED("Exported"),
    VERIFIED("Integrity Verified"),
    VIRTUAL_PROFILE_RESET("Profile Reset"),
    DELETED("Removed"),
    ERROR("Error"),
}

enum class AppCategory(val label: String) {
    ALL("All"),
    UTILITIES("Utilities"),
    GAMES("Games"),
    PRODUCTIVITY("Productivity"),
    MEDIA("Media"),
    DEVELOPER("Developer"),
    COMMUNICATION("Communication"),
    OTHER("Other"),
}

enum class SortOption(val label: String) {
    RECENT_IMPORT("Recently Imported"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    SIZE_DESC("Largest Size"),
    RECENT_OPEN("Recently Opened"),
    INSTALL_STATUS("Install Status"),
}

enum class LibraryFilter(val label: String) {
    ALL("All APKs"),
    INSTALLED("Installed"),
    NOT_INSTALLED("Not Installed"),
    UPDATES("Updates"),
    SPLIT("Split APKs"),
    CONFLICTS("Conflicts"),
}

enum class SignatureStatus(val label: String) {
    VERIFIED_CERT("Certificate Present"),
    UNSIGNED("Unsigned / Missing"),
    CONFLICT("Signer Mismatch"),
    UNREADABLE("Unreadable"),
}

data class ApkSignatureInfo(
    val sha256Fingerprint: String,
    val subjectDn: String,
    val issuerDn: String,
    val validFromMillis: Long,
    val validUntilMillis: Long,
    val signatureScheme: String,
    val isDebugSigned: Boolean,
    val status: SignatureStatus,
)

data class VaultApk(
    val id: Long = 0,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val storedFilePath: String,
    val splitFilePaths: List<String> = emptyList(),
    val isSplitBundle: Boolean = false,
    val iconPath: String? = null,
    val abis: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val signatureSha256: String = "",
    val signatureSubject: String = "",
    val signatureIssuer: String = "",
    val signatureScheme: String = "Unknown",
    val signatureValidUntil: Long = 0L,
    val isDebugSigned: Boolean = false,
    val signatureStatus: SignatureStatus = SignatureStatus.UNREADABLE,
    val category: AppCategory = AppCategory.OTHER,
    val executionMode: ExecutionMode = ExecutionMode.NATIVE,
    val displayModeOverride: DisplayMode? = null,
    val installedStatus: InstallStatus = InstallStatus.NOT_INSTALLED,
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

data class HistoryRecord(
    val id: Long = 0,
    val apkId: Long? = null,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val eventType: HistoryEventType,
    val message: String,
    val errorCode: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

data class VirtualProfile(
    val packageName: String,
    val appName: String,
    val workspacePath: String,
    val dataSizeBytes: Long = 0L,
    val cacheSizeBytes: Long = 0L,
    val isolatedPrefsEnabled: Boolean = true,
    val backupEnabled: Boolean = false,
    val displayMode: DisplayMode = DisplayMode.FULL_SCREEN,
    val compatibilityScore: Int = 0,
    val compatibilitySummary: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class VaultSettings(
    val defaultExecutionMode: ExecutionMode = ExecutionMode.NATIVE,
    val defaultDisplayMode: DisplayMode = DisplayMode.FULL_SCREEN,
    val confirmBeforeInstall: Boolean = true,
    val verifySha256OnInstall: Boolean = true,
    val strictSignatureCheck: Boolean = true,
    val autoBackupMetadata: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val notificationsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val showCompatibilityWarnings: Boolean = true,
)

data class StorageReport(
    val deviceTotalBytes: Long,
    val deviceAvailableBytes: Long,
    val vaultApksBytes: Long,
    val iconsCacheBytes: Long,
    val virtualProfilesBytes: Long,
    val databaseBytes: Long,
    val apkFileCount: Int,
    val orphanFileCount: Int,
)

data class ImportCandidate(
    val uriString: String,
    val originalFileName: String,
    val tempFilePath: String,
    val splitTempPaths: List<String> = emptyList(),
    val isSplitBundle: Boolean = false,
    val packageName: String = "",
    val appName: String = "",
    val versionName: String = "",
    val versionCode: Long = 0L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val abis: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val signatureInfo: ApkSignatureInfo? = null,
    val iconPath: String? = null,
    val isValid: Boolean = false,
    val errorMessage: String? = null,
    val warningMessage: String? = null,
    val isDuplicate: Boolean = false,
    val existingApkId: Long? = null,
    val existingVersionCode: Long? = null,
    val hasVersionConflict: Boolean = false,
    val hasSignatureConflict: Boolean = false,
    val abiCompatible: Boolean = true,
    val sdkCompatible: Boolean = true,
)

data class ActiveLaunchSession(
    val packageName: String,
    val appName: String,
    val launchMode: DisplayMode,
    val launchedAt: Long,
    val notes: String,
)
