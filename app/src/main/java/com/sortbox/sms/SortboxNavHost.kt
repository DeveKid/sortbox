package com.sortbox.sms

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sortbox.sms.ui.screens.AskAiSheet
import com.sortbox.sms.ui.screens.CleanupScreen
import com.sortbox.sms.ui.screens.FinanceScreen
import com.sortbox.sms.ui.screens.InboxScreen
import com.sortbox.sms.ui.screens.OrdersScreen
import com.sortbox.sms.ui.screens.RemindersScreen
import com.sortbox.sms.ui.screens.SettingsScreen
import com.sortbox.sms.ui.screens.ThreadScreen
import com.sortbox.sms.ui.state.MainViewModel

private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    INBOX("inbox", "Inbox", Icons.Rounded.Forum),
    ORDERS("orders", "Orders", Icons.Rounded.LocalShipping),
    FINANCE("finance", "Finance", Icons.Rounded.AccountBalanceWallet),
    REMINDERS("reminders", "Reminders", Icons.AutoMirrored.Rounded.EventNote),
    CLEANUP("cleanup", "Cleanup", Icons.Rounded.CleaningServices)
}

@Composable
fun SortboxNavHost(
    viewModel: MainViewModel,
    pendingDeepLink: Pair<String, Long>? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: TopTab.INBOX.route
    val snackbarHostState = remember { SnackbarHostState() }
    var showAskAi by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val smsPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[android.Manifest.permission.READ_SMS] == true ||
            com.sortbox.sms.data.sms.SmsSystemSync.hasReadSmsPermission(context)
        viewModel.onPermissionResult(granted)
    }
    val smsRoleLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionAndAutoSync()
    }

    val threads by viewModel.threadSummaries.collectAsState()
    val unreadCounts by viewModel.categoryUnreadCounts.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val latestOtp by viewModel.latestActiveOtp.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isDemoMode by viewModel.isDemoMode.collectAsState()
    val hasSmsPermission by viewModel.hasSmsPermission.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val orderGroups by viewModel.orderGroups.collectAsState()
    val ordersTimeRange by viewModel.ordersTimeRange.collectAsState()
    val financeSummary by viewModel.financeSummary.collectAsState()
    val financeTimeRange by viewModel.financeTimeRange.collectAsState()
    val financeTypeFilter by viewModel.financeTypeFilter.collectAsState()
    val financeAccountFilter by viewModel.financeAccountFilter.collectAsState()
    val financeBucketFilter by viewModel.financeBucketFilter.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val remindersTimeRange by viewModel.remindersTimeRange.collectAsState()
    val spamMessages by viewModel.spamMessages.collectAsState()
    val promoMessages by viewModel.promoMessages.collectAsState()
    val oldOtpCount by viewModel.oldOtpCount.collectAsState()
    val cleanupRules by viewModel.cleanupRules.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val dynamicColor by viewModel.dynamicColor.collectAsState()
    val otpNotifications by viewModel.otpNotifications.collectAsState()
    val allMessages by viewModel.allMessages.collectAsState()
    val askQuery by viewModel.askQuery.collectAsState()
    val askTimeRange by viewModel.askTimeRange.collectAsState()
    val askAnswer by viewModel.askAnswer.collectAsState()
    val threadSummary by viewModel.threadSummary.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(pendingDeepLink) {
        pendingDeepLink?.let { (threadKey, highlightId) ->
            navController.navigate("thread/${Uri.encode(threadKey)}?highlightId=$highlightId") {
                launchSingleTop = true
            }
            onConsumeDeepLink()
        }
    }

    val isTopTab = TopTab.entries.any { it.route == currentRoute }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (isTopTab) 76.dp else 12.dp)
            )
        }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            NavHost(
                navController = navController,
                startDestination = TopTab.INBOX.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(TopTab.INBOX.route) {
                    InboxScreen(
                        threads = threads,
                        unreadCounts = unreadCounts,
                        selectedCategory = selectedCategory,
                        latestOtp = latestOtp,
                        searchQuery = searchQuery,
                        isDemoMode = isDemoMode,
                        hasSmsPermission = hasSmsPermission,
                        isSyncing = isSyncing,
                        onSelectCategory = viewModel::selectCategory,
                        onSearchChange = viewModel::updateSearchQuery,
                        onOpenThread = { key -> navController.navigate("thread/${Uri.encode(key)}") },
                        onCopyOtp = { otp -> viewModel.copyToClipboard("OTP", otp) },
                        onOpenAskAi = { showAskAi = true },
                        onOpenSettings = { navController.navigate("settings") },
                        onRequestSmsPermission = {
                            smsPermissionLauncher.launch(com.sortbox.sms.data.sms.SmsSystemSync.requiredPermissions())
                        },
                        onRequestDefaultSmsRole = {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                val rm = context.getSystemService(android.app.role.RoleManager::class.java)
                                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_SMS) && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_SMS)) {
                                    smsRoleLauncher.launch(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_SMS))
                                } else {
                                    viewModel.refreshPermissionAndAutoSync()
                                }
                            } else {
                                val intent = android.content.Intent(android.provider.Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                                    putExtra(android.provider.Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                                }
                                smsRoleLauncher.launch(intent)
                            }
                        },
                        onOpenAppSettings = {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        onSyncNow = { viewModel.syncDeviceSms(silentIfZero = false) },
                        onLoadDemo = viewModel::loadDemoInbox,
                        onClearDemo = viewModel::clearDemoMessages
                    )
                }

                composable(TopTab.ORDERS.route) {
                    OrdersScreen(
                        orders = orderGroups,
                        timeRange = ordersTimeRange,
                        onTimeRangeChange = viewModel::setOrdersTimeRange,
                        onCopyText = viewModel::copyToClipboard,
                        onOpenThread = { key -> navController.navigate("thread/${Uri.encode(key)}") }
                    )
                }

                composable(TopTab.FINANCE.route) {
                    FinanceScreen(
                        summary = financeSummary,
                        timeRange = financeTimeRange,
                        typeFilter = financeTypeFilter,
                        accountFilter = financeAccountFilter,
                        bucketFilter = financeBucketFilter,
                        onTimeRangeChange = viewModel::setFinanceTimeRange,
                        onTypeFilterChange = viewModel::setFinanceTypeFilter,
                        onAccountFilterChange = viewModel::setFinanceAccountFilter,
                        onBucketFilterChange = viewModel::setFinanceBucketFilter,
                        onExportCsv = viewModel::exportFinanceCsv,
                        onOpenThread = { key -> navController.navigate("thread/${Uri.encode(key)}") },
                        onOpenAskAi = { showAskAi = true }
                    )
                }

                composable(TopTab.REMINDERS.route) {
                    RemindersScreen(
                        reminders = reminders,
                        timeRange = remindersTimeRange,
                        onTimeRangeChange = viewModel::setRemindersTimeRange,
                        onToggleDone = viewModel::setReminderDone,
                        onScheduleReminder = viewModel::scheduleReminderNotification,
                        onOpenThread = { key -> navController.navigate("thread/${Uri.encode(key)}") }
                    )
                }

                composable(TopTab.CLEANUP.route) {
                    CleanupScreen(
                        spamMessages = spamMessages,
                        promoMessages = promoMessages,
                        oldOtpCount = oldOtpCount,
                        rules = cleanupRules,
                        onUpdateRules = viewModel::updateCleanupRules,
                        onCleanNow = viewModel::runCleanupNow,
                        onOpenThread = { key -> navController.navigate("thread/${Uri.encode(key)}") }
                    )
                }

                composable(
                    route = "thread/{threadKey}?highlightId={highlightId}",
                    arguments = listOf(
                        navArgument("threadKey") { type = NavType.StringType },
                        navArgument("highlightId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val rawKey = entry.arguments?.getString("threadKey") ?: ""
                    val threadKey = Uri.decode(rawKey)
                    val highlightId = entry.arguments?.getLong("highlightId") ?: -1L
                    val msgs by viewModel.observeThread(threadKey).collectAsState(initial = emptyList())
                    ThreadScreen(
                        threadKey = threadKey,
                        messages = msgs,
                        summary = threadSummary,
                        highlightMessageId = highlightId,
                        onBack = { navController.popBackStack() },
                        onMarkRead = { viewModel.markThreadRead(threadKey) },
                        onCopyOtp = { otp -> viewModel.copyToClipboard("OTP", otp) },
                        onSendReply = { dest, name, text -> viewModel.sendReply(threadKey, dest, name, text) },
                        onRecategorize = { sender, body, cat -> viewModel.recategorizeThread(threadKey, sender, body, cat) },
                        onSummarize = { viewModel.summarizeThread(msgs) },
                        onClearSummary = viewModel::clearThreadSummary,
                        onDeleteThread = { viewModel.deleteThread(threadKey) }
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        themeMode = themeMode,
                        dynamicColor = dynamicColor,
                        otpNotifications = otpNotifications,
                        onBack = { navController.popBackStack() },
                        onSetTheme = viewModel::setThemeMode,
                        onSetDynamicColor = viewModel::setDynamicColor,
                        onSetOtpNotifications = viewModel::setOtpNotifications,
                        onSyncSms = viewModel::syncDeviceSms,
                        onExportBackup = viewModel::exportBackup,
                        onImportBackup = viewModel::importBackup,
                        onResetDemo = viewModel::resetDemoData,
                        onResetAiMemory = viewModel::resetAiMemory,
                        onSimulateSms = viewModel::simulateIncomingSms
                    )
                }
            }

            // Floating Pill Bottom Navigation Bar
            if (isTopTab) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f), RoundedCornerShape(26.dp))
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    )
                                    .clickable {
                                        if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo(TopTab.INBOX.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAskAi) {
        AskAiSheet(
            query = askQuery,
            timeRange = askTimeRange,
            answer = askAnswer,
            allMessages = allMessages,
            onQueryChange = viewModel::updateAskQuery,
            onTimeRangeChange = viewModel::setAskTimeRange,
            onOpenMessage = { key, msgId ->
                navController.navigate("thread/${Uri.encode(key)}?highlightId=$msgId")
            },
            onDismiss = { showAskAi = false }
        )
    }
}
