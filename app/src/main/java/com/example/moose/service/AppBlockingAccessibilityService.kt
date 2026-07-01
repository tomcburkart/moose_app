package com.example.moose.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import com.example.moose.data.AppRepository
import com.example.moose.data.db.BlockingCriterionEntity
import com.example.moose.data.db.CriterionMode
import com.example.moose.data.db.CriterionTimeWindowEntity
import com.example.moose.ui.activity.TaskCheckActivity
import com.example.moose.ui.viewmodel.AppUsageStat
import com.example.moose.ui.viewmodel.loadUsageStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class AppBlockingAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: AppRepository
    private val app by lazy { applicationContext as android.app.Application }

    /** Cached set of managed package names, updated by a background collector. */
    @Volatile
    private var managedApps: Set<String> = emptySet()

    // ── Shared group membership cache ─────────────────────────────────────────
    // Maps groupId → Set<packageName>. Refreshed whenever allSharedLimitGroups changes.
    @Volatile
    private var sharedGroupMembers: Map<Int, Set<String>> = emptyMap()

    // ── Compulsive Use Prevention (CUP) state ─────────────────────────────────
    // Maps packageName → time (ms since epoch) at which the grace period expires.
    // 0 / absent means no grace period is active for that app.
    private val cupGraceExpiry = ConcurrentHashMap<String, Long>()
    // Maps packageName → time (ms since epoch) until which the app is CUP-locked.
    private val cupLockedUntil = ConcurrentHashMap<String, Long>()
    // The package currently in the foreground (so we know which one "left").
    @Volatile
    private var lastForegroundPackage: String? = null

    companion object {
        // ConcurrentHashMap so grantTemporaryAccess (main thread) and
        // isTemporarilyAllowed (service main thread) are always thread-safe.
        private val temporaryAllowances = ConcurrentHashMap<String, Long>()

        /** Grant a temporary pass so the service doesn't re-block for [durationMs] ms. */
        fun grantTemporaryAccess(packageName: String, durationMs: Long = 30_000L) {
            temporaryAllowances[packageName] = System.currentTimeMillis() + durationMs
        }

        private fun isTemporarilyAllowed(packageName: String): Boolean {
            val allowedUntil = temporaryAllowances[packageName] ?: return false
            if (System.currentTimeMillis() >= allowedUntil) {
                temporaryAllowances.remove(packageName)
                return false
            }
            return true
        }
    }

    override fun onServiceConnected() {
        repository = AppRepository(applicationContext)
        // Keep the managed-apps cache fresh in the background.
        serviceScope.launch {
            repository.managedApps.collect { managedApps = it }
        }
        // Pre-load and keep the shared-group membership cache up to date.
        serviceScope.launch {
            repository.allSharedLimitGroups.collect { groups ->
                val newCache = mutableMapOf<Int, Set<String>>()
                for (group in groups) {
                    newCache[group.id] = repository.memberPackagesForGroup(group.id).toSet()
                }
                sharedGroupMembers = newCache
            }
        }
        // Start the companion foreground service so the process survives "clear all apps".
        val fgIntent = Intent(this, BlockingForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(fgIntent)
        } else {
            startService(fgIntent)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return

        val now = System.currentTimeMillis()

        // ── CUP: start grace timer for the app that just left ─────────────────
        // This must run BEFORE any early-return so the grace fires even when the
        // user navigates back to the Moose app itself.
        val previous = lastForegroundPackage
        if (previous != null && previous != packageName && managedApps.contains(previous)) {
            serviceScope.launch {
                val criteria = repository.criteriaForApp(previous).first()
                val cupCriteria = criteria.filter {
                    it.mode == CriterionMode.CONDITIONS && it.compulsiveUsePreventionEnabled
                }
                if (cupCriteria.isNotEmpty()) {
                    val graceMins = criteria
                        .filter { it.mode == CriterionMode.CONDITIONS && it.compulsiveUsePreventionEnabled }
                        .maxOf { it.cupGracePeriodMinutes }
                    val expiry = now + graceMins * 60_000L
                    cupGraceExpiry[previous] = expiry
                    repository.upsertCupState(previous, graceExpiryMs = expiry, lockedUntilMs = cupLockedUntil[previous] ?: 0L)
                    repository.log("CUP", "Grace started for $previous, expires in ${graceMins}m")
                }
            }
        }
        lastForegroundPackage = packageName

        // Never block our own UI or temporarily allowed apps.
        if (packageName == applicationContext.packageName) return
        if (!managedApps.contains(packageName)) return
        if (isTemporarilyAllowed(packageName)) return

        serviceScope.launch {
            val criteria = repository.criteriaForApp(packageName).first()
            if (criteria.isEmpty()) {
                // No criteria configured → always block (default-deny for managed apps).
                repository.log("Block", "$packageName blocked — no criteria (default deny)")
                performGlobalAction(GLOBAL_ACTION_HOME)
                return@launch
            }

            // ── CUP check (before loading heavy usage stats) ─────────────────
            val cupCriteria = criteria.filter {
                it.mode == CriterionMode.CONDITIONS && it.compulsiveUsePreventionEnabled
            }
            var cupLockActive = false
            if (cupCriteria.isNotEmpty()) {
                val cupLock = cupLockedUntil[packageName] ?: 0L
                if (now < cupLock) {
                    cupLockActive = true
                    repository.log("CUP", "$packageName has active CUP lock for ${(cupLock - now)/1000}s more")
                }

                val graceExpiry = cupGraceExpiry[packageName] ?: 0L
                if (graceExpiry > 0L && now > graceExpiry) {
                    // Grace period just expired on this open -> lock the app
                    val lockMins = cupCriteria.maxOf { it.cupLockDurationMinutes }
                    val lockUntil = now + lockMins * 60_000L
                    cupLockedUntil[packageName] = lockUntil
                    cupGraceExpiry.remove(packageName)
                    repository.upsertCupState(packageName, graceExpiryMs = 0L, lockedUntilMs = lockUntil)
                    repository.log("CUP", "$packageName CUP-locked for ${lockMins}m after grace expired")
                    cupLockActive = true
                }
                // Within grace period: reset the grace timer (counts from this re-open)
                if (graceExpiry > 0L && now <= graceExpiry) {
                    cupGraceExpiry.remove(packageName)
                    repository.upsertCupState(packageName, graceExpiryMs = 0L, lockedUntilMs = 0L)
                    repository.log("CUP", "$packageName re-opened within grace — grace reset")
                }
            }

            // ── Usage-stats-based blocking ────────────────────────────────────
            val usage = loadUsageStats(app, app.packageManager, setOf(packageName)).firstOrNull()

            val reasons = mutableListOf<String>()

            // Pre-load shared group usage for any criterion that has a shared limit.
            // Use the in-memory cache to avoid DB queries on every foreground event.
            val sharedGroupUsageCache = mutableMapOf<Int, Long>()
            for (c in criteria) {
                val groupId = c.sharedLimitGroupId ?: continue
                if (groupId in sharedGroupUsageCache) continue
                val memberPackages = sharedGroupMembers[groupId] ?: emptySet()
                if (memberPackages.isNotEmpty()) {
                    val memberStats = loadUsageStats(app, app.packageManager, memberPackages)
                    sharedGroupUsageCache[groupId] = if (c.useTodayMetrics) {
                        memberStats.sumOf { it.todayMs }
                    } else {
                        memberStats.sumOf { it.last24hMs }
                    }
                }
            }

            repository.log("Block", "Checking $packageName — ${criteria.size} criteria, " +
                "todayMs=${usage?.todayMs ?: 0}, todayLaunches=${usage?.todayLaunches ?: 0}")

            val matching = criteria.filter { criterion ->
                val windows = repository.windowsForCriterion(criterion.id).first()
                val tasks = repository.tasksForCriterion(criterion.id).first()
                val match = criterionMatches(
                    criterion = criterion,
                    windows = windows,
                    taskCount = tasks.size,
                    usage = usage,
                    sharedGroupUsageCache = sharedGroupUsageCache,
                    cupLockActive = cupLockActive,
                    reasons = reasons
                )
                match
            }
            if (matching.isEmpty()) {
                repository.log("Block", "$packageName — not blocked")
                return@launch
            }
            repository.log("Block", "$packageName BLOCKED — reasons: ${reasons.joinToString("; ")}",
                com.example.moose.data.db.LogLevel.WARN)

            val activeCriterion = matching.firstOrNull { criterion ->
                repository.tasksForCriterion(criterion.id).first().isNotEmpty()
            } ?: matching.first()

            val tasks = repository.tasksForCriterion(activeCriterion.id).first()
            if (tasks.isNotEmpty()) {
                // Tasks assigned to this criterion: show the task-check screen.
                val intent = Intent(
                    this@AppBlockingAccessibilityService,
                    TaskCheckActivity::class.java
                ).apply {
                    putExtra(TaskCheckActivity.EXTRA_PACKAGE_NAME, packageName)
                    putExtra(TaskCheckActivity.EXTRA_CRITERION_ID, activeCriterion.id)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(intent)
            } else {
                // No tasks for this criterion: block unconditionally.
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
    }

    private fun criterionMatches(
        criterion: BlockingCriterionEntity,
        windows: List<CriterionTimeWindowEntity>,
        taskCount: Int,
        usage: AppUsageStat?,
        sharedGroupUsageCache: Map<Int, Long>,
        cupLockActive: Boolean,
        reasons: MutableList<String>
    ): Boolean {
        // Check day of week first (cheapest check)
        val calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val dayBit = (calDay - 2 + 7) % 7  // Mon→0, Tue→1, …, Sun→6
        val dayActive = (criterion.activeDaysOfWeek shr dayBit) and 1 == 1
        if (!dayActive) {
            reasons.add("day-of-week not active")
            return false
        }

        val timeMatches = if (windows.isEmpty()) true else windows.any { isWindowActive(it) }
        if (!timeMatches) {
            reasons.add("outside time window")
            return false
        }

        // Determine the effective screen-time to compare against the limit.
        // If a shared limit group is configured, use the combined usage of all member apps.
        val effectiveUsageMs: Long = if (criterion.sharedLimitGroupId != null) {
            sharedGroupUsageCache[criterion.sharedLimitGroupId] ?: 0L
        } else if (criterion.useTodayMetrics) {
            usage?.todayMs ?: 0L
        } else {
            usage?.last24hMs ?: 0L
        }

        val usageMinutes = effectiveUsageMs / 60_000L
        val opens = if (criterion.useTodayMetrics) {
            usage?.todayLaunches ?: 0
        } else {
            usage?.last24hLaunches ?: 0
        }

        return when (criterion.mode) {
            CriterionMode.EXCEPTIONS -> {
                val taskExceptionMet = criterion.tasksExceptionEnabled && taskCount > 0
                if (!taskExceptionMet) reasons.add("no task exception met")
                !taskExceptionMet
            }
            CriterionMode.CONDITIONS -> {
                val usageConditionEnabled = criterion.limitsExceptionEnabled &&
                    (criterion.screenTimeLimitMinutes != null || criterion.openCountLimit != null)
                val usageConditionMet = usageConditionEnabled && (
                    (criterion.screenTimeLimitMinutes?.let { usageMinutes > it } ?: false) ||
                        (criterion.openCountLimit?.let { opens > it } ?: false)
                    )
                val alwaysBlockConditionMet = criterion.alwaysBlockConditionEnabled
                val cupConditionMet = criterion.compulsiveUsePreventionEnabled && cupLockActive

                if (usageConditionMet) reasons.add("usage condition met")
                if (alwaysBlockConditionMet) reasons.add("always-block condition met")
                if (cupConditionMet) reasons.add("cup lock active")

                usageConditionMet || alwaysBlockConditionMet || cupConditionMet
            }
        }
    }

    /** Returns true if [window] is active at the current time. */
    private fun isWindowActive(window: CriterionTimeWindowEntity): Boolean {
        val now = Calendar.getInstance()
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val startMinutes = window.startHour * 60 + window.startMinute
        val endMinutes = window.endHour * 60 + window.endMinute
        return if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes..endMinutes
        } else {
            // Window spans midnight (e.g. 22:00 → 07:00).
            currentMinutes >= startMinutes || currentMinutes <= endMinutes
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        stopService(Intent(this, BlockingForegroundService::class.java))
    }
}
