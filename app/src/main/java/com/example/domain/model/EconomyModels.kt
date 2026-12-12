package com.example.domain.model

import com.example.domain.config.EconomyRulesConfig
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

enum class ThemeMode(val label: String) {
  DARK("Escuro Premium"),
  LIGHT("Claro Premium"),
  SYSTEM("Automático (Sistema)"),
}

enum class CurrencyUnit {
  QR_COIN,
  USD_UNIT,
  QR_XP,
}

object EconomicConstants {
  const val RULE_VERSION = EconomyRulesConfig.RULE_VERSION
  const val DEMO_CASHBACK_BPS = EconomyRulesConfig.PROVISIONAL_CASHBACK_BPS
  const val QR_COIN_PER_USD_UNIT = EconomyRulesConfig.QR_COIN_PER_USD_UNIT
  const val MICROS_PER_USD_UNIT = EconomyRulesConfig.MICROS_PER_USD_UNIT
  const val REFERRAL_REFERRER_REWARD_USD_MICROS = EconomyRulesConfig.REFERRAL_REFERRER_REWARD_USD_MICROS
  const val REFERRAL_REFEREE_REWARD_USD_MICROS = EconomyRulesConfig.REFERRAL_REFEREE_REWARD_USD_MICROS
  const val REFERRAL_REWARD_USD_MICROS = EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS
  const val INTERNAL_GOAL_USD_MICROS = EconomyRulesConfig.INTERNAL_GOAL_USD_MICROS
  const val QR_COIN_PER_MICRO_USD = EconomyRulesConfig.QR_COIN_PER_MICRO_USD
}

/**
 * Exact-precision virtual economy arithmetic using integer minor units and BigDecimal.
 * Floating-point types (Float/Double) are strictly forbidden for currency calculations.
 */
object ExactEconomyMath {
  private val ptBrLocale = Locale("pt", "BR")

  fun calculateDemoCashbackQrCoins(
    purchaseAmountCents: Long,
    cashbackBps: Long = EconomyRulesConfig.PROVISIONAL_CASHBACK_BPS,
  ): Long {
    if (purchaseAmountCents <= 0L || cashbackBps <= 0L) return 0L
    // Simulation rule: 100 QR-COIN per R$1.00 of eligible cashback base (2% of R$100 = R$2,00 -> 200 * 10 = 2,000 QR-COIN)
    val cents = BigDecimal.valueOf(purchaseAmountCents)
    val bps = BigDecimal.valueOf(cashbackBps)
    val reward = cents
      .multiply(bps)
      .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.DOWN)
      .multiply(BigDecimal.TEN)
    return reward.longValueExact().coerceAtLeast(10L)
  }

  fun convertQrCoinToUsdMicros(qrCoinsToConvert: Long): Long {
    if (qrCoinsToConvert <= 0L) return 0L
    val coins = BigDecimal.valueOf(qrCoinsToConvert)
    val micros = coins
      .multiply(BigDecimal.valueOf(EconomicConstants.MICROS_PER_USD_UNIT))
      .divide(BigDecimal.valueOf(EconomicConstants.QR_COIN_PER_USD_UNIT), 0, RoundingMode.DOWN)
    return micros.longValueExact()
  }

  fun internalGoalProgressRatio(usdMicros: Long): Float {
    if (usdMicros <= 0L) return 0f
    val ratio = BigDecimal.valueOf(usdMicros)
      .divide(BigDecimal.valueOf(EconomicConstants.INTERNAL_GOAL_USD_MICROS), 4, RoundingMode.DOWN)
    return ratio.toFloat().coerceIn(0f, 1f)
  }

  fun formatInteger(value: Long): String {
    val formatter = NumberFormat.getIntegerInstance(ptBrLocale)
    return formatter.format(value)
  }

  fun formatUsdUnit(micros: Long): String {
    val bd = BigDecimal.valueOf(micros)
      .divide(BigDecimal.valueOf(EconomicConstants.MICROS_PER_USD_UNIT), 2, RoundingMode.DOWN)
    val formatter = NumberFormat.getNumberInstance(ptBrLocale).apply {
      minimumFractionDigits = 2
      maximumFractionDigits = 2
    }
    return "${formatter.format(bd)} U\$-D"
  }

  fun formatBrlFromCents(cents: Long): String {
    val bd = BigDecimal.valueOf(cents).divide(BigDecimal.valueOf(100L), 2, RoundingMode.DOWN)
    val formatter = NumberFormat.getCurrencyInstance(ptBrLocale)
    return formatter.format(bd)
  }
}

data class WalletSnapshot(
  val qrCoinBalance: Long,
  val usdUnitMicros: Long,
  val qrXpBalance: Long,
  val pendingQrCoin: Long,
  val hasReachedInternalGoal: Boolean = usdUnitMicros >= EconomicConstants.INTERNAL_GOAL_USD_MICROS,
  val ruleVersion: String = EconomicConstants.RULE_VERSION,
)

enum class ReceiptStatus(val label: String) {
  VALIDATED("Validada"),
  PENDING("Em análise"),
  REJECTED("Recusada"),
}

data class FiscalReceipt(
  val id: String,
  val accessKey: String,
  val merchantName: String,
  val merchantCategory: String,
  val uf: String,
  val purchaseAmountCents: Long,
  val issuedAtLabel: String,
  val qrCoinAwarded: Long,
  val status: ReceiptStatus,
  val rejectionReason: String? = null,
)

enum class LedgerDirection {
  CREDIT,
  DEBIT,
}

data class LedgerEntry(
  val id: String,
  val title: String,
  val subtitle: String,
  val unit: CurrencyUnit,
  val direction: LedgerDirection,
  val amountRaw: Long,
  val timestampLabel: String,
  val ruleVersion: String = EconomicConstants.RULE_VERSION,
)

data class ConversionRecord(
  val id: String,
  val qrCoinSpent: Long,
  val usdMicrosReceived: Long,
  val rateLabel: String,
  val timestampLabel: String,
)

enum class MissionCategory(val label: String) {
  DAILY("Diária"),
  WEEKLY("Semanal"),
  MONTHLY("Mensal"),
  PERMANENT("Permanente"),
  SPECIAL("Especial"),
  SEASONAL("Sazonal"),
}

data class MissionItem(
  val id: String,
  val title: String,
  val description: String,
  val category: MissionCategory,
  val progressCurrent: Int,
  val progressTarget: Int,
  val rewardXp: Long,
  val isClaimed: Boolean,
)

data class UserLevelTier(
  val level: Int,
  val name: String,
  val minXp: Long,
  val primaryHex: Long,
  val secondaryHex: Long,
  val perkSummary: String,
)

enum class AchievementCategory(val label: String) {
  SCANNING("Escaneamento"),
  ACTIVITY("Atividade"),
  ECONOMY("Economia"),
  CONVERSION("Conversões"),
  EVOLUTION("Evolução"),
  EXPLORATION("Exploração"),
  REFERRAL("Indicações"),
  PARTICIPATION("Participação"),
  SPECIAL("Especiais"),
}

enum class AchievementState(val label: String) {
  LOCKED("Bloqueada"),
  AVAILABLE("Disponível"),
  COMPLETED("Concluída"),
}

data class AchievementItem(
  val id: String,
  val title: String,
  val description: String,
  val category: AchievementCategory,
  val state: AchievementState,
  val rewardXp: Long,
  val progressPercent: Int,
)

enum class ReferralStatus(val label: String) {
  QUALIFIED("Qualificada"),
  PENDING("Pendente"),
  BLOCKED("Bloqueada (Antifraude)"),
}

data class ReferralGuest(
  val id: String,
  val displayName: String,
  val joinedLabel: String,
  val status: ReferralStatus,
  val rewardMicros: Long,
)

enum class RewardOrigin(val label: String) {
  CAMPAIGN("Campanha Patrocinada"),
  COUPON("Cupom Comercial"),
  PROGRESSION("Benefício de Nível"),
  PARTNERSHIP("Parceria"),
  SEASONAL("Evento Sazonal"),
}

data class RewardOffer(
  val id: String,
  val title: String,
  val partnerName: String,
  val origin: RewardOrigin,
  val eligibilityRule: String,
  val validityLabel: String,
  val benefitBadge: String,
)

enum class StoreCategory(val label: String) {
  THEME("Temas"),
  FRAME("Molduras"),
  EMBLEM("Emblemas"),
  EFFECT("Efeitos"),
  FEATURE("Recursos"),
}

data class StoreProduct(
  val id: String,
  val name: String,
  val description: String,
  val category: StoreCategory,
  val priceUsdMicros: Long,
  val isUnlocked: Boolean,
  val accentHex: Long,
  val isDemoPrice: Boolean = false,
  val isEquipped: Boolean = false,
)

data class NotificationItem(
  val id: String,
  val title: String,
  val message: String,
  val categoryLabel: String,
  val timeAgo: String,
  val isUnread: Boolean,
)

data class UserProfile(
  val displayName: String,
  val handle: String,
  val memberSince: String,
  val level: Int,
  val levelName: String,
  val referralCode: String,
  val activeFrameName: String,
  val dailyStreakDays: Int,
  val receiptsValidatedCount: Int,
  val accountId: String = "local-account",
  val username: String = handle.removePrefix("@"),
  val activeThemeId: String? = null,
  val activeEmblemName: String? = null,
  val activeEffectName: String? = null,
  val advancedAnalyticsUnlocked: Boolean = false,
)
