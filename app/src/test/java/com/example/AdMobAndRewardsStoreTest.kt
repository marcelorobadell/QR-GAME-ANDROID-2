package com.example

import com.example.domain.ads.AdEnvironment
import com.example.domain.ads.AdFormat
import com.example.domain.ads.AdFormatConfig
import com.example.domain.ads.AdLocalPlacementOverride
import com.example.domain.ads.AdMobCoordinator
import com.example.domain.ads.AdPlacementDecision
import com.example.domain.ads.AdRewardOutcome
import com.example.domain.ads.UmpConsentStatus
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.model.CurrencyUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.domain.ads.StagingAdMobSdkBridge
import kotlinx.coroutines.test.runTest

class AdMobAndRewardsStoreTest {

  @Test
  fun `admob coordinator blocks presentation without UMP consent and enforces cooldown and daily cap`() = runTest {
    var fakeNowMs = 1_000_000L
    val coordinator = AdMobCoordinator(sdkBridge = StagingAdMobSdkBridge(), nowEpochMsProvider = { fakeNowMs })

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

  @Test
  fun `real presentation credits only earned callbacks and blocks without consent`() = runTest {
    val coordinator = AdMobCoordinator()
    coordinator.configureMvp(AdEnvironment.TEST_DEVELOPMENT, AdFormat.BANNER.officialTestUnitId, AdFormat.REWARDED.officialTestUnitId)
    var called = false
    assertTrue(coordinator.requestRewardedAdPresentation(presentation = { called = true; true }) is AdRewardOutcome.Blocked)
    assertFalse(called)
    coordinator.updateSdkConsent(true, true)
    assertTrue(coordinator.state.value.privacyOptionsRequired)
    assertTrue(coordinator.requestRewardedAdPresentation(presentation = { false }) is AdRewardOutcome.Blocked)
    assertEquals(0, coordinator.state.value.todayRewardedCount)
    assertFalse(coordinator.state.value.isFullscreenAdActive)
    val reward = coordinator.requestRewardedAdPresentation(presentation = { true })
    assertTrue(reward is AdRewardOutcome.Credited)
    assertEquals(80L, (reward as AdRewardOutcome.Credited).rewardXp)
    assertEquals(1, coordinator.state.value.todayRewardedCount)
    assertFalse(coordinator.state.value.configs.getValue(AdFormat.NATIVE).enabled)
    coordinator.updateSdkConsent(false, true)
    assertFalse(coordinator.state.value.canLoadAds)
  }

  @Test
  fun `privacy entry requirement is independent of ad readiness`() {
    val coordinator = AdMobCoordinator()
    coordinator.configureMvp(AdEnvironment.TEST_DEVELOPMENT, AdFormat.BANNER.officialTestUnitId, AdFormat.REWARDED.officialTestUnitId)
    assertFalse(coordinator.state.value.privacyOptionsRequired)
    coordinator.updateSdkConsent(true, false)
    assertTrue(coordinator.state.value.canLoadAds)
    assertFalse(coordinator.state.value.privacyOptionsRequired)
    coordinator.updateSdkConsent(false, true)
    assertFalse(coordinator.state.value.canLoadAds)
    assertTrue(coordinator.state.value.privacyOptionsRequired)
    coordinator.updateSdkConsent(true, true)
    assertTrue(coordinator.state.value.canLoadAds)
    assertTrue(coordinator.state.value.privacyOptionsRequired)
    coordinator.updateSdkConsent(false, false)
    assertFalse(coordinator.state.value.canLoadAds)
    assertFalse(coordinator.state.value.privacyOptionsRequired)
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
  fun `admob coordinator hydrates persisted daily count and deduplicates transaction ids`() = runTest {
    var fakeNowMs = 5_000_000L
    val coordinator = AdMobCoordinator(sdkBridge = StagingAdMobSdkBridge(), nowEpochMsProvider = { fakeNowMs })
    coordinator.grantUmpConsent()
    coordinator.hydrateDailyUsage(
      todayRewardedCount = 7,
      lastRewardedEpochMs = fakeNowMs - 120_000L,
      knownTxIds = setOf("tx-already-used"),
    )

    assertEquals(7, coordinator.state.value.todayRewardedCount)
    val dupOutcome = coordinator.requestRewardedAdPresentation(
      format = AdFormat.REWARDED,
      externalCallbackTxId = "tx-already-used",
    )
    assertTrue(dupOutcome is AdRewardOutcome.Blocked)

    val eighth = coordinator.requestRewardedAdPresentation(
      format = AdFormat.REWARDED,
      externalCallbackTxId = "tx-brand-new",
    )
    assertTrue(eighth is AdRewardOutcome.Credited)
    fakeNowMs += 70_000L
    assertTrue(coordinator.evaluatePlacement(AdFormat.REWARDED) is AdPlacementDecision.DailyCapReached)
  }

  @Test
  fun `local placement override preserves QR-XP lock while allowing rule tuning`() {
    val coordinator = AdMobCoordinator()
    coordinator.applyLocalOverrides(
      listOf(
        AdLocalPlacementOverride(
          format = AdFormat.REWARDED,
          enabled = true,
          cooldownSeconds = 90,
          dailyCap = 5,
          rewardAmountXp = 100L,
        ),
      ),
    )
    val cfg = coordinator.state.value.configs[AdFormat.REWARDED]
    assertEquals(CurrencyUnit.QR_XP, cfg?.rewardUnit)
    assertEquals(90, cfg?.cooldownSeconds)
    assertEquals(5, cfg?.dailyCap)
    assertEquals(100L, cfg?.rewardAmount)
    assertFalse(EconomyRulesConfig.storeCatalog.isEmpty())
  }
}
