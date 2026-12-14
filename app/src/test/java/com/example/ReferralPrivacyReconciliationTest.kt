package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.remote.*
import com.example.data.security.*
import com.example.domain.referrals.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReferralPrivacyReconciliationTest {
  @Test fun alreadyCreditedEventIsRedactedBehindCursorWithoutChangingBalanceOrRecrediting() = runBlocking {
    val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    val created = "2026-12-14T00:00:00Z"
    val live = """{"event_id":"event-old","type":"referral.created","role":"referrer","referrer_id":"0123","referee_id":"0456","created_at":"$created"}"""
    val redacted = """{"event_id":"event-old","type":"referral.created","role":"referrer","referrer_id":"0123","referee_id":null,"created_at":"$created","anonymized":true}"""
    var deleted = false
    var replay = false
    var privacyCalls = 0
    val transport = object : HttpTransport {
      override fun execute(request: HttpRequestSpec): HttpResponseData = when {
        request.url.endsWith("/v1/users/check") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0123","valid_format":true,"available":true,"registered":false}}""")
        request.url.endsWith("/v1/users/register") -> HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"0123","created_at":"$created","referred_by":null}}}""")
        request.url.endsWith("/v1/referrals/privacy") -> {
          privacyCalls++
          val ids = JSONObject(String(requireNotNull(request.bodyBytes), Charsets.UTF_8)).getJSONArray("event_ids")
          assertEquals("event-old", ids.getString(0))
          val events = if (deleted) redacted else ""
          HttpResponseData(200, """{"ok":true,"data":{"id":"0123","privacy_version":1,"events":[$events],"count":${if(deleted) 1 else 0}}}""")
        }
        request.url.endsWith("/v1/referrals/sync") -> {
          val events = if (!deleted || replay) live else ""
          HttpResponseData(200, """{"ok":true,"data":{"id":"0123","events":[$events],"count":${if(events.isEmpty()) 0 else 1},"cursor":"v2:advanced","has_more":false}}""")
        }
        else -> error("Unexpected route")
      }
    }
    val r = LocalEcosystemRepository(db, vault, crypto, QrFriendsApiGateway(crypto, transport, moshi), moshi = moshi, requirePrivacyReconciliation = true)
    try {
      val reg = r.registerAccount("privacy.test", "Teste", "SecurePass#123", "0123") as AuthActionOutcome.Success
      val accountId = reg.accountId
      val walletBefore = requireNotNull(db.walletDao().getWallet(accountId))
      assertEquals(5_000_000L, walletBefore.usdUnitMicros)
      assertEquals("0456", db.referralEventDao().listByAccount(accountId).single().refereeId)
      assertEquals("v2:advanced", db.accountDao().getById(accountId)?.lastReferralSyncCursor)
      deleted = true
      assertTrue(r.syncReferrals(force = true) is RemoteSyncTriggerOutcome.Synced)
      assertEquals(1, privacyCalls)
      val event = db.referralEventDao().listByAccount(accountId).single()
      assertEquals("", event.refereeId)
      assertEquals("event-old", event.eventId)
      assertEquals(5_000_000L, event.rewardMicros)
      val guest = db.referralDao().listByOwner(accountId).single()
      assertEquals("", guest.guestReferralId)
      assertEquals("Jogador excluído", guest.guestDisplayName)
      assertFalse(db.ledgerDao().listByAccount(accountId).any { "#0456" in it.title || "#0456" in it.subtitle })
      assertFalse(db.notificationDao().listByAccount(accountId).any { "#0456" in it.title || "#0456" in it.message })
      assertEquals(walletBefore, db.walletDao().getWallet(accountId))
      replay = true
      r.syncReferrals(force = true)
      assertEquals(walletBefore, db.walletDao().getWallet(accountId))
      assertEquals("", db.referralEventDao().listByAccount(accountId).single().refereeId)
      assertTrue(r.exportEncryptedBackup("PrivacyBackup#2026") is BackupOperationOutcome.ExportReady)
    } finally { db.close() }
  }
}
