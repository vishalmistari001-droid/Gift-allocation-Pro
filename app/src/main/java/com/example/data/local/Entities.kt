package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class UserRole(val key: String) {
    ADMIN("ADMIN"),
    DISTRIBUTOR("DISTRIBUTOR"),
    EMPLOYEE("EMPLOYEE");

    companion object {
        fun fromKey(key: String): UserRole = entries.firstOrNull { it.key == key } ?: EMPLOYEE
    }
}

enum class AllocationStatus(val key: String) {
    PENDING("PENDING"),
    DISTRIBUTED("DISTRIBUTED");

    companion object {
        fun fromKey(key: String): AllocationStatus =
            entries.firstOrNull { it.key == key } ?: PENDING
    }
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["emailOrPhone"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emailOrPhone: String,
    val secondaryContact: String = "",
    val role: String, // UserRole.key
    val distributorId: String, // "GLOBAL" for Admin, own id for Distributor, parent id for Employee
    val distributorName: String,
    val isBlocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val userRole: UserRole get() = UserRole.fromKey(role)
}

@Entity(tableName = "gifts")
data class GiftEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameHi: String,
    val category: String,
    val photoUri: String, // "drawable:img_gift_smartwatch" or "file://..."
    val lowStockThreshold: Int = 5,
    val createdByName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gift_stock",
    primaryKeys = ["distributorId", "giftId"]
)
data class GiftStockEntity(
    val distributorId: String,
    val giftId: String,
    val quantity: Int = 0, // Starts at 0 per specification
    val updatedByName: String = "System",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "allocations",
    indices = [Index(value = ["tokenNumber"], unique = true)]
)
data class AllocationEntity(
    @PrimaryKey val id: String,
    val tokenNumber: String,
    val beneficiaryName: String,
    val contactNumber: String,
    val tokenPhotoUri: String,
    val beneficiaryPhotoUri: String = "",
    val otpCode: String,
    val otpVerified: Boolean = false,
    val distributorId: String,
    val distributorName: String,
    val status: String = AllocationStatus.PENDING.key,
    val isLocked: Boolean = true, // Permanently locked immediately upon submission
    val isOverridden: Boolean = false,
    val overrideApprovedBy: String = "",
    val overrideReason: String = "",
    val createdByUserId: String,
    val createdByName: String,
    val createdByRole: String,
    val distributedByUserId: String = "",
    val distributedByName: String = "",
    val distributedByRole: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val distributedAt: Long = 0L
) {
    val allocationStatus: AllocationStatus get() = AllocationStatus.fromKey(status)
}

@Entity(
    tableName = "allocation_items",
    indices = [Index(value = ["allocationId"])]
)
data class AllocationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val allocationId: String,
    val giftId: String,
    val giftNameEn: String,
    val giftNameHi: String,
    val quantity: Int
)

data class AllocationWithItems(
    @Embedded val allocation: AllocationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "allocationId"
    )
    val items: List<AllocationItemEntity>
)

@Entity(tableName = "transaction_logs")
data class TransactionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorUserId: String,
    val actorName: String,
    val actorRole: String,
    val distributorId: String,
    val actionType: String, // ENTRY_LOCKED, DISTRIBUTED, STOCK_UPDATE, ADMIN_OVERRIDE, GIFT_ADDED, GIFT_REMOVED, USER_UPDATED, CONFIG_UPDATED
    val tokenNumber: String = "",
    val detailsEn: String,
    val detailsHi: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "restock_alerts")
data class RestockAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val distributorId: String,
    val distributorName: String,
    val giftId: String,
    val giftNameEn: String,
    val giftNameHi: String,
    val currentStock: Int,
    val threshold: Int,
    val isAcknowledged: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey val id: Int = 1,
    val appVersion: String = "1.0.0",
    val driveApkUrl: String = "https://drive.google.com/drive/folders/gift-allocation-pro-apk",
    val releaseNotesHi: String = "प्रारंभिक रिलीज़: टोकन फ़ोटो, OTP हैंडओवर, मल्टी-गिफ़्ट स्टॉक और हिंदी/इंग्लिश सपोर्ट।",
    val releaseNotesEn: String = "Initial release: Live token photo, OTP handover, multi-gift stock, and Hindi/English support.",
    val updatedByName: String = "Admin",
    val updatedAt: Long = System.currentTimeMillis()
)
