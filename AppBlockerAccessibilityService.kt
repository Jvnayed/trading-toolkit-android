package com.tradingtoolkit.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import org.json.JSONObject
import java.util.Calendar

class AppBlockerAccessibilityService : AccessibilityService() {
    private var lastBlockedPkg: String = ""
    private var lastBlockedAt: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        if (shouldBlockPackage(pkg)) {
            val now = System.currentTimeMillis()
            if (pkg == lastBlockedPkg && now - lastBlockedAt < 1200L) return
            lastBlockedPkg = pkg
            lastBlockedAt = now

            val message = getAppBlockMessage(pkg)
            val overlayIntent = Intent(this, BlockOverlayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(BlockOverlayActivity.EXTRA_PACKAGE_NAME, pkg)
                putExtra(BlockOverlayActivity.EXTRA_MESSAGE, message)
            }
            startActivity(overlayIntent)
        }
    }

    private fun shouldBlockPackage(pkg: String): Boolean {
        val raw = BridgeStore.getBlockerJson(this)
        val bk = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return false
        }
        if (!bk.optBoolean("on", false)) return false

        val blockedPkgs = bk.optJSONArray("blockedPkgs") ?: return false
        var isBlocked = false
        for (i in 0 until blockedPkgs.length()) {
            if (blockedPkgs.optString(i) == pkg) {
                isBlocked = true
                break
            }
        }
        if (!isBlocked) return false

        val now = Calendar.getInstance()
        val monBasedDay = ((now.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1 // 1=MON..7=SUN

        val appDays = bk.optJSONObject("appDays")?.optJSONArray(pkg)
        if (appDays != null && appDays.length() > 0) {
            var dayMatches = false
            for (i in 0 until appDays.length()) {
                if (appDays.optInt(i, -1) == monBasedDay) {
                    dayMatches = true
                    break
                }
            }
            if (!dayMatches) return false
        }

        val windows = bk.optJSONObject("appAllow")?.optJSONArray(pkg)
        if (windows != null && windows.length() > 0) {
            val curMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            for (i in 0 until windows.length()) {
                val w = windows.optJSONObject(i) ?: continue
                val sMin = parseHhMm(w.optString("start", ""))
                val eMin = parseHhMm(w.optString("end", ""))
                if (sMin != null && eMin != null) {
                    if (sMin <= eMin && curMin in sMin..eMin) return false
                    if (sMin > eMin && (curMin >= sMin || curMin <= eMin)) return false
                }
            }
        }

        return true
    }

    private fun getAppBlockMessage(pkg: String): String {
        val raw = BridgeStore.getBlockerJson(this)
        return try {
            val bk = JSONObject(raw)
            bk.optJSONObject("appMsg")?.optString(pkg, "") ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseHhMm(s: String): Int? {
        val parts = s.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    override fun onInterrupt() {}
}
