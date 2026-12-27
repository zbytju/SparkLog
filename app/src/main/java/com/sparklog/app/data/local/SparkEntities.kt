package com.sparklog.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.sparklog.app.data.model.EntryBarrier
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.data.model.MasteryLevel
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "spark_items",
    indices = [
        Index("status"),
        Index("category"),
        Index("updatedAt")
    ]
)
data class SparkItemEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val category: String = "技能学习",
    val tags: String = "", // Comma-separated custom tags
    val status: String = ExplorationStatus.SPARK.name,
    val motivation: String = "",
    val excitement: Int = 4, // 1..5
    val barrier: String = EntryBarrier.LOW.name,
    val referenceNotes: String = "",
    val masteryPercent: Int = 0, // 0..100
    val manualMasteryOverride: Boolean = false,
    val excludeFromGlobalAi: Boolean = false,
    val reflectionNote: String = "", // Summary when mastered or settled
    val isSample: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val startedAt: Long? = null,
    val completedAt: Long? = null
) {
    val statusEnum: ExplorationStatus get() = ExplorationStatus.fromName(status)
    val barrierEnum: EntryBarrier get() = EntryBarrier.fromName(barrier)
    val masteryLevel: MasteryLevel get() = MasteryLevel.fromPercent(masteryPercent)

    fun tagList(): List<String> = tags
        .split(",", "，", " ")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

@Serializable
@Entity(
    tableName = "milestones",
    foreignKeys = [
        ForeignKey(
            entity = SparkItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["sparkItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sparkItemId")]
)
data class MilestoneEntity(
    @PrimaryKey
    val id: String,
    val sparkItemId: String,
    val title: String,
    val note: String = "",
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val isAiGenerated: Boolean = false,
    val createdAt: Long,
    val completedAt: Long? = null
)

@Serializable
@Entity(
    tableName = "action_logs",
    foreignKeys = [
        ForeignKey(
            entity = SparkItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["sparkItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sparkItemId"), Index("createdAt")]
)
data class ActionLogEntity(
    @PrimaryKey
    val id: String,
    val sparkItemId: String,
    val content: String,
    val blocker: String = "",
    val durationMinutes: Int = 0,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "ai_analyses",
    foreignKeys = [
        ForeignKey(
            entity = SparkItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["sparkItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sparkItemId"), Index("analysisType"), Index("createdAt")]
)
data class AiAnalysisEntity(
    @PrimaryKey
    val id: String,
    val sparkItemId: String?, // null for GLOBAL_REVIEW
    val analysisType: String,
    val providerName: String,
    val modelName: String,
    val payloadJson: String,
    val createdAt: Long
)

data class SparkWithDetails(
    @Embedded
    val item: SparkItemEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sparkItemId"
    )
    val milestones: List<MilestoneEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "sparkItemId"
    )
    val actionLogs: List<ActionLogEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "sparkItemId"
    )
    val aiAnalyses: List<AiAnalysisEntity> = emptyList()
) {
    val sortedMilestones: List<MilestoneEntity>
        get() = milestones.sortedWith(compareBy<MilestoneEntity> { it.sortOrder }.thenBy { it.createdAt })

    val sortedLogs: List<ActionLogEntity>
        get() = actionLogs.sortedByDescending { it.createdAt }

    val totalMinutes: Int
        get() = actionLogs.sumOf { it.durationMinutes.coerceAtLeast(0) }

    val completedMilestonesCount: Int
        get() = milestones.count { it.isCompleted }

    val lastActionTime: Long?
        get() = actionLogs.maxOfOrNull { it.createdAt }
}
