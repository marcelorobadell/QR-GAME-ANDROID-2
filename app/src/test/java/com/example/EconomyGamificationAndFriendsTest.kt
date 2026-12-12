package com.example

import com.example.data.remote.DisconnectedTestTransport
import com.example.data.remote.QrFriendsApiGateway
import com.example.data.security.InMemoryTestEcdsaKeyProvider
import com.example.data.security.QrFriendsCrypto
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.referrals.PublicReferralEventEntry
import com.example.domain.referrals.PublicReferralRegistryDocument
import com.example.domain.referrals.PublicReferralUserEntry
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.example.domain.referrals.RemoteRegisterOutcome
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
  fun `disconnected transport reports transient network error cleanly without fake sync`() = runBlocking {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val gateway = QrFriendsApiGateway(
      crypto = crypto,
      transport = DisconnectedTestTransport(),
      moshi = moshi,
    )

    val lookup = gateway.checkIdAvailability("0042")
    assertTrue(lookup is ReferralIdAvailability.NetworkError)

    val reg = gateway.registerPlayerId(
      referralId = "0042",
      referredBy = null,
      keyAlias = crypto.defaultAlias("acct-1"),
      idempotencyKey = "reg-acct-1",
    )
    assertTrue(reg is RemoteRegisterOutcome.TransientError)
  }

  @Test
  fun `public referral registry JSON v2 roundtrips cleanly with leading zeros intact`() {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val doc = PublicReferralRegistryDocument(
      version = 2,
      updatedAt = "2026-12-12T00:00:00Z",
      users = listOf(
        PublicReferralUserEntry(
          id = "00042",
          publicKey = "B".repeat(87),
          createdAt = "2026-12-12T00:00:00Z",
          referredBy = null,
        ),
      ),
      referrals = listOf(
        PublicReferralEventEntry(
          eventId = "evt-1",
          type = "referral.created",
          role = "referrer",
          referrerId = "00042",
          refereeId = "0099",
          createdAt = "2026-12-12T00:01:00Z",
        ),
      ),
    )
    val adapter = moshi.adapter(PublicReferralRegistryDocument::class.java)
    val json = adapter.toJson(doc)
    val decoded = adapter.fromJson(json)
    assertEquals(doc, decoded)
    assertEquals("00042", decoded?.users?.first()?.id)
    assertEquals("0099", decoded?.referrals?.first()?.refereeId)
  }

  @Test
  fun `missions and achievements catalogs in EconomyRulesConfig are complete and non-empty`() {
    assertTrue(EconomyRulesConfig.initialMissions.size >= 5)
    assertEquals(10, EconomyRulesConfig.levelTiers.size)
    assertTrue(EconomyRulesConfig.initialAchievements.size >= 6)
    assertTrue(EconomyRulesConfig.initialMissions.all { it.rewardXp > 0L })
  }
}
