package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persists Compulsive-Use-Prevention runtime state so the App Detail UI
 * can display live countdowns without querying the accessibility service directly.
 */
@Entity(tableName = "cup_state")
data class CupStateEntity(
    @PrimaryKey val packageName: String,
    /** Epoch-ms at which the current grace period expires, 0 if no grace is active. */
    val graceExpiryMs: Long = 0L,
    /** Epoch-ms until which the app is CUP-locked, 0 if not locked. */
    val lockedUntilMs: Long = 0L
)
