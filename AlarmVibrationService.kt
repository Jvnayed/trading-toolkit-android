package com.tradingtoolkit.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

class AlarmVibrationService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null

    override fun onCreate() {
        super.onCreate()
        ensureSilentChannel()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = intent?.getStringExtra(AlarmReceiver.EXTRA_LABEL) ?: "Alarm"
        val time = intent?.getStringExtra(AlarmReceiver.EXTRA_TIME) ?: ""
        val vibMode = intent?.getStringExtra(AlarmReceiver.EXTRA_VIB_MODE) ?: "custom"
        val vibSec = intent?.getIntExtra(AlarmReceiver.EXTRA_VIB_SEC, 10)?.coerceAtLeast(1) ?: 10

        startForeground(NOTIFICATION_ID, buildNotification(label, time))
        startStrongVibration(vibMode, vibSec)

        handler.removeCallbacksAndMessages(null)
        if (vibMode != "nolimit") {
            handler.postDelayed({ stopSelf() }, vibSec * 1000L)
        }
        return START_NOT_STICKY
    }

    private fun ensureSilentChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Silent Vibration Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null) // Strictly no ringtone
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 900L, 300L, 900L, 300L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(label: String, time: String): Notification {
        val dismissIntent = Intent(this, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_DISMISS
        }
        val dismissPi = PendingIntent.getBroadcast(
            this,
            9001,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (time.isNotBlank()) "Vibration alarm · $time" else "Vibration alarm active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label)
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Dismiss", dismissPi)
            .build()
    }

    private fun startStrongVibration(vibMode: String, vibSec: Int) {
        val vib = vibrator ?: return
        val pattern = longArrayOf(0L, 900L, 250L, 900L, 250L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val repeatIndex = if (vibMode == "nolimit" || vibSec >= 3) 1 else -1
            val effect = VibrationEffect.createWaveform(pattern, repeatIndex)
            vib.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(pattern, if (vibMode == "nolimit") 1 else -1)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "tk_silent_vibration_alarm"
        const val NOTIFICATION_ID = 4201
    }
}
