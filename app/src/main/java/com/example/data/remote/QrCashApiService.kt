package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface QrCashApiService {

  @GET("bootstrap")
  suspend fun getBootstrap(): BootstrapResponseDto

  @POST("auth/login")
  suspend fun login(@Body body: AuthRequestDto): AuthSessionResponseDto

  @POST("auth/register")
  suspend fun register(@Body body: RegisterRequestDto): AuthSessionResponseDto

  @GET("profile")
  suspend fun getProfile(): UserProfileDto

  @PATCH("profile")
  suspend fun updateProfile(@Body body: UpdateProfileRequestDto): ApiStatusMessageDto

  @DELETE("account")
  suspend fun requestAccountDeletion(): ApiStatusMessageDto

  @GET("wallet")
  suspend fun getWallet(): WalletDto

  @GET("wallet/ledger")
  suspend fun getWalletLedger(@Query("limit") limit: Int = 50): LedgerPageDto

  @POST("receipts/scan")
  suspend fun submitReceiptScan(
    @Header("X-Idempotency-Key") idempotencyKey: String,
    @Body body: ReceiptScanRequestDto,
  ): ReceiptScanResponseDto

  @POST("exchange/convert")
  suspend fun convertQrCoin(
    @Header("X-Idempotency-Key") idempotencyKey: String,
    @Body body: ConversionRequestDto,
  ): ConversionResponseDto

  @GET("missions")
  suspend fun getMissions(): MissionsResponseDto

  @POST("missions/{id}/claim")
  suspend fun claimMission(
    @Path("id") missionId: String,
    @Header("X-Idempotency-Key") idempotencyKey: String,
  ): ApiStatusMessageDto

  @GET("levels")
  suspend fun getLevels(): LevelsResponseDto

  @GET("achievements")
  suspend fun getAchievements(): AchievementsResponseDto

  @GET("friends")
  suspend fun getFriends(): FriendsOverviewDto

  @POST("friends/link")
  suspend fun applyReferralCode(
    @Header("X-Idempotency-Key") idempotencyKey: String,
    @Body body: ApplyReferralRequestDto,
  ): ApiStatusMessageDto

  @GET("rewards")
  suspend fun getRewards(): RewardsResponseDto

  @GET("store")
  suspend fun getStoreCatalog(): StoreCatalogResponseDto

  @POST("store/{code}/unlock")
  suspend fun unlockStoreProduct(
    @Path("code") productCode: String,
    @Header("X-Idempotency-Key") idempotencyKey: String,
  ): StoreUnlockResponseDto

  @GET("ads/config")
  suspend fun getAdConfig(): AdConfigResponseDto

  @POST("ads/ssv/rewarded")
  suspend fun verifyRewardedAdSsv(
    @Header("X-Idempotency-Key") idempotencyKey: String,
    @Body body: AdSsvRewardDto,
  ): ApiStatusMessageDto

  @POST("redemptions/request")
  suspend fun requestRedemption(
    @Header("X-Idempotency-Key") idempotencyKey: String,
    @Body body: RedemptionRequestDto,
  ): ApiStatusMessageDto
}
