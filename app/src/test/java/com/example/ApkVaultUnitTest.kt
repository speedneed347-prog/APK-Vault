package com.example

import android.content.pm.PackageInstaller
import com.example.core.Formatters
import com.example.feature.installation.InstallResultReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkVaultUnitTest {

    @Test
    fun `formatBytes formats common ranges cleanly`() {
        assertEquals("0 B", Formatters.formatBytes(0))
        assertEquals("512 B", Formatters.formatBytes(512))
        assertEquals("1.0 KB", Formatters.formatBytes(1024))
        assertEquals("1.5 MB", Formatters.formatBytes(1536L * 1024L))
    }

    @Test
    fun `formatFingerprintColon groups uppercase hex pairs`() {
        val fp = Formatters.formatFingerprintColon("a1b2c3d4")
        assertEquals("A1:B2:C3:D4", fp)
    }

    @Test
    fun `checkAbiCompatibility passes pure dex and matching abis`() {
        assertTrue(Formatters.checkAbiCompatibility(emptyList(), arrayOf("arm64-v8a")))
        assertTrue(Formatters.checkAbiCompatibility(listOf("armeabi-v7a", "arm64-v8a"), arrayOf("arm64-v8a")))
        assertFalse(Formatters.checkAbiCompatibility(listOf("x86"), arrayOf("arm64-v8a", "armeabi-v7a")))
    }

    @Test
    fun `sanitizeFileName strips path traversal and unsafe characters`() {
        val sanitized = Formatters.sanitizeFileName("../bad/file:name?.apk")
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains(":"))
        assertFalse(sanitized.contains("?"))
        assertTrue(sanitized.endsWith(".apk"))
    }

    @Test
    fun `mapInstallError produces actionable guidance`() {
        val (conflictMsg, conflictHint) = InstallResultReceiver.mapInstallError(
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            "INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            false,
        )
        assertTrue(conflictMsg.contains("conflict", ignoreCase = true))
        assertTrue(conflictHint.contains("certificate", ignoreCase = true))

        val (storageMsg, _) = InstallResultReceiver.mapInstallError(
            PackageInstaller.STATUS_FAILURE_STORAGE,
            "",
            false,
        )
        assertTrue(storageMsg.contains("storage", ignoreCase = true))
    }
}
