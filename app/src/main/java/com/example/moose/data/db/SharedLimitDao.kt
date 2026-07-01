package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SharedLimitDao {

    @Query("SELECT * FROM shared_limit_groups ORDER BY name")
    fun getAllGroups(): Flow<List<SharedLimitGroupEntity>>

    @Query("SELECT * FROM shared_limit_groups WHERE id = :groupId")
    fun getGroupById(groupId: Int): Flow<SharedLimitGroupEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: SharedLimitGroupEntity): Long

    @Update
    suspend fun updateGroup(group: SharedLimitGroupEntity)

    @Query("DELETE FROM shared_limit_groups WHERE id = :groupId")
    suspend fun deleteGroupById(groupId: Int)

    @Query("SELECT * FROM shared_limit_members WHERE groupId = :groupId ORDER BY packageName")
    fun getMembersForGroup(groupId: Int): Flow<List<SharedLimitMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMember(member: SharedLimitMemberEntity)

    @Query("DELETE FROM shared_limit_members WHERE groupId = :groupId AND packageName = :packageName")
    suspend fun removeMember(groupId: Int, packageName: String)

    @Query("SELECT packageName FROM shared_limit_members WHERE groupId = :groupId")
    suspend fun getMemberPackages(groupId: Int): List<String>
}
