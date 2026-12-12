package com.example.data.sync

import com.example.data.local.OutboxActionEntity
import com.example.data.local.OutboxDao
import com.example.data.preferences.SessionTokenStore
import com.example.data.remote.AdConfigResponseDto
import com.example.data.remote.AdSsvRewardDto
import com.example.data.remote.ApplyReferralRequestDto
import com.example.data.remote.ConversionRequestDto
import com.example.data.remote.LedgerEntryDto
import com.example.data.remote.QrCashApiService
import com.example.data.remote.ReceiptScanRequestDto
import com.example.data.remote.RewardOfferDto
import com.example.data.remote.StoreProductDto
import com.example.data.remote.UpdateProfileRequestDto
import com.example.data.remote.WalletDto
import com.example.domain.model.EconomicConstants
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class OutboxSyncResult(
  val processedCount: Int,
  val remainingPendingCount: Int,
  val message: String,
)

data class RemoteWalletBundle(
  val wallet: WalletDto,
  val ledgerItems: List<LedgerEntryDto>,
)

data class RemoteCatalogBundle(
  val rewards: List<RewardOfferDto>,
  val storeProducts: List<StoreProductDto>,
  val remoteUsdUnitMicros: Long,
  val adConfig: AdConfigResponseDto?,
)

/**
 * Coordinates idempotent draining of Room's sync_outbox against QrCashApiService
 * and authenticated wallet/ledger/catalog snapshot fetching.
 */
class OutboxSyncCoordinator(
  private val outboxDao: OutboxDao,
  private val apiService: QrCashApiService,
  private val sessionTokenStore: SessionTokenStore,
) {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  val pendingCountFlow: Flow<Int> = outboxDao.observePendingActions().map { it.size }

  suspend fun fetchRemoteWalletSnapshot(): Result<RemoteWalletBundle> = withContext(Dispatchers.IO) {
    val token = sessionTokenStore.currentBearerToken()
    if (token.isNullOrBlank()) {
      return@withContext Result.failure(IllegalStateException("Sessão não autenticada."))
    }
    runCatching {
      val wallet = apiService.getWallet()
      val ledger = apiService.getWalletLedger(limit = 50)
      RemoteWalletBundle(wallet = wallet, ledgerItems = ledger.items)
    }
  }

  suspend fun fetchRemoteCatalogSnapshot(): Result<RemoteCatalogBundle> = withContext(Dispatchers.IO) {
    val token = sessionTokenStore.currentBearerToken()
    if (token.isNullOrBlank()) {
      return@withContext Result.failure(IllegalStateException("Sessão não autenticada."))
    }
    runCatching {
      val rewards = apiService.getRewards().items
      val store = apiService.getStoreCatalog()
      val adConfig = runCatching { apiService.getAdConfig() }.getOrNull()
      RemoteCatalogBundle(
        rewards = rewards,
        storeProducts = store.items,
        remoteUsdUnitMicros = store.usdUnitMicros,
        adConfig = adConfig,
      )
    }
  }

  suspend fun drainPendingOutbox(): OutboxSyncResult = withContext(Dispatchers.IO) {
    val pending = outboxDao.observePendingActions().first()
    if (pending.isEmpty()) {
      return@withContext OutboxSyncResult(
        processedCount = 0,
        remainingPendingCount = 0,
        message = "Nenhuma operação pendente na fila local.",
      )
    }

    val token = sessionTokenStore.currentBearerToken()
    if (token.isNullOrBlank()) {
      return@withContext OutboxSyncResult(
        processedCount = 0,
        remainingPendingCount = pending.size,
        message = "Faça login na conta para sincronizar ${pending.size} operação(ões) com o servidor.",
      )
    }

    var processed = 0
    for (item in pending) {
      val synced = runCatching { dispatchSingleAction(item) }.isSuccess
      if (synced) {
        outboxDao.markAttempt(item.idempotencyKey, "SYNCED")
        processed++
      } else {
        outboxDao.markAttempt(item.idempotencyKey, "PENDING")
      }
    }

    val remaining = outboxDao.observePendingActions().first().size
    val statusMsg = if (remaining == 0) {
      "$processed operação(ões) sincronizada(s) com o servidor."
    } else {
      "Servidor remoto indisponível nesta etapa; $remaining operação(ões) preservada(s) na fila idempotente."
    }

    OutboxSyncResult(
      processedCount = processed,
      remainingPendingCount = remaining,
      message = statusMsg,
    )
  }

  private suspend fun dispatchSingleAction(item: OutboxActionEntity) {
    when (item.actionType) {
      "ACCOUNT_DELETE_REQUEST" -> {
        apiService.requestAccountDeletion()
      }
      "PROFILE_UPDATE" -> {
        val adapter = moshi.adapter(UpdateProfileRequestDto::class.java)
        val dto = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de perfil")
        apiService.updateProfile(dto)
      }
      "EXCHANGE_CONVERT" -> {
        val adapter = moshi.adapter(ConversionPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de conversão")
        apiService.convertQrCoin(
          idempotencyKey = item.idempotencyKey,
          body = ConversionRequestDto(
            qrCoinAmount = payload.qrCoinAmount,
            expectedRuleVersion = EconomicConstants.RULE_VERSION,
          ),
        )
      }
      "RECEIPT_SCAN" -> {
        val adapter = moshi.adapter(ReceiptPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de nota fiscal")
        val key = payload.accessKey ?: ""
        apiService.submitReceiptScan(
          idempotencyKey = item.idempotencyKey,
          body = ReceiptScanRequestDto(
            qrPayload = payload.qr_payload ?: key,
            accessKey = key,
            uf = payload.uf,
          ),
        )
      }
      "MISSION_CLAIM" -> {
        val adapter = moshi.adapter(MissionClaimPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de missão")
        val missionId = payload.missionId?.takeIf { it.isNotBlank() }
          ?: throw IllegalArgumentException("ID de missão ausente")
        apiService.claimMission(
          missionId = missionId,
          idempotencyKey = item.idempotencyKey,
        )
      }
      "REFERRAL_LINK" -> {
        val adapter = moshi.adapter(ReferralLinkPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de indicação")
        val code = payload.referralCode?.takeIf { it.isNotBlank() }
          ?: throw IllegalArgumentException("Código de indicação ausente")
        apiService.applyReferralCode(
          idempotencyKey = item.idempotencyKey,
          body = ApplyReferralRequestDto(
            referralCode = code,
            deviceFingerprint = payload.deviceFingerprint,
          ),
        )
      }
      "AD_REWARD_SSV" -> {
        val adapter = moshi.adapter(AdSsvPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de recompensa AdMob SSV")
        val txId = payload.adNetworkTxId?.takeIf { it.isNotBlank() }
          ?: throw IllegalArgumentException("ID da transação SSV ausente")
        apiService.verifyRewardedAdSsv(
          idempotencyKey = item.idempotencyKey,
          body = AdSsvRewardDto(
            adNetworkTxId = txId,
            rewardUnit = "QR_XP",
            rewardAmount = payload.rewardAmount.coerceAtLeast(1L),
          ),
        )
      }
      "STORE_UNLOCK" -> {
        val adapter = moshi.adapter(StoreUnlockPayload::class.java)
        val payload = adapter.fromJson(item.payloadJson)
          ?: throw IllegalArgumentException("Payload inválido de desbloqueio na QR Store")
        val productId = payload.productId?.takeIf { it.isNotBlank() }
          ?: throw IllegalArgumentException("Código do produto ausente")
        apiService.unlockStoreProduct(
          productCode = productId,
          idempotencyKey = item.idempotencyKey,
        )
      }
    }
  }
}

private data class ConversionPayload(
  val qr_coin_amount: Long? = null,
) {
  val qrCoinAmount: Long get() = qr_coin_amount ?: 0L
}

private data class ReceiptPayload(
  val uf: String = "SP",
  val access_key: String? = null,
  val qr_payload: String? = null,
) {
  val accessKey: String? get() = access_key
}

private data class MissionClaimPayload(
  val mission_id: String? = null,
) {
  val missionId: String? get() = mission_id
}

private data class ReferralLinkPayload(
  val referral_code: String? = null,
  val device_fingerprint: String? = null,
) {
  val referralCode: String? get() = referral_code
  val deviceFingerprint: String? get() = device_fingerprint
}

private data class AdSsvPayload(
  val ad_network_tx_id: String? = null,
  val reward_amount: Long = 80L,
) {
  val adNetworkTxId: String? get() = ad_network_tx_id
  val rewardAmount: Long get() = reward_amount
}

private data class StoreUnlockPayload(
  val product_id: String? = null,
) {
  val productId: String? get() = product_id
}
