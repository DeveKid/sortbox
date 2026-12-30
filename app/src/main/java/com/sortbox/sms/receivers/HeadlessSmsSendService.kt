package com.sortbox.sms.receivers

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Required service stub for Android Default SMS App (ROLE_SMS) eligibility.
 */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
