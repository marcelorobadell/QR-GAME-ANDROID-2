package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.remote.*
import com.example.data.security.*
import com.example.domain.fiscal.NfeQrParser
import com.example.domain.referrals.RemoteAuthVerifyOutcome
import com.example.domain.referrals.RemoteKeyRotateOutcome
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.SecretKey
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {
  private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
  private fun vault() = LocalCryptoVault(InMemoryTestSecretKeyProvider(), moshi)

  @Test fun hmacFailureNeverFallsBackOrDeletesKey() {
    var deleted = false
    val provider = object : SecretKeyProvider {
      override fun getOrCreateAesKey(alias: String): SecretKey = error("Unavailable")
      override fun getOrCreateHmacKey(alias: String): SecretKey = error("Unavailable")
      override fun deleteKey(alias: String) { deleted = true }
    }
    val v = LocalCryptoVault(provider, moshi)
    assertTrue(runCatching { v.computeWalletIntegrityDigest("acct", 1, 0, 0, 0, "v1") }.isFailure)
    assertFalse(v.verifyWalletIntegrityDigest("hmac:test", "acct", 1, 0, 0, 0, "v1"))
    assertFalse(v.verifyWalletIntegrityDigest("sha:test", "acct", 1, 0, 0, 0, "v1"))
    assertFalse(deleted)
  }

  @Test fun invalidBackupKdfAndOversizedInputRejected() {
    val v = vault()
    val adapter = moshi.adapter(EncryptedBackupEnvelope::class.java)
    val encoded = v.encryptBackupJson("test", "SecureBackup#123")
    val envelope = requireNotNull(adapter.fromJson(encoded))
    assertEquals(600_000, envelope.kdfIterations)
    for (n in listOf(1, Int.MAX_VALUE)) {
      assertTrue(v.decryptBackupJson(adapter.toJson(envelope.copy(kdfIterations = n)), "SecureBackup#123") is BackupDecryptResult.Failure)
    }
    assertTrue(v.decryptBackupJson(adapter.toJson(envelope.copy(kdfAlgorithm = "invalid")), "SecureBackup#123") is BackupDecryptResult.Failure)
    assertTrue(runCatching {
      LocalCryptoVault.readBoundedBackup(ByteArrayInputStream(ByteArray(LocalCryptoVault.MAX_BACKUP_ENVELOPE_BYTES + 1)))
    }.isFailure)
  }

  @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
  @Test fun legacyPasswordKdfStillVerifies() {
    val salt = ByteArray(16) { it.toByte() }
    val spec = javax.crypto.spec.PBEKeySpec("LegacyPassword#123".toCharArray(), salt, 120_000, 256)
    val hash = try { javax.crypto.SecretKeyFactory.getInstance(LocalCryptoVault.PBKDF2_ALGORITHM).generateSecret(spec).encoded }
      finally { spec.clearPassword() }
    val base64 = kotlin.io.encoding.Base64.Default
    assertTrue(vault().verifyPassword("LegacyPassword#123", base64.encode(salt), base64.encode(hash), 120_000))
    assertFalse(vault().verifyPassword("IncorrectPassword", base64.encode(salt), base64.encode(hash), 120_000))
  }

  @Test fun remoteAuthenticationRequiresExplicitBooleanAndMatchingId() = runBlocking {
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    val alias = crypto.defaultAlias("acct")
    val pub = crypto.ensureKeyPairAndGetSec1Base64Url(alias)
    var reply = """{"ok":true}"""
    val transport = object : HttpTransport {
      override fun execute(request: HttpRequestSpec) = HttpResponseData(200, reply)
    }
    val gateway = QrFriendsApiGateway(crypto, transport, moshi)
    for (body in listOf("""{"ok":true}""", """{"ok":true,"data":{"id":"0123"}}""",
      """{"ok":true,"data":{"authenticated":false,"id":"0123"}}""",
      """{"ok":true,"data":{"authenticated":true,"id":"9999"}}""",
      """{"ok":true,"data":{"authenticated":"true","id":"0123"}}""")) {
      reply = body
      assertFalse(gateway.verifyAuth("0123", alias) is RemoteAuthVerifyOutcome.Verified)
    }
    reply = """{"ok":true,"data":{"authenticated":true,"id":"0123"}}"""
    assertTrue(gateway.verifyAuth("0123", alias) is RemoteAuthVerifyOutcome.Verified)
    reply = """{"ok":true,"data":{"rotated":true,"id":"9999"}}"""
    assertFalse(gateway.rotateKey("0123", alias, pub, "test-rotate") is RemoteKeyRotateOutcome.Rotated)
  }

  @Test fun backupRejectsUnbalancedLedgerAndCrossAccountCollisionWithoutOverwrite() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val v = vault()
    val repo = LocalEcosystemRepository(db, v, moshi = moshi, requireConfirmedRegistration = false, fiscalReviewer = { _, _, _, _, cents -> com.example.domain.referrals.FiscalReview.Approved(cents) })
    val password = "SecureBackup#123"
    val adapter = moshi.adapter(LocalBackupSnapshot::class.java)
    fun fiscalKey(suffix: String): String {
      val prefix = "352612112223330001816500100000${suffix}10000$suffix"
      return prefix + NfeQrParser.computeModulo11Dv(prefix)
    }
    try {
      val a = repo.registerAccount("test.a", "Alpha", "SecurePass#123", "0123") as AuthActionOutcome.Success
      assertTrue(repo.submitFiscalScan(fiscalKey("5151")) is FiscalScanOutcome.Invalid)
      assertTrue(db.receiptDao().listByAccount(a.accountId).isEmpty())
      repo.submitFiscalScan(fiscalKey("5151"), purchaseCentsOverride = 50_000L)
      val aReceipts = db.receiptDao().listByAccount(a.accountId)
      assertEquals(1, aReceipts.size)
      assertTrue(aReceipts.single().accessKey.startsWith("enc-v1:"))
      val b = repo.registerAccount("test.b", "Beta", "SecurePass#123", "0124") as AuthActionOutcome.Success
      repo.submitFiscalScan(fiscalKey("5252"), purchaseCentsOverride = 50_000L)
      val original = repo.exportEncryptedBackup(password) as BackupOperationOutcome.ExportReady
      val decoded = v.decryptBackupJson(original.encryptedEnvelopeJson, password) as BackupDecryptResult.Success
      val snapshot = requireNotNull(adapter.fromJson(decoded.plaintextJson))
      assertTrue(snapshot.hasConsistentEconomy())
      val badBalance = snapshot.copy(wallet = snapshot.wallet.copy(qrCoinBalance = snapshot.wallet.qrCoinBalance + 1))
      val badEnvelope = v.encryptBackupJson(adapter.toJson(badBalance), password)
      assertTrue(repo.importEncryptedBackup(badEnvelope, password) is BackupOperationOutcome.Failure)
      val collision = snapshot.copy(receipts = snapshot.receipts.map { it.copy(id = aReceipts.single().id) })
      assertTrue(collision.hasConsistentEconomy())
      assertTrue(repo.importEncryptedBackup(v.encryptBackupJson(adapter.toJson(collision), password), password) is BackupOperationOutcome.Failure)
      assertEquals(aReceipts, db.receiptDao().listByAccount(a.accountId))
      assertEquals(snapshot.wallet.qrCoinBalance, db.walletDao().getWallet(b.accountId)!!.qrCoinBalance)
      assertTrue(repo.importEncryptedBackup(original.encryptedEnvelopeJson, password) is BackupOperationOutcome.Imported)
    } finally { db.close() }
  }

  @Test fun localAccountDeletionRemovesOwnedRecordsAndKeysWithoutTouchingOtherAccount() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, QrCashDatabase::class.java).allowMainThreadQueries().build()
    val crypto = QrFriendsCrypto(InMemoryTestEcdsaKeyProvider())
    // The repository's default transport is disconnected: no request to production.
    val repo = LocalEcosystemRepository(db, vault(), qrFriendsCrypto = crypto, moshi = moshi, requireConfirmedRegistration = false)
    try {
      val a = repo.registerAccount("delete.a", "Alpha", "SecurePass#123", "0181") as AuthActionOutcome.Success
      val b = repo.registerAccount("keep.b", "Beta", "SecurePass#123", "0182") as AuthActionOutcome.Success
      val keepAccount = requireNotNull(db.accountDao().getById(b.accountId))
      val keepWallet = db.walletDao().getWallet(b.accountId)
      val keepNotifications = db.notificationDao().listByAccount(b.accountId)
      val deleteAccount = requireNotNull(db.accountDao().getById(a.accountId))
      val alias = requireNotNull(deleteAccount.remoteKeyAlias)
      val pendingAlias = crypto.defaultAlias(a.accountId) + "_rot_123"
      crypto.ensureKeyPairAndGetSec1Base64Url(pendingAlias)
      db.accountDao().update(deleteAccount.copy(pendingRotationKeyAlias = pendingAlias))
      repo.setActiveAccountId(a.accountId)
      assertTrue(crypto.hasKey(alias))
      assertTrue(crypto.hasKey(pendingAlias))
      assertTrue(db.missionDao().listByAccount(a.accountId).isNotEmpty())
      assertTrue(db.notificationDao().listByAccount(a.accountId).isNotEmpty())
      assertTrue(repo.deleteActiveAccountLocally())
      assertNull(db.accountDao().getById(a.accountId))
      assertNull(db.walletDao().getWallet(a.accountId))
      assertTrue(db.receiptDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.ledgerDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.conversionDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.missionDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.achievementDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.storeInventoryDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.adRewardDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.referralDao().listByOwner(a.accountId).isEmpty())
      assertTrue(db.referralEventDao().listByAccount(a.accountId).isEmpty())
      assertTrue(db.notificationDao().listByAccount(a.accountId).isEmpty())
      assertFalse(crypto.hasKey(alias))
      assertFalse(crypto.hasKey(pendingAlias))
      assertFalse(repo.deleteActiveAccountLocally())
      assertEquals(keepAccount, db.accountDao().getById(b.accountId))
      assertEquals(keepWallet, db.walletDao().getWallet(b.accountId))
      assertEquals(keepNotifications, db.notificationDao().listByAccount(b.accountId))
      assertTrue(crypto.hasKey(requireNotNull(keepAccount.remoteKeyAlias)))
      assertEquals(1, db.accountDao().countAccounts())
    } finally { db.close() }
  }

}
