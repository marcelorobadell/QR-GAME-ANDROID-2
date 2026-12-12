package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuthActionOutcome
import com.example.data.local.BackupOperationOutcome
import com.example.data.local.FiscalScanOutcome
import com.example.data.local.LocalEcosystemState
import com.example.data.local.ReferralLinkOutcome
import com.example.data.local.StorePurchaseOutcome
import com.example.data.preferences.LocalAuthSession
import com.example.data.preferences.UserPreferences
import com.example.data.security.BiometricAvailability
import com.example.data.security.BiometricUnlockHelper
import com.example.di.AppContainer
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdMobModuleState
import com.example.domain.ads.AdRewardOutcome
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.FiscalReceipt
import com.example.domain.model.ThemeMode
import com.example.ui.components.QrXpMicrointeractionEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QrCashViewModel(application: Application) : AndroidViewModel(application) {

  private val container = AppContainer(application.applicationContext)
  private val preferencesStore = container.preferencesStore
  private val localAuthStore = container.localAuthStore
  private val repository = container.ecosystemRepository
  private val adMobCoordinator = container.adMobCoordinator

  private var cooldownTickerJob: Job? = null

  val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = UserPreferences(),
  )

  val authSession: StateFlow<LocalAuthSession> = localAuthStore.sessionFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = LocalAuthSession(),
  )

  val ecosystem: StateFlow<LocalEcosystemState> = repository.state
  val xpMicrointeractionEvent: StateFlow<QrXpMicrointeractionEvent?> = repository.lastXpEvent
  val adMobState: StateFlow<AdMobModuleState> = adMobCoordinator.state

  private val _hasRegisteredAccount = MutableStateFlow(false)
  val hasRegisteredAccount: StateFlow<Boolean> = _hasRegisteredAccount.asStateFlow()

  private val _lastScannedReceipt = MutableStateFlow<FiscalReceipt?>(null)
  val lastScannedReceipt: StateFlow<FiscalReceipt?> = _lastScannedReceipt.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _pendingBackupEnvelopeJson = MutableStateFlow<String?>(null)
  val pendingBackupEnvelopeJson: StateFlow<String?> = _pendingBackupEnvelopeJson.asStateFlow()

  val biometricAvailability: BiometricAvailability
    get() = BiometricUnlockHelper.checkAvailability(getApplication())

  init {
    viewModelScope.launch {
      _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
    }
    viewModelScope.launch {
      authSession.collectLatest { session ->
        val activeId = session.activeAccountId
        if (!activeId.isNullOrBlank()) {
          val acct = repository.getAccountSummary(activeId)
          if (acct == null) {
            localAuthStore.signOut()
            repository.setActiveAccountId(null)
          } else {
            repository.setActiveAccountId(activeId)
            val (todayCount, lastTs, txIds) = repository.loadAdUsageForActiveAccount()
            adMobCoordinator.hydrateDailyUsage(todayCount, lastTs, txIds)
          }
        } else {
          repository.setActiveAccountId(null)
        }
        _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
      }
    }
    viewModelScope.launch {
      preferences.collectLatest { prefs ->
        adMobCoordinator.syncUmpPreference(prefs.umpConsentObtained)
      }
    }
  }

  fun onAppForegrounded() {
    viewModelScope.launch {
      val locked = localAuthStore.checkAndApplyAutoLock()
      if (locked) {
        _feedbackMessage.value = "Sessão bloqueada automaticamente por inatividade."
      }
    }
  }

  fun onAppBackgrounded() {
    viewModelScope.launch {
      localAuthStore.touchActivity()
    }
  }

  fun touchUserActivity() {
    viewModelScope.launch {
      localAuthStore.touchActivity()
    }
  }

  fun generateSuggestedReferralId(onGenerated: (String) -> Unit) {
    viewModelScope.launch {
      onGenerated(repository.generateAvailableReferralId())
    }
  }

  fun registerLocalAccount(
    username: String,
    displayName: String,
    password: String,
    desiredReferralId: String?,
    referredById: String?,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val outcome = repository.registerAccount(
        rawUsername = username,
        rawDisplayName = displayName,
        password = password,
        desiredReferralIdRaw = desiredReferralId,
        referredByIdRaw = referredById,
      )
      _isBusy.value = false
      when (outcome) {
        is AuthActionOutcome.Success -> {
          localAuthStore.setAuthenticatedSession(outcome.accountId)
          _hasRegisteredAccount.value = true
          _feedbackMessage.value = outcome.message
        }
        is AuthActionOutcome.Failure -> {
          _feedbackMessage.value = outcome.reason
        }
      }
    }
  }

  fun loginLocalAccount(username: String, password: String) {
    viewModelScope.launch {
      val session = localAuthStore.currentSession()
      val remainingLock = session.remainingLockoutSeconds()
      if (remainingLock > 0L) {
        _feedbackMessage.value = "Muitas tentativas. Aguarde ${remainingLock}s para tentar novamente."
        return@launch
      }

      _isBusy.value = true
      val outcome = repository.verifyLoginCredentials(username, password)
      _isBusy.value = false
      when (outcome) {
        is AuthActionOutcome.Success -> {
          localAuthStore.setAuthenticatedSession(outcome.accountId)
          _feedbackMessage.value = outcome.message
        }
        is AuthActionOutcome.Failure -> {
          val afterFail = localAuthStore.recordFailedAttempt()
          val lockSec = afterFail.remainingLockoutSeconds()
          _feedbackMessage.value = if (lockSec > 0L) {
            "Credenciais inválidas. Bloqueio temporário por ${lockSec}s."
          } else {
            "${outcome.reason} (${afterFail.failedAttempts}/${EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS})"
          }
        }
      }
    }
  }

  fun unlockWithPassword(password: String) {
    viewModelScope.launch {
      val session = localAuthStore.currentSession()
      val activeId = session.activeAccountId
      if (activeId.isNullOrBlank()) {
        _feedbackMessage.value = "Nenhuma conta ativa selecionada. Entre com seu usuário."
        return@launch
      }
      val remainingLock = session.remainingLockoutSeconds()
      if (remainingLock > 0L) {
        _feedbackMessage.value = "Bloqueio temporário ativo. Aguarde ${remainingLock}s."
        return@launch
      }
      _isBusy.value = true
      val valid = repository.verifyPasswordForAccount(activeId, password)
      _isBusy.value = false
      if (valid) {
        localAuthStore.unlockSession()
        _feedbackMessage.value = "Sessão desbloqueada."
      } else {
        val afterFail = localAuthStore.recordFailedAttempt()
        val lockSec = afterFail.remainingLockoutSeconds()
        _feedbackMessage.value = if (lockSec > 0L) {
          "Senha incorreta. Bloqueio temporário por ${lockSec}s."
        } else {
          "Senha incorreta (${afterFail.failedAttempts}/${EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS})."
        }
      }
    }
  }

  fun unlockWithBiometricsSucceeded() {
    viewModelScope.launch {
      val session = localAuthStore.currentSession()
      if (!session.activeAccountId.isNullOrBlank()) {
        localAuthStore.unlockSession()
        _feedbackMessage.value = "Sessão desbloqueada por biometria."
      }
    }
  }

  fun lockSessionNow() {
    viewModelScope.launch {
      localAuthStore.lockSession()
      _feedbackMessage.value = "Sessão bloqueada manualmente."
    }
  }

  fun signOutSession() {
    viewModelScope.launch {
      localAuthStore.signOut()
      repository.setActiveAccountId(null)
      _feedbackMessage.value = "Sessão encerrada neste dispositivo."
    }
  }

  fun setAutoLockMinutes(minutes: Int) {
    viewModelScope.launch {
      localAuthStore.setAutoLockMinutes(minutes)
      _feedbackMessage.value = if (minutes == 0) {
        "Bloqueio automático por inatividade desativado."
      } else {
        "Bloqueio automático configurado para $minutes min."
      }
    }
  }

  fun setBiometricEnabled(enabled: Boolean) {
    viewModelScope.launch {
      if (enabled && biometricAvailability != BiometricAvailability.AVAILABLE) {
        _feedbackMessage.value = "Biometria indisponível ou não cadastrada neste dispositivo."
        return@launch
      }
      localAuthStore.setBiometricEnabled(enabled)
      _feedbackMessage.value = if (enabled) "Desbloqueio biométrico ativado." else "Desbloqueio biométrico desativado."
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesStore.setThemeMode(mode) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { preferencesStore.setOnboardingCompleted(true) }
  }

  fun setReducedMotion(enabled: Boolean) {
    viewModelScope.launch { preferencesStore.setReducedMotion(enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesStore.setHapticsEnabled(enabled) }
  }

  fun setSoundEffectsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesStore.setSoundEffectsEnabled(enabled) }
  }

  fun updateProfile(displayName: String, handle: String) {
    viewModelScope.launch {
      val ok = repository.updateProfile(displayName, handle)
      _feedbackMessage.value = if (ok) {
        "Perfil atualizado no banco local Room."
      } else {
        "Informe um nome (mín. 2 caracteres) e @identificador válidos."
      }
    }
  }

  fun submitFiscalScan(
    rawPayloadOrKey: String,
    merchantNameOverride: String? = null,
    purchaseCentsOverride: Long? = null,
  ) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      when (val outcome = repository.submitFiscalScan(rawPayloadOrKey, merchantNameOverride, purchaseCentsOverride)) {
        is FiscalScanOutcome.Accepted -> {
          _lastScannedReceipt.value = outcome.receipt
        }
        is FiscalScanOutcome.Duplicate -> {
          _feedbackMessage.value = outcome.reason
        }
        is FiscalScanOutcome.Invalid -> {
          _feedbackMessage.value = outcome.reason
        }
      }
    }
  }

  fun clearLastScannedReceipt() {
    _lastScannedReceipt.value = null
  }

  fun convertQrCoins(qrCoinsToConvert: Long, onResult: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      val ok = repository.convertQrCoins(qrCoinsToConvert)
      _feedbackMessage.value = if (ok) {
        "Conversão realizada e persistida localmente!"
      } else {
        "Informe uma quantidade válida (mínimo 100.000 QR-COIN recomendado ou saldo suficiente)."
      }
      onResult(ok)
    }
  }

  fun claimMission(missionId: String) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      val claimed = repository.claimMission(missionId)
      _feedbackMessage.value = if (claimed != null) {
        "Recompensa de +${claimed.rewardXp} QR-XP creditada."
      } else {
        "Missão indisponível ou já concluída."
      }
    }
  }

  fun applyReferralCode(rawCode: String) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      when (val outcome = repository.linkReferralCode(rawCode)) {
        is ReferralLinkOutcome.Accepted -> {
          _feedbackMessage.value = outcome.externalStatusNote
        }
        is ReferralLinkOutcome.Rejected -> {
          _feedbackMessage.value = outcome.reason
        }
      }
    }
  }

  fun performDailyCheckIn() {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      val done = repository.performDailyCheckIn()
      _feedbackMessage.value = if (done) {
        "Check-in diário concluído! +${EconomyRulesConfig.DAILY_CHECKIN_XP_REWARD} QR-XP."
      } else {
        "Check-in de hoje já realizado."
      }
    }
  }

  fun grantUmpConsent() {
    viewModelScope.launch {
      preferencesStore.setUmpConsentObtained(true)
      adMobCoordinator.grantUmpConsent()
      _feedbackMessage.value = "Consentimento UMP confirmado. Slots de teste AdMob prontos."
    }
  }

  fun triggerRewardedAd() {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      when (val outcome = adMobCoordinator.requestRewardedAdPresentation(AdFormat.REWARDED)) {
        is AdRewardOutcome.Blocked -> {
          _feedbackMessage.value = outcome.reason
        }
        is AdRewardOutcome.Credited -> {
          val ok = repository.recordRewardedAdXp(
            adNetworkTxId = outcome.adNetworkTxId,
            format = outcome.format,
            rewardXp = outcome.rewardXp,
          )
          startAdCooldownTicker()
          _feedbackMessage.value = if (ok) {
            "Vídeo recompensado concluído! +${outcome.rewardXp} QR-XP creditados."
          } else {
            "Recompensa de anúncio duplicada bloqueada localmente."
          }
        }
      }
    }
  }

  private fun startAdCooldownTicker() {
    cooldownTickerJob?.cancel()
    cooldownTickerJob = viewModelScope.launch {
      while (adMobCoordinator.state.value.rewardedCooldownRemainingSec > 0L) {
        delay(1_000L)
        adMobCoordinator.refreshCooldownState()
      }
    }
  }

  fun unlockStoreItem(productId: String) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      when (val outcome = repository.unlockStoreProduct(productId)) {
        is StorePurchaseOutcome.Purchased -> {
          _feedbackMessage.value = "${outcome.product.name} adquirido e aplicado com U\$-D!"
        }
        is StorePurchaseOutcome.Rejected -> {
          _feedbackMessage.value = outcome.reason
        }
      }
    }
  }

  fun equipStoreItem(productId: String) {
    viewModelScope.launch {
      localAuthStore.touchActivity()
      val ok = repository.equipStoreProduct(productId)
      _feedbackMessage.value = if (ok) {
        "Personalização aplicada no seu perfil!"
      } else {
        "Item ainda não adquirido."
      }
    }
  }

  fun markNotificationsRead() {
    viewModelScope.launch { repository.markAllNotificationsRead() }
  }

  fun prepareEncryptedBackupExport(passphrase: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val outcome = repository.exportEncryptedBackup(passphrase)
      _isBusy.value = false
      when (outcome) {
        is BackupOperationOutcome.ExportReady -> {
          _pendingBackupEnvelopeJson.value = outcome.encryptedEnvelopeJson
          _feedbackMessage.value = outcome.summary
        }
        is BackupOperationOutcome.Failure -> {
          _feedbackMessage.value = outcome.reason
        }
        is BackupOperationOutcome.Imported -> Unit
      }
    }
  }

  fun clearPendingBackupExport() {
    _pendingBackupEnvelopeJson.value = null
  }

  fun restoreEncryptedBackup(envelopeJson: String, passphrase: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val outcome = repository.importEncryptedBackup(envelopeJson, passphrase)
      _isBusy.value = false
      when (outcome) {
        is BackupOperationOutcome.Imported -> {
          localAuthStore.setAuthenticatedSession(outcome.accountId)
          _hasRegisteredAccount.value = true
          _feedbackMessage.value = outcome.message
        }
        is BackupOperationOutcome.Failure -> {
          _feedbackMessage.value = outcome.reason
        }
        is BackupOperationOutcome.ExportReady -> Unit
      }
    }
  }

  fun deleteLocalAccount() {
    viewModelScope.launch {
      _isBusy.value = true
      val deleted = repository.deleteActiveAccountLocally()
      if (deleted) {
        localAuthStore.signOut()
        _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
      }
      _isBusy.value = false
      _feedbackMessage.value = if (deleted) {
        "Todos os dados locais desta conta foram excluídos definitivamente (LGPD)."
      } else {
        "Nenhuma conta local ativa para excluir."
      }
    }
  }

  fun clearXpMicrointeractionEvent() {
    repository.clearLastXpEvent()
  }

  fun postFeedback(message: String) {
    _feedbackMessage.value = message
  }

  fun clearFeedbackMessage() {
    _feedbackMessage.value = null
  }
}
