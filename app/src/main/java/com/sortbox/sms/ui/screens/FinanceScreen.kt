package com.sortbox.sms.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sortbox.sms.ai.LocalQueryEngine
import com.sortbox.sms.data.model.FinanceSummary
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TimeRangeFilter
import com.sortbox.sms.data.model.TransactionType
import com.sortbox.sms.data.model.TransactionTypeFilter
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.components.formatRelativeTime
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
    timeRange: TimeRangeFilter,
    typeFilter: TransactionTypeFilter,
    accountFilter: String?,
    bucketFilter: SpendBucket?,
    onTimeRangeChange: (TimeRangeFilter) -> Unit,
    onTypeFilterChange: (TransactionTypeFilter) -> Unit,
    onAccountFilterChange: (String?) -> Unit,
    onBucketFilterChange: (SpendBucket?) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onOpenThread: (String) -> Unit,
    onOpenAskAi: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val maxBucket = summary.byBucket.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportCsv) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text("Finance", style = MaterialTheme.typography.headlineMedium)
                    val dedupeLabel = if (summary.duplicatesMerged > 0) {
                        " · ${summary.duplicatesMerged} duplicate${if (summary.duplicatesMerged == 1) "" else "s"} merged"
                    } else ""
                    Text(
                        "${summary.transactionCount} unique txn(s) · ${timeRange.label}$dedupeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.recentTransactions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        ),
                        onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
                            csvLauncher.launch("sortbox-finance-$stamp.csv")
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export CSV", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("CSV", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Time Range Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeRangeFilter.entries.forEach { range ->
                    FilterPill(
                        label = range.label,
                        selected = timeRange == range,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onTimeRangeChange(range) }
                    )
                }
            }
        }

        // Bank / Account Filter Pills (when more than 1 bank exists)
        if (summary.availableAccounts.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPill(
                        label = "All Banks",
                        selected = accountFilter == null,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onAccountFilterChange(null) }
                    )
                    summary.availableAccounts.forEach { bank ->
                        FilterPill(
                            label = bank,
                            selected = accountFilter == bank,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = { onAccountFilterChange(bank) }
                        )
                    }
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
                            text = "TOTAL SPENT · ${timeRange.shortLabel.uppercase()}${accountFilter?.let { " · ${it.uppercase()}" } ?: ""}",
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
                                .clickable { onTypeFilterChange(TransactionTypeFilter.CREDIT) }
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
                                .clickable { onTypeFilterChange(TransactionTypeFilter.REFUND) }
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

        // Latest Parsed Bank Account Balances
        if (summary.latestBalances.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Text("Latest Account Balances", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        summary.latestBalances.forEach { bal ->
                            GlassCard(
                                modifier = Modifier.widthIn(min = 148.dp),
                                onClick = { if (bal.threadKey.isNotBlank()) onOpenThread(bal.threadKey) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = buildString {
                                            append(bal.bank)
                                            bal.accountLast4?.let { append(" ••$it") }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = LocalQueryEngine.formatMoney(bal.balance, bal.currency),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "As of ${formatRelativeTime(bal.timestamp)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Detected Monthly Recurring Charges (Subscriptions, SIPs, EMIs, Bills)
        if (summary.recurringCharges.isNotEmpty()) {
            item {
                val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Autorenew, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                                Text("Recurring Charges", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "${summary.recurringCharges.size} detected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        summary.recurringCharges.take(5).forEach { rc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { if (rc.threadKey.isNotBlank()) onOpenThread(rc.threadKey) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = rc.merchant,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildList {
                                        add("Every ~${rc.avgIntervalDays}d")
                                        add("Next ~${dateFmt.format(Date(rc.nextExpectedAt))}")
                                        if (rc.priceChangePct >= 4.5) add("▲ ${rc.priceChangePct.roundToInt()}%")
                                        else if (rc.priceChangePct <= -4.5) add("▼ ${(-rc.priceChangePct).roundToInt()}%")
                                    }.joinToString(" · ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rc.priceChangePct >= 4.5) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = LocalQueryEngine.formatMoney(rc.latestAmount, rc.currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Spend Breakdown Bars (tappable for drill-down!)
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
                            val isSelected = bucketFilter == bucket
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) color.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable { onBucketFilterChange(bucket) }
                                    .padding(vertical = 4.dp, horizontal = if (isSelected) 6.dp else 0.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(bucket.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal))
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
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        merchant,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

        // Recent Transactions + Type Filter Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Transactions (${summary.recentTransactions.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (bucketFilter != null) {
                        Surface(
                            shape = RoundedCornerShape(100),
                            color = bucketColor(bucketFilter).copy(alpha = 0.16f),
                            onClick = { onBucketFilterChange(null) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(bucketFilter.label, style = MaterialTheme.typography.labelSmall, color = bucketColor(bucketFilter))
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = bucketColor(bucketFilter), modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransactionTypeFilter.entries.forEach { tf ->
                        FilterPill(
                            label = tf.label,
                            selected = typeFilter == tf,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onTypeFilterChange(tf) }
                        )
                    }
                }
            }
        }

        if (summary.recentTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No transactions for these filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(summary.recentTransactions, key = { it.messageId }) { tx ->
                val incoming = tx.type == TransactionType.CREDIT || tx.type == TransactionType.REFUND
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { if (tx.threadKey.isNotBlank()) onOpenThread(tx.threadKey) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                tx.merchant,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildList {
                                add(tx.bucket.label)
                                if (tx.sender != tx.merchant) add(tx.sender)
                                tx.accountLast4?.let { add("••$it") }
                                add(formatRelativeTime(tx.timestamp))
                            }.joinToString(" · ")
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100))
            .background(if (selected) accent else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                RoundedCornerShape(100)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
