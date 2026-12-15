package com.example.data.local

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BackupAccountDto(
  val accountId: String,
  val username: String,
  val displayName: String,
  val handle: String,
  val referralId: String,
  val referredByReferralId: String?,
  val referralQualified: Boolean,
  val passwordSaltBase64: String,
  val passwordHashBase64: String,
  val passwordIterations: Int,
  val memberSinceLabel: String,
  val dailyStreakDays: Int,
  val lastCheckInDayKey: String?,
  val receiptsValidatedCount: Int,
  val activeThemeId: String?,
  val activeFrameName: String,
  val activeEmblemName: String?,
  val activeEffectName: String?,
  val advancedAnalyticsUnlocked: Boolean,
  val createdAtEpochMs: Long,
  val wasRemotelyRegistered: Boolean = false,
  val remotePublicKeyBase64: String? = null,
  val remoteKeyAlias: String? = null,
  val portableEcdsaKey: String? = null,
)

@JsonClass(generateAdapter = true)
data class BackupWalletDto(
  val qrCoinBalance: Long,
  val usdUnitMicros: Long,
  val qrXpBalance: Long,
  val pendingQrCoin: Long,
  val ruleVersion: String,
  val updatedAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupReceiptDto(
  val id: String,
  val accessKey: String,
  val accessKeyHash: String,
  val merchantName: String,
  val merchantCategory: String,
  val uf: String,
  val purchaseAmountCents: Long,
  val issuedAtLabel: String,
  val qrCoinAwarded: Long,
  val statusName: String,
  val rejectionReason: String?,
  val createdAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupLedgerDto(
  val id: String,
  val idempotencyKey: String,
  val title: String,
  val subtitle: String,
  val unitName: String,
  val directionName: String,
  val amountRaw: Long,
  val balanceAfterRaw: Long,
  val timestampLabel: String,
  val ruleVersion: String,
  val createdAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupConversionDto(
  val id: String,
  val idempotencyKey: String,
  val qrCoinSpent: Long,
  val usdMicrosReceived: Long,
  val rateLabel: String,
  val timestampLabel: String,
  val createdAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupMissionDto(
  val missionId: String,
  val progressCurrent: Int,
  val isClaimed: Boolean,
)

@JsonClass(generateAdapter = true)
data class BackupAchievementDto(
  val achievementId: String,
  val stateName: String,
  val progressPercent: Int,
)

@JsonClass(generateAdapter = true)
data class BackupStoreItemDto(
  val productId: String,
  val isUnlocked: Boolean,
  val isEquipped: Boolean,
  val paidUsdMicros: Long,
  val acquiredAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupAdRewardDto(
  val id: String,
  val adNetworkTxId: String,
  val formatName: String,
  val rewardXp: Long,
  val dayKey: String,
  val createdAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class BackupReferralDto(
  val id: String,
  val guestAccountId: String,
  val guestReferralId: String,
  val guestDisplayName: String,
  val statusName: String,
  val syncStatusName: String,
  val rewardMicros: Long,
  val joinedLabel: String,
  val eventIdempotencyKey: String,
  val createdAtEpochMs: Long,
)

@JsonClass(generateAdapter = true)
data class LocalBackupSnapshot(
  val schemaVersion: Int = 1,
  val exportedAtEpochMs: Long,
  val account: BackupAccountDto,
  val wallet: BackupWalletDto,
  val receipts: List<BackupReceiptDto>,
  val ledger: List<BackupLedgerDto>,
  val conversions: List<BackupConversionDto>,
  val missions: List<BackupMissionDto>,
  val achievements: List<BackupAchievementDto>,
  val storeInventory: List<BackupStoreItemDto>,
  val adRewards: List<BackupAdRewardDto>,
  val referrals: List<BackupReferralDto>,
  val referralEvents: List<BackupReferralEventDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BackupReferralEventDto(
  val eventId: String,
  val eventType: String,
  val role: String,
  val referrerId: String,
  val refereeId: String,
  val remoteCreatedAt: String,
  val rewardMicros: Long,
  val processedAtEpochMs: Long,
)


/** The encrypted envelope authenticates bytes, not economic consistency.
 * Validate the local accounting evidence before any database or key-store change.
 * This is not a server-side anti-fraud proof: a fully controlled client remains untrusted.
 */
internal fun LocalBackupSnapshot.hasConsistentEconomy(): Boolean = runCatching {
  val balances = mapOf("QR_COIN" to wallet.qrCoinBalance, "USD_UNIT" to wallet.usdUnitMicros, "QR_XP" to wallet.qrXpBalance)
  require(balances.values.all { it >= 0L } && wallet.pendingQrCoin == 0L)
  require(wallet.ruleVersion.isNotBlank())
  require(ledger.map { it.id }.toSet().size == ledger.size)
  require(ledger.map { it.idempotencyKey }.toSet().size == ledger.size)
  val totals = balances.keys.associateWith { java.math.BigInteger.ZERO }.toMutableMap()
  for (entry in ledger) {
    require(entry.id.isNotBlank() && entry.idempotencyKey.isNotBlank() && entry.amountRaw >= 0L && entry.balanceAfterRaw >= 0L)
    val amount = java.math.BigInteger.valueOf(entry.amountRaw)
    val signed = when (entry.directionName) {
      "CREDIT" -> amount
      "DEBIT" -> { require(entry.unitName != "QR_XP"); amount.negate() }
      else -> error("Direção inválida.")
    }
    totals[entry.unitName] = requireNotNull(totals[entry.unitName]).add(signed)
  }
  require(balances.all { (unit, balance) -> totals[unit] == java.math.BigInteger.valueOf(balance) })
  // Verify that ledger transitions admit a complete chain from zero to the claimed balance,
  // including legitimate records with equal timestamps. Never rely on timestamp tie ordering.
  for ((unit, finalBalance) in balances) {
    val outgoing = mutableMapOf<Long, java.util.ArrayDeque<Long>>()
    var count = 0
    for (entry in ledger) {
      if (entry.unitName != unit) continue
      val before = if (entry.directionName == "CREDIT") Math.subtractExact(entry.balanceAfterRaw, entry.amountRaw)
        else Math.addExact(entry.balanceAfterRaw, entry.amountRaw)
      require(before >= 0L)
      outgoing.getOrPut(before) { java.util.ArrayDeque() }.addLast(entry.balanceAfterRaw)
      count++
    }
    val degree = mutableMapOf<Long, Long>()
    for ((from, targets) in outgoing) {
      degree[from] = (degree[from] ?: 0L) + targets.size
      for (to in targets) degree[to] = (degree[to] ?: 0L) - 1L
    }
    require(degree.all { (node, diff) ->
      diff == (if (node == 0L) 1L else 0L) - (if (node == finalBalance) 1L else 0L)
    })
    val stack = java.util.ArrayDeque<Long>()
    stack.addLast(0L)
    var traversed = 0
    var firstFinished: Long? = null
    while (stack.isNotEmpty()) {
      val next = outgoing[stack.peekLast()]?.pollFirst()
      if (next != null) { stack.addLast(next); traversed++ }
      else {
        val finished = stack.removeLast()
        if (firstFinished == null) firstFinished = finished
      }
    }
    require(traversed == count && firstFinished == finalBalance)
  }
  val entries = ledger.associateBy { it.idempotencyKey }
  fun matches(key: String, unit: String, direction: String, amount: Long): Boolean =
    entries[key]?.let { it.unitName == unit && it.directionName == direction && it.amountRaw == amount } == true
  require(receipts.map { it.id }.toSet().size == receipts.size && receipts.map { it.accessKeyHash }.toSet().size == receipts.size)
  for (receipt in receipts) {
    require(receipt.purchaseAmountCents >= 0L && receipt.qrCoinAwarded >= 0L)
    if (receipt.statusName == "VALIDATED") {
      require(matches("scan-coin-${account.accountId}-${receipt.accessKeyHash}", "QR_COIN", "CREDIT", receipt.qrCoinAwarded))
    }
  }
  require(conversions.map { it.idempotencyKey }.toSet().size == conversions.size)
  for (conversion in conversions) {
    require(conversion.qrCoinSpent > 0L && conversion.usdMicrosReceived >= 0L)
    require(matches("${conversion.idempotencyKey}-debit", "QR_COIN", "DEBIT", conversion.qrCoinSpent))
    require(matches("${conversion.idempotencyKey}-credit", "USD_UNIT", "CREDIT", conversion.usdMicrosReceived))
  }
  require(adRewards.map { it.adNetworkTxId }.toSet().size == adRewards.size)
  for (reward in adRewards) {
    require(reward.rewardXp > 0L && matches("ad-xp-${reward.adNetworkTxId}", "QR_XP", "CREDIT", reward.rewardXp))
  }
  require(referralEvents.map { it.eventId }.toSet().size == referralEvents.size)
  require(referralEvents.all { event ->
    event.rewardMicros >= 0L && event.eventType == "referral.created" &&
      event.referrerId != event.refereeId && when (event.role) {
        "referrer" -> event.referrerId == account.referralId
        "referee" -> event.refereeId == account.referralId
        else -> false
      }
  })
  true
}.getOrDefault(false)
