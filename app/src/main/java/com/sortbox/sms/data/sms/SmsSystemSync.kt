package com.sortbox.sms.data.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.ai.SmsAiEngine
import com.sortbox.sms.data.db.SmsDao
import com.sortbox.sms.data.db.SmsMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Syncs SMS messages directly from Android's Telephony.Sms ContentProvider
 * and classifies them on-device. Works with zero network access.
 */
object SmsSystemSync {

    private val syncMutex = Mutex()

    fun requiredPermissions(): Array<String> = buildList {
        add(Manifest.permission.READ_SMS)
        add(Manifest.permission.RECEIVE_SMS)
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.READ_CONTACTS)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasSendSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    suspend fun syncFromDevice(
        context: Context,
        dao: SmsDao,
        aiEngine: SmsAiEngine,
        maxMessages: Int = 1500
    ): Int = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!hasReadSmsPermission(context)) return@withContext -1
            dao.deleteDuplicateSystemSmsRows()

            val existingIds = dao.getSyncedSystemIds().toHashSet()
        val contactsMap = loadContactMap(context)

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ
        )

        val imported = mutableListOf<SmsMessageEntity>()
        try {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val addrCol = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val typeCol = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val readCol = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                var count = 0
                while (cursor.moveToNext() && count < maxMessages) {
                    val sysId = cursor.getLong(idCol)
                    if (sysId in existingIds) continue

                    val sender = cursor.getString(addrCol) ?: continue
                    val body = cursor.getString(bodyCol) ?: continue
                    val date = cursor.getLong(dateCol)
                    val type = cursor.getInt(typeCol)
                    val isRead = cursor.getInt(readCol) == 1
                    val isOutgoing = type == Telephony.Sms.MESSAGE_TYPE_SENT || type == Telephony.Sms.MESSAGE_TYPE_OUTBOX

                    val normalizedPhone = normalizePhone(sender)
                    val contactName = normalizedPhone?.let { contactsMap[it] }
                    val isContact = contactName != null
                    val displaySender = contactName ?: EntityExtractor.cleanSenderDisplay(sender)
                    val threadKey = aiEngine.normalizeSenderKey(sender)

                    val result = aiEngine.classify(sender = sender, body = body, isContact = isContact)
                    imported += SmsMessageEntity(
                        systemSmsId = sysId,
                        threadKey = threadKey,
                        sender = sender,
                        displaySender = displaySender,
                        body = body,
                        timestamp = date,
                        isOutgoing = isOutgoing,
                        isRead = isRead || isOutgoing,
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
                        spamScore = result.scam.score,
                        spamReasonsJoined = result.scam.reasons.joinToString("||"),
                        userOverridden = result.usedUserOverride
                    )
                    count++
                }
            }
        } catch (_: SecurityException) {
            return@withContext -1
        }

        if (imported.isNotEmpty()) {
            // Once real messages arrive, remove demo seed records so inbox is authentic
            dao.deleteDemoMessages()
            dao.insertMessages(imported)
            dao.deleteDuplicateSystemSmsRows()
        }
        imported.size
        }
    }

    fun sendSms(context: Context, destination: String, text: String): Boolean {
        if (!hasSendSmsPermission(context) || text.isBlank()) return false
        return runCatching {
            val manager = context.getSystemService(SmsManager::class.java)
                ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            val parts = manager.divideMessage(text)
            if (parts.size > 1) {
                manager.sendMultipartTextMessage(destination, null, parts, null, null)
            } else {
                manager.sendTextMessage(destination, null, text, null, null)
            }
            true
        }.getOrDefault(false)
    }

    private fun loadContactMap(context: Context): Map<String, String> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyMap()
        }
        val map = mutableMapOf<String, String>()
        runCatching {
            val uri: Uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val number = cursor.getString(numIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() } ?: continue
                    val key = normalizePhone(number) ?: continue
                    // Keep first valid non-blank contact name for this number
                    map.putIfAbsent(key, name)
                }
            }
        }
        return map
    }

    /**
     * Re-resolves sender display names and AI classification for already-synced device messages
     * using strict phone matching. Preserves read state, reminder completion, and manual overrides.
     */
    suspend fun repairSyncedMessages(
        context: Context,
        dao: SmsDao,
        aiEngine: SmsAiEngine
    ): Int = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            dao.deleteDuplicateSystemSmsRows()
            val contactsMap = loadContactMap(context)
            val existing = dao.getAllMessages().filter { !it.isDemo }
            if (existing.isEmpty()) return@withContext 0

        val updated = existing.map { msg ->
            val phoneKey = normalizePhone(msg.sender)
            val contactName = phoneKey?.let { contactsMap[it] }
            val isContact = contactName != null
            val cleanDisplay = contactName ?: EntityExtractor.cleanSenderDisplay(msg.sender)
            val threadKey = aiEngine.normalizeSenderKey(msg.sender)

            if (msg.userOverridden || msg.isOutgoing) {
                msg.copy(
                    threadKey = threadKey,
                    displaySender = cleanDisplay
                )
            } else {
                val result = aiEngine.classify(sender = msg.sender, body = msg.body, isContact = isContact)
                msg.copy(
                    threadKey = threadKey,
                    displaySender = cleanDisplay,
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
                    spamReasonsJoined = result.scam.reasons.joinToString("||")
                )
            }
        }
        dao.insertMessages(updated)
        updated.size
        }
    }

    /**
     * Returns a normalized 7–10 digit phone key, or null for alphanumeric DLT headers
     * (e.g. "VM-HDFCBK-S"), blank strings, or shortcodes (< 7 digits).
     */
    internal fun normalizePhone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        // Alphanumeric sender headers (e.g. VM-HDFCBK-S, AD-ICICIB-P) are never personal contacts
        if (trimmed.any { it.isLetter() }) return null
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return null
        return if (digits.length > 10) digits.takeLast(10) else digits
    }
}
