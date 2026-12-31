package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.ApkInspector
import com.example.data.local.ApkVaultDatabase
import com.example.data.local.InstallHistoryEntity
import com.example.data.local.VaultApkEntity
import com.example.domain.model.AppCategory
import com.example.domain.model.HistoryEventType
import com.example.domain.model.SignatureStatus
import com.example.domain.model.VaultApk
import com.example.virtualization.api.EngineAvailability
import com.example.virtualization.runtime.FeasibilityVirtualizationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApkVaultRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: ApkVaultDatabase
    private lateinit var inspector: ApkInspector
    private lateinit var virtEngine: FeasibilityVirtualizationEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ApkVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        inspector = ApkInspector(context)
        virtEngine = FeasibilityVirtualizationEngine(context, db.virtualProfileDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches APK Vault`() {
        assertEquals("APK Vault", context.getString(R.string.app_name))
    }

    @Test
    fun `zip structure inspection validates manifest, dex, and abis`() {
        val tempApk = File(context.cacheDir, "test_sample.apk")
        ZipOutputStream(FileOutputStream(tempApk)).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write("manifest".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("classes.dex"))
            zip.write("dex".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/libnative.so"))
            zip.write("so".toByteArray())
            zip.closeEntry()
        }

        val check = inspector.inspectZipStructure(tempApk)
        assertTrue(check.isValidZip)
        assertTrue(check.hasManifest)
        assertTrue(check.hasDex)
        assertEquals(listOf("arm64-v8a"), check.abis)

        val sha1 = inspector.computeSha256(tempApk)
        val sha2 = inspector.computeSha256(tempApk)
        assertEquals(64, sha1.length)
        assertEquals(sha1, sha2)
        tempApk.delete()
    }

    @Test
    fun `corrupted apk fails zip inspection`() {
        val broken = File(context.cacheDir, "broken.apk")
        broken.writeText("not-a-valid-zip-file")
        val check = inspector.inspectZipStructure(broken)
        assertFalse(check.isValidZip)
        broken.delete()
    }

    @Test
    fun `room dao persists vaulted apk and history`() = runTest {
        val entity = VaultApkEntity(
            packageName = "com.example.demo",
            appName = "Demo App",
            versionName = "2.1.0",
            versionCode = 21L,
            minSdk = 24,
            targetSdk = 36,
            fileSizeBytes = 2048L,
            sha256Hash = "a".repeat(64),
            storedFilePath = "/tmp/base.apk",
            category = AppCategory.UTILITIES.name,
        )
        val id = db.vaultApkDao().insert(entity)
        val loaded = db.vaultApkDao().getById(id)
        assertEquals("com.example.demo", loaded?.packageName)

        db.installHistoryDao().insert(
            InstallHistoryEntity(
                apkId = id,
                packageName = entity.packageName,
                appName = entity.appName,
                versionName = entity.versionName,
                eventType = HistoryEventType.IMPORTED.name,
                message = "Imported in test",
            )
        )
        val historyList = db.installHistoryDao().observeAll().first()
        assertEquals(1, historyList.size)
    }

    @Test
    fun `virtualization engine honestly reports safe mode and manages workspace folders`() = runTest {
        assertEquals(EngineAvailability.UNAVAILABLE_SAFE_MODE, virtEngine.availability)
        val report = virtEngine.compatibilityManager.generateDeviceReport()
        assertEquals(8, report.modules.size)
        assertTrue(report.frameworksEvaluated.isNotEmpty())

        val fakeApk = VaultApk(
            id = 1L,
            packageName = "com.test.workspace",
            appName = "Workspace Test",
            versionName = "1.0.0",
            versionCode = 1L,
            minSdk = 24,
            targetSdk = 35,
            fileSizeBytes = 1024L,
            sha256Hash = "b".repeat(64),
            storedFilePath = "/tmp/base.apk",
            signatureStatus = SignatureStatus.VERIFIED_CERT,
        )
        val launchResult = virtEngine.appManager.launchVirtualApp(fakeApk.packageName, com.example.domain.model.DisplayMode.FULL_SCREEN)
        assertTrue(launchResult.isFailure)

        val profileResult = virtEngine.appManager.registerWorkspace(fakeApk)
        assertTrue(profileResult.isSuccess)
        val workspaceDir = File(virtEngine.storageManager.getWorkspacePath(fakeApk.packageName))
        assertTrue(workspaceDir.exists())
        assertTrue(File(workspaceDir, "cache").exists())

        val resetResult = virtEngine.storageManager.resetWorkspaceData(fakeApk.packageName)
        assertTrue(resetResult.isSuccess)
        val removeResult = virtEngine.appManager.removeWorkspace(fakeApk.packageName)
        assertTrue(removeResult.isSuccess)
        assertFalse(workspaceDir.exists())
    }
}
