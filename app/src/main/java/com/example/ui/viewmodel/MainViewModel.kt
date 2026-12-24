package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AllocationStatus
import com.example.data.local.AllocationWithItems
import com.example.data.local.AppConfigEntity
import com.example.data.local.AppDatabase
import com.example.data.local.GiftEntity
import com.example.data.local.GiftStockEntity
import com.example.data.local.RestockAlertEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.TransactionLogEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserRole
import com.example.data.repository.GiftRepository
import com.example.data.repository.GiftSelectionInput
import com.example.data.repository.RepoResult
import com.example.localization.AppLanguage
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    HOME,
    ENTRY,
    QUEUE,
    INVENTORY,
    SETTINGS
}

data class AuthUiState(
    val contactInput: String = "",
    val otpInput: String = "",
    val generatedOtp: String? = null,
    val pendingUser: UserEntity? = null,
    val isOtpStage: Boolean = false,
    val errorMsg: String? = null,
    val isLoading: Boolean = false
)

data class GiftWithStock(
    val gift: GiftEntity,
    val quantity: Int,
    val distributorId: String,
    val distributorName: String,
    val updatedByName: String,
    val updatedAt: Long
)

data class MainUiState(
    val isReady: Boolean = false,
    val language: AppLanguage = AppLanguage.HINDI,
    val currentUser: UserEntity? = null,
    val selectedTab: AppTab = AppTab.HOME,
    val selectedQueueSubTab: Int = 0, // 0 = Pending, 1 = Distributed, 2 = Audit Log
    val adminDistributorFilterId: String = "ALL", // "ALL" or specific distributorId
    val allUsers: List<UserEntity> = emptyList(),
    val distributors: List<UserEntity> = emptyList(),
    val allGifts: List<GiftEntity> = emptyList(),
    val allStock: List<GiftStockEntity> = emptyList(),
    val visibleStockList: List<GiftWithStock> = emptyList(),
    val visibleAllocations: List<AllocationWithItems> = emptyList(),
    val pendingAllocations: List<AllocationWithItems> = emptyList(),
    val distributedAllocations: List<AllocationWithItems> = emptyList(),
    val visibleLogs: List<TransactionLogEntity> = emptyList(),
    val visibleAlerts: List<RestockAlertEntity> = emptyList(),
    val activeAlertCount: Int = 0,
    val totalAvailableUnits: Int = 0,
    val lowStockGiftCount: Int = 0,
    val appConfig: AppConfigEntity = AppConfigEntity(),
    val snackbarMessage: String? = null,
    val isErrorSnackbar: Boolean = false,
    val authState: AuthUiState = AuthUiState()
)

class MainViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = GiftRepository(db)
    private val prefs = SessionPreferences(application)

    private val _authState = MutableStateFlow(AuthUiState())
    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    private val _selectedQueueSubTab = MutableStateFlow(0)
    private val _adminDistFilter = MutableStateFlow("ALL")
    private val _snackbar = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val _isSeeded = MutableStateFlow(false)

    private val _duplicateCheckResult = MutableStateFlow<Boolean?>(null)
    val isTokenDuplicate: StateFlow<Boolean?> = _duplicateCheckResult.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            _isSeeded,
            prefs.appLanguage,
            prefs.currentUserId,
            _selectedTab,
            _selectedQueueSubTab
        ) { seeded, lang, userId, tab, queueTab ->
            Quint(seeded, lang, userId, tab, queueTab)
        },
        combine(
            repository.allUsers,
            repository.allGifts,
            repository.allStock,
            repository.allAllocations,
            repository.allLogs
        ) { users, gifts, stocks, allocations, logs ->
            DataBundle(users, gifts, stocks, allocations, logs)
        },
        combine(
            repository.allAlerts,
            repository.appConfig,
            _adminDistFilter,
            _authState,
            _snackbar
        ) { alerts, config, distFilter, auth, snack ->
            MetaBundle(alerts, config, distFilter, auth, snack)
        }
    ) { q, data, meta ->
        val currentUser = q.userId?.let { id -> data.users.firstOrNull { it.id == id && !it.isBlocked } }
        val distributors = data.users.filter { it.userRole == UserRole.DISTRIBUTOR }
        val isAdmin = currentUser?.userRole == UserRole.ADMIN

        // Rule #3: Strict Data Isolation!
        // Distributors & Employees ONLY see their own distributorId records.
        // Admin sees all or filtered distributor.
        val scopedDistId: String? = when {
            currentUser == null -> null
            isAdmin -> if (meta.adminDistFilter == "ALL") null else meta.adminDistFilter
            else -> currentUser.distributorId
        }

        val stockList: List<GiftWithStock> = if (scopedDistId != null) {
            val distName = distributors.firstOrNull { it.id == scopedDistId }?.distributorName
                ?: currentUser?.distributorName ?: "Zone"
            data.gifts.map { gift ->
                val s = data.stocks.firstOrNull { it.distributorId == scopedDistId && it.giftId == gift.id }
                GiftWithStock(
                    gift = gift,
                    quantity = s?.quantity ?: 0,
                    distributorId = scopedDistId,
                    distributorName = distName,
                    updatedByName = s?.updatedByName ?: "-",
                    updatedAt = s?.updatedAt ?: 0L
                )
            }
        } else {
            // Admin global aggregate across all distributors
            data.gifts.map { gift ->
                val rows = data.stocks.filter { it.giftId == gift.id }
                val totalQty = rows.sumOf { it.quantity }
                val latest = rows.maxByOrNull { it.updatedAt }
                GiftWithStock(
                    gift = gift,
                    quantity = totalQty,
                    distributorId = "ALL",
                    distributorName = if (q.lang == AppLanguage.HINDI) "सभी ज़ोन" else "All Zones",
                    updatedByName = latest?.updatedByName ?: "-",
                    updatedAt = latest?.updatedAt ?: 0L
                )
            }
        }

        val scopedAllocations = if (scopedDistId == null) {
            data.allocations
        } else {
            data.allocations.filter { it.allocation.distributorId == scopedDistId }
        }

        val pending = scopedAllocations.filter { it.allocation.allocationStatus == AllocationStatus.PENDING }
        val distributed = scopedAllocations.filter { it.allocation.allocationStatus == AllocationStatus.DISTRIBUTED }

        val scopedLogs = if (scopedDistId == null) {
            data.logs
        } else {
            data.logs.filter { it.distributorId == scopedDistId || it.distributorId == "GLOBAL" }
        }

        val scopedAlerts = if (scopedDistId == null) {
            meta.alerts
        } else {
            meta.alerts.filter { it.distributorId == scopedDistId }
        }

        val activeAlerts = scopedAlerts.filter { !it.isAcknowledged }

        MainUiState(
            isReady = q.first,
            language = q.lang,
            currentUser = currentUser,
            selectedTab = q.tab,
            selectedQueueSubTab = q.queueSubTab,
            adminDistributorFilterId = meta.adminDistFilter,
            allUsers = data.users,
            distributors = distributors,
            allGifts = data.gifts,
            allStock = data.stocks,
            visibleStockList = stockList,
            visibleAllocations = scopedAllocations,
            pendingAllocations = pending,
            distributedAllocations = distributed,
            visibleLogs = scopedLogs,
            visibleAlerts = scopedAlerts,
            activeAlertCount = activeAlerts.size,
            totalAvailableUnits = stockList.sumOf { it.quantity },
            lowStockGiftCount = stockList.count { it.quantity <= it.gift.lowStockThreshold },
            appConfig = meta.config ?: AppConfigEntity(),
            snackbarMessage = meta.snack?.first,
            isErrorSnackbar = meta.snack?.second ?: false,
            authState = meta.auth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            NotificationHelper.ensureChannel(getApplication())
            repository.ensureSeeded()
            // Clear saved session if user was deleted or blocked
            val savedId = prefs.currentUserId.first()
            if (savedId != null) {
                val user = repository.allUsers.first().firstOrNull { it.id == savedId }
                if (user == null || user.isBlocked) {
                    prefs.saveUserId(null)
                }
            }
            _isSeeded.value = true
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (uiState.value.language == AppLanguage.HINDI) AppLanguage.ENGLISH else AppLanguage.HINDI
            prefs.saveLanguage(next)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.saveLanguage(language) }
    }

    fun selectTab(tab: AppTab, queueSubTab: Int? = null) {
        _selectedTab.value = tab
        if (queueSubTab != null) {
            _selectedQueueSubTab.value = queueSubTab
        }
    }

    fun selectQueueSubTab(index: Int) {
        _selectedQueueSubTab.value = index
    }

    fun setAdminDistributorFilter(distId: String) {
        _adminDistFilter.value = distId
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    private fun showMsg(en: String, hi: String, isError: Boolean = false) {
        val text = if (uiState.value.language == AppLanguage.HINDI) hi else en
        _snackbar.value = text to isError
    }

    // --- Passwordless OTP Login ---
    fun onContactInputChanged(value: String) {
        _authState.update { it.copy(contactInput = value, errorMsg = null) }
    }

    fun onOtpInputChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        _authState.update { it.copy(otpInput = digits, errorMsg = null) }
    }

    fun sendLoginOtp() {
        val contact = _authState.value.contactInput.trim()
        val isHi = uiState.value.language == AppLanguage.HINDI
        if (contact.isEmpty()) {
            _authState.update {
                it.copy(
                    errorMsg = if (isHi) "कृपया मान्य ईमेल या मोबाइल नंबर दर्ज करें।"
                    else "Please enter a valid email or mobile number."
                )
            }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMsg = null) }
            val user = repository.findUserForLogin(contact)
            when {
                user == null -> {
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            errorMsg = if (isHi) "यह ईमेल या कॉन्टैक्ट नंबर पंजीकृत नहीं है।"
                            else "This email or phone number is not registered."
                        )
                    }
                }
                user.isBlocked -> {
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            errorMsg = if (isHi) "आपका अकाउंट एडमिन द्वारा ब्लॉक कर दिया गया है।"
                            else "Your account has been blocked by an Admin."
                        )
                    }
                }
                else -> {
                    val otp = repository.generateSixDigitOtp()
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            isOtpStage = true,
                            generatedOtp = otp,
                            pendingUser = user,
                            otpInput = "",
                            errorMsg = null
                        )
                    }
                }
            }
        }
    }

    fun verifyLoginOtp() {
        val state = _authState.value
        val isHi = uiState.value.language == AppLanguage.HINDI
        val pending = state.pendingUser ?: return
        if (state.otpInput.trim() != state.generatedOtp) {
            _authState.update {
                it.copy(
                    errorMsg = if (isHi) "गलत OTP। कृपया सही 6 अंकों का कोड दर्ज करें।"
                    else "Invalid OTP. Please enter the correct 6-digit code."
                )
            }
            return
        }
        viewModelScope.launch {
            prefs.saveUserId(pending.id)
            _adminDistFilter.value = "ALL"
            _selectedTab.value = AppTab.HOME
            _authState.value = AuthUiState()
        }
    }

    fun resetLoginToContact() {
        _authState.update { it.copy(isOtpStage = false, otpInput = "", generatedOtp = null, pendingUser = null, errorMsg = null) }
    }

    fun quickSelectUserForOtp(user: UserEntity) {
        val otp = repository.generateSixDigitOtp()
        _authState.value = AuthUiState(
            contactInput = user.emailOrPhone,
            otpInput = "",
            generatedOtp = otp,
            pendingUser = user,
            isOtpStage = true
        )
    }

    fun logout() {
        viewModelScope.launch {
            prefs.saveUserId(null)
            _authState.value = AuthUiState()
            _selectedTab.value = AppTab.HOME
        }
    }

    // --- Duplicate Token Live Check ---
    fun checkTokenDuplicate(token: String) {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) {
            _duplicateCheckResult.value = null
            return
        }
        viewModelScope.launch {
            _duplicateCheckResult.value = repository.isTokenDuplicate(cleaned)
        }
    }

    fun resetDuplicateCheck() {
        _duplicateCheckResult.value = null
    }

    // --- Submit Locked Allocation Entry ---
    fun submitAllocation(
        targetDistributorId: String,
        targetDistributorName: String,
        beneficiaryName: String,
        contactNumber: String,
        tokenNumber: String,
        tokenPhotoUri: String,
        selectedGifts: List<GiftSelectionInput>,
        onSuccess: () -> Unit
    ) {
        val actor = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.submitLockedAllocation(
                    actor = actor,
                    targetDistributorId = targetDistributorId,
                    targetDistributorName = targetDistributorName,
                    beneficiaryName = beneficiaryName,
                    contactNumber = contactNumber,
                    tokenNumber = tokenNumber,
                    tokenPhotoUri = tokenPhotoUri,
                    selectedGifts = selectedGifts
                )
            ) {
                is RepoResult.Success -> {
                    _duplicateCheckResult.value = null
                    showMsg(
                        "Entry locked & added to Pending Queue (OTP: ${res.data.otpCode})",
                        "एंट्री लॉक हो गई व पेंडिंग कतार में जोड़ी गई (OTP: ${res.data.otpCode})"
                    )
                    _selectedQueueSubTab.value = 0
                    _selectedTab.value = AppTab.QUEUE
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    // --- Handover Distribution (OTP + Live Photo) ---
    fun completeDistribution(
        allocationId: String,
        enteredOtp: String,
        beneficiaryPhotoUri: String,
        onSuccess: () -> Unit
    ) {
        val actor = uiState.value.currentUser ?: return
        val isHi = uiState.value.language == AppLanguage.HINDI
        viewModelScope.launch {
            when (
                val res = repository.completeDistribution(
                    actor = actor,
                    allocationId = allocationId,
                    enteredOtp = enteredOtp,
                    beneficiaryPhotoUri = beneficiaryPhotoUri,
                    onRestockAlertCreated = { alert ->
                        NotificationHelper.postRestockAlert(getApplication(), alert, isHi)
                    }
                )
            ) {
                is RepoResult.Success -> {
                    showMsg(
                        "Distribution verified & complete! Stock decremented.",
                        "वितरण सत्यापित व पूर्ण! स्टॉक स्वतः कम हो गया।"
                    )
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    // --- Admin Override ---
    fun approveAdminOverride(
        allocationId: String,
        newName: String,
        newContact: String,
        reason: String,
        onSuccess: () -> Unit
    ) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.adminOverrideAllocation(
                    admin = admin,
                    allocationId = allocationId,
                    newBeneficiaryName = newName,
                    newContactNumber = newContact,
                    reason = reason
                )
            ) {
                is RepoResult.Success -> {
                    showMsg("Admin override saved & logged.", "एडमिन ओवरराइड सेव व लॉग में दर्ज।")
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    // --- Stock Update ---
    fun updateGiftStock(
        distributorId: String,
        distributorName: String,
        gift: GiftEntity,
        newQuantity: Int
    ) {
        val actor = uiState.value.currentUser ?: return
        val isHi = uiState.value.language == AppLanguage.HINDI
        viewModelScope.launch {
            when (
                val res = repository.updateStock(
                    actor = actor,
                    distributorId = distributorId,
                    distributorName = distributorName,
                    gift = gift,
                    newQuantity = newQuantity,
                    onRestockAlertCreated = { alert ->
                        NotificationHelper.postRestockAlert(getApplication(), alert, isHi)
                    }
                )
            ) {
                is RepoResult.Success -> showMsg(
                    "Stock updated to ${newQuantity.coerceAtLeast(0)} units.",
                    "स्टॉक अपडेट होकर ${newQuantity.coerceAtLeast(0)} यूनिट हुआ।"
                )
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    fun acknowledgeAlert(alertId: Long) {
        viewModelScope.launch { repository.acknowledgeAlert(alertId) }
    }

    // --- Admin Gift Catalog ---
    fun addGift(
        nameEn: String,
        nameHi: String,
        category: String,
        photoUri: String,
        lowThreshold: Int,
        onSuccess: () -> Unit
    ) {
        val admin = uiState.value.currentUser ?: return
        val distPairs = uiState.value.distributors.map { it.id to it.distributorName }
        viewModelScope.launch {
            when (
                val res = repository.addGift(
                    admin = admin,
                    nameEn = nameEn,
                    nameHi = nameHi,
                    category = category,
                    photoUri = photoUri,
                    lowStockThreshold = lowThreshold,
                    distributorIds = distPairs
                )
            ) {
                is RepoResult.Success -> {
                    showMsg(
                        "New gift added with initial stock = 0.",
                        "नया गिफ़्ट जोड़ा गया (शुरुआती स्टॉक: 0)।"
                    )
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    fun removeGift(gift: GiftEntity) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.removeGift(admin, gift)) {
                is RepoResult.Success -> showMsg("Gift removed from catalog.", "गिफ़्ट कैटलॉग से हटाया गया।")
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    // --- Admin User Management ---
    fun addUser(
        name: String,
        contact: String,
        role: UserRole,
        assignedDistributorId: String,
        assignedDistributorName: String,
        onSuccess: () -> Unit
    ) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.addUser(
                    admin = admin,
                    name = name,
                    emailOrPhone = contact,
                    role = role,
                    assignedDistributorId = assignedDistributorId,
                    assignedDistributorName = assignedDistributorName
                )
            ) {
                is RepoResult.Success -> {
                    showMsg("Team member added.", "नया टीम सदस्य जोड़ा गया।")
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    fun toggleBlockUser(target: UserEntity) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.toggleBlockUser(admin, target)) {
                is RepoResult.Success -> showMsg("User status updated.", "यूज़र स्थिति अपडेट हुई।")
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    fun changeUserRole(target: UserEntity, newRole: UserRole) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.changeUserRole(admin, target, newRole)) {
                is RepoResult.Success -> showMsg("User role updated.", "यूज़र का रोल अपडेट हुआ।")
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    // --- Admin APK / Google Drive Link ---
    fun updateAppConfig(
        version: String,
        driveApkUrl: String,
        notesHi: String,
        notesEn: String,
        onSuccess: () -> Unit
    ) {
        val admin = uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.updateAppConfig(
                    admin = admin,
                    version = version,
                    driveApkUrl = driveApkUrl,
                    notesHi = notesHi,
                    notesEn = notesEn
                )
            ) {
                is RepoResult.Success -> {
                    showMsg("System update link saved.", "सिस्टम अपडेट लिंक सेव हो गया।")
                    onSuccess()
                }
                is RepoResult.Error -> showMsg(res.messageEn, res.messageHi, isError = true)
            }
        }
    }

    fun notifyMessage(msg: String, isError: Boolean = false) {
        _snackbar.value = msg to isError
    }

    private data class Quint<A, B, C, D, E>(val first: A, val lang: B, val userId: C, val tab: D, val queueSubTab: E)
    private data class DataBundle(
        val users: List<UserEntity>,
        val gifts: List<GiftEntity>,
        val stocks: List<GiftStockEntity>,
        val allocations: List<AllocationWithItems>,
        val logs: List<TransactionLogEntity>
    )
    private data class MetaBundle(
        val alerts: List<RestockAlertEntity>,
        val config: AppConfigEntity?,
        val adminDistFilter: String,
        val auth: AuthUiState,
        val snack: Pair<String, Boolean>?
    )
}
