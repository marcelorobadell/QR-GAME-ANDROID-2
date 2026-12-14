package com.example.domain.ads

import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.CurrencyUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Arquitetura modular Local-First de monetização Google AdMob (Seção 10).
 *
 * - IDs oficiais de teste do AdMob durante desenvolvimento e homologação.
 * - Consentimento UMP explícito antes de carregar formatos.
 * - Controle de frequência (cooldown + teto diário), prevenção de sobreposição e cache local.
 * - Bloqueio estrutural absoluto de recompensa em U$-D: apenas QR-XP (nunca moeda da loja).
 *
 * Limitação técnica documentada (Local-First sem backend SSV ativo):
 * sem servidor SSV em produção, a confirmação ocorre localmente via callback do SDK/adapter,
 * mantendo rastreabilidade de idAdNetworkTxId para evitar duplicidade local na mesma conta.
 */
enum class AdFormat(
  val label: String,
  val officialTestUnitId: String,
  val isFullscreen: Boolean,
) {
  BANNER("Banner", "ca-app-pub-3940256099942544/9214589741", false),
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

data class AdLocalPlacementOverride(
  val format: AdFormat,
  val enabled: Boolean,
  val cooldownSeconds: Int,
  val dailyCap: Int,
  val rewardAmountXp: Long = 0L,
  val productionAdUnitId: String = "",
)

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
  val privacyOptionsRequired: Boolean = false,
  val isFullscreenAdActive: Boolean = false,
  val loadedFormats: Set<AdFormat> = emptySet(),
  val todayRewardedCount: Int = 0,
  val rewardedDailyCap: Int = EconomyRulesConfig.REWARDED_AD_DAILY_CAP,
  val rewardedCooldownRemainingSec: Long = 0L,
  val lastAdNetworkTxId: String? = null,
  val configs: Map<AdFormat, AdFormatConfig> = EconomyRulesConfig.defaultAdConfigs(),
) {
  val canLoadAds: Boolean
    get() = sdkAdapterReady && (umpStatus == UmpConsentStatus.OBTAINED || umpStatus == UmpConsentStatus.NOT_REQUIRED)
}

interface AdMobSdkBridge {
  fun preload(format: AdFormat, adUnitId: String): Boolean
  fun showFullscreen(format: AdFormat, adUnitId: String): Boolean
}

/** No synthetic success in the app runtime. Tests may explicitly supply the fake bridge. */
class UnavailableAdMobSdkBridge : AdMobSdkBridge {
  override fun preload(format: AdFormat, adUnitId: String) = false
  override fun showFullscreen(format: AdFormat, adUnitId: String) = false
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
  private val sdkBridge: AdMobSdkBridge = UnavailableAdMobSdkBridge(),
  private val nowEpochMsProvider: () -> Long = { System.currentTimeMillis() },
) {
  private val _state = MutableStateFlow(AdMobModuleState())
  val state: StateFlow<AdMobModuleState> = _state.asStateFlow()

  private val lastImpressionEpochMs = mutableMapOf<AdFormat, Long>()
  private val dailyImpressionCounts = mutableMapOf<AdFormat, Int>()
  private val processedTxIds = mutableSetOf<String>()

  fun configureMvp(environment: AdEnvironment, bannerId: String, rewardedId: String) {
    _state.update { current ->
      current.copy(
        environment = environment,
        sdkAdapterReady = false,
        umpStatus = UmpConsentStatus.REQUIRED,
        loadedFormats = emptySet(),
        configs = current.configs.mapValues { (format, config) ->
          val unitId = when (format) {
            AdFormat.BANNER -> bannerId
            AdFormat.REWARDED -> rewardedId
            else -> ""
          }
          config.copy(enabled = config.enabled && unitId.isNotBlank(), adUnitId = unitId)
        },
      )
    }
  }

  /** Called exclusively after the real UMP and SDK checks in the application. */
  fun updateSdkConsent(allowed: Boolean, privacyOptionsRequired: Boolean) {
    _state.update {
      it.copy(
        sdkAdapterReady = allowed,
        umpStatus = if (allowed) UmpConsentStatus.OBTAINED else UmpConsentStatus.REQUIRED,
        privacyOptionsRequired = privacyOptionsRequired,
        loadedFormats = emptySet(),
      )
    }
  }

  fun hydrateDailyUsage(
    todayRewardedCount: Int,
    lastRewardedEpochMs: Long?,
    knownTxIds: Set<String> = emptySet(),
  ) {
    dailyImpressionCounts[AdFormat.REWARDED] = todayRewardedCount.coerceAtLeast(0)
    if (lastRewardedEpochMs != null && lastRewardedEpochMs > 0L) {
      lastImpressionEpochMs[AdFormat.REWARDED] = lastRewardedEpochMs
    } else {
      lastImpressionEpochMs.remove(AdFormat.REWARDED)
    }
    processedTxIds.clear()
    processedTxIds.addAll(knownTxIds)
    val config = _state.value.configs[AdFormat.REWARDED]
    val cooldownRemaining = if (lastRewardedEpochMs != null && config != null && config.cooldownSeconds > 0) {
      val elapsed = ((nowEpochMsProvider() - lastRewardedEpochMs) / 1000L).coerceAtLeast(0L)
      (config.cooldownSeconds - elapsed).coerceAtLeast(0L)
    } else {
      0L
    }
    _state.update {
      it.copy(
        todayRewardedCount = todayRewardedCount.coerceAtLeast(0),
        rewardedCooldownRemainingSec = cooldownRemaining,
      )
    }
  }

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

  fun applyLocalOverrides(overrides: List<AdLocalPlacementOverride>) {
    val updatedConfigs = _state.value.configs.toMutableMap()
    overrides.forEach { placement ->
      val safeUnitId = if (_state.value.environment == AdEnvironment.TEST_DEVELOPMENT) {
        placement.format.officialTestUnitId
      } else {
        placement.productionAdUnitId.ifBlank { placement.format.officialTestUnitId }
      }
      updatedConfigs[placement.format] = AdFormatConfig(
        format = placement.format,
        enabled = placement.enabled,
        cooldownSeconds = placement.cooldownSeconds.coerceAtLeast(0),
        dailyCap = placement.dailyCap.coerceAtLeast(1),
        rewardUnit = CurrencyUnit.QR_XP,
        rewardAmount = placement.rewardAmountXp.coerceAtLeast(0L),
        adUnitId = safeUnitId,
      )
    }

    val rewardedCap = updatedConfigs[AdFormat.REWARDED]?.dailyCap ?: EconomyRulesConfig.REWARDED_AD_DAILY_CAP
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
      return AdPlacementDecision.FormatDisabled("Formato ${format.label} desativado na configuração local.")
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

  suspend fun requestRewardedAdPresentation(
    format: AdFormat = AdFormat.REWARDED,
    externalCallbackTxId: String? = null,
    presentation: suspend (AdFormatConfig) -> Boolean = { sdkBridge.showFullscreen(it.format, it.adUnitId) },
  ): AdRewardOutcome {
    require(format == AdFormat.REWARDED || format == AdFormat.REWARDED_INTERSTITIAL) {
      "Apenas formatos recompensados podem conceder QR-XP."
    }

    val txId = externalCallbackTxId?.trim()?.takeIf { it.isNotBlank() }
      ?: "admob-local-${UUID.randomUUID()}"

    if (processedTxIds.contains(txId)) {
      return AdRewardOutcome.Blocked("Transação de anúncio já contabilizada localmente (duplicidade bloqueada).")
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
    val earned = try {
      presentation(config)
    } finally {
      _state.update { it.copy(isFullscreenAdActive = false) }
    }
    if (!earned) {
      return AdRewardOutcome.Blocked("Anúncio indisponível ou encerrado sem recompensa. Tente novamente quando desejar.")
    }

    val nowMs = nowEpochMsProvider()
    processedTxIds.add(txId)
    lastImpressionEpochMs[format] = nowMs
    val updatedCount = (dailyImpressionCounts[format] ?: 0) + 1
    dailyImpressionCounts[format] = updatedCount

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
      rewardXp = config.rewardAmount.coerceAtLeast(EconomyRulesConfig.REWARDED_AD_XP_REWARD),
      format = format,
    )
  }
}
