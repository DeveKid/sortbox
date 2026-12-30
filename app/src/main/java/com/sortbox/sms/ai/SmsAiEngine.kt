package com.sortbox.sms.ai

import com.sortbox.sms.data.model.AiClassification
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.model.TransactionType
import java.util.Locale

/**
 * Orchestrates the 3-tier offline AI pipeline:
 * 1) Deterministic entity extraction & DLT header intelligence
 * 2) Phishing/Scam risk assessment
 * 3) Self-learning Naive Bayes classifier with user feedback priors & explainability
 */
class SmsAiEngine(
    private val classifier: NaiveBayesClassifier
) {
    @Volatile
    private var senderOverrides: Map<String, SmsCategory> = emptyMap()

    fun setSenderOverrides(overrides: Map<String, SmsCategory>) {
        val next = HashMap<String, SmsCategory>(overrides.size)
        overrides.forEach { (k, v) -> next[normalizeSenderKey(k)] = v }
        senderOverrides = next
    }

    fun setTokenFeedback(feedback: List<Triple<String, SmsCategory, Float>>) {
        classifier.updateUserFeedback(feedback)
    }

    fun normalizeSenderKey(sender: String): String {
        val (dlt, _) = EntityExtractor.parseDltHeader(sender)
        return (dlt ?: sender).trim().uppercase(Locale.US).replace(SENDER_CLEAN_REGEX, "")
    }

    fun tokenizeForLearning(body: String): List<String> =
        classifier.tokenize(body).take(12)

    fun classify(
        sender: String,
        body: String,
        isContact: Boolean = false
    ): AiClassification {
        val entities = EntityExtractor.extract(sender, body)
        val scam = ScamDetector.assess(sender, body, entities, isContact)
        val (rawProbs, contributions) = classifier.score(sender, body, entities, scam, isContact)

        val probs = rawProbs.toMutableMap()
        val senderKey = normalizeSenderKey(sender)
        val override = senderOverrides[senderKey]

        // Pick top category with crisp high-precision guardrails
        val topCategory: SmsCategory
        var usedOverride = false
        val reasons = mutableListOf<String>()

        when {
            override != null -> {
                topCategory = override
                usedOverride = true
                reasons += "Learned from your correction for sender \"$senderKey\""
                probs[override] = maxOf(probs[override] ?: 0f, 0.94f)
            }
            scam.isSuspicious && entities.otpCode == null -> {
                topCategory = SmsCategory.SPAM
                reasons += scam.reasons
            }
            entities.deliveryStatus != null && !scam.isSuspicious -> {
                topCategory = SmsCategory.SHOPPING
                reasons += "Delivery status: ${entities.deliveryStatus.label}"
                entities.pnrOrRef?.let { reasons += "Tracking/Order: $it" }
                entities.otpCode?.let { reasons += "Doorstep OTP: $it" }
            }
            entities.otpCode != null && !scam.isSuspicious -> {
                topCategory = SmsCategory.OTP
                reasons += "Detected ${entities.otpCode.length}-digit OTP code (${entities.otpCode})"
            }
            EntityExtractor.isIndicPromo(body) -> {
                topCategory = SmsCategory.PROMOTION
                reasons += "Promotional message detected"
            }
            EntityExtractor.isMaintenanceNotice(body) -> {
                topCategory = SmsCategory.PERSONAL
                reasons += "Service maintenance notice (not a bill)"
            }
            entities.transactionType == TransactionType.BILL_DUE -> {
                topCategory = SmsCategory.REMINDER
                reasons += "Bill due reminder detected"
                entities.dueDateLabel?.let { reasons += "Due date: $it" }
            }
            entities.reminderType != null && (entities.pnrOrRef != null || entities.dueDateLabel != null) -> {
                topCategory = SmsCategory.REMINDER
                reasons += "Detected ${entities.reminderType.label} alert"
                entities.pnrOrRef?.let { reasons += "Ref/PNR: $it" }
            }
            else -> {
                val picked = probs.maxByOrNull { it.value }?.key ?: SmsCategory.PERSONAL
                // Avoid classifying non-bill eStatements without due amounts as promotional spam or misleading reminders
                topCategory = picked
            }
        }

        // Add human-readable top model reasons
        if (reasons.size < 3) {
            contributions[topCategory].orEmpty().forEach { contrib ->
                if (reasons.size < 3) {
                    reasons += humanizeFeature(contrib.feature)
                }
            }
        }
        if (entities.dltHeader != null && reasons.size < 3) {
            val suffixText = if (entities.isPromotionalDltSuffix) " (Promotional DLT)" else ""
            reasons += "Verified header: ${entities.dltHeader}$suffixText"
        }

        val confidence = if (usedOverride) {
            0.96f
        } else {
            (probs[topCategory] ?: 0.5f).coerceIn(0.45f, 0.99f)
        }

        return AiClassification(
            category = topCategory,
            confidence = confidence,
            probabilities = probs,
            entities = entities,
            scam = scam,
            topReasons = reasons.distinct().take(4),
            usedUserOverride = usedOverride,
            modelTier = if (usedOverride) "On-Device Feedback Memory" else "Tier 1+2 Local Hybrid"
        )
    }

    private fun humanizeFeature(feature: String): String = when (feature) {
        "__has_otp__" -> "Contains OTP verification pattern"
        "__has_amount__" -> "Contains currency amount"
        "__has_account__" -> "References bank account/card digits"
        "__has_upi_ref__" -> "Includes UPI/UTR reference number"
        "__has_tx_type__" -> "Matches debit/credit transaction phrasing"
        "__has_pnr__" -> "Includes booking/PNR identifier"
        "__has_due_date__" -> "Contains due date / schedule"
        "__has_reminder_type__" -> "Matches travel/bill/delivery pattern"
        "__has_delivery_status__" -> "Matches order or parcel delivery status"
        "__has_tracking_ref__" -> "Contains order or AWB tracking ID"
        "__dlt_promo_suffix__" -> "Marked promotional by DLT header (-P)"
        "__has_url__" -> "Contains web link"
        "__has_short_url__" -> "Uses shortened URL"
        "__has_percent__" -> "Contains discount percentage"
        "__scam_flag__" -> "High phishing risk signals"
        "__is_contact__" -> "Sender is in your contacts"
        "__is_mobile_sender__" -> "Sent from personal mobile number"
        "__short_msg__" -> "Short conversational message"
        "__exclaim_heavy__" -> "Multiple exclamation marks"
        else -> "Matched keyword \"$feature\""
    }

    companion object {
        private val SENDER_CLEAN_REGEX = Regex("""[\s\-]""")
    }
}
