package com.routepilot.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre

@HiltAndroidApp
class RoutePilotApp : Application() {

    override fun onCreate() {
        super.onCreate()
        runCatching {
            MapLibre.getInstance(this)
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val liveRouteChannel = NotificationChannel(
                LIVE_ROUTE_CHANNEL_ID,
                getString(R.string.live_route_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.live_route_channel_desc)
                setShowBadge(false)
            }

            val backupChannel = NotificationChannel(
                BACKUP_CHANNEL_ID,
                getString(R.string.backup_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )

            manager.createNotificationChannel(liveRouteChannel)
            manager.createNotificationChannel(backupChannel)
        }
    }

    companion object {
        const val LIVE_ROUTE_CHANNEL_ID = "live_route_tracking"
        const val BACKUP_CHANNEL_ID = "backup_reminders"
    }
}
