package com.example.moose

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

/** Application entry-point — creates notification channels needed by the foreground service. */
class MooseApplication : Application() {

    companion object {
        /** Channel ID for the persistent "app blocking is active" notification. */
        const val BLOCKING_CHANNEL_ID = "moose_blocking"
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                BLOCKING_CHANNEL_ID,
                "App Blocking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows while Moose is actively blocking apps in the background."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
