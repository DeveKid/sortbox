package com.sortbox.sms.ui.screens

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.TimeRangeFilter
import com.sortbox.sms.receivers.ReminderNotificationWorker
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.accentColor

@Composable
fun RemindersScreen(
    reminders: List<SmsMessageEntity>,
    timeRange: TimeRangeFilter,
    onTimeRangeChange: (TimeRangeFilter) -> Unit,
    onToggleDone: (Long, Boolean) -> Unit,
    onScheduleReminder: (SmsMessageEntity) -> Unit,
    onOpenThread: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val accent = SmsCategory.REMINDER.accentColor(isDark)
    var statusFilter by remember { mutableStateOf("ACTIVE") }
    val upcomingCount = reminders.count { !it.reminderDone }
    val filtered = remember(reminders, statusFilter) {
        when (statusFilter) {
            "ACTIVE" -> reminders.filter { !it.reminderDone }
            "DONE" -> reminders.filter { it.reminderDone }
            else -> reminders
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Reminders", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "$upcomingCount active · ${timeRange.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Filter row: status + time range
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ACTIVE" to "Active", "DONE" to "Done", "ALL" to "All").forEach { (k, label) ->
                    FilterChip(
                        selected = statusFilter == k,
                        onClick = { statusFilter = k },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
                listOf(
                    TimeRangeFilter.LAST_1_MONTH,
                    TimeRangeFilter.LAST_3_MONTHS,
                    TimeRangeFilter.ALL_TIME
                ).forEach { range ->
                    FilterChip(
                        selected = timeRange == range,
                        onClick = { onTimeRangeChange(range) },
                        label = { Text(range.shortLabel, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No reminders match these filters.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { msg ->
                val icon = when (msg.reminderType) {
                    ReminderType.FLIGHT -> Icons.Rounded.Flight
                    ReminderType.TRAIN -> Icons.Rounded.Train
                    ReminderType.DELIVERY -> Icons.Rounded.LocalShipping
                    ReminderType.BILL -> Icons.AutoMirrored.Rounded.ReceiptLong
                    else -> Icons.Rounded.Event
                }
                val parsedEpoch = remember(msg.dueDateLabel) {
                    ReminderNotificationWorker.parseDueDateEpoch(msg.dueDateLabel)
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (msg.reminderDone) 0.58f else 1f),
                    onClick = { onOpenThread(msg.threadKey) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msg.displaySender,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDecoration = if (msg.reminderDone) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                msg.reminderType?.let {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(it.label, style = MaterialTheme.typography.labelSmall, color = accent)
                                    }
                                }
                            }
                            Text(
                                text = msg.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                            val chips = buildList {
                                msg.dueDateLabel?.let { add("Due / Date: $it") }
                                msg.pnrOrRef?.let { add("PNR/Ref: $it") }
                                msg.amount?.let { add(LocalQueryEngine.formatMoney(it, msg.currency)) }
                            }
                            if (chips.isNotEmpty()) {
                                Text(
                                    text = chips.joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (msg.reminderDone) MaterialTheme.colorScheme.onSurfaceVariant else accent
                                )
                            }

                            // Zero-permission proactive actions: Add to Calendar & Offline Alert
                            if (!msg.reminderDone && parsedEpoch != null) {
                                Row(
                                    modifier = Modifier.padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = accent.copy(alpha = 0.14f),
                                        onClick = { onScheduleReminder(msg) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                                            Text("Notify me", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = accent)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        onClick = {
                                            val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                                data = CalendarContract.Events.CONTENT_URI
                                                putExtra(CalendarContract.Events.TITLE, "${msg.reminderType?.label ?: "Reminder"}: ${msg.displaySender}")
                                                putExtra(CalendarContract.Events.DESCRIPTION, msg.body)
                                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, parsedEpoch)
                                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, parsedEpoch + 3_600_000L)
                                            }
                                            runCatching { context.startActivity(calIntent) }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                            Text("Calendar", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { onToggleDone(msg.id, !msg.reminderDone) }) {
                            Icon(
                                imageVector = if (msg.reminderDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle complete",
                                tint = if (msg.reminderDone) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
