package com.example.domain.config

import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdFormatConfig
import com.example.domain.model.AchievementCategory
import com.example.domain.model.AchievementItem
import com.example.domain.model.AchievementState
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.MissionCategory
import com.example.domain.model.MissionItem
import com.example.domain.model.RewardOffer
import com.example.domain.model.RewardOrigin
import com.example.domain.model.StoreCategory
import com.example.domain.model.StoreProduct
import com.example.domain.model.UserLevelTier

/**
 * Fonte única, centralizada e versionada das regras econômicas e limites operacionais
 * do QR CASH GAME na arquitetura Local-First (Seção 03).
 *
 * Inclui a decisão definitiva aprovada pelo proprietário para o QR Friends:
 * indicador e indicado recebem 5 U$-D cada mediante evento remoto confirmado (sem exigir 1ª NFC-e).
 */
object EconomyRulesConfig {
  const val RULE_VERSION = "v1.0"

  // Parâmetros econômicos fixos no aplicativo
  const val PROVISIONAL_CASHBACK_BPS = 200L // 2,00% (referência provisória preservada; redefinição pendente)
  const val QR_COIN_PER_USD_UNIT = 100_000L // 100.000 QR-COIN = 1 U$-D (confirmado)
  const val MICROS_PER_USD_UNIT = 1_000_000L
  const val QR_COIN_PER_MICRO_USD = 10L
  const val REFERRAL_REFERRER_REWARD_USD_MICROS = 5_000_000L // Indicador: 5 U$-D (aprovado definitivamente)
  const val REFERRAL_REFEREE_REWARD_USD_MICROS = 5_000_000L // Indicado: 5 U$-D (aprovado definitivamente)
  const val REFERRAL_REWARD_USD_MICROS = REFERRAL_REFERRER_REWARD_USD_MICROS // Compatibilidade: 5 U$-D
  const val INTERNAL_GOAL_USD_MICROS = 500_000_000L // 500 U$-D (confirmado; benefício final pendente)

  // Recompensas fixas em QR-XP (exclusivas de progressão; jamais moeda da loja)
  const val FISCAL_SCAN_XP_REWARD = 45L
  const val DAILY_CHECKIN_XP_REWARD = 120L
  const val REWARDED_AD_XP_REWARD = 80L // Travado em QR-XP (ADR-005)
  const val REWARDED_AD_COOLDOWN_SECONDS = 60
  const val REWARDED_AD_DAILY_CAP = 8

  // Limites e intervalos operacionais de segurança local (Seção 05)
  const val MIN_PASSWORD_LENGTH = 8
  const val MIN_USERNAME_LENGTH = 3
  const val REFERRAL_ID_MIN_LENGTH = 4
  const val REFERRAL_ID_MAX_LENGTH = 8
  const val AUTH_MAX_FAILED_ATTEMPTS = 5
  const val AUTH_LOCKOUT_SECONDS = 60L
  val AUTO_LOCK_MINUTES_OPTIONS = listOf(0, 1, 5, 15)

  val levelTiers: List<UserLevelTier> = listOf(
    UserLevelTier(1, "Bronze", 0L, 0xFFCD7F32, 0xFF8C4A1F, "Acesso ao ecossistema básico"),
    UserLevelTier(2, "Prata", 500L, 0xFFC0C9E0, 0xFF7B87A6, "Desbloqueia molduras Prata"),
    UserLevelTier(3, "Ouro", 1_500L, 0xFFFFC857, 0xFFD98E14, "Bônus de QR-XP em missões"),
    UserLevelTier(4, "Platina", 3_500L, 0xFF66E8FF, 0xFF2882B8, "Prioridade em campanhas sazonais"),
    UserLevelTier(5, "Diamante", 7_000L, 0xFF00D9FF, 0xFF4268FF, "Emblema cristalino animado"),
    UserLevelTier(6, "Elite", 12_000L, 0xFF7938F2, 0xFF4268FF, "Personalização Cyber Elite"),
    UserLevelTier(7, "Lendário", 20_000L, 0xFFEC4899, 0xFF7938F2, "Aura holográfica de perfil"),
    UserLevelTier(8, "Mestre", 32_000L, 0xFF00E6A0, 0xFF00A878, "Estatísticas avançadas de consumo"),
    UserLevelTier(9, "Imperial", 50_000L, 0xFFFFC857, 0xFFEC4899, "Distintivo Imperial exclusivo"),
    UserLevelTier(10, "Supreme", 80_000L, 0xFF00D9FF, 0xFFFFC857, "Status máximo da plataforma"),
  )

  fun computeLevel(xp: Long): UserLevelTier {
    return levelTiers.lastOrNull { xp >= it.minXp } ?: levelTiers.first()
  }

  val initialMissions: List<MissionItem> = listOf(
    MissionItem(
      id = "mis-1",
      title = "Primeira Leitura",
      description = "Escaneie sua 1ª nota fiscal válida.",
      category = MissionCategory.DAILY,
      progressCurrent = 0,
      progressTarget = 1,
      rewardXp = 150L,
      isClaimed = false,
    ),
    MissionItem(
      id = "mis-2",
      title = "Rota de Supermercado",
      description = "Registre 5 compras válidas na sua conta local.",
      category = MissionCategory.WEEKLY,
      progressCurrent = 0,
      progressTarget = 5,
      rewardXp = 450L,
      isClaimed = false,
    ),
    MissionItem(
      id = "mis-3",
      title = "Alquimista Digital",
      description = "Realize uma conversão de QR-COIN para U\$-D.",
      category = MissionCategory.PERMANENT,
      progressCurrent = 0,
      progressTarget = 1,
      rewardXp = 300L,
      isClaimed = false,
    ),
    MissionItem(
      id = "mis-4",
      title = "Fechamento do Mês",
      description = "Acumule 12 notas fiscais validadas.",
      category = MissionCategory.MONTHLY,
      progressCurrent = 0,
      progressTarget = 12,
      rewardXp = 900L,
      isClaimed = false,
    ),
    MissionItem(
      id = "mis-5",
      title = "Colecionador da QR Store",
      description = "Adquira 1 personalização na QR Store usando U\$-D.",
      category = MissionCategory.SEASONAL,
      progressCurrent = 0,
      progressTarget = 1,
      rewardXp = 1_200L,
      isClaimed = false,
    ),
  )

  val initialAchievements: List<AchievementItem> = listOf(
    AchievementItem("ach-1", "Primeiro Código", "Valide sua primeira NFC-e", AchievementCategory.SCANNING, AchievementState.LOCKED, 100L, 0),
    AchievementItem("ach-2", "Sequência de Fogo", "7 dias seguidos de check-in", AchievementCategory.ACTIVITY, AchievementState.LOCKED, 250L, 0),
    AchievementItem("ach-3", "Cofre Milionário", "Acumule 1.000.000 QR-COIN", AchievementCategory.ECONOMY, AchievementState.LOCKED, 500L, 0),
    AchievementItem("ach-4", "Primeira Conversão", "Converta QR-COIN em U\$-D", AchievementCategory.CONVERSION, AchievementState.LOCKED, 200L, 0),
    AchievementItem("ach-5", "Ascensão Diamante", "Alcance o Nível 05 Diamante", AchievementCategory.EVOLUTION, AchievementState.LOCKED, 600L, 0),
    AchievementItem("ach-6", "Explorador da Loja", "Adquira seu 1º item na QR Store", AchievementCategory.EXPLORATION, AchievementState.LOCKED, 150L, 0),
    AchievementItem("ach-7", "Embaixador Verificado", "3 indicações qualificadas", AchievementCategory.REFERRAL, AchievementState.LOCKED, 400L, 0),
    AchievementItem("ach-8", "Guardião de Missões", "Conclua 3 missões internas", AchievementCategory.PARTICIPATION, AchievementState.LOCKED, 800L, 0),
    AchievementItem("ach-9", "Lenda Supreme", "Alcance o Nível 10 Supreme", AchievementCategory.SPECIAL, AchievementState.LOCKED, 2_500L, 0),
  )

  val initialRewardOffers: List<RewardOffer> = listOf(
    RewardOffer(
      id = "rew-1",
      title = "Semana Supermercados +50% QR-XP",
      partnerName = "Campanha Interna Local",
      origin = RewardOrigin.CAMPAIGN,
      eligibilityRule = "Notas fiscais de supermercados acima de R$ 80,00.",
      validityLabel = "Regra vigente $RULE_VERSION",
      benefitBadge = "+50% QR-XP",
    ),
    RewardOffer(
      id = "rew-2",
      title = "Cupom 10% Cafeteria Express",
      partnerName = "Café Prisma (Demonstrativo)",
      origin = RewardOrigin.COUPON,
      eligibilityRule = "Disponível a partir do Nível 03 Ouro.",
      validityLabel = "Válido até 31/12/2026",
      benefitBadge = "10% OFF",
    ),
    RewardOffer(
      id = "rew-3",
      title = "Bônus de Evolução Diamante",
      partnerName = "QR CASH GAME",
      origin = RewardOrigin.PROGRESSION,
      eligibilityRule = "Exclusivo para jogadores Nível 05+.",
      validityLabel = "Permanente",
      benefitBadge = "Moldura Especial",
    ),
  ).let { offers ->
    // No real external coupons or unimplemented campaign promises in production.
    if (com.example.BuildConfig.DEBUG) offers else emptyList()
  }

  // Catálogo oficial v1.0 da QR Store — exclusivamente em U$-D (Seção 11)
  val storeCatalog: List<StoreProduct> = listOf(
    StoreProduct("str-1", "Tema Obsidian Gold", "Acentos dourados de alto contraste", StoreCategory.THEME, 2_000_000L, false, 0xFFFFC857, isDemoPrice = false),
    StoreProduct("str-2", "Moldura Prisma Ciano", "Aura luminosa ao redor do avatar", StoreCategory.FRAME, 1_500_000L, false, 0xFF00D9FF, isDemoPrice = false),
    StoreProduct("str-3", "Emblema Titã Cyber", "Distintivo animado de perfil", StoreCategory.EMBLEM, 3_000_000L, false, 0xFF7938F2, isDemoPrice = false),
    StoreProduct("str-4", "Efeito Chuva de Moedas", "Animação extra na recompensa", StoreCategory.EFFECT, 4_000_000L, false, 0xFF00E6A0, isDemoPrice = false),
    StoreProduct("str-5", "Analítica Avançada", "Comparativo mensal estendido", StoreCategory.FEATURE, 5_000_000L, false, 0xFF4268FF, isDemoPrice = false),
  )

  fun defaultAdConfigs(): Map<AdFormat, AdFormatConfig> = mapOf(
    AdFormat.BANNER to AdFormatConfig(AdFormat.BANNER, enabled = true, cooldownSeconds = 0, dailyCap = 100),
    AdFormat.NATIVE to AdFormatConfig(AdFormat.NATIVE, enabled = true, cooldownSeconds = 0, dailyCap = 100),
    AdFormat.INTERSTITIAL to AdFormatConfig(AdFormat.INTERSTITIAL, enabled = false, cooldownSeconds = 180, dailyCap = 4),
    AdFormat.REWARDED to AdFormatConfig(
      format = AdFormat.REWARDED,
      enabled = true,
      cooldownSeconds = REWARDED_AD_COOLDOWN_SECONDS,
      dailyCap = REWARDED_AD_DAILY_CAP,
      rewardUnit = CurrencyUnit.QR_XP,
      rewardAmount = REWARDED_AD_XP_REWARD,
    ),
    AdFormat.REWARDED_INTERSTITIAL to AdFormatConfig(
      format = AdFormat.REWARDED_INTERSTITIAL,
      enabled = false,
      cooldownSeconds = 120,
      dailyCap = 4,
      rewardUnit = CurrencyUnit.QR_XP,
      rewardAmount = REWARDED_AD_XP_REWARD,
    ),
    AdFormat.APP_OPEN to AdFormatConfig(AdFormat.APP_OPEN, enabled = false, cooldownSeconds = 300, dailyCap = 3),
  )
}
