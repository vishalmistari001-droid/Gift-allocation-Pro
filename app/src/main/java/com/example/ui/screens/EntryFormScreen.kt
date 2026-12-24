package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.UserRole
import com.example.data.repository.GiftSelectionInput
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.GiftPhotoView
import com.example.ui.components.LivePhotoCaptureCard
import com.example.ui.components.QuantityStepper
import com.example.ui.components.StockStatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.MainUiState

@Composable
fun EntryFormScreen(
    uiState: MainUiState,
    isTokenDuplicate: Boolean?,
    onCheckTokenDuplicate: (String) -> Unit,
    onResetDuplicateCheck: () -> Unit,
    onSubmitEntry: (
        targetDistributorId: String,
        targetDistributorName: String,
        beneficiaryName: String,
        contactNumber: String,
        tokenNumber: String,
        tokenPhotoUri: String,
        selectedGifts: List<GiftSelectionInput>,
        onSuccess: () -> Unit
    ) -> Unit,
    onShowError: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isHindi = uiState.language == AppLanguage.HINDI
    val user = uiState.currentUser ?: return
    val isAdmin = user.userRole == UserRole.ADMIN

    var beneficiaryName by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }
    var tokenNumber by remember { mutableStateOf("") }
    var tokenPhotoUri by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val defaultDist = remember(user.id, uiState.distributors) {
        if (isAdmin) uiState.distributors.firstOrNull() else null
    }
    var selectedDistributorId by remember(user.id, uiState.distributors) {
        mutableStateOf(
            if (isAdmin) defaultDist?.id ?: "dist_north" else user.distributorId
        )
    }
    val selectedDistributorName = remember(selectedDistributorId, uiState.distributors, user) {
        if (isAdmin) {
            uiState.distributors.firstOrNull { it.id == selectedDistributorId }?.distributorName ?: "Zone"
        } else {
            user.distributorName
        }
    }

    // Multi-gift selection map: giftId -> qty
    val selectedQuantities = remember { mutableStateMapOf<String, Int>() }

    // Available stock for the selected distributor zone
    val stockForZone = remember(selectedDistributorId, uiState.allGifts, uiState.allStock) {
        uiState.allGifts.associate { gift ->
            val qty = uiState.allStock.firstOrNull {
                it.distributorId == selectedDistributorId && it.giftId == gift.id
            }?.quantity ?: 0
            gift.id to qty
        }
    }

    LaunchedEffect(tokenNumber) {
        if (tokenNumber.isNotBlank()) {
            onCheckTokenDuplicate(tokenNumber)
        } else {
            onResetDuplicateCheck()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = strings.entryFormTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.entryFormSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Admin can pick target distributor hub
            if (isAdmin && uiState.distributors.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.distributorLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.distributors, key = { it.id }) { dist ->
                                FilterChip(
                                    selected = selectedDistributorId == dist.id,
                                    onClick = { selectedDistributorId = dist.id },
                                    label = { Text(dist.distributorName) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Mandatory Beneficiary Data Inputs
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = beneficiaryName,
                            onValueChange = {
                                beneficiaryName = it
                                formError = null
                            },
                            label = { Text(strings.beneficiaryNameLabel) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_name_input")
                        )

                        OutlinedTextField(
                            value = contactNumber,
                            onValueChange = {
                                contactNumber = it.filter { ch -> ch.isDigit() }.take(10)
                                formError = null
                            },
                            label = { Text(strings.contactNumberLabel) },
                            leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_phone_input")
                        )

                        OutlinedTextField(
                            value = tokenNumber,
                            onValueChange = {
                                tokenNumber = it.uppercase().take(20)
                                formError = null
                            },
                            label = { Text(strings.tokenNumberLabel) },
                            leadingIcon = { Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null) },
                            singleLine = true,
                            isError = isTokenDuplicate == true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_token_input")
                        )

                        // Real-time Duplicate Token Check Alert
                        AnimatedVisibility(visible = isTokenDuplicate != null && tokenNumber.isNotBlank()) {
                            if (isTokenDuplicate == true) {
                                WarningBanner(text = strings.tokenDuplicateWarning, isError = true)
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = BrandEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = strings.tokenUniqueOk,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        // RULE #7: Live Token Photo Immediately After Token Number!
                        LivePhotoCaptureCard(
                            title = strings.tokenPhotoTitle,
                            subtitle = strings.tokenPhotoRequired,
                            photoUri = tokenPhotoUri,
                            filePrefix = "token_${tokenNumber.ifBlank { "entry" }}",
                            allowGallery = false,
                            onPhotoCaptured = { uri ->
                                tokenPhotoUri = uri
                                formError = null
                            },
                            onError = onShowError,
                            testTagPrefix = "token_photo"
                        )
                    }
                }
            }

            // RULE #9: Multi-Gift Selection with Quantity Inputs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.selectGiftsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.selectGiftsHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(uiState.allGifts, key = { it.id }) { gift ->
                val qtySelected = selectedQuantities[gift.id] ?: 0
                val isSelected = qtySelected > 0
                val availableStock = stockForZone[gift.id] ?: 0

                Card(
                    onClick = {
                        if (isSelected) selectedQuantities.remove(gift.id)
                        else selectedQuantities[gift.id] = 1
                        formError = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("select_gift_card_${gift.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    if (checked) selectedQuantities[gift.id] = 1
                                    else selectedQuantities.remove(gift.id)
                                    formError = null
                                }
                            )
                            GiftPhotoView(
                                photoUri = gift.photoUri,
                                contentDescription = if (isHindi) gift.nameHi else gift.nameEn,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isHindi) gift.nameHi else gift.nameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                StockStatusPill(quantity = availableStock, threshold = gift.lowStockThreshold)
                            }
                        }

                        AnimatedVisibility(visible = isSelected) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.quantityLabel,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    QuantityStepper(
                                        quantity = qtySelected,
                                        minVal = 1,
                                        onDecrement = {
                                            if (qtySelected > 1) selectedQuantities[gift.id] = qtySelected - 1
                                        },
                                        onIncrement = {
                                            selectedQuantities[gift.id] = qtySelected + 1
                                        }
                                    )
                                }

                                if (availableStock == 0) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = strings.stockZeroWarning,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                } else if (qtySelected > availableStock) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = strings.insufficientStockWarning,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected summary + Permanent Lock Notice
            item {
                val chosenList = uiState.allGifts.mapNotNull { gift ->
                    val q = selectedQuantities[gift.id] ?: 0
                    if (q > 0) GiftSelectionInput(gift, q) else null
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (chosenList.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = strings.selectedGiftsSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = chosenList.joinToString(" • ") {
                                        "${if (isHindi) it.gift.nameHi else it.gift.nameEn} ×${it.quantity}"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    // Permanent Lock Warning
                    WarningBanner(text = strings.lockWarningBanner, isError = false)

                    AnimatedVisibility(visible = formError != null) {
                        formError?.let { WarningBanner(it, isError = true) }
                    }

                    Button(
                        onClick = {
                            when {
                                beneficiaryName.trim().isEmpty() -> formError = strings.validationRequiredName
                                contactNumber.trim().length < 10 -> formError = strings.validationRequiredPhone
                                tokenNumber.trim().isEmpty() -> formError = strings.validationRequiredToken
                                isTokenDuplicate == true -> formError = strings.tokenDuplicateWarning
                                tokenPhotoUri.isBlank() -> formError = strings.validationRequiredTokenPhoto
                                chosenList.isEmpty() -> formError = strings.validationRequiredGift
                                else -> {
                                    onSubmitEntry(
                                        selectedDistributorId,
                                        selectedDistributorName,
                                        beneficiaryName,
                                        contactNumber,
                                        tokenNumber,
                                        tokenPhotoUri,
                                        chosenList
                                    ) {
                                        beneficiaryName = ""
                                        contactNumber = ""
                                        tokenNumber = ""
                                        tokenPhotoUri = ""
                                        selectedQuantities.clear()
                                        formError = null
                                    }
                                }
                            }
                        },
                        enabled = isTokenDuplicate != true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("submit_lock_entry_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.submitLockBtn, style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
