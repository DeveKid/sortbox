package com.sortbox.sms.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.sortbox.sms.SortboxApp
import com.sortbox.sms.data.db.SmsMessageEntity
import com.sortbox.sms.data.model.SmsCategory
import com.sortbox.sms.data.sms.SmsSystemSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles Mark as Read and Inline Reply actions directly from Sortbox notifications.
 */
class SmsNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val threadKey = intent.getStringExtra(EXTRA_THREAD_KEY) ?: return
        val sender = intent.getStringExtra(EXTRA_SENDER) ?: threadKey
        val displaySender = intent.getStringExtra(EXTRA_DISPLAY_SENDER) ?: sender
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        val app = context.applicationContext as SortboxApp
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_MARK_READ -> {
                        app.database.smsDao().markThreadRead(threadKey)
                        SmsSystemSync.markSystemThreadRead(context, sender)
                        if (notificationId >= 0) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    }

                    ACTION_REPLY -> {
                        val replyText = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_REPLY_TEXT)
                            ?.toString()
                            ?.trim()
                        if (!replyText.isNullOrBlank()) {
                            val now = System.currentTimeMillis()
                            val sentViaRadio = SmsSystemSync.sendSms(context, sender, replyText)
                            val sysId = if (sentViaRadio) {
                                SmsSystemSync.insertOutgoingToTelephony(context, sender, replyText, now)
                            } else null
                            app.database.smsDao().markThreadRead(threadKey)
                            SmsSystemSync.markSystemThreadRead(context, sender)
                            app.database.smsDao().insertMessage(
                                SmsMessageEntity(
                                    systemSmsId = sysId,
                                    threadKey = threadKey,
                                    sender = sender,
                                    displaySender = displaySender,
                                    body = replyText,
                                    timestamp = now,
                                    isOutgoing = true,
                                    isRead = true,
                                    isDemo = false,
                                    category = SmsCategory.PERSONAL,
                                    confidence = 1f,
                                    topReasonsJoined = "Inline notification reply"
                                )
                            )
                        }
                        if (notificationId >= 0) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_READ = "com.sortbox.sms.ACTION_MARK_READ"
        const val ACTION_REPLY = "com.sortbox.sms.ACTION_REPLY"
        const val KEY_REPLY_TEXT = "key_reply_text"
        const val EXTRA_THREAD_KEY = "extra_thread_key"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_DISPLAY_SENDER = "extra_display_sender"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
