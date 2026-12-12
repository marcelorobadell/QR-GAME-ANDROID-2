package com.example

import com.example.data.demo.DemoEcosystemRepository
import com.example.data.remote.AdConfigResponseDto
import com.example.data.remote.AdPlacementConfigDto
import com.example.data.remote.AdSsvRewardDto
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.RewardOfferDto
import com.example.data.remote.RewardsResponseDto
import com.example.data.remote.StoreCatalogResponseDto
import com.example.data.remote.StoreProductDto
import com.example.data.remote.StoreUnlockResponseDto
import com.example.domain.ads.AdEnvironment
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdFormatConfig
import com.example.domain.ads.AdMobCoordinator
import com.example.domain.ads.AdPlacementDecision
import com.example.domain.ads.AdRewardOutcome
import com.example.domain.ads.UmpConsentStatus
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.LedgerDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdMobAndRewardsStoreTest {

  @Test
  fun `admob coordinator blocks presentation without UMP consent and enforces cooldown and daily cap`() {
    var fakeNowMs = 1_000_000L
    val coordinator = AdMobCoordinator(nowEpochMsProvider = { fakeNowMs })

    assertEquals(AdEnvironment.TEST_DEVELOPMENT, coordinator.state.value.environment)
    assertEquals(UmpConsentStatus.REQUIRED, coordinator.state.value.umpStatus)
    assertTrue(coordinator.evaluatePlacement(AdFormat.REWARDED) is AdPlacementDecision.ConsentRequired)

    val blockedBeforeConsent = coordinator.requestRewardedAdPresentation(AdFormat.REWARDED)
    assertTrue(blockedBeforeConsent is AdRewardOutcome.Blocked)

    coordinator.grantUmpConsent()
    assertEquals(UmpConsentStatus.OBTAINED, coordinator.state.value.umpStatus)
    assertTrue(coordinator.state.value.loadedFormats.contains(AdFormat.REWARDED))

    val firstOutcome = coordinator.requestRewardedAdPresentation(AdFormat.REWARDED)
    assertTrue(firstOutcome is AdRewardOutcome.Credited)
    assertEquals(80L, (firstOutcome as AdRewardOutcome.Credited).rewardXp)
    assertEquals(1, coordinator.state.value.todayRewardedCount)

    // Cooldown of 60s should block immediate second impression
    fakeNowMs += 20_000L
    val cooldownDecision = coordinator.evaluatePlacement(AdFormat.REWARDED)
    assertTrue(cooldownDecision is AdPlacementDecision.CooldownActive)
    assertEquals(40L, (cooldownDecision as AdPlacementDecision.CooldownActive).remainingSeconds)

    // Advance past 60s cooldown and verify subsequent impressions up to dailyCap (8)
    for (i in 2..8) {
      fakeNowMs += 65_000L
      val outcome = coordinator.requestRewardedAdPresentation(AdFormat.REWARDED)
      assertTrue("Impression #$i should succeed", outcome is AdRewardOutcome.Credited)
    }

    fakeNowMs += 65_000L
    assertTrue(coordinator.evaluatePlacement(AdFormat.REWARDED) is AdPlacementDecision.DailyCapReached)
    assertTrue(coordinator.requestRewardedAdPresentation(AdFormat.REWARDED) is AdRewardOutcome.Blocked)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `ad format config strictly forbids non-QR-XP reward units`() {
    AdFormatConfig(
      format = AdFormat.REWARDED,
      enabled = true,
      cooldownSeconds = 60,
      dailyCap = 8,
      rewardUnit = CurrencyUnit.USD_UNIT,
      rewardAmount = 2L,
    )
  }

  @Test
  fun `remote catalog snapshot updates rewards and store unlock debits USD-D idempotently without touching QR-XP`() {
    val repo = DemoEcosystemRepository()
    val initialXp = repo.state.value.wallet.qrXpBalance
    repo.applyRemoteCatalogSnapshot(
      remoteRewards = listOf(
        RewardOfferDto(
          id = "rew-api-1",
          title = "Campanha Mercado API",
          partnerName = "Parceiro Real",
          origin = "CAMPAIGN",
          eligibilityRule = "Notas acima de R$ 50,00",
          validityLabel = "31/12/2026",
          benefitBadge = "+75% QR-XP",
          isEligible = true,
        ),
      ),
      remoteStoreProducts = listOf(
        StoreProductDto(
          id = "str-api-1",
          name = "Tema Cyber API",
          description = "Tema vindo do backend",
          category = "THEME",
          priceUsdMicros = 5_000_000L,
          accentHex = "#00D9FF",
          isUnlocked = false,
        ),
      ),
      remoteUsdUnitMicros = 12_000_000L,
    )

    assertFalse(repo.state.value.isDemoMode)
    assertEquals("rew-api-1", repo.state.value.rewards.first().id)
    assertEquals(12_000_000L, repo.state.value.wallet.usdUnitMicros)
    assertEquals(initialXp, repo.state.value.wallet.qrXpBalance)

    val unlocked = repo.unlockDemoStoreProduct("str-api-1")
    assertTrue(unlocked)
    assertEquals(7_000_000L, repo.state.value.wallet.usdUnitMicros)
    assertEquals(initialXp, repo.state.value.wallet.qrXpBalance)
    assertTrue(repo.state.value.storeProducts.first().isUnlocked)
    assertEquals(LedgerDirection.DEBIT, repo.state.value.ledger.first().direction)
    assertEquals(CurrencyUnit.USD_UNIT, repo.state.value.ledger.first().unit)
    assertEquals(5_000_000L, repo.state.value.ledger.first().amountRaw)

    // Duplicate unlock attempt must fail cleanly
    assertFalse(repo.unlockDemoStoreProduct("str-api-1"))
    assertEquals(7_000_000L, repo.state.value.wallet.usdUnitMicros)
  }

  @Test
  fun `store unlock blocks purchase when USD-D balance is insufficient even with high QR-XP`() {
    val repo = DemoEcosystemRepository()
    repo.applyRemoteCatalogSnapshot(
      remoteRewards = emptyList(),
      remoteStoreProducts = listOf(
        StoreProductDto(
          id = "str-expensive",
          name = "Emblema Supremo",
          description = "Item de alto custo interno",
          category = "EMBLEM",
          priceUsdMicros = 5_000_000L,
          accentHex = "#FFC857",
          isUnlocked = false,
        ),
      ),
      remoteUsdUnitMicros = 1_000_000L,
    )

    assertTrue(repo.state.value.wallet.qrXpBalance > 1_000L)
    assertFalse(repo.unlockDemoStoreProduct("str-expensive"))
    assertEquals(1_000_000L, repo.state.value.wallet.usdUnitMicros)
    assertFalse(repo.state.value.storeProducts.first { it.id == "str-expensive" }.isUnlocked)
  }

  @Test
  fun `moshi adapters roundtrip Phase 10 and 11 DTOs cleanly`() {
    val moshi = NetworkClientFactory.createMoshi()

    val rewards = RewardsResponseDto(
      items = listOf(
        RewardOfferDto("rew-1", "Oferta", "Parceiro", "CAMPAIGN", "Regra", "2026", "+50% QR-XP", true),
      ),
    )
    val rewardsAdapter = moshi.adapter(RewardsResponseDto::class.java)
    assertEquals(rewards, rewardsAdapter.fromJson(rewardsAdapter.toJson(rewards)))

    val store = StoreCatalogResponseDto(
      usdUnitMicros = 12_000_000L,
      isDemoPricing = false,
      items = listOf(
        StoreProductDto("str-1", "Tema Gold", "Desc", "THEME", 2_000_000L, "#FFC857", false),
      ),
    )
    val storeAdapter = moshi.adapter(StoreCatalogResponseDto::class.java)
    assertEquals(store, storeAdapter.fromJson(storeAdapter.toJson(store)))

    val unlock = StoreUnlockResponseDto("ok", "str-1", 2_000_000L, 10_000_000L, "Desbloqueado")
    val unlockAdapter = moshi.adapter(StoreUnlockResponseDto::class.java)
    assertEquals(unlock, unlockAdapter.fromJson(unlockAdapter.toJson(unlock)))

    val adConfig = AdConfigResponseDto(
      environment = "TEST_DEVELOPMENT",
      umpRequired = true,
      rewardUnitLocked = "QR_XP",
      usdUnitAdsDisabled = true,
      placements = listOf(
        AdPlacementConfigDto("REWARDED", true, 60, 8, "QR_XP", 80L, AdFormat.REWARDED.officialTestUnitId),
      ),
    )
    val adConfigAdapter = moshi.adapter(AdConfigResponseDto::class.java)
    assertEquals(adConfig, adConfigAdapter.fromJson(adConfigAdapter.toJson(adConfig)))

    val ssv = AdSsvRewardDto("admob-ssv-12345678", "QR_XP", 80L)
    val ssvAdapter = moshi.adapter(AdSsvRewardDto::class.java)
    assertEquals(ssv, ssvAdapter.fromJson(ssvAdapter.toJson(ssv)))
  }
}
