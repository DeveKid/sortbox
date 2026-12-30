package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.DeliveryStatus

/**
 * Groups delivery/order SMS messages that share the same tracking/order reference ID
 * into a single unified shipment timeline card.
 */
data class ShipmentGroup(
    val groupKey: String,
    val displaySender: String,
    val threadKey: String,
    val trackingRef: String?,
    val latestStatus: DeliveryStatus?,
    val latestBody: String,
    val latestTimestamp: Long,
    val dueDateLabel: String?,
    val deliveryOtp: String?,
    /** Chronological order: oldest event first, newest event last. */
    val events: List<SmsMessageEntity>
)

object ShipmentGrouper {

    fun normalizeRef(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }
        return cleaned.takeIf { it.length >= 5 }
    }

    fun group(messages: List<SmsMessageEntity>): List<ShipmentGroup> {
        if (messages.isEmpty()) return emptyList()
        val deduped = messages.distinctBy { it.systemSmsId ?: it.id }

        val byRef = linkedMapOf<String, MutableList<SmsMessageEntity>>()
        deduped.forEach { msg ->
            val refKey = normalizeRef(msg.pnrOrRef)
            val key = if (refKey != null) "ref:$refKey" else "msg:${msg.systemSmsId ?: msg.id}"
            byRef.getOrPut(key) { mutableListOf() }.add(msg)
        }

        return byRef.map { (groupKey, groupMsgs) ->
            val chronological = groupMsgs.sortedBy { it.timestamp }
            val latest = chronological.last()
            val latestWithStatus = chronological.lastOrNull { it.deliveryStatus != null }
            val latestOtp = chronological.lastOrNull { !it.otpCode.isNullOrBlank() }?.otpCode
            val latestDue = chronological.lastOrNull { !it.dueDateLabel.isNullOrBlank() }?.dueDateLabel
            val ref = chronological.lastOrNull { !it.pnrOrRef.isNullOrBlank() }?.pnrOrRef

            // Prefer higher-precedence terminal status only if same timestamp; otherwise latest wins.
            val status = latestWithStatus?.deliveryStatus

            ShipmentGroup(
                groupKey = groupKey,
                displaySender = latest.displaySender,
                threadKey = latest.threadKey,
                trackingRef = ref,
                latestStatus = status,
                latestBody = latest.body,
                latestTimestamp = latest.timestamp,
                dueDateLabel = latestDue,
                deliveryOtp = latestOtp,
                events = chronological
            )
        }.sortedByDescending { it.latestTimestamp }
    }
}
