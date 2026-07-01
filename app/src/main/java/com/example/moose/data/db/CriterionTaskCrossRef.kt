package com.example.moose.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/** Assigns global tasks to a blocking criterion. */
@Entity(
    tableName = "criterion_task_cross_ref",
    primaryKeys = ["criterionId", "taskId"]
)
data class CriterionTaskCrossRef(
    @ColumnInfo(index = true) val criterionId: Int,
    val taskId: Int
)
