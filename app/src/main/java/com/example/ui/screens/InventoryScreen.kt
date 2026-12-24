package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GiftEntity
import com.example.data.local.UserRole
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.GiftPhotoView
import com.example.ui.components.LivePhotoCaptureCard
import com.example.ui.components.StockStatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.viewmodel.GiftWithStock
import com.example.ui.viewmodel.MainUiState

@Composable
fun InventoryScreen(
    uiState: MainUiState,
    onSelectAdminDistributor: (String) -> Unit,
    onUpdateStock: (distributorId: String, distributorName: String, gift: GiftEntity, newQuantity: Int) -> Unit,
    onAddGift: (nameEn: String, nameHi: String, category: String, photoUri: String, lowThreshold: Int, onSuccess: () -> Unit) -> Unit,
    onRemoveGift: (GiftEntity) -> Unit,
    onAcknowledgeAlert: (Long) -> Unit,
    onShowError: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isHindi = uiState.language == AppLanguage.HINDI
    val user = uiState.currentUser ?: return
    val isAdmin = user.userRole == UserRole.ADMIN
    val canManageStock = user.userRole != UserRole.EMPLOYEE

    var stockEditTarget by remember { mutableStateOf<GiftWithStock?>(null) }
    var showAddGiftDialog by remember { mutableStateOf(false) }
    var deleteGiftTarget by remember { mutableStateOf<GiftEntity?>(null) }

    val activeAlerts = remember(uiState.visibleAlerts) {
        uiState.visibleAlerts.filter { !it.isAcknowledged }
    }

    // For Admin updating stock when "ALL" is selected, default to first distributor hub
    val targetEditDistId = if (isAdmin && uiState.adminDistributorFilterId == "ALL") {
        uiState.distributors.firstOrNull()?.id ?: "dist_north"
    } else if (isAdmin) {
        uiState.adminDistributorFilterId
    } else {
        user.distributorId
    }
    val targetEditDistName = if (isAdmin) {
        uiState.distributors.firstOrNull { it.id == targetEditDistId }?.distributorName ?: "Zone"
    } else {
        user.distributorName
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.inventoryTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.inventorySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isAdmin) {
                        Button(
                            onClick = { showAddGiftDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_gift_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addGiftBtn, maxLines = 1)
                        }
                    }
                }
            }

            // Admin Distributor Zone Filter
            if (isAdmin && uiState.distributors.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = uiState.adminDistributorFilterId == "ALL",
                                onClick = { onSelectAdminDistributor("ALL") },
                                label = { Text(strings.allDistributors) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        items(uiState.distributors, key = { it.id }) { dist ->
                            FilterChip(
                                selected = uiState.adminDistributorFilterId == dist.id,
                                onClick = { onSelectAdminDistributor(dist.id) },
                                label = { Text(dist.distributorName) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Active Automated Restock Alerts
            if (activeAlerts.isNotEmpty()) {
                item {
                    Text(
                        text = strings.restockAlertsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                items(activeAlerts, key = { "alert_${it.id}" }) { alert ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) alert.giftNameHi else alert.giftNameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "${alert.distributorName} · ${strings.stockLabel}: ${alert.currentStock} / ${alert.threshold}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            TextButton(
                                onClick = { onAcknowledgeAlert(alert.id) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.acknowledgeAlertBtn)
                            }
                        }
                    }
                }
            }

            // Gift Stock Cards
            items(uiState.visibleStockList, key = { "${it.distributorId}_${it.gift.id}" }) { row ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GiftPhotoView(
                                photoUri = row.gift.photoUri,
                                contentDescription = if (isHindi) row.gift.nameHi else row.gift.nameEn,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isHindi) row.gift.nameHi else row.gift.nameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.gift.category} · ${row.distributorName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StockStatusPill(quantity = row.quantity, threshold = row.gift.lowStockThreshold)
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { deleteGiftTarget = row.gift },
                                    modifier = Modifier.testTag("remove_gift_btn_${row.gift.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = strings.deleteBtn,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        if (canManageStock) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Last: ${row.updatedByName.substringBefore(" /")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { stockEditTarget = row },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("update_stock_btn_${row.gift.id}")
                                ) {
                                    Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.updateStockBtn)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Update Stock Dialog
    stockEditTarget?.let { target ->
        val distIdForSave = if (target.distributorId == "ALL") targetEditDistId else target.distributorId
        val distNameForSave = if (target.distributorId == "ALL") targetEditDistName else target.distributorName
        val currentQtyForDist = uiState.allStock.firstOrNull {
            it.distributorId == distIdForSave && it.giftId == target.gift.id
        }?.quantity ?: 0

        var inputQty by remember(target.gift.id, distIdForSave) { mutableStateOf("") }
        var isAddMode by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { stockEditTarget = null },
            title = { Text(strings.adjustStockTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${if (isHindi) target.gift.nameHi else target.gift.nameEn}\n$distNameForSave · ${strings.stockLabel}: $currentQtyForDist",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isAddMode,
                            onClick = { isAddMode = true },
                            label = { Text(strings.addQuantityLabel) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !isAddMode,
                            onClick = { isAddMode = false },
                            label = { Text(strings.setExactStockLabel) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    OutlinedTextField(
                        value = inputQty,
                        onValueChange = { inputQty = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text(strings.quantityLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_quantity_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = inputQty.toIntOrNull() ?: return@Button
                        val nextQty = if (isAddMode) currentQtyForDist + parsed else parsed
                        onUpdateStock(distIdForSave, distNameForSave, target.gift, nextQty)
                        stockEditTarget = null
                    },
                    enabled = inputQty.isNotBlank(),
                    modifier = Modifier.testTag("stock_save_confirm_btn")
                ) {
                    Text(strings.saveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { stockEditTarget = null }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    // Admin Add New Gift Catalog Dialog (Mandatory photo + initial stock = 0!)
    if (showAddGiftDialog) {
        var nameEn by remember { mutableStateOf("") }
        var nameHi by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Corporate") }
        var thresholdText by remember { mutableStateOf("5") }
        var photoUri by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddGiftDialog = false },
            title = { Text(strings.addGiftTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.initialStockZeroNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it; err = null },
                        label = { Text(strings.giftNameEnLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nameHi,
                        onValueChange = { nameHi = it; err = null },
                        label = { Text(strings.giftNameHiLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(strings.giftCategoryLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(strings.lowThresholdLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LivePhotoCaptureCard(
                        title = strings.giftPhotoRequired,
                        subtitle = strings.initialStockZeroNote,
                        photoUri = photoUri,
                        filePrefix = "gift_catalog",
                        allowGallery = true,
                        onPhotoCaptured = { photoUri = it; err = null },
                        onError = onShowError,
                        testTagPrefix = "add_gift_photo"
                    )
                    err?.let { WarningBanner(it, isError = true) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            nameEn.isBlank() -> err = strings.giftNameEnLabel
                            photoUri.isBlank() -> err = strings.giftPhotoRequired
                            else -> onAddGift(
                                nameEn,
                                nameHi,
                                category,
                                photoUri,
                                thresholdText.toIntOrNull() ?: 5
                            ) {
                                showAddGiftDialog = false
                            }
                        }
                    }
                ) {
                    Text(strings.saveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddGiftDialog = false }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }

    // Admin Delete Gift Confirmation
    deleteGiftTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteGiftTarget = null },
            title = { Text(strings.removeGiftConfirmTitle) },
            text = { Text("${strings.removeGiftConfirmDesc}\n\n${if (isHindi) target.nameHi else target.nameEn}") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveGift(target)
                        deleteGiftTarget = null
                    }
                ) {
                    Text(strings.deleteBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteGiftTarget = null }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }
}
