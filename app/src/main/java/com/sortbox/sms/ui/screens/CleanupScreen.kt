package com.sortbox.sms.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.AutoCleanupRules
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.theme.DangerRed
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.accentColor

@Composable
fun CleanupScreen(
    spamMessages: List<SmsMessageEntity>,
    promoMessages: List<SmsMessageEntity>,
    oldOtpCount: Int,
    rules: AutoCleanupRules,
    onUpdateRules: (AutoCleanupRules) -> Unit,
    onCleanNow: (String) -> Unit,
    onOpenThread: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Spam & Cleanup", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Keep your SMS inbox spotless automatically, zero cloud rules",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Auto-cleanup scheduler card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoDelete, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Column {
                            Text("Scheduled Auto-Cleanup", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Deletes OTPs > ${rules.deleteOtpAfterHours}h, Promos > ${rules.deletePromoAfterDays}d, Spam > ${rules.deleteSpamAfterDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = rules.enabled,
                        onCheckedChange = { onUpdateRules(rules.copy(enabled = it)) }
                    )
                }
            }
        }

        // One-tap cleanup buckets
        item {
            CleanupBucketCard(
                icon = Icons.Rounded.Pin,
                title = "Expired OTPs",
                subtitle = "$oldOtpCount OTP message(s) older than ${rules.deleteOtpAfterHours}h",
                accent = SmsCategory.OTP.accentColor(isDark),
                enabled = oldOtpCount > 0,
                onClean = { onCleanNow("OTP") }
            )
        }
        item {
            CleanupBucketCard(
                icon = Icons.Rounded.LocalOffer,
                title = "Promotional Clutter",
                subtitle = "${promoMessages.size} marketing & coupon SMS",
                accent = SmsCategory.PROMOTION.accentColor(isDark),
                enabled = promoMessages.isNotEmpty(),
                onClean = { onCleanNow("PROMO") }
            )
        }
        item {
            CleanupBucketCard(
                icon = Icons.Rounded.Shield,
                title = "Quarantined Scam & Spam",
                subtitle = "${spamMessages.size} high-risk message(s) flagged by Scam Guard",
                accent = DangerRed,
                enabled = spamMessages.isNotEmpty(),
                onClean = { onCleanNow("SPAM") }
            )
        }

        // Quarantined preview list
        if (spamMessages.isNotEmpty()) {
            item {
                Text(
                    "Flagged by Offline Scam Guard",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(spamMessages, key = { it.id }) { msg ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = DangerRed.copy(alpha = 0.35f),
                    containerColor = DangerRed.copy(alpha = 0.06f),
                    onClick = { onOpenThread(msg.threadKey) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg.displaySender, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100))
                                    .background(DangerRed.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Risk ${msg.spamScore}%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DangerRed)
                            }
                        }
                        Text(msg.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        msg.spamReasons.firstOrNull()?.let { reason ->
                            Text("• $reason", style = MaterialTheme.typography.labelSmall, color = DangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanupBucketCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean,
    onClean: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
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
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onClean,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Clear", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
