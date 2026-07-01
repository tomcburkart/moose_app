package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CriterionMode {
    CONDITIONS,
    EXCEPTIONS
}

/**
 * One blocking criterion for a specific app.
 * The app is blocked if ANY criterion evaluates to true.
 */
@Entity(tableName = "blocking_criteria")
data class BlockingCriterionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val packageName: String,
    val mode: CriterionMode = CriterionMode.EXCEPTIONS,
    val limitsExceptionEnabled: Boolean = false,
    val alwaysBlockConditionEnabled: Boolean = false,
    val tasksExceptionEnabled: Boolean = false,
    val useTodayMetrics: Boolean = true,
    val screenTimeLimitMinutes: Int? = null,
    val openCountLimit: Int? = null,
    // ── Active days of the week ───────────────────────────────────────────────
    // Bitmask: bit 0=Monday, bit 1=Tuesday, …, bit 6=Sunday.
    // 127 (0b1111111) means all days are active.
    val activeDaysOfWeek: Int = 127,
    // ── Compulsive Use Prevention ─────────────────────────────────────────────
    // When enabled: after the user leaves the app, a grace period starts.
    // Re-opening within the grace period resets the timer.
    // Re-opening *after* the grace period has expired triggers a lock.
    val compulsiveUsePreventionEnabled: Boolean = false,
    val cupGracePeriodMinutes: Int = 5,
    val cupLockDurationMinutes: Int = 30,
    // ── Shared time limit ─────────────────────────────────────────────────────
    // When non-null, this criterion's screen-time is measured against the
    // combined usage of all apps belonging to this shared-limit group.
    val sharedLimitGroupId: Int? = null
)
