package com.example.core

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.domain.model.ApkSignatureInfo
import com.example.domain.model.AppCategory
import com.example.domain.model.ImportCandidate
import com.example.domain.model.SignatureStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

data class ApkArchiveInspection(
    val isValidZip: Boolean,
    val hasManifest: Boolean,
    val hasDex: Boolean,
    val abis: List<String>,
    val isSplitArchive: Boolean,
    val embeddedApks: List<String>,
    val error: String? = null,
)

class ApkInspector(private val context: Context) {

    private val stagingDir: File
        get() = File(context.cacheDir, "apk_staging").apply { mkdirs() }

    private val iconCacheDir: File
        get() = File(context.filesDir, "vault_icons").apply { mkdirs() }

    suspend fun inspectUri(uri: Uri): ImportCandidate = withContext(Dispatchers.IO) {
        val originalName = resolveDisplayName(uri) ?: "imported.apk"
        val sessionId = UUID.randomUUID().toString().take(8)
        val stagedFile = File(stagingDir, "${sessionId}_${Formatters.sanitizeFileName(originalName)}")

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext ImportCandidate(
                    uriString = uri.toString(),
                    originalFileName = originalName,
                    tempFilePath = "",
                    isValid = false,
                    errorMessage = "Unable to open selected file stream. Ensure the document provider grants read access.",
                )

            stream.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }

            if (stagedFile.length() == 0L) {
                stagedFile.delete()
                return@withContext ImportCandidate(
                    uriString = uri.toString(),
                    originalFileName = originalName,
                    tempFilePath = "",
                    isValid = false,
                    errorMessage = "The selected file is empty (0 bytes).",
                )
            }

            val lowerName = originalName.lowercase(Locale.US)
            if (lowerName.endsWith(".apks") || lowerName.endsWith(".xapk") || lowerName.endsWith(".zip")) {
                inspectSplitBundle(uri.toString(), originalName, stagedFile, sessionId)
            } else {
                inspectSingleApkFile(uri.toString(), originalName, stagedFile)
            }
        } catch (e: SecurityException) {
            stagedFile.delete()
            ImportCandidate(
                uriString = uri.toString(),
                originalFileName = originalName,
                tempFilePath = "",
                isValid = false,
                errorMessage = "Storage permission denied when reading file: ${e.message ?: "Access revoked"}",
            )
        } catch (e: Exception) {
            stagedFile.delete()
            ImportCandidate(
                uriString = uri.toString(),
                originalFileName = originalName,
                tempFilePath = "",
                isValid = false,
                errorMessage = "Failed to inspect package: ${e.message ?: e::class.simpleName}",
            )
        }
    }

    private fun inspectSplitBundle(
        uriString: String,
        originalName: String,
        bundleFile: File,
        sessionId: String,
    ): ImportCandidate {
        val extractDir = File(stagingDir, "split_$sessionId").apply { mkdirs() }
        val extractedApks = mutableListOf<File>()
        try {
            val canonicalRoot = extractDir.canonicalPath + File.separator
            ZipFile(bundleFile).use { zip ->
                val entries = zip.entries()
                var totalExtractedBytes = 0L
                val maxTotalBytes = 1024L * 1024L * 1024L // 1 GB safety cap
                while (entries.hasMoreElements()) {
                    val entry: ZipEntry = entries.nextElement()
                    if (entry.isDirectory) continue
                    if (!entry.name.lowercase(Locale.US).endsWith(".apk")) continue

                    val safeName = Formatters.sanitizeFileName(File(entry.name).name)
                    val target = File(extractDir, safeName)
                    if (!target.canonicalPath.startsWith(canonicalRoot)) {
                        return ImportCandidate(
                            uriString = uriString,
                            originalFileName = originalName,
                            tempFilePath = "",
                            isValid = false,
                            errorMessage = "Blocked unsafe archive entry (path traversal detected).",
                        )
                    }
                    zip.getInputStream(entry).use { input ->
                        FileOutputStream(target).use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                totalExtractedBytes += read
                                if (totalExtractedBytes > maxTotalBytes) {
                                    throw IllegalStateException("Split bundle exceeds 1 GB extraction safety limit.")
                                }
                                output.write(buf, 0, read)
                            }
                        }
                    }
                    extractedApks.add(target)
                }
            }

            if (extractedApks.isEmpty()) {
                extractDir.deleteRecursively()
                bundleFile.delete()
                return ImportCandidate(
                    uriString = uriString,
                    originalFileName = originalName,
                    tempFilePath = "",
                    isValid = false,
                    errorMessage = "No APK files found inside this archive bundle.",
                )
            }

            // Prefer base.apk or the APK containing AndroidManifest/launcher info
            val baseApk = extractedApks.firstOrNull {
                it.name.equals("base.apk", ignoreCase = true) ||
                    it.name.contains("base", ignoreCase = true)
            } ?: extractedApks.maxByOrNull { it.length() } ?: extractedApks.first()

            val splits = extractedApks.filter { it.absolutePath != baseApk.absolutePath }
            val result = inspectSingleApkFile(
                uriString = uriString,
                originalName = originalName,
                apkFile = baseApk,
                splitFiles = splits,
                bundleHashFile = bundleFile,
            )
            bundleFile.delete()
            return result
        } catch (e: Exception) {
            extractDir.deleteRecursively()
            bundleFile.delete()
            return ImportCandidate(
                uriString = uriString,
                originalFileName = originalName,
                tempFilePath = "",
                isValid = false,
                errorMessage = "Corrupted or unsupported split APK bundle: ${e.message}",
            )
        }
    }

    private fun inspectSingleApkFile(
        uriString: String,
        originalName: String,
        apkFile: File,
        splitFiles: List<File> = emptyList(),
        bundleHashFile: File? = null,
    ): ImportCandidate {
        val archiveCheck = inspectZipStructure(apkFile)
        if (!archiveCheck.isValidZip || !archiveCheck.hasManifest) {
            apkFile.delete()
            splitFiles.forEach { it.delete() }
            return ImportCandidate(
                uriString = uriString,
                originalFileName = originalName,
                tempFilePath = "",
                isValid = false,
                errorMessage = archiveCheck.error
                    ?: "Invalid APK structure: missing AndroidManifest.xml or corrupted ZIP directory.",
            )
        }

        val allAbis = linkedSetOf<String>()
        allAbis.addAll(archiveCheck.abis)
        splitFiles.forEach { split ->
            allAbis.addAll(inspectZipStructure(split).abis)
        }

        val pkgInfo = getArchivePackageInfo(apkFile.absolutePath)
            ?: run {
                apkFile.delete()
                splitFiles.forEach { it.delete() }
                return ImportCandidate(
                    uriString = uriString,
                    originalFileName = originalName,
                    tempFilePath = "",
                    isValid = false,
                    errorMessage = "Android PackageManager could not parse this APK manifest.",
                )
            }

        val appInfo = pkgInfo.applicationInfo
        if (appInfo != null) {
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
        }

        val pm = context.packageManager
        val appName = appInfo?.loadLabel(pm)?.toString()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: pkgInfo.packageName

        val versionName = pkgInfo.versionName ?: "1.0"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        val minSdk = appInfo?.minSdkVersion ?: 0
        val targetSdk = appInfo?.targetSdkVersion ?: 0
        val permissions = pkgInfo.requestedPermissions?.toList()?.sorted() ?: emptyList()

        val hashTarget = bundleHashFile ?: apkFile
        val sha256 = computeSha256(hashTarget)
        val totalSize = apkFile.length() + splitFiles.sumOf { it.length() }

        val sigInfo = extractSignatureInfo(pkgInfo)
        val iconPath = appInfo?.let { info ->
            runCatching {
                val drawable = info.loadIcon(pm)
                saveIconToCache(sha256, drawable)
            }.getOrNull()
        }

        val deviceAbis = Build.SUPPORTED_ABIS ?: emptyArray()
        val abiOk = Formatters.checkAbiCompatibility(allAbis.toList(), deviceAbis)
        val sdkOk = minSdk <= Build.VERSION.SDK_INT

        val warnings = mutableListOf<String>()
        if (!archiveCheck.hasDex) {
            warnings.add("No classes.dex detected (may be a resource-only or split config APK).")
        }
        if (!abiOk) {
            warnings.add("CPU ABI mismatch: APK ships ${allAbis.joinToString()} but device supports ${deviceAbis.joinToString()}.")
        }
        if (!sdkOk) {
            warnings.add("Requires API $minSdk or higher (device runs API ${Build.VERSION.SDK_INT}).")
        }
        if (sigInfo.status == SignatureStatus.UNSIGNED) {
            warnings.add("APK appears unsigned; Android PackageInstaller will reject installation.")
        }
        if (sigInfo.isDebugSigned) {
            warnings.add("Signed with an Android Debug certificate.")
        }

        return ImportCandidate(
            uriString = uriString,
            originalFileName = originalName,
            tempFilePath = apkFile.absolutePath,
            splitTempPaths = splitFiles.map { it.absolutePath },
            isSplitBundle = splitFiles.isNotEmpty(),
            packageName = pkgInfo.packageName,
            appName = appName,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            fileSizeBytes = totalSize,
            sha256Hash = sha256,
            abis = allAbis.sorted(),
            permissions = permissions,
            signatureInfo = sigInfo,
            iconPath = iconPath,
            isValid = true,
            warningMessage = warnings.takeIf { it.isNotEmpty() }?.joinToString("\n"),
            abiCompatible = abiOk,
            sdkCompatible = sdkOk,
        )
    }

    fun inspectZipStructure(file: File): ApkArchiveInspection {
        return try {
            var hasManifest = false
            var hasDex = false
            val abis = linkedSetOf<String>()
            val embeddedApks = mutableListOf<String>()
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    when {
                        name == "AndroidManifest.xml" -> hasManifest = true
                        name.matches(Regex("classes\\d*\\.dex")) -> hasDex = true
                        name.startsWith("lib/") -> {
                            val parts = name.split("/")
                            if (parts.size >= 3 && parts[1].isNotBlank()) {
                                abis.add(parts[1])
                            }
                        }
                        name.lowercase(Locale.US).endsWith(".apk") -> embeddedApks.add(name)
                    }
                }
            }
            ApkArchiveInspection(
                isValidZip = true,
                hasManifest = hasManifest,
                hasDex = hasDex,
                abis = abis.toList(),
                isSplitArchive = embeddedApks.isNotEmpty(),
                embeddedApks = embeddedApks,
            )
        } catch (e: Exception) {
            ApkArchiveInspection(
                isValidZip = false,
                hasManifest = false,
                hasDex = false,
                abis = emptyList(),
                isSplitArchive = false,
                embeddedApks = emptyList(),
                error = "Corrupted archive file: ${e.message ?: "invalid ZIP header"}",
            )
        }
    }

    private fun getArchivePackageInfo(apkPath: String): PackageInfo? {
        val pm = context.packageManager
        val baseFlags = PackageManager.GET_PERMISSIONS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(baseFlags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, baseFlags)
        }
    }

    fun extractSignatureInfo(pkgInfo: PackageInfo): ApkSignatureInfo {
        val rawCerts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo == null) {
                emptyArray()
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }

        if (rawCerts.isNullOrEmpty()) {
            return ApkSignatureInfo(
                sha256Fingerprint = "",
                subjectDn = "None",
                issuerDn = "None",
                validFromMillis = 0L,
                validUntilMillis = 0L,
                signatureScheme = "Unsigned",
                isDebugSigned = false,
                status = SignatureStatus.UNSIGNED,
            )
        }

        return try {
            val certBytes = rawCerts.first().toByteArray()
            val certFactory = CertificateFactory.getInstance("X.509")
            val cert = certFactory.generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            val fingerprint = digest.joinToString("") { "%02X".format(it) }
            val subject = cert.subjectX500Principal?.name ?: "Unknown"
            val issuer = cert.issuerX500Principal?.name ?: "Unknown"
            val isDebug = subject.contains("CN=Android Debug", ignoreCase = true)
            val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                "APK Signature Scheme (v2/v3/v1 verified by OS)"
            } else {
                "JAR / APK Signature (v1/v2)"
            }
            ApkSignatureInfo(
                sha256Fingerprint = fingerprint,
                subjectDn = subject,
                issuerDn = issuer,
                validFromMillis = cert.notBefore?.time ?: 0L,
                validUntilMillis = cert.notAfter?.time ?: 0L,
                signatureScheme = scheme,
                isDebugSigned = isDebug,
                status = SignatureStatus.VERIFIED_CERT,
            )
        } catch (e: Exception) {
            ApkSignatureInfo(
                sha256Fingerprint = "",
                subjectDn = "Unreadable",
                issuerDn = "Unreadable",
                validFromMillis = 0L,
                validUntilMillis = 0L,
                signatureScheme = "Parse error: ${e.message}",
                isDebugSigned = false,
                status = SignatureStatus.UNREADABLE,
            )
        }
    }

    fun getInstalledCertSha256(packageName: String): String? {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
            extractSignatureInfo(info).sha256Fingerprint.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun saveIconToCache(sha256: String, drawable: Drawable): String? {
        val outFile = File(iconCacheDir, "${sha256.take(24)}.png")
        val bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val w = drawable.intrinsicWidth.coerceIn(64, 256)
            val h = drawable.intrinsicHeight.coerceIn(64, 256)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }
        }
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        return outFile.absolutePath
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun guessCategory(appName: String, packageName: String): AppCategory {
        val text = "$appName $packageName".lowercase(Locale.US)
        return when {
            listOf("game", "unity", "epic", "play", "chess", "puzzle", "race").any { it in text } -> AppCategory.GAMES
            listOf("term", "git", "code", "dev", "adb", "debug", "log", "json", "api").any { it in text } -> AppCategory.DEVELOPER
            listOf("chat", "msg", "mail", "telegram", "signal", "whatsapp", "discord", "call").any { it in text } -> AppCategory.COMMUNICATION
            listOf("music", "video", "player", "photo", "cam", "media", "vlc", "audio", "pdf").any { it in text } -> AppCategory.MEDIA
            listOf("note", "doc", "task", "cal", "office", "todo", "work", "sheet").any { it in text } -> AppCategory.PRODUCTIVITY
            listOf("tool", "calc", "file", "zip", "clock", "util", "scan", "browser", "vpn").any { it in text } -> AppCategory.UTILITIES
            else -> AppCategory.OTHER
        }
    }

    fun clearStaging() {
        runCatching { stagingDir.deleteRecursively() }
        stagingDir.mkdirs()
    }
}
