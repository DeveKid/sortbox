package com.sortbox.sms.receivers

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sortbox.sms.MainActivity
import com.sortbox.sms.R
import com.sortbox.sms.SortboxApp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Schedules offline local reminder notifications via WorkManager (zero SCHEDULE_EXACT_ALARM
 * permission needed). Also provides pure date parsing shared with Add-to-Calendar intents.
 */
class ReminderNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val messageId = inputData.getLong(KEY_MESSAGE_ID, -1L)
        val threadKey = inputData.getString(KEY_THREAD_KEY).orEmpty()
        val title = inputData.getString(KEY_TITLE) ?: "Upcoming Reminder"
        val body = inputData.getString(KEY_BODY).orEmpty()

        val app = applicationContext as SortboxApp
        if (messageId > 0L) {
            val existing = app.database.smsDao().getMessageById(messageId)
            if (existing == null || existing.reminderDone) {
                return Result.success()
            }
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (threadKey.isNotBlank()) putExtra(MainActivity.EXTRA_THREAD_KEY, threadKey)
            if (messageId > 0L) putExtra(MainActivity.EXTRA_HIGHLIGHT_ID, messageId)
        }
        val openPending = PendingIntent.getActivity(
            applicationContext,
            (messageId.toInt() and 0x7FFF) + 40_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(applicationContext, SortboxApp.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_sortbox)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                (messageId.toInt() and 0x7FFF) + 40_000,
                notif
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_MESSAGE_ID = "message_id"
        const val KEY_THREAD_KEY = "thread_key"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"

        private val DATE_FORMATS = listOf(
            "dd MMM yyyy",
            "dd-MMM-yyyy",
            "dd MMM yy",
            "dd-MMM-yy",
            "dd/MM/yyyy",
            "dd-MM-yyyy",
            "dd/MM/yy",
            "dd-MM-yy",
            "yyyy-MM-dd",
            "dd MMM",
            "d MMM yyyy",
            "d MMM"
        )

        /** Parses human-readable due/travel dates extracted from SMS into 09:00 local epoch millis. */
        fun parseDueDateEpoch(label: String?, nowMillis: Long = System.currentTimeMillis()): Long? {
            if (label.isNullOrBlank()) return null
            val trimmed = label.trim()
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

            if (trimmed.equals("today", ignoreCase = true)) {
                return Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            if (trimmed.equals("tomorrow", ignoreCase = true)) {
                return Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }

            val cleaned = trimmed
                .replace(Regex("""(\d+)(st|nd|rd|th)\b""", RegexOption.IGNORE_CASE), "$1")
                .replace(Regex("""\s+"""), " ")

            for (pattern in DATE_FORMATS) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(cleaned)
                }.getOrNull() ?: continue

                val cal = Calendar.getInstance().apply {
                    time = parsed
                    if (!pattern.contains("y")) {
                        set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
                        if (timeInMillis < nowMillis - 86_400_000L * 30) {
                            add(Calendar.YEAR, 1)
                        }
                    } else if (get(Calendar.YEAR) < 100) {
                        add(Calendar.YEAR, 2000)
                    }
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return cal.timeInMillis
            }
            return null
        }

        fun schedule(
            context: Context,
            messageId: Long,
            threadKey: String,
            title: String,
            body: String,
            dueDateLabel: String?,
            nowMillis: Long = System.currentTimeMillis()
        ): Long? {
            val dueEpoch = parseDueDateEpoch(dueDateLabel, nowMillis) ?: return null
            // Notify 1 day before at 9 AM if still in the future; otherwise 2 hours before due or 15s demo nudge
            val oneDayBefore = dueEpoch - 86_400_000L
            val triggerAt = when {
                oneDayBefore > nowMillis + 60_000L -> oneDayBefore
                dueEpoch > nowMillis + 60_000L -> dueEpoch
                else -> return null
            }
            val delayMs = (triggerAt - nowMillis).coerceAtLeast(60_000L)
            val data = Data.Builder()
                .putLong(KEY_MESSAGE_ID, messageId)
                .putString(KEY_THREAD_KEY, threadKey)
                .putString(KEY_TITLE, title)
                .putString(KEY_BODY, body)
                .build()

            val req = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                workName(messageId),
                ExistingWorkPolicy.REPLACE,
                req
            )
            return triggerAt
        }

        fun cancel(context: Context, messageId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(workName(messageId))
        }

        private fun workName(messageId: Long) = "sortbox_reminder_$messageId"
    }
}
