package com.example

import com.example.data.demo.DemoEcosystemRepository
import com.example.data.demo.ReferralLinkOutcome
import com.example.data.remote.AchievementItemDto
import com.example.data.remote.AchievementsResponseDto
import com.example.data.remote.ApplyReferralRequestDto
import com.example.data.remote.FriendsOverviewDto
import com.example.data.remote.LedgerEntryDto
import com.example.data.remote.LevelTierDto
import com.example.data.remote.LevelsResponseDto
import com.example.data.remote.MissionItemDto
import com.example.data.remote.MissionsResponseDto
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.ReferralGuestDto
import com.example.data.remote.WalletDto
import com.example.domain.model.CurrencyUnit
import com.example.domain.model.EconomicConstants
import com.example.domain.model.LedgerDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyGamificationAndFriendsTest {

  @Test
  fun `mission claim credits QR-XP, appends ledger entry, and prevents duplicate claim`() {
    val repo = DemoEcosystemRepository()
    val mission = repo.state.value.missions.first { !it.isClaimed && it.progressCurrent >= it.progressTarget }
    val beforeXp = repo.state.value.wallet.qrXpBalance
    val beforeCoins = repo.state.value.wallet.qrCoinBalance

    val claimed = repo.claimDemoMission(mission.id)
    assertNotNull(claimed)
    assertEquals(beforeXp + mission.rewardXp, repo.state.value.wallet.qrXpBalance)
    assertEquals(beforeCoins, repo.state.value.wallet.qrCoinBalance)

    val topLedger = repo.state.value.ledger.first()
    assertEquals(CurrencyUnit.QR_XP, topLedger.unit)
    assertEquals(LedgerDirection.CREDIT, topLedger.direction)
    assertEquals(mission.rewardXp, topLedger.amountRaw)

    val duplicateAttempt = repo.claimDemoMission(mission.id)
    assertNull(duplicateAttempt)
  }

  @Test
  fun `referral code application blocks self-referral, normalizes code, and enforces single link`() {
    val repo = DemoEcosystemRepository()
    val ownCode = repo.state.value.profile.referralCode

    val selfOutcome = repo.applyReferralCodeLocal(ownCode.lowercase())
    assertTrue(selfOutcome is ReferralLinkOutcome.Rejected)

    val invalidOutcome = repo.applyReferralCodeLocal("ab!")
    assertTrue(invalidOutcome is ReferralLinkOutcome.Rejected)

    val accepted = repo.applyReferralCodeLocal("  qrc-9988a ")
    assertTrue(accepted is ReferralLinkOutcome.Accepted)
    assertEquals("QRC-9988A", (accepted as ReferralLinkOutcome.Accepted).normalizedCode)
    assertEquals("QRC-9988A", repo.state.value.appliedReferralCode)

    val secondAttempt = repo.applyReferralCodeLocal("QRC-1122B")
    assertTrue(secondAttempt is ReferralLinkOutcome.Rejected)
  }

  @Test
  fun `remote wallet snapshot updates balances, level, and demo mode flag atomically`() {
    val repo = DemoEcosystemRepository()
    val remoteWallet = WalletDto(
      qrCoinBalance = 2_500_000L,
      usdUnitMicros = 505_000_000L,
      qrXpBalance = 21_500L,
      pendingQrCoin = 1_200L,
      ruleVersion = EconomicConstants.RULE_VERSION,
      internalGoalReached = true,
    )
    val remoteLedger = listOf(
      LedgerEntryDto(
        id = 101L,
        unitType = "QR_COIN",
        direction = "CREDIT",
        amount = 4_000L,
        balanceAfter = 2_500_000L,
        referenceType = "RECEIPT_CASHBACK",
        createdAt = "2026-12-11T14:20:00Z",
      ),
    )

    repo.applyRemoteWalletSnapshot(remoteWallet, remoteLedger)

    val state = repo.state.value
    assertFalse(state.isDemoMode)
    assertEquals(2_500_000L, state.wallet.qrCoinBalance)
    assertEquals(505_000_000L, state.wallet.usdUnitMicros)
    assertEquals(21_500L, state.wallet.qrXpBalance)
    assertTrue(state.wallet.hasReachedInternalGoal)
    assertEquals(7, state.profile.level) // 20,000+ QR-XP = Nível 07 Lendário
    assertEquals("Lendário", state.profile.levelName)
    assertEquals("RECEIPT CASHBACK", state.ledger.first().title)
  }

  @Test
  fun `moshi adapters roundtrip Friends and Gamification DTOs cleanly`() {
    val moshi = NetworkClientFactory.createMoshi()

    val applyReq = ApplyReferralRequestDto(referralCode = "QRC-8A21B", deviceFingerprint = "fp-hash")
    val applyAdapter = moshi.adapter(ApplyReferralRequestDto::class.java)
    assertEquals(applyReq, applyAdapter.fromJson(applyAdapter.toJson(applyReq)))

    val friends = FriendsOverviewDto(
      referralCode = "QRC-7X94K",
      qualifiedCount = 2,
      pendingCount = 1,
      totalRewardMicros = 10_000_000L,
      items = listOf(
        ReferralGuestDto("1", "Camila S.", "QUALIFIED", 5_000_000L, "2026-12-07"),
      ),
    )
    val friendsAdapter = moshi.adapter(FriendsOverviewDto::class.java)
    assertEquals(friends, friendsAdapter.fromJson(friendsAdapter.toJson(friends)))

    val missions = MissionsResponseDto(
      items = listOf(
        MissionItemDto("mis-1", "Leitura Relâmpago", "Escaneie 1 nota", "DAILY", 1, 150L, 1, 0),
      ),
    )
    val missionsAdapter = moshi.adapter(MissionsResponseDto::class.java)
    assertEquals(missions, missionsAdapter.fromJson(missionsAdapter.toJson(missions)))

    val levels = LevelsResponseDto(
      currentLevel = 5,
      qrXpBalance = 8420L,
      items = listOf(LevelTierDto(1, "Bronze", 0L, "Base", true)),
    )
    val levelsAdapter = moshi.adapter(LevelsResponseDto::class.java)
    assertEquals(levels, levelsAdapter.fromJson(levelsAdapter.toJson(levels)))

    val achievements = AchievementsResponseDto(
      items = listOf(
        AchievementItemDto("ach-1", "Primeiro Código", "Valide 1 NFC-e", "SCANNING", 100L, "COMPLETED", 100),
      ),
    )
    val achAdapter = moshi.adapter(AchievementsResponseDto::class.java)
    assertEquals(achievements, achAdapter.fromJson(achAdapter.toJson(achievements)))
  }
}
