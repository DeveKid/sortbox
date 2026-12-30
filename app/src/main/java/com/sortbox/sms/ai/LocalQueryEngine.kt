package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.QueryAnswer
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import java.text.NumberFormat
import java.util.Locale

/**
 * Offline natural-language query engine ("Ask Your Inbox").
 * Answers financial, OTP, bill, travel, and spam queries directly from local Room records
 * in < 5ms with zero cloud calls. Designed alongside LocalModelProvider for optional Gemma/LiteRT upgrade.
 */
object LocalQueryEngine {

    fun answer(query: String, messages: List<SmsMessageEntity>): QueryAnswer {
        val q = query.trim().lowercase(Locale.US)
        if (q.isBlank()) {
            return QueryAnswer(
                headline = "Ask anything offline",
                detail = "Try: \"How much did I spend on food?\", \"Show HDFC debits\", \"Any bills due?\", or \"Latest OTP\"",
                matchedMessageIds = emptyList(),
                chips = listOf("Total spent", "Food spend", "Bills due", "Latest OTP", "Suspicious SMS")
            )
        }

        // 1. OTP queries
        if (q.contains("otp") || q.contains("verification code") || q.contains("passcode")) {
            val otps = messages.filter { !it.otpCode.isNullOrBlank() }.sortedByDescending { it.timestamp }
            val latest = otps.firstOrNull()
            return if (latest != null) {
                QueryAnswer(
                    headline = "Latest OTP from ${latest.displaySender}",
                    detail = "Found ${otps.size} OTP message(s) stored locally.",
                    matchedMessageIds = otps.take(8).map { it.id },
                    highlightedValue = latest.otpCode,
                    chips = listOf("Delete old OTPs", "Recent debits")
                )
            } else {
                QueryAnswer(
                    headline = "No OTPs found",
                    detail = "Your inbox currently has zero active OTP codes.",
                    matchedMessageIds = emptyList()
                )
            }
        }

        // 2. Spam / Phishing queries
        if (q.contains("spam") || q.contains("scam") || q.contains("suspicious") || q.contains("phish")) {
            val spam = messages.filter { it.category == SmsCategory.SPAM || it.spamScore >= 45 }
                .sortedByDescending { it.spamScore }
            return QueryAnswer(
                headline = "${spam.size} suspicious message(s) caught",
                detail = if (spam.isEmpty()) "All clear! No phishing or spam SMS detected." else "Flagged offline by Sortbox Scam Guard.",
                matchedMessageIds = spam.map { it.id },
                highlightedValue = "${spam.size} flagged"
            )
        }

        // 2.5. Shopping / Delivery / Order tracking queries
        if (q.contains("order") || q.contains("deliver") || q.contains("package") || q.contains("parcel") || q.contains("ship") || q.contains("tracking") || q.contains("awb") || q.contains("courier")) {
            val orders = messages.filter { it.category == SmsCategory.SHOPPING || it.deliveryStatus != null }
                .sortedByDescending { it.timestamp }
            val activeCount = orders.count { it.deliveryStatus?.name == "OUT_FOR_DELIVERY" || it.deliveryStatus?.name == "SHIPPED" || it.deliveryStatus?.name == "DELAYED" }
            return QueryAnswer(
                headline = if (orders.isEmpty()) "No orders or deliveries found" else "${orders.size} order/delivery update(s)",
                detail = if (activeCount > 0) "$activeCount shipment(s) currently in transit or out for delivery." else "Extracted directly from courier and store SMS.",
                matchedMessageIds = orders.map { it.id },
                highlightedValue = if (activeCount > 0) "$activeCount active" else "${orders.size} orders",
                chips = listOf("Bills due", "Latest OTP")
            )
        }

        // 3. Bills / Reminders / Travel queries
        if (q.contains("bill") || q.contains("due") || q.contains("reminder") || q.contains("flight") || q.contains("train") || q.contains("pnr")) {
            val reminders = messages.filter {
                it.category == SmsCategory.REMINDER ||
                    (q.contains("flight") && it.body.lowercase(Locale.US).contains("flight")) ||
                    (q.contains("train") && (it.body.lowercase(Locale.US).contains("train") || it.body.lowercase(Locale.US).contains("pnr")))
            }.sortedByDescending { it.timestamp }
            val dueTotal = reminders.filter { it.transactionType == TransactionType.BILL_DUE }.sumOf { it.amount ?: 0.0 }
            val highlight = if (dueTotal > 0.0) formatMoney(dueTotal, "INR") else "${reminders.size} alert(s)"
            return QueryAnswer(
                headline = if (reminders.isEmpty()) "No upcoming bills or trips" else "${reminders.size} bill/travel reminder(s)",
                detail = if (dueTotal > 0.0) "Total upcoming bill amount detected: ${formatMoney(dueTotal, "INR")}." else "Extracted directly from local SMS alerts.",
                matchedMessageIds = reminders.map { it.id },
                highlightedValue = highlight
            )
        }

        // 4. Spend / Finance queries
        val spendKeywords = listOf("spend", "spent", "debit", "paid", "expense", "cost", "credit", "received", "salary", "refund", "how much", "total", "food", "swiggy", "zomato", "amazon", "uber", "shopping", "grocery", "groceries", "travel", "hdfc", "icici", "sbi", "axis", "idfc", "yes bank")
        if (spendKeywords.any { q.contains(it) }) {
            val isCreditQuery = q.contains("credit") || q.contains("received") || q.contains("salary") || q.contains("income") || q.contains("refund")
            val now = System.currentTimeMillis()
            val timeCutoff = when {
                q.contains("today") -> now - 86_400_000L
                q.contains("this week") || q.contains("last 7") -> now - 7L * 86_400_000L
                q.contains("this month") -> {
                    java.util.Calendar.getInstance().apply {
                        timeInMillis = now
                        set(java.util.Calendar.DAY_OF_MONTH, 1)
                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                        set(java.util.Calendar.MINUTE, 0)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
                q.contains("last month") || q.contains("last 1 month") || q.contains("30 days") -> now - 30L * 86_400_000L
                q.contains("last 3 month") || q.contains("3 months") -> now - 90L * 86_400_000L
                q.contains("last 6 month") || q.contains("6 months") -> now - 180L * 86_400_000L
                q.contains("this year") || q.contains("last year") -> now - 365L * 86_400_000L
                else -> 0L
            }

            val bucketFilter = when {
                q.contains("food") || q.contains("dining") || q.contains("swiggy") || q.contains("zomato") -> SpendBucket.FOOD
                q.contains("travel") || q.contains("uber") || q.contains("flight") || q.contains("train") || q.contains("fuel") -> SpendBucket.TRAVEL
                q.contains("shop") || q.contains("amazon") || q.contains("flipkart") || q.contains("myntra") -> SpendBucket.SHOPPING
                q.contains("grocer") || q.contains("blinkit") || q.contains("zepto") -> SpendBucket.GROCERIES
                q.contains("subscription") || q.contains("netflix") || q.contains("spotify") -> SpendBucket.SUBSCRIPTIONS
                else -> null
            }

            val keywordTerms = listOf("hdfc", "icici", "sbi", "axis", "kotak", "idfc", "yes bank", "zomato", "swiggy", "amazon", "flipkart", "uber", "ola", "blinkit", "zepto", "netflix", "spotify", "airtel", "jio", "bescom")
                .filter { q.contains(it) }

            val timeScoped = if (timeCutoff > 0L) messages.filter { it.timestamp >= timeCutoff } else messages
            val deduped = TransactionDeduplicator.deduplicate(timeScoped)

            val txMessages = deduped.unique.filter { msg ->
                val typeOk = if (isCreditQuery) {
                    msg.transactionType == TransactionType.CREDIT || msg.transactionType == TransactionType.REFUND
                } else {
                    msg.transactionType == TransactionType.DEBIT
                }
                if (!typeOk) return@filter false
                val bucketOk = bucketFilter == null || msg.spendBucket == bucketFilter
                val keywordOk = keywordTerms.isEmpty() || keywordTerms.any { kw ->
                    msg.body.lowercase(Locale.US).contains(kw) ||
                        msg.displaySender.lowercase(Locale.US).contains(kw) ||
                        (msg.merchant?.lowercase(Locale.US)?.contains(kw) == true)
                }
                bucketOk && keywordOk
            }

            val total = txMessages.sumOf { it.amount ?: 0.0 }
            val currency = txMessages.firstOrNull()?.currency ?: "INR"
            val label = when {
                keywordTerms.isNotEmpty() -> keywordTerms.joinToString(", ") { it.uppercase(Locale.US) }
                bucketFilter != null -> bucketFilter.label
                isCreditQuery -> "Credits & Refunds"
                else -> "Total Debit Spend"
            }
            val dedupeNote = if (deduped.duplicatesMerged > 0) " (${deduped.duplicatesMerged} duplicate alert(s) merged)" else ""

            return QueryAnswer(
                headline = "$label · ${txMessages.size} unique txn(s)",
                detail = if (txMessages.isEmpty()) "No matching local transactions found." else "Deduplicated from verified transaction SMS$dedupeNote.",
                matchedMessageIds = txMessages.map { it.id },
                highlightedValue = formatMoney(total, currency),
                chips = listOf("This month", "Last month", "Food spend", "Bills due")
            )
        }

        // 5. Fallback local full-text search
        val tokens = q.split(Regex("""\s+""")).filter { it.length >= 2 }
        val matches = messages.filter { msg ->
            val hay = "${msg.displaySender} ${msg.sender} ${msg.body} ${msg.merchant.orEmpty()}".lowercase(Locale.US)
            tokens.all { hay.contains(it) }
        }.sortedByDescending { it.timestamp }

        return QueryAnswer(
            headline = "${matches.size} message(s) matched \"$query\"",
            detail = "Instant on-device search across sender, body, and extracted merchant.",
            matchedMessageIds = matches.take(20).map { it.id },
            highlightedValue = "${matches.size} hits"
        )
    }

    fun formatMoney(amount: Double, currency: String = "INR"): String {
        val locale = when (currency.uppercase(Locale.US)) {
            "USD" -> Locale.US
            "GBP" -> Locale.UK
            "EUR" -> Locale.GERMANY
            else -> Locale("en", "IN")
        }
        val symbol = when (currency.uppercase(Locale.US)) {
            "USD" -> "$"
            "GBP" -> "£"
            "EUR" -> "€"
            else -> "₹"
        }
        val nf = NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return "$symbol${nf.format(amount)}"
    }
}
