package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionDeduplicatorTest {

    private fun tx(
        id: Long,
        sysId: Long? = null,
        threadKey: String = "IDFCFB",
        sender: String = "IDFC FIRST",
        amount: Double = 181188.0,
        type: TransactionType = TransactionType.CREDIT,
        last4: String? = null,
        upiRef: String? = null,
        ts: Long = 1_700_000_000_000L,
        body: String = "Your A/C credited with INR $amount",
        category: SmsCategory = SmsCategory.TRANSACTION
    ) = SmsMessageEntity(
        id = id,
        systemSmsId = sysId,
        threadKey = threadKey,
        sender = sender,
        displaySender = sender,
        body = body,
        timestamp = ts,
        category = category,
        confidence = 0.95f,
        topReasonsJoined = "",
        amount = amount,
        currency = "INR",
        transactionType = type,
        accountLast4 = last4,
        upiRef = upiRef
    )

    @Test
    fun collapsesDuplicateSystemIdsAndDualRouteBankAlerts() {
        val base = 1_700_000_000_000L
        val messages = listOf(
            tx(id = 1, sysId = 101, amount = 181188.0, last4 = null, ts = base),
            tx(id = 2, sysId = 101, amount = 181188.0, last4 = null, ts = base),
            tx(id = 3, sysId = 102, amount = 181188.0, last4 = "5493", ts = base - 2 * 3_600_000L),
            tx(id = 4, sysId = 103, amount = 181188.0, last4 = "5493", ts = base - 2 * 3_600_000L),
            tx(id = 5, sysId = 201, amount = 280.0, last4 = "5493", ts = base - 8 * 3_600_000L),
            tx(id = 6, sysId = 202, amount = 280.0, last4 = "5493", ts = base - 8 * 3_600_000L)
        )
        val res = TransactionDeduplicator.deduplicate(messages)
        assertEquals(2, res.unique.size)
        assertEquals(4, res.duplicatesMerged)
        // Prefers the richer record with accountLast4 = 5493
        assertEquals("5493", res.unique.first { it.amount == 181188.0 }.accountLast4)
    }

    @Test
    fun filtersOutLoanOffersAndDisbursementNoise() {
        val messages = listOf(
            tx(
                id = 1,
                threadKey = "YESBNK",
                sender = "Yes Bank",
                amount = 2220000.0,
                type = TransactionType.DEBIT,
                body = "Pre-approved personal loan of Rs. 22,20,000! Click here to continue disbursement."
            ),
            tx(
                id = 2,
                threadKey = "HDFCBK",
                sender = "HDFC Bank",
                amount = 649.0,
                type = TransactionType.DEBIT,
                body = "Rs. 649 debited from A/c XX4821 to ZOMATO via UPI Ref 636491204812"
            )
        )
        val res = TransactionDeduplicator.deduplicate(messages)
        assertEquals(1, res.unique.size)
        assertEquals(649.0, res.unique.first().amount ?: 0.0, 0.01)
    }

    @Test
    fun rejectsBadMerchantNamesLikeCurrencyOrDisbursement() {
        assertTrue(TransactionDeduplicator.isLikelyNonTransactionNoise("Apply now to continue disbursement of Rs. 31,80,000"))
        val entities = EntityExtractor.extract("VM-HDFCBK-S", "Rs. 280.00 credited to Rs. 280.00 A/c XX5493")
        assertTrue(entities.merchant == null || !entities.merchant!!.startsWith("Rs", ignoreCase = true))
    }

    @Test
    fun keepsDistinctTransactionsWithDifferentUpiRefs() {
        val base = 1_700_000_000_000L
        val messages = listOf(
            tx(id = 1, sysId = 1, amount = 500.0, type = TransactionType.DEBIT, upiRef = "111111111111", ts = base),
            tx(id = 2, sysId = 2, amount = 500.0, type = TransactionType.DEBIT, upiRef = "222222222222", ts = base + 60_000L)
        )
        val res = TransactionDeduplicator.deduplicate(messages)
        assertEquals(2, res.unique.size)
        assertEquals(0, res.duplicatesMerged)
    }

    @Test
    fun deduplicatesTwoThousandMessagesQuickly() {
        val base = 1_700_000_000_000L
        val messages = (1..2000).map { i ->
            tx(
                id = i.toLong(),
                sysId = i.toLong(),
                threadKey = if (i % 2 == 0) "HDFCBK" else "ICICIB",
                sender = if (i % 2 == 0) "HDFC Bank" else "ICICI Bank",
                amount = (i % 400 + 100).toDouble(),
                type = if (i % 5 == 0) TransactionType.CREDIT else TransactionType.DEBIT,
                last4 = if (i % 2 == 0) "4821" else "5493",
                ts = base - i * 3_600_000L,
                body = "Rs. ${i % 400 + 100}.00 debited from A/c XX4821   at   MERCHANT$i"
            )
        }
        val startMs = System.nanoTime() / 1_000_000L
        val res = TransactionDeduplicator.deduplicate(messages)
        val elapsedMs = (System.nanoTime() / 1_000_000L) - startMs
        assertTrue("Expected non-empty dedupe result", res.unique.isNotEmpty())
        assertTrue("Expected dedupe < 1000ms, took ${elapsedMs}ms", elapsedMs < 1000L)
    }
}
