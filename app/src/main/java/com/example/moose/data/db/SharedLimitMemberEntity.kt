package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Maps a package name to a [SharedLimitGroupEntity].
 * When calculating whether the time limit is exceeded for an app in a group,
 * the combined foreground time of ALL member packages is compared against the group's limit.
 */
@Entity(
    tableName = "shared_limit_members",
    primaryKeys = ["groupId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = SharedLimitGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("groupId")]
)
data class SharedLimitMemberEntity(
    val groupId: Int,
    val packageName: String
)
