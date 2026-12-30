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
        dao.deleteOldOtps(now - rules.deleteOtpAfterHours * 3_600_000L)
        dao.deleteOldPromotions(now - rules.deletePromoAfterDays * 86_400_000L)
        dao.deleteOldSpam(now - rules.deleteSpamAfterDays * 86_400_000L)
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
