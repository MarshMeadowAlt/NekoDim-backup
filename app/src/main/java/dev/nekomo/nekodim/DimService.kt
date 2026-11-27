package dev.nekomo.nekodim

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class DimService : Service() {

    private val wm by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    private var overlay: View? = null
    private var autoDim: AutoDimManager? = null
    private var appMonitor: AppProfileMonitor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // startForeground throws CannotPostForegroundServiceNotificationException
        // (asynchronously, so uncatchable) on Android 13+ when POST_NOTIFICATIONS
        // hasn't been granted or the channel is blocked. Without the foreground
        // notification the service still runs — the user can grant permission
        // from the app's permission list and restart it.
        if (notificationsAllowed(this)) {
            startForeground(NOTIF_ID, buildNotification())
        } else {
            android.util.Log.w("DimService", "notifications not allowed; running without FGS notification")
        }
        if (Prefs.autoLight || Prefs.proximityPause) startSensors()
        if (Prefs.perAppEnabled) startAppMonitor()
        apply()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ON -> { Prefs.enabled = true; Prefs.paused = false }
            ACTION_OFF -> Prefs.enabled = false
            ACTION_TOGGLE -> Prefs.enabled = !Prefs.enabled
            ACTION_PAUSE -> Prefs.paused = true
            ACTION_RESUME -> Prefs.paused = false
            ACTION_SET_LEVEL -> Prefs.level = intent.getIntExtra(EXTRA_LEVEL, Prefs.level)
            ACTION_STEP_UP -> Prefs.level = Prefs.level + 10
            ACTION_STEP_DOWN -> Prefs.level = Prefs.level - 10
            ACTION_REFRESH -> { /* re-read prefs and reapply */ }
        }
        // Re-check feature toggles in case they changed via Tasker/UI.
        // Promote to foreground on every start, not just onCreate: a service
        // first started while notifications were blocked would otherwise stay
        // background forever even after the permission is granted.
        if (notificationsAllowed(this)) {
            startForeground(NOTIF_ID, buildNotification())
        }
        if (Prefs.autoLight || Prefs.proximityPause) startSensors() else stopSensors()
        if (Prefs.perAppEnabled) startAppMonitor() else stopAppMonitor()
        apply()
        // Dim turned off — nothing left to run for. Stop the service (and its
        // foreground notification) instead of lingering forever as START_STICKY.
        if (!Prefs.enabled) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun apply() {
        val active = Prefs.enabled && !Prefs.paused &&
            (!Prefs.perAppEnabled || appMonitor?.dimForCurrentApp() != false)
        if (active) showOverlay() else hideOverlay()
        updateBrightness(active)
        updateNotification()
        updateWidgets()
    }

    private fun updateWidgets() {
        runCatching {
            val mgr = android.appwidget.AppWidgetManager.getInstance(this)
            val ids = mgr.getAppWidgetIds(
                android.content.ComponentName(this, NekoDimWidget::class.java)
            )
            ids.forEach { NekoDimWidget.update(this, mgr, it) }
        }
    }

    private fun overlayAlpha(): Int = (Prefs.level * 255 / 100).coerceAtMost(240)

    private fun showOverlay() {
        // BadTokenException if SYSTEM_ALERT_WINDOW was never granted (or got
        // revoked) — e.g. a Tasker/widget broadcast can reach here without the
        // activity permission flow having run.
        if (!Settings.canDrawOverlays(this)) {
            android.util.Log.w("DimService", "overlay permission missing; skipping overlay")
            return
        }
        val v = overlay ?: runCatching {
            View(this).also { view ->
                wm.addView(view, layoutParams())
                overlay = view
            }
        }.getOrNull() ?: return
        v.setBackgroundColor(Color.argb(overlayAlpha(), Color.red(Prefs.color), Color.green(Prefs.color), Color.blue(Prefs.color)))
    }

    private fun hideOverlay() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
    }

    private fun overlayType() =
        if (android.os.Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_SYSTEM_ALERT

    private fun layoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    )

    private fun updateBrightness(active: Boolean) {
        if (!Settings.System.canWrite(this)) return
        if (active && Prefs.dimBrightness) {
            // The original level lives in Prefs, not memory: after a START_STICKY
            // process restart the already-dimmed value would otherwise be saved
            // as "original" and disabling would restore the wrong brightness.
            if (!Prefs.brightnessApplied) {
                Prefs.savedBrightness = runCatching {
                    Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
                }.getOrDefault(-1)
                Prefs.brightnessApplied = true
            }
            val target = (Prefs.brightnessFloor * 255 / 100).coerceIn(1, 255)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
        } else if (Prefs.brightnessApplied) {
            if (Prefs.savedBrightness >= 0) {
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, Prefs.savedBrightness)
            }
            Prefs.brightnessApplied = false
            Prefs.savedBrightness = -1
        }
    }

    private fun startSensors() {
        if (autoDim == null) {
            autoDim = AutoDimManager(this,
                onLevel = { lux -> if (Prefs.autoLight) { Prefs.level = lux; apply() } },
                onProximity = { near -> if (Prefs.proximityPause) { Prefs.paused = near; apply() } })
        }
        autoDim?.start()
    }

    private fun stopSensors() { autoDim?.stop(); autoDim = null }

    private fun startAppMonitor() {
        if (appMonitor == null) {
            appMonitor = AppProfileMonitor(this) { apply() }
        }
        appMonitor?.start()
    }

    private fun stopAppMonitor() { appMonitor?.stop(); appMonitor = null }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, DimService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, NekoDimApp.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(when {
                !Prefs.enabled -> R.string.notif_off
                Prefs.paused -> R.string.notif_paused
                else -> R.string.notif_active
            }))
            .setContentIntent(open)
            .addAction(0, getString(R.string.toggle), toggle)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(android.app.NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    override fun onDestroy() {
        updateBrightness(false)
        hideOverlay()
        stopSensors()
        stopAppMonitor()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 1
        const val ACTION_ON = "dev.nekomo.nekodim.ON"
        const val ACTION_OFF = "dev.nekomo.nekodim.OFF"
        const val ACTION_TOGGLE = "dev.nekomo.nekodim.TOGGLE"
        const val ACTION_PAUSE = "dev.nekomo.nekodim.PAUSE"
        const val ACTION_RESUME = "dev.nekomo.nekodim.RESUME"
        const val ACTION_SET_LEVEL = "dev.nekomo.nekodim.SET_LEVEL"
        const val ACTION_STEP_UP = "dev.nekomo.nekodim.STEP_UP"
        const val ACTION_STEP_DOWN = "dev.nekomo.nekodim.STEP_DOWN"
        const val ACTION_REFRESH = "dev.nekomo.nekodim.REFRESH"
        const val EXTRA_LEVEL = "level"

        fun command(context: Context, action: String): Intent =
            Intent(context, DimService::class.java).setAction(action)

        fun notificationsAllowed(context: Context): Boolean =
            androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()

        /** FGS starts can throw on Android 12+ from background contexts. */
        fun safeStart(context: Context, action: String) {
            runCatching {
                if (notificationsAllowed(context)) {
                    androidx.core.content.ContextCompat.startForegroundService(
                        context, command(context, action)
                    )
                } else {
                    // Plain start: no startForeground() obligation, so no
                    // ForegroundServiceDidNotStartInTimeException. The service
                    // just runs without the persistent notification.
                    context.startService(command(context, action))
                }
            }
        }
    }
}
