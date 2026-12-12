package com.example.di

import android.content.Context
import com.example.data.demo.DemoEcosystemRepository
import com.example.data.demo.DemoEcosystemState
import com.example.data.local.DatabaseProvider
import com.example.data.local.FiscalReceiptEntity
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.OutboxActionEntity
import com.example.data.local.QrCashDatabase
import com.example.data.local.WalletCacheEntity
import com.example.data.preferences.SessionTokenStore
import com.example.data.preferences.UserPreferencesStore
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.QrCashApiService
import com.example.data.sync.OutboxSyncCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

class LocalCacheCoordinator(
  private val database: QrCashDatabase,
) {
  suspend fun syncSnapshot(state: DemoEcosystemState) = withContext(Dispatchers.IO) {
    val wallet = state.wallet
    database.walletDao().upsertWallet(
      WalletCacheEntity(
        walletId = "primary",
        qrCoinBalance = wallet.qrCoinBalance,
        usdUnitMicros = wallet.usdUnitMicros,
        qrXpBalance = wallet.qrXpBalance,
        pendingQrCoin = wallet.pendingQrCoin,
        ruleVersion = wallet.ruleVersion,
      ),
    )

    database.receiptDao().upsertAll(
      state.receipts.map { r ->
        FiscalReceiptEntity(
          id = r.id,
          accessKeyHash = sha256(r.accessKey),
          merchantName = r.merchantName,
          merchantCategory = r.merchantCategory,
          uf = r.uf,
          purchaseAmountCents = r.purchaseAmountCents,
          issuedAtLabel = r.issuedAtLabel,
          qrCoinAwarded = r.qrCoinAwarded,
          statusName = r.status.name,
          rejectionReason = r.rejectionReason,
        )
      },
    )

    database.ledgerDao().upsertAll(
      state.ledger.map { l ->
        LedgerEntryEntity(
          id = l.id,
          title = l.title,
          subtitle = l.subtitle,
          unitName = l.unit.name,
          directionName = l.direction.name,
          amountRaw = l.amountRaw,
          timestampLabel = l.timestampLabel,
          ruleVersion = l.ruleVersion,
        )
      },
    )
  }

  suspend fun hasReceiptHash(accessKeyHash: String): Boolean = withContext(Dispatchers.IO) {
    database.receiptDao().countByAccessKeyHash(accessKeyHash) > 0
  }

  suspend fun enqueueOutboxAction(actionType: String, payloadJson: String) = withContext(Dispatchers.IO) {
    database.outboxDao().enqueue(
      OutboxActionEntity(
        idempotencyKey = UUID.randomUUID().toString(),
        actionType = actionType,
        payloadJson = payloadJson,
      ),
    )
  }

  suspend fun clearLocalCaches() = withContext(Dispatchers.IO) {
    database.walletDao().clearAll()
    database.receiptDao().clearAll()
    database.ledgerDao().clearAll()
    database.outboxDao().clearAll()
  }

  private fun sha256(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
  }
}

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val preferencesStore: UserPreferencesStore by lazy {
    UserPreferencesStore(appContext)
  }

  val sessionTokenStore: SessionTokenStore by lazy {
    SessionTokenStore(appContext)
  }

  val database: QrCashDatabase by lazy {
    DatabaseProvider.getDatabase(appContext)
  }

  val apiService: QrCashApiService by lazy {
    NetworkClientFactory.createApiService(sessionTokenStore)
  }

  val localCacheCoordinator: LocalCacheCoordinator by lazy {
    LocalCacheCoordinator(database)
  }

  val outboxSyncCoordinator: OutboxSyncCoordinator by lazy {
    OutboxSyncCoordinator(
      outboxDao = database.outboxDao(),
      apiService = apiService,
      sessionTokenStore = sessionTokenStore,
    )
  }

  val ecosystemRepository: DemoEcosystemRepository by lazy {
    DemoEcosystemRepository()
  }

  val adMobCoordinator: com.example.domain.ads.AdMobCoordinator by lazy {
    com.example.domain.ads.AdMobCoordinator()
  }
}
