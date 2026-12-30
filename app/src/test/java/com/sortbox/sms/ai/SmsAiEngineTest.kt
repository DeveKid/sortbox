package com.sortbox.sms.ai

import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class SmsAiEngineTest {

    private lateinit var engine: SmsAiEngine

    @Before
    fun setup() {
        val modelFile = File("src/main/assets/sms_model.json")
        val json = modelFile.readText()
        engine = SmsAiEngine(NaiveBayesClassifier.fromJson(json))
    }

    @Test
    fun classifiesOtpAndExtractsCode() {
        val res = engine.classify(
            sender = "VM-HDFCBK-S",
            body = "482913 is your OTP for online purchase of Rs. 2,499 at AMAZON. Valid for 10 minutes."
        )
        assertEquals(SmsCategory.OTP, res.category)
        assertEquals("482913", res.entities.otpCode)
        assertFalse(res.scam.isSuspicious)
    }

    @Test
    fun classifiesUpiDebitTransactionWithMerchantAndBalance() {
        val res = engine.classify(
            sender = "VM-HDFCBK-S",
            body = "Rs. 649.00 debited from A/c XX4821 on 29-12-26 to ZOMATO via UPI Ref 636491204812. Avl Bal: Rs. 48,312.50."
        )
        assertEquals(SmsCategory.TRANSACTION, res.category)
        assertEquals(TransactionType.DEBIT, res.entities.transactionType)
        assertEquals(649.0, res.entities.amount ?: 0.0, 0.01)
        assertEquals("4821", res.entities.accountLast4)
        assertEquals("Zomato", res.entities.merchant)
        assertEquals(SpendBucket.FOOD, res.entities.spendBucket)
        assertEquals("636491204812", res.entities.upiRef)
        assertEquals(48312.5, res.entities.balance ?: 0.0, 0.01)
    }

    @Test
    fun classifiesCreditCardBillDueAsReminder() {
        val res = engine.classify(
            sender = "AD-HDFCBK-S",
            body = "Reminder: Total bill due for HDFC Credit Card XX4821 is Rs. 14,280.00. Due date 04 Jan 2027."
        )
        assertEquals(SmsCategory.REMINDER, res.category)
        assertEquals(TransactionType.BILL_DUE, res.entities.transactionType)
        assertEquals(14280.0, res.entities.amount ?: 0.0, 0.01)
        assertNotNull(res.entities.dueDateLabel)
    }

    @Test
    fun classifiesFlightPnrAsReminder() {
        val res = engine.classify(
            sender = "VK-INDIGO-S",
            body = "IndiGo Flight 6E-512 confirmed. PNR K8P4QZ departs on 02 Jan 2027 at 07:15 AM."
        )
        assertEquals(SmsCategory.REMINDER, res.category)
        assertEquals(ReminderType.FLIGHT, res.entities.reminderType)
        assertEquals("K8P4QZ", res.entities.pnrOrRef)
    }

    @Test
    fun catchesPhishingKycScamFromUnknownMobile() {
        val res = engine.classify(
            sender = "+917019283746",
            body = "URGENT: Your SBI KYC expired today! Your account will be blocked in 24 hours. Update KYC at https://bit.ly/sbi-kyc-99",
            isContact = false
        )
        assertEquals(SmsCategory.SPAM, res.category)
        assertTrue(res.scam.isSuspicious)
        assertTrue(res.scam.score >= 60)
    }

    @Test
    fun classifiesDltPromoHeaderAndDoesNotExtractCouponAsOtp() {
        val res = engine.classify(
            sender = "AD-MYNTRA-P",
            body = "FLAT 60% OFF! Use code WINTER60. Limited weekend sale ending tonight. https://myntra.com/sale"
        )
        assertEquals(SmsCategory.PROMOTION, res.category)
        assertTrue(res.entities.isPromotionalDltSuffix)
        assertNull(res.entities.otpCode)
    }

    @Test
    fun classifiesContactMessageAsPersonal() {
        val res = engine.classify(
            sender = "+919845011223",
            body = "Hey! Coffee at 6?",
            isContact = true
        )
        assertEquals(SmsCategory.PERSONAL, res.category)
        assertTrue(res.confidence > 0.7f)
    }

    @Test
    fun respectsContinualLearningSenderOverride() {
        engine.setSenderOverrides(mapOf("VM-HDFCBK-S" to SmsCategory.PERSONAL))
        val res = engine.classify(
            sender = "VM-HDFCBK-S",
            body = "Rs. 500 debited from A/c XX1234."
        )
        assertEquals(SmsCategory.PERSONAL, res.category)
        assertTrue(res.usedUserOverride)
    }

    @Test
    fun classifiesOutForDeliveryWithDoorstepOtpAsShopping() {
        val res = engine.classify(
            sender = "AX-DELHIV-S",
            body = "Your Amazon package tracking AWB77129041 is out for delivery today. Share delivery OTP 4912 only at doorstep."
        )
        assertEquals(SmsCategory.SHOPPING, res.category)
        assertEquals(com.sortbox.sms.data.model.DeliveryStatus.OUT_FOR_DELIVERY, res.entities.deliveryStatus)
        assertEquals("AWB77129041", res.entities.pnrOrRef)
        assertEquals("4912", res.entities.otpCode)
    }

    @Test
    fun classifiesShippedOrderFromCourierAsShopping() {
        val res = engine.classify(
            sender = "VM-EKARTL-S",
            body = "Shipped! Your Flipkart order ID OD431982710 has been dispatched via Ekart Logistics. Expected by 01 Jan 2027."
        )
        assertEquals(SmsCategory.SHOPPING, res.category)
        assertEquals(com.sortbox.sms.data.model.DeliveryStatus.SHIPPED, res.entities.deliveryStatus)
        assertEquals("OD431982710", res.entities.pnrOrRef)
    }

    @Test
    fun classifiesPorterDeliveryAsShopping() {
        val res = engine.classify(
            sender = "AX-PORTER-S",
            body = "Hi! Krushana Dhotre is sending goods with Porter. You can track the order using this link porter.in/rd/"
        )
        assertEquals(SmsCategory.SHOPPING, res.category)
    }

    @Test
    fun doesNotClassifyMaintenanceNoticeAsBillDueOrReminder() {
        val res = engine.classify(
            sender = "AX-AXISBK-S",
            body = "Due to scheduled maintenance, txns. with Axis Bank Credit Card on 22-12-26, 03:00 AM - 04:00 AM will be unavailable."
        )
        assertFalse(res.category == SmsCategory.REMINDER)
        assertNull(res.entities.transactionType)
    }

    @Test
    fun classifiesMarathiJioPromoAsPromotion() {
        val res = engine.classify(
            sender = "JM-JIOINF-P",
            body = "जगभरातील तुमच्या कुटुंबाशी आणि व्यावसायिक भागीदारांशी संपर्कात रहा! जिओ इंटरनॅशनल कॉलिंगद्वारे!"
        )
        assertEquals(SmsCategory.PROMOTION, res.category)
    }
}
