package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** How often the user must complete the task before opening a blocked app. */
enum class TaskFrequency {
    EACH_OPEN,
    ONCE_PER_HOUR,
    ONCE_PER_DAY
}

/** Human-readable label for display in the UI. */
fun TaskFrequency.displayName(): String = when (this) {
    TaskFrequency.EACH_OPEN -> "Every time"
    TaskFrequency.ONCE_PER_HOUR -> "Once per hour"
    TaskFrequency.ONCE_PER_DAY -> "Once per day"
}

/**
 * A custom challenge the user must confirm before opening a blocked app.
 */
@Entity(tableName = "unlock_tasks")
data class UnlockTask(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val description: String,
    val frequency: TaskFrequency = TaskFrequency.EACH_OPEN
)
