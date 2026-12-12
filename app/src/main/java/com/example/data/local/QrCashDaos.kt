package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
  @Query("SELECT * FROM wallet_cache WHERE walletId = :walletId LIMIT 1")
  fun observeWallet(walletId: String = "primary"): Flow<WalletCacheEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWallet(wallet: WalletCacheEntity)

  @Query("DELETE FROM wallet_cache")
  suspend fun clearAll()
}

@Dao
interface ReceiptDao {
  @Query("SELECT * FROM fiscal_receipts_cache")
  fun observeReceipts(): Flow<List<FiscalReceiptEntity>>

  @Query("SELECT COUNT(*) FROM fiscal_receipts_cache WHERE accessKeyHash = :accessKeyHash")
  suspend fun countByAccessKeyHash(accessKeyHash: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(receipts: List<FiscalReceiptEntity>)

  @Query("DELETE FROM fiscal_receipts_cache")
  suspend fun clearAll()
}

@Dao
interface LedgerDao {
  @Query("SELECT * FROM ledger_entries_cache ORDER BY createdAtEpochMs DESC")
  fun observeLedger(): Flow<List<LedgerEntryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entries: List<LedgerEntryEntity>)

  @Query("DELETE FROM ledger_entries_cache")
  suspend fun clearAll()
}

@Dao
interface OutboxDao {
  @Query("SELECT * FROM sync_outbox WHERE status = 'PENDING' ORDER BY createdAtEpochMs ASC")
  fun observePendingActions(): Flow<List<OutboxActionEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun enqueue(action: OutboxActionEntity)

  @Query("UPDATE sync_outbox SET status = :status, retryCount = retryCount + 1 WHERE idempotencyKey = :key")
  suspend fun markAttempt(key: String, status: String)

  @Query("DELETE FROM sync_outbox")
  suspend fun clearAll()
}
