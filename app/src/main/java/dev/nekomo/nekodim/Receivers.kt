package dev.nekomo.nekodim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts dim + re-arms the schedule after reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Prefs.init(context)
        if (Prefs.enabled) {
            context.startForegroundService(DimService.command(context, DimService.ACTION_ON))
        }
        ScheduleManager.reschedule(context)
    }
}

/** External automation (Tasker/MacroDroid/etc.) entry point. */
class TaskerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        context.startForegroundService(DimService.command(context, action))
    }
}
