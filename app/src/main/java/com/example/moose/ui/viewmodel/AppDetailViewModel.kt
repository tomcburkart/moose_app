package com.example.moose.ui.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppRepository
import com.example.moose.data.db.BlockingCriterionEntity
import com.example.moose.data.db.CriterionMode
import com.example.moose.data.db.CriterionTimeWindowEntity
import com.example.moose.data.db.CupStateEntity
import com.example.moose.data.db.SharedLimitGroupEntity
import com.example.moose.data.db.UnlockTask
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class BadgeState {
    BLOCKED,
    NOT_BLOCKED,
    EXCEPTION
}

enum class ScheduleState {
    ACTIVE,
    INACTIVE
}

data class CriterionEvaluation(
    val criterion: BadgeState,
    val time: ScheduleState,
    val limits: BadgeState?,
    val tasks: BadgeState?,
    val blocksNow: Boolean
)

/** Carries every intermediate value used in evaluateCriterion so the debug panel can display it. */
data class CriterionDebugInfo(
    // schedule
    val dayBit: Int,
    val dayActive: Boolean,
    val windowCount: Int,
    val windowsActive: Boolean,
    val timeActive: Boolean,
    // usage
    val useTodayMetrics: Boolean,
    val usageMinutes: Long,
    val launches: Int,
    val screenLimitMinutes: Int?,
    val openLimitCount: Int?,
    val usageConditionEnabled: Boolean,
    val usageConditionMet: Boolean,
    val alwaysBlockEnabled: Boolean,
    val alwaysBlockMet: Boolean,
    // CUP
    val cupEnabled: Boolean,
    val cupLockActive: Boolean,
    val cupConditionMet: Boolean,
    // tasks
    val tasksEnabled: Boolean,
    val taskCount: Int,
    val taskExceptionMet: Boolean,
    // result
    val mode: CriterionMode,
    val blocksNow: Boolean
)

data class BlockingCriterionUi(
    val criterion: BlockingCriterionEntity,
    val windows: List<CriterionTimeWindowEntity>,
    val tasks: List<UnlockTask>,
    val evaluation: CriterionEvaluation,
    val debugInfo: CriterionDebugInfo
)

private data class CriterionDetails(
    val criterion: BlockingCriterionEntity,
    val windows: List<CriterionTimeWindowEntity>,
    val tasks: List<UnlockTask>
)

class AppDetailViewModel(
    application: Application,
    val packageName: String
) : AndroidViewModel(application) {

    private val repository = AppRepository(application)
    private val pm: PackageManager = application.packageManager

    val appLabel: String = try {
        pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            .let { pm.getApplicationLabel(it).toString() }
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }

    private val _hasUsagePermission = MutableStateFlow(hasUsageStatsPermission(application))
    val hasUsagePermission: StateFlow<Boolean> = _hasUsagePermission

    private val _usageStat = MutableStateFlow<AppUsageStat?>(null)
    val usageStat: StateFlow<AppUsageStat?> = _usageStat

    private val criteria = repository.criteriaForApp(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val clockTicks = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000)
        }
    }

    // Fine-grained 1-second tick used only for CUP countdowns.
    private val secondTicks = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }

    /**
     * Emits the current CUP state as a pair of (graceRemainingMs, lockRemainingMs).
     * Both are 0 when idle.
     */
    /** Raw CUP DB state for the debug panel. */
    val rawCupState: StateFlow<CupStateEntity?> = repository.getCupStateFlow(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val cupCountdown: StateFlow<Pair<Long, Long>> =
        combine(repository.getCupStateFlow(packageName), secondTicks) { state, now ->
            val graceLeft = if (state != null) (state.graceExpiryMs - now).coerceAtLeast(0L) else 0L
            val lockLeft  = if (state != null) (state.lockedUntilMs  - now).coerceAtLeast(0L) else 0L
            Pair(graceLeft, lockLeft)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Pair(0L, 0L))

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val criterionDetailsFlow = criteria.flatMapLatest { rows ->
        if (rows.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(rows.map { criterion ->
                combine(
                    repository.windowsForCriterion(criterion.id),
                    repository.tasksForCriterion(criterion.id)
                ) { windows, tasks ->
                    CriterionDetails(criterion = criterion, windows = windows, tasks = tasks)
                }
            }) { it.toList() }
        }
    }

    val criteriaUi: StateFlow<List<BlockingCriterionUi>> = combine(
        criterionDetailsFlow,
        clockTicks,
        usageStat,
        cupCountdown
    ) { details, nowMs, usage, cup ->
        val cupLockActive = cup.second > 0L
        details.map { item ->
            val evaluation = evaluateCriterion(
                item.criterion,
                item.windows,
                item.tasks,
                usage,
                nowMs,
                cupLockActive
            )
            val debug = buildDebugInfo(item.criterion, item.windows, item.tasks, usage, nowMs, cupLockActive, evaluation.blocksNow)
            BlockingCriterionUi(
                criterion = item.criterion,
                windows = item.windows,
                tasks = item.tasks,
                evaluation = evaluation,
                debugInfo = debug
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isCurrentlyBlocked: StateFlow<Boolean> = combine(
        repository.managedApps,
        criteriaUi
    ) { managedApps, criteriaRows ->
        // Empty criteria = always blocked (default-deny model).
        packageName in managedApps && (criteriaRows.isEmpty() || criteriaRows.any { it.evaluation.blocksNow })
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        // Refresh usage stats immediately and then every 30 s so the UI stays
        // up-to-date without the user having to manually pull-to-refresh.
        viewModelScope.launch {
            clockTicks.collect { refreshUsageStats() }
        }
    }

    fun refreshUsageStats() {
        val application = getApplication<Application>()
        _hasUsagePermission.value = hasUsageStatsPermission(application)
        if (!_hasUsagePermission.value) {
            _usageStat.value = null
            return
        }

        viewModelScope.launch {
            _usageStat.value = loadUsageStats(application, pm, setOf(packageName)).firstOrNull()
        }
    }

    fun unassignedTasksFlow(criterionId: Int): Flow<List<UnlockTask>> =
        repository.unassignedTasksForCriterion(criterionId)

    fun addCriterion(mode: CriterionMode) {
        viewModelScope.launch {
            repository.addCriterion(packageName, mode)
        }
    }

    fun deleteCriterion(criterionId: Int) {
        viewModelScope.launch {
            repository.deleteCriterion(criterionId)
        }
    }

    fun setUseTodayMetrics(criterionId: Int, useToday: Boolean) {
        updateCriterion(criterionId) { it.copy(useTodayMetrics = useToday) }
    }

    fun enableUsageCondition(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(limitsExceptionEnabled = true) }
    }

    fun enableAlwaysBlockCondition(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(alwaysBlockConditionEnabled = true) }
    }

    fun enableTasksException(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(tasksExceptionEnabled = true) }
    }

    fun disableUsageCondition(criterionId: Int) {
        updateCriterion(criterionId) {
            it.copy(
                limitsExceptionEnabled = false,
                screenTimeLimitMinutes = null,
                openCountLimit = null
            )
        }
    }

    fun disableAlwaysBlockCondition(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(alwaysBlockConditionEnabled = false) }
    }

    fun disableTasksException(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(tasksExceptionEnabled = false) }
        viewModelScope.launch {
            repository.removeAllTasksFromCriterion(criterionId)
        }
    }

    fun setScreenTimeLimitMinutes(criterionId: Int, limit: Int?) {
        updateCriterion(criterionId) { it.copy(screenTimeLimitMinutes = limit?.coerceAtLeast(1)) }
    }

    fun setOpenCountLimit(criterionId: Int, limit: Int?) {
        updateCriterion(criterionId) { it.copy(openCountLimit = limit?.coerceAtLeast(1)) }
    }

    // ── Compulsive Use Prevention ─────────────────────────────────────────────

    fun enableCompulsiveUsePrevention(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(compulsiveUsePreventionEnabled = true) }
    }

    fun disableCompulsiveUsePrevention(criterionId: Int) {
        updateCriterion(criterionId) { it.copy(compulsiveUsePreventionEnabled = false) }
    }

    fun setCupGracePeriodMinutes(criterionId: Int, minutes: Int) {
        updateCriterion(criterionId) { it.copy(cupGracePeriodMinutes = minutes.coerceAtLeast(1)) }
    }

    fun setCupLockDurationMinutes(criterionId: Int, minutes: Int) {
        updateCriterion(criterionId) { it.copy(cupLockDurationMinutes = minutes.coerceAtLeast(1)) }
    }

    // ── Active days of the week ───────────────────────────────────────────────

    fun setActiveDaysOfWeek(criterionId: Int, mask: Int) {
        updateCriterion(criterionId) { it.copy(activeDaysOfWeek = mask) }
    }

    // ── Shared time limit ─────────────────────────────────────────────────────

    fun setSharedLimitGroup(criterionId: Int, groupId: Int?) {
        updateCriterion(criterionId) { it.copy(sharedLimitGroupId = groupId) }
    }

    val allSharedLimitGroups = repository.allSharedLimitGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun createSharedLimitGroup(name: String, limitMinutes: Int, onCreated: (Int) -> Unit) {
        viewModelScope.launch {
            val id = repository.addSharedLimitGroup(name, limitMinutes)
            onCreated(id)
        }
    }

    fun addAppToSharedGroup(groupId: Int, pkg: String) {
        viewModelScope.launch { repository.addMemberToGroup(groupId, pkg) }
    }

    fun removeAppFromSharedGroup(groupId: Int, pkg: String) {
        viewModelScope.launch { repository.removeMemberFromGroup(groupId, pkg) }
    }

    fun membersForGroup(groupId: Int) = repository.membersForGroup(groupId)

    fun addWindow(criterionId: Int, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            repository.addCriterionWindow(criterionId, startHour, startMinute, endHour, endMinute)
        }
    }

    fun deleteWindow(windowId: Int) {
        viewModelScope.launch {
            repository.deleteCriterionWindow(windowId)
        }
    }

    fun assignTask(criterionId: Int, taskId: Int) {
        viewModelScope.launch {
            repository.assignTaskToCriterion(criterionId, taskId)
        }
    }

    fun removeTask(criterionId: Int, taskId: Int) {
        viewModelScope.launch {
            repository.removeTaskFromCriterion(criterionId, taskId)
        }
    }

    private fun updateCriterion(criterionId: Int, transform: (BlockingCriterionEntity) -> BlockingCriterionEntity) {
        val current = criteria.value.firstOrNull { it.id == criterionId } ?: return
        viewModelScope.launch {
            repository.updateCriterion(transform(current))
        }
    }

    /** Builds a [CriterionDebugInfo] with all intermediate values visible in the debug panel. */
    private fun buildDebugInfo(
        criterion: BlockingCriterionEntity,
        windows: List<CriterionTimeWindowEntity>,
        tasks: List<UnlockTask>,
        usage: AppUsageStat?,
        nowMs: Long,
        cupLockActive: Boolean,
        blocksNow: Boolean
    ): CriterionDebugInfo {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calDay = now.get(Calendar.DAY_OF_WEEK)
        val dayBit = (calDay - 2 + 7) % 7
        val dayActive = (criterion.activeDaysOfWeek shr dayBit) and 1 == 1
        val windowsActive = if (windows.isEmpty()) true else windows.any { isWindowActive(it, nowMs) }
        val timeActive = dayActive && windowsActive

        val usageMinutes = if (criterion.useTodayMetrics) (usage?.todayMs ?: 0L) / 60_000L
                           else (usage?.last24hMs ?: 0L) / 60_000L
        val launches = if (criterion.useTodayMetrics) usage?.todayLaunches ?: 0
                       else usage?.last24hLaunches ?: 0

        val usageConditionEnabled = criterion.limitsExceptionEnabled &&
            (criterion.screenTimeLimitMinutes != null || criterion.openCountLimit != null)
        val usageConditionMet = usageConditionEnabled && (
            (criterion.screenTimeLimitMinutes?.let { usageMinutes > it } ?: false) ||
            (criterion.openCountLimit?.let { launches > it } ?: false)
        )
        val alwaysBlockConditionMet = criterion.alwaysBlockConditionEnabled
        val cupConditionMet = criterion.compulsiveUsePreventionEnabled && cupLockActive
        val taskExceptionMet = criterion.tasksExceptionEnabled && tasks.isNotEmpty()

        return CriterionDebugInfo(
            dayBit = dayBit,
            dayActive = dayActive,
            windowCount = windows.size,
            windowsActive = windowsActive,
            timeActive = timeActive,
            useTodayMetrics = criterion.useTodayMetrics,
            usageMinutes = usageMinutes,
            launches = launches,
            screenLimitMinutes = criterion.screenTimeLimitMinutes,
            openLimitCount = criterion.openCountLimit,
            usageConditionEnabled = usageConditionEnabled,
            usageConditionMet = usageConditionMet,
            alwaysBlockEnabled = criterion.alwaysBlockConditionEnabled,
            alwaysBlockMet = alwaysBlockConditionMet,
            cupEnabled = criterion.compulsiveUsePreventionEnabled,
            cupLockActive = cupLockActive,
            cupConditionMet = cupConditionMet,
            tasksEnabled = criterion.tasksExceptionEnabled,
            taskCount = tasks.size,
            taskExceptionMet = taskExceptionMet,
            mode = criterion.mode,
            blocksNow = blocksNow
        )
    }

    private fun evaluateCriterion(
        criterion: BlockingCriterionEntity,
        windows: List<CriterionTimeWindowEntity>,
        tasks: List<UnlockTask>,
        usage: AppUsageStat?,
        nowMs: Long,
        cupLockActive: Boolean
    ): CriterionEvaluation {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        // Convert Calendar.DAY_OF_WEEK (Sun=1…Sat=7) to our bitmask index (Mon=0…Sun=6)
        val calDay = now.get(Calendar.DAY_OF_WEEK)
        val dayBit = (calDay - 2 + 7) % 7  // Mon→0, Tue→1, …, Sun→6
        val dayActive = (criterion.activeDaysOfWeek shr dayBit) and 1 == 1

        val timeActive = dayActive && (if (windows.isEmpty()) true else windows.any { isWindowActive(it, nowMs) })
        val timeState = if (timeActive) ScheduleState.ACTIVE else ScheduleState.INACTIVE

        val usageMinutes = if (criterion.useTodayMetrics) {
            (usage?.todayMs ?: 0L) / 60_000L
        } else {
            (usage?.last24hMs ?: 0L) / 60_000L
        }
        val launches = if (criterion.useTodayMetrics) {
            usage?.todayLaunches ?: 0
        } else {
            usage?.last24hLaunches ?: 0
        }

        val usageConditionEnabled = criterion.limitsExceptionEnabled &&
            (criterion.screenTimeLimitMinutes != null || criterion.openCountLimit != null)
        val usageConditionMet = usageConditionEnabled && (
            (criterion.screenTimeLimitMinutes?.let { usageMinutes > it } ?: false) ||
            (criterion.openCountLimit?.let { launches > it } ?: false)
        )
        val alwaysBlockConditionMet = criterion.alwaysBlockConditionEnabled
        val cupConditionMet = criterion.compulsiveUsePreventionEnabled && cupLockActive
        val taskExceptionMet = criterion.tasksExceptionEnabled && tasks.isNotEmpty()

        val limitsState = when {
            criterion.mode != CriterionMode.CONDITIONS -> null
            !criterion.limitsExceptionEnabled -> null
            !timeActive -> BadgeState.NOT_BLOCKED
            usageConditionMet -> BadgeState.BLOCKED
            else -> BadgeState.NOT_BLOCKED
        }

        val taskState = when {
            criterion.mode != CriterionMode.EXCEPTIONS -> null
            !criterion.tasksExceptionEnabled -> null
            !timeActive -> BadgeState.NOT_BLOCKED
            taskExceptionMet -> BadgeState.EXCEPTION
            else -> BadgeState.BLOCKED
        }

        val blocksNow = when (criterion.mode) {
            CriterionMode.CONDITIONS -> timeActive && (usageConditionMet || alwaysBlockConditionMet || cupConditionMet)
            CriterionMode.EXCEPTIONS -> timeActive && !taskExceptionMet
        }

        val criterionState = when {
            !timeActive -> BadgeState.NOT_BLOCKED
            criterion.mode == CriterionMode.CONDITIONS && blocksNow -> BadgeState.BLOCKED
            criterion.mode == CriterionMode.CONDITIONS && !blocksNow -> BadgeState.NOT_BLOCKED
            taskExceptionMet -> BadgeState.EXCEPTION
            else -> BadgeState.BLOCKED
        }

        return CriterionEvaluation(
            criterion = criterionState,
            time = timeState,
            limits = limitsState,
            tasks = taskState,
            blocksNow = blocksNow
        )
    }

    private fun isWindowActive(window: CriterionTimeWindowEntity, nowMs: Long): Boolean {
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

    companion object {
        fun factory(app: Application, packageName: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppDetailViewModel(app, packageName) as T
            }
    }
}
