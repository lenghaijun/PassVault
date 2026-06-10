package com.passvault.app.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

class LockService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "com.passvault.app.ACTION_LOCK" -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }
}
