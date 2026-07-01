package com.example.moose.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.moose.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Cleans up all Moose data associated with a package that has been fully uninstalled.
 *
 * Listens for [Intent.ACTION_PACKAGE_FULLY_REMOVED] (not fired for updates or partial
 * removals) and removes the app from the managed-app set plus deletes all of its block
 * windows (which cascade to window-task associations via [AppRepository.deleteTimeWindowsForApp]).
 */
class PackageRemovedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        val packageName = intent.data?.schemeSpecificPart ?: return

        val repository = AppRepository(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.deleteTimeWindowsForApp(packageName)
                repository.removeManagedApp(packageName)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
