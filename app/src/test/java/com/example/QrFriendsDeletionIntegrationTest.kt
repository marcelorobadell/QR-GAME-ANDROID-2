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
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrFriendsDeletionIntegrationTest {
  private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
  private val clock = 1797282000L
  private fun gateway(crypto: QrFriendsCrypto, transport: HttpTransport) =
    QrFriendsApiGateway(crypto, transport, moshi, baseUrl = QrFriendsApiGateway.STAGING_BASE_URL,
      nowEpochSecondsProvider = { clock })

  @Test fun requiresExplicitMatchingDeletionConfirmation() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val alias = crypto.defaultAlias("delete")
    val pub = crypto.ensureKeyPairAndGetSec1Base64Url(alias)
    val requests = mutableListOf<HttpRequestSpec>()
    var reply = HttpResponseData(200, "{}")
    val gw = gateway(crypto, object : HttpTransport {
      override fun execute(request: HttpRequestSpec): HttpResponseData {
        requests.add(request)
        return reply
      }
    })
    for (json in listOf(
      """{"ok":true,"data":{"id":"0123","deleted":true}}""",
      """{"ok":true,"data":{"id":"0123","deleted":true,"completed":false}}""",
      """{"ok":true,"data":{"id":"9999","deleted":true,"completed":true}}""",
      """{"ok":"true","data":{"id":"0123","deleted":true,"completed":true}}""",
      """{"ok":true,"data":{"id":"0123","deleted":"true","completed":true}}""",
      """{"ok":true,"data":{"id":123,"deleted":true,"completed":true}}"""
    )) {
      reply = HttpResponseData(200, json)
      assertTrue(gw.deletePlayer("0123", alias, "delete-test") is RemoteDeleteOutcome.NotConfirmed)
    }
    reply = HttpResponseData(503, """{"ok":false,"error":{"code":"DELETE_PENDING"}}""")
    assertTrue(gw.deletePlayer("0123", alias, "delete-test") is RemoteDeleteOutcome.NotConfirmed)
    reply = HttpResponseData(200, """{"ok":true,"data":{"id":"0123","deleted":true,"completed":true,"already_deleted":true}}""")
    val result = gw.deletePlayer("0123", alias, "delete-test") as RemoteDeleteOutcome.Confirmed
    assertEquals("0123", result.userId)
    assertTrue(result.alreadyDeleted)
    val req = requests.last()
    assertEquals(QrFriendsApiGateway.STAGING_BASE_URL + "/v1/users/delete", req.url)
    assertEquals("0123", req.headers["X-QR-Id"])
    assertEquals("delete-test", req.headers["Idempotency-Key"])
    assertEquals(pub, JSONObject(String(requireNotNull(req.bodyBytes), Charsets.UTF_8)).getString("public_key"))
    assertEquals("0123", JSONObject(String(requireNotNull(req.bodyBytes), Charsets.UTF_8)).getString("id"))
    assertFalse(req.headers["X-QR-Signature"].isNullOrBlank())
    assertEquals(requests.size, requests.map { it.headers["X-QR-Nonce"] }.toSet().size)
    val n = requests.size
    assertTrue(gw.deletePlayer("0123", "missing-alias", "delete-test") is RemoteDeleteOutcome.NotConfirmed)
    assertFalse(crypto.hasKey("missing-alias"))
    assertEquals(n, requests.size)
  }

  @Test fun anonymizedReferralAdvancesCursorWithoutRewardAndRejectsMalformedRecord() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val alias = crypto.defaultAlias("anon")
    crypto.ensureKeyPairAndGetSec1Base64Url(alias)
    var other = "null"
    val gw = gateway(crypto, object : HttpTransport {
      override fun execute(request: HttpRequestSpec) = HttpResponseData(200,
        """{"ok":true,"data":{"id":"0123","count":1,"total_matching":1,"has_more":true,"cursor":"v2:opaque","events":[{"event_id":"anon-1","type":"referral.created","role":"referrer","referrer_id":"0123","referee_id":$other,"created_at":"2026-12-14T00:00:00Z","anonymized":true}]}}""")
    })
    val result = gw.syncReferralsPage("0123", alias, null, 100) as RemoteSyncOutcome.Success
    assertTrue(result.events.isEmpty())
    assertEquals(listOf(ReferralPrivacyEvent("anon-1", "referrer", "2026-12-14T00:00:00Z")), result.privacyEvents)
    assertTrue(result.hasMore)
    assertEquals("v2:opaque", result.cursor)
    other = "\"9999\""
    assertTrue(gw.syncReferralsPage("0123", alias, null, 100) is RemoteSyncOutcome.TransientError)
  }

  @Test fun stagingHealthRejectsProductionRegistry() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val gw = gateway(crypto, object : HttpTransport {
      override fun execute(request: HttpRequestSpec) = HttpResponseData(200,
        """{"status":"ok","api_version":"1.3.2","schema_version":2,"github":{"reachable":true},"storage":{"durable_object":true},"registry":{"path":"qr-game/registry.json"}}""")
    })
    assertTrue(gw.checkHealth().isFailure)
    val compatible = gateway(crypto, object : HttpTransport {
      override fun execute(request: HttpRequestSpec) = HttpResponseData(200,
        """{"status":"ok","api_version":"1.3.3","schema_version":2,"github":{"reachable":true},"storage":{"durable_object":true},"registry":{"path":"qr-game/registry.test.json"}}""")
    })
    assertTrue(compatible.checkHealth().isSuccess)
  }

  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  @Test fun remoteTimeoutPreservesIdentityAndRetryCleansOnlyConfirmedAccount() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val calls = mutableListOf<HttpRequestSpec>()
    var failDeletion = true
    val gw = gateway(crypto, object : HttpTransport {
      override fun execute(request: HttpRequestSpec): HttpResponseData {
        val id = request.headers["X-QR-Id"] ?: request.bodyBytes?.let {
          JSONObject(String(it, Charsets.UTF_8)).optString("id")
        }.orEmpty()
        return when {
          request.url.endsWith("/v1/health") -> HttpResponseData(200,
            """{"status":"ok","api_version":"1.3.2","schema_version":2,"github":{"reachable":true},"storage":{"durable_object":true},"registry":{"path":"qr-game/registry.test.json"}}""")
          request.url.endsWith("/v1/users/check") -> HttpResponseData(200,
            """{"ok":true,"data":{"id":"$id","valid_format":true,"available":true,"registered":false}}""")
          request.url.endsWith("/v1/users/register") -> HttpResponseData(201,
            """{"ok":true,"data":{"user":{"id":"$id","created_at":"2026-12-14T00:00:00Z","referred_by":null},"commit":"test"}}""")
          request.url.endsWith("/v1/referrals/sync") -> HttpResponseData(200,
            """{"ok":true,"data":{"id":"$id","events":[],"count":0,"has_more":false,"cursor":null}}""")
          request.url.endsWith("/v1/users/delete") -> {
            calls.add(request)
            if (failDeletion) throw IOException("Resposta perdida")
            HttpResponseData(200, """{"ok":true,"data":{"id":"$id","deleted":true,"completed":true,"already_deleted":true}}""")
          }
          else -> error("Unexpected HTTP route: ${request.url}")
        }
      }
    })
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    val photos = ProfilePhotoStore(context)
    val repo = LocalEcosystemRepository(db, vault, qrFriendsCrypto = crypto, referralGateway = gw, moshi = moshi, profilePhotos = photos)
    try {
      val target = repo.registerAccount("test.delete", "Teste A", "SecurePass#123", "0181") as AuthActionOutcome.Success
      val keep = repo.registerAccount("test.keep", "Teste B", "SecurePass#123", "0182") as AuthActionOutcome.Success
      val keepBefore = requireNotNull(db.accountDao().getById(keep.accountId))
      val keepWallet = db.walletDao().getWallet(keep.accountId)
      val alias = requireNotNull(db.accountDao().getById(target.accountId)?.remoteKeyAlias)
      repo.setActiveAccountId(target.accountId)
      val source = java.io.File.createTempFile("perfil-", ".png", context.cacheDir)
      val image = android.graphics.Bitmap.createBitmap(1600, 900, android.graphics.Bitmap.Config.ARGB_8888)
      source.outputStream().use { assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
      repo.saveProfilePhoto(target.accountId, android.net.Uri.fromFile(source))
      assertTrue(source.delete())
      val saved = requireNotNull(ProfilePhotoStore(context).read(target.accountId))
      assertTrue(maxOf(saved.width, saved.height) in 1..768)
      assertNull(photos.read(keep.accountId))
      photos.write(keep.accountId, saved)
      assertTrue(repo.deleteActiveAccountCompletely() is AccountDeletionOutcome.NotCompleted)
      assertNotNull(photos.read(target.accountId))
      assertEquals(RemoteRegistrationStatus.DELETION_PENDING.name, db.accountDao().getById(target.accountId)?.remoteRegistrationStatus)
      assertTrue(crypto.hasKey(alias))
      assertNotNull(db.walletDao().getWallet(target.accountId))
      assertTrue(repo.registerActiveAccountRemotely() is RemoteSyncTriggerOutcome.Failed)
      failDeletion = false
      val restarted = LocalEcosystemRepository(db, vault, qrFriendsCrypto = crypto, referralGateway = gw, moshi = moshi, profilePhotos = photos)
      restarted.setActiveAccountId(target.accountId)
      assertTrue(restarted.deleteActiveAccountCompletely() is AccountDeletionOutcome.Completed)
      assertNull(photos.read(target.accountId))
      assertNotNull(photos.read(keep.accountId))
      assertNull(db.accountDao().getById(target.accountId))
      assertNull(db.walletDao().getWallet(target.accountId))
      assertFalse(crypto.hasKey(alias))
      assertEquals(keepBefore, db.accountDao().getById(keep.accountId))
      assertEquals(keepWallet, db.walletDao().getWallet(keep.accountId))
      assertEquals(2, calls.size)
      assertEquals(calls[0].headers["Idempotency-Key"], calls[1].headers["Idempotency-Key"])
      assertArrayEquals(calls[0].bodyBytes, calls[1].bodyBytes)
      assertNotEquals(calls[0].headers["X-QR-Nonce"], calls[1].headers["X-QR-Nonce"])
    } finally { db.close() }
  }
}
