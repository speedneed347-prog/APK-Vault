package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DisplayMode
import com.example.domain.model.ExecutionMode
import com.example.domain.model.VaultSettings
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "apk_vault_prefs")

class VaultPreferences(private val context: Context) {

    private object Keys {
        val DEFAULT_EXECUTION_MODE = stringPreferencesKey("default_execution_mode")
        val DEFAULT_DISPLAY_MODE = stringPreferencesKey("default_display_mode")
        val CONFIRM_BEFORE_INSTALL = booleanPreferencesKey("confirm_before_install")
        val VERIFY_SHA256_ON_INSTALL = booleanPreferencesKey("verify_sha256_on_install")
        val STRICT_SIGNATURE_CHECK = booleanPreferencesKey("strict_signature_check")
        val AUTO_BACKUP_METADATA = booleanPreferencesKey("auto_backup_metadata")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SHOW_COMPAT_WARNINGS = booleanPreferencesKey("show_compat_warnings")
    }

    val settings: Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        VaultSettings(
            defaultExecutionMode = prefs[Keys.DEFAULT_EXECUTION_MODE]
                ?.let { runCatching { ExecutionMode.valueOf(it) }.getOrNull() }
                ?: ExecutionMode.NATIVE,
            defaultDisplayMode = prefs[Keys.DEFAULT_DISPLAY_MODE]
                ?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() }
                ?: DisplayMode.FULL_SCREEN,
            confirmBeforeInstall = prefs[Keys.CONFIRM_BEFORE_INSTALL] ?: true,
            verifySha256OnInstall = prefs[Keys.VERIFY_SHA256_ON_INSTALL] ?: true,
            strictSignatureCheck = prefs[Keys.STRICT_SIGNATURE_CHECK] ?: true,
            autoBackupMetadata = prefs[Keys.AUTO_BACKUP_METADATA] ?: false,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            showCompatibilityWarnings = prefs[Keys.SHOW_COMPAT_WARNINGS] ?: true,
        )
    }

    suspend fun setDefaultExecutionMode(mode: ExecutionMode) {
        context.vaultDataStore.edit { it[Keys.DEFAULT_EXECUTION_MODE] = mode.name }
    }

    suspend fun setDefaultDisplayMode(mode: DisplayMode) {
        context.vaultDataStore.edit { it[Keys.DEFAULT_DISPLAY_MODE] = mode.name }
    }

    suspend fun setConfirmBeforeInstall(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.CONFIRM_BEFORE_INSTALL] = enabled }
    }

    suspend fun setVerifySha256OnInstall(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.VERIFY_SHA256_ON_INSTALL] = enabled }
    }

    suspend fun setStrictSignatureCheck(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.STRICT_SIGNATURE_CHECK] = enabled }
    }

    suspend fun setAutoBackupMetadata(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_BACKUP_METADATA] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.vaultDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.vaultDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setShowCompatWarnings(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.SHOW_COMPAT_WARNINGS] = enabled }
    }
}
