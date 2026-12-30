package com.sortbox.sms.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.data.model.FinanceSummary
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.components.formatRelativeTime
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen

private fun bucketColor(bucket: SpendBucket): Color = when (bucket) {
    SpendBucket.FOOD -> Color(0xFFF59E0B)
    SpendBucket.SHOPPING -> Color(0xFF818CF8)
    SpendBucket.GROCERIES -> Color(0xFF34D399)
    SpendBucket.TRAVEL -> Color(0xFF38BDF8)
    SpendBucket.SUBSCRIPTIONS -> Color(0xFFFB7185)
    SpendBucket.BILLS -> Color(0xFFA78BFA)
    SpendBucket.TRANSFERS -> Color(0xFF2DD4BF)
    SpendBucket.INCOME -> SuccessGreen
    SpendBucket.OTHER -> Color(0xFF94A3B8)
}

@Composable
fun FinanceScreen(
    summary: FinanceSummary,
    onOpenAskAi: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val maxBucket = summary.byBucket.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Finance", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Computed offline from ${summary.transactionCount} bank/UPI SMS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Hero Summary Card
        item {
            val gradient = Brush.linearGradient(
                colors = if (isDark) listOf(Color(0xFF172544), Color(0xFF111827))
                else listOf(Color(0xFFEEF2FF), Color(0xFFFFFFFF))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(gradient)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "TOTAL SPENT (TRACKED SMS)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = LocalQueryEngine.formatMoney(summary.totalDebit, summary.currency),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SuccessGreen.copy(alpha = 0.12f))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                                Text("Credits", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                            }
                            Text(
                                LocalQueryEngine.formatMoney(summary.totalCredit, summary.currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SuccessGreen
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("Refunds", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                LocalQueryEngine.formatMoney(summary.totalRefund, summary.currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Spend Breakdown Bars
        if (summary.byBucket.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Spending by Category", style = MaterialTheme.typography.titleMedium)
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                        summary.byBucket.forEach { (bucket, amount) ->
                            val frac = (amount / maxBucket).toFloat().coerceIn(0.05f, 1f)
                            val color = bucketColor(bucket)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(bucket.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        LocalQueryEngine.formatMoney(amount, summary.currency),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(100))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(100))
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Merchants
        if (summary.topMerchants.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Top Merchants", style = MaterialTheme.typography.titleMedium)
                        summary.topMerchants.forEachIndexed { idx, (merchant, total) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(merchant, style = MaterialTheme.typography.bodyLarge)
                                }
                                Text(
                                    LocalQueryEngine.formatMoney(total, summary.currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Text(
                "Recent Transactions",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(summary.recentTransactions, key = { it.messageId }) { tx ->
            val incoming = tx.type == TransactionType.CREDIT || tx.type == TransactionType.REFUND
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.merchant, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        val meta = buildList {
                            add(tx.bucket.label)
                            tx.accountLast4?.let { add("••$it") }
                            add(formatRelativeTime(tx.timestamp))
                        }.joinToString(" · ")
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = (if (incoming) "+" else "-") + LocalQueryEngine.formatMoney(tx.amount, tx.currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (incoming) SuccessGreen else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
