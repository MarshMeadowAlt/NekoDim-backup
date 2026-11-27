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
            DimService.safeStart(context, DimService.ACTION_ON)
        }
        ScheduleManager.reschedule(context)
    }
}

/** External automation (Tasker/MacroDroid/etc.) entry point. */
class TaskerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        // Exported receiver: an explicit intent to this component bypasses the
        // manifest's intent-filter, so only forward the documented actions —
        // otherwise any app could drive the service with e.g. SET_LEVEL.
        if (action !in ACTIONS) return
        Prefs.init(context)
        DimService.safeStart(context, action)
    }

    private companion object {
        val ACTIONS = setOf(
            DimService.ACTION_ON, DimService.ACTION_OFF, DimService.ACTION_TOGGLE,
            DimService.ACTION_PAUSE, DimService.ACTION_RESUME,
            DimService.ACTION_STEP_UP, DimService.ACTION_STEP_DOWN,
        )
    }
}
