package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeWindowDao {

    @Query("SELECT * FROM time_windows WHERE packageName = :packageName ORDER BY startHour, startMinute")
    fun getWindowsForApp(packageName: String): Flow<List<TimeWindowEntity>>

    /** Returns the distinct package names that have at least one time window. */
    @Query("SELECT DISTINCT packageName FROM time_windows")
    fun getAppsWithSchedules(): Flow<List<String>>

    /** Inserts a new window and returns its auto-generated row id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(timeWindow: TimeWindowEntity): Long

    @Update
    suspend fun update(timeWindow: TimeWindowEntity)

    @Query("DELETE FROM time_windows WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM time_windows WHERE packageName = :packageName")
    suspend fun deleteForApp(packageName: String)
}
