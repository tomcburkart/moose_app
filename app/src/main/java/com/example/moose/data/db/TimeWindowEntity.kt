package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A time window during which a managed app is blocked.
 * Times are stored as hour (0-23) and minute (0-59).
 */
@Entity(tableName = "time_windows")
data class TimeWindowEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val packageName: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int
)
