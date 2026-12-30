package com.sortbox.sms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.accentColor
import com.sortbox.sms.ui.theme.tintBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun SmsCategory.icon(): ImageVector = when (this) {
    SmsCategory.PERSONAL -> Icons.Rounded.ChatBubbleOutline
    SmsCategory.TRANSACTION -> Icons.Rounded.AccountBalanceWallet
    SmsCategory.OTP -> Icons.Rounded.Pin
    SmsCategory.SHOPPING -> Icons.Rounded.LocalShipping
    SmsCategory.REMINDER -> Icons.AutoMirrored.Rounded.EventNote
    SmsCategory.PROMOTION -> Icons.Rounded.LocalOffer
    SmsCategory.SPAM -> Icons.Rounded.Shield
}

@Composable
fun SenderAvatar(
    label: String,
    category: SmsCategory,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = category.accentColor(isDark)
    val initials = label.trim()
        .split(Regex("""\s+"""))
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "?" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = if (isDark) 0.18f else 0.13f))
            .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}

@Composable
fun CategoryBadge(
    category: SmsCategory,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = category.accentColor(isDark)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100))
            .background(category.tintBackground(isDark))
            .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 2.5.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = if (compact) category.shortLabel else category.displayName,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}

@Composable
fun OfflineShieldPill(modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100))
            .background(SuccessGreen.copy(alpha = if (isDark) 0.15f else 0.11f))
            .border(1.dp, SuccessGreen.copy(alpha = 0.3f), RoundedCornerShape(100))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = "Offline",
            tint = SuccessGreen,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "100% Offline",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = SuccessGreen
        )
    }
}

@Composable
fun AiChip(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    if (onClick != null) {
        Surface(
            modifier = modifier.border(1.dp, borderColor, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            onClick = onClick,
            content = content
        )
    } else {
        Surface(
            modifier = modifier.border(1.dp, borderColor, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            content = content
        )
    }
}

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestamp).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 1 -> "Now"
        mins < 60 -> "${mins}m"
        hours < 24 -> "${hours}h"
        days == 1L -> "Yesterday"
        days < 7 -> SimpleDateFormat("EEE", Locale.US).format(Date(timestamp))
        else -> SimpleDateFormat("dd MMM", Locale.US).format(Date(timestamp))
    }
}

fun formatFullTime(timestamp: Long): String =
    SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(timestamp))
