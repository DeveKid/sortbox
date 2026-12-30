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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sortbox.sms.ai.ShipmentGroup
import com.sortbox.sms.data.model.DeliveryStatus
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.TimeRangeFilter
import com.sortbox.sms.ui.components.GlassCard
import com.sortbox.sms.ui.components.formatRelativeTime
import com.sortbox.sms.ui.theme.LocalIsDarkTheme
import com.sortbox.sms.ui.theme.SuccessGreen
import com.sortbox.sms.ui.theme.WarningAmber
import com.sortbox.sms.ui.theme.accentColor

private enum class OrderFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DELIVERED("Delivered"),
    ISSUES("Returns & Delayed")
}

private fun DeliveryStatus?.badgeStyle(isDark: Boolean): Triple<Color, ImageVector, String> = when (this) {
    DeliveryStatus.OUT_FOR_DELIVERY -> Triple(if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488), Icons.Rounded.LocalShipping, "Out for delivery")
    DeliveryStatus.SHIPPED -> Triple(if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7), Icons.Rounded.Inventory2, "Shipped")
    DeliveryStatus.DELIVERED -> Triple(SuccessGreen, Icons.Rounded.CheckCircle, "Delivered")
    DeliveryStatus.DELAYED -> Triple(WarningAmber, Icons.Rounded.Schedule, "Delayed")
    DeliveryStatus.RETURNED -> Triple(if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48), Icons.AutoMirrored.Rounded.AssignmentReturn, "Return / Exchange")
    DeliveryStatus.ORDER_PLACED, null -> Triple(if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED), Icons.Rounded.Inventory2, this?.label ?: "Order update")
}

@Composable
fun OrdersScreen(
    orders: List<ShipmentGroup>,
    timeRange: TimeRangeFilter,
    onTimeRangeChange: (TimeRangeFilter) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onOpenThread: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val accent = SmsCategory.SHOPPING.accentColor(isDark)
    var filter by remember { mutableStateOf(OrderFilter.ALL) }
    val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }

    val activeCount = orders.count {
        it.latestStatus == DeliveryStatus.OUT_FOR_DELIVERY ||
            it.latestStatus == DeliveryStatus.SHIPPED ||
            it.latestStatus == DeliveryStatus.ORDER_PLACED
    }
    val deliveredCount = orders.count { it.latestStatus == DeliveryStatus.DELIVERED }
    val issueCount = orders.count {
        it.latestStatus == DeliveryStatus.DELAYED || it.latestStatus == DeliveryStatus.RETURNED
    }

    val filtered = remember(orders, filter) {
        orders.filter { g ->
            when (filter) {
                OrderFilter.ALL -> true
                OrderFilter.ACTIVE -> g.latestStatus == DeliveryStatus.OUT_FOR_DELIVERY ||
                    g.latestStatus == DeliveryStatus.SHIPPED ||
                    g.latestStatus == DeliveryStatus.ORDER_PLACED
                OrderFilter.DELIVERED -> g.latestStatus == DeliveryStatus.DELIVERED
                OrderFilter.ISSUES -> g.latestStatus == DeliveryStatus.DELAYED ||
                    g.latestStatus == DeliveryStatus.RETURNED
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Orders & Deliveries", style = MaterialTheme.typography.headlineMedium)
                val totalEvents = orders.sumOf { it.events.size }
                val timelineNote = if (totalEvents > orders.size) " · $totalEvents updates grouped" else ""
                Text(
                    "${orders.size} shipment(s) · ${timeRange.label}$timelineNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                listOf(
                    TimeRangeFilter.LAST_1_MONTH,
                    TimeRangeFilter.LAST_3_MONTHS,
                    TimeRangeFilter.LAST_6_MONTHS,
                    TimeRangeFilter.ALL_TIME
                ).forEach { range ->
                    val selected = timeRange == range
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(100))
                            .clickable { onTimeRangeChange(range) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = range.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Compact Status Summary Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OrderStatTile(modifier = Modifier.weight(1f), count = activeCount, label = "Active", color = accent)
                OrderStatTile(modifier = Modifier.weight(1f), count = deliveredCount, label = "Delivered", color = SuccessGreen)
                OrderStatTile(modifier = Modifier.weight(1f), count = issueCount, label = "Delayed/Ret.", color = WarningAmber)
            }
        }

        // Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrderFilter.entries.forEach { itemFilter ->
                    val selected = filter == itemFilter
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100))
                            .background(if (selected) accent else MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                RoundedCornerShape(100)
                            )
                            .clickable { filter = itemFilter }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = itemFilter.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) Color(0xFF042F2E) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        "No shipments match this filter.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.groupKey }) { group ->
                val (statusColor, statusIcon, statusLabel) = group.latestStatus.badgeStyle(isDark)
                val hasTimeline = group.events.size > 1
                val isExpanded = expandedKeys[group.groupKey] == true

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (group.latestStatus == DeliveryStatus.OUT_FOR_DELIVERY) {
                        statusColor.copy(alpha = 0.48f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    },
                    onClick = { onOpenThread(group.threadKey) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(statusColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = group.displaySender,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = statusColor
                                        )
                                        group.dueDateLabel?.let {
                                            Text(
                                                text = "· $it",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = formatRelativeTime(group.latestTimestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = group.latestBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Quick Copy Chips for Tracking AWB / Order ID, Doorstep OTP, and Timeline toggle
                        if (!group.trackingRef.isNullOrBlank() || !group.deliveryOtp.isNullOrBlank() || hasTimeline) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                group.trackingRef?.let { ref ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        onClick = { onCopyText("Tracking ID", ref) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = "ID: $ref",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy ID",
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                group.deliveryOtp?.let { otp ->
                                    val otpColor = SmsCategory.OTP.accentColor(isDark)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = otpColor.copy(alpha = 0.16f),
                                        onClick = { onCopyText("Delivery OTP", otp) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = "OTP $otp",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = otpColor
                                            )
                                            Icon(
                                                Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy Delivery OTP",
                                                modifier = Modifier.size(12.dp),
                                                tint = otpColor
                                            )
                                        }
                                    }
                                }
                                if (hasTimeline) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = statusColor.copy(alpha = 0.13f),
                                        onClick = { expandedKeys[group.groupKey] = !isExpanded }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "${group.events.size} updates",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = statusColor
                                            )
                                            Icon(
                                                if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = "Toggle timeline",
                                                modifier = Modifier.size(14.dp),
                                                tint = statusColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable Unified Shipment Timeline
                        AnimatedVisibility(visible = hasTimeline && isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                group.events.asReversed().forEachIndexed { idx, ev ->
                                    val (evColor, _, evLabel) = ev.deliveryStatus.badgeStyle(isDark)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (idx == 0) evColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = evLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (idx == 0) evColor else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = formatRelativeTime(ev.timestamp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = ev.body,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderStatTile(
    count: Int,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        containerColor = color.copy(alpha = 0.10f),
        borderColor = color.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
