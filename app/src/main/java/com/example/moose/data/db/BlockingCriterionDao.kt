package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockingCriterionDao {

    @Query("SELECT * FROM blocking_criteria WHERE packageName = :packageName ORDER BY id")
    fun getCriteriaForApp(packageName: String): Flow<List<BlockingCriterionEntity>>

    @Query("SELECT DISTINCT packageName FROM blocking_criteria")
    fun getAppsWithCriteria(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCriterion(criterion: BlockingCriterionEntity): Long

    @Update
    suspend fun updateCriterion(criterion: BlockingCriterionEntity)

    @Query("DELETE FROM blocking_criteria WHERE id = :criterionId")
    suspend fun deleteCriterionById(criterionId: Int)

    @Query("SELECT * FROM criterion_time_windows WHERE criterionId = :criterionId ORDER BY startHour, startMinute")
    fun getWindowsForCriterion(criterionId: Int): Flow<List<CriterionTimeWindowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCriterionWindow(window: CriterionTimeWindowEntity): Long

    @Update
    suspend fun updateCriterionWindow(window: CriterionTimeWindowEntity)

    @Query("DELETE FROM criterion_time_windows WHERE id = :windowId")
    suspend fun deleteCriterionWindowById(windowId: Int)

    @Query("SELECT t.* FROM unlock_tasks t INNER JOIN criterion_task_cross_ref x ON t.id = x.taskId WHERE x.criterionId = :criterionId ORDER BY t.description")
    fun getTasksForCriterion(criterionId: Int): Flow<List<UnlockTask>>

    @Query(
        """
        SELECT t.* FROM unlock_tasks t
        WHERE t.id NOT IN (
            SELECT taskId FROM criterion_task_cross_ref WHERE criterionId = :criterionId
        )
        ORDER BY t.description
        """
    )
    fun getUnassignedTasksForCriterion(criterionId: Int): Flow<List<UnlockTask>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun assignTaskToCriterion(crossRef: CriterionTaskCrossRef)

    @Query("DELETE FROM criterion_task_cross_ref WHERE criterionId = :criterionId AND taskId = :taskId")
    suspend fun removeTaskFromCriterion(criterionId: Int, taskId: Int)

    @Query("DELETE FROM criterion_task_cross_ref WHERE criterionId = :criterionId")
    suspend fun removeAllTasksFromCriterion(criterionId: Int)

    @Query("DELETE FROM criterion_task_cross_ref WHERE taskId = :taskId")
    suspend fun removeTaskFromAllCriteria(taskId: Int)
}
