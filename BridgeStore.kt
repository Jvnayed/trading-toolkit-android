package com.tradingtoolkit.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

object BridgeStore {
    private const val PREFS_NAME = "tk_android_bridge_prefs"
    private const val KEY_BLOCKER_JSON = "blocker_json"
    private const val KEY_ALARMS_JSON = "alarms_json"

    fun saveBlockerJson(context: Context, json: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BLOCKER_JSON, json)
            .apply()
        AlarmScheduler.rescheduleAll(context)
    }

    fun getBlockerJson(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BLOCKER_JSON, "{}") ?: "{}"
    }

    fun saveAlarmsJson(context: Context, json: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALARMS_JSON, json)
            .apply()
        AlarmScheduler.rescheduleAll(context)
    }

    fun getAlarmsJson(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ALARMS_JSON, "[]") ?: "[]"
    }

    fun getInstalledAppsJson(context: Context): String {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val arr = JSONArray()
        val seen = HashSet<String>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString() ?: pkg
            val obj = JSONObject().apply {
                put("packageName", pkg)
                put("label", label)
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}
