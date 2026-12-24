package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AllocationStatus
import com.example.data.local.AllocationWithItems
import com.example.data.local.TransactionLogEntity
import com.example.data.local.UserRole
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.GiftPhotoView
import com.example.ui.components.LivePhotoCaptureCard
import com.example.ui.components.LockBadge
import com.example.ui.components.RoleBadge
import com.example.ui.components.WarningBanner
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistributionQueueScreen(
    uiState: MainUiState,
    onSelectSubTab: (Int) -> Unit,
    onCompleteDistribution: (allocationId: String, enteredOtp: String, beneficiaryPhotoUri: String, onSuccess: () -> Unit) -> Unit,
    onAdminOverride: (allocationId: String, newName: String, newContact: String, reason: String, onSuccess: () -> Unit) -> Unit,
    onShowError: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isHindi = uiState.language == AppLanguage.HINDI
    val user = uiState.currentUser ?: return
    val isAdmin = user.userRole == UserRole.ADMIN
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var handoverTarget by remember { mutableStateOf<AllocationWithItems?>(null) }
    var overrideTarget by remember { mutableStateOf<AllocationWithItems?>(null) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val filteredPending = remember(uiState.pendingAllocations, searchQuery) {
        if (searchQuery.isBlank()) uiState.pendingAllocations
        else uiState.pendingAllocations.filter {
            it.allocation.beneficiaryName.contains(searchQuery, true) ||
                it.allocation.contactNumber.contains(searchQuery, true) ||
                it.allocation.tokenNumber.contains(searchQuery, true)
        }
    }

    val filteredDistributed = remember(uiState.distributedAllocations, searchQuery) {
        if (searchQuery.isBlank()) uiState.distributedAllocations
        else uiState.distributedAllocations.filter {
            it.allocation.beneficiaryName.contains(searchQuery, true) ||
                it.allocation.contactNumber.contains(searchQuery, true) ||
                it.allocation.tokenNumber.contains(searchQuery, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = uiState.selectedQueueSubTab) {
            Tab(
                selected = uiState.selectedQueueSubTab == 0,
                onClick = { onSelectSubTab(0) },
                text = { Text("${strings.tabPending} (${uiState.pendingAllocations.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("queue_tab_pending")
            )
            Tab(
                selected = uiState.selectedQueueSubTab == 1,
                onClick = { onSelectSubTab(1) },
                text = { Text("${strings.tabDistributed} (${uiState.distributedAllocations.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("queue_tab_distributed")
            )
            Tab(
                selected = uiState.selectedQueueSubTab == 2,
                onClick = { onSelectSubTab(2) },
                text = { Text(strings.tabAuditLog, maxLines = 1) },
                modifier = Modifier.testTag("queue_tab_logs")
            )
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.selectedQueueSubTab != 2) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchHint) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                when (uiState.selectedQueueSubTab) {
                    0 -> {
                        if (filteredPending.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Rounded.PendingActions,
                                    title = strings.emptyPendingTitle,
                                    subtitle = strings.emptyPendingSubtitle
                                )
                            }
                        } else {
                            items(filteredPending, key = { it.allocation.id }) { item ->
                                AllocationCard(
                                    entry = item,
                                    isHindi = isHindi,
                                    isAdmin = isAdmin,
                                    formattedDate = dateFormatter.format(Date(item.allocation.createdAt)),
                                    onHandoverClick = { handoverTarget = item },
                                    onOverrideClick = { overrideTarget = item }
                                )
                            }
                        }
                    }

                    1 -> {
                        if (filteredDistributed.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Rounded.CheckCircle,
                                    title = strings.emptyDistributedTitle,
                                    subtitle = strings.emptyDistributedSubtitle
                                )
                            }
                        } else {
                            items(filteredDistributed, key = { it.allocation.id }) { item ->
                                AllocationCard(
                                    entry = item,
                                    isHindi = isHindi,
                                    isAdmin = isAdmin,
                                    formattedDate = dateFormatter.format(
                                        Date(item.allocation.distributedAt.takeIf { it > 0 } ?: item.allocation.createdAt)
                                    ),
                                    onHandoverClick = null,
                                    onOverrideClick = { overrideTarget = item }
                                )
                            }
                        }
                    }

                    else -> {
                        if (uiState.visibleLogs.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Rounded.History,
                                    title = strings.emptyLogsTitle,
                                    subtitle = ""
                                )
                            }
                        } else {
                            items(uiState.visibleLogs, key = { it.id }) { log ->
                                AuditLogCard(
                                    log = log,
                                    isHindi = isHindi,
                                    formattedDate = dateFormatter.format(Date(log.timestamp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Handover Verification Bottom Sheet (RULE #8: OTP + Live Beneficiary Photo Mandatory!)
    handoverTarget?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var enteredOtp by remember(target.allocation.id) { mutableStateOf("") }
        var otpVerified by remember(target.allocation.id) { mutableStateOf(false) }
        var beneficiaryPhotoUri by remember(target.allocation.id) { mutableStateOf("") }
        var sheetError by remember(target.allocation.id) { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { handoverTarget = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = BrandEmerald)
                    Text(strings.handoverTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(strings.handoverSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${target.allocation.beneficiaryName} · #${target.allocation.tokenNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = target.items.joinToString(" • ") {
                                "${if (isHindi) it.giftNameHi else it.giftNameEn} ×${it.quantity}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Step 1: Beneficiary OTP Verification
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (otpVerified) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.step1OtpTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(strings.beneficiaryOtpCodeLabel, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = target.allocation.otpCode,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    letterSpacing = 4.sp
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareText = if (isHindi) {
                                        "Gift Allocation Pro सत्यापन OTP: ${target.allocation.otpCode} (टोकन #${target.allocation.tokenNumber}, ${target.allocation.beneficiaryName})"
                                    } else {
                                        "Gift Allocation Pro Handover OTP: ${target.allocation.otpCode} (Token #${target.allocation.tokenNumber}, ${target.allocation.beneficiaryName})"
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, strings.shareOtpBtn))
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.shareOtpBtn)
                            }
                        }

                        if (!otpVerified) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = enteredOtp,
                                    onValueChange = {
                                        enteredOtp = it.filter { ch -> ch.isDigit() }.take(6)
                                        sheetError = null
                                    },
                                    label = { Text(strings.enterBeneficiaryOtpLabel) },
                                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("handover_otp_input")
                                )
                                Button(
                                    onClick = {
                                        if (enteredOtp == target.allocation.otpCode) {
                                            otpVerified = true
                                            sheetError = null
                                        } else {
                                            sheetError = strings.errorInvalidOtp
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("handover_verify_otp_btn")
                                ) {
                                    Text(strings.verifyOtpBtn)
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BrandEmerald)
                                Text(strings.otpVerifiedSuccess, fontWeight = FontWeight.Bold, color = BrandEmerald)
                            }
                        }
                    }
                }

                // Step 2: Live Beneficiary Photo
                LivePhotoCaptureCard(
                    title = strings.step2BeneficiaryPhotoTitle,
                    subtitle = strings.beneficiaryPhotoRequired,
                    photoUri = beneficiaryPhotoUri,
                    filePrefix = "beneficiary_${target.allocation.tokenNumber}",
                    allowGallery = false,
                    onPhotoCaptured = { uri ->
                        beneficiaryPhotoUri = uri
                        sheetError = null
                    },
                    onError = onShowError,
                    testTagPrefix = "beneficiary_photo"
                )

                AnimatedVisibility(visible = sheetError != null) {
                    sheetError?.let { WarningBanner(it, isError = true) }
                }

                Button(
                    onClick = {
                        when {
                            !otpVerified -> sheetError = strings.errorInvalidOtp
                            beneficiaryPhotoUri.isBlank() -> sheetError = strings.beneficiaryPhotoRequired
                            else -> onCompleteDistribution(
                                target.allocation.id,
                                enteredOtp,
                                beneficiaryPhotoUri
                            ) {
                                handoverTarget = null
                            }
                        }
                    },
                    enabled = otpVerified && beneficiaryPhotoUri.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("complete_distribution_btn")
                ) {
                    Text(strings.completeDistributionBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // RULE #17: Admin Override Dialog (Only accessible by Admin!)
    overrideTarget?.let { target ->
        var newName by remember(target.allocation.id) { mutableStateOf(target.allocation.beneficiaryName) }
        var newContact by remember(target.allocation.id) { mutableStateOf(target.allocation.contactNumber) }
        var reason by remember(target.allocation.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { overrideTarget = null },
            icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
            title = { Text(strings.overrideDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.overrideDialogDesc, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(strings.beneficiaryNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newContact,
                        onValueChange = { newContact = it.filter { ch -> ch.isDigit() }.take(10) },
                        label = { Text(strings.contactNumberLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(strings.overrideReasonLabel) },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("override_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminOverride(target.allocation.id, newName, newContact, reason) {
                            overrideTarget = null
                        }
                    },
                    enabled = newName.isNotBlank() && newContact.length >= 10 && reason.trim().length >= 4,
                    modifier = Modifier.testTag("override_approve_btn")
                ) {
                    Text(strings.overrideApproveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { overrideTarget = null }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }
}

@Composable
private fun AllocationCard(
    entry: AllocationWithItems,
    isHindi: Boolean,
    isAdmin: Boolean,
    formattedDate: String,
    onHandoverClick: (() -> Unit)?,
    onOverrideClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val a = entry.allocation
    val isPending = a.allocationStatus == AllocationStatus.PENDING

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("allocation_card_${a.tokenNumber}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isPending) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "#${a.tokenNumber}",
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isPending) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (a.isOverridden) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = strings.overriddenBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    LockBadge()
                }
            }

            // Beneficiary Details + Token / Beneficiary Photos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                GiftPhotoView(
                    photoUri = a.tokenPhotoUri,
                    contentDescription = "Token photo #${a.tokenNumber}",
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                if (a.beneficiaryPhotoUri.isNotBlank()) {
                    GiftPhotoView(
                        photoUri = a.beneficiaryPhotoUri,
                        contentDescription = "Beneficiary live photo",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(a.beneficiaryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(a.contactNumber, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono)
                    }
                    Text(
                        text = "${a.distributorName} · $formattedDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Multi-Gift List
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = entry.items.joinToString("  •  ") {
                        "${if (isHindi) it.giftNameHi else it.giftNameEn} ×${it.quantity}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Transparent Actor Info (Rule #12)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${strings.actorCreatedLabel} ${a.createdByName} (${a.createdByRole})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (a.distributedByName.isNotBlank()) {
                    Text(
                        text = "${strings.actorDistributedLabel} ${a.distributedByName} (${a.distributedByRole})",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (a.overrideReason.isNotBlank()) {
                    Text(
                        text = "Override (${a.overrideApprovedBy}): ${a.overrideReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onHandoverClick != null && isPending) {
                    Button(
                        onClick = onHandoverClick,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandAmber),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("verify_distribute_btn_${a.tokenNumber}")
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.verifyAndDistributeBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onOverrideClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_override_btn_${a.tokenNumber}")
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.adminOverrideBtn, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditLogCard(
    log: TransactionLogEntity,
    isHindi: Boolean,
    formattedDate: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoleBadge(role = UserRole.fromKey(log.actorRole))
                    Text(
                        text = log.actorName.substringBefore(" /"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = buildString {
                        append(log.actionType.replace("_", " "))
                        if (log.tokenNumber.isNotBlank()) append(" · #${log.tokenNumber}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                text = if (isHindi) log.detailsHi else log.detailsEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EmptyStateBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(56.dp)
        )
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
