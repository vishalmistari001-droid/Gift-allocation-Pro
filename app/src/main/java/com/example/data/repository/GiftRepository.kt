package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AllocationEntity
import com.example.data.local.AllocationItemEntity
import com.example.data.local.AllocationStatus
import com.example.data.local.AllocationWithItems
import com.example.data.local.AppConfigEntity
import com.example.data.local.AppDatabase
import com.example.data.local.GiftEntity
import com.example.data.local.GiftStockEntity
import com.example.data.local.RestockAlertEntity
import com.example.data.local.TransactionLogEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom
import java.util.UUID

data class GiftSelectionInput(
    val gift: GiftEntity,
    val quantity: Int
)

sealed interface RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>
    data class Error(val messageEn: String, val messageHi: String) : RepoResult<Nothing>
}

class GiftRepository(private val db: AppDatabase) {
    private val dao = db.appDao()
    private val seedMutex = Mutex()
    private val secureRandom = SecureRandom()

    val allUsers: Flow<List<UserEntity>> = dao.observeAllUsers()
    val allGifts: Flow<List<GiftEntity>> = dao.observeAllGifts()
    val allStock: Flow<List<GiftStockEntity>> = dao.observeAllStock()
    val allAllocations: Flow<List<AllocationWithItems>> = dao.observeAllAllocationsWithItems()
    val allLogs: Flow<List<TransactionLogEntity>> = dao.observeAllLogs()
    val allAlerts: Flow<List<RestockAlertEntity>> = dao.observeAllAlerts()
    val appConfig: Flow<AppConfigEntity?> = dao.observeAppConfig()

    fun observeUser(userId: String): Flow<UserEntity?> = dao.observeUserById(userId)

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (dao.countUsers() == 0) {
                val seedUsers = listOf(
                    UserEntity(
                        id = "usr_admin",
                        name = "राजेश शर्मा / Rajesh Sharma",
                        emailOrPhone = "admin@giftpro.in",
                        secondaryContact = "9876543210",
                        role = UserRole.ADMIN.key,
                        distributorId = "GLOBAL",
                        distributorName = "Head Office"
                    ),
                    UserEntity(
                        id = "dist_north",
                        name = "प्रिया वर्मा / Priya Verma",
                        emailOrPhone = "dist1@giftpro.in",
                        secondaryContact = "9811111111",
                        role = UserRole.DISTRIBUTOR.key,
                        distributorId = "dist_north",
                        distributorName = "North Zone Hub"
                    ),
                    UserEntity(
                        id = "dist_west",
                        name = "अमित पटेल / Amit Patel",
                        emailOrPhone = "dist2@giftpro.in",
                        secondaryContact = "9822222222",
                        role = UserRole.DISTRIBUTOR.key,
                        distributorId = "dist_west",
                        distributorName = "West Zone Hub"
                    ),
                    UserEntity(
                        id = "emp_rohit",
                        name = "रोहित कुमार / Rohit Kumar",
                        emailOrPhone = "emp1@giftpro.in",
                        secondaryContact = "9833333333",
                        role = UserRole.EMPLOYEE.key,
                        distributorId = "dist_north",
                        distributorName = "North Zone Hub"
                    ),
                    UserEntity(
                        id = "emp_sneha",
                        name = "स्नेहा जोशी / Sneha Joshi",
                        emailOrPhone = "emp2@giftpro.in",
                        secondaryContact = "9844444444",
                        role = UserRole.EMPLOYEE.key,
                        distributorId = "dist_west",
                        distributorName = "West Zone Hub"
                    )
                )
                dao.insertUsers(seedUsers)
            }

            if (dao.countGifts() == 0) {
                val seedGifts = listOf(
                    GiftEntity(
                        id = "gift_smartwatch",
                        nameEn = "Executive Smartwatch Box",
                        nameHi = "एग्जीक्यूटिव स्मार्टवॉच बॉक्स",
                        category = "Electronics",
                        photoUri = "drawable:img_gift_smartwatch",
                        lowStockThreshold = 5,
                        createdByName = "Rajesh Sharma"
                    ),
                    GiftEntity(
                        id = "gift_hamper",
                        nameEn = "Festive Dry Fruit Hamper",
                        nameHi = "फ़ेस्टिव ड्राई फ़्रूट हैम्पर",
                        category = "Festive",
                        photoUri = "drawable:img_gift_hamper",
                        lowStockThreshold = 5,
                        createdByName = "Rajesh Sharma"
                    ),
                    GiftEntity(
                        id = "gift_bottle",
                        nameEn = "Vacuum Flask & Mug Set",
                        nameHi = "वैक्यूम फ़्लास्क व मग सेट",
                        category = "Corporate",
                        photoUri = "drawable:img_gift_bottle",
                        lowStockThreshold = 5,
                        createdByName = "Rajesh Sharma"
                    )
                )
                dao.insertGifts(seedGifts)

                // Rule #6: Initial stock of ALL gifts MUST start at 0!
                val distributors = listOf("dist_north", "dist_west")
                val initialZeroStock = distributors.flatMap { distId ->
                    seedGifts.map { gift ->
                        GiftStockEntity(
                            distributorId = distId,
                            giftId = gift.id,
                            quantity = 0,
                            updatedByName = "System (Initial Zero)"
                        )
                    }
                }
                dao.insertStocksIgnore(initialZeroStock)
            }

            if (dao.getAppConfig() == null) {
                dao.upsertAppConfig(AppConfigEntity())
            }
        }
    }

    suspend fun findUserForLogin(contact: String): UserEntity? =
        dao.findUserByContact(contact.trim())

    suspend fun isTokenDuplicate(tokenNumber: String): Boolean {
        val cleaned = tokenNumber.trim()
        if (cleaned.isEmpty()) return false
        return dao.findAllocationByToken(cleaned) != null
    }

    fun generateSixDigitOtp(): String =
        String.format("%06d", secureRandom.nextInt(1_000_000))

    suspend fun submitLockedAllocation(
        actor: UserEntity,
        targetDistributorId: String,
        targetDistributorName: String,
        beneficiaryName: String,
        contactNumber: String,
        tokenNumber: String,
        tokenPhotoUri: String,
        selectedGifts: List<GiftSelectionInput>
    ): RepoResult<AllocationEntity> {
        val cleanToken = tokenNumber.trim().uppercase()
        if (isTokenDuplicate(cleanToken)) {
            return RepoResult.Error(
                messageEn = "Duplicate token #$cleanToken already exists!",
                messageHi = "डुप्लीकेट टोकन #$cleanToken पहले से दर्ज है!"
            )
        }
        val allocationId = "alc_${UUID.randomUUID().toString().take(8)}"
        val otp = generateSixDigitOtp()
        val allocation = AllocationEntity(
            id = allocationId,
            tokenNumber = cleanToken,
            beneficiaryName = beneficiaryName.trim(),
            contactNumber = contactNumber.trim(),
            tokenPhotoUri = tokenPhotoUri,
            otpCode = otp,
            otpVerified = false,
            distributorId = targetDistributorId,
            distributorName = targetDistributorName,
            status = AllocationStatus.PENDING.key,
            isLocked = true,
            createdByUserId = actor.id,
            createdByName = actor.name,
            createdByRole = actor.role
        )
        val items = selectedGifts.map { input ->
            AllocationItemEntity(
                allocationId = allocationId,
                giftId = input.gift.id,
                giftNameEn = input.gift.nameEn,
                giftNameHi = input.gift.nameHi,
                quantity = input.quantity
            )
        }
        val giftSummaryEn = selectedGifts.joinToString { "${it.gift.nameEn} x${it.quantity}" }
        val giftSummaryHi = selectedGifts.joinToString { "${it.gift.nameHi} x${it.quantity}" }
        db.withTransaction {
            dao.insertAllocation(allocation)
            dao.insertAllocationItems(items)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = actor.id,
                    actorName = actor.name,
                    actorRole = actor.role,
                    distributorId = targetDistributorId,
                    actionType = "ENTRY_LOCKED",
                    tokenNumber = cleanToken,
                    detailsEn = "Locked entry for ${allocation.beneficiaryName} (${allocation.contactNumber}). Gifts: $giftSummaryEn. Queued for distribution.",
                    detailsHi = "${allocation.beneficiaryName} (${allocation.contactNumber}) की एंट्री लॉक की गई। गिफ़्ट्स: $giftSummaryHi। पेंडिंग कतार में जोड़ा गया।"
                )
            )
        }
        return RepoResult.Success(allocation)
    }

    suspend fun completeDistribution(
        actor: UserEntity,
        allocationId: String,
        enteredOtp: String,
        beneficiaryPhotoUri: String,
        onRestockAlertCreated: (RestockAlertEntity) -> Unit
    ): RepoResult<Unit> {
        val allocation = dao.getAllocationById(allocationId)
            ?: return RepoResult.Error("Record not found.", "रिकॉर्ड नहीं मिला।")
        if (allocation.allocationStatus == AllocationStatus.DISTRIBUTED) {
            return RepoResult.Error("Already distributed.", "यह पहले ही वितरित किया जा चुका है।")
        }
        if (enteredOtp.trim() != allocation.otpCode) {
            return RepoResult.Error("Invalid OTP code.", "गलत OTP कोड। कृपया पुनः जांचें।")
        }
        if (beneficiaryPhotoUri.isBlank()) {
            return RepoResult.Error("Live beneficiary photo required.", "लाभार्थी की लाइव फ़ोटो अनिवार्य है।")
        }
        val items = dao.getItemsForAllocation(allocationId)
        val triggeredAlerts = mutableListOf<RestockAlertEntity>()

        // Check stock availability first
        for (item in items) {
            val currentQty = dao.getStock(allocation.distributorId, item.giftId)?.quantity ?: 0
            if (currentQty < item.quantity) {
                return RepoResult.Error(
                    messageEn = "Insufficient stock for ${item.giftNameEn} (available: $currentQty, needed: ${item.quantity}). Please update stock first.",
                    messageHi = "${item.giftNameHi} का स्टॉक पर्याप्त नहीं है (उपलब्ध: $currentQty, आवश्यक: ${item.quantity})। पहले स्टॉक अपडेट करें।"
                )
            }
        }

        db.withTransaction {
            val now = System.currentTimeMillis()
            val updated = allocation.copy(
                otpVerified = true,
                beneficiaryPhotoUri = beneficiaryPhotoUri,
                status = AllocationStatus.DISTRIBUTED.key,
                distributedByUserId = actor.id,
                distributedByName = actor.name,
                distributedByRole = actor.role,
                distributedAt = now
            )
            dao.updateAllocation(updated)

            for (item in items) {
                val current = dao.getStock(allocation.distributorId, item.giftId)
                val newQty = ((current?.quantity ?: 0) - item.quantity).coerceAtLeast(0)
                dao.upsertStock(
                    GiftStockEntity(
                        distributorId = allocation.distributorId,
                        giftId = item.giftId,
                        quantity = newQty,
                        updatedByName = actor.name,
                        updatedAt = now
                    )
                )
                val gift = dao.getGiftById(item.giftId)
                val threshold = gift?.lowStockThreshold ?: 5
                if (newQty <= threshold) {
                    val activeCount = dao.countActiveAlert(allocation.distributorId, item.giftId)
                    if (activeCount == 0) {
                        val alert = RestockAlertEntity(
                            distributorId = allocation.distributorId,
                            distributorName = allocation.distributorName,
                            giftId = item.giftId,
                            giftNameEn = item.giftNameEn,
                            giftNameHi = item.giftNameHi,
                            currentStock = newQty,
                            threshold = threshold
                        )
                        dao.insertAlert(alert)
                        triggeredAlerts.add(alert)
                    }
                }
            }

            val summaryEn = items.joinToString { "${it.giftNameEn} -${it.quantity}" }
            val summaryHi = items.joinToString { "${it.giftNameHi} -${it.quantity}" }
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = actor.id,
                    actorName = actor.name,
                    actorRole = actor.role,
                    distributorId = allocation.distributorId,
                    actionType = "DISTRIBUTED",
                    tokenNumber = allocation.tokenNumber,
                    detailsEn = "Distributed to ${allocation.beneficiaryName} (OTP + live photo verified). Stock updated: $summaryEn.",
                    detailsHi = "${allocation.beneficiaryName} को वितरित (OTP व लाइव फ़ोटो सत्यापित)। स्टॉक अपडेट: $summaryHi।"
                )
            )
        }

        triggeredAlerts.forEach(onRestockAlertCreated)
        return RepoResult.Success(Unit)
    }

    suspend fun adminOverrideAllocation(
        admin: UserEntity,
        allocationId: String,
        newBeneficiaryName: String,
        newContactNumber: String,
        reason: String
    ): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Only Admin can override locked records.", "केवल एडमिन ही लॉक रिकॉर्ड में सुधार कर सकते हैं।")
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 4) {
            return RepoResult.Error("Enter a clear override reason.", "कृपया सुधार का स्पष्ट कारण लिखें।")
        }
        val allocation = dao.getAllocationById(allocationId)
            ?: return RepoResult.Error("Record not found.", "रिकॉर्ड नहीं मिला।")
        db.withTransaction {
            val updated = allocation.copy(
                beneficiaryName = newBeneficiaryName.trim(),
                contactNumber = newContactNumber.trim(),
                isOverridden = true,
                overrideApprovedBy = admin.name,
                overrideReason = cleanReason
            )
            dao.updateAllocation(updated)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = allocation.distributorId,
                    actionType = "ADMIN_OVERRIDE",
                    tokenNumber = allocation.tokenNumber,
                    detailsEn = "Admin override approved. Updated beneficiary to ${updated.beneficiaryName} (${updated.contactNumber}). Reason: $cleanReason",
                    detailsHi = "एडमिन ओवरराइड स्वीकृत। नाम: ${updated.beneficiaryName} (${updated.contactNumber})। कारण: $cleanReason"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun updateStock(
        actor: UserEntity,
        distributorId: String,
        distributorName: String,
        gift: GiftEntity,
        newQuantity: Int,
        onRestockAlertCreated: (RestockAlertEntity) -> Unit
    ): RepoResult<Unit> {
        if (actor.userRole == UserRole.EMPLOYEE) {
            return RepoResult.Error("Employees cannot update stock.", "एम्प्लॉई स्टॉक अपडेट नहीं कर सकते।")
        }
        val safeQty = newQuantity.coerceAtLeast(0)
        val prevQty = dao.getStock(distributorId, gift.id)?.quantity ?: 0
        var newAlert: RestockAlertEntity? = null
        db.withTransaction {
            dao.upsertStock(
                GiftStockEntity(
                    distributorId = distributorId,
                    giftId = gift.id,
                    quantity = safeQty,
                    updatedByName = actor.name,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (safeQty > gift.lowStockThreshold) {
                dao.resolveAlertsForGift(distributorId, gift.id)
            } else if (dao.countActiveAlert(distributorId, gift.id) == 0) {
                val alert = RestockAlertEntity(
                    distributorId = distributorId,
                    distributorName = distributorName,
                    giftId = gift.id,
                    giftNameEn = gift.nameEn,
                    giftNameHi = gift.nameHi,
                    currentStock = safeQty,
                    threshold = gift.lowStockThreshold
                )
                dao.insertAlert(alert)
                newAlert = alert
            }
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = actor.id,
                    actorName = actor.name,
                    actorRole = actor.role,
                    distributorId = distributorId,
                    actionType = "STOCK_UPDATE",
                    detailsEn = "Stock updated for ${gift.nameEn}: $prevQty -> $safeQty units ($distributorName).",
                    detailsHi = "${gift.nameHi} का स्टॉक अपडेट: $prevQty -> $safeQty यूनिट ($distributorName)।"
                )
            )
        }
        newAlert?.let(onRestockAlertCreated)
        return RepoResult.Success(Unit)
    }

    suspend fun addGift(
        admin: UserEntity,
        nameEn: String,
        nameHi: String,
        category: String,
        photoUri: String,
        lowStockThreshold: Int,
        distributorIds: List<Pair<String, String>>
    ): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Only Admin can add gifts.", "केवल एडमिन नए गिफ़्ट जोड़ सकते हैं।")
        }
        if (photoUri.isBlank()) {
            return RepoResult.Error("Gift photo is mandatory.", "गिफ़्ट की फ़ोटो अनिवार्य है।")
        }
        val giftId = "gift_${UUID.randomUUID().toString().take(8)}"
        val gift = GiftEntity(
            id = giftId,
            nameEn = nameEn.trim(),
            nameHi = nameHi.trim().ifBlank { nameEn.trim() },
            category = category.trim().ifBlank { "Corporate" },
            photoUri = photoUri,
            lowStockThreshold = lowStockThreshold.coerceAtLeast(1),
            createdByName = admin.name
        )
        db.withTransaction {
            dao.insertGift(gift)
            // Initial stock strictly 0 for every distributor!
            val zeroStocks = distributorIds.map { (distId, _) ->
                GiftStockEntity(
                    distributorId = distId,
                    giftId = giftId,
                    quantity = 0,
                    updatedByName = admin.name
                )
            }
            dao.insertStocksIgnore(zeroStocks)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "GIFT_ADDED",
                    detailsEn = "Added new catalog gift '${gift.nameEn}' (initial stock: 0).",
                    detailsHi = "नया गिफ़्ट '${gift.nameHi}' जोड़ा गया (शुरुआती स्टॉक: 0)।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun removeGift(admin: UserEntity, gift: GiftEntity): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Only Admin can remove gifts.", "केवल एडमिन गिफ़्ट हटा सकते हैं।")
        }
        db.withTransaction {
            dao.deleteStockForGift(gift.id)
            dao.deleteGift(gift.id)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "GIFT_REMOVED",
                    detailsEn = "Removed catalog gift '${gift.nameEn}'.",
                    detailsHi = "गिफ़्ट '${gift.nameHi}' कैटलॉग से हटाया गया।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun acknowledgeAlert(alertId: Long) {
        dao.acknowledgeAlert(alertId)
    }

    suspend fun addUser(
        admin: UserEntity,
        name: String,
        emailOrPhone: String,
        role: UserRole,
        assignedDistributorId: String,
        assignedDistributorName: String
    ): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Admin access required.", "एडमिन अनुमति आवश्यक है।")
        }
        if (dao.findUserByContact(emailOrPhone.trim()) != null) {
            return RepoResult.Error("User already exists with this contact.", "यह ईमेल/नंबर पहले से पंजीकृत है।")
        }
        val newId = when (role) {
            UserRole.DISTRIBUTOR -> "dist_${UUID.randomUUID().toString().take(6)}"
            UserRole.ADMIN -> "usr_${UUID.randomUUID().toString().take(6)}"
            UserRole.EMPLOYEE -> "emp_${UUID.randomUUID().toString().take(6)}"
        }
        val distId = when (role) {
            UserRole.ADMIN -> "GLOBAL"
            UserRole.DISTRIBUTOR -> newId
            UserRole.EMPLOYEE -> assignedDistributorId
        }
        val distName = when (role) {
            UserRole.ADMIN -> "Head Office"
            UserRole.DISTRIBUTOR -> "$name Hub"
            UserRole.EMPLOYEE -> assignedDistributorName
        }
        val user = UserEntity(
            id = newId,
            name = name.trim(),
            emailOrPhone = emailOrPhone.trim(),
            role = role.key,
            distributorId = distId,
            distributorName = distName
        )
        db.withTransaction {
            dao.insertUser(user)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "USER_UPDATED",
                    detailsEn = "Added user ${user.name} as ${role.key} (${user.distributorName}).",
                    detailsHi = "नया यूज़र ${user.name} जोड़ा गया (${role.key} - ${user.distributorName})।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun toggleBlockUser(admin: UserEntity, target: UserEntity): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Admin access required.", "एडमिन अनुमति आवश्यक है।")
        }
        if (target.id == admin.id) {
            return RepoResult.Error("You cannot block yourself.", "आप अपने अकाउंट को ब्लॉक नहीं कर सकते।")
        }
        val nextBlocked = !target.isBlocked
        db.withTransaction {
            dao.setUserBlocked(target.id, nextBlocked)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "USER_UPDATED",
                    detailsEn = if (nextBlocked) "Blocked user ${target.name}." else "Unblocked user ${target.name}.",
                    detailsHi = if (nextBlocked) "यूज़र ${target.name} को ब्लॉक किया गया।" else "यूज़र ${target.name} को अनलॉक किया गया।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun changeUserRole(admin: UserEntity, target: UserEntity, newRole: UserRole): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Admin access required.", "एडमिन अनुमति आवश्यक है।")
        }
        if (target.id == admin.id) {
            return RepoResult.Error("Cannot demote active Admin.", "वर्तमान एडमिन का रोल नहीं बदल सकते।")
        }
        val updated = target.copy(
            role = newRole.key,
            distributorId = when (newRole) {
                UserRole.ADMIN -> "GLOBAL"
                UserRole.DISTRIBUTOR -> target.id
                UserRole.EMPLOYEE -> if (target.distributorId == "GLOBAL") "dist_north" else target.distributorId
            }
        )
        db.withTransaction {
            dao.updateUser(updated)
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "USER_UPDATED",
                    detailsEn = "Changed role of ${target.name} to ${newRole.key}.",
                    detailsHi = "${target.name} का रोल बदलकर ${newRole.key} किया गया।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }

    suspend fun updateAppConfig(
        admin: UserEntity,
        version: String,
        driveApkUrl: String,
        notesHi: String,
        notesEn: String
    ): RepoResult<Unit> {
        if (admin.userRole != UserRole.ADMIN) {
            return RepoResult.Error("Only Admin can update system links.", "केवल एडमिन अपडेट लिंक बदल सकते हैं।")
        }
        val cleanUrl = driveApkUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return RepoResult.Error("Enter a valid https:// URL.", "कृपया https:// से शुरू होने वाला मान्य लिंक डालें।")
        }
        db.withTransaction {
            dao.upsertAppConfig(
                AppConfigEntity(
                    id = 1,
                    appVersion = version.trim().ifBlank { "1.0.0" },
                    driveApkUrl = cleanUrl,
                    releaseNotesHi = notesHi.trim(),
                    releaseNotesEn = notesEn.trim(),
                    updatedByName = admin.name,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dao.insertLog(
                TransactionLogEntity(
                    actorUserId = admin.id,
                    actorName = admin.name,
                    actorRole = admin.role,
                    distributorId = "GLOBAL",
                    actionType = "CONFIG_UPDATED",
                    detailsEn = "Updated Google Drive APK link (v${version.trim()}).",
                    detailsHi = "Google Drive APK अपडेट लिंक बदला गया (v${version.trim()})।"
                )
            )
        }
        return RepoResult.Success(Unit)
    }
}
