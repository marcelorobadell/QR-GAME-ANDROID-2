package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AuthActionOutcome
import com.example.data.local.FiscalScanOutcome
import com.example.data.local.LocalEcosystemRepository
import com.example.data.local.LocalEcosystemState
import com.example.data.local.QrCashDatabase
import com.example.data.local.RemoteSyncTriggerOutcome
import com.example.data.preferences.LocalAuthSession
import com.example.data.remote.HttpRequestSpec
import com.example.data.remote.HttpResponseData
import com.example.data.remote.HttpTransport
import com.example.data.remote.QrFriendsApiGateway
import com.example.data.security.BiometricAvailability
import com.example.data.security.InMemoryTestEcdsaKeyProvider
import com.example.data.security.InMemoryTestSecretKeyProvider
import com.example.data.security.LocalCryptoVault
import com.example.data.security.QrFriendsCrypto
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.fiscal.NfeQrParser
import com.example.domain.referrals.ReferralIdAvailability
import com.example.domain.referrals.ReferralValidationOutcome
import com.example.domain.referrals.RemoteAuthVerifyOutcome
import com.example.domain.referrals.RemoteRegistrationStatus
import com.example.ui.IdCheckUiState
import com.example.ui.ReferrerCheckUiState
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.theme.QrCashTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrFriendsIntegrationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private class MockApiTransport(
    private val handler: (HttpRequestSpec) -> HttpResponseData,
  ) : HttpTransport {
    val recordedRequests = mutableListOf<HttpRequestSpec>()
    override fun execute(request: HttpRequestSpec): HttpResponseData {
      recordedRequests.add(request)
      return handler(request)
    }
  }

  private fun newTestMoshi(): Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

  private fun validNfceKey(docSuffix: String = "5151"): String {
    val prefix = "352612112223330001816500100000${docSuffix}10000$docSuffix"
    return prefix + NfeQrParser.computeModulo11Dv(prefix)
  }

  @Test
  fun `01_02_leading_zeros_and_strict_4_to_8_digit_id_preserved_across_http_and_room`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> {
          val id = JSONObject(String(req.bodyBytes!!, StandardCharsets.UTF_8)).getString("id")
          HttpResponseData(
            200,
            """{"ok":true,"data":{"id":"$id","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""",
          )
        }
        req.url.endsWith("/v1/users/register") -> {
          val id = JSONObject(String(req.bodyBytes!!, StandardCharsets.UTF_8)).getString("id")
          HttpResponseData(
            201,
            """{"ok":true,"data":{"user":{"id":"$id","created_at":"2026-12-12T00:00:00Z","referred_by":null},"referral":null,"commit":"abc","server_time":1760000001}}""",
          )
        }
        req.url.endsWith("/v1/referrals/sync") -> {
          HttpResponseData(
            200,
            """{"ok":true,"data":{"id":"0004","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":1760000002}}""",
          )
        }
        else -> HttpResponseData(404, """{"ok":false,"error":{"code":"NOT_FOUND"}}""")
      }
    }

    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = moshi, nowEpochSecondsProvider = { 1760000000L })
    val repo = LocalEcosystemRepository(database = db, cryptoVault = vault, qrFriendsCrypto = crypto, referralGateway = gateway, moshi = moshi)

    try {
      runBlocking {
        val outcome = repo.registerAccount("rafael.zero", "Rafael", "SenhaForte#123", desiredReferralIdRaw = "0004")
        assertTrue(outcome is AuthActionOutcome.Success)
        val acct = db.accountDao().getById((outcome as AuthActionOutcome.Success).accountId)!!
        assertEquals("0004", acct.referralId)

        val regReq = transport.recordedRequests.first { it.url.endsWith("/v1/users/register") }
        assertEquals("0004", regReq.headers["X-QR-Id"])
        assertTrue(String(regReq.bodyBytes!!, StandardCharsets.UTF_8).contains("\"id\":\"0004\""))
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `03_04_05_06_unique_keys_sec1_p1363_canonical_and_clock_skew_retry`() {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val pubA = crypto.ensureKeyPairAndGetSec1Base64Url(crypto.defaultAlias("acct-A"))
    val pubB = crypto.ensureKeyPairAndGetSec1Base64Url(crypto.defaultAlias("acct-B"))

    // 3. Chaves únicas por conta
    assertNotEquals(pubA, pubB)

    // 4. Chave pública SEC1 não comprimida (65 bytes começando em 0x04) em Base64URL sem padding (87 chars)
    assertEquals(87, pubA.length)
    assertFalse(pubA.contains('='))
    val decodedSec1 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).decode(pubA)
    assertEquals(65, decodedSec1.size)
    assertEquals(0x04.toByte(), decodedSec1[0])

    // 5. Assinatura ASN.1 DER -> IEEE P1363 fixa de 64 bytes, inclusive escalar < 32 bytes / bit de sinal 0x00
    val smallR = byteArrayOf(0x7F.toByte(), 0x01.toByte())
    val paddedS = ByteArray(33).apply { this[0] = 0x00; this[1] = 0x80.toByte(); this[32] = 0x05 }
    val syntheticDer = byteArrayOf(0x30, (2 + smallR.size + 2 + paddedS.size).toByte(), 0x02, smallR.size.toByte()) +
      smallR + byteArrayOf(0x02, paddedS.size.toByte()) + paddedS
    val p1363 = QrFriendsCrypto.derToP1363(syntheticDer)
    assertEquals(64, p1363.size)
    assertEquals(BigInteger(1, smallR), BigInteger(1, p1363.copyOfRange(0, 32)))
    assertEquals(BigInteger(1, paddedS), BigInteger(1, p1363.copyOfRange(32, 64)))

    // Roundtrip de assinatura real + verificação criptográfica com chave SEC1 + P1363
    val body = """{"since":"2026-01-01T00:00:00Z","limit":100}""".toByteArray(StandardCharsets.UTF_8)
    val signed = crypto.signRequest(
      alias = crypto.defaultAlias("acct-A"),
      method = "POST",
      path = "/v1/referrals/sync",
      rawBodyBytes = body,
      timestampSeconds = 1760000100L,
      nonce = "nonce_test_1234567890",
    )
    assertEquals(6, signed.canonicalString.split("\n").size)
    assertTrue(signed.canonicalString.startsWith("QRGAME-V1\nPOST\n/v1/referrals/sync\n1760000100\nnonce_test_1234567890\n"))
    assertEquals(64, Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).decode(signed.signatureBase64Url).size)
    assertTrue(crypto.verifyCanonicalWithP1363(pubA, signed.canonicalString, signed.signatureBase64Url))
    assertFalse(crypto.verifyCanonicalWithP1363(pubB, signed.canonicalString, signed.signatureBase64Url))

    // 6. Retry automático por TIMESTAMP_OUT_OF_WINDOW com ajuste de offset e novo nonce
    val callCount = AtomicInteger(0)
    val transport = MockApiTransport { req ->
      val n = callCount.incrementAndGet()
      if (n == 1) {
        HttpResponseData(
          401,
          """{"ok":false,"error":{"code":"TIMESTAMP_OUT_OF_WINDOW","message":"Expired","details":{"server_time":1760005000}}}""",
        )
      } else {
        val verified = crypto.verifyCanonicalWithP1363(
          publicKeyBase64Url = pubA,
          canonicalString = QrFriendsCrypto.buildCanonicalString(
            method = "POST",
            path = "/v1/auth/verify",
            timestampSeconds = req.headers["X-QR-Timestamp"]!!.toLong(),
            nonce = req.headers["X-QR-Nonce"]!!,
            rawBodyBytes = req.bodyBytes!!,
          ),
          p1363SignatureBase64Url = req.headers["X-QR-Signature"]!!,
        )
        assertTrue(verified)
        HttpResponseData(
          200,
          """{"ok":true,"data":{"authenticated":true,"id":"0042","server_time":1760005000}}""",
        )
      }
    }
    val gateway = QrFriendsApiGateway(
      crypto = crypto,
      transport = transport,
      moshi = newTestMoshi(),
      nowEpochSecondsProvider = { 1760000000L },
    )
    runBlocking {
      val res = gateway.verifyAuth("0042", crypto.defaultAlias("acct-A"))
      assertTrue(res is RemoteAuthVerifyOutcome.Verified)
      assertEquals(2, transport.recordedRequests.size)
      assertNotEquals(
        transport.recordedRequests[0].headers["X-QR-Nonce"],
        transport.recordedRequests[1].headers["X-QR-Nonce"],
      )
      assertEquals("1760005000", transport.recordedRequests[1].headers["X-QR-Timestamp"])
    }
  }

  @Test
  fun `07_08_check_availability_and_validate_referral_cover_all_server_outcomes`() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    var mode = "AVAILABLE"
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> when (mode) {
          "AVAILABLE" -> HttpResponseData(200, """{"ok":true,"data":{"id":"0077","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""")
          "OCCUPIED" -> HttpResponseData(200, """{"ok":true,"data":{"id":"0077","valid_format":true,"available":false,"registered":true,"reason":"ALREADY_REGISTERED","server_time":1760000000}}""")
          "RATE_LIMIT" -> HttpResponseData(429, """{"ok":false,"error":{"code":"RATE_LIMITED","message":"Wait"}}""")
          else -> throw IOException("offline")
        }
        req.url.endsWith("/v1/referrals/validate") -> when (mode) {
          "VALID_REF" -> HttpResponseData(200, """{"ok":true,"data":{"valid":true,"reason":"VALID","referrer_exists":true,"referrer":{"id":"0042","created_at":"2026-01-01T00:00:00Z"}}}""")
          "MISSING_REF" -> HttpResponseData(200, """{"ok":true,"data":{"valid":false,"reason":"REFERRER_NOT_FOUND","referrer_exists":false}}""")
          "ALREADY_REG" -> HttpResponseData(200, """{"ok":true,"data":{"valid":false,"reason":"ID_ALREADY_REGISTERED","referrer_exists":true}}""")
          else -> HttpResponseData(200, """{"ok":true,"data":{"valid":false,"reason":"SELF_REFERRAL","referrer_exists":false}}""")
        }
        else -> HttpResponseData(404, "{}")
      }
    }
    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = newTestMoshi())

    assertTrue(gateway.checkIdAvailability("0077") is ReferralIdAvailability.Available)
    mode = "OCCUPIED"
    assertTrue(gateway.checkIdAvailability("0077") is ReferralIdAvailability.Occupied)
    mode = "RATE_LIMIT"
    val rl = gateway.checkIdAvailability("0077")
    assertTrue(rl is ReferralIdAvailability.NetworkError && rl.isRateLimited)
    mode = "OFFLINE"
    assertTrue(gateway.checkIdAvailability("0077") is ReferralIdAvailability.NetworkError)

    mode = "VALID_REF"
    assertTrue(gateway.validateReferral("5555", "0042") is ReferralValidationOutcome.Valid)
    mode = "MISSING_REF"
    val missing = gateway.validateReferral("5555", "9999")
    assertTrue(missing is ReferralValidationOutcome.Rejected && missing.code == "REFERRER_NOT_FOUND")
    mode = "ALREADY_REG"
    val already = gateway.validateReferral("5555", "0042")
    assertTrue(already is ReferralValidationOutcome.Rejected && already.code == "ID_ALREADY_REGISTERED")
    // Autoindicação bloqueada imediatamente no cliente
    val self = gateway.validateReferral("0042", "0042")
    assertTrue(self is ReferralValidationOutcome.Rejected && self.code == "SELF_REFERRAL")
  }

  @Test
  fun `09_10_11_12_register_blocks_self_referral_missing_referrer_and_preserves_local_on_conflict`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)

    var nextRegisterStatus = 201
    var nextRegisterBody = """{"ok":true,"data":{"user":{"id":"0007","created_at":"2026-12-12T00:00:00Z","referred_by":"0042"},"referral":{"event_id":"evt-ref-1","referrer_id":"0042","referee_id":"0007","created_at":"2026-12-12T00:00:00Z"},"commit":"sha1","server_time":1760000000}}"""
    var validateValid = true

    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> HttpResponseData(
          200,
          """{"ok":true,"data":{"id":"0007","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""",
        )
        req.url.endsWith("/v1/referrals/validate") -> if (validateValid) {
          HttpResponseData(200, """{"ok":true,"data":{"valid":true,"reason":"VALID","referrer_exists":true,"referrer":{"id":"0042"}}}""")
        } else {
          HttpResponseData(200, """{"ok":true,"data":{"valid":false,"reason":"REFERRER_NOT_FOUND","referrer_exists":false}}""")
        }
        req.url.endsWith("/v1/users/register") -> HttpResponseData(nextRegisterStatus, nextRegisterBody)
        req.url.endsWith("/v1/auth/verify") -> HttpResponseData(401, """{"ok":false,"error":{"code":"INVALID_SIGNATURE","message":"Mismatch"}}""")
        req.url.endsWith("/v1/referrals/sync") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0007","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":1760000001}}""")
        else -> HttpResponseData(404, "{}")
      }
    }

    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = moshi, nowEpochSecondsProvider = { 1760000000L })
    val repo = LocalEcosystemRepository(database = db, cryptoVault = vault, qrFriendsCrypto = crypto, referralGateway = gateway, moshi = moshi)

    try {
      runBlocking {
        // 10. Autoindicação bloqueada
        val selfRes = repo.registerAccount("self.user", "Self", "SenhaForte#123", "0007", "0007")
        assertTrue(selfRes is AuthActionOutcome.Failure)

        // 11. Indicador inexistente rejeitado
        validateValid = false
        val missingRef = repo.registerAccount("missing.ref", "Miss", "SenhaForte#123", "0007", "9999")
        assertTrue(missingRef is AuthActionOutcome.Failure)

        // 09. Cadastro completo com indicador válido e evento retornado
        validateValid = true
        val okReg = repo.registerAccount("alice.ok", "Alice", "SenhaForte#123", "0007", "0042")
        assertTrue(okReg is AuthActionOutcome.Success)
        val aliceId = (okReg as AuthActionOutcome.Success).accountId
        val aliceAcct = db.accountDao().getById(aliceId)!!
        assertEquals(RemoteRegistrationStatus.REGISTERED.name, aliceAcct.remoteRegistrationStatus)
        assertTrue(aliceAcct.referralQualified)
        assertEquals(0L, db.walletDao().getWallet(aliceId)!!.usdUnitMicros) // Indicado não recebe bônus indevido
        assertEquals(1, db.referralEventDao().listByAccount(aliceId).size)

        // 12. Conflito 409 ID_ALREADY_REGISTERED ao registrar conta legada preserva conta e saldo locais
        val bobOutcome = repo.registerAccount("bob.legacy", "Bob", "SenhaForte#123", "0088", null)
        // Simula resposta 409 com saldo pré-existente sem crash nem deleção
        val bobId = (bobOutcome as AuthActionOutcome.Success).accountId
        repo.submitFiscalScan(validNfceKey("9191"), purchaseCentsOverride = 50_000L)
        val bobCoinsBefore = db.walletDao().getWallet(bobId)!!.qrCoinBalance
        db.accountDao().update(db.accountDao().getById(bobId)!!.copy(remoteRegistrationStatus = RemoteRegistrationStatus.PENDING.name))
        nextRegisterStatus = 409
        nextRegisterBody = """{"ok":false,"error":{"code":"ID_ALREADY_REGISTERED","message":"Already taken"}}"""
        val conflictRes = repo.syncReferrals(force = true)
        assertTrue(conflictRes is RemoteSyncTriggerOutcome.Failed)
        val bobAfter = db.accountDao().getById(bobId)!!
        assertEquals(RemoteRegistrationStatus.CONFLICT_LEGACY.name, bobAfter.remoteRegistrationStatus)
        assertEquals(bobCoinsBefore, db.walletDao().getWallet(bobId)!!.qrCoinBalance)
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `13_14_15_sync_pagination_tie_cursor_idempotency_and_single_credit_path`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)

    var syncCall = 0
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0042","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""")
        req.url.endsWith("/v1/users/register") -> HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"0042","created_at":"2026-12-12T00:00:00Z"},"referral":null,"server_time":1760000000}}""")
        req.url.endsWith("/v1/referrals/sync") -> {
          syncCall++
          when (syncCall) {
            1 -> HttpResponseData(200, """{"ok":true,"data":{"id":"0042","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":1760000000}}""")
            2 -> HttpResponseData(
              200,
              """{"ok":true,"data":{"id":"0042","events":[
                {"event_id":"evt-1","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1001","created_at":"2026-12-12T01:00:00Z"},
                {"event_id":"evt-2","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1002","created_at":"2026-12-12T01:00:00Z"}
              ],"count":2,"total_matching":3,"cursor":"2026-12-12T01:00:00Z","has_more":true,"server_time":1760000010}}""",
            )
            3 -> HttpResponseData(
              200,
              // Inclui evt-2 novamente no limite de empate de timestamp + evt-3 novo!
              """{"ok":true,"data":{"id":"0042","events":[
                {"event_id":"evt-2","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1002","created_at":"2026-12-12T01:00:00Z"},
                {"event_id":"evt-3","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1003","created_at":"2026-12-12T01:00:00Z"},
                {"event_id":"evt-as-referee","type":"referral.created","role":"referee","referrer_id":"0001","referee_id":"0042","created_at":"2026-12-12T01:01:00Z"}
              ],"count":3,"total_matching":3,"cursor":"2026-12-12T01:01:00Z","has_more":false,"server_time":1760000011}}""",
            )
            else -> HttpResponseData(
              200,
              // Resync repetindo todos os eventos -> não pode duplicar crédito
              """{"ok":true,"data":{"id":"0042","events":[
                {"event_id":"evt-1","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1001","created_at":"2026-12-12T01:00:00Z"},
                {"event_id":"evt-2","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1002","created_at":"2026-12-12T01:00:00Z"},
                {"event_id":"evt-3","type":"referral.created","role":"referrer","referrer_id":"0042","referee_id":"1003","created_at":"2026-12-12T01:00:00Z"}
              ],"count":3,"total_matching":3,"cursor":"2026-12-12T01:01:00Z","has_more":false,"server_time":1760000020}}""",
            )
          }
        }
        else -> HttpResponseData(404, "{}")
      }
    }

    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = moshi, nowEpochSecondsProvider = { 1760000000L })
    val repo = LocalEcosystemRepository(database = db, cryptoVault = vault, qrFriendsCrypto = crypto, referralGateway = gateway, moshi = moshi)

    try {
      runBlocking {
        val reg = repo.registerAccount("indicador", "Indicador", "SenhaForte#123", "0042", null) as AuthActionOutcome.Success
        val acctId = reg.accountId

        val syncRes1 = repo.syncReferrals(force = true)
        assertTrue(syncRes1 is RemoteSyncTriggerOutcome.Synced)
        assertEquals(3, (syncRes1 as RemoteSyncTriggerOutcome.Synced).newReferralsRewarded)

        // Exatamente 3 x 5 U$-D = 15 U$-D (15_000_000 micros), integridade HMAC íntegra e conquista ach-7 completada
        val wal1 = db.walletDao().getWallet(acctId)!!
        assertEquals(3L * EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS, wal1.usdUnitMicros)
        assertTrue(vault.verifyWalletIntegrityDigest(wal1.integrityDigest, acctId, wal1.qrCoinBalance, wal1.usdUnitMicros, wal1.qrXpBalance, wal1.pendingQrCoin, wal1.ruleVersion))
        val ach7 = db.achievementDao().listByAccount(acctId).first { it.achievementId == "ach-7" }
        assertEquals("COMPLETED", ach7.stateName)

        // Resync repetido não pode creditar novamente
        val syncRes2 = repo.syncReferrals(force = true) as RemoteSyncTriggerOutcome.Synced
        assertEquals(0, syncRes2.newReferralsRewarded)
        assertEquals(3L * EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS, db.walletDao().getWallet(acctId)!!.usdUnitMicros)

        // Escanear NFC-e não dispara bônus de indicação local duplicado
        val scanRes = repo.submitFiscalScan(validNfceKey("7272"), purchaseCentsOverride = 10_000L)
        assertTrue(scanRes is FiscalScanOutcome.Accepted)
        assertEquals(3L * EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS, db.walletDao().getWallet(acctId)!!.usdUnitMicros)
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `16_17_offline_retry_keeps_identical_idempotency_key_and_raw_body_with_fresh_nonce`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)

    var clock = 1760000000L
    var failNetwork = true
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> if (failNetwork) throw IOException("offline") else HttpResponseData(200, """{"ok":true,"data":{"id":"0101","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":$clock}}""")
        req.url.endsWith("/v1/users/register") -> if (failNetwork) throw IOException("timeout after send") else HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"0101","created_at":"2026-12-12T00:00:00Z"},"referral":null,"server_time":$clock}}""")
        req.url.endsWith("/v1/referrals/sync") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0101","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":$clock}}""")
        else -> HttpResponseData(404, "{}")
      }
    }

    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = moshi, nowEpochSecondsProvider = { clock })
    val repo = LocalEcosystemRepository(database = db, cryptoVault = vault, qrFriendsCrypto = crypto, referralGateway = gateway, moshi = moshi)

    try {
      runBlocking {
        // Cadastro offline cria conta local como PENDING sem crash
        val reg = repo.registerAccount("offline.user", "Offline", "SenhaForte#123", "0101", null) as AuthActionOutcome.Success
        val acctId = reg.accountId
        assertEquals(RemoteRegistrationStatus.PENDING.name, db.accountDao().getById(acctId)!!.remoteRegistrationStatus)
        val firstAttempt = transport.recordedRequests.last { it.url.endsWith("/v1/users/register") }

        // Simula retorno de conectividade depois de 15 segundos
        failNetwork = false
        clock += 15L
        val recovered = repo.syncOnConnectivityRestoredIfPending()
        assertTrue(recovered is RemoteSyncTriggerOutcome.Synced)
        assertEquals(RemoteRegistrationStatus.REGISTERED.name, db.accountDao().getById(acctId)!!.remoteRegistrationStatus)

        val regReqs = transport.recordedRequests.filter { it.url.endsWith("/v1/users/register") }
        assertEquals(2, regReqs.size)
        val secondAttempt = regReqs[1]
        // Mesmo Idempotency-Key e exato corpo JSON, mas nonce/timestamp/assinatura renovados!
        assertEquals(firstAttempt.headers["Idempotency-Key"], secondAttempt.headers["Idempotency-Key"])
        assertEquals(String(firstAttempt.bodyBytes!!, StandardCharsets.UTF_8), String(secondAttempt.bodyBytes!!, StandardCharsets.UTF_8))
        assertNotEquals(firstAttempt.headers["X-QR-Nonce"], secondAttempt.headers["X-QR-Nonce"])
        assertNotEquals(firstAttempt.headers["X-QR-Timestamp"], secondAttempt.headers["X-QR-Timestamp"])
        assertNotEquals(firstAttempt.headers["X-QR-Signature"], secondAttempt.headers["X-QR-Signature"])
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `18_key_rotation_updates_keystore_alias_and_old_key_is_deleted_only_after_confirmation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val keyProvider = InMemoryTestEcdsaKeyProvider()
    val crypto = QrFriendsCrypto(keyProvider)
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)

    var activePubKeyOnServer: String? = null
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0202","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""")
        req.url.endsWith("/v1/users/register") -> {
          activePubKeyOnServer = JSONObject(String(req.bodyBytes!!, StandardCharsets.UTF_8)).getString("public_key")
          HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"0202","created_at":"2026-12-12T00:00:00Z"},"referral":null,"server_time":1760000000}}""")
        }
        req.url.endsWith("/v1/auth/rotate-key") -> {
          val okCurrent = crypto.verifyCanonicalWithP1363(
            activePubKeyOnServer!!,
            QrFriendsCrypto.buildCanonicalString("POST", "/v1/auth/rotate-key", req.headers["X-QR-Timestamp"]!!.toLong(), req.headers["X-QR-Nonce"]!!, req.bodyBytes!!),
            req.headers["X-QR-Signature"]!!,
          )
          if (!okCurrent) {
            HttpResponseData(401, """{"ok":false,"error":{"code":"INVALID_SIGNATURE","message":"Old key mismatch"}}""")
          } else {
            activePubKeyOnServer = JSONObject(String(req.bodyBytes!!, StandardCharsets.UTF_8)).getString("new_public_key")
            HttpResponseData(200, """{"ok":true,"data":{"id":"0202","rotated":true,"commit":"rot1","server_time":1760000050}}""")
          }
        }
        req.url.endsWith("/v1/auth/verify") -> {
          val ok = crypto.verifyCanonicalWithP1363(
            activePubKeyOnServer!!,
            QrFriendsCrypto.buildCanonicalString("POST", "/v1/auth/verify", req.headers["X-QR-Timestamp"]!!.toLong(), req.headers["X-QR-Nonce"]!!, req.bodyBytes!!),
            req.headers["X-QR-Signature"]!!,
          )
          if (ok) HttpResponseData(200, """{"ok":true,"data":{"authenticated":true,"id":"0202","server_time":1760000055}}""")
          else HttpResponseData(401, """{"ok":false,"error":{"code":"INVALID_SIGNATURE","message":"Rejected"}}""")
        }
        req.url.endsWith("/v1/referrals/sync") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0202","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":1760000060}}""")
        else -> HttpResponseData(404, "{}")
      }
    }

    val gateway = QrFriendsApiGateway(crypto = crypto, transport = transport, moshi = moshi, nowEpochSecondsProvider = { 1760000050L })
    val repo = LocalEcosystemRepository(database = db, cryptoVault = vault, qrFriendsCrypto = crypto, referralGateway = gateway, moshi = moshi)

    try {
      runBlocking {
        val reg = repo.registerAccount("rot.user", "Rot", "SenhaForte#123", "0202", null) as AuthActionOutcome.Success
        val acctId = reg.accountId
        val oldAlias = db.accountDao().getById(acctId)!!.remoteKeyAlias!!
        val oldPub = db.accountDao().getById(acctId)!!.remotePublicKeyBase64!!

        val rotRes = repo.rotateRemoteKey()
        assertTrue(rotRes is RemoteSyncTriggerOutcome.Synced)

        val updatedAcct = db.accountDao().getById(acctId)!!
        assertNotEquals(oldAlias, updatedAcct.remoteKeyAlias)
        assertNotEquals(oldPub, updatedAcct.remotePublicKeyBase64)
        assertFalse(crypto.hasKey(oldAlias))
        assertTrue(crypto.hasKey(updatedAcct.remoteKeyAlias!!))

        // Novo alias autentica no /v1/auth/verify
        val verifyNew = gateway.verifyAuth("0202", updatedAcct.remoteKeyAlias!!)
        assertTrue(verifyNew is RemoteAuthVerifyOutcome.Verified)
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun `19_non_destructive_room_migration_v2_to_v3_preserves_existing_accounts_wallets_receipts_and_ledger`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_migration_v2_to_v3.db"
    context.deleteDatabase(dbName)
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    val sqliteHelperConfig = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
      .name(dbName)
      .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
          QrCashDatabase.MIGRATION_1_2.migrate(db)
          db.execSQL(
            """
            INSERT INTO local_accounts (
              accountId, username, displayName, handle, referralId, referredByReferralId,
              referralQualified, passwordSaltBase64, passwordHashBase64, passwordIterations,
              memberSinceLabel, dailyStreakDays, lastCheckInDayKey, receiptsValidatedCount,
              activeThemeId, activeFrameName, activeEmblemName, activeEffectName,
              advancedAnalyticsUnlocked, createdAtEpochMs
            ) VALUES (
              'acct-v2', 'legado', 'Usuario Legado', '@legado', '00055', NULL,
              0, 'salt', 'hash', 10000,
              'Local', 2, '2026-12-10', 3,
              'str-0', 'Frame', 'Emblem', 'Effect',
              0, 1760000000
            )
            """.trimIndent(),
          )
          db.execSQL("INSERT INTO local_wallets VALUES ('acct-v2', 250000, 7000000, 1200, 0, '1.0.0', 'digest', 1760000000)")
          db.execSQL("INSERT INTO local_receipts VALUES ('rcp-1', 'acct-v2', 'k', 'kh', 'Mercado', 'Supermercado', 'SP', 10000, 'Agora', 200, 'VALIDATED', NULL, 1760000000)")
          db.execSQL("INSERT INTO local_ledger VALUES ('ldg-1', 'acct-v2', 'k1', 'Nota', 'Sub', 'QR_COIN', 'CREDIT', 200, 250000, 'Agora', '1.0.0', 1760000000)")
        }

        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      })
      .build()
    androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(sqliteHelperConfig).use { helper ->
      helper.writableDatabase.version
    }

    val migrated = Room.databaseBuilder(context, QrCashDatabase::class.java, dbName)
      .addMigrations(QrCashDatabase.MIGRATION_1_2, QrCashDatabase.MIGRATION_2_3)
      .allowMainThreadQueries()
      .build()

    try {
      runBlocking {
        val acct = migrated.accountDao().getById("acct-v2")
        val wal = migrated.walletDao().getWallet("acct-v2")
        assertNotNull(acct)
        assertNotNull(wal)
        assertEquals("00055", acct!!.referralId)
        assertEquals(RemoteRegistrationStatus.NOT_REGISTERED.name, acct.remoteRegistrationStatus)
        assertEquals(250_000L, wal!!.qrCoinBalance)
        assertEquals(7_000_000L, wal.usdUnitMicros)
        assertEquals(1_200L, wal.qrXpBalance)
        assertEquals(1, migrated.receiptDao().listByAccount("acct-v2").size)
        assertEquals(1, migrated.ledgerDao().listByAccount("acct-v2").size)
        assertEquals(0, migrated.referralEventDao().listByAccount("acct-v2").size)
      }
    } finally {
      migrated.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `20_backup_export_excludes_private_keys_and_restore_flags_key_lost_without_crash`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db1 = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val db2 = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val moshi = newTestMoshi()
    val vault = LocalCryptoVault(keyProvider = InMemoryTestSecretKeyProvider(), moshi = moshi)

    val cryptoDeviceA = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val cryptoDeviceB = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider()) // Novo dispositivo sem a chave A
    val transport = MockApiTransport { req ->
      when {
        req.url.endsWith("/v1/users/check") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0333","valid_format":true,"available":true,"registered":false,"reason":"AVAILABLE","server_time":1760000000}}""")
        req.url.endsWith("/v1/users/register") -> HttpResponseData(201, """{"ok":true,"data":{"user":{"id":"0333","created_at":"2026-12-12T00:00:00Z"},"referral":null,"server_time":1760000000}}""")
        req.url.endsWith("/v1/referrals/sync") -> HttpResponseData(200, """{"ok":true,"data":{"id":"0333","events":[],"count":0,"total_matching":0,"cursor":null,"has_more":false,"server_time":1760000001}}""")
        else -> HttpResponseData(404, "{}")
      }
    }
    val repoA = LocalEcosystemRepository(
      database = db1,
      cryptoVault = vault,
      qrFriendsCrypto = cryptoDeviceA,
      referralGateway = QrFriendsApiGateway(cryptoDeviceA, transport, moshi, nowEpochSecondsProvider = { 1760000000L }),
      moshi = moshi,
    )
    val repoB = LocalEcosystemRepository(
      database = db2,
      cryptoVault = vault,
      qrFriendsCrypto = cryptoDeviceB,
      referralGateway = QrFriendsApiGateway(cryptoDeviceB, transport, moshi, nowEpochSecondsProvider = { 1760000000L }),
      moshi = moshi,
    )

    try {
      runBlocking {
        val reg = repoA.registerAccount("backup.user", "Backup", "SenhaForte#123", "0333", null) as AuthActionOutcome.Success
        repoA.submitFiscalScan(validNfceKey("4040"), purchaseCentsOverride = 50_000L)
        val exp = repoA.exportEncryptedBackup("BackupPass#999") as com.example.data.local.BackupOperationOutcome.ExportReady

        // Nenhuma menção a chave privada ECDSA ou alias privado em claro
        assertFalse(exp.encryptedEnvelopeJson.contains("PRIVATE KEY"))

        val imp = repoB.importEncryptedBackup(exp.encryptedEnvelopeJson, "BackupPass#999")
        assertTrue(imp is com.example.data.local.BackupOperationOutcome.Imported)
        val restoredAcct = db2.accountDao().getById(reg.accountId)!!
        assertEquals("0333", restoredAcct.referralId)
        assertEquals(RemoteRegistrationStatus.KEY_LOST.name, restoredAcct.remoteRegistrationStatus)
        assertNull(restoredAcct.remoteKeyAlias)
        assertTrue(db2.walletDao().getWallet(reg.accountId)!!.qrCoinBalance > 0L)
      }
    } finally {
      db1.close()
      db2.close()
    }
  }

  @Test
  fun `21a_compose_ui_shows_auth_id_check_and_referrer_status_honestly`() {
    var checkedId: String? = null

    composeRule.setContent {
      QrCashTheme {
        AuthGateScreen(
          authSession = LocalAuthSession(),
          hasRegisteredAccount = false,
          biometricAvailability = BiometricAvailability.UNSUPPORTED_PLATFORM,
          reducedMotion = true,
          isBusy = false,
          idCheckState = IdCheckUiState.Available("0042", "ID 0042 disponível no QR Friends (não reserva até concluir o cadastro)."),
          referrerCheckState = ReferrerCheckUiState.Valid("0001"),
          onLogin = { _, _ -> },
          onRegister = { _, _, _, _, _ -> },
          onUnlockWithPassword = {},
          onBiometricSucceeded = {},
          onSignOut = {},
          onRequestSuggestedReferralId = {},
          onCheckIdAvailability = { checkedId = it },
          onValidateReferrerId = { _, _ -> },
          onRestoreBackup = { _, _ -> },
          onNavigateLegalOrSupport = {},
          onShowFeedback = {},
        )
      }
    }

    composeRule.onNodeWithTag("auth_referral_id_input").performScrollTo().performTextInput("0042")
    composeRule.onNodeWithTag("auth_check_id_btn").performScrollTo().performClick()
    assertEquals("0042", checkedId)
    composeRule.onNodeWithTag("auth_id_check_status").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("Indicador #0001 válido no QR Friends.").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `21b_compose_ui_shows_friends_sync_and_key_rotation_actions_honestly`() {
    var synced = false

    composeRule.setContent {
      QrCashTheme {
        FriendsScreen(
          ecosystem = LocalEcosystemState(
            isAuthenticated = true,
            remoteRegistrationStatus = RemoteRegistrationStatus.REGISTERED,
            hasLocalEcdsaKey = true,
          ),
          onShowFeedback = {},
          onBack = {},
          contentPadding = PaddingValues(0.dp),
          onSyncNow = { synced = true },
        )
      }
    }

    composeRule.onNodeWithTag("friends_list").performScrollToNode(hasTestTag("friends_remote_status"))
    composeRule.onNodeWithTag("friends_remote_status").assertIsDisplayed()
    composeRule.onNodeWithTag("friends_list").performScrollToNode(hasTestTag("friends_sync_now_btn"))
    composeRule.onNodeWithTag("friends_sync_now_btn").performClick()
    assertTrue(synced)
    composeRule.onNodeWithTag("friends_rotate_key_btn").assertIsDisplayed()
  }

  @Test
  fun `22_security_hygiene_scan_confirms_zero_hardcoded_secrets_or_github_pats_in_app_source`() {
    val srcDir = listOf(
      File("src/main"),
      File("app/src/main"),
    ).firstOrNull { it.exists() && it.isDirectory }
    assertNotNull("Diretório src/main não encontrado a partir de ${File(".").absolutePath}", srcDir)

    val forbiddenTokens = listOf(
      "GITHUB_TOKEN",
      "SELFTEST_KEY",
      "ghp_",
      "github_pat_",
      "PendingApprovalReferralGateway",
      "APP_KEY",
    )

    val sourceFiles = srcDir!!.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
    assertTrue(sourceFiles.isNotEmpty())
    sourceFiles.forEach { file ->
      val content = file.readText(StandardCharsets.UTF_8)
      forbiddenTokens.forEach { token ->
        assertFalse("Token proibido '$token' encontrado em ${file.path}", content.contains(token))
      }
    }
  }

  @Test
  @Config(sdk = [24])
  fun `20b_api_24_compatibility_for_crypto_connectivity_and_gateway_serialization`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val observer = com.example.data.remote.ConnectivityObserver(context)
    observer.startObserving {}
    observer.stopObserving()

    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val alias = crypto.defaultAlias("api24-user")
    val pub = crypto.ensureKeyPairAndGetSec1Base64Url(alias)
    assertEquals(87, pub.length)
    val signed = crypto.signRequest(alias, "POST", "/v1/auth/verify", "{}".toByteArray(StandardCharsets.UTF_8), 1760000000L)
    assertTrue(crypto.verifyCanonicalWithP1363(pub, signed.canonicalString, signed.signatureBase64Url))
  }
}
