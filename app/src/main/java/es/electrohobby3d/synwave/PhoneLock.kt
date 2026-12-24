// =============================================================================
// SYNWAVE - PhoneLock.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The question of the phone (fingerprint, face, PIN, pattern or password), with what the Android framework offers: the system's
// biometric prompt from Android 10 (with the PIN as the way out) and the "confirm your PIN" screen on Android 8 and 9.
package es.electrohobby3d.synwave

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import es.electrohobby3d.synwave.model.AuthResult
import es.electrohobby3d.synwave.model.DeviceAuth
import es.electrohobby3d.synwave.model.LockAvailability
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val HW_UNAVAILABLE = 1
private const val CANCELED = 5
private const val USER_CANCELED = 10
private const val NO_BIOMETRICS = 11
private const val HW_NOT_PRESENT = 12
private const val NEGATIVE_BUTTON = 13
private const val NO_DEVICE_CREDENTIAL = 14

private fun resultOf(code: Int, message: CharSequence?): AuthResult = when (code) {
    CANCELED, USER_CANCELED, NEGATIVE_BUTTON -> AuthResult.Cancelled
    HW_UNAVAILABLE, NO_BIOMETRICS, HW_NOT_PRESENT, NO_DEVICE_CREDENTIAL -> AuthResult.Unavailable
    else -> AuthResult.Failed(message?.toString().orEmpty())
}

/** Must be created while the activity is being created: it registers for the answer of the older screen. */
@SuppressLint("InvalidFragmentVersionForActivityResult")
class PhoneLock(private val activity: ComponentActivity) : DeviceAuth {
    private var pending: ((AuthResult) -> Unit)? = null
    private val credentialScreen: ActivityResultLauncher<Intent> =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            pending?.invoke(if (result.resultCode == Activity.RESULT_OK) AuthResult.Success else AuthResult.Cancelled)
            pending = null
        }

    override fun availability(): LockAvailability {
        val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val secure = keyguard?.isDeviceSecure == true
        if (Build.VERSION.SDK_INT >= 30) {
            val manager = activity.getSystemService(BiometricManager::class.java)
            if (manager?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) return LockAvailability.Biometric
        } else if (Build.VERSION.SDK_INT >= 29) {
            val manager = activity.getSystemService(BiometricManager::class.java)
            @Suppress("DEPRECATION")
            if (manager?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS) return LockAvailability.Biometric
        }
        return if (secure) LockAvailability.DeviceCredential else LockAvailability.None
    }

    override suspend fun authenticate(title: String, subtitle: String): AuthResult = suspendCancellableCoroutine { continuation ->
        val finish: (AuthResult) -> Unit = { if (continuation.isActive) continuation.resume(it) }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val builder = BiometricPrompt.Builder(activity).setTitle(title).setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= 30) {
                    builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                builder.build().authenticate(
                    signal,
                    activity.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = finish(AuthResult.Success)
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = finish(resultOf(errorCode, errString))
                    },
                )
            } else {
                val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent(title, subtitle)
                if (intent == null) {
                    finish(AuthResult.Unavailable)
                } else {
                    pending = finish
                    credentialScreen.launch(intent)
                }
            }
        } catch (_: Exception) {
            finish(AuthResult.Unavailable)
        }
    }
}
