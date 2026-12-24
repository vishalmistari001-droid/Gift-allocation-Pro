package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.LanguageTogglePill
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DistributionQueueScreen
import com.example.ui.screens.EntryFormScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.GiftAllocationTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GiftAllocationProApp()
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftAllocationProApp(vm: MainViewModel = viewModel()) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val isTokenDuplicate by vm.isTokenDuplicate.collectAsStateWithLifecycle()
    val appStrings = remember(uiState.language) { stringsFor(uiState.language) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    GiftAllocationTheme(isHindi = uiState.language == AppLanguage.HINDI) {
        CompositionLocalProvider(LocalAppStrings provides appStrings) {
            if (!uiState.isReady) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BrandLogoMark(size = 72.dp)
                        CircularProgressIndicator()
                    }
                }
                return@CompositionLocalProvider
            }

            if (uiState.currentUser == null) {
                LoginScreen(
                    authState = uiState.authState,
                    language = uiState.language,
                    demoUsers = uiState.allUsers,
                    onToggleLanguage = vm::toggleLanguage,
                    onContactChanged = vm::onContactInputChanged,
                    onOtpChanged = vm::onOtpInputChanged,
                    onSendOtp = vm::sendLoginOtp,
                    onVerifyOtp = vm::verifyLoginOtp,
                    onChangeContact = vm::resetLoginToContact,
                    onQuickSelectUser = vm::quickSelectUserForOtp
                )
                return@CompositionLocalProvider
            }

            // Handle system Back button on secondary tabs
            if (uiState.selectedTab != AppTab.HOME) {
                BackHandler {
                    vm.selectTab(AppTab.HOME)
                }
            }

            val destinations = listOf(
                NavDestination(AppTab.HOME, appStrings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
                NavDestination(AppTab.ENTRY, appStrings.navEntry, Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
                NavDestination(
                    AppTab.QUEUE,
                    appStrings.navQueue,
                    Icons.Rounded.Assignment,
                    Icons.Outlined.Assignment,
                    badgeCount = uiState.pendingAllocations.size
                ),
                NavDestination(
                    AppTab.INVENTORY,
                    appStrings.navInventory,
                    Icons.Rounded.Inventory2,
                    Icons.Outlined.Inventory2,
                    badgeCount = uiState.activeAlertCount
                ),
                NavDestination(AppTab.SETTINGS, appStrings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings)
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = if (uiState.isErrorSnackbar) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.inverseSurface,
                                contentColor = if (uiState.isErrorSnackbar) MaterialTheme.colorScheme.onError
                                else MaterialTheme.colorScheme.inverseOnSurface
                            )
                        }
                    },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    BrandLogoMark(size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = appStrings.appTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                LanguageTogglePill(
                                    language = uiState.language,
                                    onToggle = vm::toggleLanguage,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                destinations.forEach { dest ->
                                    val selected = uiState.selectedTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(dest.tab) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (dest.badgeCount > 0) {
                                                        Badge { Text(dest.badgeCount.toString()) }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            }
                                        },
                                        label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                destinations.forEach { dest ->
                                    val selected = uiState.selectedTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(dest.tab) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (dest.badgeCount > 0) {
                                                        Badge { Text(dest.badgeCount.toString()) }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            }
                                        },
                                        label = { Text(dest.label, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (uiState.selectedTab) {
                                AppTab.HOME -> DashboardScreen(
                                    uiState = uiState,
                                    onNavigateTab = { tab, sub -> vm.selectTab(tab, sub) },
                                    onSelectAdminDistributor = vm::setAdminDistributorFilter
                                )
                                AppTab.ENTRY -> EntryFormScreen(
                                    uiState = uiState,
                                    isTokenDuplicate = isTokenDuplicate,
                                    onCheckTokenDuplicate = vm::checkTokenDuplicate,
                                    onResetDuplicateCheck = vm::resetDuplicateCheck,
                                    onSubmitEntry = { distId, distName, name, phone, token, photo, gifts, onOk ->
                                        vm.submitAllocation(distId, distName, name, phone, token, photo, gifts, onOk)
                                    },
                                    onShowError = { msg -> vm.notifyMessage(msg, true) }
                                )
                                AppTab.QUEUE -> DistributionQueueScreen(
                                    uiState = uiState,
                                    onSelectSubTab = vm::selectQueueSubTab,
                                    onCompleteDistribution = { id, otp, photo, onOk ->
                                        vm.completeDistribution(id, otp, photo, onOk)
                                    },
                                    onAdminOverride = { id, name, phone, reason, onOk ->
                                        vm.approveAdminOverride(id, name, phone, reason, onOk)
                                    },
                                    onShowError = { msg -> vm.notifyMessage(msg, true) }
                                )
                                AppTab.INVENTORY -> InventoryScreen(
                                    uiState = uiState,
                                    onSelectAdminDistributor = vm::setAdminDistributorFilter,
                                    onUpdateStock = vm::updateGiftStock,
                                    onAddGift = { en, hi, cat, photo, thr, onOk ->
                                        vm.addGift(en, hi, cat, photo, thr, onOk)
                                    },
                                    onRemoveGift = vm::removeGift,
                                    onAcknowledgeAlert = vm::acknowledgeAlert,
                                    onShowError = { msg -> vm.notifyMessage(msg, true) }
                                )
                                AppTab.SETTINGS -> AdminSettingsScreen(
                                    uiState = uiState,
                                    onSetLanguage = vm::setLanguage,
                                    onAddUser = { name, contact, role, distId, distName, onOk ->
                                        vm.addUser(name, contact, role, distId, distName, onOk)
                                    },
                                    onToggleBlockUser = vm::toggleBlockUser,
                                    onUpdateAppConfig = { v, url, hi, en, onOk ->
                                        vm.updateAppConfig(v, url, hi, en, onOk)
                                    },
                                    onNotify = vm::notifyMessage,
                                    onLogout = vm::logout
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
