package com.sortbox.sms.receivers

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sortbox.sms.MainActivity
import com.sortbox.sms.R
import com.sortbox.sms.SortboxApp
import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Telephony.Sms.Intents.SMS_DELIVER_ACTION &&
            action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION
        ) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.first().displayOriginatingAddress ?: return
        val fullBody = messages.joinToString("") { it.displayMessageBody ?: "" }
        val timestamp = messages.first().timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()

        val app = context.applicationContext as SortboxApp
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Hydrate latest user overrides before classifying
                val overrides = app.database.smsDao().getSenderOverrides().associate { it.senderKey to it.category }
                app.aiEngine.setSenderOverrides(overrides)

                val result = app.aiEngine.classify(sender = sender, body = fullBody, isContact = false)
                val displaySender = EntityExtractor.cleanSenderDisplay(sender)
                val entity = SmsMessageEntity(
                    threadKey = app.aiEngine.normalizeSenderKey(sender),
                    sender = sender,
                    displaySender = displaySender,
                    body = fullBody,
                    timestamp = timestamp,
                    isRead = false,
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
                val id = app.database.smsDao().insertMessage(entity)

                // Silence notifications for Spam and Promotional clutter
                if (result.category != SmsCategory.SPAM && result.category != SmsCategory.PROMOTION) {
                    showNotification(context, id.toInt(), displaySender, fullBody, result.entities.otpCode)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        otpCode: String?
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (otpCode != null) SortboxApp.CHANNEL_OTP else SortboxApp.CHANNEL_GENERAL
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (otpCode != null) "OTP $otpCode · $title" else title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setPriority(if (otpCode != null) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)

        if (otpCode != null) {
            val copyIntent = Intent(context, OtpCopyReceiver::class.java).apply {
                putExtra(OtpCopyReceiver.EXTRA_OTP, otpCode)
                putExtra(OtpCopyReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notificationId + 10_000,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.action_copy_otp), copyPending)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
