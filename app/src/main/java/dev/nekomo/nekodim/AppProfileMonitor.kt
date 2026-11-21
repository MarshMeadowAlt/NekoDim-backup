package dev.nekomo.nekodim

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings

/**
 * Polls UsageStats for the foreground app so the dim overlay
 * can activate only for user-selected packages.
 */
class AppProfileMonitor(
    private val context: Context,
    private val onChange: () -> Unit
) {
    private val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val handler = Handler(Looper.getMainLooper())
    private var current: String? = null
    private var running = false

    private val poll = object : Runnable {
        override fun run() {
            val fg = foregroundPackage()
            if (fg != current) {
                current = fg
                onChange()
            }
            handler.postDelayed(this, 1000)
        }
    }

    fun start() {
        if (!running) {
            running = true
            handler.post(poll)
        }
    }

    fun stop() {
        running = false
        handler.removeCallbacks(poll)
    }

    /** true = dim applies for whatever is in the foreground right now. */
    fun dimForCurrentApp(): Boolean =
        current?.let { it in Prefs.perAppPackages } ?: true

    private fun foregroundPackage(): String? {
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 10_000, now)
        val e = UsageEvents.Event()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                e.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            ) last = e.packageName
        }
        return last ?: current
    }

    companion object {
        fun hasUsageAccess(context: Context): Boolean {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (android.os.Build.VERSION.SDK_INT >= 29) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.packageName
                )
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }

        fun requestIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
}
