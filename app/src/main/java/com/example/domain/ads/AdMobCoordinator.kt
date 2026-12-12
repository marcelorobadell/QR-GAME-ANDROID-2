package com.example.domain.ads

import com.example.data.remote.AdConfigResponseDto
import com.example.domain.model.CurrencyUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Fase 10: Arquitetura modular de monetização Google AdMob.
 * Mantém separação estrita entre IDs oficiais de teste e produção,
 * consentimento UMP, controle de frequência, cache por formato,
 * prevenção de sobreposição e bloqueio absoluto de recompensa em U$-D.
 */
enum class AdFormat(
  val label: String,
  val officialTestUnitId: String,
  val isFullscreen: Boolean,
) {
  BANNER("Banner", "ca-app-pub-3940256099942544/6300978111", false),
  NATIVE("Native", "ca-app-pub-3940256099942544/2247696110", false),
  INTERSTITIAL("Interstitial", "ca-app-pub-3940256099942544/1033173712", true),
  REWARDED("Rewarded", "ca-app-pub-3940256099942544/5224354917", true),
  REWARDED_INTERSTITIAL("Rewarded Interstitial", "ca-app-pub-3940256099942544/5354046379", true),
  APP_OPEN("App Open", "ca-app-pub-3940256099942544/9257395921", true),
}

enum class AdEnvironment(val label: String) {
  TEST_DEVELOPMENT("Desenvolvimento (IDs Oficiais de Teste AdMob)"),
  PRODUCTION("Produção"),
}

enum class UmpConsentStatus(val label: String) {
  UNKNOWN("Consentimento UMP pendente"),
  REQUIRED("Revisão de privacidade UMP necessária"),
  OBTAINED("Consentimento UMP confirmado"),
  NOT_REQUIRED("UMP não aplicável"),
  DECLINED("Consentimento recusado"),
}

data class AdFormatConfig(
  val format: AdFormat,
  val enabled: Boolean,
  val cooldownSeconds: Int,
  val dailyCap: Int,
  val rewardUnit: CurrencyUnit = CurrencyUnit.QR_XP,
  val rewardAmount: Long = 0L,
  val adUnitId: String = format.officialTestUnitId,
) {
  init {
    require(rewardUnit == CurrencyUnit.QR_XP) {
      "Conformidade AdMob/Play: anúncios recompensados só podem conceder QR-XP, jamais U$-D."
    }
  }
}

sealed class AdPlacementDecision {
  data object Allowed : AdPlacementDecision()
  data class ConsentRequired(val reason: String) : AdPlacementDecision()
  data class FormatDisabled(val reason: String) : AdPlacementDecision()
  data class CooldownActive(val remainingSeconds: Long) : AdPlacementDecision()
  data class DailyCapReached(val dailyCap: Int) : AdPlacementDecision()
  data class OverlapBlocked(val reason: String) : AdPlacementDecision()
}

sealed class AdRewardOutcome {
  data class Credited(
    val adNetworkTxId: String,
    val rewardXp: Long,
    val format: AdFormat,
  ) : AdRewardOutcome()

  data class Blocked(val reason: String) : AdRewardOutcome()
}

data class AdMobModuleState(
  val environment: AdEnvironment = AdEnvironment.TEST_DEVELOPMENT,
  val sdkAdapterReady: Boolean = true,
  val umpStatus: UmpConsentStatus = UmpConsentStatus.REQUIRED,
  val isFullscreenAdActive: Boolean = false,
  val loadedFormats: Set<AdFormat> = emptySet(),
  val todayRewardedCount: Int = 0,
  val rewardedDailyCap: Int = 8,
  val rewardedCooldownRemainingSec: Long = 0L,
  val lastAdNetworkTxId: String? = null,
  val configs: Map<AdFormat, AdFormatConfig> = defaultConfigs(),
) {
  val canLoadAds: Boolean
    get() = umpStatus == UmpConsentStatus.OBTAINED || umpStatus == UmpConsentStatus.NOT_REQUIRED

  companion object {
    fun defaultConfigs(): Map<AdFormat, AdFormatConfig> = mapOf(
      AdFormat.BANNER to AdFormatConfig(AdFormat.BANNER, enabled = true, cooldownSeconds = 0, dailyCap = 100),
      AdFormat.NATIVE to AdFormatConfig(AdFormat.NATIVE, enabled = true, cooldownSeconds = 0, dailyCap = 100),
      AdFormat.INTERSTITIAL to AdFormatConfig(AdFormat.INTERSTITIAL, enabled = false, cooldownSeconds = 180, dailyCap = 4),
      AdFormat.REWARDED to AdFormatConfig(AdFormat.REWARDED, enabled = true, cooldownSeconds = 60, dailyCap = 8, rewardAmount = 80L),
      AdFormat.REWARDED_INTERSTITIAL to AdFormatConfig(AdFormat.REWARDED_INTERSTITIAL, enabled = false, cooldownSeconds = 120, dailyCap = 4, rewardAmount = 80L),
      AdFormat.APP_OPEN to AdFormatConfig(AdFormat.APP_OPEN, enabled = false, cooldownSeconds = 300, dailyCap = 3),
    )
  }
}

interface AdMobSdkBridge {
  fun preload(format: AdFormat, adUnitId: String): Boolean
  fun showFullscreen(format: AdFormat, adUnitId: String): Boolean
}

class StagingAdMobSdkBridge : AdMobSdkBridge {
  override fun preload(format: AdFormat, adUnitId: String): Boolean {
    return adUnitId.startsWith("ca-app-pub-3940256099942544/")
  }

  override fun showFullscreen(format: AdFormat, adUnitId: String): Boolean {
    return adUnitId.startsWith("ca-app-pub-3940256099942544/")
  }
}

class AdMobCoordinator(
  private val sdkBridge: AdMobSdkBridge = StagingAdMobSdkBridge(),
  private val nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
) {
  private val _state = MutableStateFlow(AdMobModuleState())
  val state: StateFlow<AdMobModuleState> = _state.asStateFlow()

  private val lastImpressionEpochMs = mutableMapOf<AdFormat, Long>()
  private val dailyImpressionCounts = mutableMapOf<AdFormat, Int>()

  fun syncUmpPreference(consentObtained: Boolean) {
    val nextStatus = if (consentObtained) UmpConsentStatus.OBTAINED else UmpConsentStatus.REQUIRED
    _state.update { it.copy(umpStatus = nextStatus) }
    if (consentObtained) {
      preloadEnabledFormats()
    }
  }

  fun grantUmpConsent() {
    syncUmpPreference(true)
  }

  fun declineUmpConsent() {
    _state.update {
      it.copy(
        umpStatus = UmpConsentStatus.DECLINED,
        loadedFormats = emptySet(),
      )
    }
  }

  fun preloadEnabledFormats() {
    val current = _state.value
    if (!current.canLoadAds) return

    val readyFormats = current.configs.values
      .filter { it.enabled && sdkBridge.preload(it.format, it.adUnitId) }
      .map { it.format }
      .toSet()

    _state.update { it.copy(loadedFormats = readyFormats) }
  }

  fun applyRemoteConfig(dto: AdConfigResponseDto) {
    val updatedConfigs = _state.value.configs.toMutableMap()
    dto.placements.forEach { placement ->
      val format = runCatching { AdFormat.valueOf(placement.format.uppercase()) }.getOrNull() ?: return@forEach
      val safeUnitId = if (_state.value.environment == AdEnvironment.TEST_DEVELOPMENT) {
        format.officialTestUnitId
      } else {
        placement.adUnitId.ifBlank { format.officialTestUnitId }
      }
      updatedConfigs[format] = AdFormatConfig(
        format = format,
        enabled = placement.enabled,
        cooldownSeconds = placement.cooldownSeconds.coerceAtLeast(0),
        dailyCap = placement.dailyCap.coerceAtLeast(1),
        rewardUnit = CurrencyUnit.QR_XP,
        rewardAmount = placement.rewardAmount.coerceAtLeast(0L),
        adUnitId = safeUnitId,
      )
    }

    val rewardedCap = updatedConfigs[AdFormat.REWARDED]?.dailyCap ?: 8
    _state.update {
      it.copy(
        configs = updatedConfigs,
        rewardedDailyCap = rewardedCap,
      )
    }
    preloadEnabledFormats()
  }

  fun evaluatePlacement(format: AdFormat): AdPlacementDecision {
    val current = _state.value
    if (!current.canLoadAds) {
      return AdPlacementDecision.ConsentRequired("Confirme o consentimento UMP antes de carregar anúncios.")
    }
    val config = current.configs[format]
      ?: return AdPlacementDecision.FormatDisabled("Formato ${format.label} não configurado.")
    if (!config.enabled) {
      return AdPlacementDecision.FormatDisabled("Formato ${format.label} desativado na configuração remota.")
    }
    if (format.isFullscreen && current.isFullscreenAdActive) {
      return AdPlacementDecision.OverlapBlocked("Já existe um anúncio em tela cheia em exibição.")
    }
    val countToday = dailyImpressionCounts[format] ?: 0
    if (countToday >= config.dailyCap) {
      return AdPlacementDecision.DailyCapReached(config.dailyCap)
    }
    if (config.cooldownSeconds > 0) {
      val lastMs = lastImpressionEpochMs[format]
      if (lastMs != null) {
        val elapsedSec = ((nowEpochMsProvider() - lastMs) / 1000L).coerceAtLeast(0L)
        if (elapsedSec < config.cooldownSeconds) {
          return AdPlacementDecision.CooldownActive(config.cooldownSeconds - elapsedSec)
        }
      }
    }
    return AdPlacementDecision.Allowed
  }

  fun refreshCooldownState() {
    val config = _state.value.configs[AdFormat.REWARDED] ?: return
    val lastMs = lastImpressionEpochMs[AdFormat.REWARDED]
    val remaining = if (lastMs == null || config.cooldownSeconds <= 0) {
      0L
    } else {
      val elapsedSec = ((nowEpochMsProvider() - lastMs) / 1000L).coerceAtLeast(0L)
      (config.cooldownSeconds - elapsedSec).coerceAtLeast(0L)
    }
    _state.update { it.copy(rewardedCooldownRemainingSec = remaining) }
  }

  fun requestRewardedAdPresentation(format: AdFormat = AdFormat.REWARDED): AdRewardOutcome {
    require(format == AdFormat.REWARDED || format == AdFormat.REWARDED_INTERSTITIAL) {
      "Apenas formatos recompensados podem conceder QR-XP."
    }

    when (val decision = evaluatePlacement(format)) {
      is AdPlacementDecision.ConsentRequired -> return AdRewardOutcome.Blocked(decision.reason)
      is AdPlacementDecision.FormatDisabled -> return AdRewardOutcome.Blocked(decision.reason)
      is AdPlacementDecision.OverlapBlocked -> return AdRewardOutcome.Blocked(decision.reason)
      is AdPlacementDecision.DailyCapReached -> {
        return AdRewardOutcome.Blocked("Limite diário de ${decision.dailyCap} vídeos recompensados atingido.")
      }
      is AdPlacementDecision.CooldownActive -> {
        refreshCooldownState()
        return AdRewardOutcome.Blocked("Aguarde ${decision.remainingSeconds}s para o próximo vídeo recompensado.")
      }
      AdPlacementDecision.Allowed -> Unit
    }

    val config = _state.value.configs.getValue(format)
    _state.update { it.copy(isFullscreenAdActive = true) }
    val shown = sdkBridge.showFullscreen(format, config.adUnitId)
    if (!shown) {
      _state.update { it.copy(isFullscreenAdActive = false) }
      return AdRewardOutcome.Blocked("Anúncio indisponível no momento. Tente novamente em instantes.")
    }

    val nowMs = nowEpochMsProvider()
    lastImpressionEpochMs[format] = nowMs
    val updatedCount = (dailyImpressionCounts[format] ?: 0) + 1
    dailyImpressionCounts[format] = updatedCount
    val txId = "admob-ssv-${UUID.randomUUID()}"

    _state.update { current ->
      current.copy(
        isFullscreenAdActive = false,
        todayRewardedCount = if (format == AdFormat.REWARDED) updatedCount else current.todayRewardedCount,
        rewardedCooldownRemainingSec = config.cooldownSeconds.toLong(),
        lastAdNetworkTxId = txId,
      )
    }

    return AdRewardOutcome.Credited(
      adNetworkTxId = txId,
      rewardXp = config.rewardAmount.coerceAtLeast(80L),
      format = format,
    )
  }
}
