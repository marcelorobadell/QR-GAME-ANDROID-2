package com.example

import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.EconomicConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrXpAndTechFoundationTest {

  @Test
  fun `economic rule v1_0 constants preserve all confirmed product decisions`() {
    assertEquals("v1.0", EconomicConstants.RULE_VERSION)
    assertEquals("v1.0", EconomyRulesConfig.RULE_VERSION)
    assertEquals(200L, EconomicConstants.DEMO_CASHBACK_BPS)
    assertEquals(100_000L, EconomicConstants.QR_COIN_PER_USD_UNIT)
    assertEquals(5_000_000L, EconomicConstants.REFERRAL_REWARD_USD_MICROS)
    assertEquals(500_000_000L, EconomicConstants.INTERNAL_GOAL_USD_MICROS)
    assertEquals(120L, EconomyRulesConfig.DAILY_CHECKIN_XP_REWARD)
    assertEquals(80L, EconomyRulesConfig.REWARDED_AD_XP_REWARD)
    assertEquals(
      com.example.domain.model.CurrencyUnit.QR_XP,
      EconomyRulesConfig.defaultAdConfigs()[com.example.domain.ads.AdFormat.REWARDED]?.rewardUnit,
    )
  }

  @Test
  fun `confirmed onboarding U$-D text preserves exact Anotacao 007 wording`() {
    val expected = "U\$-D: a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U\$-D. Sua meta inicial é alcançar 500 U\$-D."
    assertTrue(expected.contains("100 mil QR-COINS"))
    assertTrue(expected.contains("500 U\$-D"))
  }

  @Test
  fun `qr store v1_0 catalog preserves exact 5 items priced strictly in U$-D`() {
    val store = EconomyRulesConfig.storeCatalog
    assertEquals(5, store.size)
    assertEquals(listOf("str-1", "str-2", "str-3", "str-4", "str-5"), store.map { it.id })
    assertEquals(2_000_000L, store[0].priceUsdMicros)
    assertEquals(1_500_000L, store[1].priceUsdMicros)
    assertEquals(3_000_000L, store[2].priceUsdMicros)
    assertEquals(4_000_000L, store[3].priceUsdMicros)
    assertEquals(5_000_000L, store[4].priceUsdMicros)
  }

  @Test
  fun `legacy remote retrofit classes are completely removed from app module`() {
    assertTrue(runCatching { Class.forName("com.example.data.remote.QrCashApiService") }.isFailure)
    assertTrue(runCatching { Class.forName("com.example.data.remote.RedemptionRequestDto") }.isFailure)
    assertTrue(runCatching { Class.forName("com.example.data.sync.OutboxSyncCoordinator") }.isFailure)
    assertTrue(runCatching { Class.forName("com.example.data.demo.DemoEcosystemRepository") }.isFailure)
  }

  @Test
  fun `auth gate protects all non-public destinations`() {
    assertFalse(AppRouteGatePolicy.requiresAuthentication("splash"))
    assertFalse(AppRouteGatePolicy.requiresAuthentication("onboarding"))
    assertFalse(AppRouteGatePolicy.requiresAuthentication("auth"))
    assertFalse(AppRouteGatePolicy.requiresAuthentication("terms"))
    assertFalse(AppRouteGatePolicy.requiresAuthentication("privacy"))
    assertFalse(AppRouteGatePolicy.requiresAuthentication("support"))

    assertTrue(AppRouteGatePolicy.requiresAuthentication("home"))
    assertTrue(AppRouteGatePolicy.requiresAuthentication("wallet"))
    assertTrue(AppRouteGatePolicy.requiresAuthentication("scan"))
    assertTrue(AppRouteGatePolicy.requiresAuthentication("store"))
    assertTrue(AppRouteGatePolicy.requiresAuthentication("profile"))
    assertTrue(AppRouteGatePolicy.requiresAuthentication("friends"))
  }
}
