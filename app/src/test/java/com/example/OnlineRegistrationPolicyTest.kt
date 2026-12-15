package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import com.example.data.local.*
import com.example.data.remote.*
import com.example.data.security.*
import com.example.domain.referrals.*
import com.example.domain.review.ReviewAccessPolicy
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnlineRegistrationPolicyTest {
  @get:Rule val composeRule = createComposeRule()
  private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

  private class TestTransport : HttpTransport {
    var availabilityOffline = false
    var registerMode = "timeout"
    var verifyMode = "invalid"
    val registrationRequests = mutableListOf<HttpRequestSpec>()
    override fun execute(request: HttpRequestSpec): HttpResponseData {
      val id = request.headers["X-QR-Id"] ?: request.bodyBytes?.let {
        JSONObject(String(it, Charsets.UTF_8)).optString("id")
      }.orEmpty()
      return when {
        request.url.endsWith("/v1/users/check") -> {
          if (availabilityOffline) throw IOException("sem conexão")
          HttpResponseData(200, """{"ok":true,"data":{"id":"$id","valid_format":true,"available":true,"registered":false}}""")
        }
        request.url.endsWith("/v1/users/register") -> {
          registrationRequests.add(request)
          when (registerMode) {
            "timeout" -> throw IOException("resposta perdida")
            "malformed" -> HttpResponseData(201, """{"ok":true,"data":{"user":{"created_at":"2026-12-14T00:00:00Z"}}}""")
            "wrong-id" -> HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"9999","created_at":"2026-12-14T00:00:00Z"}}}""")
            "conflict" -> HttpResponseData(409, """{"ok":false,"error":{"code":"ID_ALREADY_REGISTERED"}}""")
            else -> HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"$id","created_at":"2026-12-14T00:00:00Z","referred_by":null},"commit":"test"}}""")
          }
        }
        request.url.endsWith("/v1/auth/verify") -> {
          if (verifyMode == "timeout") throw IOException("resposta perdida")
          HttpResponseData(401, """{"ok":false,"error":{"code":"INVALID_SIGNATURE"}}""")
        }
        request.url.endsWith("/v1/referrals/sync") ->
          HttpResponseData(200, """{"ok":true,"data":{"id":"$id","events":[],"count":0,"has_more":false,"cursor":null}}""")
        else -> error("Unexpected request: ${request.url}")
      }
    }
  }

  private fun db(): QrCashDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext<Context>(), QrCashDatabase::class.java).allowMainThreadQueries().build()

  private fun repo(db: QrCashDatabase, crypto: QrFriendsCrypto, vault: LocalCryptoVault, transport: TestTransport) =
    LocalEcosystemRepository(db, vault, crypto, QrFriendsApiGateway(crypto, transport, moshi), moshi = moshi)

  @Test fun unverifiedInternetDoesNotPermitAppAccess() {
    assertFalse(InternetAccessPolicy.permitsAccess(false, false))
    assertFalse(InternetAccessPolicy.permitsAccess(true, false))
    assertFalse(InternetAccessPolicy.permitsAccess(false, true))
    assertTrue(InternetAccessPolicy.permitsAccess(true, true))
    var retries = 0
    composeRule.setContent { InternetRequiredScreen { retries++ } }
    composeRule.onNodeWithTag("internet-required-screen").assertIsDisplayed()
    composeRule.onNodeWithText("Você está sem internet").assertIsDisplayed()
    composeRule.onNodeWithText("Tentar novamente").performClick()
    composeRule.runOnIdle { assertEquals(1, retries) }
  }

  @Test fun unavailablePreflightCreatesNoLocalAccount() = runBlocking {
    val db = db()
    val t = TestTransport().apply { availabilityOffline = true }
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    try {
      val r = repo(db, crypto, vault, t)
      assertTrue(r.registerAccount("online.test", "Teste", "SecurePass#123", "0123") is AuthActionOutcome.Failure)
      assertEquals(0, db.accountDao().countAccounts())
      assertTrue(t.registrationRequests.isEmpty())
    } finally { db.close() }
  }

  @Test fun lostReplyDoesNotActivateAccountAndLoginResumesSameIdentity() = runBlocking {
    val db = db()
    val t = TestTransport()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    try {
      val r = repo(db, crypto, vault, t)
      val result = r.registerAccount("online.test", "Teste", "SecurePass#123", "0123")
      assertTrue(result is AuthActionOutcome.Failure)
      val draft = requireNotNull(db.accountDao().getByUsername("online.test"))
      assertEquals(RemoteRegistrationStatus.PENDING.name, draft.remoteRegistrationStatus)
      assertTrue(crypto.hasKey(requireNotNull(draft.remoteKeyAlias)))
      assertTrue(r.syncReferrals(force = true) is RemoteSyncTriggerOutcome.Failed)
      val pendingLogin = r.verifyLoginCredentials("online.test", "SecurePass#123") as AuthActionOutcome.Failure
      assertFalse(pendingLogin.countAsInvalidCredentials)
      t.registerMode = "ok"
      val restarted = repo(db, crypto, vault, t)
      val logged = restarted.verifyLoginCredentials("online.test", "SecurePass#123") as AuthActionOutcome.Success
      assertEquals(draft.accountId, logged.accountId)
      assertEquals(RemoteRegistrationStatus.REGISTERED.name, db.accountDao().getById(draft.accountId)?.remoteRegistrationStatus)
      assertTrue(t.registrationRequests.size >= 3)
      val first = t.registrationRequests.first()
      val last = t.registrationRequests.last()
      assertEquals(first.headers["Idempotency-Key"], last.headers["Idempotency-Key"])
      assertArrayEquals(first.bodyBytes, last.bodyBytes)
      assertNotEquals(first.headers["X-QR-Nonce"], last.headers["X-QR-Nonce"])
    } finally { db.close() }
  }

  @Test fun invalidRegistrationResponseNeverConfirmsIdentity() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val alias = crypto.defaultAlias("test")
    crypto.ensureKeyPairAndGetSec1Base64Url(alias)
    val t = TestTransport()
    val g = QrFriendsApiGateway(crypto, t, moshi)
    for (mode in listOf("malformed", "wrong-id")) {
      t.registerMode = mode
      assertTrue(g.registerPlayerId("0123", null, alias, "test-idem") is RemoteRegisterOutcome.TransientError)
    }
  }

  @Test fun definitiveConflictBlocksLoginAndTemporaryVerificationFailureKeepsDraft() = runBlocking {
    val db = db()
    val t = TestTransport().apply { registerMode = "conflict"; verifyMode = "timeout" }
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    try {
      val r = repo(db, crypto, vault, t)
      assertTrue(r.registerAccount("online.test", "Teste", "SecurePass#123", "0123") is AuthActionOutcome.Failure)
      val draft = requireNotNull(db.accountDao().getByUsername("online.test"))
      assertEquals(RemoteRegistrationStatus.PENDING.name, draft.remoteRegistrationStatus)
      t.verifyMode = "invalid"
      val result = r.verifyLoginCredentials("online.test", "SecurePass#123") as AuthActionOutcome.Failure
      assertFalse(result.countAsInvalidCredentials)
      assertEquals(RemoteRegistrationStatus.CONFLICT_LEGACY.name, db.accountDao().getById(draft.accountId)?.remoteRegistrationStatus)
      assertTrue(crypto.hasKey(requireNotNull(draft.remoteKeyAlias)))
      assertTrue(r.syncReferrals(force = true) is RemoteSyncTriggerOutcome.Failed)
      assertTrue(r.verifyLoginCredentials("online.test", "SecurePass#123") is AuthActionOutcome.Failure)
    } finally { db.close() }
  }
  @Test fun reviewLoginProvisionsOnceAndReusesDeviceIdentity() = runBlocking {
    val db = db()
    val t = TestTransport().apply { registerMode = "ok" }
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)
    try {
      val r = repo(db, crypto, vault, t)
      val first = r.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, ReviewAccessPolicy.PASSWORD) as AuthActionOutcome.Success
      assertTrue(first.accountId.startsWith(ReviewAccessPolicy.ACCOUNT_ID_PREFIX))
      assertEquals(1, db.accountDao().countAccounts())
      assertEquals(1, t.registrationRequests.size)
      val second = r.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, ReviewAccessPolicy.PASSWORD) as AuthActionOutcome.Success
      assertEquals(first.accountId, second.accountId)
      assertEquals(1, t.registrationRequests.size)
      assertTrue(r.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, "wrong-password") is AuthActionOutcome.Failure)
      assertTrue(r.registerAccount(ReviewAccessPolicy.USERNAME, "Other", "SomePassword123") is AuthActionOutcome.Failure)
      assertEquals(1, db.accountDao().countAccounts())
    } finally { db.close() }
  }

  @Test fun reviewLoginOnSeparateInstallationsCreatesIndependentAccounts() = runBlocking {
    val firstDb = db()
    val secondDb = db()
    val firstCrypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val secondCrypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    try {
      val a = repo(firstDb, firstCrypto, LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi), TestTransport().apply { registerMode = "ok" })
      val b = repo(secondDb, secondCrypto, LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi), TestTransport().apply { registerMode = "ok" })
      val first = a.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, ReviewAccessPolicy.PASSWORD) as AuthActionOutcome.Success
      val second = b.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, ReviewAccessPolicy.PASSWORD) as AuthActionOutcome.Success
      assertNotEquals(first.accountId, second.accountId)
      val accountA = requireNotNull(firstDb.accountDao().getById(first.accountId))
      val accountB = requireNotNull(secondDb.accountDao().getById(second.accountId))
      assertNotEquals(accountA.remotePublicKeyBase64, accountB.remotePublicKeyBase64)
      assertNull(firstDb.accountDao().getById(second.accountId))
      assertNull(secondDb.accountDao().getById(first.accountId))
    } finally { firstDb.close(); secondDb.close() }
  }

  @Test fun reviewLoginOfflineCreatesNoAccount() = runBlocking {
    val db = db()
    val t = TestTransport().apply { availabilityOffline = true }
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    try {
      val r = repo(db, crypto, LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi), t)
      assertTrue(r.loginOrProvisionReviewAccount(ReviewAccessPolicy.USERNAME, ReviewAccessPolicy.PASSWORD) is AuthActionOutcome.Failure)
      assertEquals(0, db.accountDao().countAccounts())
      assertTrue(t.registrationRequests.isEmpty())
    } finally { db.close() }
  }

}
