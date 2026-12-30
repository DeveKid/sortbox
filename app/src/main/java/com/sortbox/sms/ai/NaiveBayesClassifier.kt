package com.sortbox.sms.ai

import com.sortbox.sms.data.model.ExtractedEntities
import com.sortbox.sms.data.model.FeatureContribution
import com.sortbox.sms.data.model.ScamAssessment
import com.sortbox.sms.data.model.SmsCategory
import org.json.JSONObject
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln

/**
 * Tier 2 lightweight on-device multinomial log-linear classifier (Naive Bayes style).
 * Supports instant continual learning via user feedback weights without retraining or cloud calls.
 */
class NaiveBayesClassifier(
    private val priors: Map<SmsCategory, Double>,
    private val weights: Map<SmsCategory, Map<String, Double>>
) {
    @Volatile
    private var userTokenWeights: Map<SmsCategory, Map<String, Double>> = emptyMap()

    fun updateUserFeedback(tokenWeights: List<Triple<String, SmsCategory, Float>>) {
        val next = HashMap<SmsCategory, HashMap<String, Double>>()
        for ((token, category, delta) in tokenWeights) {
            val map = next.getOrPut(category) { HashMap() }
            map[token] = (map[token] ?: 0.0) + delta.toDouble()
        }
        userTokenWeights = next
    }

    fun tokenize(text: String): List<String> =
        text.lowercase(Locale.US)
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.length >= 2 }
            .distinct()

    fun extractStructuralFeatures(
        sender: String,
        body: String,
        entities: ExtractedEntities,
        scam: ScamAssessment,
        isContact: Boolean
    ): List<String> {
        val features = mutableListOf<String>()
        if (isContact) features += "__is_contact__"
        if (MOBILE_REGEX.matches(sender.trim())) features += "__is_mobile_sender__"
        if (body.length < 48 && entities.urls.isEmpty() && entities.amount == null && entities.otpCode == null) {
            features += "__short_msg__"
        }
        if (entities.amount != null) features += "__has_amount__"
        if (entities.accountLast4 != null) features += "__has_account__"
        if (entities.upiRef != null) features += "__has_upi_ref__"
        if (entities.transactionType != null) features += "__has_tx_type__"
        if (entities.otpCode != null) features += "__has_otp__"
        if (entities.pnrOrRef != null) features += "__has_pnr__"
        if (entities.dueDateLabel != null) features += "__has_due_date__"
        if (entities.reminderType != null) features += "__has_reminder_type__"
        if (entities.deliveryStatus != null) features += "__has_delivery_status__"
        if (entities.pnrOrRef != null && entities.deliveryStatus != null) features += "__has_tracking_ref__"
        if (entities.urls.isNotEmpty()) features += "__has_url__"
        if (entities.isPromotionalDltSuffix) features += "__dlt_promo_suffix__"
        if (body.contains("%")) features += "__has_percent__"
        if (entities.urls.any { SHORT_DOMAINS.any { d -> it.lowercase(Locale.US).contains(d) } }) {
            features += "__has_short_url__"
        }
        if (scam.isSuspicious) features += "__scam_flag__"
        if (body.count { it == '!' } >= 3) features += "__exclaim_heavy__"
        return features
    }

    fun score(
        sender: String,
        body: String,
        entities: ExtractedEntities,
        scam: ScamAssessment,
        isContact: Boolean
    ): Pair<Map<SmsCategory, Float>, Map<SmsCategory, List<FeatureContribution>>> {
        val words = tokenize(body)
        val structural = extractStructuralFeatures(sender, body, entities, scam, isContact)
        val allFeatures = words + structural

        val logits = mutableMapOf<SmsCategory, Double>()
        val contributions = mutableMapOf<SmsCategory, List<FeatureContribution>>()

        for (cat in SmsCategory.entries) {
            var logit = ln((priors[cat] ?: 0.1).coerceAtLeast(1e-6))
            val baseMap = weights[cat].orEmpty()
            val userMap = userTokenWeights[cat].orEmpty()
            val contrib = mutableListOf<FeatureContribution>()

            for (feature in allFeatures) {
                val w = (baseMap[feature] ?: 0.0) + (userMap[feature] ?: 0.0)
                if (w != 0.0) {
                    logit += w
                    contrib += FeatureContribution(feature, w)
                }
            }
            logits[cat] = logit
            contributions[cat] = contrib.sortedByDescending { it.weight }.take(5)
        }

        val maxLogit = logits.values.maxOrNull() ?: 0.0
        val expMap = logits.mapValues { exp(it.value - maxLogit) }
        val total = expMap.values.sum().coerceAtLeast(1e-9)
        val probs = expMap.mapValues { (it.value / total).toFloat() }
        return probs to contributions
    }

    companion object {
        private val MOBILE_REGEX = Regex("""^(?:\+?91[\s\-]?)?[6-9]\d{9}$""")
        private val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9&']+""")
        private val SHORT_DOMAINS = listOf("bit.ly", "tinyurl.com", "rb.gy", "cutt.ly", "is.gd", "t.co", "goo.gl")

        fun fromJson(jsonString: String): NaiveBayesClassifier {
            val root = JSONObject(jsonString)
            val priorsObj = root.getJSONObject("priors")
            val weightsObj = root.getJSONObject("weights")

            val priors = mutableMapOf<SmsCategory, Double>()
            val weights = mutableMapOf<SmsCategory, Map<String, Double>>()

            for (cat in SmsCategory.entries) {
                priors[cat] = priorsObj.optDouble(cat.name, 0.15)
                val wObj = weightsObj.optJSONObject(cat.name)
                val map = mutableMapOf<String, Double>()
                if (wObj != null) {
                    val keys = wObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = wObj.optDouble(k, 0.0)
                    }
                }
                weights[cat] = map
            }
            return NaiveBayesClassifier(priors, weights)
        }
    }
}
