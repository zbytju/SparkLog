package com.sparklog.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SparkDao {

    @Transaction
    @Query("SELECT * FROM spark_items ORDER BY updatedAt DESC")
    fun observeAllWithDetails(): Flow<List<SparkWithDetails>>

    @Transaction
    @Query("SELECT * FROM spark_items WHERE id = :id LIMIT 1")
    fun observeByIdWithDetails(id: String): Flow<SparkWithDetails?>

    @Transaction
    @Query("SELECT * FROM spark_items ORDER BY updatedAt DESC")
    suspend fun getAllWithDetails(): List<SparkWithDetails>

    @Transaction
    @Query("SELECT * FROM spark_items WHERE id = :id LIMIT 1")
    suspend fun getByIdWithDetails(id: String): SparkWithDetails?

    @Query("SELECT COUNT(*) FROM spark_items")
    suspend fun countItems(): Int

    @Query("SELECT COUNT(*) FROM spark_items WHERE isSample = 1")
    suspend fun countSampleItems(): Int

    // IMPORTANT: Never use @Insert(REPLACE) on spark_items because child tables use ON DELETE CASCADE.
    @Upsert
    suspend fun upsertItem(item: SparkItemEntity)

    @Update
    suspend fun updateItem(item: SparkItemEntity)

    @Query("DELETE FROM spark_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("DELETE FROM spark_items WHERE isSample = 1")
    suspend fun deleteAllSampleItems()

    @Upsert
    suspend fun upsertMilestone(milestone: MilestoneEntity)

    @Upsert
    suspend fun upsertMilestones(milestones: List<MilestoneEntity>)

    @Update
    suspend fun updateMilestone(milestone: MilestoneEntity)

    @Query("DELETE FROM milestones WHERE id = :id")
    suspend fun deleteMilestoneById(id: String)

    @Upsert
    suspend fun upsertActionLog(log: ActionLogEntity)

    @Query("DELETE FROM action_logs WHERE id = :id")
    suspend fun deleteActionLogById(id: String)

    @Query("SELECT * FROM action_logs ORDER BY createdAt DESC")
    fun observeAllActionLogs(): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiAnalysis(analysis: AiAnalysisEntity)

    @Query("SELECT * FROM ai_analyses WHERE sparkItemId IS NULL AND analysisType = 'GLOBAL_REVIEW' ORDER BY createdAt DESC")
    fun observeGlobalReviews(): Flow<List<AiAnalysisEntity>>

    @Query("SELECT * FROM ai_analyses ORDER BY createdAt DESC")
    suspend fun getAllAiAnalyses(): List<AiAnalysisEntity>

    @Query("DELETE FROM ai_analyses WHERE id = :id")
    suspend fun deleteAiAnalysisById(id: String)

    @Transaction
    suspend fun replaceAllData(
        items: List<SparkItemEntity>,
        milestones: List<MilestoneEntity>,
        logs: List<ActionLogEntity>,
        analyses: List<AiAnalysisEntity>
    ) {
        deleteAllItemsRaw()
        deleteAllGlobalAnalysesRaw()
        items.forEach { upsertItem(it) }
        if (milestones.isNotEmpty()) upsertMilestones(milestones)
        logs.forEach { upsertActionLog(it) }
        analyses.forEach { insertAiAnalysis(it) }
    }

    @Query("DELETE FROM spark_items")
    suspend fun deleteAllItemsRaw()

    @Query("DELETE FROM ai_analyses WHERE sparkItemId IS NULL")
    suspend fun deleteAllGlobalAnalysesRaw()
}
