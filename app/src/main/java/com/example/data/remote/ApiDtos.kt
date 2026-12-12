package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BootstrapResponseDto(
  @Json(name = "rule_version") val ruleVersion: String,
  @Json(name = "cashback_bps") val cashbackBps: Long,
  @Json(name = "qr_coin_per_usd_unit") val qrCoinPerUsdUnit: Long,
  @Json(name = "referral_reward_usd_micros") val referralRewardUsdMicros: Long,
  @Json(name = "redemption_goal_usd_micros") val redemptionGoalUsdMicros: Long,
  @Json(name = "redemptions_enabled") val redemptionsEnabled: Boolean,
)

@JsonClass(generateAdapter = true)
data class AuthRequestDto(
  val email: String,
  val password: String,
  @Json(name = "device_fingerprint") val deviceFingerprint: String? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterRequestDto(
  val name: String,
  val email: String,
  val password: String,
  @Json(name = "device_fingerprint") val deviceFingerprint: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
  @Json(name = "user_uuid") val userUuid: String,
  @Json(name = "access_token") val accessToken: String,
  @Json(name = "token_type") val tokenType: String = "Bearer",
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
  @Json(name = "user_uuid") val userUuid: String,
  @Json(name = "display_name") val displayName: String,
  val email: String,
  @Json(name = "referral_code") val referralCode: String,
  @Json(name = "level_number") val levelNumber: Int,
  @Json(name = "xp_total") val xpTotal: Long,
  @Json(name = "receipts_validated_count") val receiptsValidatedCount: Int,
  val status: String,
)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequestDto(
  @Json(name = "display_name") val displayName: String,
)

@JsonClass(generateAdapter = true)
data class WalletDto(
  @Json(name = "qr_coin_balance") val qrCoinBalance: Long,
  @Json(name = "usd_unit_micros") val usdUnitMicros: Long,
  @Json(name = "qr_xp_balance") val qrXpBalance: Long,
  @Json(name = "pending_qr_coin") val pendingQrCoin: Long,
  @Json(name = "rule_version") val ruleVersion: String,
  @Json(name = "redemption_unlocked") val redemptionUnlocked: Boolean,
)

@JsonClass(generateAdapter = true)
data class LedgerEntryDto(
  val id: Long,
  @Json(name = "unit_type") val unitType: String,
  val direction: String,
  val amount: Long,
  @Json(name = "balance_after") val balanceAfter: Long,
  @Json(name = "reference_type") val referenceType: String,
  @Json(name = "created_at") val createdAt: String,
)

@JsonClass(generateAdapter = true)
data class LedgerPageDto(
  val items: List<LedgerEntryDto>,
)

@JsonClass(generateAdapter = true)
data class ReceiptScanRequestDto(
  @Json(name = "qr_payload") val qrPayload: String,
  @Json(name = "access_key") val accessKey: String,
  val uf: String,
)

@JsonClass(generateAdapter = true)
data class ReceiptScanResponseDto(
  @Json(name = "receipt_id") val receiptId: String,
  val status: String,
  @Json(name = "qr_coin_awarded") val qrCoinAwarded: Long,
  @Json(name = "qr_xp_awarded") val qrXpAwarded: Long,
  @Json(name = "rule_version") val ruleVersion: String,
)

@JsonClass(generateAdapter = true)
data class ConversionRequestDto(
  @Json(name = "qr_coin_amount") val qrCoinAmount: Long,
  @Json(name = "expected_rule_version") val expectedRuleVersion: String,
)

@JsonClass(generateAdapter = true)
data class ConversionResponseDto(
  @Json(name = "conversion_id") val conversionId: String,
  @Json(name = "qr_coin_spent") val qrCoinSpent: Long,
  @Json(name = "usd_micros_credited") val usdMicrosCredited: Long,
  @Json(name = "wallet") val wallet: WalletDto,
)

@JsonClass(generateAdapter = true)
data class AdSsvRewardDto(
  @Json(name = "ad_network_tx_id") val adNetworkTxId: String,
  @Json(name = "reward_unit") val rewardUnit: String = "QR_XP",
  @Json(name = "reward_amount") val rewardAmount: Long,
)

@JsonClass(generateAdapter = true)
data class RedemptionRequestDto(
  @Json(name = "usd_unit_micros") val usdUnitMicros: Long,
  @Json(name = "payout_channel") val payoutChannel: String,
)

@JsonClass(generateAdapter = true)
data class ApiStatusMessageDto(
  val status: String,
  val message: String,
)

@JsonClass(generateAdapter = true)
data class ApplyReferralRequestDto(
  @Json(name = "referral_code") val referralCode: String,
  @Json(name = "device_fingerprint") val deviceFingerprint: String? = null,
)

@JsonClass(generateAdapter = true)
data class ReferralGuestDto(
  val id: String,
  @Json(name = "display_name") val displayName: String,
  val status: String,
  @Json(name = "reward_micros") val rewardMicros: Long,
  @Json(name = "joined_at") val joinedAt: String,
)

@JsonClass(generateAdapter = true)
data class FriendsOverviewDto(
  @Json(name = "referral_code") val referralCode: String,
  @Json(name = "qualified_count") val qualifiedCount: Int,
  @Json(name = "pending_count") val pendingCount: Int,
  @Json(name = "total_reward_micros") val totalRewardMicros: Long,
  val items: List<ReferralGuestDto>,
)

@JsonClass(generateAdapter = true)
data class MissionItemDto(
  val id: String,
  val title: String,
  val description: String,
  val category: String,
  @Json(name = "progress_target") val progressTarget: Int,
  @Json(name = "reward_xp") val rewardXp: Long,
  @Json(name = "progress_current") val progressCurrent: Int,
  @Json(name = "is_claimed") val isClaimed: Int,
)

@JsonClass(generateAdapter = true)
data class MissionsResponseDto(
  val items: List<MissionItemDto>,
)

@JsonClass(generateAdapter = true)
data class LevelTierDto(
  val level: Int,
  val name: String,
  @Json(name = "min_xp") val minXp: Long,
  @Json(name = "perk_summary") val perkSummary: String,
  val unlocked: Boolean,
)

@JsonClass(generateAdapter = true)
data class LevelsResponseDto(
  @Json(name = "current_level") val currentLevel: Int,
  @Json(name = "qr_xp_balance") val qrXpBalance: Long,
  val items: List<LevelTierDto>,
)

@JsonClass(generateAdapter = true)
data class AchievementItemDto(
  val id: String,
  val title: String,
  val description: String,
  val category: String,
  @Json(name = "reward_xp") val rewardXp: Long,
  val state: String,
  @Json(name = "progress_percent") val progressPercent: Int,
)

@JsonClass(generateAdapter = true)
data class AchievementsResponseDto(
  val items: List<AchievementItemDto>,
)

@JsonClass(generateAdapter = true)
data class RewardOfferDto(
  val id: String,
  val title: String,
  @Json(name = "partner_name") val partnerName: String,
  val origin: String,
  @Json(name = "eligibility_rule") val eligibilityRule: String,
  @Json(name = "validity_label") val validityLabel: String,
  @Json(name = "benefit_badge") val benefitBadge: String,
  @Json(name = "is_eligible") val isEligible: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class RewardsResponseDto(
  val items: List<RewardOfferDto>,
)

@JsonClass(generateAdapter = true)
data class StoreProductDto(
  val id: String,
  val name: String,
  val description: String,
  val category: String,
  @Json(name = "price_xp") val priceXp: Long,
  @Json(name = "accent_hex") val accentHex: String,
  @Json(name = "is_unlocked") val isUnlocked: Boolean,
)

@JsonClass(generateAdapter = true)
data class StoreCatalogResponseDto(
  @Json(name = "qr_xp_balance") val qrXpBalance: Long,
  val items: List<StoreProductDto>,
)

@JsonClass(generateAdapter = true)
data class StoreUnlockResponseDto(
  val status: String,
  @Json(name = "product_id") val productId: String,
  @Json(name = "qr_xp_spent") val qrXpSpent: Long,
  @Json(name = "qr_xp_balance") val qrXpBalance: Long,
  val message: String,
)

@JsonClass(generateAdapter = true)
data class AdPlacementConfigDto(
  val format: String,
  val enabled: Boolean,
  @Json(name = "cooldown_seconds") val cooldownSeconds: Int,
  @Json(name = "daily_cap") val dailyCap: Int,
  @Json(name = "reward_unit") val rewardUnit: String = "QR_XP",
  @Json(name = "reward_amount") val rewardAmount: Long = 0L,
  @Json(name = "ad_unit_id") val adUnitId: String,
)

@JsonClass(generateAdapter = true)
data class AdConfigResponseDto(
  val environment: String,
  @Json(name = "ump_required") val umpRequired: Boolean,
  @Json(name = "reward_unit_locked") val rewardUnitLocked: String = "QR_XP",
  @Json(name = "usd_unit_ads_disabled") val usdUnitAdsDisabled: Boolean = true,
  val placements: List<AdPlacementConfigDto>,
)

