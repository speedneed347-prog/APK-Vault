package com.example.virtualization.runtime

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.Formatters
import com.example.data.local.VirtualProfileDao
import com.example.data.local.VirtualProfileEntity
import com.example.domain.model.DisplayMode
import com.example.domain.model.SignatureStatus
import com.example.domain.model.VaultApk
import com.example.domain.model.VirtualProfile
import com.example.virtualization.api.CompatibilityReport
import com.example.virtualization.api.DeviceVirtualizationReport
import com.example.virtualization.api.DiagnosticCheck
import com.example.virtualization.api.DiagnosticStatus
import com.example.virtualization.api.EngineAvailability
import com.example.virtualization.api.EvaluatedFramework
import com.example.virtualization.api.VirtualActivityManager
import com.example.virtualization.api.VirtualAppLifecycleManager
import com.example.virtualization.api.VirtualAppManager
import com.example.virtualization.api.VirtualCompatibilityManager
import com.example.virtualization.api.VirtualModuleStatus
import com.example.virtualization.api.VirtualPackageManager
import com.example.virtualization.api.VirtualPermissionManager
import com.example.virtualization.api.VirtualProcessManager
import com.example.virtualization.api.VirtualStorageManager
import com.example.virtualization.api.VirtualizationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Honest, non-simulated VirtualizationEngine implementation.
 *
 * Host-process execution of arbitrary APKs requires either hidden-API reflection/native hooking
 * (blocked on Android 12–17 and unsafe/non-compliant) or privileged system permissions
 * (`MANAGE_VIRTUAL_MACHINE` for AVF/pKVM). This runtime therefore:
 *  - Manages REAL isolated metadata/staging directories (`filesDir/virtual_envs/<pkg>/`)
 *  - Runs REAL device & APK compatibility diagnostics
 *  - Refuses to fake execution, fake windows, or bypass Android security boundaries.
 */
class FeasibilityVirtualizationEngine(
    private val context: Context,
    private val virtualProfileDao: VirtualProfileDao,
) : VirtualizationEngine {

    override val availability: EngineAvailability = EngineAvailability.UNAVAILABLE_SAFE_MODE
    override val engineName: String = "Safe-Mode Diagnostics & Workspace Runtime"

    private val workspaceRoot: File
        get() = File(context.filesDir, "virtual_envs").apply { mkdirs() }

    private fun safePackageDir(packageName: String): File {
        val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val target = File(workspaceRoot, safeName)
        val rootCanonical = workspaceRoot.canonicalPath + File.separator
        check(target.canonicalPath.startsWith(rootCanonical)) { "Invalid workspace path" }
        return target
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    override val compatibilityManager: VirtualCompatibilityManager = object : VirtualCompatibilityManager {
        override fun generateDeviceReport(): DeviceVirtualizationReport {
            val api = Build.VERSION.SDK_INT
            val abis = Build.SUPPORTED_ABIS?.toList() ?: emptyList()
            val freeform = context.packageManager.hasSystemFeature("android.software.freeform_window_management")
            val hasGms = runCatching {
                context.packageManager.getPackageInfo("com.google.android.gms", 0)
                true
            }.getOrDefault(false)
            val hasAvfPerm = context.checkSelfPermission("android.permission.MANAGE_VIRTUAL_MACHINE") ==
                PackageManager.PERMISSION_GRANTED

            val checks = listOf(
                DiagnosticCheck(
                    id = "api_level",
                    title = "Android Version & Non-SDK Restrictions",
                    status = if (api >= Build.VERSION_CODES.P) DiagnosticStatus.BLOCKED else DiagnosticStatus.WARN,
                    detail = "Running ${Formatters.formatSdkName(api)}. Android 9+ enforces hidden-API blocklists; Android 12–17 adds PhantomProcessKiller and stricter binder/SELinux isolation.",
                    recommendation = "Use Native Android Install (PackageInstaller) for reliable, policy-compliant execution.",
                ),
                DiagnosticCheck(
                    id = "dcl_wx",
                    title = "Dynamic Code Loading (Android 14+ W^X)",
                    status = if (api >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) DiagnosticStatus.BLOCKED else DiagnosticStatus.WARN,
                    detail = "API 34+ rejects writable DEX/JAR dynamic loads and Play policy prohibits external executable code loading.",
                    recommendation = "Do not load external APK bytecode inside the host process.",
                ),
                DiagnosticCheck(
                    id = "avf_kvm",
                    title = "Android Virtualization Framework (pKVM)",
                    status = if (hasAvfPerm) DiagnosticStatus.PASS else DiagnosticStatus.BLOCKED,
                    detail = if (hasAvfPerm) {
                        "Device grants MANAGE_VIRTUAL_MACHINE (rare privileged/system context)."
                    } else {
                        "Standard user apps do not hold privileged MANAGE_VIRTUAL_MACHINE permission required for protected KVM guests."
                    },
                    recommendation = "AVF requires system/OEM signing or rooted developer configurations.",
                ),
                DiagnosticCheck(
                    id = "abi_support",
                    title = "Device CPU Architectures",
                    status = if (abis.isNotEmpty()) DiagnosticStatus.PASS else DiagnosticStatus.WARN,
                    detail = "Supported ABIs: ${abis.joinToString(", ").ifBlank { "Unknown" }}.",
                    recommendation = "Ensure imported APKs include matching native lib/<abi>/ binaries or pure DEX.",
                ),
                DiagnosticCheck(
                    id = "freeform",
                    title = "Native Freeform Multi-Window",
                    status = if (freeform) DiagnosticStatus.PASS else DiagnosticStatus.WARN,
                    detail = if (freeform) {
                        "Device advertises android.software.freeform_window_management."
                    } else {
                        "Device does not advertise freeform window feature. Native launches default to full-screen."
                    },
                    recommendation = if (freeform) {
                        "Select Floating / Freeform Window mode in Settings to pass ActivityOptions launch bounds."
                    } else {
                        "On supported Android 10+ devices, Developer Options → 'Enable freeform windows' may allow resizing."
                    },
                ),
                DiagnosticCheck(
                    id = "gms",
                    title = "Google Play Services",
                    status = if (hasGms) DiagnosticStatus.PASS else DiagnosticStatus.WARN,
                    detail = if (hasGms) {
                        "Google Play Services detected on host OS (available natively; not guaranteed inside virtualized clones)."
                    } else {
                        "Google Play Services not detected on this device."
                    },
                    recommendation = "Apps relying on GMS, SafetyNet/Play Integrity, or Push require native OS installation.",
                ),
            )

            val frameworks = listOf(
                EvaluatedFramework(
                    name = "VirtualApp (legacy OSS)",
                    license = "GPL-3.0 (commercial closed-source v2+)",
                    androidSupport = "Up to Android 10–11 reliably",
                    requiresHiddenApis = true,
                    playPolicyCompliant = false,
                    verdict = "Rejected: requires hidden API bypasses, native libc hooks, and breaks on Android 12–17.",
                ),
                EvaluatedFramework(
                    name = "BlackBox / Pine / SandHook",
                    license = "Apache-2.0 / GPL variants",
                    androidSupport = "Unmaintained for API 35–37",
                    requiresHiddenApis = true,
                    playPolicyCompliant = false,
                    verdict = "Rejected: relies on runtime hooking and hidden binder/ActivityThread proxies.",
                ),
                EvaluatedFramework(
                    name = "DroidPlugin",
                    license = "LGPL-3.0",
                    androidSupport = "Legacy (Android 4.x–8.x)",
                    requiresHiddenApis = true,
                    playPolicyCompliant = false,
                    verdict = "Rejected: archived and incompatible with modern Android storage/SELinux.",
                ),
                EvaluatedFramework(
                    name = "Android Virtualization Framework (AVF/pKVM)",
                    license = "Apache-2.0 (AOSP System API)",
                    androidSupport = "Android 13+ (Pixel/supported SoC)",
                    requiresHiddenApis = false,
                    playPolicyCompliant = true,
                    verdict = "Unavailable to normal apps: requires privileged MANAGE_VIRTUAL_MACHINE permission.",
                ),
                EvaluatedFramework(
                    name = "Android Work Profile (Managed Profile)",
                    license = "Apache-2.0 (Official OS Sandbox)",
                    androidSupport = "Android 7.0+ (Full OS UID isolation)",
                    requiresHiddenApis = false,
                    playPolicyCompliant = true,
                    verdict = "Recommended OS-native isolation alternative (requires separate DPC/Work Profile setup).",
                ),
            )

            val modules = listOf(
                VirtualModuleStatus("VirtualAppManager", "Workspace lifecycle & metadata", false, "Metadata Only"),
                VirtualModuleStatus("VirtualPackageManager", "APK parsing & compatibility check", true, "Active (Diagnostics)"),
                VirtualModuleStatus("VirtualProcessManager", "Host-process guest PID execution", false, "Unavailable"),
                VirtualModuleStatus("VirtualActivityManager", "In-app window/activity rendering", false, "Unavailable"),
                VirtualModuleStatus("VirtualStorageManager", "Isolated per-app staging folders", true, "Active (Workspace)"),
                VirtualModuleStatus("VirtualPermissionManager", "Manifest permission inspection", true, "Active (Read-Only)"),
                VirtualModuleStatus("VirtualAppLifecycleManager", "Guest process lifecycle hooks", false, "Unavailable"),
                VirtualModuleStatus("VirtualCompatibilityManager", "Device/ABI/SDK/policy assessment", true, "Active"),
            )

            return DeviceVirtualizationReport(
                availability = EngineAvailability.UNAVAILABLE_SAFE_MODE,
                androidApiLevel = api,
                androidRelease = Build.VERSION.RELEASE ?: "Unknown",
                supportedAbis = abis,
                supportsFreeformWindows = freeform,
                hasPlayServicesInstalled = hasGms,
                hasManageVirtualMachinePerm = hasAvfPerm,
                checks = checks,
                frameworksEvaluated = frameworks,
                modules = modules,
                technicalSummary = "Arbitrary APK execution inside the APK Vault host process is intentionally disabled because " +
                    "no safe, license-clean, Play-compliant, non-hidden-API virtualization runtime supports Android 12–17 " +
                    "without root or privileged system permissions. Native Android PackageInstaller provides real OS-isolated execution.",
            )
        }

        override fun assessApk(apk: VaultApk): CompatibilityReport {
            val checks = mutableListOf<DiagnosticCheck>()
            var score = 100
            val deviceAbis = Build.SUPPORTED_ABIS ?: emptyArray()
            val abiOk = Formatters.checkAbiCompatibility(apk.abis, deviceAbis)
            val sdkOk = apk.minSdk <= Build.VERSION.SDK_INT

            checks.add(
                DiagnosticCheck(
                    id = "sdk",
                    title = "Minimum SDK Compatibility",
                    status = if (sdkOk) DiagnosticStatus.PASS else DiagnosticStatus.BLOCKED,
                    detail = "APK requires API ${apk.minSdk}; device runs API ${Build.VERSION.SDK_INT}.",
                    recommendation = if (sdkOk) "Supported natively." else "Requires a newer Android OS version.",
                )
            )
            if (!sdkOk) score -= 50

            checks.add(
                DiagnosticCheck(
                    id = "abi",
                    title = "Native ABI Match",
                    status = if (abiOk) DiagnosticStatus.PASS else DiagnosticStatus.BLOCKED,
                    detail = if (apk.abis.isEmpty()) {
                        "Pure DEX/JVM package (architecture-independent)."
                    } else {
                        "APK ABIs: ${apk.abis.joinToString()} • Device ABIs: ${deviceAbis.joinToString()}."
                    },
                    recommendation = if (abiOk) "Compatible with device CPU." else "Import a matching ABI build or full universal APK.",
                )
            )
            if (!abiOk) score -= 40

            val sigOk = apk.signatureStatus == SignatureStatus.VERIFIED_CERT
            checks.add(
                DiagnosticCheck(
                    id = "sig",
                    title = "APK Signature Verification",
                    status = if (sigOk) DiagnosticStatus.PASS else DiagnosticStatus.BLOCKED,
                    detail = "Status: ${apk.signatureStatus.label} (${apk.signatureScheme}).",
                    recommendation = if (sigOk) "Valid certificate present for OS verification." else "Android rejects unsigned or corrupted APKs.",
                )
            )
            if (!sigOk) score -= 35

            if (apk.isSplitBundle) {
                checks.add(
                    DiagnosticCheck(
                        id = "split",
                        title = "Split APK Bundle",
                        status = DiagnosticStatus.WARN,
                        detail = "Contains base APK + ${apk.splitFilePaths.size} split package(s).",
                        recommendation = "Supported via multi-write PackageInstaller session.",
                    )
                )
                score -= 5
            }

            if (apk.permissions.any { it.contains("gms", ignoreCase = true) || it.contains("BILLING") || it.contains("C2D_MESSAGE") }) {
                checks.add(
                    DiagnosticCheck(
                        id = "gms_dep",
                        title = "Possible Play Services Dependency",
                        status = DiagnosticStatus.WARN,
                        detail = "Manifest references GMS/push/billing permissions.",
                        recommendation = "Native installation provides full Play Services compatibility.",
                    )
                )
                score -= 10
            }

            checks.add(
                DiagnosticCheck(
                    id = "host_virt",
                    title = "Host-Process Virtual Execution",
                    status = DiagnosticStatus.BLOCKED,
                    detail = "Blocked safely on modern Android (hidden API & DCL restrictions).",
                    recommendation = "Install natively via PackageInstaller or stage a metadata workspace.",
                )
            )

            val finalScore = score.coerceIn(0, 100)
            val nativeReady = sdkOk && abiOk && sigOk && apk.integrityValid
            val summary = if (nativeReady) {
                "Ready for native Android PackageInstaller (Score $finalScore/100). Host-process virtualization unavailable."
            } else {
                "Compatibility issues detected (Score $finalScore/100). Review blocked checks before installing."
            }
            return CompatibilityReport(
                packageName = apk.packageName,
                score = finalScore,
                nativeInstallReady = nativeReady,
                hostVirtualizationSupported = false,
                summary = summary,
                checks = checks,
            )
        }
    }

    override val storageManager: VirtualStorageManager = object : VirtualStorageManager {
        override suspend fun getWorkspaceSizeBytes(packageName: String): Pair<Long, Long> =
            withContext(Dispatchers.IO) {
                val base = safePackageDir(packageName)
                dirSize(File(base, "data")) to dirSize(File(base, "cache"))
            }

        override suspend fun clearWorkspaceCache(packageName: String): Result<Long> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val cacheDir = File(safePackageDir(packageName), "cache")
                    val freed = dirSize(cacheDir)
                    cacheDir.deleteRecursively()
                    cacheDir.mkdirs()
                    val existing = virtualProfileDao.getByPackage(packageName)
                    if (existing != null) {
                        virtualProfileDao.upsert(
                            existing.copy(cacheSizeBytes = 0L, updatedAt = System.currentTimeMillis())
                        )
                    }
                    freed
                }
            }

        override suspend fun resetWorkspaceData(packageName: String): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = safePackageDir(packageName)
                    dir.deleteRecursively()
                    File(dir, "data").mkdirs()
                    File(dir, "cache").mkdirs()
                    File(dir, "prefs").mkdirs()
                    File(dir, "files").mkdirs()
                    val existing = virtualProfileDao.getByPackage(packageName)
                    if (existing != null) {
                        virtualProfileDao.upsert(
                            existing.copy(
                                dataSizeBytes = 0L,
                                cacheSizeBytes = 0L,
                                updatedAt = System.currentTimeMillis(),
                            )
                        )
                    }
                }
            }

        override fun getWorkspacePath(packageName: String): String = safePackageDir(packageName).absolutePath
    }

    override val packageManager: VirtualPackageManager = object : VirtualPackageManager {
        override suspend fun isRegistered(packageName: String): Boolean =
            virtualProfileDao.getByPackage(packageName) != null

        override suspend fun listRegisteredPackages(): List<String> = emptyList()

        override suspend fun parseCompatibility(apk: VaultApk): CompatibilityReport =
            compatibilityManager.assessApk(apk)
    }

    override val appManager: VirtualAppManager = object : VirtualAppManager {
        override val availability: EngineAvailability = EngineAvailability.PARTIAL_METADATA_ONLY

        override suspend fun registerWorkspace(apk: VaultApk): Result<VirtualProfile> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = safePackageDir(apk.packageName)
                    File(dir, "data").mkdirs()
                    File(dir, "cache").mkdirs()
                    File(dir, "prefs").mkdirs()
                    File(dir, "files").mkdirs()
                    val compat = compatibilityManager.assessApk(apk)
                    val metaFile = File(dir, "prefs/workspace_meta.txt")
                    metaFile.writeText(
                        "package=${apk.packageName}\n" +
                            "app=${apk.appName}\n" +
                            "version=${apk.versionName} (${apk.versionCode})\n" +
                            "sha256=${apk.sha256Hash}\n" +
                            "mode=METADATA_WORKSPACE_ONLY\n" +
                            "compatScore=${compat.score}\n"
                    )
                    val (dataSize, cacheSize) = storageManager.getWorkspaceSizeBytes(apk.packageName)
                    val now = System.currentTimeMillis()
                    val entity = VirtualProfileEntity(
                        packageName = apk.packageName,
                        appName = apk.appName,
                        workspacePath = dir.absolutePath,
                        dataSizeBytes = dataSize + dirSize(File(dir, "prefs")),
                        cacheSizeBytes = cacheSize,
                        isolatedPrefsEnabled = true,
                        backupEnabled = false,
                        displayMode = (apk.displayModeOverride ?: DisplayMode.FULL_SCREEN).name,
                        compatibilityScore = compat.score,
                        compatibilitySummary = compat.summary,
                        notes = "Staged isolated metadata directory only. Host-process APK execution is unavailable.",
                        createdAt = now,
                        updatedAt = now,
                    )
                    virtualProfileDao.upsert(entity)
                    entity.toDomain()
                }
            }

        override suspend fun removeWorkspace(packageName: String): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    safePackageDir(packageName).deleteRecursively()
                    virtualProfileDao.deleteByPackage(packageName)
                }
            }

        override suspend fun launchVirtualApp(packageName: String, displayMode: DisplayMode): Result<Unit> {
            return Result.failure(
                UnsupportedOperationException(
                    "Host-process virtualization engine is unavailable on Android ${Build.VERSION.SDK_INT}. " +
                        "Use Native Android Install instead."
                )
            )
        }
    }

    override val processManager: VirtualProcessManager = object : VirtualProcessManager {
        override fun activeProcessCount(): Int = 0
        override fun listRunningProcessNames(): List<String> = emptyList()
        override fun stopProcess(packageName: String): Result<Unit> = Result.failure(
            UnsupportedOperationException("No virtual guest processes are running in safe mode.")
        )
    }

    override val activityManager: VirtualActivityManager = object : VirtualActivityManager {
        override fun supportsWindowedRendering(): Boolean =
            context.packageManager.hasSystemFeature("android.software.freeform_window_management")

        override fun supportsMultiInstance(): Boolean = false

        override fun openActivityInMode(packageName: String, mode: DisplayMode): Result<Unit> =
            Result.failure(
                UnsupportedOperationException(
                    "In-process virtual activity rendering is unavailable without a supported virtualization runtime."
                )
            )
    }

    override val permissionManager: VirtualPermissionManager = object : VirtualPermissionManager {
        override fun inspectDeclaredPermissions(apk: VaultApk): List<String> = apk.permissions
        override fun hasPrivilegedVirtualizationAccess(): Boolean =
            context.checkSelfPermission("android.permission.MANAGE_VIRTUAL_MACHINE") ==
                PackageManager.PERMISSION_GRANTED
    }

    override val lifecycleManager: VirtualAppLifecycleManager = object : VirtualAppLifecycleManager {
        override fun currentState(packageName: String): String = "NOT_VIRTUALIZED (Safe Mode)"
        override suspend fun terminateAll(): Result<Unit> = Result.success(Unit)
    }

    fun getTotalWorkspaceBytes(): Long = dirSize(workspaceRoot)
}

fun VirtualProfileEntity.toDomain(): VirtualProfile = VirtualProfile(
    packageName = packageName,
    appName = appName,
    workspacePath = workspacePath,
    dataSizeBytes = dataSizeBytes,
    cacheSizeBytes = cacheSizeBytes,
    isolatedPrefsEnabled = isolatedPrefsEnabled,
    backupEnabled = backupEnabled,
    displayMode = runCatching { DisplayMode.valueOf(displayMode) }.getOrDefault(DisplayMode.FULL_SCREEN),
    compatibilityScore = compatibilityScore,
    compatibilitySummary = compatibilitySummary,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
