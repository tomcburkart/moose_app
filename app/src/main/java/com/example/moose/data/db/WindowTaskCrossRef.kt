package com.example.moose.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Join table that assigns an [UnlockTask] to a specific [TimeWindowEntity].
 * One window can have many tasks; one task can appear in many windows.
 */
@Entity(
    tableName = "window_task_cross_ref",
    primaryKeys = ["windowId", "taskId"]
)
data class WindowTaskCrossRef(
    @ColumnInfo(index = true) val windowId: Int,
    val taskId: Int
)
