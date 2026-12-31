package com.example.virtualization.api

import com.example.domain.model.DisplayMode
import com.example.domain.model.VaultApk
import com.example.domain.model.VirtualProfile

enum class EngineAvailability(val label: String) {
    AVAILABLE("Available"),
    PARTIAL_METADATA_ONLY("Metadata & Diagnostics Only"),
    UNAVAILABLE_SAFE_MODE("Execution Unavailable (Safe Mode)"),
}

enum class DiagnosticStatus {
    PASS, WARN, BLOCKED
}

data class DiagnosticCheck(
    val id: String,
    val title: String,
    val status: DiagnosticStatus,
    val detail: String,
    val recommendation: String,
)

data class EvaluatedFramework(
    val name: String,
    val license: String,
    val androidSupport: String,
    val requiresHiddenApis: Boolean,
    val playPolicyCompliant: Boolean,
    val verdict: String,
)

data class VirtualModuleStatus(
    val moduleName: String,
    val responsibility: String,
    val backedByRealRuntime: Boolean,
    val statusLabel: String,
)

data class CompatibilityReport(
    val packageName: String,
    val score: Int,
    val nativeInstallReady: Boolean,
    val hostVirtualizationSupported: Boolean,
    val summary: String,
    val checks: List<DiagnosticCheck>,
)

data class DeviceVirtualizationReport(
    val availability: EngineAvailability,
    val androidApiLevel: Int,
    val androidRelease: String,
    val supportedAbis: List<String>,
    val supportsFreeformWindows: Boolean,
    val hasPlayServicesInstalled: Boolean,
    val hasManageVirtualMachinePerm: Boolean,
    val checks: List<DiagnosticCheck>,
    val frameworksEvaluated: List<EvaluatedFramework>,
    val modules: List<VirtualModuleStatus>,
    val technicalSummary: String,
)

interface VirtualAppManager {
    val availability: EngineAvailability
    suspend fun registerWorkspace(apk: VaultApk): Result<VirtualProfile>
    suspend fun removeWorkspace(packageName: String): Result<Unit>
    suspend fun launchVirtualApp(packageName: String, displayMode: DisplayMode): Result<Unit>
}

interface VirtualPackageManager {
    suspend fun isRegistered(packageName: String): Boolean
    suspend fun listRegisteredPackages(): List<String>
    suspend fun parseCompatibility(apk: VaultApk): CompatibilityReport
}

interface VirtualProcessManager {
    fun activeProcessCount(): Int
    fun listRunningProcessNames(): List<String>
    fun stopProcess(packageName: String): Result<Unit>
}

interface VirtualActivityManager {
    fun supportsWindowedRendering(): Boolean
    fun supportsMultiInstance(): Boolean
    fun openActivityInMode(packageName: String, mode: DisplayMode): Result<Unit>
}

interface VirtualStorageManager {
    suspend fun getWorkspaceSizeBytes(packageName: String): Pair<Long, Long> // data, cache
    suspend fun clearWorkspaceCache(packageName: String): Result<Long>
    suspend fun resetWorkspaceData(packageName: String): Result<Unit>
    fun getWorkspacePath(packageName: String): String
}

interface VirtualPermissionManager {
    fun inspectDeclaredPermissions(apk: VaultApk): List<String>
    fun hasPrivilegedVirtualizationAccess(): Boolean
}

interface VirtualAppLifecycleManager {
    fun currentState(packageName: String): String
    suspend fun terminateAll(): Result<Unit>
}

interface VirtualCompatibilityManager {
    fun generateDeviceReport(): DeviceVirtualizationReport
    fun assessApk(apk: VaultApk): CompatibilityReport
}

interface VirtualizationEngine {
    val appManager: VirtualAppManager
    val packageManager: VirtualPackageManager
    val processManager: VirtualProcessManager
    val activityManager: VirtualActivityManager
    val storageManager: VirtualStorageManager
    val permissionManager: VirtualPermissionManager
    val lifecycleManager: VirtualAppLifecycleManager
    val compatibilityManager: VirtualCompatibilityManager
    val availability: EngineAvailability
    val engineName: String
}
