package com.sortbox.sms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.TransactionType
import com.sortbox.sms.ui.theme.DangerRed
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.accentColor

@Composable
fun ActiveOtpBanner(
    otpMessage: SmsMessageEntity,
    onCopy: (String) -> Unit,
    onOpenThread: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val otpAccent = SmsCategory.OTP.accentColor(isDark)
    val gradient = Brush.horizontalGradient(
        colors = listOf(
            otpAccent.copy(alpha = if (isDark) 0.18f else 0.14f),
            MaterialTheme.colorScheme.surface
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(gradient)
            .border(1.dp, otpAccent.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ACTIVE OTP",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = otpAccent
                    )
                    Text(
                        text = "· ${otpMessage.displaySender} · ${formatRelativeTime(otpMessage.timestamp)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = otpMessage.otpCode.orEmpty(),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 4.sp,
                        fontSize = 28.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = { onCopy(otpMessage.otpCode.orEmpty()) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = otpAccent,
                    contentColor = Color(0xFF1A1200)
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy OTP",
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = " Copy",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun TransactionSmartCard(
    msg: SmsMessageEntity,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val txType = msg.transactionType ?: TransactionType.DEBIT
    val isIncoming = txType == TransactionType.CREDIT || txType == TransactionType.REFUND
    val badgeColor = when (txType) {
        TransactionType.CREDIT, TransactionType.REFUND -> SuccessGreen
        TransactionType.BILL_DUE -> SmsCategory.REMINDER.accentColor(isDark)
        TransactionType.FAILED -> DangerRed
        TransactionType.DEBIT -> MaterialTheme.colorScheme.onSurface
    }
    val icon = when (txType) {
        TransactionType.CREDIT -> Icons.Rounded.ArrowDownward
        TransactionType.REFUND -> Icons.Rounded.Replay
        TransactionType.BILL_DUE -> Icons.AutoMirrored.Rounded.ReceiptLong
        else -> Icons.Rounded.ArrowUpward
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = msg.merchant ?: msg.displaySender,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val metaParts = buildList {
                    msg.spendBucket?.let { add(it.label) }
                    msg.accountLast4?.let { add("••$it") }
                    msg.balance?.let { add("Bal ${LocalQueryEngine.formatMoney(it, msg.currency)}") }
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = (if (isIncoming) "+" else "-") + LocalQueryEngine.formatMoney(msg.amount ?: 0.0, msg.currency),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isIncoming) SuccessGreen else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ReminderSmartCard(
    msg: SmsMessageEntity,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = SmsCategory.REMINDER.accentColor(isDark)
    val icon = when (msg.reminderType) {
        ReminderType.FLIGHT -> Icons.Rounded.Flight
        ReminderType.TRAIN -> Icons.Rounded.Train
        ReminderType.DELIVERY -> Icons.Rounded.LocalShipping
        ReminderType.BILL -> Icons.AutoMirrored.Rounded.ReceiptLong
        else -> Icons.Rounded.Event
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = accent.copy(alpha = 0.09f),
        borderColor = accent.copy(alpha = 0.3f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${msg.reminderType?.label ?: "Reminder"} · ${msg.displaySender}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
                val details = buildList {
                    msg.dueDateLabel?.let { add("Date: $it") }
                    msg.pnrOrRef?.let { add("Ref: $it") }
                    msg.amount?.let { add(LocalQueryEngine.formatMoney(it, msg.currency)) }
                }.joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun ScamWarningCard(
    msg: SmsMessageEntity,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = DangerRed.copy(alpha = 0.1f),
        borderColor = DangerRed.copy(alpha = 0.38f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Scam Warning",
                tint = DangerRed,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Offline Scam Guard · Risk ${msg.spamScore}/100",
                    style = MaterialTheme.typography.labelLarge,
                    color = DangerRed
                )
                msg.spamReasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
