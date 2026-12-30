package com.sortbox.sms.ai

import com.sortbox.sms.data.model.DeliveryStatus
import com.sortbox.sms.data.model.ExtractedEntities
import com.sortbox.sms.data.model.ReminderType
import com.sortbox.sms.data.model.SpendBucket
import com.sortbox.sms.data.model.TransactionType
import java.util.Locale

/**
 * Tier 1 deterministic extractor tuned for Indian (TRAI/DLT) and international SMS formats.
 * Zero network calls, zero native dependencies, executes in < 0.3 ms per message.
 */
object EntityExtractor {

    private val DLT_HEADER_REGEX = Regex("""^([A-Z]{2})-([A-Z0-9]{4,9})(?:-([PTSG]))?$""")
    private val URL_REGEX = Regex("""https?://\S+|\b(?:bit\.ly|tinyurl\.com|t\.co|rb\.gy|cutt\.ly|goo\.gl|ow\.gl|is\.gd)/\S+""", RegexOption.IGNORE_CASE)

    // OTP extraction: requires OTP/verification keyword context to avoid grabbing amounts or dates.
    private val OTP_CONTEXT_REGEX = Regex("""\b(?:otp|one[\s-]?time[\s-]?password|verification\s+code|security\s+code|passcode|login\s+code|auth\s+code|pin|code\s+is|mpin|cvv)\b""", RegexOption.IGNORE_CASE)
    private val OTP_DIRECT_REGEX = Regex("""(?:otp|code|passcode|pin)\s*(?:is|:|-|for\s+\w+\s+is)?\s*(\d{4,8})\b""", RegexOption.IGNORE_CASE)
    private val OTP_BEFORE_REGEX = Regex("""\b(\d{4,8})\b\s*(?:is\s+(?:your|the)\s+(?:otp|one[\s-]?time|verification|secret|login|security|auth))""", RegexOption.IGNORE_CASE)
    private val OTP_FALLBACK_DIGIT_REGEX = Regex("""\b(\d{4,8})\b""")

    // Currency & amounts
    private val AMOUNT_INR_REGEX = Regex("""(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val AMOUNT_USD_REGEX = Regex("""(?:\$|usd)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val AMOUNT_EUR_REGEX = Regex("""(?:€|eur)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val AMOUNT_GBP_REGEX = Regex("""(?:£|gbp)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

    private val BALANCE_REGEX = Regex("""(?:avl\.?\s*bal|avail(?:able)?\s*bal(?:ance)?|bal(?:ance)?)\s*(?:is|:)?\s*(?:₹|rs\.?|inr|\$|usd|€|£)?\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_REGEX = Regex("""(?:a/c|acct?|account|card|ending(?:\s+with)?|xx+|x{2,})\s*[:#\-]?\s*(?:x+|\*+)?(\d{3,4})\b""", RegexOption.IGNORE_CASE)
    private val UPI_REF_REGEX = Regex("""(?:upi\s*ref(?:\s*no\.?)?|utr|rrn|ref(?:\s*no\.?)?)\s*[:#\-]?\s*(\d{6,16})""", RegexOption.IGNORE_CASE)

    private val MERCHANT_PATTERNS = listOf(
        Regex("""\b(?:at|to|towards|info\*)\s+([A-Za-z0-9&'.\- ]{2,26}?)(?:\s+(?:on|via|ref|upi|bal|avl|for|using|dt|date|has|from|\d{2}[/\-])|[.,;]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:vpa|merchant)\s*[:\-]?\s*([A-Za-z0-9._\-]+)(?:@[A-Za-z0-9]+)?""", RegexOption.IGNORE_CASE),
        Regex("""\bby\s+([A-Za-z0-9&'.\- ]{2,24}?)\s+(?:on|via|ref)""", RegexOption.IGNORE_CASE)
    )

    private val PNR_REGEX = Regex("""\b(?:pnr|awb|tracking\s*(?:id|no\.?|number)?|waybill|order\s*(?:id|no\.?|#)?)\s*[:#\-]?\s*([A-Z0-9\-]{5,18})\b""", RegexOption.IGNORE_CASE)
    private val FALLBACK_REF_REGEX = Regex("""\b(?:booking\s*(?:id|ref|no\.?)|flight|train)\s*[:#\-]?\s*([A-Z0-9\-]{5,14})\b""", RegexOption.IGNORE_CASE)
    private val DUE_DATE_REGEX = Regex("""\b(?:due\s*(?:on|by|date)?|before|expires?\s*on|departs?\s*on|arriving\s*(?:on|by)?|expected\s*(?:on|by)?|scheduled\s*(?:on|for))\s*[:\-]?\s*(\d{1,2}[\s/\-](?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|\d{1,2})(?:[\s/\-]\d{2,4})?|\d{1,2}:\d{2}\s*(?:am|pm)?)""", RegexOption.IGNORE_CASE)
    private val GENERIC_DATE_REGEX = Regex("""\b(\d{1,2}[\s/\-](?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)(?:[\s/\-]\d{2,4})?)\b""", RegexOption.IGNORE_CASE)

    private val IGNORE_MERCHANTS = setOf(
        "your", "our", "the", "this", "that", "account", "a/c", "ac", "card", "bank",
        "india", "upi", "imps", "neft", "rtgs", "netbanking", "pos", "atm", "online",
        "mobile", "branch", "info", "alert", "sms", "call", "continue", "complete",
        "proceed", "verify", "activate", "avail", "claim", "apply", "update", "manage",
        "view", "check", "download", "pay", "pay now", "block", "freeze", "limit",
        "disbursement", "application", "know more", "click", "click here", "continue disbursement",
        "rs", "inr", "usd", "eur", "gbp", "balance", "avl", "available", "due", "minimum",
        "total", "bill", "statement", "emi", "loan", "offer", "reward", "points", "cashback",
        "you", "customer", "dear", "dear customer", "sender", "receiver", "merchant", "beneficiary"
    )

    private val CURRENCY_MERCHANT_REGEX = Regex("""^(?:rs\.?|inr|usd|eur|gbp|₹|\$|€|£)?\s*[\d,]+(?:\.\d+)?$""", RegexOption.IGNORE_CASE)
    private val BAD_MERCHANT_PHRASE_REGEX = Regex("""\b(?:disbursement|pre[\s-]?approved|eligible|know more|click here|apply now|verify now|complete your|resume your|continue your|credit limit|avl limit|minimum due|total due|pay before|avoid late)\b""", RegexOption.IGNORE_CASE)

    fun parseDltHeader(sender: String): Pair<String?, Boolean> {
        val clean = sender.trim().uppercase(Locale.US)
        val match = DLT_HEADER_REGEX.matchEntire(clean) ?: return null to false
        val headerCode = match.groupValues[2]
        val suffix = match.groupValues.getOrNull(3)
        return headerCode to (suffix == "P")
    }

    fun cleanSenderDisplay(sender: String): String {
        val (dlt, _) = parseDltHeader(sender)
        if (dlt != null) {
            return knownSenderName(dlt) ?: dlt
        }
        return sender.trim()
    }

    private fun knownSenderName(code: String): String? = when {
        code.contains("HDFC") -> "HDFC Bank"
        code.contains("ICICI") -> "ICICI Bank"
        code.contains("SBI") -> "SBI"
        code.contains("AXIS") -> "Axis Bank"
        code.contains("KOTAK") -> "Kotak Bank"
        code.contains("IDFC") -> "IDFC FIRST"
        code.contains("YESBNK") || code.contains("YESBK") -> "Yes Bank"
        code.contains("INDUSB") -> "IndusInd Bank"
        code.contains("FEDBNK") || code.contains("FEDERL") -> "Federal Bank"
        code.contains("RBLBNK") || code.contains("RBLBK") -> "RBL Bank"
        code.contains("CANBNK") -> "Canara Bank"
        code.contains("BOBSMS") || code.contains("BARODA") -> "Bank of Baroda"
        code.contains("PNBSMS") -> "PNB"
        code.contains("UNIONB") -> "Union Bank"
        code.contains("AUBANK") || code.contains("AUFB") -> "AU Bank"
        code.contains("ONECRD") -> "OneCard"
        code.contains("SLICE") -> "slice"
        code.contains("JUPITR") -> "Jupiter"
        code.contains("HSBC") -> "HSBC"
        code.contains("SCBL") || code.contains("STANC") -> "StanChart"
        code.contains("AMEX") -> "Amex"
        code.contains("ZOMATO") -> "Zomato"
        code.contains("SWIGGY") -> "Swiggy"
        code.contains("AMAZON") || code.contains("AMZN") -> "Amazon"
        code.contains("FLPKRT") || code.contains("FKRT") -> "Flipkart"
        code.contains("EKART") -> "Ekart Logistics"
        code.contains("SHDWFX") -> "Shadowfax"
        code.contains("XPRESB") -> "XpressBees"
        code.contains("SHIPRK") -> "Shiprocket"
        code.contains("DTDC") -> "DTDC"
        code.contains("INDPST") -> "India Post"
        code.contains("ECOMEX") -> "Ecom Express"
        code.contains("MEESHO") -> "Meesho"
        code.contains("AJIO") -> "AJIO"
        code.contains("NYKAA") -> "Nykaa"
        code.contains("UBER") -> "Uber"
        code.contains("INDIGO") || code == "6E" -> "IndiGo"
        code.contains("IRCTC") -> "IRCTC"
        code.contains("AIRTEL") -> "Airtel"
        code.contains("JIO") -> "Jio"
        code.contains("BESCOM") -> "BESCOM"
        code.contains("TATA") -> "Tata"
        code.contains("PAYTM") -> "Paytm"
        code.contains("PHONEP") || code.contains("PHONPE") -> "PhonePe"
        code.contains("GPAY") -> "Google Pay"
        code.contains("BLINKT") -> "Blinkit"
        code.contains("ZEPTO") -> "Zepto"
        code.contains("MYNTRA") -> "Myntra"
        code.contains("NETFLX") -> "Netflix"
        code.contains("SPTIFY") -> "Spotify"
        code.contains("CRED") -> "CRED"
        code.contains("GROWW") -> "Groww"
        code.contains("ZERODH") -> "Zerodha"
        code.contains("APOLLO") -> "Apollo"
        code.contains("DELHIV") -> "Delhivery"
        code.contains("BLUDRT") -> "BlueDart"
        code.contains("PORTER") -> "Porter"
        code.contains("DUNZO") -> "Dunzo"
        code.contains("BORZO") -> "Borzo"
        code.contains("WEFAST") -> "WeFast"
        else -> null
    }

    fun extract(sender: String, body: String): ExtractedEntities {
        val (dltHeader, isPromoSuffix) = parseDltHeader(sender)
        val urls = URL_REGEX.findAll(body).map { it.value }.toList()
        val otpCode = extractOtp(body)
        val (amount, currency) = extractAmount(body)
        val txType = extractTransactionType(body, amount != null)
        val balance = extractBalance(body)
        val accountLast4 = ACCOUNT_REGEX.find(body)?.groupValues?.getOrNull(1)
        val upiRef = UPI_REF_REGEX.find(body)?.groupValues?.getOrNull(1)
        val merchant = if (amount != null || txType != null) {
            extractMerchant(body) ?: dltHeader?.let { knownSenderName(it) }
        } else null
        val bucket = if (txType != null) inferSpendBucket(merchant, body, txType) else null
        val pnr = PNR_REGEX.find(body)?.groupValues?.getOrNull(1)
            ?: FALLBACK_REF_REGEX.find(body)?.groupValues?.getOrNull(1)
        val dueDate = DUE_DATE_REGEX.find(body)?.groupValues?.getOrNull(1)
            ?: if (hasReminderSignal(body)) GENERIC_DATE_REGEX.find(body)?.groupValues?.getOrNull(1) else null
        val reminderType = inferReminderType(body)
        val deliveryStatus = inferDeliveryStatus(body, isPromoSuffix)

        return ExtractedEntities(
            otpCode = otpCode,
            amount = amount,
            currency = currency,
            transactionType = txType,
            accountLast4 = accountLast4,
            merchant = merchant,
            spendBucket = bucket,
            upiRef = upiRef,
            balance = balance,
            pnrOrRef = pnr,
            dueDateLabel = dueDate,
            reminderType = reminderType,
            deliveryStatus = deliveryStatus,
            urls = urls,
            dltHeader = dltHeader,
            isPromotionalDltSuffix = isPromoSuffix
        )
    }

    private fun extractOtp(body: String): String? {
        if (!OTP_CONTEXT_REGEX.containsMatchIn(body)) return null
        // Avoid classifying pure promo codes like "Use code SAVE50"
        val lower = body.lowercase(Locale.US)
        if (lower.contains("flat") && lower.contains("off") && !lower.contains("otp") && !lower.contains("verify")) {
            return null
        }

        OTP_BEFORE_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return it }
        OTP_DIRECT_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return it }

        // If message explicitly mentions OTP/one-time password, pick the most likely standalone 4-8 digit token
        if (lower.contains("otp") || lower.contains("one-time") || lower.contains("one time") || lower.contains("verification code")) {
            val candidates = OTP_FALLBACK_DIGIT_REGEX.findAll(body)
                .map { it.value }
                .filterNot { token ->
                    // Ignore common 4-digit years like 2024..2030 when not directly adjacent to otp
                    token.length == 4 && token.toIntOrNull() in 2020..2035
                }
                .toList()
            return candidates.firstOrNull()
        }
        return null
    }

    private fun extractAmount(body: String): Pair<Double?, String> {
        AMOUNT_INR_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return parseNumber(it) to "INR" }
        AMOUNT_USD_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return parseNumber(it) to "USD" }
        AMOUNT_EUR_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return parseNumber(it) to "EUR" }
        AMOUNT_GBP_REGEX.find(body)?.groupValues?.getOrNull(1)?.let { return parseNumber(it) to "GBP" }
        return null to "INR"
    }

    private fun extractBalance(body: String): Double? =
        BALANCE_REGEX.find(body)?.groupValues?.getOrNull(1)?.let(::parseNumber)

    private fun parseNumber(raw: String): Double? =
        raw.replace(",", "").toDoubleOrNull()

    private val MAINTENANCE_REGEX = Regex("""\b(?:due\s+to\s+(?:scheduled|technical|system|planned|server|network|weather|operational|unavoidable|bank|upi)|scheduled\s+maintenance|system\s+maintenance|temporarily\s+unavailable|service\s+downtime|under\s+maintenance)\b""", RegexOption.IGNORE_CASE)

    fun isMaintenanceNotice(body: String): Boolean = MAINTENANCE_REGEX.containsMatchIn(body)

    private val INDIC_PROMO_WORDS = listOf(
        "कॉलिंगद्वारे", "इंटरनॅशनल", "ऑफर", "सूट", "मिळवा", "ऑर्डर करा",
        "धमाका", "बचत", "अमर्यादित", "आजच", "स्पेशल", "संपर्कात रहा",
        "डिस्काउंट", "कैशबैक", "मुफ्त", "लाभ", "छूट", "प्लॅन घ्या", "ऑफरचा लाभ"
    )

    fun isIndicPromo(body: String): Boolean =
        INDIC_PROMO_WORDS.count { body.contains(it) } >= 1

    private fun extractTransactionType(body: String, hasAmount: Boolean): TransactionType? {
        if (!hasAmount) return null
        if (TransactionDeduplicator.isLikelyNonTransactionNoise(body)) return null
        if (isMaintenanceNotice(body)) return null
        val lower = body.lowercase(Locale.US)
        return when {
            lower.containsAny("refund", "reversed", "reversal", "cashback credited") -> TransactionType.REFUND
            lower.containsAny("declined", "failed", "unsuccessful") -> TransactionType.FAILED
            lower.containsAny("bill due", "amount due", "minimum due", "total due", "due date", "pay before", "auto-debit scheduled") ||
                (lower.contains("is due") && !lower.contains("due to")) -> TransactionType.BILL_DUE
            lower.containsAny("credited", "received", "deposited", "salary", "added to") -> TransactionType.CREDIT
            lower.containsAny("debited", "spent", "paid", "sent", "withdrawn", "purchase", "charged", "deducted", "used at", "transferred") -> TransactionType.DEBIT
            else -> null
        }
    }

    private fun extractMerchant(body: String): String? {
        for (pattern in MERCHANT_PATTERNS) {
            val raw = pattern.find(body)?.groupValues?.getOrNull(1)?.trim() ?: continue
            val cleaned = raw
                .replace(Regex("""\s+"""), " ")
                .replace(Regex("""[^\w\s&'.\-]"""), "")
                .trim()
            if (cleaned.length < 2) continue
            val lower = cleaned.lowercase(Locale.US)
            if (lower in IGNORE_MERCHANTS) continue
            if (lower.startsWith("a/c") || lower.startsWith("xx") || lower.startsWith("rs") || lower.startsWith("inr")) continue
            if (CURRENCY_MERCHANT_REGEX.matches(cleaned)) continue
            if (BAD_MERCHANT_PHRASE_REGEX.containsMatchIn(cleaned)) continue
            if (lower.all { it.isDigit() || it == '.' || it == ',' }) continue
            return formatMerchant(cleaned)
        }
        return null
    }

    private fun formatMerchant(raw: String): String {
        val known = mapOf(
            "zomato" to "Zomato",
            "swiggy" to "Swiggy",
            "amazon" to "Amazon",
            "flipkart" to "Flipkart",
            "uber" to "Uber",
            "ola" to "Ola",
            "blinkit" to "Blinkit",
            "zepto" to "Zepto",
            "bigbasket" to "BigBasket",
            "netflix" to "Netflix",
            "spotify" to "Spotify",
            "myntra" to "Myntra",
            "indigo" to "IndiGo",
            "irctc" to "IRCTC",
            "airtel" to "Airtel",
            "jio" to "Jio",
            "bescom" to "BESCOM"
        )
        val lower = raw.lowercase(Locale.US)
        known.entries.firstOrNull { lower.contains(it.key) }?.let { return it.value }
        return raw.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 3 && word.all { it.isUpperCase() }) word
                else word.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
            }
    }

    fun inferSpendBucket(merchant: String?, body: String, type: TransactionType): SpendBucket {
        if (type == TransactionType.REFUND || type == TransactionType.CREDIT) {
            return SpendBucket.INCOME
        }
        val text = "${merchant.orEmpty()} $body".lowercase(Locale.US)
        return when {
            text.containsAny("zomato", "swiggy", "starbucks", "cafe", "restaurant", "dominos", "mcdonald", "kfc", "food", "bakery", "eats") -> SpendBucket.FOOD
            text.containsAny("blinkit", "zepto", "bigbasket", "instamart", "dmart", "grocery", "supermarket", "fresh") -> SpendBucket.GROCERIES
            text.containsAny("uber", "ola", "rapido", "indigo", "air india", "irctc", "flight", "train", "metro", "petrol", "fuel", "shell", "hpcl", "bpcl", "makemytrip") -> SpendBucket.TRAVEL
            text.containsAny("netflix", "spotify", "youtube", "hotstar", "prime video", "icloud", "google one", "subscription", "membership") -> SpendBucket.SUBSCRIPTIONS
            text.containsAny("bescom", "electricity", "water bill", "broadband", "jio", "airtel", "recharge", "gas", "credit card bill", "bill", "insurance", "rent", "maintenance") -> SpendBucket.BILLS
            text.containsAny("amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "apple", "decathlon", "croma", "store", "mall", "shop") -> SpendBucket.SHOPPING
            text.containsAny("upi", "neft", "imps", "transferred", "sent to", "p2p") -> SpendBucket.TRANSFERS
            else -> SpendBucket.OTHER
        }
    }

    private fun hasReminderSignal(body: String): Boolean {
        if (isMaintenanceNotice(body) || isIndicPromo(body)) return false
        val lower = body.lowercase(Locale.US)
        return lower.containsAny("bill due", "amount due", "total due", "minimum due", "due date", "pnr", "flight", "departs", "boarding", "out for delivery", "arriving", "appointment", "reminder", "expires on")
    }

    private fun inferReminderType(body: String): ReminderType? {
        if (isMaintenanceNotice(body) || isIndicPromo(body)) return null
        val lower = body.lowercase(Locale.US)
        return when {
            lower.containsAny("flight", "boarding", "indigo", "air india", "vistara", "gate", "terminal") -> ReminderType.FLIGHT
            lower.containsAny("pnr", "train", "irctc", "coach", "berth", "platform") -> ReminderType.TRAIN
            lower.containsAny("out for delivery", "arriving today", "package", "shipment", "awb", "tracking", "delivered by", "otp for delivery", "sending goods", "track the order", "porter.in") -> ReminderType.DELIVERY
            lower.containsAny("appointment", "clinic", "hospital", "doctor", "dentist", "consultation", "booked for") -> ReminderType.APPOINTMENT
            lower.containsAny("bill due", "amount due", "total due", "minimum due", "due date", "pay before", "recharge expires", "plan expires", "policy renewal", "emi due") -> ReminderType.BILL
            else -> null
        }
    }

    private fun inferDeliveryStatus(body: String, isPromoSuffix: Boolean): DeliveryStatus? {
        if (isPromoSuffix || isIndicPromo(body)) return null
        val lower = body.lowercase(Locale.US)
        // Avoid catching marketing blasts like "order now & get 50% off"
        if (lower.containsAny("flat ", "% off", "discount", "coupon", "unsubscribe")) return null
        return when {
            lower.containsAny("out for delivery", "will be delivered today", "arriving today", "delivery agent", "delivery executive", "doorstep") -> DeliveryStatus.OUT_FOR_DELIVERY
            lower.containsAny("return picked", "return approved", "exchange picked", "pickup scheduled", "reverse pickup", "return request") -> DeliveryStatus.RETURNED
            lower.containsAny("delayed", "rescheduled", "could not be delivered", "delivery attempt failed", "unable to deliver") -> DeliveryStatus.DELAYED
            lower.containsAny("has been delivered", "was delivered", "package delivered", "order delivered", "delivered to", "successfully delivered") -> DeliveryStatus.DELIVERED
            lower.containsAny("shipped", "dispatched", "in transit", "picked up by", "left our facility", "awb", "waybill", "tracking id", "sending goods", "track the order", "track your order", "porter.in") -> DeliveryStatus.SHIPPED
            lower.containsAny("order confirmed", "order placed", "thank you for your order", "order id", "packed and ready") &&
                lower.containsAny("amazon", "flipkart", "myntra", "meesho", "ajio", "nykaa", "blinkit", "zepto", "croma", "decathlon", "package", "item", "delivery", "order", "porter") -> DeliveryStatus.ORDER_PLACED
            else -> null
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean = needles.any { this.contains(it) }
}
