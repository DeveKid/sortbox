package com.sortbox.sms.data.sms

import android.content.Context
import android.net.Uri
import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.ai.SmsAiEngine
import com.sortbox.sms.data.db.SenderOverrideEntity
import com.sortbox.sms.data.db.SmsDao
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.db.ThreadMetaEntity
import com.sortbox.sms.data.db.TokenFeedbackEntity
import com.sortbox.sms.data.model.SmsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only backup & restore via Android Storage Access Framework (zero cloud).
 * Format v2 preserves taught AI memory (senderOverrides + tokenFeedback), thread metadata
 * (pins/mutes), manual category overrides, and deduplicates on import. Backward-compatible with v1.
 */
object BackupManager {

    suspend fun exportToUri(context: Context, uri: Uri, dao: SmsDao): Int = withContext(Dispatchers.IO) {
        val messages = dao.getAllMessages()
        val overrides = dao.getSenderOverrides()
        val tokenFeedback = dao.getTokenFeedback()
        val threadMeta = dao.getAllThreadMeta()

        val root = JSONObject().apply {
            put("app", "Sortbox")
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())

            val arr = JSONArray()
            messages.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        m.systemSmsId?.let { put("systemSmsId", it) }
                        put("threadKey", m.threadKey)
                        put("sender", m.sender)
                        put("displaySender", m.displaySender)
                        put("body", m.body)
                        put("timestamp", m.timestamp)
                        put("isOutgoing", m.isOutgoing)
                        put("isRead", m.isRead)
                        put("category", m.category.name)
                        put("userOverridden", m.userOverridden)
                        put("reminderDone", m.reminderDone)
                    }
                )
            }
            put("messages", arr)

            val ovArr = JSONArray()
            overrides.forEach { o ->
                ovArr.put(
                    JSONObject().apply {
                        put("senderKey", o.senderKey)
                        put("category", o.category.name)
                        put("updatedAt", o.updatedAt)
                    }
                )
            }
            put("senderOverrides", ovArr)

            val tfArr = JSONArray()
            tokenFeedback.forEach { t ->
                tfArr.put(
                    JSONObject().apply {
                        put("token", t.token)
                        put("category", t.category.name)
                        put("delta", t.delta.toDouble())
                    }
                )
            }
            put("tokenFeedback", tfArr)

            val metaArr = JSONArray()
            threadMeta.forEach { tm ->
                metaArr.put(
                    JSONObject().apply {
                        put("threadKey", tm.threadKey)
                        put("isPinned", tm.isPinned)
                        put("isMuted", tm.isMuted)
                    }
                )
            }
            put("threadMeta", metaArr)
        }
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
        }
        messages.size
    }

    suspend fun importFromUri(context: Context, uri: Uri, dao: SmsDao, aiEngine: SmsAiEngine): Int = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use {
            it.bufferedReader(Charsets.UTF_8).readText()
        } ?: return@withContext 0

        val root = JSONObject(raw)

        // 1. Restore learned AI memory BEFORE classifying non-overridden messages
        val ovArr = root.optJSONArray("senderOverrides")
        if (ovArr != null) {
            for (i in 0 until ovArr.length()) {
                val obj = ovArr.getJSONObject(i)
                val key = obj.optString("senderKey").takeIf { it.isNotBlank() } ?: continue
                val cat = runCatching { SmsCategory.valueOf(obj.getString("category")) }.getOrNull() ?: continue
                dao.upsertSenderOverride(
                    SenderOverrideEntity(
                        senderKey = key,
                        category = cat,
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }
        val tfArr = root.optJSONArray("tokenFeedback")
        if (tfArr != null) {
            for (i in 0 until tfArr.length()) {
                val obj = tfArr.getJSONObject(i)
                val token = obj.optString("token").takeIf { it.isNotBlank() } ?: continue
                val cat = runCatching { SmsCategory.valueOf(obj.getString("category")) }.getOrNull() ?: continue
                dao.upsertTokenFeedback(
                    TokenFeedbackEntity(
                        token = token,
                        category = cat,
                        delta = obj.optDouble("delta", 0.0).toFloat()
                    )
                )
            }
        }
        val metaArr = root.optJSONArray("threadMeta")
        if (metaArr != null) {
            for (i in 0 until metaArr.length()) {
                val obj = metaArr.getJSONObject(i)
                val key = obj.optString("threadKey").takeIf { it.isNotBlank() } ?: continue
                dao.upsertThreadMeta(
                    ThreadMetaEntity(
                        threadKey = key,
                        isPinned = obj.optBoolean("isPinned", false),
                        isMuted = obj.optBoolean("isMuted", false)
                    )
                )
            }
        }

        // Hydrate restored rules into the engine
        val latestOverrides = dao.getSenderOverrides().associate { it.senderKey to it.category }
        aiEngine.setSenderOverrides(latestOverrides)
        val latestTokens = dao.getTokenFeedback().map { Triple(it.token, it.category, it.delta) }
        aiEngine.setTokenFeedback(latestTokens)

        // 2. Restore messages with deduplication & manual-override preservation
        val existingMsgs = dao.getAllMessages()
        val existingSysIds = existingMsgs.mapNotNull { it.systemSmsId }.toHashSet()
        val existingFingerprints = existingMsgs.map { "${it.threadKey}|${it.timestamp}|${it.body}" }.toHashSet()

        val arr = root.getJSONArray("messages")
        val entities = mutableListOf<SmsMessageEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val sender = obj.getString("sender")
            val body = obj.getString("body")
            val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
            val threadKey = obj.optString("threadKey").takeIf { it.isNotBlank() }
                ?: aiEngine.normalizeSenderKey(sender)
            val sysId = if (obj.has("systemSmsId") && !obj.isNull("systemSmsId")) obj.getLong("systemSmsId") else null

            val fingerprint = "$threadKey|$timestamp|$body"
            if (sysId != null && sysId in existingSysIds) continue
            if (fingerprint in existingFingerprints) continue

            val result = aiEngine.classify(sender, body, isContact = false)
            val wasManual = obj.optBoolean("userOverridden", false)
            val savedCategory = obj.optString("category")
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { SmsCategory.valueOf(it) }.getOrNull() }
            val finalCategory = if (wasManual && savedCategory != null) savedCategory else result.category

            entities += SmsMessageEntity(
                systemSmsId = sysId,
                threadKey = threadKey,
                sender = sender,
                displaySender = obj.optString("displaySender", EntityExtractor.cleanSenderDisplay(sender)),
                body = body,
                timestamp = timestamp,
                isOutgoing = obj.optBoolean("isOutgoing", false),
                isRead = obj.optBoolean("isRead", true),
                isDemo = false,
                category = finalCategory,
                confidence = if (wasManual && savedCategory != null) 0.99f else result.confidence,
                topReasonsJoined = if (wasManual && savedCategory != null) {
                    "Restored manual category override"
                } else {
                    result.topReasons.joinToString("||")
                },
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
                reminderDone = obj.optBoolean("reminderDone", false),
                spamScore = result.scam.score,
                spamReasonsJoined = result.scam.reasons.joinToString("||"),
                userOverridden = wasManual || result.usedUserOverride
            )
            if (sysId != null) existingSysIds += sysId
            existingFingerprints += fingerprint
        }
        if (entities.isNotEmpty()) {
            dao.insertMessages(entities)
            dao.deleteDuplicateSystemSmsRows()
        }
        entities.size
    }
}
