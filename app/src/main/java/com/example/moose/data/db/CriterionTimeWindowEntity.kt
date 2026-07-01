package com.example.moose.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Time windows linked to one blocking criterion (OR across windows, AND with other subcriteria). */
@Entity(
    tableName = "criterion_time_windows",
    foreignKeys = [
        ForeignKey(
            entity = BlockingCriterionEntity::class,
            parentColumns = ["id"],
            childColumns = ["criterionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("criterionId")]
)
data class CriterionTimeWindowEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val criterionId: Int,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int
)
