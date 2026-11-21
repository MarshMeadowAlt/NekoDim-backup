package dev.nekomo.nekodim

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

object ScheduleManager {

    private fun pending(context: Context, on: Boolean): PendingIntent =
        PendingIntent.getBroadcast(
            context, if (on) 10 else 11,
            Intent(context, ScheduleReceiver::class.java).setAction(
                if (on) ScheduleReceiver.ACTION_ON else ScheduleReceiver.ACTION_OFF
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun nextOccurrence(minutesOfDay: Int, fromNow: Boolean): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
            set(Calendar.MINUTE, minutesOfDay % 60)
        }
        if (!fromNow || cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun reschedule(context: Context) {
        cancel(context)
        if (!Prefs.scheduleEnabled) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val start = nextOccurrence(Prefs.scheduleStart, true)
        val end = nextOccurrence(Prefs.scheduleEnd, true)
        runCatching {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pending(context, true))
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending(context, false))
        }.onFailure {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pending(context, true))
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending(context, false))
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(context, true))
        am.cancel(pending(context, false))
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ON -> {
                context.startForegroundService(DimService.command(context, DimService.ACTION_ON))
            }
            ACTION_OFF -> {
                context.startForegroundService(DimService.command(context, DimService.ACTION_OFF))
            }
        }
        ScheduleManager.reschedule(context) // re-arm for the next day
    }

    companion object {
        const val ACTION_ON = "dev.nekomo.nekodim.sched.ON"
        const val ACTION_OFF = "dev.nekomo.nekodim.sched.OFF"
    }
}
