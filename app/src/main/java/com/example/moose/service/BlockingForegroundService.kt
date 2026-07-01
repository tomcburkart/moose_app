package com.example.moose.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.moose.MainActivity
import com.example.moose.MooseApplication
import com.example.moose.R

/**
 * A foreground [Service] that keeps the app process alive even after the user removes
 * Moose from the recent-apps list.
 *
 * By running as a foreground service with [android.app.Service.START_STICKY], the OS
 * restarts this service (and therefore the whole process) almost immediately if it is
 * killed. This ensures the [AppBlockingAccessibilityService] keeps monitoring foreground
 * app changes without any gap.
 *
 * The service is started from [AppBlockingAccessibilityService.onServiceConnected] and
 * should therefore only be running while the accessibility service is enabled.
 */
class BlockingForegroundService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1001
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, MooseApplication.BLOCKING_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Moose")
            .setContentText("App blocking is active")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
