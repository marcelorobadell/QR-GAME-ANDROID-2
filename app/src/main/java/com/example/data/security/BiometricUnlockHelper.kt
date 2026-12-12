package com.example.data.security

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

enum class BiometricAvailability {
  AVAILABLE,
  NOT_ENROLLED_OR_DISABLED,
  UNSUPPORTED_PLATFORM,
}

object BiometricUnlockHelper {

  fun checkAvailability(context: Context): BiometricAvailability {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
      return BiometricAvailability.UNSUPPORTED_PLATFORM
    }
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val manager = context.getSystemService(BiometricManager::class.java)
        if (manager != null) {
          return@runCatching when (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricAvailability.NOT_ENROLLED_OR_DISABLED
            else -> BiometricAvailability.UNSUPPORTED_PLATFORM
          }
        }
      }
      val hasFingerprint = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
      val keyguard = context.getSystemService(KeyguardManager::class.java)
      if (hasFingerprint && keyguard?.isDeviceSecure == true) {
        BiometricAvailability.AVAILABLE
      } else if (hasFingerprint) {
        BiometricAvailability.NOT_ENROLLED_OR_DISABLED
      } else {
        BiometricAvailability.UNSUPPORTED_PLATFORM
      }
    }.getOrDefault(BiometricAvailability.UNSUPPORTED_PLATFORM)
  }

  fun promptBiometricUnlock(
    context: Context,
    title: String = "Desbloquear QR Cash Game",
    subtitle: String = "Confirme sua biometria para abrir o cofre local",
    negativeButtonText: String = "Usar senha",
    onSuccess: () -> Unit,
    onFallbackOrError: (String) -> Unit,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
      onFallbackOrError("Biometria nativa disponível a partir do Android 9. Use sua senha local.")
      return
    }
    if (checkAvailability(context) != BiometricAvailability.AVAILABLE) {
      onFallbackOrError("Biometria não configurada ou indisponível neste dispositivo. Use sua senha local.")
      return
    }

    runCatching {
      val cancellationSignal = CancellationSignal()
      val prompt = BiometricPrompt.Builder(context)
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButton(
          negativeButtonText,
          context.mainExecutor,
        ) { _, _ ->
          onFallbackOrError("Desbloqueio biométrico cancelado. Digite sua senha local.")
        }
        .build()

      prompt.authenticate(
        cancellationSignal,
        context.mainExecutor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
            super.onAuthenticationSucceeded(result)
            onSuccess()
          }

          override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
            onFallbackOrError("Biometria não reconhecida. Tente novamente ou use sua senha.")
          }

          override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
            super.onAuthenticationError(errorCode, errString)
            onFallbackOrError(errString?.toString() ?: "Erro biométrico ($errorCode). Use sua senha local.")
          }
        },
      )
    }.onFailure {
      onFallbackOrError("Falha ao abrir leitor biométrico neste dispositivo. Use sua senha local.")
    }
  }
}
