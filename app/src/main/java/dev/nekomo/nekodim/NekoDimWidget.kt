package dev.nekomo.nekodim

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class NekoDimWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(context, manager, id)
    }

    companion object {
        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            Prefs.init(context)
            val views = RemoteViews(context.packageName, R.layout.widget)
            val toggle = PendingIntent.getService(
                context, id, DimService.command(context, DimService.ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_button, toggle)
            views.setTextViewText(
                R.id.widget_button,
                if (Prefs.enabled) context.getString(R.string.dim_on) else context.getString(R.string.dim_off)
            )
            manager.updateAppWidget(id, views)
        }
    }
}
