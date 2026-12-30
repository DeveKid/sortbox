package com.sortbox.sms.receivers

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.sortbox.sms.MainActivity
import com.sortbox.sms.R
import com.sortbox.sms.SortboxApp
import com.sortbox.sms.ai.EntityExtractor
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.sms.SmsSystemSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Telephony.Sms.Intents.SMS_DELIVER_ACTION &&
            action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION
        ) return

        val isDefault = SmsSystemSync.isDefaultSmsApp(context)
        // Avoid double-inserting when holding ROLE_SMS (Android delivers both SMS_DELIVER and SMS_RECEIVED)
        if (isDefault && action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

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

                val contactName = SmsSystemSync.lookupContactName(context, sender)
                val isContact = contactName != null
                val displaySender = contactName ?: EntityExtractor.cleanSenderDisplay(sender)
                val threadKey = app.aiEngine.normalizeSenderKey(sender)

                // Persist to system Telephony.Sms.Inbox when acting as default SMS app
                val systemSmsId = if (isDefault && action == Telephony.Sms.Intents.SMS_DELIVER_ACTION) {
                    SmsSystemSync.insertIncomingToTelephony(context, sender, fullBody, timestamp)
                } else null

                val result = app.aiEngine.classify(sender = sender, body = fullBody, isContact = isContact)
                val entity = SmsMessageEntity(
                    systemSmsId = systemSmsId,
                    threadKey = threadKey,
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
                    val otpNotifEnabled = app.preferences.otpNotifications.first()
                    val allowOtpAction = otpNotifEnabled && result.entities.otpCode != null
                    showNotification(
                        context = context,
                        notificationId = id.toInt(),
                        threadKey = threadKey,
                        sender = sender,
                        title = displaySender,
                        body = fullBody,
                        category = result.category,
                        otpCode = if (allowOtpAction) result.entities.otpCode else null,
                        messageId = id
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        threadKey: String,
        sender: String,
        title: String,
        body: String,
        category: SmsCategory,
        otpCode: String?,
        messageId: Long
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_THREAD_KEY, threadKey)
            putExtra(MainActivity.EXTRA_HIGHLIGHT_ID, messageId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (otpCode != null) SortboxApp.CHANNEL_OTP else SortboxApp.CHANNEL_GENERAL
        val isSensitive = otpCode != null || category == SmsCategory.TRANSACTION

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sortbox)
            .setContentTitle(if (otpCode != null) "OTP $otpCode · $title" else title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setPriority(if (otpCode != null) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(if (isSensitive) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)

        if (isSensitive) {
            val publicVersion = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_sortbox)
                .setContentTitle(if (otpCode != null) "New OTP received" else "New finance alert")
                .setContentText("Unlock to view message")
                .build()
            builder.setPublicVersion(publicVersion)
        }

        // One-tap Copy OTP action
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

        // Mark Read action
        val readIntent = Intent(context, SmsNotificationActionReceiver::class.java).apply {
            action = SmsNotificationActionReceiver.ACTION_MARK_READ
            putExtra(SmsNotificationActionReceiver.EXTRA_THREAD_KEY, threadKey)
            putExtra(SmsNotificationActionReceiver.EXTRA_SENDER, sender)
            putExtra(SmsNotificationActionReceiver.EXTRA_DISPLAY_SENDER, title)
            putExtra(SmsNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val readPending = PendingIntent.getBroadcast(
            context,
            notificationId + 20_000,
            readIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, context.getString(R.string.action_mark_read), readPending)

        // Inline Reply action for personal / phone-number senders
        val canReply = category == SmsCategory.PERSONAL && sender.none { it.isLetter() }
        if (canReply) {
            val remoteInput = RemoteInput.Builder(SmsNotificationActionReceiver.KEY_REPLY_TEXT)
                .setLabel(context.getString(R.string.action_reply))
                .build()
            val replyIntent = Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_REPLY
                putExtra(SmsNotificationActionReceiver.EXTRA_THREAD_KEY, threadKey)
                putExtra(SmsNotificationActionReceiver.EXTRA_SENDER, sender)
                putExtra(SmsNotificationActionReceiver.EXTRA_DISPLAY_SENDER, title)
                putExtra(SmsNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val replyPending = PendingIntent.getBroadcast(
                context,
                notificationId + 30_000,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            builder.addAction(
                NotificationCompat.Action.Builder(0, context.getString(R.string.action_reply), replyPending)
                    .addRemoteInput(remoteInput)
                    .setAllowGeneratedReplies(true)
                    .build()
            )
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
