package com.example.moose.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppInfo
import com.example.moose.data.AppRepository
import com.example.moose.data.db.CriterionMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class AppsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)

    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps

    /** Set of package names the user has toggled as "managed". */
    val managedApps: StateFlow<Set<String>> = repository.managedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Set of package names that have at least one block schedule configured. */
    val appsWithSchedules: StateFlow<Set<String>> = repository.appsWithSchedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val clockTicks = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }

    private val _blockedPackages = MutableStateFlow<Set<String>>(emptySet())
    val blockedPackages: StateFlow<Set<String>> = _blockedPackages

    init {
        loadInstalledApps()
        observeBlockedPackages()
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            val pm = getApplication<Application>().packageManager
            val apps = withContext(Dispatchers.IO) {
                val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                pm.queryIntentActivities(launchIntent, PackageManager.GET_META_DATA)
                    .map { resolveInfo ->
                        AppInfo(
                            packageName = resolveInfo.activityInfo.packageName,
                            label = resolveInfo.loadLabel(pm).toString(),
                            icon = resolveInfo.loadIcon(pm)
                        )
                    }
                    .filter { it.packageName != getApplication<Application>().packageName }
                    .sortedBy { it.label.lowercase() }
                    .distinctBy { it.packageName }
            }
            _installedApps.value = apps
        }
    }

    fun toggleManaged(packageName: String) {
        viewModelScope.launch {
            val wasManaged = managedApps.value.contains(packageName)
            repository.toggleManagedApp(packageName)
            val action = if (wasManaged) "disabled" else "enabled"
            repository.log("Apps", "Blocking $action for $packageName")
        }
    }

    private fun observeBlockedPackages() {
        viewModelScope.launch {
            combine(managedApps, appsWithSchedules, clockTicks) { managed, scheduled, nowMs ->
                Triple(managed, scheduled, nowMs)
            }.collect { (managed, scheduled, nowMs) ->
                val relevantPackages = managed + scheduled
                if (relevantPackages.isEmpty()) {
                    _blockedPackages.value = emptySet()
                    return@collect
                }

                val usageStats = loadUsageStats(
                    getApplication(),
                    getApplication<Application>().packageManager,
                    relevantPackages
                ).associateBy { it.packageName }

                val blocked = relevantPackages.filterTo(mutableSetOf()) { packageName ->
                    repository.criteriaForApp(packageName).first().any { criterion ->
                        val dayBit = ((Calendar.getInstance().apply { timeInMillis = nowMs }
                            .get(Calendar.DAY_OF_WEEK) - 2 + 7) % 7)
                        val dayActive = (criterion.activeDaysOfWeek shr dayBit) and 1 == 1
                        if (!dayActive) return@any false

                        val windows = repository.windowsForCriterion(criterion.id).first()
                        val timeMatches = if (windows.isEmpty()) {
                            true
                        } else {
                            windows.any { window -> isWindowActive(window, nowMs) }
                        }
                        if (!timeMatches) return@any false

                        val usage = usageStats[packageName]
                        val usageMinutes = if (criterion.useTodayMetrics) {
                            (usage?.todayMs ?: 0L) / 60_000L
                        } else {
                            (usage?.last24hMs ?: 0L) / 60_000L
                        }
                        val opens = if (criterion.useTodayMetrics) {
                            usage?.todayLaunches ?: 0
                        } else {
                            usage?.last24hLaunches ?: 0
                        }

                        when (criterion.mode) {
                            CriterionMode.CONDITIONS -> {
                                val usageConditionEnabled = criterion.limitsExceptionEnabled &&
                                    (criterion.screenTimeLimitMinutes != null || criterion.openCountLimit != null)
                                val usageConditionMet = usageConditionEnabled && (
                                    (criterion.screenTimeLimitMinutes?.let { usageMinutes > it } ?: false) ||
                                        (criterion.openCountLimit?.let { opens > it } ?: false)
                                    )
                                usageConditionMet || criterion.alwaysBlockConditionEnabled
                            }
                            CriterionMode.EXCEPTIONS -> {
                                val taskCount = repository.tasksForCriterion(criterion.id).first().size
                                val taskExceptionMet = criterion.tasksExceptionEnabled && taskCount > 0
                                !taskExceptionMet
                            }
                        }
                    }
                }
                _blockedPackages.value = blocked
            }
        }
    }

    private fun isWindowActive(window: com.example.moose.data.db.CriterionTimeWindowEntity, nowMs: Long): Boolean {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val startMinutes = window.startHour * 60 + window.startMinute
        val endMinutes = window.endHour * 60 + window.endMinute
        return if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes..endMinutes
        } else {
            currentMinutes >= startMinutes || currentMinutes <= endMinutes
        }
    }
}

