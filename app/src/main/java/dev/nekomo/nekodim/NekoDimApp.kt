package dev.nekomo.nekodim

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class NekoDimApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SERVICE,
                    getString(R.string.channel_service),
                    NotificationManager.IMPORTANCE_LOW
                ).apply { setShowBadge(false) }
            )
        }
    }

    companion object {
        const val CHANNEL_SERVICE = "dim_service"
    }
}
