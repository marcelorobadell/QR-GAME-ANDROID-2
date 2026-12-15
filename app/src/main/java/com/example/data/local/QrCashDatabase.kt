package com.example.data.local

import com.example.BuildConfig
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    LocalAccountEntity::class,
    LocalWalletEntity::class,
    LocalReceiptEntity::class,
    LocalLedgerEntity::class,
    LocalConversionEntity::class,
    LocalMissionEntity::class,
    LocalAchievementEntity::class,
    LocalStoreInventoryEntity::class,
    LocalAdRewardEntity::class,
    LocalReferralEntity::class,
    LocalReferralEventEntity::class,
    LocalNotificationEntity::class,
  ],
  version = 4,
  exportSchema = false,
)
abstract class QrCashDatabase : RoomDatabase() {
  abstract fun accountDao(): LocalAccountDao
  abstract fun walletDao(): LocalWalletDao
  abstract fun receiptDao(): LocalReceiptDao
  abstract fun ledgerDao(): LocalLedgerDao
  abstract fun conversionDao(): LocalConversionDao
  abstract fun missionDao(): LocalMissionDao
  abstract fun achievementDao(): LocalAchievementDao
  abstract fun storeInventoryDao(): LocalStoreInventoryDao
  abstract fun adRewardDao(): LocalAdRewardDao
  abstract fun referralDao(): LocalReferralDao
  abstract fun referralEventDao(): LocalReferralEventDao
  abstract fun notificationDao(): LocalNotificationDao

  companion object {
    /**
     * Migração explícita e não destrutiva da v1 (cache + outbox) para v2 (arquitetura Local-First).
     * Preserva as tabelas legadas da v1 no SQLite (exceto fila de outbox obsoleta) sem apagar dados do usuário.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_accounts (
            accountId TEXT NOT NULL PRIMARY KEY,
            username TEXT NOT NULL,
            displayName TEXT NOT NULL,
            handle TEXT NOT NULL,
            referralId TEXT NOT NULL,
            referredByReferralId TEXT,
            referralQualified INTEGER NOT NULL,
            passwordSaltBase64 TEXT NOT NULL,
            passwordHashBase64 TEXT NOT NULL,
            passwordIterations INTEGER NOT NULL,
            memberSinceLabel TEXT NOT NULL,
            dailyStreakDays INTEGER NOT NULL,
            lastCheckInDayKey TEXT,
            receiptsValidatedCount INTEGER NOT NULL,
            activeThemeId TEXT,
            activeFrameName TEXT NOT NULL,
            activeEmblemName TEXT,
            activeEffectName TEXT,
            advancedAnalyticsUnlocked INTEGER NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_accounts_username ON local_accounts(username)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_accounts_referral_id ON local_accounts(referralId)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_wallets (
            accountId TEXT NOT NULL PRIMARY KEY,
            qrCoinBalance INTEGER NOT NULL,
            usdUnitMicros INTEGER NOT NULL,
            qrXpBalance INTEGER NOT NULL,
            pendingQrCoin INTEGER NOT NULL,
            ruleVersion TEXT NOT NULL,
            integrityDigest TEXT NOT NULL,
            updatedAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_receipts (
            id TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            accessKey TEXT NOT NULL,
            accessKeyHash TEXT NOT NULL,
            merchantName TEXT NOT NULL,
            merchantCategory TEXT NOT NULL,
            uf TEXT NOT NULL,
            purchaseAmountCents INTEGER NOT NULL,
            issuedAtLabel TEXT NOT NULL,
            qrCoinAwarded INTEGER NOT NULL,
            statusName TEXT NOT NULL,
            rejectionReason TEXT,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_receipts_account ON local_receipts(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_receipts_account_key ON local_receipts(accountId, accessKeyHash)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_ledger (
            id TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            idempotencyKey TEXT NOT NULL,
            title TEXT NOT NULL,
            subtitle TEXT NOT NULL,
            unitName TEXT NOT NULL,
            directionName TEXT NOT NULL,
            amountRaw INTEGER NOT NULL,
            balanceAfterRaw INTEGER NOT NULL,
            timestampLabel TEXT NOT NULL,
            ruleVersion TEXT NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_ledger_account ON local_ledger(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_ledger_idempotency ON local_ledger(idempotencyKey)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_conversions (
            id TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            idempotencyKey TEXT NOT NULL,
            qrCoinSpent INTEGER NOT NULL,
            usdMicrosReceived INTEGER NOT NULL,
            rateLabel TEXT NOT NULL,
            timestampLabel TEXT NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_conversions_account ON local_conversions(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_conversions_idempotency ON local_conversions(idempotencyKey)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_missions (
            rowId TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            missionId TEXT NOT NULL,
            title TEXT NOT NULL,
            description TEXT NOT NULL,
            categoryName TEXT NOT NULL,
            progressCurrent INTEGER NOT NULL,
            progressTarget INTEGER NOT NULL,
            rewardXp INTEGER NOT NULL,
            isClaimed INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_missions_account ON local_missions(accountId)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_achievements (
            rowId TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            achievementId TEXT NOT NULL,
            title TEXT NOT NULL,
            description TEXT NOT NULL,
            categoryName TEXT NOT NULL,
            stateName TEXT NOT NULL,
            rewardXp INTEGER NOT NULL,
            progressPercent INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_achievements_account ON local_achievements(accountId)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_store_inventory (
            rowId TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            productId TEXT NOT NULL,
            isUnlocked INTEGER NOT NULL,
            isEquipped INTEGER NOT NULL,
            paidUsdMicros INTEGER NOT NULL,
            acquiredAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_store_inventory_account ON local_store_inventory(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_store_inventory_acct_prod ON local_store_inventory(accountId, productId)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_ad_rewards (
            id TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            adNetworkTxId TEXT NOT NULL,
            formatName TEXT NOT NULL,
            rewardXp INTEGER NOT NULL,
            dayKey TEXT NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_ad_rewards_account ON local_ad_rewards(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_ad_rewards_tx ON local_ad_rewards(adNetworkTxId)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_referrals (
            id TEXT NOT NULL PRIMARY KEY,
            ownerAccountId TEXT NOT NULL,
            guestAccountId TEXT NOT NULL,
            guestReferralId TEXT NOT NULL,
            guestDisplayName TEXT NOT NULL,
            statusName TEXT NOT NULL,
            syncStatusName TEXT NOT NULL,
            rewardMicros INTEGER NOT NULL,
            joinedLabel TEXT NOT NULL,
            eventIdempotencyKey TEXT NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_referrals_owner ON local_referrals(ownerAccountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_referrals_idempotency ON local_referrals(eventIdempotencyKey)")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_notifications (
            id TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            title TEXT NOT NULL,
            message TEXT NOT NULL,
            categoryLabel TEXT NOT NULL,
            timeAgoLabel TEXT NOT NULL,
            isUnread INTEGER NOT NULL,
            createdAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_notifications_account ON local_notifications(accountId)")
      }
    }

    /**
     * Migração explícita e não destrutiva da v2 para v3 (Integração QR Friends `qr-game-api` v1.2.0).
     * Preserva integralmente contas, saldos, notas, inventário e preferências existentes.
     */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN remoteRegistrationStatus TEXT NOT NULL DEFAULT 'NOT_REGISTERED'")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN remoteKeyAlias TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN remotePublicKeyBase64 TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN pendingRegIdempotencyKey TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN lastReferralSyncCursor TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN lastReferralSyncEpochMs INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN lastReferralSyncError TEXT")

        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS local_referral_events (
            rowId TEXT NOT NULL PRIMARY KEY,
            accountId TEXT NOT NULL,
            eventId TEXT NOT NULL,
            eventType TEXT NOT NULL,
            role TEXT NOT NULL,
            referrerId TEXT NOT NULL,
            refereeId TEXT NOT NULL,
            remoteCreatedAt TEXT NOT NULL,
            rewardMicros INTEGER NOT NULL,
            processedAtEpochMs INTEGER NOT NULL
          )
          """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_local_referral_events_account ON local_referral_events(accountId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_local_referral_events_acct_event ON local_referral_events(accountId, eventId)")
      }
    }

    /**
     * Migração explícita e não destrutiva da v3 para v4 (persistência transacional de rotação de chave ECDSA).
     */
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN pendingRotationKeyAlias TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN pendingRotationPublicKeyBase64 TEXT")
        db.execSQL("ALTER TABLE local_accounts ADD COLUMN pendingRotationIdempotencyKey TEXT")
      }
    }
  }
}

object DatabaseProvider {
  @Volatile
  private var instance: QrCashDatabase? = null

  fun getDatabase(context: Context): QrCashDatabase {
    return instance ?: synchronized(this) {
      instance ?: Room.databaseBuilder(
        context.applicationContext,
        QrCashDatabase::class.java,
        if (BuildConfig.QR_FRIENDS_STAGING) "qr_cash_game_staging.db" else "qr_cash_game_cache.db",
      )
        .addMigrations(
          QrCashDatabase.MIGRATION_1_2,
          QrCashDatabase.MIGRATION_2_3,
          QrCashDatabase.MIGRATION_3_4,
        )
        .build()
        .also { instance = it }
    }
  }
}
