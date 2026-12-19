package com.example.ui

import android.app.Application
import android.app.Activity
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountDeletionOutcome
import com.example.data.local.AuthActionOutcome
import com.example.data.local.BackupOperationOutcome
import com.example.data.local.FiscalScanOutcome
import com.example.data.local.LocalEcosystemState
import com.example.data.local.ReferralLinkOutcome
import com.example.data.local.RemoteSyncTriggerOutcome
import com.example.data.local.StorePurchaseOutcome
import com.example.data.preferences.LocalAuthSession
import com.example.data.preferences.UserPreferences
import com.example.data.security.BiometricAvailability
import com.example.data.security.BiometricUnlockHelper
import com.example.di.AppContainer
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdMobModuleState
import com.example.domain.ads.AdRewardOutcome
import com.example.domain.ads.RealAdMobRuntime
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.review.ReviewAccessPolicy
import com.example.domain.model.FiscalReceipt
import com.example.domain.model.ThemeMode
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralValidationOutcome
import com.example.domain.referrals.RemoteSyncPhase
import com.example.ui.components.QrXpMicrointeractionEvent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class IdCheckUiState {
  data object Idle : IdCheckUiState()
  data object Checking : IdCheckUiState()
  data class Available(val id: String, val note: String) : IdCheckUiState()
  data class Occupied(val reason: String) : IdCheckUiState()
  data class Invalid(val reason: String) : IdCheckUiState()
  data class NetworkError(val reason: String) : IdCheckUiState()
}

sealed class ReferrerCheckUiState {
  data object Idle : ReferrerCheckUiState()
  data object Checking : ReferrerCheckUiState()
  data class Valid(val referrerId: String) : ReferrerCheckUiState()
  data class InvalidOrMissing(val reason: String) : ReferrerCheckUiState()
  data class NetworkError(val reason: String) : ReferrerCheckUiState()
}

class QrCashViewModel(application: Application) : AndroidViewModel(application) {

  private val container = AppContainer(application.applicationContext)
  private val preferencesStore = container.preferencesStore
  private val localAuthStore = container.localAuthStore
  private val repository = container.ecosystemRepository
  private val adMobCoordinator = container.adMobCoordinator
  private val adMobRuntime = container.adMobRuntime
  private var adsConsentJob: Job? = null
  private var rewardedAdJob: Job? = null
  private val connectivityObserver = container.connectivityObserver
  val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline

  fun retryInternetConnection() { connectivityObserver.refresh() }

  private var cooldownTickerJob: Job? = null

  private val viewModelErrorHandler = CoroutineExceptionHandler { _, throwable ->
    _isBusy.value = false
    val msg = throwable.localizedMessage?.takeIf { it.isNotBlank() }
    _feedbackMessage.value = if (msg != null) {
      "Falha ao concluir a operação: $msg"
    } else {
      "Ocorreu uma falha inesperada ao acessar seus dados."
    }
  }

  private fun launchSafe(block: suspend () -> Unit): Job =
    viewModelScope.launch(viewModelErrorHandler) {
      block()
    }

  val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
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

  private val _isStartupHydrated = MutableStateFlow(false)
  val isStartupHydrated: StateFlow<Boolean> = _isStartupHydrated.asStateFlow()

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

  private val _idCheckState = MutableStateFlow<IdCheckUiState>(IdCheckUiState.Idle)
  val idCheckState: StateFlow<IdCheckUiState> = _idCheckState.asStateFlow()

  private val _referrerCheckState = MutableStateFlow<ReferrerCheckUiState>(ReferrerCheckUiState.Idle)
  val referrerCheckState: StateFlow<ReferrerCheckUiState> = _referrerCheckState.asStateFlow()

  private val _isSyncingReferrals = MutableStateFlow(false)
  val isSyncingReferrals: StateFlow<Boolean> = _isSyncingReferrals.asStateFlow()

  val biometricAvailability: BiometricAvailability
    get() = BiometricUnlockHelper.checkAvailability(getApplication())

  init {
    launchSafe {
      runCatching {
        preferencesStore.preferencesFlow.first()
        localAuthStore.checkAndApplyAutoLock()
        val initialSession = localAuthStore.sessionFlow.first()
        val initialActiveId = initialSession.activeAccountId
        if (!initialActiveId.isNullOrBlank()) {
          val acct = repository.getAccountSummary(initialActiveId)
          if (acct == null) {
            localAuthStore.signOut()
            repository.setActiveAccountId(null)
          } else {
            repository.setActiveAccountId(initialActiveId)
            for (row in container.database.receiptDao().pendingReviews(initialActiveId)) {
              com.example.data.local.FiscalReviewWorker.schedule(getApplication(), row, false)
            }
          }
        }
        _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
      }
      _isStartupHydrated.value = true
    }
    launchSafe {
      authSession.collectLatest { session ->
        val activeId = session.activeAccountId
        if (!activeId.isNullOrBlank()) {
          val acct = repository.getAccountSummary(activeId)
          if (acct == null) {
            localAuthStore.signOut()
            repository.setActiveAccountId(null)
          } else {
            repository.setActiveAccountId(activeId)
            repository.reconcileApprovedReferralRewards()
            val (todayCount, lastTs, txIds) = repository.loadAdUsageForActiveAccount()
            adMobCoordinator.hydrateDailyUsage(todayCount, lastTs, txIds)
            startAdCooldownTicker()
          }
        } else {
          repository.setActiveAccountId(null)
        }
        _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
      }
    }
    // Legacy persisted consent is deliberately not trusted: only the real UMP SDK authorizes requests.
    connectivityObserver.startObserving {
      launchSafe {
        if (localAuthStore.currentSession().isReadyAndUnlocked) {
          val res = repository.syncOnConnectivityRestoredIfPending()
          if (res is RemoteSyncTriggerOutcome.Synced && res.newReferralsRewarded > 0) {
            _feedbackMessage.value = res.message
          }
        }
      }
    }
  }

  override fun onCleared() {
    connectivityObserver.stopObserving()
    super.onCleared()
  }

  fun onAppForegrounded() {
    val online = connectivityObserver.refresh()
    launchSafe {
      val locked = localAuthStore.checkAndApplyAutoLock()
      if (locked) {
        _feedbackMessage.value = "Sessão bloqueada automaticamente por inatividade."
      } else if (online && localAuthStore.currentSession().isReadyAndUnlocked) {
        triggerBackgroundReferralSync(force = false)
      }
    }
  }

  fun onAppBackgrounded() {
    launchSafe {
      localAuthStore.touchActivity()
    }
  }

  fun touchUserActivity() {
    launchSafe {
      localAuthStore.touchActivity()
    }
  }

  fun generateSuggestedReferralId(onGenerated: (String) -> Unit) {
    launchSafe {
      val generated = repository.generateAvailableReferralId()
      _idCheckState.value = IdCheckUiState.Idle
      onGenerated(generated)
    }
  }

  fun clearIdCheckState() {
    if (_idCheckState.value != IdCheckUiState.Idle) {
      _idCheckState.value = IdCheckUiState.Idle
    }
  }

  fun clearReferrerCheckState() {
    if (_referrerCheckState.value != ReferrerCheckUiState.Idle) {
      _referrerCheckState.value = ReferrerCheckUiState.Idle
    }
  }

  fun resetPreAuthChecks() {
    _idCheckState.value = IdCheckUiState.Idle
    _referrerCheckState.value = ReferrerCheckUiState.Idle
  }

  fun checkReferralIdAvailability(rawId: String) {
    launchSafe {
      _idCheckState.value = IdCheckUiState.Checking
      _idCheckState.value = when (val res = repository.checkRemoteIdAvailability(rawId)) {
        is ReferralIdAvailability.Available -> IdCheckUiState.Available(
          id = res.id,
          note = "ID ${res.id} disponível no QR Friends (não reserva até concluir o cadastro).",
        )
        is ReferralIdAvailability.Occupied -> IdCheckUiState.Occupied(res.reason)
        is ReferralIdAvailability.InvalidFormat -> IdCheckUiState.Invalid(res.reason)
        is ReferralIdAvailability.NetworkError -> IdCheckUiState.NetworkError(res.reason)
      }
    }
  }

  fun validateReferrerId(rawReferrerId: String, ownId: String?) {
    launchSafe {
      _referrerCheckState.value = ReferrerCheckUiState.Checking
      _referrerCheckState.value = when (val res = repository.validateRemoteReferrer(rawReferrerId, ownId)) {
        is ReferralValidationOutcome.Valid -> ReferrerCheckUiState.Valid(res.referrerId)
        is ReferralValidationOutcome.Rejected -> ReferrerCheckUiState.InvalidOrMissing(res.reason)
        is ReferralValidationOutcome.NetworkError -> ReferrerCheckUiState.NetworkError(res.reason)
      }
    }
  }

  fun onEnterFriendsScreen() {
    launchSafe {
      triggerBackgroundReferralSync(force = true)
    }
  }

  fun syncQrFriendsNow() {
    launchSafe {
      localAuthStore.touchActivity()
      _isSyncingReferrals.value = true
      val outcome = repository.syncReferrals(force = true)
      _isSyncingReferrals.value = false
      _feedbackMessage.value = when (outcome) {
        is RemoteSyncTriggerOutcome.Synced -> outcome.message
        is RemoteSyncTriggerOutcome.Pending -> outcome.message
        is RemoteSyncTriggerOutcome.Failed -> outcome.message
      }
    }
  }

  fun registerLegacyQrFriendsAccount(optionalReferrerId: String?) {
    launchSafe {
      localAuthStore.touchActivity()
      _isSyncingReferrals.value = true
      val outcome = repository.registerActiveAccountRemotely(optionalReferrerId)
      _isSyncingReferrals.value = false
      _feedbackMessage.value = when (outcome) {
        is RemoteSyncTriggerOutcome.Synced -> outcome.message
        is RemoteSyncTriggerOutcome.Pending -> outcome.message
        is RemoteSyncTriggerOutcome.Failed -> outcome.message
      }
    }
  }

  fun rotateQrFriendsKey() {
    launchSafe {
      localAuthStore.touchActivity()
      _isSyncingReferrals.value = true
      val outcome = repository.rotateRemoteKey()
      _isSyncingReferrals.value = false
      _feedbackMessage.value = when (outcome) {
        is RemoteSyncTriggerOutcome.Synced -> outcome.message
        is RemoteSyncTriggerOutcome.Pending -> outcome.message
        is RemoteSyncTriggerOutcome.Failed -> outcome.message
      }
    }
  }

  private fun triggerBackgroundReferralSync(force: Boolean) {
    if (repository.remoteSyncPhase.value == RemoteSyncPhase.SYNCING) return
    launchSafe {
      _isSyncingReferrals.value = true
      val outcome = repository.syncReferrals(force = force)
      _isSyncingReferrals.value = false
      if (outcome is RemoteSyncTriggerOutcome.Synced && outcome.newReferralsRewarded > 0) {
        _feedbackMessage.value = outcome.message
      }
    }
  }

  fun registerLocalAccount(
    username: String,
    displayName: String,
    password: String,
    desiredReferralId: String?,
    referredById: String?,
  ) {
    if (_isBusy.value) return
    if (!connectivityObserver.refresh()) { _feedbackMessage.value = "Você está sem internet. Verifique sua conexão."; return }
    _isBusy.value = true
    launchSafe {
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
          _idCheckState.value = IdCheckUiState.Idle
          _referrerCheckState.value = ReferrerCheckUiState.Idle
          _feedbackMessage.value = outcome.message
        }
        is AuthActionOutcome.Failure -> {
          // Um rascunho persistido pode precisar ser retomado pela tela de login.
          _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
          _feedbackMessage.value = outcome.reason
        }
      }
    }
  }

  fun loginLocalAccount(username: String, password: String) {
    if (_isBusy.value) return
    if (!connectivityObserver.refresh()) { _feedbackMessage.value = "Você está sem internet. Verifique sua conexão."; return }
    launchSafe {
      val session = localAuthStore.currentSession()
      val remainingLock = session.remainingLockoutSeconds()
      if (remainingLock > 0L) {
        _feedbackMessage.value = "Muitas tentativas. Aguarde ${remainingLock}s para tentar novamente."
        return@launchSafe
      }

      _isBusy.value = true
      val outcome = if (ReviewAccessPolicy.matches(username, password)) {
        repository.loginOrProvisionReviewAccount(username, password)
      } else {
        repository.verifyLoginCredentials(username, password)
      }
      _isBusy.value = false
      when (outcome) {
        is AuthActionOutcome.Success -> {
          localAuthStore.setAuthenticatedSession(outcome.accountId)
          _hasRegisteredAccount.value = true
          _feedbackMessage.value = outcome.message
          triggerBackgroundReferralSync(force = true)
        }
        is AuthActionOutcome.Failure -> {
          if (!outcome.countAsInvalidCredentials) {
            _feedbackMessage.value = outcome.reason
            return@launchSafe
          }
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
    launchSafe {
      val session = localAuthStore.currentSession()
      val activeId = session.activeAccountId
      if (activeId.isNullOrBlank()) {
        _feedbackMessage.value = "Nenhuma conta ativa selecionada. Entre com seu usuário."
        return@launchSafe
      }
      val remainingLock = session.remainingLockoutSeconds()
      if (remainingLock > 0L) {
        _feedbackMessage.value = "Bloqueio temporário ativo. Aguarde ${remainingLock}s."
        return@launchSafe
      }
      _isBusy.value = true
      val valid = repository.verifyPasswordForAccount(activeId, password)
      _isBusy.value = false
      if (valid) {
        localAuthStore.unlockSession()
        _feedbackMessage.value = "Sessão desbloqueada."
        triggerBackgroundReferralSync(force = true)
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
    launchSafe {
      val session = localAuthStore.currentSession()
      if (!session.activeAccountId.isNullOrBlank() && session.biometricEnabled &&
        session.remainingLockoutSeconds() == 0L && biometricAvailability == BiometricAvailability.AVAILABLE) {
        localAuthStore.unlockSession()
        _feedbackMessage.value = "Sessão desbloqueada por biometria."
        triggerBackgroundReferralSync(force = true)
      }
    }
  }

  fun lockSessionNow() {
    launchSafe {
      localAuthStore.lockSession()
      _feedbackMessage.value = "Sessão bloqueada manualmente."
    }
  }

  fun signOutSession() {
    launchSafe {
      localAuthStore.signOut()
      repository.setActiveAccountId(null)
      _feedbackMessage.value = "Sessão encerrada neste dispositivo."
    }
  }

  fun setAutoLockMinutes(minutes: Int) {
    launchSafe {
      localAuthStore.setAutoLockMinutes(minutes)
      _feedbackMessage.value = if (minutes == 0) {
        "Bloqueio automático por inatividade desativado."
      } else {
        "Bloqueio automático configurado para $minutes min."
      }
    }
  }

  fun setBiometricEnabled(enabled: Boolean) {
    launchSafe {
      if (enabled && biometricAvailability != BiometricAvailability.AVAILABLE) {
        _feedbackMessage.value = "Biometria indisponível ou não cadastrada neste dispositivo."
        return@launchSafe
      }
      localAuthStore.setBiometricEnabled(enabled)
      _feedbackMessage.value = if (enabled) "Desbloqueio biométrico ativado." else "Desbloqueio biométrico desativado."
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    launchSafe { preferencesStore.setThemeMode(mode) }
  }

  fun completeOnboarding() {
    launchSafe { preferencesStore.setOnboardingCompleted(true) }
  }

  fun setReducedMotion(enabled: Boolean) {
    launchSafe { preferencesStore.setReducedMotion(enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    launchSafe { preferencesStore.setHapticsEnabled(enabled) }
  }

  fun setSoundEffectsEnabled(enabled: Boolean) {
    launchSafe { preferencesStore.setSoundEffectsEnabled(enabled) }
  }

  suspend fun readProfilePhoto(accountId: String) = repository.readProfilePhoto(accountId)

  suspend fun saveProfilePhoto(accountId: String, uri: android.net.Uri) {
    val session = localAuthStore.currentSession()
    check(session.isReadyAndUnlocked && session.activeAccountId == accountId)
    repository.saveProfilePhoto(accountId, uri)
  }

  fun updateProfile(displayName: String, handle: String) {
    launchSafe {
      val ok = repository.updateProfile(displayName, handle)
      _feedbackMessage.value = if (ok) {
        "Perfil atualizado."
      } else {
        "Informe um nome (mín. 2 caracteres) e @identificador válidos."
      }
    }
  }

  fun submitPhotographedReceipt(key: String, cents: Long, onQueued: () -> Unit) {
    launchSafe {
      localAuthStore.touchActivity()
      val (row, first) = repository.queueReceipt(key, cents)
      com.example.data.local.FiscalReviewWorker.schedule(getApplication(), row, !first)
      _feedbackMessage.value = "Nota enviada para análise. Se aprovada, será creditada em breve."
      adMobRuntime.recordUserAction()
      onQueued()
    }
  }

  fun recordAdNavigation() = adMobRuntime.recordUserAction()

  fun showReceiptInterstitial(activity: Activity) {
    if (rewardedAdJob?.isActive != true && adsConsentJob?.isActive != true) adMobRuntime.showAtBreak(activity)
  }

  fun clearLastScannedReceipt() {
    _lastScannedReceipt.value = null
  }

  fun convertQrCoins(qrCoinsToConvert: Long, onResult: (Boolean) -> Unit = {}) {
    launchSafe {
      localAuthStore.touchActivity()
      val ok = repository.convertQrCoins(qrCoinsToConvert)
      _feedbackMessage.value = if (ok) {
        "Conversão concluída."
      } else {
        "Informe uma quantidade válida (mínimo 100.000 QR-COIN recomendado ou saldo suficiente)."
      }
      onResult(ok)
    }
  }

  fun claimMission(missionId: String) {
    launchSafe {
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
    launchSafe {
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
    launchSafe {
      localAuthStore.touchActivity()
      val done = repository.performDailyCheckIn()
      _feedbackMessage.value = if (done) {
        "Check-in diário concluído! +${EconomyRulesConfig.DAILY_CHECKIN_XP_REWARD} QR-XP."
      } else {
        "Check-in de hoje já realizado."
      }
    }
  }

  fun prepareAds(activity: Activity) {
    if (adsConsentJob?.isActive == true || rewardedAdJob?.isActive == true) return
    adsConsentJob = launchSafe {
      try {
        val status = adMobRuntime.refreshConsent(activity)
        adMobCoordinator.updateSdkConsent(status.ready, status.privacyOptionsRequired)
        if (status.ready) adMobRuntime.preloadInterstitial()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        adMobCoordinator.updateSdkConsent(false, adMobCoordinator.state.value.privacyOptionsRequired)
      }
    }
  }

  fun reviewAdsPrivacy(activity: Activity) {
    if (!adMobCoordinator.state.value.privacyOptionsRequired) {
      _feedbackMessage.value = "As opções de privacidade dos anúncios não são exigidas neste momento."
      return
    }
    if (adsConsentJob?.isActive == true || rewardedAdJob?.isActive == true) {
      _feedbackMessage.value = "Aguarde a operação de publicidade atual."
      return
    }
    adsConsentJob = launchSafe {
      val wasRequired = adMobCoordinator.state.value.privacyOptionsRequired
      adMobCoordinator.updateSdkConsent(false, wasRequired)
      try {
        val status = adMobRuntime.showPrivacyOptions(activity)
        adMobCoordinator.updateSdkConsent(status.ready, status.privacyOptionsRequired)
        _feedbackMessage.value = when (status.privacyReview) {
          RealAdMobRuntime.PrivacyReview.COMPLETED -> "Preferências de publicidade atualizadas."
          RealAdMobRuntime.PrivacyReview.NOT_REQUIRED -> "As opções de privacidade dos anúncios não são exigidas neste momento."
          RealAdMobRuntime.PrivacyReview.FAILED -> "Não foi possível abrir as opções de privacidade. Tente novamente."
          null -> if (!status.ready) "Publicidade indisponível no momento." else null
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        adMobCoordinator.updateSdkConsent(false, wasRequired)
        _feedbackMessage.value = "Não foi possível abrir as opções de publicidade."
      }
    }
  }

  fun triggerRewardedAd(activity: Activity, placementIsCurrent: () -> Boolean) {
    if (rewardedAdJob?.isActive == true || adsConsentJob?.isActive == true) return
    rewardedAdJob = launchSafe {
      val session = localAuthStore.currentSession()
      val accountId = session.activeAccountId
      if (!session.isReadyAndUnlocked || accountId.isNullOrBlank() || !isOnline.value ||
        !placementIsCurrent()) return@launchSafe
      localAuthStore.touchActivity()
      val (count, last, txIds) = repository.loadAdUsageForActiveAccount()
      adMobCoordinator.hydrateDailyUsage(count, last, txIds)
      startAdCooldownTicker()
      when (val outcome = adMobCoordinator.requestRewardedAdPresentation(AdFormat.REWARDED) { config ->
        adMobRuntime.presentRewarded(activity, config.adUnitId) {
          isOnline.value && authSession.value.isReadyAndUnlocked &&
            authSession.value.activeAccountId == accountId && placementIsCurrent()
        }
      }) {
        is AdRewardOutcome.Blocked -> _feedbackMessage.value = outcome.reason
        is AdRewardOutcome.Credited -> {
          val ok = repository.recordRewardedAdXp(
            adNetworkTxId = outcome.adNetworkTxId,
            format = outcome.format,
            rewardXp = outcome.rewardXp,
            expectedAccountId = accountId,
          )
          if (authSession.value.activeAccountId == accountId) {
            startAdCooldownTicker()
            _feedbackMessage.value = if (ok) {
              "Vídeo recompensado concluído! +${outcome.rewardXp} QR-XP creditados."
            } else {
              "A recompensa não foi registrada (conta indisponível ou transação duplicada)."
            }
          }
        }
      }
    }
  }

  private fun startAdCooldownTicker() {
    cooldownTickerJob?.cancel()
    cooldownTickerJob = launchSafe {
      while (adMobCoordinator.state.value.rewardedCooldownRemainingSec > 0L) {
        delay(1_000L)
        adMobCoordinator.refreshCooldownState()
      }
    }
  }

  fun unlockStoreItem(productId: String) {
    launchSafe {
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
    launchSafe {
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
    launchSafe { repository.markAllNotificationsRead() }
  }

  fun prepareEncryptedBackupExport(passphrase: String) {
    launchSafe {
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
    launchSafe {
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
    if (_isBusy.value) return
    _isBusy.value = true
    launchSafe {
      try {
        when (val outcome = repository.deleteActiveAccountCompletely()) {
          is AccountDeletionOutcome.Completed -> {
            localAuthStore.signOut()
            _hasRegisteredAccount.value = repository.hasAnyRegisteredAccount()
            _feedbackMessage.value = outcome.message
          }
          is AccountDeletionOutcome.NotCompleted -> _feedbackMessage.value = outcome.message
        }
      } finally { _isBusy.value = false }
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
