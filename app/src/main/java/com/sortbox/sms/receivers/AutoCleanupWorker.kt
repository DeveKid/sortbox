package com.sortbox.sms.receivers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sortbox.sms.SortboxApp
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AutoCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SortboxApp
        val rules = app.preferences.cleanupRules.first()
        if (!rules.enabled) return Result.success()

        val now = System.currentTimeMillis()
        val dao = app.database.smsDao()
        val otpCutoff = now - rules.deleteOtpAfterHours * 3_600_000L
        val promoCutoff = now - rules.deletePromoAfterDays * 86_400_000L
        val spamCutoff = now - rules.deleteSpamAfterDays * 86_400_000L

        val sysIdsToDelete = buildList {
            addAll(dao.getOldOtpSystemIds(otpCutoff))
            addAll(dao.getOldPromoSystemIds(promoCutoff))
            addAll(dao.getOldSpamSystemIds(spamCutoff))
        }
        if (sysIdsToDelete.isNotEmpty()) {
            com.sortbox.sms.data.sms.SmsSystemSync.deleteSystemSmsByIds(applicationContext, sysIdsToDelete)
        }

        dao.deleteOldOtps(otpCutoff)
        dao.deleteOldPromotions(promoCutoff)
        dao.deleteOldSpam(spamCutoff)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "sortbox_auto_cleanup"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<AutoCleanupWorker>(12, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
