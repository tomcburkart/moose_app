package com.example.moose.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UnlockTaskDao {

    @Query("SELECT * FROM unlock_tasks ORDER BY description")
    fun getAllTasks(): Flow<List<UnlockTask>>

    /** Returns all tasks assigned to the given time window. */
    @Query(
        """
        SELECT t.* FROM unlock_tasks t
        INNER JOIN window_task_cross_ref x ON t.id = x.taskId
        WHERE x.windowId = :windowId
        ORDER BY t.description
        """
    )
    fun getTasksForWindow(windowId: Int): Flow<List<UnlockTask>>

    /** Returns all tasks NOT yet assigned to the given time window. */
    @Query(
        """
        SELECT t.* FROM unlock_tasks t
        WHERE t.id NOT IN (
            SELECT taskId FROM window_task_cross_ref WHERE windowId = :windowId
        )
        ORDER BY t.description
        """
    )
    fun getUnassignedTasksForWindow(windowId: Int): Flow<List<UnlockTask>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: UnlockTask)

    @Query("DELETE FROM unlock_tasks WHERE id = :id")
    suspend fun deleteTask(id: Int)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun assignTaskToWindow(crossRef: WindowTaskCrossRef)

    @Query("DELETE FROM window_task_cross_ref WHERE windowId = :windowId AND taskId = :taskId")
    suspend fun removeTaskFromWindow(windowId: Int, taskId: Int)

    /** Called when a window is deleted — removes all its task assignments. */
    @Query("DELETE FROM window_task_cross_ref WHERE windowId = :windowId")
    suspend fun removeAllTasksFromWindow(windowId: Int)

    /** Called when a task is deleted globally — removes it from every window. */
    @Query("DELETE FROM window_task_cross_ref WHERE taskId = :taskId")
    suspend fun removeTaskFromAllWindows(taskId: Int)
}
