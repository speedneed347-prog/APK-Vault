package com.example

import android.app.Application
import com.example.core.ApkInspector
import com.example.core.VaultSecurityAuth
import com.example.data.local.ApkVaultDatabase
import com.example.data.local.VaultPreferences
import com.example.data.repository.VaultRepository
import com.example.feature.installation.NativePackageController
import com.example.virtualization.runtime.FeasibilityVirtualizationEngine

class AppContainer(application: Application) {
    val database: ApkVaultDatabase = ApkVaultDatabase.getInstance(application)
    val preferences: VaultPreferences = VaultPreferences(application)
    val apkInspector: ApkInspector = ApkInspector(application)
    val packageController: NativePackageController = NativePackageController(application)
    val securityAuth: VaultSecurityAuth = VaultSecurityAuth(application)
    val virtualizationEngine: FeasibilityVirtualizationEngine = FeasibilityVirtualizationEngine(
        context = application,
        virtualProfileDao = database.virtualProfileDao(),
    )
    val repository: VaultRepository = VaultRepository(
        context = application,
        db = database,
        preferences = preferences,
        inspector = apkInspector,
        virtualizationEngine = virtualizationEngine,
    )
}

class ApkVaultApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
