package com.example.ioslauncher.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationRequest.Biometric.Strength
import androidx.biometric.AuthenticationResult
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit

/**
 * Manages locked/hidden packages & biometric session unlock TTL.
 * Re-locks automatically when the launcher pauses or after [sessionTimeoutMs].
 */
class AppLockManager(
    context: Context,
    private val sessionTimeoutMs: Long = 60_000L
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var vaultUnlockedAtMs: Long = 0L

    fun getLockedPackages(): Set<String> = prefs.getStringSet(KEY_LOCKED, emptySet()).orEmpty().toSet()
    fun getHiddenPackages(): Set<String> = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet()

    fun setLockedPackages(packages: Set<String>) {
        prefs.edit { putStringSet(KEY_LOCKED, packages) }
    }

    fun setHiddenPackages(packages: Set<String>) {
        prefs.edit { putStringSet(KEY_HIDDEN, packages) }
    }

    fun toggleLocked(pkg: String): Set<String> {
        val next = getLockedPackages().toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        setLockedPackages(next)
        return next
    }

    fun toggleHidden(pkg: String): Set<String> {
        val next = getHiddenPackages().toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        setHiddenPackages(next)
        return next
    }

    fun isVaultUnlocked(): Boolean {
        if (vaultUnlockedAtMs == 0L) return false
        return (SystemClock.elapsedRealtime() - vaultUnlockedAtMs) < sessionTimeoutMs
    }

    fun markUnlocked() {
        vaultUnlockedAtMs = SystemClock.elapsedRealtime()
    }

    fun relockNow() {
        vaultUnlockedAtMs = 0L
    }

    companion object {
        private const val PREFS_NAME = "ios_launcher_vault_v5"
        private const val KEY_LOCKED = "locked_packages"
        private const val KEY_HIDDEN = "hidden_packages"
    }
}

/**
 * Drop-in Jetpack Compose biometric gate using androidx.biometric:biometric-compose:1.4.0.
 * Works directly with ComponentActivity (no FragmentActivity required).
 */
@Composable
fun BiometricVaultGate(
    title: String = "Unlock Hidden Vault",
    subtitle: String = "Verify with fingerprint, face, or device PIN",
    autoLaunch: Boolean = true,
    onUnlocked: () -> Unit,
    onErrorMessage: ((String) -> Unit)? = null
) {
    var statusMessage by remember { mutableStateOf("Locked") }

    val authLauncher = rememberAuthenticationLauncher { result ->
        when (result) {
            is AuthenticationResult.Success -> {
                statusMessage = "Unlocked"
                onUnlocked()
            }
            is AuthenticationResult.Error -> {
                val msg = result.errString.toString().ifBlank { "Authentication cancelled" }
                statusMessage = msg
                onErrorMessage?.invoke(msg)
            }
            is AuthenticationResult.CustomFallbackSelected -> {
                statusMessage = "Custom fallback selected"
            }
        }
    }

    fun triggerPrompt() {
        authLauncher.launch(
            AuthenticationRequest.biometricRequest(
                title,
                Fallback.DeviceCredential
            ) {
                setSubtitle(subtitle)
                setMinStrength(Strength.Class2)
                setIsConfirmationRequired(false)
            }
        )
    }

    LaunchedEffect(autoLaunch) {
        if (autoLaunch) triggerPrompt()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0E1320).copy(alpha = 0.88f))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = Color(0xFF93C5FD),
            modifier = Modifier.size(38.dp)
        )
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        Text(statusMessage, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
        Spacer(Modifier.height(4.dp))
        Button(onClick = ::triggerPrompt) {
            Text("Authenticate")
        }
    }
}
