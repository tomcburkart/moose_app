package com.example.moose.data

import android.content.Context
import com.example.moose.data.db.BlockingCriterionEntity
import com.example.moose.data.db.CriterionTaskCrossRef
import com.example.moose.data.db.CriterionTimeWindowEntity
import com.example.moose.data.db.CriterionMode
import com.example.moose.data.db.CupStateDao
import com.example.moose.data.db.CupStateEntity
import com.example.moose.data.db.LogDao
import com.example.moose.data.db.LogEntryEntity
import com.example.moose.data.db.LogLevel
import com.example.moose.data.db.MooseDatabase
import com.example.moose.data.db.SharedLimitGroupEntity
import com.example.moose.data.db.SharedLimitMemberEntity
import com.example.moose.data.db.TimeWindowEntity
import com.example.moose.data.db.UnlockTask
import com.example.moose.data.db.WindowTaskCrossRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single source of truth for all Moose data.
 * Combines DataStore (managed-app preferences) and Room (block schedules, tasks).
 */
class AppRepository(context: Context) {

    private val appContext = context.applicationContext
    private val appPreferences = AppPreferences(appContext)
    private val db = MooseDatabase.getInstance(appContext)
    private val timeWindowDao = db.timeWindowDao()
    private val unlockTaskDao = db.unlockTaskDao()
    private val criterionDao = db.blockingCriterionDao()
    private val sharedLimitDao = db.sharedLimitDao()
    private val logDao: LogDao = db.logDao()
    private val cupStateDao: CupStateDao = db.cupStateDao()

    // ── Managed apps (DataStore) ──────────────────────────────────────────────

    val managedApps: Flow<Set<String>> = appPreferences.managedApps

    /**
     * True once the user has permanently acknowledged the onboarding screen.
     * Stored in DataStore so it survives app restarts.
     */
    val onboardingComplete: Flow<Boolean> = appPreferences.onboardingComplete

    suspend fun toggleManagedApp(packageName: String) =
        appPreferences.toggleManagedApp(packageName)

    suspend fun setOnboardingComplete() =
        appPreferences.setOnboardingComplete()

    /** Unconditionally removes [packageName] from the managed set (e.g. on app uninstall). */
    suspend fun removeManagedApp(packageName: String) =
        appPreferences.removeManagedApp(packageName)

    // ── Block schedules (Room) ────────────────────────────────────────────────

    fun timeWindowsForApp(packageName: String): Flow<List<TimeWindowEntity>> =
        timeWindowDao.getWindowsForApp(packageName)

    /** Emits the set of package names that have at least one blocking criterion configured. */
    val appsWithSchedules: Flow<Set<String>> =
        criterionDao.getAppsWithCriteria().map { it.toSet() }

    // ── New blocking criteria model (OR of criteria, AND of subcriteria) ─────

    fun criteriaForApp(packageName: String): Flow<List<BlockingCriterionEntity>> =
        criterionDao.getCriteriaForApp(packageName)

    fun windowsForCriterion(criterionId: Int): Flow<List<CriterionTimeWindowEntity>> =
        criterionDao.getWindowsForCriterion(criterionId)

    fun tasksForCriterion(criterionId: Int): Flow<List<UnlockTask>> =
        criterionDao.getTasksForCriterion(criterionId)

    fun unassignedTasksForCriterion(criterionId: Int): Flow<List<UnlockTask>> =
        criterionDao.getUnassignedTasksForCriterion(criterionId)

    suspend fun addCriterion(
        packageName: String,
        mode: CriterionMode = CriterionMode.EXCEPTIONS
    ): Int {
        return criterionDao.insertCriterion(
            BlockingCriterionEntity(packageName = packageName, mode = mode)
        ).toInt()
    }

    suspend fun updateCriterion(criterion: BlockingCriterionEntity) =
        criterionDao.updateCriterion(criterion)

    suspend fun deleteCriterion(criterionId: Int) {
        criterionDao.removeAllTasksFromCriterion(criterionId)
        criterionDao.deleteCriterionById(criterionId)
    }

    suspend fun addCriterionWindow(
        criterionId: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ): Int {
        return criterionDao.insertCriterionWindow(
            CriterionTimeWindowEntity(
                criterionId = criterionId,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute
            )
        ).toInt()
    }

    suspend fun updateCriterionWindow(window: CriterionTimeWindowEntity) =
        criterionDao.updateCriterionWindow(window)

    suspend fun deleteCriterionWindow(windowId: Int) =
        criterionDao.deleteCriterionWindowById(windowId)

    suspend fun assignTaskToCriterion(criterionId: Int, taskId: Int) =
        criterionDao.assignTaskToCriterion(CriterionTaskCrossRef(criterionId, taskId))

    suspend fun removeTaskFromCriterion(criterionId: Int, taskId: Int) =
        criterionDao.removeTaskFromCriterion(criterionId, taskId)

    suspend fun removeAllTasksFromCriterion(criterionId: Int) =
        criterionDao.removeAllTasksFromCriterion(criterionId)

    /** Inserts a new window and returns its auto-generated id. */
    suspend fun addTimeWindow(
        packageName: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ): Int {
        return timeWindowDao.insert(
            TimeWindowEntity(
                packageName = packageName,
                startHour = startHour,
                startMinute = startMinute,
                endHour = endHour,
                endMinute = endMinute
            )
        ).toInt()
    }

    suspend fun updateTimeWindow(timeWindow: TimeWindowEntity) =
        timeWindowDao.update(timeWindow)

    /** Deletes a window and all its task assignments. */
    suspend fun deleteTimeWindow(id: Int) {
        unlockTaskDao.removeAllTasksFromWindow(id)
        timeWindowDao.deleteById(id)
    }

    suspend fun deleteTimeWindowsForApp(packageName: String) =
        timeWindowDao.deleteForApp(packageName)

    // ── Unlock tasks (Room) ───────────────────────────────────────────────────

    val allTasks: Flow<List<UnlockTask>> = unlockTaskDao.getAllTasks()

    fun tasksForWindow(windowId: Int): Flow<List<UnlockTask>> =
        unlockTaskDao.getTasksForWindow(windowId)

    fun unassignedTasksForWindow(windowId: Int): Flow<List<UnlockTask>> =
        unlockTaskDao.getUnassignedTasksForWindow(windowId)

    suspend fun addTask(task: UnlockTask) = unlockTaskDao.insertTask(task)

    /** Deletes a task and removes it from every window it was assigned to. */
    suspend fun deleteTask(id: Int) {
        unlockTaskDao.removeTaskFromAllWindows(id)
        criterionDao.removeTaskFromAllCriteria(id)
        unlockTaskDao.deleteTask(id)
    }

    suspend fun assignTaskToWindow(windowId: Int, taskId: Int) =
        unlockTaskDao.assignTaskToWindow(WindowTaskCrossRef(windowId, taskId))

    suspend fun removeTaskFromWindow(windowId: Int, taskId: Int) =
        unlockTaskDao.removeTaskFromWindow(windowId, taskId)

    // ── Shared limit groups (Room) ────────────────────────────────────────────

    val allSharedLimitGroups: Flow<List<SharedLimitGroupEntity>> =
        sharedLimitDao.getAllGroups()

    fun sharedLimitGroupById(groupId: Int): Flow<SharedLimitGroupEntity?> =
        sharedLimitDao.getGroupById(groupId)

    fun membersForGroup(groupId: Int): Flow<List<SharedLimitMemberEntity>> =
        sharedLimitDao.getMembersForGroup(groupId)

    suspend fun addSharedLimitGroup(name: String, limitMinutes: Int): Int =
        sharedLimitDao.insertGroup(SharedLimitGroupEntity(name = name, limitMinutes = limitMinutes)).toInt()

    suspend fun updateSharedLimitGroup(group: SharedLimitGroupEntity) =
        sharedLimitDao.updateGroup(group)

    suspend fun deleteSharedLimitGroup(groupId: Int) =
        sharedLimitDao.deleteGroupById(groupId)

    suspend fun addMemberToGroup(groupId: Int, packageName: String) =
        sharedLimitDao.addMember(SharedLimitMemberEntity(groupId, packageName))

    suspend fun removeMemberFromGroup(groupId: Int, packageName: String) =
        sharedLimitDao.removeMember(groupId, packageName)

    /** Returns all package names belonging to the given group (empty if no group). */
    suspend fun memberPackagesForGroup(groupId: Int): List<String> =
        sharedLimitDao.getMemberPackages(groupId)

    // ── Developer log (Room) ──────────────────────────────────────────────────

    fun getRecentLogs(limit: Int = 500) = logDao.getRecent(limit)

    suspend fun log(tag: String, message: String, level: LogLevel = LogLevel.INFO) {
        logDao.insert(LogEntryEntity(timestampMs = System.currentTimeMillis(), level = level, tag = tag, message = message))
    }

    suspend fun pruneLogs() {
        val cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        logDao.deleteOlderThan(cutoff)
    }

    suspend fun clearLogs() = logDao.clearAll()

    // ── CUP state (Room) ──────────────────────────────────────────────────────

    fun getCupStateFlow(packageName: String) = cupStateDao.getStateFlow(packageName)

    suspend fun upsertCupState(packageName: String, graceExpiryMs: Long, lockedUntilMs: Long) {
        cupStateDao.upsert(CupStateEntity(packageName, graceExpiryMs, lockedUntilMs))
    }

    suspend fun clearCupState(packageName: String) = cupStateDao.delete(packageName)
}
