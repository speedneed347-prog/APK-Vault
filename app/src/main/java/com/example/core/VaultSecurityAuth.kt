package com.example.core

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

data class DeviceAuthCapability(
    val canAuthenticate: Boolean,
    val label: String,
    val isStrongBiometric: Boolean,
    val usesDeviceCredential: Boolean,
)

class VaultSecurityAuth(private val context: Context) {

    fun checkCapability(): DeviceAuthCapability {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = keyguard?.isDeviceSecure == true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            val strong = bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            if (strong == BiometricManager.BIOMETRIC_SUCCESS) {
                return DeviceAuthCapability(
                    canAuthenticate = true,
                    label = "Strong biometric hardware ready",
                    isStrongBiometric = true,
                    usesDeviceCredential = true,
                )
            }
            val combined = bm?.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            if (combined == BiometricManager.BIOMETRIC_SUCCESS) {
                return DeviceAuthCapability(
                    canAuthenticate = true,
                    label = "Device biometric / screen lock ready",
                    isStrongBiometric = false,
                    usesDeviceCredential = true,
                )
            }
        } else if (isDeviceSecure) {
            return DeviceAuthCapability(
                canAuthenticate = true,
                label = "Device PIN / pattern / password lock ready",
                isStrongBiometric = false,
                usesDeviceCredential = true,
            )
        }

        return DeviceAuthCapability(
            canAuthenticate = false,
            label = "No screen lock or biometric enrolled in Android Settings",
            isStrongBiometric = false,
            usesDeviceCredential = false,
        )
    }

    fun authenticateWithPrompt(
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onError("BiometricPrompt API requires Android 11+ or device credential fallback.")
            return null
        }
        val cancellation = CancellationSignal()
        val prompt = BiometricPrompt.Builder(context)
            .setTitle("Unlock APK Vault")
            .setSubtitle("Verify your identity to access vaulted packages")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(
            cancellation,
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onError(errString?.toString() ?: "Authentication cancelled.")
                }

                override fun onAuthenticationFailed() {
                    // System prompt stays open for retry
                }
            },
        )
        return cancellation
    }

    @Suppress("DEPRECATION")
    fun createLegacyCredentialIntent(): Intent? {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return if (keyguard?.isDeviceSecure == true) {
            keyguard.createConfirmDeviceCredentialIntent(
                "Unlock APK Vault",
                "Confirm your screen lock to continue.",
            )
        } else {
            null
        }
    }
}
