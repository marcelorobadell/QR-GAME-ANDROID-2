package com.example

import com.example.domain.config.EconomyRulesConfig
import com.example.domain.referrals.PendingApprovalReferralGateway
import com.example.domain.referrals.PublicReferralEventEntry
import com.example.domain.referrals.PublicReferralRegistryDocument
import com.example.domain.referrals.PublicReferralUserEntry
import com.example.domain.referrals.ReferralGatewayResult
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyGamificationAndFriendsTest {

  @Test
  fun `referral ID validator enforces 4 to 8 numeric digits and preserves leading zeros`() {
    val r1 = ReferralIdValidator.validate("0007")
    assertTrue(r1 is ReferralIdValidationResult.Valid)
    assertEquals("0007", (r1 as ReferralIdValidationResult.Valid).normalizedId)

    val r2 = ReferralIdValidator.validate("  01234567 ")
    assertTrue(r2 is ReferralIdValidationResult.Valid)
    assertEquals("01234567", (r2 as ReferralIdValidationResult.Valid).normalizedId)

    assertTrue(ReferralIdValidator.validate("123") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("123456789") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("QRC-1234") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("12a4") is ReferralIdValidationResult.Invalid)
  }

  @Test
  fun `pending approval referral gateway blocks auto-activation without inventing fake remote sync`() = runBlocking {
    val gateway = PendingApprovalReferralGateway()
    val lookup = gateway.checkIdAvailability("0042")
    assertTrue(lookup is ReferralIdAvailability.PendingExternalApproval)

    val reg = gateway.registerPlayerId("0042", "Rafael", "proof-hash")
    assertTrue(reg is ReferralGatewayResult.QueuedPendingApproval)
  }

  @Test
  fun `public referral registry JSON roundtrips cleanly with leading zeros intact`() {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val doc = PublicReferralRegistryDocument(
      version = "1",
      users = listOf(
        PublicReferralUserEntry(id = "00042", publicAlias = "Rafael"),
      ),
      referrals = listOf(
        PublicReferralEventEntry(
          eventId = "evt-1",
          referrerId = "00042",
          referredId = "0099",
          status = "QUALIFIED",
        ),
      ),
    )
    val adapter = moshi.adapter(PublicReferralRegistryDocument::class.java)
    val json = adapter.toJson(doc)
    val decoded = adapter.fromJson(json)
    assertEquals(doc, decoded)
    assertEquals("00042", decoded?.users?.first()?.id)
  }

  @Test
  fun `missions and achievements catalogs in EconomyRulesConfig are complete and non-empty`() {
    assertTrue(EconomyRulesConfig.initialMissions.size >= 5)
    assertEquals(10, EconomyRulesConfig.levelTiers.size)
    assertTrue(EconomyRulesConfig.initialAchievements.size >= 6)
    assertTrue(EconomyRulesConfig.initialMissions.all { it.rewardXp > 0L })
  }
}
