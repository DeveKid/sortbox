package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class DedupeResult(
    val unique: List<SmsMessageEntity>,
    val duplicatesMerged: Int
)

/**
 * Pure-Kotlin transaction & SMS deduplicator (hash-bucketed to avoid O(N^2) scans / ANRs).
 * Collapses:
 *  1) Duplicate DB rows sharing the same systemSmsId
 *  2) Duplicate bank SMS sharing the same UPI Ref / UTR / RRN
 *  3) Exact duplicate message text from the same sender within 72h
 *  4) Dual-route / follow-up alerts with the exact same type, amount, currency,
 *     and account/bank within 24 hours.
 * Also filters out loan/limit/offer marketing SMS that are not real transactions.
 */
object TransactionDeduplicator {

    private val WHITESPACE_REGEX = Regex("""\s+""")

    private val NON_TX_NOISE_PHRASES = listOf(
        "pre-approved", "pre approved", "continue disbursement", "disbursement",
        "eligible for", "instant loan", "personal loan", "loan offer",
        "apply now", "click here to apply", "get up to", "avail up to",
        "loan amount", "upgrade your card", "credit limit increased",
        "increase your limit", "activate your card", "complete your application",
        "resume your application", "finish your kyc", "zero processing fee",
        "interest rate starting", "emi starting"
    )

    fun isLikelyNonTransactionNoise(body: String): Boolean {
        val lower = body.lowercase(Locale.US)
        if (NON_TX_NOISE_PHRASES.any { lower.contains(it) }) return true
        // Promotional messages that advertise discounts/cashback offers rather than confirming a txn
        val hasPromoSignal = lower.contains("flat ") || lower.contains("% off") || lower.contains("coupon") || lower.contains("unsubscribe")
        val hasRealTxVerb = lower.contains("debited from") || lower.contains("credited to") || lower.contains("spent on") || lower.contains("withdrawn from")
        return hasPromoSignal && !hasRealTxVerb
    }

    private data class CandidateEntry(
        val msg: SmsMessageEntity,
        val normBody: String,
        val amountPaise: Long,
        val currencyUpper: String,
        val refClean: String?,
        val bodyKey: String,
        val coreKey: String
    )

    fun deduplicate(messages: List<SmsMessageEntity>): DedupeResult {
        if (messages.isEmpty()) return DedupeResult(emptyList(), 0)

        // Prefer real Transaction category & exclude scam/promo noise
        val candidates = messages
            .filter {
                it.category == SmsCategory.TRANSACTION &&
                    it.amount != null &&
                    it.amount > 0.0 &&
                    it.transactionType != null &&
                    it.spamScore < 35 &&
                    !isLikelyNonTransactionNoise(it.body)
            }
            // Sort richest first within close timestamps, otherwise newest first
            .sortedWith(
                compareByDescending<SmsMessageEntity> { richnessScore(it) }
                    .thenByDescending { it.timestamp }
            )
            .map { msg ->
                val normBody = normalizeSnippet(msg.body)
                val paise = ((msg.amount ?: 0.0) * 100.0).roundToLong()
                val curr = msg.currency.uppercase(Locale.US)
                val ref = msg.upiRef?.trim()?.takeIf { it.isNotBlank() }
                CandidateEntry(
                    msg = msg,
                    normBody = normBody,
                    amountPaise = paise,
                    currencyUpper = curr,
                    refClean = ref,
                    bodyKey = "${msg.threadKey}|$normBody",
                    coreKey = "${msg.transactionType}|$paise|$curr"
                )
            }

        val seenSystemIds = HashSet<Long>(candidates.size)
        val seenUpiRefs = HashSet<String>(candidates.size)
        val byBodyKey = HashMap<String, MutableList<CandidateEntry>>()
        val byCoreKey = HashMap<String, MutableList<CandidateEntry>>()
        val kept = ArrayList<SmsMessageEntity>(candidates.size)
        var merged = 0

        for (entry in candidates) {
            val msg = entry.msg

            // 1. Exact systemSmsId duplicate
            val sysId = msg.systemSmsId
            if (sysId != null && !seenSystemIds.add(sysId)) {
                merged++
                continue
            }

            // 2. Exact UPI/UTR ref duplicate
            val ref = entry.refClean?.takeIf { it.length >= 6 }
            if (ref != null && !seenUpiRefs.add(ref)) {
                merged++
                continue
            }

            // 3. Exact same normalized message text from same sender within 72h (O(1) bucket)
            val bodyMatches = byBodyKey[entry.bodyKey]
            val isBodyDup = bodyMatches != null && bodyMatches.any { existing ->
                val differentExplicitRefs = existing.refClean != null &&
                    entry.refClean != null &&
                    existing.refClean != entry.refClean
                !differentExplicitRefs && abs(existing.msg.timestamp - msg.timestamp) <= 72L * 3_600_000L
            }
            if (isBodyDup) {
                merged++
                continue
            }

            // 4. Semantic same-transaction alert within 24h (O(1) bucket by type+amount+currency)
            val coreMatches = byCoreKey[entry.coreKey]
            val isSemanticDup = coreMatches != null && coreMatches.any { existing ->
                val differentExplicitRefs = existing.refClean != null &&
                    entry.refClean != null &&
                    existing.refClean != entry.refClean
                if (differentExplicitRefs) return@any false

                if (abs(existing.msg.timestamp - msg.timestamp) > 24L * 3_600_000L) {
                    return@any false
                }

                val sameAccount = when {
                    !existing.msg.accountLast4.isNullOrBlank() && !msg.accountLast4.isNullOrBlank() ->
                        existing.msg.accountLast4 == msg.accountLast4
                    else -> existing.msg.threadKey == msg.threadKey
                }
                val sameBank = existing.msg.threadKey == msg.threadKey ||
                    existing.msg.displaySender.equals(msg.displaySender, ignoreCase = true)

                sameAccount || sameBank
            }
            if (isSemanticDup) {
                merged++
                continue
            }

            kept += msg
            byBodyKey.getOrPut(entry.bodyKey) { mutableListOf() }.add(entry)
            byCoreKey.getOrPut(entry.coreKey) { mutableListOf() }.add(entry)
        }

        // Return chronologically newest first
        return DedupeResult(
            unique = kept.sortedByDescending { it.timestamp },
            duplicatesMerged = merged
        )
    }

    private fun richnessScore(msg: SmsMessageEntity): Int {
        var score = 0
        if (msg.userOverridden) score += 10
        if (!msg.upiRef.isNullOrBlank()) score += 4
        if (!msg.accountLast4.isNullOrBlank()) score += 3
        if (msg.balance != null) score += 2
        if (!msg.merchant.isNullOrBlank() && msg.merchant != msg.displaySender) score += 2
        return score
    }

    private fun normalizeSnippet(body: String): String =
        body.lowercase(Locale.US)
            .replace(WHITESPACE_REGEX, " ")
            .trim()
}
