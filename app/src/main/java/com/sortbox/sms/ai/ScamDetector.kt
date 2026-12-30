package com.sortbox.sms.ai

import com.sortbox.sms.data.model.ExtractedEntities
import com.sortbox.sms.data.model.ScamAssessment
import java.util.Locale

/**
 * Fully offline phishing, KYC-scam, fake-lottery, and loan-spam risk scorer.
 */
object ScamDetector {

    private val SHORTENER_DOMAINS = listOf(
        "bit.ly", "tinyurl.com", "rb.gy", "cutt.ly", "is.gd", "t.co", "goo.gl", "ow.gl", "tiny.cc", "shorturl.at"
    )

    private val HIGH_RISK_PHRASES = listOf(
        "kyc expired" to 38,
        "kyc pending" to 34,
        "update your kyc" to 38,
        "update kyc" to 34,
        "account will be blocked" to 42,
        "account blocked" to 36,
        "account suspended" to 36,
        "pan card update" to 38,
        "pan link" to 30,
        "electricity power will be disconnected" to 44,
        "power will be disconnected tonight" to 46,
        "win a lottery" to 45,
        "won rs" to 35,
        "lucky draw winner" to 42,
        "claim your prize" to 38,
        "free iphone" to 35,
        "instant loan approved" to 28,
        "pre-approved loan" to 22,
        "click here immediately" to 34,
        "urgent action required" to 30,
        "verify immediately" to 30,
        "sim will be blocked" to 40,
        "customs clearance fee" to 38,
        "part time job" to 30,
        "work from home earn" to 34,
        "daily income" to 26,
        "apk" to 24
    )

    private val BANK_IMPERSONATION_WORDS = listOf("hdfc", "icici", "sbi", "axis", "kotak", "bank", "kyc", "electricity", "bescom", "income tax")
    private val MOBILE_NUMBER_REGEX = Regex("""^(?:\+?91[\s\-]?)?[6-9]\d{9}$""")

    fun assess(sender: String, body: String, entities: ExtractedEntities, isContact: Boolean): ScamAssessment {
        val lower = body.lowercase(Locale.US)
        var score = 0
        val reasons = mutableListOf<String>()

        for ((phrase, weight) in HIGH_RISK_PHRASES) {
            if (lower.contains(phrase)) {
                score += weight
                reasons += "Urgency/scam phrase: \"$phrase\""
            }
        }

        val hasShortUrl = entities.urls.any { url ->
            SHORTENER_DOMAINS.any { domain -> url.lowercase(Locale.US).contains(domain) }
        }
        if (hasShortUrl) {
            score += 28
            reasons += "Contains shortened/masked URL"
        }

        val hasSuspiciousTld = entities.urls.any { url ->
            val u = url.lowercase(Locale.US)
            u.contains(".xyz") || u.contains(".top") || u.contains(".click") || u.contains(".vip") || u.contains(".tk") || u.contains(".buzz")
        }
        if (hasSuspiciousTld) {
            score += 32
            reasons += "Suspicious link domain extension"
        }

        val isPersonalNumber = MOBILE_NUMBER_REGEX.matches(sender.trim())
        if (isPersonalNumber && !isContact && BANK_IMPERSONATION_WORDS.any { lower.contains(it) } && (entities.urls.isNotEmpty() || score > 0)) {
            score += 34
            reasons += "Unknown mobile number claiming bank/utility alert"
        }

        val letters = body.filter { it.isLetter() }
        if (letters.length > 20) {
            val capsRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length
            if (capsRatio > 0.6f) {
                score += 12
                reasons += "Excessive ALL-CAPS text"
            }
        }

        val exclamations = body.count { it == '!' }
        if (exclamations >= 3) {
            score += 10
            reasons += "Excessive exclamation marks"
        }

        val clamped = score.coerceIn(0, 100)
        return ScamAssessment(
            score = clamped,
            isSuspicious = clamped >= 45,
            reasons = reasons.distinct().take(3)
        )
    }
}
