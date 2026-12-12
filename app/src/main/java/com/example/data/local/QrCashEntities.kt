package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "local_accounts",
  indices = [
    Index(value = ["username"], unique = true, name = "idx_local_accounts_username"),
    Index(value = ["referralId"], unique = true, name = "idx_local_accounts_referral_id"),
  ],
)
data class LocalAccountEntity(
  @PrimaryKey val accountId: String,
  val username: String,
  val displayName: String,
  val handle: String,
  val referralId: String,
  val referredByReferralId: String? = null,
  val referralQualified: Boolean = false,
  val passwordSaltBase64: String,
  val passwordHashBase64: String,
  val passwordIterations: Int,
  val memberSinceLabel: String,
  val dailyStreakDays: Int = 0,
  val lastCheckInDayKey: String? = null,
  val receiptsValidatedCount: Int = 0,
  val activeThemeId: String? = null,
  val activeFrameName: String = "Moldura Inicial Bronze",
  val activeEmblemName: String? = null,
  val activeEffectName: String? = null,
  val advancedAnalyticsUnlocked: Boolean = false,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  @ColumnInfo(defaultValue = "NOT_REGISTERED")
  val remoteRegistrationStatus: String = "NOT_REGISTERED",
  val remoteKeyAlias: String? = null,
  val remotePublicKeyBase64: String? = null,
  val pendingRegIdempotencyKey: String? = null,
  val lastReferralSyncCursor: String? = null,
  @ColumnInfo(defaultValue = "0")
  val lastReferralSyncEpochMs: Long = 0L,
  val lastReferralSyncError: String? = null,
  val pendingRotationKeyAlias: String? = null,
  val pendingRotationPublicKeyBase64: String? = null,
  val pendingRotationIdempotencyKey: String? = null,
)

@Entity(tableName = "local_wallets")
data class LocalWalletEntity(
  @PrimaryKey val accountId: String,
  val qrCoinBalance: Long = 0L,
  val usdUnitMicros: Long = 0L,
  val qrXpBalance: Long = 0L,
  val pendingQrCoin: Long = 0L,
  val ruleVersion: String,
  val integrityDigest: String,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_receipts",
  indices = [
    Index(value = ["accountId"], name = "idx_local_receipts_account"),
    Index(value = ["accountId", "accessKeyHash"], unique = true, name = "idx_local_receipts_account_key"),
  ],
)
data class LocalReceiptEntity(
  @PrimaryKey val id: String,
  val accountId: String,
  val accessKey: String,
  val accessKeyHash: String,
  val merchantName: String,
  val merchantCategory: String,
  val uf: String,
  val purchaseAmountCents: Long,
  val issuedAtLabel: String,
  val qrCoinAwarded: Long,
  val statusName: String,
  val rejectionReason: String? = null,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_ledger",
  indices = [
    Index(value = ["accountId"], name = "idx_local_ledger_account"),
    Index(value = ["idempotencyKey"], unique = true, name = "idx_local_ledger_idempotency"),
  ],
)
data class LocalLedgerEntity(
  @PrimaryKey val id: String,
  val accountId: String,
  val idempotencyKey: String,
  val title: String,
  val subtitle: String,
  val unitName: String,
  val directionName: String,
  val amountRaw: Long,
  val balanceAfterRaw: Long,
  val timestampLabel: String,
  val ruleVersion: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_conversions",
  indices = [
    Index(value = ["accountId"], name = "idx_local_conversions_account"),
    Index(value = ["idempotencyKey"], unique = true, name = "idx_local_conversions_idempotency"),
  ],
)
data class LocalConversionEntity(
  @PrimaryKey val id: String,
  val accountId: String,
  val idempotencyKey: String,
  val qrCoinSpent: Long,
  val usdMicrosReceived: Long,
  val rateLabel: String,
  val timestampLabel: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_missions",
  indices = [
    Index(value = ["accountId"], name = "idx_local_missions_account"),
  ],
)
data class LocalMissionEntity(
  @PrimaryKey val rowId: String,
  val accountId: String,
  val missionId: String,
  val title: String,
  val description: String,
  val categoryName: String,
  val progressCurrent: Int,
  val progressTarget: Int,
  val rewardXp: Long,
  val isClaimed: Boolean = false,
)

@Entity(
  tableName = "local_achievements",
  indices = [
    Index(value = ["accountId"], name = "idx_local_achievements_account"),
  ],
)
data class LocalAchievementEntity(
  @PrimaryKey val rowId: String,
  val accountId: String,
  val achievementId: String,
  val title: String,
  val description: String,
  val categoryName: String,
  val stateName: String,
  val rewardXp: Long,
  val progressPercent: Int,
)

@Entity(
  tableName = "local_store_inventory",
  indices = [
    Index(value = ["accountId"], name = "idx_local_store_inventory_account"),
    Index(value = ["accountId", "productId"], unique = true, name = "idx_local_store_inventory_acct_prod"),
  ],
)
data class LocalStoreInventoryEntity(
  @PrimaryKey val rowId: String,
  val accountId: String,
  val productId: String,
  val isUnlocked: Boolean = true,
  val isEquipped: Boolean = false,
  val paidUsdMicros: Long,
  val acquiredAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_ad_rewards",
  indices = [
    Index(value = ["accountId"], name = "idx_local_ad_rewards_account"),
    Index(value = ["adNetworkTxId"], unique = true, name = "idx_local_ad_rewards_tx"),
  ],
)
data class LocalAdRewardEntity(
  @PrimaryKey val id: String,
  val accountId: String,
  val adNetworkTxId: String,
  val formatName: String,
  val rewardXp: Long,
  val dayKey: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_referrals",
  indices = [
    Index(value = ["ownerAccountId"], name = "idx_local_referrals_owner"),
    Index(value = ["eventIdempotencyKey"], unique = true, name = "idx_local_referrals_idempotency"),
  ],
)
data class LocalReferralEntity(
  @PrimaryKey val id: String,
  val ownerAccountId: String,
  val guestAccountId: String,
  val guestReferralId: String,
  val guestDisplayName: String,
  val statusName: String,
  val syncStatusName: String,
  val rewardMicros: Long,
  val joinedLabel: String,
  val eventIdempotencyKey: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_notifications",
  indices = [
    Index(value = ["accountId"], name = "idx_local_notifications_account"),
  ],
)
data class LocalNotificationEntity(
  @PrimaryKey val id: String,
  val accountId: String,
  val title: String,
  val message: String,
  val categoryLabel: String,
  val timeAgoLabel: String,
  val isUnread: Boolean = true,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "local_referral_events",
  indices = [
    Index(value = ["accountId"], name = "idx_local_referral_events_account"),
    Index(value = ["accountId", "eventId"], unique = true, name = "idx_local_referral_events_acct_event"),
  ],
)
data class LocalReferralEventEntity(
  @PrimaryKey val rowId: String,
  val accountId: String,
  val eventId: String,
  val eventType: String,
  val role: String,
  val referrerId: String,
  val refereeId: String,
  val remoteCreatedAt: String,
  val rewardMicros: Long,
  val processedAtEpochMs: Long = System.currentTimeMillis(),
)
