package com.webman.android.ui.security

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.webman.android.ui.i18n.AppLocale

object BiometricAuthHelper {
    enum class DeviceSecurityStatus { READY, NO_SCREEN_LOCK, UNAVAILABLE }

    fun checkDeviceSecurity(context: Context): DeviceSecurityStatus {
        val result = runCatching {
            BiometricManager.from(context).canAuthenticate(
                BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL,
            )
        }.getOrNull()
        if (result == BiometricManager.BIOMETRIC_SUCCESS) return DeviceSecurityStatus.READY

        val isSecure = runCatching {
            context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure
        }.getOrNull()
        return when (isSecure) {
            true -> DeviceSecurityStatus.READY
            false -> DeviceSecurityStatus.NO_SCREEN_LOCK
            null -> DeviceSecurityStatus.UNAVAILABLE
        }
    }

    fun openSecuritySettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && runCatching {
                val intent = Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                    .putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }.isSuccess
        ) return

        runCatching {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    @Suppress("DEPRECATION")
    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onNoScreenLock: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val unavailable = AppLocale.tr(
            "A autenticação do dispositivo está indisponível.",
            "Device authentication is unavailable.",
        )
        when (checkDeviceSecurity(context)) {
            DeviceSecurityStatus.NO_SCREEN_LOCK -> return onNoScreenLock()
            DeviceSecurityStatus.UNAVAILABLE -> return onError(unavailable)
            DeviceSecurityStatus.READY -> Unit
        }
        val activity = context.findActivity() as? FragmentActivity ?: return onError(unavailable)
        if (activity.isFinishing || activity.isDestroyed || activity.supportFragmentManager.isStateSaved) {
            return onError(unavailable)
        }

        runCatching {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) applyFingerprintDialogTheme(activity)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .apply {
                    val hasBiometrics = BiometricManager.from(activity).canAuthenticate(BIOMETRIC_WEAK) ==
                        BiometricManager.BIOMETRIC_SUCCESS
                    when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                            val authenticators = if (hasBiometrics) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else DEVICE_CREDENTIAL
                            setAllowedAuthenticators(authenticators)
                        }
                        Build.VERSION.SDK_INT in Build.VERSION_CODES.P..Build.VERSION_CODES.Q ->
                            setDeviceCredentialAllowed(true)
                        else -> setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                    }
                }
                .build()

            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val message = when (errorCode) {
                        BiometricPrompt.ERROR_CANCELED,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON ->
                            AppLocale.tr("Autenticação cancelada.", "Authentication canceled.")
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                            AppLocale.tr(
                                "Autenticação bloqueada. Desbloqueie o dispositivo e tente novamente.",
                                "Authentication is locked. Unlock the device and try again.",
                            )
                        BiometricPrompt.ERROR_TIMEOUT ->
                            AppLocale.tr("Tempo de autenticação esgotado.", "Authentication timed out.")
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ->
                            AppLocale.tr(
                                "Configure um bloqueio de tela e tente novamente.",
                                "Set up a screen lock and try again.",
                            )
                        else -> unavailable
                    }
                    onError(message)
                }
            }
            BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(promptInfo)
        }.onFailure { onError(unavailable) }
    }

    @SuppressLint("DiscouragedApi")
    private fun applyFingerprintDialogTheme(activity: FragmentActivity) {
        // O diálogo de impressão digital da biblioteca usa o AppCompat em aparelhos antigos.
        val fallback = activity.resources.getIdentifier(
            "Theme.AppCompat.DayNight.NoActionBar", "style", activity.packageName,
        )
        if (fallback != 0) activity.theme.applyStyle(fallback, false)
    }

    fun copySensitiveToClipboard(context: Context, label: String, value: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, value)
        val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ClipDescription.EXTRA_IS_SENSITIVE
        } else {
            "android.content.extra.IS_SENSITIVE"
        }
        clip.description.extras = PersistableBundle().apply { putBoolean(sensitiveKey, true) }
        clipboard.setPrimaryClip(clip)
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.takeUnless { it === this }?.findActivity()
    else -> null
}

private data class SecureWindowState(var references: Int, val wasSecure: Boolean)
private val secureWindows = mutableMapOf<Window, SecureWindowState>()

@Composable
fun SecureScreenFlagEffect(enabled: Boolean) {
    val window = LocalContext.current.findActivity()?.window
    DisposableEffect(window, enabled) {
        if (!enabled || window == null) return@DisposableEffect onDispose {}

        val state = secureWindows.getOrPut(window) {
            val wasSecure = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            SecureWindowState(references = 0, wasSecure = wasSecure)
        }
        state.references++

        onDispose {
            state.references--
            if (state.references == 0) {
                secureWindows.remove(window)
                if (!state.wasSecure) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

@Composable
fun HideSensitiveOnBackgroundEffect(onHide: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnHide = rememberUpdatedState(onHide)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) currentOnHide.value()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            currentOnHide.value()
        }
    }
}
