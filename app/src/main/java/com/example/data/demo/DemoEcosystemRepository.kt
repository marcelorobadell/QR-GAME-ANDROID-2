package com.example.data.demo

import com.example.domain.model.AchievementCategory
import com.example.domain.model.AchievementItem
import com.example.domain.model.AchievementState
import com.example.domain.model.ConversionRecord
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.EconomicConstants
import com.example.domain.model.ExactEconomyMath
import com.example.domain.model.FiscalReceipt
import com.example.domain.model.LedgerDirection
import com.example.domain.model.LedgerEntry
import com.example.domain.model.MissionCategory
import com.example.domain.model.MissionItem
import com.example.domain.model.NotificationItem
import com.example.domain.model.ReceiptStatus
import com.example.domain.model.ReferralGuest
import com.example.domain.model.ReferralStatus
import com.example.domain.model.RewardOffer
import com.example.domain.model.RewardOrigin
import com.example.domain.model.StoreCategory
import com.example.domain.model.StoreProduct
import com.example.domain.model.UserLevelTier
import com.example.domain.model.UserProfile
import com.example.domain.model.WalletSnapshot
import com.example.data.remote.LedgerEntryDto
import com.example.data.remote.RewardOfferDto
import com.example.data.remote.StoreProductDto
import com.example.data.remote.WalletDto
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.NfeQrParser
import com.example.domain.fiscal.ParsedFiscalKey
import com.example.ui.components.QrXpMicrointeractionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

sealed class FiscalScanOutcome {
  data class Accepted(val receipt: FiscalReceipt, val parsed: ParsedFiscalKey) : FiscalScanOutcome()
  data class Duplicate(val reason: String) : FiscalScanOutcome()
  data class Invalid(val reason: String) : FiscalScanOutcome()
}

sealed class ReferralLinkOutcome {
  data class Accepted(val normalizedCode: String) : ReferralLinkOutcome()
  data class Rejected(val reason: String) : ReferralLinkOutcome()
}

data class DemoEcosystemState(
  val isDemoMode: Boolean = true,
  val profile: UserProfile,
  val wallet: WalletSnapshot,
  val dailyCheckInDone: Boolean,
  val appliedReferralCode: String? = null,
  val receipts: List<FiscalReceipt>,
  val ledger: List<LedgerEntry>,
  val conversions: List<ConversionRecord>,
  val missions: List<MissionItem>,
  val levels: List<UserLevelTier>,
  val achievements: List<AchievementItem>,
  val referrals: List<ReferralGuest>,
  val rewards: List<RewardOffer>,
  val storeProducts: List<StoreProduct>,
  val notifications: List<NotificationItem>,
)

/**
 * Isolated demonstration data repository for Phase 01 UI/UX preview.
 * All balances and events are local demo simulations and must never be
 * confused with live server-verified financial balances.
 */
class DemoEcosystemRepository {

  private val _state = MutableStateFlow(initialDemoState())
  val state: StateFlow<DemoEcosystemState> = _state.asStateFlow()

  private val _lastXpEvent = MutableStateFlow<QrXpMicrointeractionEvent?>(null)
  val lastXpEvent: StateFlow<QrXpMicrointeractionEvent?> = _lastXpEvent.asStateFlow()

  fun clearLastXpEvent() {
    _lastXpEvent.value = null
  }

  fun submitFiscalScan(
    rawPayloadOrKey: String,
    merchantNameOverride: String? = null,
    purchaseCentsOverride: Long? = null,
  ): FiscalScanOutcome {
    val parsedResult = NfeQrParser.parse(rawPayloadOrKey)
    if (parsedResult is FiscalParseResult.Invalid) {
      return FiscalScanOutcome.Invalid(parsedResult.reason)
    }
    val parsed = (parsedResult as FiscalParseResult.Valid).data

    val alreadyExists = _state.value.receipts.any { existing ->
      existing.accessKey == parsed.accessKey ||
        NfeQrParser.sha256(existing.accessKey) == parsed.accessKeyHash
    }
    if (alreadyExists) {
      return FiscalScanOutcome.Duplicate(
        "Chave fiscal já registrada (${parsed.ufSigla} • nº ${parsed.documentNumber}). Duplicidade bloqueada.",
      )
    }

    val effectiveCents = parsed.extractedAmountCents
      ?: purchaseCentsOverride?.takeIf { it > 0L }
      ?: 19_850L
    val effectiveMerchant = merchantNameOverride?.trim()?.takeIf { it.isNotBlank() }
      ?: "Estabelecimento ${parsed.model.label} (${parsed.ufSigla})"

    val receipt = simulateDemoReceiptScan(
      merchantName = effectiveMerchant,
      purchaseCents = effectiveCents,
      accessKey = parsed.accessKey,
      uf = parsed.ufSigla,
    )
    return FiscalScanOutcome.Accepted(receipt = receipt, parsed = parsed)
  }

  fun simulateDemoReceiptScan(
    merchantName: String,
    purchaseCents: Long,
    accessKey: String,
    uf: String,
  ): FiscalReceipt {
    val rewardQrCoin = ExactEconomyMath.calculateDemoCashbackQrCoins(purchaseCents)
    val receipt = FiscalReceipt(
      id = "rcp-${UUID.randomUUID().toString().take(8)}",
      accessKey = accessKey,
      merchantName = merchantName,
      merchantCategory = "Supermercado",
      uf = uf,
      purchaseAmountCents = purchaseCents,
      issuedAtLabel = "Agora",
      qrCoinAwarded = rewardQrCoin,
      status = ReceiptStatus.VALIDATED,
    )
    var leveledUpTier: UserLevelTier? = null
    _state.update { current ->
      val newQrCoin = current.wallet.qrCoinBalance + rewardQrCoin
      val xpGain = 45L
      val newXp = current.wallet.qrXpBalance + xpGain
      val newLevel = computeLevel(newXp, current.levels)
      if (newLevel.level > current.profile.level) leveledUpTier = newLevel
      current.copy(
        profile = current.profile.copy(
          level = newLevel.level,
          levelName = newLevel.name,
          receiptsValidatedCount = current.profile.receiptsValidatedCount + 1,
        ),
        wallet = current.wallet.copy(
          qrCoinBalance = newQrCoin,
          qrXpBalance = newXp,
        ),
        receipts = listOf(receipt) + current.receipts,
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "NFC-e • $merchantName",
            subtitle = "Cashback 2% sobre ${ExactEconomyMath.formatBrlFromCents(purchaseCents)}",
            unit = CurrencyUnit.QR_COIN,
            direction = LedgerDirection.CREDIT,
            amountRaw = rewardQrCoin,
            timestampLabel = "Agora",
          ),
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "Bônus de Leitura",
            subtitle = "Microinteração de escaneamento NFC-e",
            unit = CurrencyUnit.QR_XP,
            direction = LedgerDirection.CREDIT,
            amountRaw = xpGain,
            timestampLabel = "Agora",
          ),
        ) + current.ledger,
      )
    }
    _lastXpEvent.value = QrXpMicrointeractionEvent(
      id = UUID.randomUUID().toString(),
      deltaXp = 45L,
      sourceLabel = "Leitura NFC-e",
      leveledUpTo = leveledUpTier,
    )
    return receipt
  }

  fun simulateDemoConversion(qrCoinsToConvert: Long): Boolean {
    val currentWallet = _state.value.wallet
    if (qrCoinsToConvert <= 0L || qrCoinsToConvert > currentWallet.qrCoinBalance) return false
    val usdMicrosGained = ExactEconomyMath.convertQrCoinToUsdMicros(qrCoinsToConvert)
    if (usdMicrosGained <= 0L) return false

    _state.update { current ->
      val updatedUsd = current.wallet.usdUnitMicros + usdMicrosGained
      current.copy(
        wallet = current.wallet.copy(
          qrCoinBalance = current.wallet.qrCoinBalance - qrCoinsToConvert,
          usdUnitMicros = updatedUsd,
          hasReachedInternalGoal = updatedUsd >= EconomicConstants.INTERNAL_GOAL_USD_MICROS,
        ),
        conversions = listOf(
          ConversionRecord(
            id = "cnv-${UUID.randomUUID().toString().take(6)}",
            qrCoinSpent = qrCoinsToConvert,
            usdMicrosReceived = usdMicrosGained,
            rateLabel = "100.000 QR-COIN = 1 U\$-D",
            timestampLabel = "Agora",
          ),
        ) + current.conversions,
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "Conversão QR-COIN → U\$-D",
            subtitle = "Taxa 100.000 : 1",
            unit = CurrencyUnit.USD_UNIT,
            direction = LedgerDirection.CREDIT,
            amountRaw = usdMicrosGained,
            timestampLabel = "Agora",
          ),
        ) + current.ledger,
      )
    }
    return true
  }

  fun claimDemoMission(missionId: String): MissionItem? {
    var claimedMission: MissionItem? = null
    var leveledUpTier: UserLevelTier? = null
    _state.update { current ->
      val target = current.missions.find { it.id == missionId } ?: return@update current
      if (target.isClaimed || target.progressCurrent < target.progressTarget) return@update current
      val newXp = current.wallet.qrXpBalance + target.rewardXp
      val newLevel = computeLevel(newXp, current.levels)
      if (newLevel.level > current.profile.level) leveledUpTier = newLevel
      claimedMission = target
      current.copy(
        profile = current.profile.copy(level = newLevel.level, levelName = newLevel.name),
        wallet = current.wallet.copy(qrXpBalance = newXp),
        missions = current.missions.map {
          if (it.id == missionId) it.copy(isClaimed = true) else it
        },
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "Missão: ${target.title}",
            subtitle = "Microinteração de missão em QR-XP",
            unit = CurrencyUnit.QR_XP,
            direction = LedgerDirection.CREDIT,
            amountRaw = target.rewardXp,
            timestampLabel = "Agora",
          ),
        ) + current.ledger,
      )
    }
    claimedMission?.let { target ->
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = target.rewardXp,
        sourceLabel = "Missão: ${target.title}",
        leveledUpTo = leveledUpTier,
      )
    }
    return claimedMission
  }

  fun triggerDailyCheckIn() {
    var checkInPerformed = false
    var leveledUpTier: UserLevelTier? = null
    val bonusXp = 120L
    _state.update { current ->
      if (current.dailyCheckInDone) return@update current
      checkInPerformed = true
      val newXp = current.wallet.qrXpBalance + bonusXp
      val newLevel = computeLevel(newXp, current.levels)
      if (newLevel.level > current.profile.level) leveledUpTier = newLevel
      current.copy(
        dailyCheckInDone = true,
        profile = current.profile.copy(
          dailyStreakDays = current.profile.dailyStreakDays + 1,
          level = newLevel.level,
          levelName = newLevel.name,
        ),
        wallet = current.wallet.copy(qrXpBalance = newXp),
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "Check-in Diário (${current.profile.dailyStreakDays + 1} dias)",
            subtitle = "Microinteração diária em QR-XP",
            unit = CurrencyUnit.QR_XP,
            direction = LedgerDirection.CREDIT,
            amountRaw = bonusXp,
            timestampLabel = "Agora",
          ),
        ) + current.ledger,
      )
    }
    if (checkInPerformed) {
      _lastXpEvent.value = QrXpMicrointeractionEvent(
        id = UUID.randomUUID().toString(),
        deltaXp = bonusXp,
        sourceLabel = "Check-in Diário",
        leveledUpTo = leveledUpTier,
      )
    }
  }

  fun simulateRewardedAdForXp(xpGain: Long = 80L) {
    val safeGain = xpGain.coerceAtLeast(1L)
    var leveledUpTier: UserLevelTier? = null
    _state.update { current ->
      val newXp = current.wallet.qrXpBalance + safeGain
      val newLevel = computeLevel(newXp, current.levels)
      if (newLevel.level > current.profile.level) leveledUpTier = newLevel
      current.copy(
        profile = current.profile.copy(level = newLevel.level, levelName = newLevel.name),
        wallet = current.wallet.copy(qrXpBalance = newXp),
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "Anúncio Recompensado",
            subtitle = "Apenas QR-XP • Exclusivo para progressão",
            unit = CurrencyUnit.QR_XP,
            direction = LedgerDirection.CREDIT,
            amountRaw = safeGain,
            timestampLabel = "Agora",
          ),
        ) + current.ledger,
      )
    }
    _lastXpEvent.value = QrXpMicrointeractionEvent(
      id = UUID.randomUUID().toString(),
      deltaXp = safeGain,
      sourceLabel = "Vídeo Recompensado",
      leveledUpTo = leveledUpTier,
    )
  }

  fun unlockDemoStoreProduct(productId: String): Boolean {
    val current = _state.value
    val product = current.storeProducts.find { it.id == productId } ?: return false
    if (product.isUnlocked || product.priceUsdMicros <= 0L || current.wallet.usdUnitMicros < product.priceUsdMicros) {
      return false
    }
    _state.update { state ->
      val newUsdMicros = state.wallet.usdUnitMicros - product.priceUsdMicros
      state.copy(
        wallet = state.wallet.copy(
          usdUnitMicros = newUsdMicros,
          hasReachedInternalGoal = newUsdMicros >= EconomicConstants.INTERNAL_GOAL_USD_MICROS,
        ),
        storeProducts = state.storeProducts.map {
          if (it.id == productId) it.copy(isUnlocked = true) else it
        },
        profile = if (product.category == StoreCategory.FRAME) {
          state.profile.copy(activeFrameName = product.name)
        } else {
          state.profile
        },
        ledger = listOf(
          LedgerEntry(
            id = "ldg-${UUID.randomUUID().toString().take(6)}",
            title = "QR Store: ${product.name}",
            subtitle = "Aquisição de ${product.category.label} com U\$-D",
            unit = CurrencyUnit.USD_UNIT,
            direction = LedgerDirection.DEBIT,
            amountRaw = product.priceUsdMicros,
            timestampLabel = "Agora",
          ),
        ) + state.ledger,
      )
    }
    return true
  }

  fun markAllNotificationsRead() {
    _state.update { current ->
      current.copy(notifications = current.notifications.map { it.copy(isUnread = false) })
    }
  }

  fun updateDemoProfile(displayName: String, handle: String) {
    val cleanName = displayName.trim()
    val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
    if (cleanName.isBlank() || cleanHandle.length < 2) return
    _state.update { current ->
      current.copy(
        profile = current.profile.copy(
          displayName = cleanName,
          handle = cleanHandle,
        ),
      )
    }
  }

  fun applyReferralCodeLocal(rawCode: String): ReferralLinkOutcome {
    val cleanCode = rawCode.trim().uppercase()
    if (cleanCode.length < 4 || cleanCode.length > 16 || !cleanCode.all { it.isLetterOrDigit() || it == '-' }) {
      return ReferralLinkOutcome.Rejected("Informe um código de convite válido (ex.: QRC-8A21B).")
    }
    val current = _state.value
    if (cleanCode == current.profile.referralCode.uppercase()) {
      return ReferralLinkOutcome.Rejected("Autoindicação bloqueada: você não pode usar o próprio código.")
    }
    if (!current.appliedReferralCode.isNullOrBlank()) {
      return ReferralLinkOutcome.Rejected("Esta conta já possui o código ${current.appliedReferralCode} vinculado.")
    }
    _state.update { it.copy(appliedReferralCode = cleanCode) }
    return ReferralLinkOutcome.Accepted(cleanCode)
  }

  fun applyRemoteWalletSnapshot(walletDto: WalletDto, ledgerItems: List<LedgerEntryDto>) {
    _state.update { current ->
      val newLevel = computeLevel(walletDto.qrXpBalance, current.levels)
      val mappedLedger = ledgerItems.map { item ->
        val unit = when (item.unitType) {
          "QR_COIN" -> CurrencyUnit.QR_COIN
          "USD_UNIT" -> CurrencyUnit.USD_UNIT
          else -> CurrencyUnit.QR_XP
        }
        val direction = if (item.direction == "DEBIT") LedgerDirection.DEBIT else LedgerDirection.CREDIT
        LedgerEntry(
          id = "srv-${item.id}",
          title = item.referenceType.replace('_', ' '),
          subtitle = "Saldo após: ${ExactEconomyMath.formatInteger(item.balanceAfter)}",
          unit = unit,
          direction = direction,
          amountRaw = item.amount,
          timestampLabel = item.createdAt.take(16),
          ruleVersion = walletDto.ruleVersion,
        )
      }
      current.copy(
        isDemoMode = false,
        profile = current.profile.copy(level = newLevel.level, levelName = newLevel.name),
        wallet = WalletSnapshot(
          qrCoinBalance = walletDto.qrCoinBalance,
          usdUnitMicros = walletDto.usdUnitMicros,
          qrXpBalance = walletDto.qrXpBalance,
          pendingQrCoin = walletDto.pendingQrCoin,
          hasReachedInternalGoal = walletDto.internalGoalReached,
          ruleVersion = walletDto.ruleVersion,
        ),
        ledger = if (mappedLedger.isNotEmpty()) mappedLedger else current.ledger,
      )
    }
  }

  fun applyRemoteCatalogSnapshot(
    remoteRewards: List<RewardOfferDto>,
    remoteStoreProducts: List<StoreProductDto>,
    remoteUsdUnitMicros: Long? = null,
  ) {
    _state.update { current ->
      val mappedRewards = remoteRewards.map { dto ->
        val origin = runCatching { RewardOrigin.valueOf(dto.origin.uppercase()) }
          .getOrDefault(RewardOrigin.CAMPAIGN)
        RewardOffer(
          id = dto.id,
          title = dto.title,
          partnerName = dto.partnerName,
          origin = origin,
          eligibilityRule = dto.eligibilityRule,
          validityLabel = dto.validityLabel,
          benefitBadge = dto.benefitBadge,
        )
      }
      val mappedStore = remoteStoreProducts.map { dto ->
        val category = runCatching { StoreCategory.valueOf(dto.category.uppercase()) }
          .getOrDefault(StoreCategory.FEATURE)
        val parsedColor = parseHexColorLong(dto.accentHex)
        StoreProduct(
          id = dto.id,
          name = dto.name,
          description = dto.description,
          category = category,
          priceUsdMicros = dto.priceUsdMicros,
          isUnlocked = dto.isUnlocked,
          accentHex = parsedColor,
          isDemoPrice = false,
        )
      }
      val updatedWallet = if (remoteUsdUnitMicros != null) {
        current.wallet.copy(
          usdUnitMicros = remoteUsdUnitMicros,
          hasReachedInternalGoal = remoteUsdUnitMicros >= EconomicConstants.INTERNAL_GOAL_USD_MICROS,
        )
      } else {
        current.wallet
      }
      current.copy(
        isDemoMode = false,
        wallet = updatedWallet,
        rewards = if (mappedRewards.isNotEmpty()) mappedRewards else current.rewards,
        storeProducts = if (mappedStore.isNotEmpty()) mappedStore else current.storeProducts,
      )
    }
  }

  private fun parseHexColorLong(hex: String): Long {
    val clean = hex.trim().removePrefix("#")
    val parsed = clean.toLongOrNull(16) ?: return 0xFF00D9FFL
    return if (clean.length <= 6) (0xFF000000L or parsed) else parsed
  }

  private fun computeLevel(xp: Long, levels: List<UserLevelTier>): UserLevelTier {
    return levels.lastOrNull { xp >= it.minXp } ?: levels.first()
  }

  companion object {
    fun initialDemoState(): DemoEcosystemState {
      val levels = listOf(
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

      return DemoEcosystemState(
        isDemoMode = true,
        profile = UserProfile(
          displayName = "Rafael Mendes",
          handle = "@rafael.mendes",
          memberSince = "Membro • Dez 2026",
          level = 5,
          levelName = "Diamante",
          referralCode = "QRC-7X94K",
          activeFrameName = "Moldura Prisma Ciano",
          dailyStreakDays = 6,
          receiptsValidatedCount = 18,
        ),
        wallet = WalletSnapshot(
          qrCoinBalance = 1_485_200L,
          usdUnitMicros = 142_500_000L, // 142.50 U$-D of 500 U$-D internal milestone
          qrXpBalance = 8_420L,
          pendingQrCoin = 4_850L,
          hasReachedInternalGoal = false,
        ),
        dailyCheckInDone = false,
        receipts = listOf(
          FiscalReceipt(
            id = "rcp-01",
            accessKey = "35261247508411000180650010001928411048291042",
            merchantName = "Supermercado Horizonte",
            merchantCategory = "Supermercado",
            uf = "SP",
            purchaseAmountCents = 28_490L,
            issuedAtLabel = "Hoje • 14:22",
            qrCoinAwarded = 5_690L,
            status = ReceiptStatus.VALIDATED,
          ),
          FiscalReceipt(
            id = "rcp-02",
            accessKey = "33261211223344000199650020000412981192837461",
            merchantName = "Atacadão Central Park",
            merchantCategory = "Atacarejo",
            uf = "RJ",
            purchaseAmountCents = 41_200L,
            issuedAtLabel = "Ontem • 19:05",
            qrCoinAwarded = 8_240L,
            status = ReceiptStatus.VALIDATED,
          ),
          FiscalReceipt(
            id = "rcp-03",
            accessKey = "31261255667788000155650010000839101928374650",
            merchantName = "Empório Verde Vida",
            merchantCategory = "Hortifrúti",
            uf = "MG",
            purchaseAmountCents = 12_950L,
            issuedAtLabel = "08 Dez • 11:40",
            qrCoinAwarded = 2_590L,
            status = ReceiptStatus.PENDING,
          ),
          FiscalReceipt(
            id = "rcp-04",
            accessKey = "43261299887766000144650030000129481029384712",
            merchantName = "Mercado Express Sul",
            merchantCategory = "Conveniência",
            uf = "RS",
            purchaseAmountCents = 9_400L,
            issuedAtLabel = "05 Dez • 16:18",
            qrCoinAwarded = 0L,
            status = ReceiptStatus.REJECTED,
            rejectionReason = "Documento fora da janela temporal da campanha",
          ),
        ),
        ledger = listOf(
          LedgerEntry(
            id = "ldg-1",
            title = "NFC-e Supermercado Horizonte",
            subtitle = "Cashback ref. 2% • R$ 284,90",
            unit = CurrencyUnit.QR_COIN,
            direction = LedgerDirection.CREDIT,
            amountRaw = 5_690L,
            timestampLabel = "Hoje • 14:22",
          ),
          LedgerEntry(
            id = "ldg-2",
            title = "Conversão QR-COIN → U\$-D",
            subtitle = "500.000 QR-COIN convertidos",
            unit = CurrencyUnit.USD_UNIT,
            direction = LedgerDirection.CREDIT,
            amountRaw = 5_000_000L,
            timestampLabel = "Ontem • 21:10",
          ),
          LedgerEntry(
            id = "ldg-3",
            title = "Indicação Qualificada • Camila S.",
            subtitle = "Conta verificada + 1ª NFC-e válida",
            unit = CurrencyUnit.USD_UNIT,
            direction = LedgerDirection.CREDIT,
            amountRaw = 5_000_000L,
            timestampLabel = "07 Dez",
          ),
          LedgerEntry(
            id = "ldg-4",
            title = "Missão Semanal Concluída",
            subtitle = "5 notas fiscais na semana",
            unit = CurrencyUnit.QR_XP,
            direction = LedgerDirection.CREDIT,
            amountRaw = 350L,
            timestampLabel = "06 Dez",
          ),
        ),
        conversions = listOf(
          ConversionRecord(
            id = "cnv-1",
            qrCoinSpent = 500_000L,
            usdMicrosReceived = 5_000_000L,
            rateLabel = "100.000 QR-COIN = 1 U\$-D",
            timestampLabel = "Ontem • 21:10",
          ),
          ConversionRecord(
            id = "cnv-2",
            qrCoinSpent = 1_200_000L,
            usdMicrosReceived = 12_000_000L,
            rateLabel = "100.000 QR-COIN = 1 U\$-D",
            timestampLabel = "02 Dez • 15:04",
          ),
        ),
        missions = listOf(
          MissionItem(
            id = "mis-1",
            title = "Leitura Relâmpago",
            description = "Escaneie 1 nota fiscal hoje.",
            category = MissionCategory.DAILY,
            progressCurrent = 1,
            progressTarget = 1,
            rewardXp = 150L,
            isClaimed = false,
          ),
          MissionItem(
            id = "mis-2",
            title = "Rota de Supermercado",
            description = "Registre 5 compras válidas nesta semana.",
            category = MissionCategory.WEEKLY,
            progressCurrent = 4,
            progressTarget = 5,
            rewardXp = 450L,
            isClaimed = false,
          ),
          MissionItem(
            id = "mis-3",
            title = "Alquimista Digital",
            description = "Realize uma conversão de QR-COIN para U\$-D.",
            category = MissionCategory.PERMANENT,
            progressCurrent = 1,
            progressTarget = 1,
            rewardXp = 300L,
            isClaimed = true,
          ),
          MissionItem(
            id = "mis-4",
            title = "Fechamento do Mês",
            description = "Acumule 12 notas fiscais validadas no mês.",
            category = MissionCategory.MONTHLY,
            progressCurrent = 8,
            progressTarget = 12,
            rewardXp = 900L,
            isClaimed = false,
          ),
          MissionItem(
            id = "mis-5",
            title = "Temporada Cyber Dezembro",
            description = "Participe da campanha especial de fim de ano.",
            category = MissionCategory.SEASONAL,
            progressCurrent = 2,
            progressTarget = 3,
            rewardXp = 1_200L,
            isClaimed = false,
          ),
        ),
        levels = levels,
        achievements = listOf(
          AchievementItem("ach-1", "Primeiro Código", "Valide sua primeira NFC-e", AchievementCategory.SCANNING, AchievementState.COMPLETED, 100L, 100),
          AchievementItem("ach-2", "Sequência de Fogo", "7 dias seguidos de check-in", AchievementCategory.ACTIVITY, AchievementState.AVAILABLE, 250L, 86),
          AchievementItem("ach-3", "Cofre Milionário", "Acumule 1.000.000 QR-COIN", AchievementCategory.ECONOMY, AchievementState.COMPLETED, 500L, 100),
          AchievementItem("ach-4", "Primeira Conversão", "Converta QR-COIN em U\$-D", AchievementCategory.CONVERSION, AchievementState.COMPLETED, 200L, 100),
          AchievementItem("ach-5", "Ascensão Diamante", "Alcance o Nível 05 Diamante", AchievementCategory.EVOLUTION, AchievementState.COMPLETED, 600L, 100),
          AchievementItem("ach-6", "Explorador de Módulos", "Visite todas as centrais do app", AchievementCategory.EXPLORATION, AchievementState.AVAILABLE, 150L, 75),
          AchievementItem("ach-7", "Embaixador Verificado", "3 indicações qualificadas", AchievementCategory.REFERRAL, AchievementState.AVAILABLE, 400L, 66),
          AchievementItem("ach-8", "Guardião da Campanha", "Conclua 1 evento sazonal", AchievementCategory.PARTICIPATION, AchievementState.LOCKED, 800L, 30),
          AchievementItem("ach-9", "Lenda Supreme", "Alcance o Nível 10 Supreme", AchievementCategory.SPECIAL, AchievementState.LOCKED, 2_500L, 10),
        ),
        referrals = listOf(
          ReferralGuest("ref-1", "Camila Souza", "Qualificada em 07 Dez", ReferralStatus.QUALIFIED, 5_000_000L),
          ReferralGuest("ref-2", "Lucas Ferreira", "Qualificado em 01 Dez", ReferralStatus.QUALIFIED, 5_000_000L),
          ReferralGuest("ref-3", "Mariana Costa", "Aguardando 1ª NFC-e válida", ReferralStatus.PENDING, 0L),
          ReferralGuest("ref-4", "Dispositivo Duplicado #91", "Bloqueado por regra antifraude", ReferralStatus.BLOCKED, 0L),
        ),
        rewards = listOf(
          RewardOffer(
            id = "rew-1",
            title = "Semana Supermercados +50% QR-XP",
            partnerName = "Rede Parceira",
            origin = RewardOrigin.CAMPAIGN,
            eligibilityRule = "Notas fiscais de supermercados acima de R$ 80,00.",
            validityLabel = "Válido até 31/12/2026",
            benefitBadge = "+50% QR-XP",
          ),
          RewardOffer(
            id = "rew-2",
            title = "Cupom 10% Cafeteria Express",
            partnerName = "Café Prisma",
            origin = RewardOrigin.COUPON,
            eligibilityRule = "Disponível a partir do Nível 03 Ouro.",
            validityLabel = "Válido até 20/12/2026",
            benefitBadge = "10% OFF",
          ),
          RewardOffer(
            id = "rew-3",
            title = "Bônus de Evolução Diamante",
            partnerName = "QR CASH GAME",
            origin = RewardOrigin.PROGRESSION,
            eligibilityRule = "Exclusivo para usuários Nível 05+.",
            validityLabel = "Permanente",
            benefitBadge = "Moldura Especial",
          ),
        ),
        // Preços demonstrativos em micros de U$-D (1 U$-D = 1.000.000 micros),
        // aguardando aprovação definitiva da gestão do produto.
        storeProducts = listOf(
          StoreProduct("str-1", "Tema Obsidian Gold", "Acentos dourados de alto contraste", StoreCategory.THEME, 2_000_000L, false, 0xFFFFC857, isDemoPrice = true),
          StoreProduct("str-2", "Moldura Prisma Ciano", "Aura luminosa ao redor do avatar", StoreCategory.FRAME, 1_500_000L, true, 0xFF00D9FF, isDemoPrice = true),
          StoreProduct("str-3", "Emblema Titã Cyber", "Distintivo animado de perfil", StoreCategory.EMBLEM, 3_000_000L, false, 0xFF7938F2, isDemoPrice = true),
          StoreProduct("str-4", "Efeito Chuva de Moedas", "Animação extra na recompensa", StoreCategory.EFFECT, 4_000_000L, false, 0xFF00E6A0, isDemoPrice = true),
          StoreProduct("str-5", "Analítica Avançada", "Comparativo mensal estendido", StoreCategory.FEATURE, 5_000_000L, false, 0xFF4268FF, isDemoPrice = true),
        ),
        notifications = listOf(
          NotificationItem("not-1", "NFC-e Validada", "Supermercado Horizonte gerou +5.690 QR-COIN.", "Economia", "Há 22 min", true),
          NotificationItem("not-2", "Marco de 500 U\$-D em 28,5%", "Você acumulou 142,50 U\$-D na carteira interna. Use U\$-D na QR Store.", "Carteira", "Ontem", true),
          NotificationItem("not-3", "Check-in Diário Disponível", "Mantenha sua sequência de 7 dias e ganhe +120 QR-XP.", "Missões", "Hoje", false),
        ),
      )
    }
  }
}
