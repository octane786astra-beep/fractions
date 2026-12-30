package com.fractions.launcher.core.system

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.fractions.launcher.R

/** Shows the system prompt. A phone without any screen lock cannot confirm anything, so [onSuccess] is not called there. */
fun FragmentActivity.authenticate(title: String, onSuccess: () -> Unit) {
    val allowed = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
        Toast.makeText(this, R.string.auth_no_screen_lock, Toast.LENGTH_LONG).show()
        return
    }
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
    }
    BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback).authenticate(
        BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(allowed).build(),
    )
}
