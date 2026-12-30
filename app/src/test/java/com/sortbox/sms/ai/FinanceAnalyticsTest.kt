package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionItem
import com.sortbox.sms.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceAnalyticsTest {

    private val dayMs = 86_400_000L

    private fun txMsg(
        id: Long,
        sender: String,
        merchant: String,
        amount: Double,
        ts: Long,
        accountLast4: String? = "4821",
        balance: Double? = null,
        bucket: SpendBucket = SpendBucket.SUBSCRIPTIONS
    ) = SmsMessageEntity(
        id = id,
        systemSmsId = id,
        threadKey = sender.lowercase(),
        sender = sender,
        displaySender = sender,
        body = "Rs. $amount debited to $merchant",
        timestamp = ts,
        category = SmsCategory.TRANSACTION,
        confidence = 0.95f,
        topReasonsJoined = "",
        amount = amount,
        currency = "INR",
        transactionType = TransactionType.DEBIT,
        accountLast4 = accountLast4,
        merchant = merchant,
        spendBucket = bucket,
        balance = balance
    )

    @Test
    fun extractsLatestBalancePerBankAndAccount() {
        val base = 1_767_000_000_000L
        val msgs = listOf(
            txMsg(1, "HDFC Bank", "Zomato", 500.0, base, "4821", balance = 48_000.0),
            txMsg(2, "HDFC Bank", "Swiggy", 300.0, base + dayMs, "4821", balance = 47_700.0),
            txMsg(3, "ICICI Bank", "Amazon", 1200.0, base + 2 * dayMs, "5493", balance = 95_400.0),
            txMsg(4, "HDFC Bank", "Book", 200.0, base + 3 * dayMs, "9911", balance = 12_500.0)
        )
        val balances = FinanceAnalytics.extractLatestBalances(msgs)
        assertEquals(3, balances.size)
        val hdfc4821 = balances.first { it.bank == "HDFC Bank" && it.accountLast4 == "4821" }
        assertEquals(47_700.0, hdfc4821.balance, 0.01)
    }

    @Test
    fun detectsMonthlyRecurringChargeAndPriceIncrease() {
        val base = 1_760_000_000_000L
        val msgs = listOf(
            txMsg(1, "HDFC Bank", "Netflix", 649.0, base),
            txMsg(2, "HDFC Bank", "Netflix", 699.0, base + 30L * dayMs),
            txMsg(3, "HDFC Bank", "Zomato", 420.0, base + 5L * dayMs),
            txMsg(4, "HDFC Bank", "Zomato", 410.0, base + 8L * dayMs)
        )
        val recurring = FinanceAnalytics.detectRecurring(msgs)
        assertEquals(1, recurring.size)
        val r = recurring.first()
        assertEquals("Netflix", r.merchant)
        assertEquals(2, r.occurrences)
        assertEquals(30, r.avgIntervalDays)
        assertTrue(r.priceChangePct > 7.0)
    }

    @Test
    fun csvEscapesQuotesCommasAndNeutralizesFormulas() {
        val items = listOf(
            TransactionItem(
                messageId = 1,
                threadKey = "hdfc",
                sender = "HDFC Bank",
                merchant = "=HYPERLINK(\"bad\")",
                amount = 149.5,
                currency = "INR",
                type = TransactionType.DEBIT,
                bucket = SpendBucket.FOOD,
                accountLast4 = "4821",
                upiRef = "123456",
                timestamp = 1_767_000_000_000L,
                snippet = "Paid, \"thanks\""
            )
        )
        val csv = FinanceAnalytics.toCsv(items)
        assertTrue(csv.startsWith("Date,Merchant,Bank,Account Last 4,Type,Category,Amount,Currency,UPI Ref,Message"))
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"bad\"\")\""))
        assertTrue(csv.contains("\"Paid, \"\"thanks\"\"\""))
    }
}
