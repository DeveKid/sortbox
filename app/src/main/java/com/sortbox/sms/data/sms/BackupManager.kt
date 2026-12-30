package com.sortbox.sms.data.sms

import android.content.Context
import android.net.Uri
import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.ai.SmsAiEngine
import com.sortbox.sms.data.db.SmsDao
import com.sortbox.sms.data.db.SmsMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only backup & restore via Android Storage Access Framework (zero cloud).
 */
object BackupManager {

    suspend fun exportToUri(context: Context, uri: Uri, dao: SmsDao): Int = withContext(Dispatchers.IO) {
        val messages = dao.getAllMessages()
        val root = JSONObject().apply {
            put("app", "Sortbox")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            val arr = JSONArray()
            messages.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("sender", m.sender)
                        put("displaySender", m.displaySender)
                        put("body", m.body)
                        put("timestamp", m.timestamp)
                        put("isOutgoing", m.isOutgoing)
                        put("isRead", m.isRead)
                        put("category", m.category.name)
                        put("reminderDone", m.reminderDone)
                    }
                )
            }
            put("messages", arr)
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
        val arr = root.getJSONArray("messages")
        val entities = mutableListOf<SmsMessageEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val sender = obj.getString("sender")
            val body = obj.getString("body")
            val result = aiEngine.classify(sender, body, isContact = false)
            entities += SmsMessageEntity(
                threadKey = aiEngine.normalizeSenderKey(sender),
                sender = sender,
                displaySender = obj.optString("displaySender", EntityExtractor.cleanSenderDisplay(sender)),
                body = body,
                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                isOutgoing = obj.optBoolean("isOutgoing", false),
                isRead = obj.optBoolean("isRead", true),
                isDemo = false,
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
                reminderDone = obj.optBoolean("reminderDone", false),
                spamScore = result.scam.score,
                spamReasonsJoined = result.scam.reasons.joinToString("||"),
                userOverridden = result.usedUserOverride
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertMessages(entities)
        }
        entities.size
    }
}
