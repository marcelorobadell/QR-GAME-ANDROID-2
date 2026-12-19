package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalAccountDao {
  @Query("SELECT * FROM local_accounts WHERE accountId = :accountId LIMIT 1")
  fun observeAccount(accountId: String): Flow<LocalAccountEntity?>

  @Query("SELECT * FROM local_accounts WHERE accountId = :accountId LIMIT 1")
  suspend fun getById(accountId: String): LocalAccountEntity?

  @Query("SELECT * FROM local_accounts WHERE username = :username LIMIT 1")
  suspend fun getByUsername(username: String): LocalAccountEntity?

  @Query("SELECT * FROM local_accounts WHERE referralId = :referralId LIMIT 1")
  suspend fun getByReferralId(referralId: String): LocalAccountEntity?

  @Query("SELECT COUNT(*) FROM local_accounts")
  suspend fun countAccounts(): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(account: LocalAccountEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(account: LocalAccountEntity)

  @Update
  suspend fun update(account: LocalAccountEntity)

  @Query("DELETE FROM local_accounts WHERE accountId = :accountId")
  suspend fun deleteById(accountId: String)
}

@Dao
interface LocalWalletDao {
  @Query("SELECT * FROM local_wallets WHERE accountId = :accountId LIMIT 1")
  fun observeWallet(accountId: String): Flow<LocalWalletEntity?>

  @Query("SELECT * FROM local_wallets WHERE accountId = :accountId LIMIT 1")
  suspend fun getWallet(accountId: String): LocalWalletEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(wallet: LocalWalletEntity)

  @Query("DELETE FROM local_wallets WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalReceiptDao {
  @Query("SELECT * FROM local_receipts WHERE id=:id AND statusName='PENDING'")
  suspend fun pendingById(id: String): LocalReceiptEntity?

  @Query("SELECT * FROM local_receipts WHERE id=:id AND accountId=:owner")
  suspend fun findSubmission(owner: String, id: String): LocalReceiptEntity?

  @Query("SELECT * FROM local_receipts WHERE accountId=:owner AND statusName='PENDING'")
  suspend fun pendingReviews(owner: String): List<LocalReceiptEntity>

  @Query("SELECT * FROM local_receipts WHERE accountId=:accountId AND accessKeyHash=:hash")
  suspend fun byHash(accountId: String, hash: String): LocalReceiptEntity?

  @Update
  suspend fun updateReceipt(receipt: LocalReceiptEntity)

  @Query("SELECT * FROM local_receipts WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  fun observeReceipts(accountId: String): Flow<List<LocalReceiptEntity>>

  @Query("SELECT * FROM local_receipts WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalReceiptEntity>

  @Query("SELECT COUNT(*) FROM local_receipts WHERE accountId = :accountId AND accessKeyHash = :accessKeyHash")
  suspend fun countByAccessKeyHash(accountId: String, accessKeyHash: String): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(receipt: LocalReceiptEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(receipts: List<LocalReceiptEntity>)

  @Query("UPDATE local_receipts SET accessKey = :encrypted WHERE accountId = :accountId AND id = :id AND accessKey = :previous")
  suspend fun protectAccessKey(accountId: String, id: String, previous: String, encrypted: String)

  @Query("DELETE FROM local_receipts WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalLedgerDao {
  @Query("SELECT * FROM local_ledger WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  fun observeLedger(accountId: String): Flow<List<LocalLedgerEntity>>

  @Query("SELECT * FROM local_ledger WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalLedgerEntity>

  @Query("SELECT COUNT(*) FROM local_ledger WHERE idempotencyKey = :key")
  suspend fun countByIdempotencyKey(key: String): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(entry: LocalLedgerEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(entries: List<LocalLedgerEntity>)

  @Update
  suspend fun update(entry: LocalLedgerEntity)

  @Query("DELETE FROM local_ledger WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalConversionDao {
  @Query("SELECT * FROM local_conversions WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  fun observeConversions(accountId: String): Flow<List<LocalConversionEntity>>

  @Query("SELECT * FROM local_conversions WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalConversionEntity>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(conversion: LocalConversionEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(conversions: List<LocalConversionEntity>)

  @Query("DELETE FROM local_conversions WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalMissionDao {
  @Query("SELECT * FROM local_missions WHERE accountId = :accountId ORDER BY missionId ASC")
  fun observeMissions(accountId: String): Flow<List<LocalMissionEntity>>

  @Query("SELECT * FROM local_missions WHERE accountId = :accountId ORDER BY missionId ASC")
  suspend fun listByAccount(accountId: String): List<LocalMissionEntity>

  @Query("SELECT * FROM local_missions WHERE accountId = :accountId AND missionId = :missionId LIMIT 1")
  suspend fun getMission(accountId: String, missionId: String): LocalMissionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(missions: List<LocalMissionEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(mission: LocalMissionEntity)

  @Query("DELETE FROM local_missions WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalAchievementDao {
  @Query("SELECT * FROM local_achievements WHERE accountId = :accountId ORDER BY achievementId ASC")
  fun observeAchievements(accountId: String): Flow<List<LocalAchievementEntity>>

  @Query("SELECT * FROM local_achievements WHERE accountId = :accountId ORDER BY achievementId ASC")
  suspend fun listByAccount(accountId: String): List<LocalAchievementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(achievements: List<LocalAchievementEntity>)

  @Query("DELETE FROM local_achievements WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalStoreInventoryDao {
  @Query("SELECT * FROM local_store_inventory WHERE accountId = :accountId")
  fun observeInventory(accountId: String): Flow<List<LocalStoreInventoryEntity>>

  @Query("SELECT * FROM local_store_inventory WHERE accountId = :accountId")
  suspend fun listByAccount(accountId: String): List<LocalStoreInventoryEntity>

  @Query("SELECT * FROM local_store_inventory WHERE accountId = :accountId AND productId = :productId LIMIT 1")
  suspend fun getItem(accountId: String, productId: String): LocalStoreInventoryEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(item: LocalStoreInventoryEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(items: List<LocalStoreInventoryEntity>)

  @Update
  suspend fun update(item: LocalStoreInventoryEntity)

  @Query("DELETE FROM local_store_inventory WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalAdRewardDao {
  @Query("SELECT * FROM local_ad_rewards WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalAdRewardEntity>

  @Query("SELECT COUNT(*) FROM local_ad_rewards WHERE accountId = :accountId AND dayKey = :dayKey")
  suspend fun countToday(accountId: String, dayKey: String): Int

  @Query("SELECT MAX(createdAtEpochMs) FROM local_ad_rewards WHERE accountId = :accountId")
  suspend fun getLastRewardTimestamp(accountId: String): Long?

  @Query("SELECT adNetworkTxId FROM local_ad_rewards WHERE accountId = :accountId")
  suspend fun listTxIds(accountId: String): List<String>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(reward: LocalAdRewardEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(rewards: List<LocalAdRewardEntity>)

  @Query("DELETE FROM local_ad_rewards WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalReferralDao {
  @Query("SELECT * FROM local_referrals WHERE ownerAccountId = :ownerAccountId ORDER BY createdAtEpochMs DESC")
  fun observeReferrals(ownerAccountId: String): Flow<List<LocalReferralEntity>>

  @Query("SELECT * FROM local_referrals WHERE ownerAccountId = :ownerAccountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByOwner(ownerAccountId: String): List<LocalReferralEntity>

  @Query("SELECT * FROM local_referrals WHERE guestAccountId = :guestAccountId LIMIT 1")
  suspend fun findByGuestAccountId(guestAccountId: String): LocalReferralEntity?

  @Query("SELECT * FROM local_referrals WHERE ownerAccountId = :ownerAccountId AND guestReferralId = :guestReferralId LIMIT 1")
  suspend fun findByOwnerAndGuestReferralId(ownerAccountId: String, guestReferralId: String): LocalReferralEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(referral: LocalReferralEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(referrals: List<LocalReferralEntity>)

  @Update
  suspend fun update(referral: LocalReferralEntity)

  @Query("DELETE FROM local_referrals WHERE ownerAccountId = :accountId")
  suspend fun deleteByOwner(accountId: String)
}

@Dao
interface LocalReferralEventDao {
  @Query("SELECT * FROM local_referral_events WHERE accountId = :accountId ORDER BY processedAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalReferralEventEntity>

  @Query("SELECT * FROM local_referral_events WHERE accountId = :accountId AND eventId = :eventId LIMIT 1")
  suspend fun getByAccountAndEvent(accountId: String, eventId: String): LocalReferralEventEntity?

  @Query("SELECT COUNT(*) FROM local_referral_events WHERE accountId = :accountId AND eventId = :eventId")
  suspend fun countByAccountAndEvent(accountId: String, eventId: String): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(event: LocalReferralEventEntity): Long

  @Update
  suspend fun update(event: LocalReferralEventEntity)

  @Query("DELETE FROM local_referral_events WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}

@Dao
interface LocalNotificationDao {
  @Query("SELECT * FROM local_notifications WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  fun observeNotifications(accountId: String): Flow<List<LocalNotificationEntity>>

  @Query("SELECT * FROM local_notifications WHERE accountId = :accountId ORDER BY createdAtEpochMs DESC")
  suspend fun listByAccount(accountId: String): List<LocalNotificationEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(notification: LocalNotificationEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(notifications: List<LocalNotificationEntity>)

  @Update
  suspend fun update(notification: LocalNotificationEntity)

  @Query("UPDATE local_notifications SET isUnread = 0 WHERE accountId = :accountId")
  suspend fun markAllRead(accountId: String)

  @Query("DELETE FROM local_notifications WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: String)
}
