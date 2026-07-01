package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Insert
    suspend fun insert(entry: LogEntryEntity)

    @Query("SELECT * FROM log_entries ORDER BY timestampMs DESC LIMIT :limit")
    fun getRecent(limit: Int = 500): Flow<List<LogEntryEntity>>

    @Query("DELETE FROM log_entries WHERE timestampMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long)

    @Query("DELETE FROM log_entries")
    suspend fun clearAll()
}
