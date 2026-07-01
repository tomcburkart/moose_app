package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A named group of apps that share a combined screen-time limit.
 * Multiple [BlockingCriterionEntity] rows (across different apps) can reference
 * the same group via [BlockingCriterionEntity.sharedLimitGroupId].
 */
@Entity(tableName = "shared_limit_groups")
data class SharedLimitGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val limitMinutes: Int
)
