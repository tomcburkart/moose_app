package com.example.moose.ui.viewmodel

import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AppUsageStat(
    val packageName: String,
    val label: String,
    val lastOpenedMs: Long?,
    // Primary time (Method B -- event stream):
    val last24hMs: Long,
    val todayMs: Long,
    val avg7dMs: Long,
    // Open counts (Method A -- aggregate):
    val last24hLaunches: Int,
    val todayLaunches: Int,
    val avg7dLaunches: Float,
    // Comparison extras:
    val last24hMsAggregate: Long,
    val todayMsAggregate: Long,
    val todayMsIntervalDaily: Long
)

fun hasUsageStatsPermission(application: Application): Boolean {
    val appOps = application
        .getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        application.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

suspend fun loadUsageStats(
    application: Application,
    packageManager: PackageManager,
    packages: Set<String>
): List<AppUsageStat> = withContext(Dispatchers.IO) {
    if (packages.isEmpty()) return@withContext emptyList()

    val usageStatsManager =
        application.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    val now = System.currentTimeMillis()

    val todayMidnight = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val thirtyDaysAgoMidnight = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -30)
    }.timeInMillis

    val last24hStart = now - 24L * 60 * 60 * 1000

    // ── Method A ──────────────────────────────────────────────────────────────
    val statsToday = usageStatsManager.queryAndAggregateUsageStats(todayMidnight, now)
    val statsLast24h = usageStatsManager.queryAndAggregateUsageStats(last24hStart, now)
    val sevenDaysAgoMidnight = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -7)
    }.timeInMillis
    val stats7d = usageStatsManager.queryAndAggregateUsageStats(sevenDaysAgoMidnight, todayMidnight)
    val stats7dIncludingToday = usageStatsManager.queryAndAggregateUsageStats(sevenDaysAgoMidnight, now)
    val stats30d = usageStatsManager.queryAndAggregateUsageStats(thirtyDaysAgoMidnight, todayMidnight)
    val stats30dIncludingToday = usageStatsManager.queryAndAggregateUsageStats(thirtyDaysAgoMidnight, now)

    // ── Method B – event stream ───────────────────────────────────────────────
    // Returns (foreground ms, open counts) per package.
    val (eventsToday, openCountsToday) = computeForegroundTimeFromEvents(usageStatsManager, todayMidnight, now, packages)
    val (eventsLast24h, openCountsLast24h) = computeForegroundTimeFromEvents(usageStatsManager, last24hStart, now, packages)
    val (events7d, openCounts7d) = computeForegroundTimeFromEvents(usageStatsManager, sevenDaysAgoMidnight, now, packages)
    val lastOpenedFromEvents = readLastForegroundEventTime(usageStatsManager, sevenDaysAgoMidnight, now, packages)

    // ── Method C – daily interval bucket ─────────────────────────────────────
    val dailyStats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, todayMidnight, now)
        .groupBy { it.packageName }

    packages.map { pkg ->
        val label = try {
            packageManager.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                .let { packageManager.getApplicationLabel(it).toString() }
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }

        // Open counts: prefer real-time event stream; fall back to aggregate if zero.
        val last24hLaunches = openCountsLast24h[pkg] ?: readAppLaunchCount(statsLast24h[pkg])
        val todayLaunches   = openCountsToday[pkg]   ?: readAppLaunchCount(statsToday[pkg])
        val avg7dLaunches   = (openCounts7d[pkg] ?: readAppLaunchCount(stats7d[pkg])) / 7f

        // Method C: sum all daily buckets that overlap today (usually just one)
        val todayMsIntervalDaily = dailyStats[pkg]?.sumOf { it.totalTimeInForeground } ?: 0L

        AppUsageStat(
            packageName          = pkg,
            label                = label,
            lastOpenedMs         = lastOpenedFromEvents[pkg]
                ?: stats7dIncludingToday[pkg]?.lastTimeUsed?.takeIf { it > 0L },
            // Primary time metrics: event-based
            last24hMs            = eventsLast24h[pkg] ?: 0L,
            todayMs              = eventsToday[pkg] ?: 0L,
            avg7dMs              = (events7d[pkg] ?: 0L) / 7,
            // Open counts: aggregate-based
            last24hLaunches      = last24hLaunches,
            todayLaunches        = todayLaunches,
            avg7dLaunches        = avg7dLaunches,
            // Comparison fields
            last24hMsAggregate   = statsLast24h[pkg]?.totalTimeInForeground ?: 0L,
            todayMsAggregate     = statsToday[pkg]?.totalTimeInForeground ?: 0L,
            todayMsIntervalDaily = todayMsIntervalDaily
        )
    }.sortedByDescending { it.todayMs }
}

/**
 * Computes total foreground time per package by replaying MOVE_TO_FOREGROUND /
 * MOVE_TO_BACKGROUND events in the [beginMs]..[endMs] window.
 *
 * An incomplete session (app still in foreground at [endMs]) is closed at [endMs].
 * An incomplete session starting before [beginMs] is opened at [beginMs].
 */
/**
 * Returns (foreground time ms per package, open count per package) for the given window.
 * Counts MOVE_TO_FOREGROUND events as "opens"; each foreground entry = one open.
 */
private fun computeForegroundTimeFromEvents(
    usm: UsageStatsManager,
    beginMs: Long,
    endMs: Long,
    packages: Set<String>
): Pair<Map<String, Long>, Map<String, Int>> {
    val foregroundStart = mutableMapOf<String, Long>()
    val totalMs = mutableMapOf<String, Long>()
    val openCounts = mutableMapOf<String, Int>()

    val events = usm.queryEvents(beginMs, endMs)
    val event = UsageEvents.Event()
    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        if (event.packageName !in packages) continue
        when (event.eventType) {
            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                foregroundStart[event.packageName] = event.timeStamp
                openCounts[event.packageName] = (openCounts[event.packageName] ?: 0) + 1
            }
            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                // If there is no preceding MOVE_TO_FOREGROUND in this window the app was
                // already in the foreground when the window started, so use beginMs as the
                // session start (this is intentional and correct, not a fallback).
                val start = foregroundStart.remove(event.packageName) ?: beginMs
                totalMs[event.packageName] =
                    (totalMs[event.packageName] ?: 0L) + (event.timeStamp - start)
            }
        }
    }
    // Close any still-open sessions
    for ((pkg, start) in foregroundStart) {
        totalMs[pkg] = (totalMs[pkg] ?: 0L) + (endMs - start)
    }
    return Pair(totalMs, openCounts)
}

private fun readAppLaunchCount(stats: UsageStats?): Int {
    if (stats == null) return 0
    return try {
        val getter = UsageStats::class.java.getMethod("getAppLaunchCount")
        (getter.invoke(stats) as? Int) ?: 0
    } catch (_: Throwable) {
        0
    }
}

private fun readLastForegroundEventTime(
    usm: UsageStatsManager,
    beginMs: Long,
    endMs: Long,
    packages: Set<String>
): Map<String, Long> {
    val lastOpened = mutableMapOf<String, Long>()
    val events = usm.queryEvents(beginMs, endMs)
    val event = UsageEvents.Event()
    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        if (event.packageName !in packages) continue
        if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
            val current = lastOpened[event.packageName] ?: 0L
            if (event.timeStamp > current) lastOpened[event.packageName] = event.timeStamp
        }
    }
    return lastOpened
}