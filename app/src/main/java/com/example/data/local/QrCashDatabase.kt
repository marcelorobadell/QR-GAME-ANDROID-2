package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    WalletCacheEntity::class,
    FiscalReceiptEntity::class,
    LedgerEntryEntity::class,
    OutboxActionEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class QrCashDatabase : RoomDatabase() {
  abstract fun walletDao(): WalletDao
  abstract fun receiptDao(): ReceiptDao
  abstract fun ledgerDao(): LedgerDao
  abstract fun outboxDao(): OutboxDao
}

object DatabaseProvider {
  @Volatile
  private var instance: QrCashDatabase? = null

  fun getDatabase(context: Context): QrCashDatabase {
    return instance ?: synchronized(this) {
      instance ?: Room.databaseBuilder(
        context.applicationContext,
        QrCashDatabase::class.java,
        "qr_cash_game_cache.db",
      ).fallbackToDestructiveMigration(dropAllTables = true)
        .build()
        .also { instance = it }
    }
  }
}
