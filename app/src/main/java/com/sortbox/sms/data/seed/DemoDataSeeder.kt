package com.sortbox.sms.data.seed

import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.ai.SmsAiEngine
import com.sortbox.sms.data.db.SmsMessageEntity

/**
 * Rich realistic Indian + global SMS sample inbox so the user can immediately experience
 * Sortbox's local AI sorting, OTP copy, finance charts, bill/travel reminders, and scam guard
 * before granting SMS permissions or changing their default SMS app.
 */
object DemoDataSeeder {

    private data class SampleSms(
        val sender: String,
        val displayName: String? = null,
        val body: String,
        val minutesAgo: Long,
        val isContact: Boolean = false,
        val isRead: Boolean = false,
        val isOutgoing: Boolean = false
    )

    fun buildDemoMessages(aiEngine: SmsAiEngine, now: Long = System.currentTimeMillis()): List<SmsMessageEntity> {
        val samples = listOf(
            // OTPs
            SampleSms(
                sender = "VM-HDFCBK-S",
                body = "482913 is your OTP for online purchase of Rs. 2,499 at AMAZON. Valid for 10 minutes. Never share this OTP with anyone.",
                minutesAgo = 2,
                isRead = false
            ),
            SampleSms(
                sender = "AD-SWIGGY-S",
                body = "Your Swiggy login OTP is 9045. Please do not share this verification code with anyone.",
                minutesAgo = 18,
                isRead = false
            ),
            SampleSms(
                sender = "VK-ZEPTO-S",
                body = "731208 is your one-time password to sign in to Zepto. Expires in 5 mins.",
                minutesAgo = 60 * 28,
                isRead = true
            ),

            // Personal
            SampleSms(
                sender = "+919845011223",
                displayName = "Ananya Verma",
                body = "Hey! Are we still on for coffee at Third Wave around 6? I am stuck in Indiranagar traffic for 10 mins.",
                minutesAgo = 11,
                isContact = true,
                isRead = false
            ),
            SampleSms(
                sender = "+919845011223",
                displayName = "Ananya Verma",
                body = "Yes! Already ordered your cortado, grab the corner table.",
                minutesAgo = 9,
                isContact = true,
                isRead = true,
                isOutgoing = true
            ),
            SampleSms(
                sender = "+919880144556",
                displayName = "Mom",
                body = "Reached home safely? Call me after dinner tonight, Dad wants to ask about the flight timings.",
                minutesAgo = 47,
                isContact = true,
                isRead = false
            ),
            SampleSms(
                sender = "+919900233445",
                displayName = "Rohan Kulkarni",
                body = "Bro thanks for splitting the cab yesterday. Sent you the UPI share just now.",
                minutesAgo = 210,
                isContact = true,
                isRead = true
            ),

            // Transactions (Banking & UPI)
            SampleSms(
                sender = "VM-HDFCBK-S",
                body = "Rs. 649.00 debited from A/c XX4821 on 29-12-26 to ZOMATO via UPI Ref 636491204812. Avl Bal: Rs. 48,312.50.",
                minutesAgo = 38,
                isRead = false
            ),
            SampleSms(
                sender = "AD-ICICIB-S",
                body = "INR 2,499.00 spent on ICICI Credit Card XX1094 at AMAZON on 29-12-26. Avl limit Rs. 1,42,500.",
                minutesAgo = 150,
                isRead = true
            ),
            SampleSms(
                sender = "JX-AXISBK-S",
                body = "Rs. 412 debited from A/c XX8832 towards UBER INDIA on 28-12-26. UPI Ref 636381102945.",
                minutesAgo = 60 * 14,
                isRead = true
            ),
            SampleSms(
                sender = "VM-HDFCBK-S",
                body = "Rs. 1,180.00 debited from A/c XX4821 to BLINKIT on 28-12-26. UPI Ref 636374018293. Avl Bal: Rs. 48,961.50.",
                minutesAgo = 60 * 21,
                isRead = true
            ),
            SampleSms(
                sender = "AD-ICICIB-S",
                body = "Rs. 649.00 credited to ICICI A/c XX3310. Refund processed by SWIGGY Ref 991248102. Avl Bal: Rs. 21,440.00.",
                minutesAgo = 60 * 32,
                isRead = true
            ),
            SampleSms(
                sender = "VM-HDFCBK-S",
                body = "Rs. 88,500.00 credited to A/c XX4821 by ACME LABS SALARY on 26-12-26. Avl Bal: Rs. 91,200.50.",
                minutesAgo = 60 * 74,
                isRead = true
            ),
            SampleSms(
                sender = "JX-AXISBK-S",
                body = "Rs. 649 debited from Card XX7712 at NETFLIX on 25-12-26. AutoPay mandate active.",
                minutesAgo = 60 * 96,
                isRead = true
            ),
            SampleSms(
                sender = "VK-SBIINB-S",
                body = "Rs. 1,450.00 debited from A/c XX5520 to SHELL FUEL on 24-12-26. UPI Ref 636120987441.",
                minutesAgo = 60 * 112,
                isRead = true
            ),

            // Reminders (Bills, Flights, Trains, Deliveries)
            SampleSms(
                sender = "AD-HDFCBK-S",
                body = "Reminder: Total bill due for HDFC Credit Card XX4821 is Rs. 14,280.00. Due date 04 Jan 2027. Pay before due date to avoid late fee.",
                minutesAgo = 95,
                isRead = false
            ),
            SampleSms(
                sender = "VK-INDIGO-S",
                body = "IndiGo Flight 6E-512 BLR to DEL confirmed. PNR K8P4QZ departs on 02 Jan 2027 at 07:15 AM from Terminal 2. Boarding closes 25 mins prior.",
                minutesAgo = 320,
                isRead = false
            ),
            SampleSms(
                sender = "JD-BESCOM-S",
                body = "BESCOM Electricity bill due for Account 49102837 is Rs. 1,920. Pay before 06 Jan 2027 to avoid disconnection.",
                minutesAgo = 60 * 19,
                isRead = false
            ),
            SampleSms(
                sender = "VK-IRCTCI-S",
                body = "PNR 4521890341 Train 12627 KARNATAKA EXP confirmed. Coach B4, Berth 32 (LB). Departs on 10 Jan 2027.",
                minutesAgo = 60 * 44,
                isRead = true
            ),
            SampleSms(
                sender = "AX-DELHIV-S",
                body = "Your Amazon package tracking AWB77129041 is out for delivery today. Share delivery OTP 4912 only at doorstep.",
                minutesAgo = 28,
                isRead = false
            ),
            SampleSms(
                sender = "VM-EKARTL-S",
                body = "Shipped! Your Flipkart order ID OD431982710 has been dispatched via Ekart Logistics. Expected by 01 Jan 2027.",
                minutesAgo = 140,
                isRead = false
            ),
            SampleSms(
                sender = "AD-BLUDRT-S",
                body = "Your Myntra shipment AWB90817263 has been delivered to your address today. Thank you for shopping with us!",
                minutesAgo = 60 * 16,
                isRead = true
            ),
            SampleSms(
                sender = "JX-SHDWFX-S",
                body = "Update: Delivery for Meesho Order #MS88412 is delayed due to weather and rescheduled for 31 Dec 2026.",
                minutesAgo = 60 * 22,
                isRead = false
            ),

            // Promotions
            SampleSms(
                sender = "AD-MYNTRA-P",
                body = "FLAT 60% OFF on Winter Wear! Limited weekend sale ending tonight. Shop now at https://myntra.com/sale T&C apply.",
                minutesAgo = 130,
                isRead = false
            ),
            SampleSms(
                sender = "BP-ZOMATO-P",
                body = "Craving biryani? Use coupon FEAST50 for 50% discount up to Rs. 150 on your next order. Hurry, offer valid today!",
                minutesAgo = 260,
                isRead = true
            ),
            SampleSms(
                sender = "VM-AIRTEL-P",
                body = "Exclusive offer! Upgrade to Airtel Fiber 300 Mbps and get 1 month free cashback voucher. Reply STOP to unsubscribe.",
                minutesAgo = 60 * 38,
                isRead = true
            ),

            // Spam / Scam
            SampleSms(
                sender = "+917019283746",
                body = "URGENT: Your SBI KYC expired today! Your account will be blocked in 24 hours. Update KYC immediately at https://bit.ly/sbi-kyc-99",
                minutesAgo = 25,
                isRead = false
            ),
            SampleSms(
                sender = "+918822114499",
                body = "CONGRATULATIONS!!! You won Rs. 25,00,000 in lucky draw winner prize! Click here immediately to claim your prize https://win-cash.xyz",
                minutesAgo = 400,
                isRead = false
            ),
            SampleSms(
                sender = "JM-LOANXX-P",
                body = "Pre-approved instant loan approved up to Rs. 5,00,000 in 2 mins! Zero documents. Download APK at https://tinyurl.com/fastloan22",
                minutesAgo = 60 * 26,
                isRead = true
            )
        )

        return samples.mapIndexed { idx, s ->
            val result = aiEngine.classify(sender = s.sender, body = s.body, isContact = s.isContact)
            SmsMessageEntity(
                id = 0, // Room auto-generates
                systemSmsId = null,
                threadKey = aiEngine.normalizeSenderKey(s.sender),
                sender = s.sender,
                displaySender = s.displayName ?: EntityExtractor.cleanSenderDisplay(s.sender),
                body = s.body,
                timestamp = now - (s.minutesAgo * 60_000L),
                isOutgoing = s.isOutgoing,
                isRead = s.isRead || s.isOutgoing,
                isDemo = true,
                category = result.category,
                confidence = result.confidence,
                topReasonsJoined = result.topReasons.joinToString("||"),
                otpCode = result.entities.otpCode,
                amount = result.entities.amount,
                currency = result.entities.currency,
                transactionType = result.entities.transactionType,
                accountLast4 = result.entities.accountLast4,
                merchant = result.entities.merchant,
                spendBucket = result.entities.spendBucket,
                upiRef = result.entities.upiRef,
                balance = result.entities.balance,
                pnrOrRef = result.entities.pnrOrRef,
                dueDateLabel = result.entities.dueDateLabel,
                reminderType = result.entities.reminderType,
                deliveryStatus = result.entities.deliveryStatus,
                spamScore = result.scam.score,
                spamReasonsJoined = result.scam.reasons.joinToString("||"),
                userOverridden = result.usedUserOverride
            )
        }
    }
}
