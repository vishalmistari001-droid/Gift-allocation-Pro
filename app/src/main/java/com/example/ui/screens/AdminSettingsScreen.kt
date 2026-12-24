package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserEntity
import com.example.data.local.UserRole
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.RoleBadge
import com.example.ui.components.WarningBanner
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.MainUiState

@Composable
fun AdminSettingsScreen(
    uiState: MainUiState,
    onSetLanguage: (AppLanguage) -> Unit,
    onAddUser: (name: String, contact: String, role: UserRole, distId: String, distName: String, onSuccess: () -> Unit) -> Unit,
    onToggleBlockUser: (UserEntity) -> Unit,
    onUpdateAppConfig: (version: String, url: String, notesHi: String, notesEn: String, onSuccess: () -> Unit) -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isHindi = uiState.language == AppLanguage.HINDI
    val user = uiState.currentUser ?: return
    val isAdmin = user.userRole == UserRole.ADMIN
    val context = LocalContext.current

    var showAddUserDialog by remember { mutableStateOf(false) }
    var showEditUpdateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Account Header with Mandatory Brand Logo
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BrandLogoMark(size = 54.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(user.emailOrPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                RoleBadge(role = user.userRole)
                                Text(user.distributorName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // RULE #13: Hindi / English Language Switcher
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = uiState.language == AppLanguage.HINDI,
                                onClick = { onSetLanguage(AppLanguage.HINDI) },
                                label = { Text("हिंदी (Hindi)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_hindi_chip")
                            )
                            FilterChip(
                                selected = uiState.language == AppLanguage.ENGLISH,
                                onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                                label = { Text("English") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_english_chip")
                            )
                        }
                    }
                }
            }

            // RULE #18 & #19: APK Build & Google Drive Direct Update Link (Admin Configurable)
            item {
                val cfg = uiState.appConfig
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("system_update_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.systemUpdateTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(strings.systemUpdateSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "v${cfg.appVersion}",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = strings.driveApkLinkLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = cfg.driveApkUrl,
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val notes = if (isHindi) cfg.releaseNotesHi else cfg.releaseNotesEn
                                if (notes.isNotBlank()) {
                                    Text(
                                        text = notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cfg.driveApkUrl))
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        onNotify(strings.invalidLinkError, true)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_apk_link_btn")
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.openDownloadBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("GiftPro APK", cfg.driveApkUrl))
                                    onNotify(strings.linkCopiedMsg, false)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyLinkBtn, modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Gift Allocation Pro v${cfg.appVersion} APK (Google Drive): ${cfg.driveApkUrl}")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareLinkBtn))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = strings.shareLinkBtn, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (isAdmin) {
                            OutlinedButton(
                                onClick = { showEditUpdateDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("configure_update_link_btn")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.configureUpdateBtn)
                            }
                        }
                    }
                }
            }

            // RULE #14: User Management (Admin Only!)
            if (isAdmin) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.userManagementTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { showAddUserDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_user_btn")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addUserBtn)
                        }
                    }
                }

                items(uiState.allUsers, key = { it.id }) { member ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (member.isBlocked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(member.name.substringBefore(" /"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(member.emailOrPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RoleBadge(role = member.userRole)
                                    Text(
                                        text = if (member.isBlocked) strings.blockedBadge else strings.activeBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (member.isBlocked) MaterialTheme.colorScheme.error else BrandEmerald
                                    )
                                }
                            }
                            if (member.id != user.id) {
                                OutlinedButton(
                                    onClick = { onToggleBlockUser(member) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (member.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (member.isBlocked) strings.unblockUserBtn else strings.blockUserBtn)
                                }
                            }
                        }
                    }
                }
            }

            // Local Storage Honesty Note
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(strings.localStorageNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Logout
            item {
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.logoutBtn)
                }
                Spacer(Modifier.padding(bottom = 16.dp))
            }
        }
    }

    // Add Team Member Dialog
    if (showAddUserDialog) {
        var name by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.EMPLOYEE) }
        var distId by remember { mutableStateOf(uiState.distributors.firstOrNull()?.id ?: "dist_north") }
        val distName = uiState.distributors.firstOrNull { it.id == distId }?.distributorName ?: "Zone"

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text(strings.addUserTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.userNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it },
                        label = { Text(strings.emailOrPhoneLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(strings.selectRoleLabel, style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UserRole.entries) { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = {
                                    Text(
                                        when (r) {
                                            UserRole.ADMIN -> strings.roleAdmin
                                            UserRole.DISTRIBUTOR -> strings.roleDistributor
                                            UserRole.EMPLOYEE -> strings.roleEmployee
                                        }
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (role == UserRole.EMPLOYEE && uiState.distributors.isNotEmpty()) {
                        Text(strings.assignDistributorLabel, style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(uiState.distributors, key = { it.id }) { dist ->
                                FilterChip(
                                    selected = distId == dist.id,
                                    onClick = { distId = dist.id },
                                    label = { Text(dist.distributorName) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddUser(name, contact, role, distId, distName) {
                            showAddUserDialog = false
                        }
                    },
                    enabled = name.isNotBlank() && contact.isNotBlank()
                ) {
                    Text(strings.saveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) { Text(strings.cancelBtn) }
            }
        )
    }

    // Admin Configure Google Drive APK Update Link Dialog
    if (showEditUpdateDialog) {
        var version by remember { mutableStateOf(uiState.appConfig.appVersion) }
        var url by remember { mutableStateOf(uiState.appConfig.driveApkUrl) }
        var notesHi by remember { mutableStateOf(uiState.appConfig.releaseNotesHi) }
        var notesEn by remember { mutableStateOf(uiState.appConfig.releaseNotesEn) }
        var linkErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditUpdateDialog = false },
            title = { Text(strings.configureUpdateBtn) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it },
                        label = { Text(strings.currentVersionLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it; linkErr = null },
                        label = { Text(strings.driveApkLinkLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesHi,
                        onValueChange = { notesHi = it },
                        label = { Text("${strings.releaseNotesLabel} (हिंदी)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesEn,
                        onValueChange = { notesEn = it },
                        label = { Text("${strings.releaseNotesLabel} (EN)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    linkErr?.let { WarningBanner(it, isError = true) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!url.trim().startsWith("https://")) {
                            linkErr = strings.invalidLinkError
                        } else {
                            onUpdateAppConfig(version, url, notesHi, notesEn) {
                                showEditUpdateDialog = false
                            }
                        }
                    }
                ) {
                    Text(strings.saveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditUpdateDialog = false }) { Text(strings.cancelBtn) }
            }
        )
    }
}
