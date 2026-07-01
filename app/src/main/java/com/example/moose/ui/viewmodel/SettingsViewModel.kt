package com.example.moose.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.moose.service.AppBlockingAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * Exposes the live accessibility-service permission state for [SettingsScreen].
 *
 * The underlying [flow] polls the system setting every second but is only active
 * while the screen is subscribed (`SharingStarted.WhileSubscribed`). The moment
 * the Settings tab leaves the back-stack the upstream flow is cancelled, so no
 * CPU work happens when the screen is invisible.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val serviceEnabled = flow {
        while (true) {
            emit(checkServiceEnabled())
            delay(1_000)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = checkServiceEnabled()
    )

    private fun checkServiceEnabled(): Boolean {
        val app = getApplication<Application>()
        val serviceName =
            "${app.packageName}/${AppBlockingAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            app.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(serviceName, ignoreCase = true) }
    }
}
