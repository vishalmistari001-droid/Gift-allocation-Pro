package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Users
    @Query("SELECT * FROM users ORDER BY CASE role WHEN 'ADMIN' THEN 0 WHEN 'DISTRIBUTOR' THEN 1 ELSE 2 END, name ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE LOWER(emailOrPhone) = LOWER(:query) OR LOWER(secondaryContact) = LOWER(:query) LIMIT 1")
    suspend fun findUserByContact(query: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUserById(id: String): Flow<UserEntity?>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUsers(users: List<UserEntity>)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET isBlocked = :blocked WHERE id = :userId")
    suspend fun setUserBlocked(userId: String, blocked: Boolean)

    // Gifts
    @Query("SELECT * FROM gifts ORDER BY createdAt ASC")
    fun observeAllGifts(): Flow<List<GiftEntity>>

    @Query("SELECT * FROM gifts WHERE id = :id LIMIT 1")
    suspend fun getGiftById(id: String): GiftEntity?

    @Query("SELECT COUNT(*) FROM gifts")
    suspend fun countGifts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGift(gift: GiftEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGifts(gifts: List<GiftEntity>)

    @Query("DELETE FROM gifts WHERE id = :giftId")
    suspend fun deleteGift(giftId: String)

    // Stock (Isolated per distributor)
    @Query("SELECT * FROM gift_stock ORDER BY giftId ASC")
    fun observeAllStock(): Flow<List<GiftStockEntity>>

    @Query("SELECT * FROM gift_stock WHERE distributorId = :distributorId")
    fun observeStockForDistributor(distributorId: String): Flow<List<GiftStockEntity>>

    @Query("SELECT * FROM gift_stock WHERE distributorId = :distributorId AND giftId = :giftId LIMIT 1")
    suspend fun getStock(distributorId: String, giftId: String): GiftStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStock(stock: GiftStockEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStocksIgnore(stocks: List<GiftStockEntity>)

    @Query("DELETE FROM gift_stock WHERE giftId = :giftId")
    suspend fun deleteStockForGift(giftId: String)

    // Allocations & Duplicate Token Check
    @Transaction
    @Query("SELECT * FROM allocations ORDER BY createdAt DESC")
    fun observeAllAllocationsWithItems(): Flow<List<AllocationWithItems>>

    @Transaction
    @Query("SELECT * FROM allocations WHERE distributorId = :distributorId ORDER BY createdAt DESC")
    fun observeAllocationsForDistributor(distributorId: String): Flow<List<AllocationWithItems>>

    @Query("SELECT * FROM allocations WHERE UPPER(tokenNumber) = UPPER(:tokenNumber) LIMIT 1")
    suspend fun findAllocationByToken(tokenNumber: String): AllocationEntity?

    @Query("SELECT * FROM allocations WHERE id = :id LIMIT 1")
    suspend fun getAllocationById(id: String): AllocationEntity?

    @Query("SELECT * FROM allocation_items WHERE allocationId = :allocationId")
    suspend fun getItemsForAllocation(allocationId: String): List<AllocationItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocation(allocation: AllocationEntity)

    @Update
    suspend fun updateAllocation(allocation: AllocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocationItems(items: List<AllocationItemEntity>)

    // Audit Logs
    @Query("SELECT * FROM transaction_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<TransactionLogEntity>>

    @Query("SELECT * FROM transaction_logs WHERE distributorId = :distributorId ORDER BY timestamp DESC")
    fun observeLogsForDistributor(distributorId: String): Flow<List<TransactionLogEntity>>

    @Insert
    suspend fun insertLog(log: TransactionLogEntity)

    // Restock Alerts
    @Query("SELECT * FROM restock_alerts ORDER BY isAcknowledged ASC, createdAt DESC")
    fun observeAllAlerts(): Flow<List<RestockAlertEntity>>

    @Query("SELECT * FROM restock_alerts WHERE distributorId = :distributorId ORDER BY isAcknowledged ASC, createdAt DESC")
    fun observeAlertsForDistributor(distributorId: String): Flow<List<RestockAlertEntity>>

    @Query("SELECT COUNT(*) FROM restock_alerts WHERE distributorId = :distributorId AND giftId = :giftId AND isAcknowledged = 0")
    suspend fun countActiveAlert(distributorId: String, giftId: String): Int

    @Insert
    suspend fun insertAlert(alert: RestockAlertEntity)

    @Query("UPDATE restock_alerts SET isAcknowledged = 1 WHERE id = :alertId")
    suspend fun acknowledgeAlert(alertId: Long)

    @Query("UPDATE restock_alerts SET isAcknowledged = 1 WHERE distributorId = :distributorId AND giftId = :giftId AND isAcknowledged = 0")
    suspend fun resolveAlertsForGift(distributorId: String, giftId: String)

    // App Config (APK / Drive Link)
    @Query("SELECT * FROM app_config WHERE id = 1 LIMIT 1")
    fun observeAppConfig(): Flow<AppConfigEntity?>

    @Query("SELECT * FROM app_config WHERE id = 1 LIMIT 1")
    suspend fun getAppConfig(): AppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppConfig(config: AppConfigEntity)
}
