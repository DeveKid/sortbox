package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.AccountBalance
import com.sortbox.sms.data.model.RecurringCharge
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionItem
import com.sortbox.sms.data.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-Kotlin Finance 2.0 analytics: latest bank balances, recurring charges/SIPs/EMIs,
 * and RFC-4180 CSV export. Zero Android dependencies for fast JVM unit testing.
 */
object FinanceAnalytics {

    private const val DAY_MS = 86_400_000L
    private const val MIN_RECURRING_GAP_DAYS = 24.0
    private const val MAX_RECURRING_GAP_DAYS = 38.0
    private const val AMOUNT_TOLERANCE_FRAC = 0.12
    private val MERCHANT_NORM_REGEX = Regex("""[^a-z0-9]+""")

    /**
     * Extracts the most recently reported available balance for each bank + account last-4 pair.
     */
    fun extractLatestBalances(messages: List<SmsMessageEntity>): List<AccountBalance> {
        return messages
            .filter { it.balance != null && it.balance >= 0.0 && !it.isOutgoing }
            .sortedByDescending { it.timestamp }
            .groupBy { msg ->
                val bankKey = msg.displaySender.trim().uppercase(Locale.US)
                val acctKey = msg.accountLast4?.takeLast(4).orEmpty()
                "$bankKey|$acctKey"
            }
            .mapNotNull { (_, group) ->
                val latest = group.firstOrNull() ?: return@mapNotNull null
                AccountBalance(
                    bank = latest.displaySender,
                    accountLast4 = latest.accountLast4,
                    balance = latest.balance ?: return@mapNotNull null,
                    currency = latest.currency,
                    timestamp = latest.timestamp,
                    threadKey = latest.threadKey
                )
            }
            .sortedByDescending { it.timestamp }
    }

    /**
     * Detects likely monthly recurring debits (subscriptions, SIPs, EMIs, rent, broadband)
     * across raw messages (deduplicates automatically).
     */
    fun detectRecurring(messages: List<SmsMessageEntity>): List<RecurringCharge> =
        detectRecurringFromUnique(TransactionDeduplicator.deduplicate(messages).unique)

    /** Same as [detectRecurring], reusing already-deduplicated transactions to avoid double work. */
    fun detectRecurringFromUnique(uniqueMessages: List<SmsMessageEntity>): List<RecurringCharge> {
        val debits = uniqueMessages
            .filter { it.transactionType == TransactionType.DEBIT && (it.amount ?: 0.0) > 0.0 }
            .sortedBy { it.timestamp }

        val grouped = debits.groupBy { msg ->
            val merch = (msg.merchant ?: msg.displaySender).trim().lowercase(Locale.US)
                .replace(MERCHANT_NORM_REGEX, " ")
                .trim()
            if (merch.isBlank()) msg.displaySender.lowercase(Locale.US) else merch
        }

        val recurring = mutableListOf<RecurringCharge>()
        grouped.forEach { (_, list) ->
            if (list.size < 2) return@forEach

            // Check consecutive gaps for monthly cadence (24..38 days)
            val monthlyGaps = mutableListOf<Double>()
            for (i in 1 until list.size) {
                val gapDays = (list[i].timestamp - list[i - 1].timestamp).toDouble() / DAY_MS
                if (gapDays in MIN_RECURRING_GAP_DAYS..MAX_RECURRING_GAP_DAYS) {
                    monthlyGaps += gapDays
                }
            }
            if (monthlyGaps.isEmpty()) return@forEach

            // Check amount consistency across the series (within +/- 12% of median)
            val amounts = list.mapNotNull { it.amount }.sorted()
            val median = amounts[amounts.size / 2]
            val consistent = list.filter { m ->
                val a = m.amount ?: return@filter false
                abs(a - median) <= median * AMOUNT_TOLERANCE_FRAC
            }
            if (consistent.size < 2) return@forEach

            val avgIntervalMs = (monthlyGaps.average() * DAY_MS).toLong()
            val latest = consistent.last()
            val previous = consistent[consistent.size - 2]
            val prevAmt = previous.amount ?: 0.0
            val latestAmt = latest.amount ?: 0.0
            val avgAmount = consistent.mapNotNull { it.amount }.average()
            val pctChange = if (prevAmt > 0.0) ((latestAmt - prevAmt) / prevAmt) * 100.0 else 0.0

            recurring += RecurringCharge(
                merchant = latest.merchant ?: latest.displaySender,
                sender = latest.displaySender,
                bucket = latest.spendBucket ?: SpendBucket.SUBSCRIPTIONS,
                averageAmount = avgAmount,
                latestAmount = latestAmt,
                currency = latest.currency,
                occurrences = consistent.size,
                avgIntervalDays = monthlyGaps.average().toInt().coerceAtLeast(1),
                lastChargedAt = latest.timestamp,
                nextExpectedAt = latest.timestamp + avgIntervalMs,
                priceChangePct = if (abs(pctChange) >= 4.5) pctChange else 0.0,
                threadKey = latest.threadKey
            )
        }

        return recurring.sortedBy { it.nextExpectedAt }
    }

    /** Formats a list of transactions into RFC-4180 CSV safe for Excel/Sheets/LibreOffice Calc. */
    fun toCsv(items: List<TransactionItem>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Merchant,Bank,Account Last 4,Type,Category,Amount,Currency,UPI Ref,Message")
        items.forEach { tx ->
            val fields = listOf(
                dateFmt.format(Date(tx.timestamp)),
                tx.merchant,
                tx.sender,
                tx.accountLast4.orEmpty(),
                tx.type.name,
                tx.bucket.label,
                String.format(Locale.US, "%.2f", tx.amount),
                tx.currency,
                tx.upiRef.orEmpty(),
                tx.snippet.replace('\n', ' ').replace('\r', ' ')
            )
            sb.appendLine(fields.joinToString(",") { csvEscape(it) })
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        // Prevent CSV formula injection when opening in spreadsheet apps
        val neutralized = if (raw.firstOrNull() in listOf('=', '+', '-', '@')) "'$raw" else raw
        return if (neutralized.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${neutralized.replace("\"", "\"\"")}\""
        } else {
            neutralized
        }
    }
}
