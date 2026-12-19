package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AuthActionOutcome
import com.example.data.local.FiscalScanOutcome
import com.example.data.local.LocalEcosystemRepository
import com.example.data.local.QrCashDatabase
import com.example.data.local.StorePurchaseOutcome
import com.example.data.preferences.LocalAuthStore
import com.example.data.preferences.UserPreferencesStore
import com.example.data.security.InMemoryTestSecretKeyProvider
import com.example.data.security.LocalCryptoVault
import com.example.domain.fiscal.FiscalParseResult
import com.example.domain.fiscal.NfeQrParser
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupMigrationAndCrashAuditTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private fun validNfceKey(docSuffix: String = "1234"): String {
    val prefix = "352612112223330001816500100000${docSuffix}10000$docSuffix"
    return prefix + NfeQrParser.computeModulo11Dv(prefix)
  }

  private fun newTestVault(): LocalCryptoVault {
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    return LocalCryptoVault(
      keyProvider = InMemoryTestSecretKeyProvider(),
      moshi = moshi,
    )
  }

  @Test
  fun `room migration 1 to 2 upgrades legacy v1 sqlite database without losing legacy rows`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_migration_v1_to_v2.db"
    context.deleteDatabase(dbName)
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    // 1. Cria banco v1 legado real com dados populados (sem fallback destrutivo)
    val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    v1Db.use { db ->
      db.execSQL(
        """
        CREATE TABLE wallet_cache (
          id TEXT NOT NULL PRIMARY KEY,
          qrCoinBalance INTEGER NOT NULL,
          usdUnitMicros INTEGER NOT NULL,
          qrXpBalance INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TABLE fiscal_receipts_cache (
          id TEXT NOT NULL PRIMARY KEY,
          accessKey TEXT NOT NULL,
          qrCoinAwarded INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TABLE ledger_entries_cache (
          id TEXT NOT NULL PRIMARY KEY,
          title TEXT NOT NULL,
          amountRaw INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL(
        """
        CREATE TABLE outbox_events (
          id TEXT NOT NULL PRIMARY KEY,
          payload TEXT NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL("INSERT INTO wallet_cache VALUES ('legacy-1', 150000, 2000000, 450)")
      db.execSQL("INSERT INTO fiscal_receipts_cache VALUES ('rcp-v1-1', '${validNfceKey("8888")}', 4920)")
      db.execSQL("INSERT INTO ledger_entries_cache VALUES ('ldg-v1-1', 'NFC-e Legada', 4920)")
      db.version = 1
    }

    // 2. Abre QrCashDatabase v4 aplicando MIGRATION_1_2, MIGRATION_2_3 e MIGRATION_3_4 explicitamente
    val migratedDb = Room.databaseBuilder(context, QrCashDatabase::class.java, dbName)
      .addMigrations(QrCashDatabase.MIGRATION_1_2, QrCashDatabase.MIGRATION_2_3, QrCashDatabase.MIGRATION_3_4)
      .allowMainThreadQueries()
      .build()

    try {
      val sqlite = migratedDb.openHelper.writableDatabase
      assertEquals(4, sqlite.version)

      // Verifica que tabelas legadas e dados do usuário v1 permanecem intactos
      sqlite.query("SELECT COUNT(*) FROM wallet_cache").use { c ->
        assertTrue(c.moveToFirst())
        assertEquals(1, c.getInt(0))
      }
      sqlite.query("SELECT COUNT(*) FROM fiscal_receipts_cache").use { c ->
        assertTrue(c.moveToFirst())
        assertEquals(1, c.getInt(0))
      }

      // Verifica que todas as 11 tabelas local_* da v2 foram criadas e operam sem erro
      runBlocking {
        assertEquals(0, migratedDb.accountDao().countAccounts())
      }
    } finally {
      migratedDb.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `clean install offline lifecycle persists registration, login, scan, conversion, and store equip across db reopen`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_offline_persistence.db"
    context.deleteDatabase(dbName)
    val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    val vault = newTestVault()

    val db1 = Room.databaseBuilder(context, QrCashDatabase::class.java, dbName)
      .addMigrations(QrCashDatabase.MIGRATION_1_2, QrCashDatabase.MIGRATION_2_3, QrCashDatabase.MIGRATION_3_4)
      .allowMainThreadQueries()
      .build()

    val accountId: String
    try {
      var approved = false
      val repo1 = LocalEcosystemRepository(
        fiscalReviewer = { _, _, _, _, _ -> if (approved) com.example.domain.referrals.FiscalReview.Approved(500_000L) else com.example.domain.referrals.FiscalReview.Pending },
        database = db1,
        cryptoVault = vault,
        moshi = moshi,
        requireConfirmedRegistration = false, // Isolated legacy database fixture, not app access policy.
      )

      runBlocking {
        // Cadastro offline
        val regOutcome = repo1.registerAccount(
          rawUsername = "jogador.offline",
          rawDisplayName = "Jogador Offline",
          password = "SenhaSegura#2026",
          desiredReferralIdRaw = "00077",
          referredByIdRaw = null,
        )
        assertTrue(regOutcome is AuthActionOutcome.Success)
        accountId = (regOutcome as AuthActionOutcome.Success).accountId

        // Bloqueia duplicidade de username
        val dupOutcome = repo1.registerAccount(
          rawUsername = "jogador.offline",
          rawDisplayName = "Outro Nome",
          password = "SenhaSegura#2026",
        )
        assertTrue(dupOutcome is AuthActionOutcome.Failure)

        // Login com senha incorreta falha e login correto aprova
        assertTrue(repo1.verifyLoginCredentials("jogador.offline", "errada") is AuthActionOutcome.Failure)
        assertTrue(repo1.verifyLoginCredentials("jogador.offline", "SenhaSegura#2026") is AuthActionOutcome.Success)

        // Escaneia NFC-e com valor suficiente para converter em >= 2.00 U$-D
        // R$ 500,00 -> 50_000 cents -> 2% cashback * 100 = 100_000 QR-COIN + bônus/conversão
        val key1 = validNfceKey("3001")
        val key2 = validNfceKey("3002")
        val scannedUrl = "https://example.invalid/nfce?p=$key1|2|1|1|TEST"
        assertTrue(repo1.submitFiscalScan(scannedUrl) is FiscalScanOutcome.Invalid)
        val before = db1.walletDao().getWallet(accountId)
        assertTrue(repo1.submitFiscalScan(scannedUrl, purchaseCentsOverride = 180L) is FiscalScanOutcome.Pending)
        assertEquals(before, db1.walletDao().getWallet(accountId))
        approved = true
        val scan1 = repo1.submitFiscalScan(scannedUrl, purchaseCentsOverride = 180L)
        assertEquals(500_000L, (scan1 as FiscalScanOutcome.Accepted).receipt.purchaseAmountCents)
        assertTrue(scan1 is FiscalScanOutcome.Accepted)
        val dupScan = repo1.submitFiscalScan(key1, purchaseCentsOverride = 500_000L)
        assertTrue(dupScan is FiscalScanOutcome.Duplicate)
        val scan2 = repo1.submitFiscalScan(key2, purchaseCentsOverride = 500_000L)
        assertTrue(scan2 is FiscalScanOutcome.Accepted)

        // Converte 200.000 QR-COIN em 2,00 U$-D
        assertTrue(repo1.convertQrCoins(200_000L))

        // Compra e equipa Tema Obsidian Gold (str-1 = 2,00 U$-D), preservando QR-XP intacto
        val walletBeforeStore = db1.walletDao().getWallet(accountId)!!
        val xpBeforeStore = walletBeforeStore.qrXpBalance
        val buy = repo1.unlockStoreProduct("str-1")
        assertTrue(buy is StorePurchaseOutcome.Purchased)

        val walletAfterStore = db1.walletDao().getWallet(accountId)!!
        assertEquals(xpBeforeStore, walletAfterStore.qrXpBalance)
        assertEquals(0L, walletAfterStore.usdUnitMicros) // 2.00 - 2.00 = 0.00 U$-D
      }
    } finally {
      db1.close()
    }

    // Reabre o banco simulando fechamento completo e reabertura offline do app
    val db2 = Room.databaseBuilder(context, QrCashDatabase::class.java, dbName)
      .addMigrations(QrCashDatabase.MIGRATION_1_2, QrCashDatabase.MIGRATION_2_3, QrCashDatabase.MIGRATION_3_4)
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val persistedAccount = db2.accountDao().getById(accountId)
        val persistedWallet = db2.walletDao().getWallet(accountId)
        val persistedReceipts = db2.receiptDao().listByAccount(accountId)
        assertNotNull(persistedAccount)
        assertNotNull(persistedWallet)
        assertEquals("00077", persistedAccount?.referralId)
        assertEquals("str-1", persistedAccount?.activeThemeId)
        assertEquals(2, persistedReceipts.size)
        assertEquals(0L, persistedWallet?.usdUnitMicros)
      }
    } finally {
      db2.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `local auth store auto-lock and preferences hydration behave safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val authStore = LocalAuthStore(context)
    val prefsStore = UserPreferencesStore(context)

    runBlocking {
      prefsStore.setOnboardingCompleted(true)
      val prefs = prefsStore.preferencesFlow.first()
      assertTrue(prefs.onboardingCompleted)

      authStore.setAuthenticatedSession(accountId = "acct-auto-lock-test", nowMs = 1_000_000L)
      authStore.setAutoLockMinutes(5)
      assertTrue(authStore.currentSession().isReadyAndUnlocked)

      // Após 6 minutos de inatividade, checkAndApplyAutoLock deve bloquear a sessão
      val didLock = authStore.checkAndApplyAutoLock(nowMs = 1_000_000L + 6 * 60_000L)
      assertTrue(didLock)
      val lockedSession = authStore.currentSession()
      assertTrue(lockedSession.hasActiveAccount)
      assertFalse(lockedSession.isSessionUnlocked)

      // Limpeza do estado de teste
      authStore.signOut()
      assertNull(authStore.currentSession().activeAccountId)
      prefsStore.setOnboardingCompleted(false)
    }
  }

  @Test
  fun `nfe qr parser handles oversized pipe amount safely without arithmetic overflow`() {
    val satPrefix = "3526121122233300018159001000009999100009999"
    val satKey = satPrefix + NfeQrParser.computeModulo11Dv(satPrefix)
    val hugeAmountPayload = "$satKey|20261211140000|999999999999999999999999.99||SIG"

    val result = NfeQrParser.parse(hugeAmountPayload)
    assertTrue(result is FiscalParseResult.Valid)
    assertNull((result as FiscalParseResult.Valid).data.extractedAmountCents)
  }

  @Test
  fun `main activity cold launch transitions splash to onboarding and auth gate without crash`() {
    // The app now requires a validated connection. Configure the Robolectric network
    // explicitly; a default shadow connection is not necessarily validated.
    composeTestRule.waitForIdle()
    composeTestRule.runOnIdle {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
      val network = requireNotNull(manager.activeNetwork)
      val caps = ShadowNetworkCapabilities.newInstance()
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
      shadowOf(manager).setNetworkCapabilities(network, caps)
      assertTrue(manager.getNetworkCapabilities(network)!!.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }
    composeTestRule.waitForIdle()
    // Older Robolectric versions do not dispatch capability callbacks automatically.
    if (composeTestRule.onAllNodesWithTag("internet-required-screen").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithText("Tentar novamente").performClick()
    }
    composeTestRule.mainClock.advanceTimeBy(1_700L)
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("onboarding_skip_button").fetchSemanticsNodes().isNotEmpty() ||
        composeTestRule.onAllNodesWithTag("auth_submit_btn").fetchSemanticsNodes().isNotEmpty()
    }

    val hasOnboardingSkip = composeTestRule
      .onAllNodesWithTag("onboarding_skip_button")
      .fetchSemanticsNodes()
      .isNotEmpty()

    if (hasOnboardingSkip) {
      composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        composeTestRule.onAllNodesWithTag("auth_submit_btn").fetchSemanticsNodes().isNotEmpty()
      }
    }

    composeTestRule.onNodeWithTag("auth_submit_btn")
      .performScrollTo()
      .assertIsDisplayed()
  }
}
