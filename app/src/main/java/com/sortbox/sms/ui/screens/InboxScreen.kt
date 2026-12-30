package com.sortbox.sms.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.ThreadSummary
import com.sortbox.sms.data.model.TransactionType
import com.sortbox.sms.ui.components.ActiveOtpBanner
import com.sortbox.sms.ui.components.CategoryBadge
import com.sortbox.sms.ui.components.SenderAvatar
import com.sortbox.sms.ui.components.formatRelativeTime
import com.sortbox.sms.ui.theme.DangerRed
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.accentColor

@Composable
fun InboxScreen(
    threads: List<ThreadSummary>,
    unreadCounts: Map<SmsCategory, Int>,
    selectedCategory: SmsCategory?,
    latestOtp: SmsMessageEntity?,
    searchQuery: String,
    isDemoMode: Boolean,
    hasSmsPermission: Boolean,
    isSyncing: Boolean,
    onSelectCategory: (SmsCategory?) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenThread: (String) -> Unit,
    onCopyOtp: (String) -> Unit,
    onOpenAskAi: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onRequestDefaultSmsRole: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onLoadDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onSimulateSms: (sender: String, body: String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var showSimulator by remember { mutableStateOf(false) }

    val filteredThreads = remember(threads, selectedCategory, searchQuery) {
        threads.filter { t ->
            val catOk = when (selectedCategory) {
                null -> t.category != SmsCategory.SPAM // Smart Inbox keeps spam quarantined by default
                else -> t.category == selectedCategory
            }
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                t.displaySender.lowercase().contains(q) ||
                t.lastMessage.lowercase().contains(q) ||
                t.sender.lowercase().contains(q)
            catOk && queryOk
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Editorial Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sortbox",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (isSyncing) {
                            Text(
                                text = "Reading & sorting your SMS locally…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (isDemoMode) {
                            Text(
                                text = "Showing sample messages",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onOpenAskAi,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Ask Local AI",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Connect real SMS card when permission isn't granted OR sample messages are showing
            if (!hasSmsPermission || isDemoMode) {
                item {
                    ConnectSmsCard(
                        hasPermission = hasSmsPermission,
                        isDemoMode = isDemoMode,
                        isEmpty = threads.isEmpty(),
                        isSyncing = isSyncing,
                        onAllowPermission = onRequestSmsPermission,
                        onSetDefaultRole = onRequestDefaultSmsRole,
                        onOpenAppSettings = onOpenAppSettings,
                        onSyncNow = onSyncNow,
                        onLoadDemo = onLoadDemo,
                        onClearDemo = onClearDemo
                    )
                }
            }

            // Search + Ask AI Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            "Search messages, banks, or OTPs…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                onClick = onOpenAskAi,
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "Ask AI",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            // Active OTP Hero Card
            item {
                AnimatedVisibility(visible = latestOtp != null && searchQuery.isBlank() && (selectedCategory == null || selectedCategory == SmsCategory.OTP)) {
                    latestOtp?.let { otp ->
                        ActiveOtpBanner(
                            otpMessage = otp,
                            onCopy = onCopyOtp,
                            onOpenThread = { onOpenThread(otp.threadKey) }
                        )
                    }
                }
            }

            // Category Filter Pill Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryFilterPill(
                        label = "Inbox",
                        unreadCount = unreadCounts.filterKeys { it != SmsCategory.SPAM }.values.sum(),
                        selected = selectedCategory == null,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onSelectCategory(null) }
                    )
                    SmsCategory.entries.forEach { cat ->
                        CategoryFilterPill(
                            label = cat.shortLabel,
                            unreadCount = unreadCounts[cat] ?: 0,
                            selected = selectedCategory == cat,
                            accent = cat.accentColor(isDark),
                            onClick = { onSelectCategory(cat) }
                        )
                    }
                }
            }

            // Thread List
            if (filteredThreads.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "All clear here",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "No messages match this filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredThreads, key = { it.threadKey }) { thread ->
                    ThreadRow(
                        thread = thread,
                        onClick = { onOpenThread(thread.threadKey) },
                        onCopyOtp = onCopyOtp
                    )
                }
            }
        }

        // FAB: Test Local AI live with any custom SMS
        FloatingActionButton(
            onClick = { showSimulator = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 92.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Test AI", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showSimulator) {
        SimulateSmsDialog(
            onDismiss = { showSimulator = false },
            onSubmit = { sender, body ->
                onSimulateSms(sender, body)
                showSimulator = false
            }
        )
    }
}

@Composable
private fun CategoryFilterPill(
    label: String,
    unreadCount: Int,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val bg = if (selected) accent else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(100))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg
        )
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100))
                    .background(if (selected) Color.White.copy(alpha = 0.25f) else accent.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else accent
                )
            }
        }
    }
}

@Composable
private fun ThreadRow(
    thread: ThreadSummary,
    onClick: () -> Unit,
    onCopyOtp: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val hasUnread = thread.unreadCount > 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (hasUnread) thread.category.accentColor(isDark).copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            ),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SenderAvatar(label = thread.displaySender, category = thread.category)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (thread.isPinned) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = thread.displaySender,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formatRelativeTime(thread.lastTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = thread.lastMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Smart extracted chips row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryBadge(category = thread.category, compact = true)

                    if (thread.category == SmsCategory.OTP && !thread.lastOtpCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(100),
                            color = SmsCategory.OTP.accentColor(isDark).copy(alpha = 0.16f),
                            onClick = { onCopyOtp(thread.lastOtpCode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = thread.lastOtpCode,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SmsCategory.OTP.accentColor(isDark)
                                )
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = SmsCategory.OTP.accentColor(isDark),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    } else if (thread.category == SmsCategory.SHOPPING && thread.lastDeliveryStatus != null) {
                        Text(
                            text = thread.lastDeliveryStatus.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SmsCategory.SHOPPING.accentColor(isDark)
                        )
                        if (!thread.lastOtpCode.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(100),
                                color = SmsCategory.OTP.accentColor(isDark).copy(alpha = 0.16f),
                                onClick = { onCopyOtp(thread.lastOtpCode) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = thread.lastOtpCode,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SmsCategory.OTP.accentColor(isDark)
                                    )
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Delivery OTP",
                                        tint = SmsCategory.OTP.accentColor(isDark),
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    } else if (thread.lastAmount != null && thread.category == SmsCategory.TRANSACTION) {
                        val isCredit = thread.lastTransactionType == TransactionType.CREDIT || thread.lastTransactionType == TransactionType.REFUND
                        val amtColor = if (isCredit) SuccessGreen else MaterialTheme.colorScheme.onSurface
                        Text(
                            text = (if (isCredit) "+" else "-") + LocalQueryEngine.formatMoney(thread.lastAmount, thread.lastCurrency),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = amtColor
                        )
                    } else if (thread.maxSpamScore >= 45) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = DangerRed, modifier = Modifier.size(12.dp))
                            Text(
                                text = "Risk ${thread.maxSpamScore}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = DangerRed
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (hasUnread) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(thread.category.accentColor(isDark))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulateSmsDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var sender by remember { mutableStateOf("VM-HDFCBK-S") }
    var body by remember { mutableStateOf("Rs. 1,240.00 debited from A/c XX4821 to STARBUCKS via UPI Ref 7812049123.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Test Local AI Classifier", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Paste any SMS to run Tier-1 entity extraction, Scam Guard, and Naive Bayes classification 100% offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(onClick = {
                        sender = "VK-SBIINB-S"
                        body = "612940 is your OTP for netbanking login. Valid for 5 minutes."
                    }) { Text("OTP Preset") }
                    TextButton(onClick = {
                        sender = "+919112233445"
                        body = "URGENT: Your PAN KYC expired! Account blocked tonight. Update at https://bit.ly/fake-kyc"
                    }) { Text("Scam Preset") }
                    TextButton(onClick = {
                        sender = "AX-DELHIV-S"
                        body = "Out for delivery! Your Amazon package AWB77129041 arrives today. Delivery OTP: 4912."
                    }) { Text("Delivery") }
                    TextButton(onClick = {
                        sender = "VK-INDIGO-S"
                        body = "Flight 6E-204 PNR M4N9QP confirmed, departs on 15 Jan 2027 at 09:40 AM."
                    }) { Text("Flight") }
                }
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text("Sender / DLT Header") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("SMS Body") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(sender, body) },
                enabled = sender.isNotBlank() && body.isNotBlank()
            ) {
                Text("Classify & Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ConnectSmsCard(
    hasPermission: Boolean,
    isDemoMode: Boolean,
    isEmpty: Boolean,
    isSyncing: Boolean,
    onAllowPermission: () -> Unit,
    onSetDefaultRole: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onLoadDemo: () -> Unit,
    onClearDemo: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = when {
                    !hasPermission -> "Connect your real SMS inbox"
                    isDemoMode -> "Ready to load your messages"
                    else -> "Syncing messages"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = when {
                    !hasPermission -> "Sortbox needs SMS permission to read and organize your messages on-device. If Android restricts a sideloaded app, tap \"Set Default App\" or allow it in App Settings."
                    isDemoMode -> "Sample messages are currently displayed. Tap below to replace them with your real SMS inbox."
                    else -> "Importing and sorting your SMS locally…"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = onAllowPermission,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Allow SMS Access", style = MaterialTheme.typography.labelLarge)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        onClick = onSetDefaultRole,
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "Set Default App",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isSyncing) "Syncing…" else "Sync Real SMS", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hasPermission) {
                    TextButton(onClick = onOpenAppSettings) {
                        Text("App Settings", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (isEmpty && !isDemoMode) {
                    TextButton(onClick = onLoadDemo) {
                        Text("Try sample inbox", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (isDemoMode) {
                    TextButton(onClick = onClearDemo) {
                        Text("Clear sample messages", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

