package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CupStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: CupStateEntity)

    @Query("SELECT * FROM cup_state WHERE packageName = :pkg")
    fun getStateFlow(pkg: String): Flow<CupStateEntity?>

    @Query("DELETE FROM cup_state WHERE packageName = :pkg")
    suspend fun delete(pkg: String)
}
