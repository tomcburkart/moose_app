package com.example.moose.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Starts [BlockingForegroundService] on device boot so that the blocking process
 * resumes automatically without requiring the user to open Moose.
 *
 * The Android system automatically restarts the [AppBlockingAccessibilityService] at
 * boot (because it was enabled), which in turn starts [BlockingForegroundService] via
 * [AppBlockingAccessibilityService.onServiceConnected]. This receiver is an additional
 * safety net for devices where the accessibility service start may be delayed.
 *
 * The foreground service is only started if the accessibility service is actually
 * enabled — otherwise there would be a persistent notification with no actual blocking.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!isAccessibilityServiceEnabled(context)) return

        val fgIntent = Intent(context, BlockingForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(fgIntent)
        } else {
            context.startService(fgIntent)
        }
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val serviceName =
            "${context.packageName}/${AppBlockingAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(serviceName, ignoreCase = true) }
    }
}
