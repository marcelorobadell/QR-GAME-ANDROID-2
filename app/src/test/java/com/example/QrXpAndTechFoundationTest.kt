package com.example

import com.example.data.demo.DemoEcosystemRepository
import com.example.data.remote.BootstrapResponseDto
import com.example.data.remote.ConversionRequestDto
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.RegisterRequestDto
import com.example.data.remote.UpdateProfileRequestDto
import com.example.data.remote.UserProfileDto
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.EconomicConstants
import com.example.domain.model.LedgerDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrXpAndTechFoundationTest {

  @Test
  fun `daily check-in emits QR-XP microinteraction event and preserves QR-COIN and USD-D`() {
    val repo = DemoEcosystemRepository()
    val before = repo.state.value.wallet

    repo.triggerDailyCheckIn()

    val after = repo.state.value.wallet
    val xpEvent = repo.lastXpEvent.value
    assertNotNull(xpEvent)
    assertEquals(120L, xpEvent?.deltaXp)
    assertFalse(xpEvent?.isDebit ?: true)
    assertEquals(before.qrXpBalance + 120L, after.qrXpBalance)
    assertEquals(before.qrCoinBalance, after.qrCoinBalance)
    assertEquals(before.usdUnitMicros, after.usdUnitMicros)
  }

  @Test
  fun `store unlock debits QR-XP with consistent ledger debit entry`() {
    val repo = DemoEcosystemRepository()
    val product = repo.state.value.storeProducts.first { !it.isUnlocked && it.priceXp <= repo.state.value.wallet.qrXpBalance }
    val beforeXp = repo.state.value.wallet.qrXpBalance

    val unlocked = repo.unlockDemoStoreProduct(product.id)

    assertTrue(unlocked)
    assertEquals(beforeXp - product.priceXp, repo.state.value.wallet.qrXpBalance)
    val latestLedger = repo.state.value.ledger.first()
    assertEquals(CurrencyUnit.QR_XP, latestLedger.unit)
    assertEquals(LedgerDirection.DEBIT, latestLedger.direction)
    assertEquals(product.priceXp, latestLedger.amountRaw)
    val xpEvent = repo.lastXpEvent.value
    assertNotNull(xpEvent)
    assertTrue(xpEvent?.isDebit ?: false)
    assertEquals(product.priceXp, xpEvent?.deltaXp)
  }

  @Test
  fun `economic rule v1_0 constants remain unaltered`() {
    assertEquals("v1.0", EconomicConstants.RULE_VERSION)
    assertEquals(200L, EconomicConstants.DEMO_CASHBACK_BPS)
    assertEquals(100_000L, EconomicConstants.QR_COIN_PER_USD_UNIT)
    assertEquals(5_000_000L, EconomicConstants.REFERRAL_REWARD_USD_MICROS)
    assertEquals(500_000_000L, EconomicConstants.REDEMPTION_GOAL_USD_MICROS)
  }

  @Test
  fun `moshi adapters serialize and deserialize Fase 02 and 03 API DTOs cleanly`() {
    val moshi = NetworkClientFactory.createMoshi()
    val bootstrapAdapter = moshi.adapter(BootstrapResponseDto::class.java)
    val dto = BootstrapResponseDto(
      ruleVersion = EconomicConstants.RULE_VERSION,
      cashbackBps = EconomicConstants.DEMO_CASHBACK_BPS,
      qrCoinPerUsdUnit = EconomicConstants.QR_COIN_PER_USD_UNIT,
      referralRewardUsdMicros = EconomicConstants.REFERRAL_REWARD_USD_MICROS,
      redemptionGoalUsdMicros = EconomicConstants.REDEMPTION_GOAL_USD_MICROS,
      redemptionsEnabled = false,
    )
    val json = bootstrapAdapter.toJson(dto)
    val decoded = bootstrapAdapter.fromJson(json)
    assertEquals(dto, decoded)

    val convAdapter = moshi.adapter(ConversionRequestDto::class.java)
    val conv = ConversionRequestDto(qrCoinAmount = 100_000L, expectedRuleVersion = "v1.0")
    assertEquals(conv, convAdapter.fromJson(convAdapter.toJson(conv)))

    val regAdapter = moshi.adapter(RegisterRequestDto::class.java)
    val reg = RegisterRequestDto(name = "Rafael Mendes", email = "rafael@example.com", password = "Password123")
    assertEquals(reg, regAdapter.fromJson(regAdapter.toJson(reg)))

    val profileAdapter = moshi.adapter(UserProfileDto::class.java)
    val profile = UserProfileDto(
      userUuid = "uuid-123",
      displayName = "Rafael Mendes",
      email = "rafael@example.com",
      referralCode = "QRC-7X94K",
      levelNumber = 5,
      xpTotal = 8420L,
      receiptsValidatedCount = 18,
      status = "ACTIVE",
    )
    assertEquals(profile, profileAdapter.fromJson(profileAdapter.toJson(profile)))

    val updateAdapter = moshi.adapter(UpdateProfileRequestDto::class.java)
    val update = UpdateProfileRequestDto(displayName = "Rafael Silva")
    assertEquals(update, updateAdapter.fromJson(updateAdapter.toJson(update)))
  }

  @Test
  fun `demo profile update normalizes handle prefix and preserves balances`() {
    val repo = DemoEcosystemRepository()
    val beforeWallet = repo.state.value.wallet

    repo.updateDemoProfile("Rafael Silva", "rafael.silva")

    assertEquals("Rafael Silva", repo.state.value.profile.displayName)
    assertEquals("@rafael.silva", repo.state.value.profile.handle)
    assertEquals(beforeWallet, repo.state.value.wallet)
  }
}
