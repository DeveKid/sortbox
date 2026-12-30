package com.sortbox.sms

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.sortbox.sms.ai.NaiveBayesClassifier
import com.sortbox.sms.ai.SmsAiEngine
import com.sortbox.sms.data.db.SortboxDatabase
import com.sortbox.sms.data.prefs.UserPreferences

class SortboxApp : Application() {
    lateinit var database: SortboxDatabase
        private set
    lateinit var aiEngine: SmsAiEngine
        private set
    lateinit var preferences: UserPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        database = SortboxDatabase.getInstance(this)
        preferences = UserPreferences(this)

        val modelJson = assets.open("sms_model.json").bufferedReader().use { it.readText() }
        val classifier = NaiveBayesClassifier.fromJson(modelJson)
        aiEngine = SmsAiEngine(classifier)

        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val otpChannel = NotificationChannel(
                CHANNEL_OTP,
                getString(R.string.notification_channel_otp),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant offline OTP alerts with one-tap copy"
            }
            val generalChannel = NotificationChannel(
                CHANNEL_GENERAL,
                getString(R.string.notification_channel_general),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Personal messages, transactions, and deliveries"
            }
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled offline reminders for upcoming bills, flights, and trains"
            }
            manager.createNotificationChannel(otpChannel)
            manager.createNotificationChannel(generalChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }

    companion object {
        const val CHANNEL_OTP = "sortbox_otp_channel"
        const val CHANNEL_GENERAL = "sortbox_general_channel"
        const val CHANNEL_REMINDERS = "sortbox_reminders_channel"
    }
}
