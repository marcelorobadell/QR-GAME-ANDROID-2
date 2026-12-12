package com.example

import com.example.data.local.BackupAccountDto
import com.example.data.local.BackupWalletDto
import com.example.data.local.LocalBackupSnapshot
import com.example.data.local.QrCashDatabase
import com.example.data.preferences.LocalAuthSession
import com.example.data.security.BackupDecryptResult
import com.example.data.security.InMemoryTestSecretKeyProvider
import com.example.data.security.LocalCryptoVault
import com.example.domain.config.EconomyRulesConfig
import com.example.domain.referrals.ReferralIdValidationResult
import com.example.domain.referrals.ReferralIdValidator
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFirstArchitectureTest {

  private fun newTestVault(): Pair<LocalCryptoVault, Moshi> {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val vault = LocalCryptoVault(
      keyProvider = InMemoryTestSecretKeyProvider(),
      moshi = moshi,
    )
    return vault to moshi
  }

  @Test
  fun `pbkdf2 hashing generates unique random salts and verifies passwords securely`() {
    val (vault, _) = newTestVault()
    val hashA = vault.hashPassword("SenhaForte#2026")
    val hashB = vault.hashPassword("SenhaForte#2026")

    assertNotEquals(hashA.saltBase64, hashB.saltBase64)
    assertNotEquals(hashA.hashBase64, hashB.hashBase64)
    assertEquals("PBKDF2WithHmacSHA256", hashA.algorithm)
    assertEquals(120_000, hashA.iterations)

    assertTrue(vault.verifyPassword("SenhaForte#2026", hashA.saltBase64, hashA.hashBase64, hashA.iterations))
    assertFalse(vault.verifyPassword("SenhaErrada#2026", hashA.saltBase64, hashA.hashBase64, hashA.iterations))
  }

  @Test
  fun `wallet hmac-sha256 digest verifies valid balances and detects any tampering`() {
    val (vault, _) = newTestVault()
    val digest = vault.computeWalletIntegrityDigest(
      accountId = "acct-local-1",
      qrCoinBalance = 250_000L,
      usdUnitMicros = 5_000_000L,
      qrXpBalance = 1_450L,
      pendingQrCoin = 0L,
      ruleVersion = EconomyRulesConfig.RULE_VERSION,
    )

    assertTrue(
      vault.verifyWalletIntegrityDigest(
        digest = digest,
        accountId = "acct-local-1",
        qrCoinBalance = 250_000L,
        usdUnitMicros = 5_000_000L,
        qrXpBalance = 1_450L,
        pendingQrCoin = 0L,
        ruleVersion = EconomyRulesConfig.RULE_VERSION,
      ),
    )

    // Tampered USD-D balance must fail HMAC check immediately
    assertFalse(
      vault.verifyWalletIntegrityDigest(
        digest = digest,
        accountId = "acct-local-1",
        qrCoinBalance = 250_000L,
        usdUnitMicros = 500_000_000L,
        qrXpBalance = 1_450L,
        pendingQrCoin = 0L,
        ruleVersion = EconomyRulesConfig.RULE_VERSION,
      ),
    )
  }

  @Test
  fun `keystore aes-gcm encrypts and decrypts sensitive local payload`() {
    val (vault, _) = newTestVault()
    val sensitive = "35261211222333000181650010000012341000012340"
    val encrypted = vault.encryptWithKeystore(sensitive)
    assertNotEquals(sensitive, encrypted)
    assertEquals(sensitive, vault.decryptWithKeystore(encrypted))
  }

  @Test
  fun `encrypted backup export and restore roundtrip preserves account, balances, and leading-zero referral ID`() {
    val (vault, moshi) = newTestVault()
    val snapshot = LocalBackupSnapshot(
      exportedAtEpochMs = 1_765_500_000_000L,
      account = BackupAccountDto(
        accountId = "acct-123",
        username = "rafael.local",
        displayName = "Rafael Mendes",
        handle = "@rafael.local",
        referralId = "00042",
        referredByReferralId = "0099",
        referralQualified = true,
        passwordSaltBase64 = "c2FsdA==",
        passwordHashBase64 = "aGFzaA==",
        passwordIterations = 120_000,
        memberSinceLabel = "Dezembro 2026",
        dailyStreakDays = 3,
        lastCheckInDayKey = "2026-12-11",
        receiptsValidatedCount = 2,
        activeThemeId = "str-1",
        activeFrameName = "Moldura Inicial Bronze",
        activeEmblemName = null,
        activeEffectName = null,
        advancedAnalyticsUnlocked = false,
        createdAtEpochMs = 1_765_400_000_000L,
      ),
      wallet = BackupWalletDto(
        qrCoinBalance = 180_000L,
        usdUnitMicros = 7_500_000L,
        qrXpBalance = 980L,
        pendingQrCoin = 0L,
        ruleVersion = EconomyRulesConfig.RULE_VERSION,
        updatedAtEpochMs = 1_765_500_000_000L,
      ),
      receipts = emptyList(),
      ledger = emptyList(),
      conversions = emptyList(),
      missions = emptyList(),
      achievements = emptyList(),
      storeInventory = emptyList(),
      adRewards = emptyList(),
      referrals = emptyList(),
    )

    val snapshotAdapter = moshi.adapter(LocalBackupSnapshot::class.java)
    val rawJson = snapshotAdapter.toJson(snapshot)
    val envelopeJson = vault.encryptBackupJson(rawJson, "BackupSenha#99")

    // Wrong password must fail cleanly
    val wrongPass = vault.decryptBackupJson(envelopeJson, "SenhaErrada#00")
    assertTrue(wrongPass is BackupDecryptResult.Failure)

    // Corrupted envelope must fail cleanly
    val corrupted = vault.decryptBackupJson(envelopeJson.replace("a", "b"), "BackupSenha#99")
    assertTrue(corrupted is BackupDecryptResult.Failure)

    // Correct password must restore identically with leading-zero referral ID
    val success = vault.decryptBackupJson(envelopeJson, "BackupSenha#99")
    assertTrue(success is BackupDecryptResult.Success)
    val decoded = snapshotAdapter.fromJson((success as BackupDecryptResult.Success).plaintextJson)
    assertEquals(snapshot, decoded)
    assertEquals("00042", decoded?.account?.referralId)
    assertEquals("0099", decoded?.account?.referredByReferralId)
    assertEquals(7_500_000L, decoded?.wallet?.usdUnitMicros)
  }

  @Test
  fun `session auth model enforces active unlock check and lockout countdown`() {
    val lockedNoAccount = LocalAuthSession(activeAccountId = null, isSessionUnlocked = true)
    assertFalse(lockedNoAccount.isReadyAndUnlocked)

    val lockedInactive = LocalAuthSession(activeAccountId = "acct-1", isSessionUnlocked = false)
    assertFalse(lockedInactive.isReadyAndUnlocked)

    val unlocked = LocalAuthSession(activeAccountId = "acct-1", isSessionUnlocked = true)
    assertTrue(unlocked.isReadyAndUnlocked)

    val lockedOut = LocalAuthSession(
      activeAccountId = "acct-1",
      isSessionUnlocked = false,
      failedAttempts = EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS,
      lockoutUntilEpochMs = 100_000L,
    )
    assertEquals(30L, lockedOut.remainingLockoutSeconds(nowMs = 70_000L))
    assertEquals(0L, lockedOut.remainingLockoutSeconds(nowMs = 100_001L))
  }

  @Test
  fun `referral validator rejects blank, letters, and out-of-range lengths`() {
    assertTrue(ReferralIdValidator.validate("") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("999") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("123456789") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("1234A") is ReferralIdValidationResult.Invalid)
    assertTrue(ReferralIdValidator.validate("0000") is ReferralIdValidationResult.Valid)
    assertTrue(ReferralIdValidator.validate("99999999") is ReferralIdValidationResult.Valid)
  }

  @Test
  fun `room migration 1 to 2 exists cleanly with correct version jump`() {
    assertEquals(1, QrCashDatabase.MIGRATION_1_2.startVersion)
    assertEquals(2, QrCashDatabase.MIGRATION_1_2.endVersion)
  }
}
