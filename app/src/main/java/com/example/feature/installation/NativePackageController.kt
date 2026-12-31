package com.example.feature.installation

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.domain.model.DisplayMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

sealed class InstallEvent {
    data class Idle(val note: String = "") : InstallEvent()
    data class Preparing(val packageName: String, val step: String) : InstallEvent()
    data class Streaming(val packageName: String, val fileName: String, val progress: Float) : InstallEvent()
    data class PendingUserAction(val packageName: String, val confirmationIntent: Intent) : InstallEvent()
    data class Success(val packageName: String, val message: String, val isUninstall: Boolean = false) : InstallEvent()
    data class Failure(
        val packageName: String,
        val statusCode: Int,
        val message: String,
        val recoveryHint: String,
        val isUninstall: Boolean = false,
    ) : InstallEvent()
}

object InstallEventBus {
    private val _events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<InstallEvent> = _events.asSharedFlow()

    private val _latestEvent = MutableStateFlow<InstallEvent>(InstallEvent.Idle())
    val latestEvent: StateFlow<InstallEvent> = _latestEvent.asStateFlow()

    fun emit(event: InstallEvent) {
        _latestEvent.value = event
        _events.tryEmit(event)
    }

    fun reset() {
        _latestEvent.value = InstallEvent.Idle()
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: "unknown"
        val rawMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        val isUninstall = action == ACTION_UNINSTALL_RESULT

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    InstallEventBus.emit(InstallEvent.PendingUserAction(pkg, confirmIntent))
                    runCatching { context.startActivity(confirmIntent) }
                } else {
                    InstallEventBus.emit(
                        InstallEvent.Failure(
                            packageName = pkg,
                            statusCode = status,
                            message = "System confirmation dialog could not be opened.",
                            recoveryHint = "Verify 'Install unknown apps' is enabled for APK Vault and retry.",
                            isUninstall = isUninstall,
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                InstallEventBus.emit(
                    InstallEvent.Success(
                        packageName = pkg,
                        message = if (isUninstall) {
                            "Uninstalled $pkg via Android PackageInstaller."
                        } else {
                            "Installed $pkg via Android PackageInstaller."
                        },
                        isUninstall = isUninstall,
                    )
                )
            }

            else -> {
                val (humanMessage, recovery) = mapInstallError(status, rawMsg, isUninstall)
                InstallEventBus.emit(
                    InstallEvent.Failure(
                        packageName = pkg,
                        statusCode = status,
                        message = humanMessage,
                        recoveryHint = recovery,
                        isUninstall = isUninstall,
                    )
                )
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.apkvault.manager.ACTION_INSTALL_RESULT"
        const val ACTION_UNINSTALL_RESULT = "com.apkvault.manager.ACTION_UNINSTALL_RESULT"

        fun mapInstallError(status: Int, detail: String, isUninstall: Boolean): Pair<String, String> {
            return when (status) {
                PackageInstaller.STATUS_FAILURE_ABORTED ->
                    (if (isUninstall) "Uninstall cancelled by user." else "Installation cancelled by user.") to
                        "Tap Install again when you are ready to approve the system prompt."
                PackageInstaller.STATUS_FAILURE_BLOCKED ->
                    "Blocked by Android system or Play Protect policy." to
                        "Review device security policy, unknown-source permissions, or verify the APK signature."
                PackageInstaller.STATUS_FAILURE_CONFLICT ->
                    "Package conflict detected (signature mismatch or downgrade)." to
                        "Uninstall the existing conflicting package first or import an update signed with the same certificate."
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                    "APK is incompatible with this device." to
                        "Check minimum SDK level, CPU ABI (arm64-v8a / armeabi-v7a / x86_64), and split APK completeness."
                PackageInstaller.STATUS_FAILURE_INVALID ->
                    "Invalid or corrupted APK package." to
                        "Re-import the original APK and run SHA-256 integrity verification in Storage Manager."
                PackageInstaller.STATUS_FAILURE_STORAGE ->
                    "Insufficient device storage for installation." to
                        "Free up space on internal storage and clear unused cached APKs."
                else -> {
                    val base = if (detail.isNotBlank()) detail else "PackageInstaller returned error code $status."
                    base to "Verify unknown app installation permission, storage space, and APK integrity."
                }
            }
        }
    }
}

class NativePackageController(private val context: Context) {

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun getActiveInstallerSessions(): List<PackageInstaller.SessionInfo> {
        return runCatching { context.packageManager.packageInstaller.mySessions }.getOrDefault(emptyList())
    }

    fun abandonSession(sessionId: Int) {
        runCatching { context.packageManager.packageInstaller.abandonSession(sessionId) }
    }

    suspend fun installApkSession(
        packageName: String,
        baseApkFile: File,
        splitApkFiles: List<File>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!baseApkFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Vault APK file missing on disk."))
        }
        val allFiles = listOf(baseApkFile) + splitApkFiles.filter { it.exists() }
        val totalBytes = allFiles.sumOf { it.length() }.coerceAtLeast(1L)

        var sessionId = -1
        try {
            InstallEventBus.emit(InstallEvent.Preparing(packageName, "Creating Android PackageInstaller session…"))
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(packageName)
                setSize(totalBytes)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
            }

            sessionId = installer.createSession(params)
            var bytesWrittenTotal = 0L

            installer.openSession(sessionId).use { session ->
                allFiles.forEachIndexed { index, file ->
                    val entryName = if (index == 0) "base.apk" else "split_$index.apk"
                    session.openWrite(entryName, 0, file.length()).use { out ->
                        FileInputStream(file).use { input ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                bytesWrittenTotal += read
                                val progress = (bytesWrittenTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                InstallEventBus.emit(InstallEvent.Streaming(packageName, file.name, progress))
                            }
                        }
                        session.fsync(out)
                    }
                }

                val callbackIntent = Intent(context, InstallResultReceiver::class.java).apply {
                    action = InstallResultReceiver.ACTION_INSTALL_RESULT
                    putExtra(PackageInstaller.EXTRA_PACKAGE_NAME, packageName)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                InstallEventBus.emit(InstallEvent.Preparing(packageName, "Waiting for Android system confirmation…"))
                session.commit(pendingIntent.intentSender)
            }
            Result.success(sessionId)
        } catch (e: Exception) {
            if (sessionId != -1) abandonSession(sessionId)
            val err = e.message ?: "Unable to commit PackageInstaller session."
            InstallEventBus.emit(
                InstallEvent.Failure(
                    packageName = packageName,
                    statusCode = PackageInstaller.STATUS_FAILURE,
                    message = err,
                    recoveryHint = "Check unknown app install permission and available storage, then try again.",
                )
            )
            Result.failure(e)
        }
    }

    fun uninstallPackage(packageName: String): Result<Unit> {
        return runCatching {
            val callbackIntent = Intent(context, InstallResultReceiver::class.java).apply {
                action = InstallResultReceiver.ACTION_UNINSTALL_RESULT
                putExtra(PackageInstaller.EXTRA_PACKAGE_NAME, packageName)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                packageName.hashCode(),
                callbackIntent,
                flags,
            )
            context.packageManager.packageInstaller.uninstall(packageName, pendingIntent.intentSender)
        }
    }

    fun supportsFreeformWindowing(): Boolean {
        return context.packageManager.hasSystemFeature("android.software.freeform_window_management")
    }

    fun launchInstalledApp(packageName: String, mode: DisplayMode): Result<String> {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("App has no launchable main activity or is not installed."))

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            if (mode == DisplayMode.FLOATING_WINDOW && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val options = ActivityOptions.makeBasic()
                val bounds = Rect(80, 180, 880, 1480)
                options.setLaunchBounds(bounds)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                }
                context.startActivity(launchIntent, options.toBundle())
                if (supportsFreeformWindowing()) {
                    "Requested native freeform window launch via ActivityOptions.setLaunchBounds."
                } else {
                    "Launched natively. Device does not advertise freeform window management; Android opened full-screen."
                }
            } else {
                context.startActivity(launchIntent)
                "Launched natively via Android PackageManager."
            }
        }
    }

    fun openSystemAppDetails(packageName: String): Result<Unit> {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
