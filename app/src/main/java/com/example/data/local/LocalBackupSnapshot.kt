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
