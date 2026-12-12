package com.example

import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.EconomicConstants
import com.example.domain.model.ExactEconomyMath
import org.junit.Assert.assertEquals
import org.junit.Test

class EconomyMathTest {

  @Test
  fun `calculate cashback returns exact integer QR-COIN for 2 percent provisional rule`() {
    // R$ 100,00 = 10_000 cents -> 2% (200 bps) = 200 cents -> *10 = 2_000 QR-COIN
    val reward = ExactEconomyMath.calculateDemoCashbackQrCoins(10_000L)
    assertEquals(2_000L, reward)
    assertEquals(200L, EconomyRulesConfig.PROVISIONAL_CASHBACK_BPS)
  }

  @Test
  fun `convert 100000 QR-COIN yields exactly 1 USD unit in micros`() {
    val micros = ExactEconomyMath.convertQrCoinToUsdMicros(100_000L)
    assertEquals(EconomicConstants.MICROS_PER_USD_UNIT, micros)
    assertEquals(1_000_000L, micros)
  }

  @Test
  fun `sub-unit conversion uses exact integer floor arithmetic without floating point drift`() {
    assertEquals(1_000L, ExactEconomyMath.convertQrCoinToUsdMicros(100L))
    assertEquals(15_000_000L, ExactEconomyMath.convertQrCoinToUsdMicros(1_500_000L))
    assertEquals(990L, ExactEconomyMath.convertQrCoinToUsdMicros(99L))
    assertEquals(0L, ExactEconomyMath.convertQrCoinToUsdMicros(0L))
  }

  @Test
  fun `internal goal progress ratio clamps cleanly between 0 and 1 for 500 U$-D goal`() {
    assertEquals(0f, ExactEconomyMath.internalGoalProgressRatio(0L), 0.0001f)
    assertEquals(0.5f, ExactEconomyMath.internalGoalProgressRatio(250_000_000L), 0.0001f)
    assertEquals(1f, ExactEconomyMath.internalGoalProgressRatio(600_000_000L), 0.0001f)
  }

  @Test
  fun `level resolution matches XP thresholds across all 10 tiers`() {
    assertEquals(1, EconomyRulesConfig.computeLevel(0L).level)
    assertEquals("Bronze", EconomyRulesConfig.computeLevel(0L).name)
    assertEquals(5, EconomyRulesConfig.computeLevel(7_500L).level)
    assertEquals("Diamante", EconomyRulesConfig.computeLevel(7_500L).name)
    assertEquals(10, EconomyRulesConfig.computeLevel(100_000L).level)
    assertEquals("Supreme", EconomyRulesConfig.computeLevel(100_000L).name)
  }

  @Test
  fun `currency formatting uses U$-D and preserves three distinct units`() {
    assertEquals(listOf(CurrencyUnit.QR_COIN, CurrencyUnit.USD_UNIT, CurrencyUnit.QR_XP), CurrencyUnit.entries)
    val formatted = ExactEconomyMath.formatUsdUnit(5_000_000L)
    assertEquals("5,00 U\$-D", formatted)
  }
}
