package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallet_cache")
data class WalletCacheEntity(
  @PrimaryKey val walletId: String = "primary",
  val qrCoinBalance: Long,
  val usdUnitMicros: Long,
  val qrXpBalance: Long,
  val pendingQrCoin: Long,
  val ruleVersion: String,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "fiscal_receipts_cache")
data class FiscalReceiptEntity(
  @PrimaryKey val id: String,
  val accessKeyHash: String,
  val merchantName: String,
  val merchantCategory: String,
  val uf: String,
  val purchaseAmountCents: Long,
  val issuedAtLabel: String,
  val qrCoinAwarded: Long,
  val statusName: String,
  val rejectionReason: String? = null,
)

@Entity(tableName = "ledger_entries_cache")
data class LedgerEntryEntity(
  @PrimaryKey val id: String,
  val title: String,
  val subtitle: String,
  val unitName: String,
  val directionName: String,
  val amountRaw: Long,
  val timestampLabel: String,
  val ruleVersion: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sync_outbox")
data class OutboxActionEntity(
  @PrimaryKey val idempotencyKey: String,
  val actionType: String,
  val payloadJson: String,
  val status: String = "PENDING",
  val retryCount: Int = 0,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)
