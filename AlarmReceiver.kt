package com.tradingtoolkit.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ALARM_DISMISS -> {
                context.stopService(Intent(context, AlarmVibrationService::class.java))
            }
            ACTION_ALARM_TRIGGER, null -> {
                val svcIntent = Intent(context, AlarmVibrationService::class.java).apply {
                    putExtra(EXTRA_LABEL, intent.getStringExtra(EXTRA_LABEL) ?: "Alarm")
                    putExtra(EXTRA_TIME, intent.getStringExtra(EXTRA_TIME) ?: "")
                    putExtra(EXTRA_VIB_MODE, intent.getStringExtra(EXTRA_VIB_MODE) ?: "custom")
                    putExtra(EXTRA_VIB_SEC, intent.getIntExtra(EXTRA_VIB_SEC, 10))
                }
                ContextCompat.startForegroundService(context, svcIntent)
            }
        }
    }

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.tradingtoolkit.app.ACTION_ALARM_TRIGGER"
        const val ACTION_ALARM_DISMISS = "com.tradingtoolkit.app.ACTION_ALARM_DISMISS"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_TIME = "extra_time"
        const val EXTRA_VIB_MODE = "extra_vib_mode"
        const val EXTRA_VIB_SEC = "extra_vib_sec"
    }
}
