package com.example

import com.example.data.demo.DemoEcosystemRepository
import com.example.domain.model.EconomicConstants
import com.example.domain.model.ExactEconomyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyMathTest {

  @Test
  fun `calculate demo cashback returns exact integer QR-COIN for 2 percent rule`() {
    // R$ 100,00 = 10_000 cents -> 2% = 200 cents -> *10 = 2_000 QR-COIN
    val reward = ExactEconomyMath.calculateDemoCashbackQrCoins(10_000L)
    assertEquals(2_000L, reward)
  }

  @Test
  fun `convert 100000 QR-COIN yields exactly 1 USD unit in micros`() {
    val micros = ExactEconomyMath.convertQrCoinToUsdMicros(100_000L)
    assertEquals(EconomicConstants.MICROS_PER_USD_UNIT, micros)
  }

  @Test
  fun `internal goal progress ratio clamps cleanly between 0 and 1`() {
    assertEquals(0f, ExactEconomyMath.internalGoalProgressRatio(0L), 0.0001f)
    assertEquals(0.5f, ExactEconomyMath.internalGoalProgressRatio(250_000_000L), 0.0001f)
    assertEquals(1f, ExactEconomyMath.internalGoalProgressRatio(600_000_000L), 0.0001f)
  }

  @Test
  fun `demo repository conversion prevents overdraft and updates balances atomically`() {
    val repo = DemoEcosystemRepository()
    val initial = repo.state.value.wallet
    assertFalse(repo.simulateDemoConversion(initial.qrCoinBalance + 1_000L))
    assertTrue(repo.simulateDemoConversion(100_000L))
    val updated = repo.state.value.wallet
    assertEquals(initial.qrCoinBalance - 100_000L, updated.qrCoinBalance)
    assertEquals(initial.usdUnitMicros + EconomicConstants.MICROS_PER_USD_UNIT, updated.usdUnitMicros)
  }

  @Test
  fun `full internal economy flow scans receipt converts QR-COIN to USD-D and buys in QR Store`() {
    val repo = DemoEcosystemRepository()
    val prefix43 = "3526121122233300018165001000007777100007777"
    val validKey = prefix43 + com.example.domain.fiscal.NfeQrParser.computeModulo11Dv(prefix43)

    val beforeScan = repo.state.value.wallet
    val scanOutcome = repo.submitFiscalScan(rawPayloadOrKey = validKey, purchaseCentsOverride = 10_000L)
    assertTrue(scanOutcome is com.example.data.demo.FiscalScanOutcome.Accepted)

    val afterScan = repo.state.value.wallet
    assertEquals(beforeScan.qrCoinBalance + 2_000L, afterScan.qrCoinBalance)

    assertTrue(repo.simulateDemoConversion(200_000L))
    val afterConvert = repo.state.value.wallet
    assertEquals(afterScan.qrCoinBalance - 200_000L, afterConvert.qrCoinBalance)
    assertEquals(afterScan.usdUnitMicros + 2_000_000L, afterConvert.usdUnitMicros)

    val storeProduct = repo.state.value.storeProducts.first { !it.isUnlocked }
    val xpBeforeStore = afterConvert.qrXpBalance
    assertTrue(repo.unlockDemoStoreProduct(storeProduct.id))

    val afterStore = repo.state.value.wallet
    assertEquals(afterConvert.usdUnitMicros - storeProduct.priceUsdMicros, afterStore.usdUnitMicros)
    assertEquals(xpBeforeStore, afterStore.qrXpBalance)
    assertTrue(repo.state.value.storeProducts.first { it.id == storeProduct.id }.isUnlocked)
  }
}
