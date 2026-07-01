package com.example.moose.ui.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class StatsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)
    private val pm: PackageManager = application.packageManager

    private val _hasPermission = MutableStateFlow(hasUsageStatsPermission(application))
    val hasPermission: StateFlow<Boolean> = _hasPermission

    private val _usageStats = MutableStateFlow<List<AppUsageStat>>(emptyList())
    val usageStats: StateFlow<List<AppUsageStat>> = _usageStats

    init {
        val application = getApplication<Application>()
        // Reload stats whenever the managed-app set actually changes.
        viewModelScope.launch {
            repository.managedApps.distinctUntilChanged().collect { managedPkgs ->
                if (_hasPermission.value) {
                    _usageStats.value = loadUsageStats(application, pm, managedPkgs)
                }
            }
        }
    }

    /** Re-check permission and reload stats. Call when the screen resumes. */
    fun refresh() {
        val application = getApplication<Application>()
        _hasPermission.value = hasUsageStatsPermission(application)
        if (_hasPermission.value) {
            viewModelScope.launch {
                val managedPkgs = repository.managedApps.first()
                _usageStats.value = loadUsageStats(application, pm, managedPkgs)
            }
        }
    }
}
