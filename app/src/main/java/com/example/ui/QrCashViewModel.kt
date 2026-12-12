package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.demo.DemoEcosystemState
import com.example.data.demo.FiscalScanOutcome
import com.example.data.demo.ReferralLinkOutcome
import com.example.data.preferences.SessionSnapshot
import com.example.data.preferences.UserPreferences
import com.example.data.remote.AuthRequestDto
import com.example.data.remote.RegisterRequestDto
import com.example.di.AppContainer
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdMobModuleState
import com.example.domain.ads.AdRewardOutcome
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.NfeQrParser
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
  private val sessionTokenStore = container.sessionTokenStore
  private val localCacheCoordinator = container.localCacheCoordinator
  private val outboxSyncCoordinator = container.outboxSyncCoordinator
  private val apiService = container.apiService
  private val demoRepository = container.ecosystemRepository
  private val adMobCoordinator = container.adMobCoordinator

  private var cooldownTickerJob: Job? = null

  val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = UserPreferences(),
  )

  val session: StateFlow<SessionSnapshot> = sessionTokenStore.sessionFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = SessionSnapshot(),
  )

  val pendingOutboxCount: StateFlow<Int> = outboxSyncCoordinator.pendingCountFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = 0,
  )

  val ecosystem: StateFlow<DemoEcosystemState> = demoRepository.state
  val xpMicrointeractionEvent: StateFlow<QrXpMicrointeractionEvent?> = demoRepository.lastXpEvent
  val adMobState: StateFlow<AdMobModuleState> = adMobCoordinator.state

  private val _lastScannedReceipt = MutableStateFlow<FiscalReceipt?>(null)
  val lastScannedReceipt: StateFlow<FiscalReceipt?> = _lastScannedReceipt.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  private val _isSyncingOrAuthenticating = MutableStateFlow(false)
  val isSyncingOrAuthenticating: StateFlow<Boolean> = _isSyncingOrAuthenticating.asStateFlow()

  init {
    viewModelScope.launch {
      ecosystem.collectLatest { state ->
        runCatching { localCacheCoordinator.syncSnapshot(state) }
      }
    }
    viewModelScope.launch {
      preferences.collectLatest { prefs ->
        adMobCoordinator.syncUmpPreference(prefs.umpConsentObtained)
      }
    }
    viewModelScope.launch {
      session.collectLatest { snapshot ->
        val savedName = snapshot.displayName
        val savedHandle = snapshot.handle
        if (!savedName.isNullOrBlank() && !savedHandle.isNullOrBlank()) {
          demoRepository.updateDemoProfile(savedName, savedHandle)
        }
      }
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch {
      preferencesStore.setThemeMode(mode)
    }
  }

  fun completeOnboarding() {
    viewModelScope.launch {
      preferencesStore.setOnboardingCompleted(true)
    }
  }

  fun setReducedMotion(enabled: Boolean) {
    viewModelScope.launch {
      preferencesStore.setReducedMotion(enabled)
    }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesStore.setHapticsEnabled(enabled)
    }
  }

  fun setSoundEffectsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      preferencesStore.setSoundEffectsEnabled(enabled)
    }
  }

  fun updateProfile(displayName: String, handle: String) {
    val cleanName = displayName.trim()
    val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
    if (cleanName.length < 2 || cleanHandle.length < 3) {
      _feedbackMessage.value = "Informe um nome (mín. 2 caracteres) e @identificador válidos."
      return
    }
    demoRepository.updateDemoProfile(cleanName, cleanHandle)
    viewModelScope.launch {
      sessionTokenStore.updateProfileIdentity(cleanName, cleanHandle)
      runCatching {
        val safePayload = org.json.JSONObject()
          .put("display_name", cleanName)
          .toString()
        localCacheCoordinator.enqueueOutboxAction(
          actionType = "PROFILE_UPDATE",
          payloadJson = safePayload,
        )
      }
      _feedbackMessage.value = "Perfil atualizado localmente e enfileirado para sincronização."
    }
  }

  fun authenticateAccount(
    isRegister: Boolean,
    name: String,
    email: String,
    password: String,
  ) {
    val cleanEmail = email.trim()
    val cleanName = name.trim()
    if (!cleanEmail.contains("@") || password.length < 8 || (isRegister && cleanName.length < 2)) {
      _feedbackMessage.value = "Preencha e-mail válido e senha com pelo menos 8 caracteres."
      return
    }
    viewModelScope.launch {
      _isSyncingOrAuthenticating.value = true
      val result = runCatching {
        if (isRegister) {
          apiService.register(RegisterRequestDto(name = cleanName, email = cleanEmail, password = password))
        } else {
          apiService.login(AuthRequestDto(email = cleanEmail, password = password))
        }
      }
      _isSyncingOrAuthenticating.value = false
      result.onSuccess { auth ->
        sessionTokenStore.saveSession(
          userUuid = auth.userUuid,
          bearerToken = auth.accessToken,
          email = cleanEmail,
          displayName = cleanName.ifBlank { null },
        )
        val syncResult = outboxSyncCoordinator.drainPendingOutbox()
        _feedbackMessage.value = "Sessão conectada com sucesso. ${syncResult.message}"
      }.onFailure {
        _feedbackMessage.value = "Servidor remoto ainda não provisionado ou inacessível; conta não autenticada no backend."
      }
    }
  }

  fun signOutSession() {
    viewModelScope.launch {
      sessionTokenStore.clearSession()
      _feedbackMessage.value = "Sessão encerrada neste dispositivo."
    }
  }

  fun syncOutboxNow() {
    viewModelScope.launch {
      _isSyncingOrAuthenticating.value = true
      val result = outboxSyncCoordinator.drainPendingOutbox()
      _isSyncingOrAuthenticating.value = false
      _feedbackMessage.value = result.message
    }
  }

  fun refreshWalletFromServer() {
    viewModelScope.launch {
      if (!session.value.isAuthenticated) {
        _feedbackMessage.value = "Conecte sua conta no Perfil para sincronizar a carteira com o servidor."
        return@launch
      }
      _isSyncingOrAuthenticating.value = true
      val outboxResult = outboxSyncCoordinator.drainPendingOutbox()
      val remoteResult = outboxSyncCoordinator.fetchRemoteWalletSnapshot()
      _isSyncingOrAuthenticating.value = false

      remoteResult.onSuccess { bundle ->
        demoRepository.applyRemoteWalletSnapshot(bundle.wallet, bundle.ledgerItems)
        _feedbackMessage.value = "Carteira e extrato sincronizados com o servidor."
      }.onFailure {
        _feedbackMessage.value = outboxResult.message
      }
    }
  }

  fun refreshRewardsAndStoreFromServer() {
    viewModelScope.launch {
      if (!session.value.isAuthenticated) {
        _feedbackMessage.value = "Conecte sua conta no Perfil para sincronizar Recompensas e QR Store com o servidor."
        return@launch
      }
      _isSyncingOrAuthenticating.value = true
      val outboxResult = outboxSyncCoordinator.drainPendingOutbox()
      val catalogResult = outboxSyncCoordinator.fetchRemoteCatalogSnapshot()
      _isSyncingOrAuthenticating.value = false

      catalogResult.onSuccess { bundle ->
        demoRepository.applyRemoteCatalogSnapshot(
          remoteRewards = bundle.rewards,
          remoteStoreProducts = bundle.storeProducts,
          remoteUsdUnitMicros = bundle.remoteUsdUnitMicros,
        )
        bundle.adConfig?.let { adMobCoordinator.applyRemoteConfig(it) }
        _feedbackMessage.value = "Catálogo de Recompensas e QR Store sincronizado com o servidor."
      }.onFailure {
        _feedbackMessage.value = outboxResult.message
      }
    }
  }

  fun submitFiscalScan(
    rawPayloadOrKey: String,
    merchantNameOverride: String? = null,
    purchaseCentsOverride: Long? = null,
  ) {
    viewModelScope.launch {
      val parsedResult = NfeQrParser.parse(rawPayloadOrKey)
      if (parsedResult is FiscalParseResult.Invalid) {
        _feedbackMessage.value = parsedResult.reason
        return@launch
      }
      val parsed = (parsedResult as FiscalParseResult.Valid).data
      val existsInRoom = runCatching {
        localCacheCoordinator.hasReceiptHash(parsed.accessKeyHash)
      }.getOrDefault(false)
      if (existsInRoom) {
        _feedbackMessage.value = "Nota fiscal já registrada no cache local (duplicidade bloqueada)."
        return@launch
      }

      when (val outcome = demoRepository.submitFiscalScan(rawPayloadOrKey, merchantNameOverride, purchaseCentsOverride)) {
        is FiscalScanOutcome.Accepted -> {
          _lastScannedReceipt.value = outcome.receipt
          runCatching {
            val payload = org.json.JSONObject()
              .put("uf", outcome.parsed.ufSigla)
              .put("purchase_cents", outcome.receipt.purchaseAmountCents)
              .put("access_key", outcome.parsed.accessKey)
              .put("qr_payload", rawPayloadOrKey.trim())
              .toString()
            localCacheCoordinator.enqueueOutboxAction(
              actionType = "RECEIPT_SCAN",
              payloadJson = payload,
            )
          }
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

  fun triggerDemoScan(
    merchantName: String = "Supermercado Estrela",
    purchaseCents: Long = 19_850L,
    accessKey: String = "35261211222333000181650010000012341000012341",
    uf: String = "SP",
  ) {
    val receipt = demoRepository.simulateDemoReceiptScan(
      merchantName = merchantName,
      purchaseCents = purchaseCents,
      accessKey = accessKey,
      uf = uf,
    )
    _lastScannedReceipt.value = receipt
    viewModelScope.launch {
      runCatching {
        val payload = org.json.JSONObject()
          .put("uf", uf)
          .put("purchase_cents", purchaseCents)
          .put("access_key", accessKey)
          .put("qr_payload", accessKey)
          .toString()
        localCacheCoordinator.enqueueOutboxAction(
          actionType = "RECEIPT_SCAN",
          payloadJson = payload,
        )
      }
    }
  }

  fun clearLastScannedReceipt() {
    _lastScannedReceipt.value = null
  }

  fun convertDemoQrCoins(qrCoinsToConvert: Long): Boolean {
    val ok = demoRepository.simulateDemoConversion(qrCoinsToConvert)
    _feedbackMessage.value = if (ok) {
      "Conversão realizada com sucesso!"
    } else {
      "Informe uma quantidade válida (mínimo 100.000 QR-COIN recomendado ou saldo suficiente)."
    }
    if (ok) {
      viewModelScope.launch {
        runCatching {
          localCacheCoordinator.enqueueOutboxAction(
            actionType = "EXCHANGE_CONVERT",
            payloadJson = """{"qr_coin_amount":$qrCoinsToConvert}""",
          )
        }
      }
    }
    return ok
  }

  fun claimDemoMission(missionId: String) {
    val claimed = demoRepository.claimDemoMission(missionId)
    if (claimed == null) {
      _feedbackMessage.value = "Missão indisponível ou já resgatada."
      return
    }
    _feedbackMessage.value = "Recompensa de +${claimed.rewardXp} QR-XP creditada."
    viewModelScope.launch {
      runCatching {
        val payload = org.json.JSONObject()
          .put("mission_id", missionId)
          .toString()
        localCacheCoordinator.enqueueOutboxAction(
          actionType = "MISSION_CLAIM",
          payloadJson = payload,
        )
      }
    }
  }

  fun applyReferralCode(rawCode: String) {
    when (val outcome = demoRepository.applyReferralCodeLocal(rawCode)) {
      is ReferralLinkOutcome.Accepted -> {
        viewModelScope.launch {
          runCatching {
            val payload = org.json.JSONObject()
              .put("referral_code", outcome.normalizedCode)
              .toString()
            localCacheCoordinator.enqueueOutboxAction(
              actionType = "REFERRAL_LINK",
              payloadJson = payload,
            )
          }
          _feedbackMessage.value = "Código ${outcome.normalizedCode} vinculado e enfileirado. Qualifica após verificação e 1ª NFC-e."
        }
      }
      is ReferralLinkOutcome.Rejected -> {
        _feedbackMessage.value = outcome.reason
      }
    }
  }

  fun performDailyCheckIn() {
    demoRepository.triggerDailyCheckIn()
    _feedbackMessage.value = "Check-in diário concluído! +120 QR-XP."
  }

  fun grantUmpConsent() {
    viewModelScope.launch {
      preferencesStore.setUmpConsentObtained(true)
      adMobCoordinator.grantUmpConsent()
      _feedbackMessage.value = "Consentimento UMP confirmado. Slots de teste AdMob prontos."
    }
  }

  fun simulateRewardedAd() {
    when (val outcome = adMobCoordinator.requestRewardedAdPresentation(AdFormat.REWARDED)) {
      is AdRewardOutcome.Blocked -> {
        _feedbackMessage.value = outcome.reason
      }
      is AdRewardOutcome.Credited -> {
        demoRepository.simulateRewardedAdForXp(outcome.rewardXp)
        startAdCooldownTicker()
        viewModelScope.launch {
          runCatching {
            val payload = org.json.JSONObject()
              .put("ad_network_tx_id", outcome.adNetworkTxId)
              .put("reward_amount", outcome.rewardXp)
              .toString()
            localCacheCoordinator.enqueueOutboxAction(
              actionType = "AD_REWARD_SSV",
              payloadJson = payload,
            )
          }
        }
        _feedbackMessage.value = "Vídeo recompensado concluído! +${outcome.rewardXp} QR-XP creditados."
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
    val ok = demoRepository.unlockDemoStoreProduct(productId)
    if (ok) {
      viewModelScope.launch {
        runCatching {
          val payload = org.json.JSONObject()
            .put("product_id", productId)
            .toString()
          localCacheCoordinator.enqueueOutboxAction(
            actionType = "STORE_UNLOCK",
            payloadJson = payload,
          )
        }
      }
      _feedbackMessage.value = "Item adquirido na QR Store com U\$-D e enfileirado para sincronização!"
    } else {
      _feedbackMessage.value = "Saldo de U\$-D insuficiente ou item já desbloqueado."
    }
  }

  fun markNotificationsRead() {
    demoRepository.markAllNotificationsRead()
  }

  fun requestAccountDeletion() {
    viewModelScope.launch {
      sessionTokenStore.markAccountDeletionRequested()
      runCatching {
        localCacheCoordinator.enqueueOutboxAction(
          actionType = "ACCOUNT_DELETE_REQUEST",
          payloadJson = """{"lgpd":true}""",
        )
      }
      _feedbackMessage.value = "Solicitação de exclusão de conta registrada (LGPD)."
    }
  }

  fun clearXpMicrointeractionEvent() {
    demoRepository.clearLastXpEvent()
  }

  fun postFeedback(message: String) {
    _feedbackMessage.value = message
  }

  fun clearFeedbackMessage() {
    _feedbackMessage.value = null
  }
}
