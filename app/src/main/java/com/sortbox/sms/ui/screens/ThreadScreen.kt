package com.sortbox.sms.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.ui.components.AiChip
import com.sortbox.sms.ui.components.CategoryBadge
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.components.ReminderSmartCard
import com.sortbox.sms.ui.components.ScamWarningCard
import com.sortbox.sms.ui.components.SenderAvatar
import com.sortbox.sms.ui.components.TransactionSmartCard
import com.sortbox.sms.ui.components.formatFullTime
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.accentColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    threadKey: String,
    messages: List<SmsMessageEntity>,
    summary: String?,
    highlightMessageId: Long = -1L,
    onBack: () -> Unit,
    onMarkRead: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onSendReply: (destination: String, displaySender: String, text: String) -> Unit,
    onRecategorize: (sender: String, body: String, newCategory: SmsCategory) -> Unit,
    onSummarize: () -> Unit,
    onClearSummary: () -> Unit,
    onDeleteThread: () -> Unit
) {
    LaunchedEffect(threadKey) {
        onMarkRead()
        onClearSummary()
    }

    val latest = messages.lastOrNull()
    val reversedMessages = remember(messages) { messages.asReversed() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }
    var activeHighlightId by remember(threadKey, highlightMessageId) {
        mutableStateOf(highlightMessageId.takeIf { it > 0L })
    }
    var hasScrolledToHighlight by remember(threadKey, highlightMessageId) { mutableStateOf(false) }

    LaunchedEffect(reversedMessages.size, highlightMessageId) {
        if (reversedMessages.isEmpty()) return@LaunchedEffect
        if (highlightMessageId > 0L && !hasScrolledToHighlight) {
            val idx = reversedMessages.indexOfFirst { it.id == highlightMessageId }
            if (idx >= 0) {
                listState.scrollToItem(idx)
                hasScrolledToHighlight = true
            }
        } else if (highlightMessageId <= 0L && listState.firstVisibleItemIndex <= 2) {
            listState.scrollToItem(0)
        }
    }

    var replyText by remember { mutableStateOf("") }
    var showMoveMenu by remember { mutableStateOf(false) }
    var inspectedMsg by remember { mutableStateOf<SmsMessageEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        latest?.let {
                            SenderAvatar(label = it.displaySender, category = it.category, size = 36.dp)
                            Column {
                                Text(
                                    text = it.displaySender,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = it.sender,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSummarize) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Summarize Thread",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoveMenu = true }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move Category")
                        }
                        DropdownMenu(
                            expanded = showMoveMenu,
                            onDismissRequest = { showMoveMenu = false }
                        ) {
                            SmsCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text("Move to ${cat.displayName} (Teach AI)") },
                                    onClick = {
                                        showMoveMenu = false
                                        latest?.let { onRecategorize(it.sender, it.body, cat) }
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        onDeleteThread()
                        onBack()
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Thread")
                    }
                }
            )
        },
        bottomBar = {
            if (latest != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            placeholder = { Text("Reply via SMS…") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                onSendReply(latest.sender, latest.displaySender, replyText)
                                replyText = ""
                            },
                            enabled = replyText.isNotBlank(),
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (replyText.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (replyText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Optional local extractive summary banner
            AnimatedVisibility(visible = summary != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("On-Device Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(summary.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = onClearSummary, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Expandable AI Explanation Card
            AnimatedVisibility(visible = inspectedMsg != null) {
                inspectedMsg?.let { msg ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Why Sortbox sorted this", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                IconButton(onClick = { inspectedMsg = null }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CategoryBadge(category = msg.category)
                                AiChip(text = "${(msg.confidence * 100).toInt()}% confidence")
                            }
                            msg.topReasons.forEach { reason ->
                                Text("• $reason", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom)
                ) {
                    items(reversedMessages, key = { it.id }) { msg ->
                        MessageBubbleItem(
                            msg = msg,
                            isHighlighted = msg.id == activeHighlightId,
                            onCopyOtp = onCopyOtp,
                            onInspect = { inspectedMsg = msg }
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 14.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Jump to latest message"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleItem(
    msg: SmsMessageEntity,
    isHighlighted: Boolean = false,
    onCopyOtp: (String) -> Unit,
    onInspect: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isOutgoing) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isHighlighted) {
            AiChip(text = "Matched from AI search")
        }

        // Inline smart extraction cards for incoming messages
        if (!msg.isOutgoing) {
            if (msg.spamScore >= 45) {
                ScamWarningCard(msg = msg)
            } else if (msg.reminderType != null) {
                ReminderSmartCard(msg = msg)
            } else if (msg.amount != null && msg.transactionType != null) {
                TransactionSmartCard(msg = msg)
            }
        }

        val bubbleShape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (msg.isOutgoing) 18.dp else 4.dp,
            bottomEnd = if (msg.isOutgoing) 4.dp else 18.dp
        )
        Surface(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .then(
                    if (isHighlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, bubbleShape)
                    else Modifier
                ),
            shape = bubbleShape,
            color = when {
                msg.isOutgoing -> MaterialTheme.colorScheme.primary
                isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surface
            },
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = msg.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (msg.isOutgoing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )

                if (!msg.otpCode.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SmsCategory.OTP.accentColor(isDark).copy(alpha = 0.16f),
                        onClick = { onCopyOtp(msg.otpCode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Copy OTP ${msg.otpCode}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                color = SmsCategory.OTP.accentColor(isDark)
                            )
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = SmsCategory.OTP.accentColor(isDark),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatFullTime(msg.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.isOutgoing) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!msg.isOutgoing) {
                        Spacer(modifier = Modifier.weight(1f, fill = false))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            onClick = onInspect
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = "Why", modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("Why?", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
