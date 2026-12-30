package com.sortbox.sms.ai

import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalQueryEngineTest {

    private val sampleMessages = listOf(
        SmsMessageEntity(
            id = 1, threadKey = "HDFCBK", sender = "VM-HDFCBK-S", displaySender = "HDFC Bank",
            body = "Rs. 649 debited to ZOMATO", timestamp = 1000L, category = SmsCategory.TRANSACTION,
            confidence = 0.96f, topReasonsJoined = "", amount = 649.0, currency = "INR",
            transactionType = TransactionType.DEBIT, merchant = "Zomato", spendBucket = SpendBucket.FOOD
        ),
        SmsMessageEntity(
            id = 2, threadKey = "ICICIB", sender = "AD-ICICIB-S", displaySender = "ICICI Bank",
            body = "Rs. 2499 spent at AMAZON", timestamp = 2000L, category = SmsCategory.TRANSACTION,
            confidence = 0.95f, topReasonsJoined = "", amount = 2499.0, currency = "INR",
            transactionType = TransactionType.DEBIT, merchant = "Amazon", spendBucket = SpendBucket.SHOPPING
        ),
        SmsMessageEntity(
            id = 3, threadKey = "SWIGGY", sender = "AD-SWIGGY-S", displaySender = "Swiggy",
            body = "Your OTP is 9045", timestamp = 3000L, category = SmsCategory.OTP,
            confidence = 0.98f, topReasonsJoined = "", otpCode = "9045"
        ),
        SmsMessageEntity(
            id = 4, threadKey = "BESCOM", sender = "JD-BESCOM-S", displaySender = "BESCOM",
            body = "Bill due Rs. 1920", timestamp = 4000L, category = SmsCategory.REMINDER,
            confidence = 0.92f, topReasonsJoined = "", amount = 1920.0, currency = "INR",
            transactionType = TransactionType.BILL_DUE, dueDateLabel = "06 Jan 2027"
        ),
        SmsMessageEntity(
            id = 5, threadKey = "DELHIV", sender = "AX-DELHIV-S", displaySender = "Delhivery",
            body = "AWB77129041 out for delivery today. Delivery OTP 4912.", timestamp = 5000L, category = SmsCategory.SHOPPING,
            confidence = 0.95f, topReasonsJoined = "", pnrOrRef = "AWB77129041", otpCode = "4912",
            deliveryStatus = com.sortbox.sms.data.model.DeliveryStatus.OUT_FOR_DELIVERY
        )
    )

    @Test
    fun answersFoodSpendQuery() {
        val ans = LocalQueryEngine.answer("How much did I spend on food?", sampleMessages)
        assertEquals("₹649", ans.highlightedValue)
        assertEquals(listOf(1L), ans.matchedMessageIds)
    }

    @Test
    fun answersLatestOtpQuery() {
        val ans = LocalQueryEngine.answer("latest otp", sampleMessages)
        assertEquals("4912", ans.highlightedValue)
        assertTrue(ans.matchedMessageIds.contains(5L))
    }

    @Test
    fun answersBillsDueQuery() {
        val ans = LocalQueryEngine.answer("any bills due?", sampleMessages)
        assertEquals("₹1,920", ans.highlightedValue)
        assertTrue(ans.matchedMessageIds.contains(4L))
    }

    @Test
    fun answersDeliveriesQuery() {
        val ans = LocalQueryEngine.answer("my deliveries", sampleMessages)
        assertEquals("1 active", ans.highlightedValue)
        assertEquals(listOf(5L), ans.matchedMessageIds)
    }

    @Test
    fun billsDueExcludesMaintenanceAndRespectsTimeRange() {
        val now = 1_800_000_000_000L
        val msgs = listOf(
            SmsMessageEntity(
                id = 10, threadKey = "HDFCBK", sender = "HDFCBK", displaySender = "HDFC Bank",
                body = "Total bill due Rs. 5000 due date 05 Jan", timestamp = now - 2L * 86_400_000L,
                category = SmsCategory.REMINDER, confidence = 0.95f, topReasonsJoined = "",
                amount = 5000.0, currency = "INR", transactionType = TransactionType.BILL_DUE, dueDateLabel = "05 Jan"
            ),
            SmsMessageEntity(
                id = 11, threadKey = "HDFCBK", sender = "HDFCBK", displaySender = "HDFC Bank",
                body = "Reminder: Total bill due Rs. 5000 due date 05 Jan", timestamp = now - 1L * 86_400_000L,
                category = SmsCategory.REMINDER, confidence = 0.95f, topReasonsJoined = "",
                amount = 5000.0, currency = "INR", transactionType = TransactionType.BILL_DUE, dueDateLabel = "05 Jan"
            ),
            SmsMessageEntity(
                id = 12, threadKey = "ICICIB", sender = "ICICIB", displaySender = "ICICI Bank",
                body = "Total bill due Rs. 99000", timestamp = now - 120L * 86_400_000L,
                category = SmsCategory.REMINDER, confidence = 0.95f, topReasonsJoined = "",
                amount = 99000.0, currency = "INR", transactionType = TransactionType.BILL_DUE
            ),
            SmsMessageEntity(
                id = 13, threadKey = "AXISBK", sender = "AXISBK", displaySender = "Axis Bank",
                body = "Due to scheduled maintenance, txns unavailable", timestamp = now - 1L * 86_400_000L,
                category = SmsCategory.REMINDER, confidence = 0.8f, topReasonsJoined = "",
                amount = 2000.0, currency = "INR", transactionType = TransactionType.BILL_DUE
            )
        )
        val ans = LocalQueryEngine.answer("any bills due", msgs, com.sortbox.sms.data.model.TimeRangeFilter.LAST_1_MONTH, now)
        assertEquals("₹5,000", ans.highlightedValue)
        assertEquals(1, ans.matchedMessageIds.size)
    }
}
