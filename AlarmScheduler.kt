package com.tradingtoolkit.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object AlarmScheduler {
    private const val REQUEST_CODE_BASE = 7000

    fun rescheduleAll(context: Context) {
        val raw = BridgeStore.getAlarmsJson(context)
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (!obj.optBoolean("on", true)) continue

            val label = obj.optString("label", "Alarm").ifBlank { "Alarm" }
            val vibMode = obj.optString("vibMode", "custom")
            val vibSec = obj.optInt("vibSec", 10).coerceAtLeast(1)
            val times = computeTimesForToday(obj)

            for ((tIdx, hhmm) in times.withIndex()) {
                val parts = hhmm.split(":")
                if (parts.size != 2) continue
                val hour = parts[0].toIntOrNull() ?: continue
                val min = parts[1].toIntOrNull() ?: continue

                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, min)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis <= now) continue

                val intent = Intent(context, AlarmReceiver::class.java).apply {
                    action = AlarmReceiver.ACTION_ALARM_TRIGGER
                    putExtra(AlarmReceiver.EXTRA_LABEL, label)
                    putExtra(AlarmReceiver.EXTRA_TIME, hhmm)
                    putExtra(AlarmReceiver.EXTRA_VIB_MODE, vibMode)
                    putExtra(AlarmReceiver.EXTRA_VIB_SEC, vibSec)
                }

                val reqCode = REQUEST_CODE_BASE + (i * 100) + tIdx
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    } else {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    }
                } catch (_: SecurityException) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            }
        }
    }

    private fun computeTimesForToday(obj: JSONObject): List<String> {
        val now = Calendar.getInstance()
        val todayStr = String.format(
            "%04d-%02d-%02d",
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
        val monBasedDay = ((now.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1 // 1=MON..7=SUN

        val type = obj.optString("type", "week")
        if (type == "date") {
            if (obj.optString("date", "") != todayStr) return emptyList()
        } else {
            val days = obj.optJSONArray("days") ?: return emptyList()
            var matched = false
            for (d in 0 until days.length()) {
                if (days.optInt(d, -1) == monBasedDay) {
                    matched = true
                    break
                }
            }
            if (!matched) return emptyList()
        }

        val mode = obj.optString("mode", "repeat")
        if (mode == "once") {
            val t = obj.optString("time", "")
            return if (t.isNotBlank()) listOf(t) else emptyList()
        }

        val start = obj.optString("start", "")
        val end = obj.optString("end", "")
        if (start.isBlank() || end.isBlank()) return emptyList()

        val sp = start.split(":")
        val ep = end.split(":")
        if (sp.size != 2 || ep.size != 2) return emptyList()

        val sMin = (sp[0].toIntOrNull() ?: 0) * 60 + (sp[1].toIntOrNull() ?: 0)
        val eMin = (ep[0].toIntOrNull() ?: 0) * 60 + (ep[1].toIntOrNull() ?: 0)
        val step = (obj.optInt("intH", 0).coerceAtLeast(0) * 60) + obj.optInt("intM", 0).coerceAtLeast(0)
        if (step <= 0 || eMin < sMin) return emptyList()

        val result = ArrayList<String>()
        var cur = sMin
        var guard = 0
        while (cur <= eMin && guard < 288) {
            result.add(String.format("%02d:%02d", cur / 60, cur % 60))
            cur += step
            guard++
        }
        return result
    }
}
