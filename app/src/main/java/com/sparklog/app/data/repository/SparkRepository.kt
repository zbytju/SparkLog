package com.sparklog.app.data.repository

import android.content.Context
import com.sparklog.app.data.ai.AiClient
import com.sparklog.app.data.ai.AiJsonParser
import com.sparklog.app.data.ai.AiPromptBuilder
import com.sparklog.app.data.ai.GlobalReviewResponse
import com.sparklog.app.data.ai.ItemDiagnosisResponse
import com.sparklog.app.data.ai.RoadmapMilestoneDto
import com.sparklog.app.data.ai.RoadmapResponse
import com.sparklog.app.data.backup.BackupManager
import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.AiAnalysisEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SampleDataSeeder
import com.sparklog.app.data.local.SettingsStore
import com.sparklog.app.data.local.SparkAppSettings
import com.sparklog.app.data.local.SparkDao
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.AiAnalysisType
import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.data.model.EntryBarrier
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.AnalyticsEngine
import com.sparklog.app.domain.MasteryCalculator
import com.sparklog.app.widget.SparkWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import java.util.UUID

class SparkRepository(
    private val context: Context,
    private val dao: SparkDao,
    val settingsStore: SettingsStore,
    private val aiClient: AiClient = AiClient()
) {
    val allItemsFlow: Flow<List<SparkWithDetails>> = dao.observeAllWithDetails()
    val globalReviewsFlow: Flow<List<AiAnalysisEntity>> = dao.observeGlobalReviews()
    val settingsFlow: Flow<SparkAppSettings> = settingsStore.settingsFlow

    fun observeItem(id: String): Flow<SparkWithDetails?> = dao.observeByIdWithDetails(id)

    suspend fun seedSamplesOnFirstLaunchIfNeeded() {
        val settings = settingsStore.getSettings()
        if (!settings.samplesSeededOnce) {
            SampleDataSeeder.seedIfNeeded(dao)
            settingsStore.markSamplesSeeded()
            refreshWidgets()
        }
    }

    suspend fun clearSampleItems() {
        dao.deleteAllSampleItems()
        refreshWidgets()
    }

    suspend fun restoreSampleItems() {
        SampleDataSeeder.seedIfNeeded(dao)
        refreshWidgets()
    }

    suspend fun createOrUpdateItem(
        existingId: String? = null,
        title: String,
        category: String,
        tags: String = "",
        status: ExplorationStatus = ExplorationStatus.SPARK,
        motivation: String = "",
        excitement: Int = 4,
        barrier: EntryBarrier = EntryBarrier.LOW,
        referenceNotes: String = "",
        excludeFromGlobalAi: Boolean = false
    ): String {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getByIdWithDetails(it) }
        val id = existing?.item?.id ?: UUID.randomUUID().toString()

        val baseItem = if (existing != null) {
            existing.item.copy(
                title = title.trim(),
                category = category.ifBlank { "技能学习" },
                tags = tags.trim(),
                status = status.name,
                motivation = motivation.trim(),
                excitement = excitement.coerceIn(1, 5),
                barrier = barrier.name,
                referenceNotes = referenceNotes.trim(),
                excludeFromGlobalAi = excludeFromGlobalAi,
                updatedAt = now,
                startedAt = existing.item.startedAt ?: if (status == ExplorationStatus.ACTIVE) now else null,
                completedAt = if (status == ExplorationStatus.MASTERED || status == ExplorationStatus.SETTLED) {
                    existing.item.completedAt ?: now
                } else null
            )
        } else {
            val initialMastery = when (status) {
                ExplorationStatus.SPARK -> 5
                ExplorationStatus.ACTIVE -> 15
                ExplorationStatus.MASTERED -> 95
                ExplorationStatus.SETTLED -> 25
            }
            SparkItemEntity(
                id = id,
                title = title.trim(),
                category = category.ifBlank { "技能学习" },
                tags = tags.trim(),
                status = status.name,
                motivation = motivation.trim(),
                excitement = excitement.coerceIn(1, 5),
                barrier = barrier.name,
                referenceNotes = referenceNotes.trim(),
                masteryPercent = initialMastery,
                manualMasteryOverride = false,
                excludeFromGlobalAi = excludeFromGlobalAi,
                isSample = false,
                createdAt = now,
                updatedAt = now,
                startedAt = if (status == ExplorationStatus.ACTIVE) now else null,
                completedAt = if (status == ExplorationStatus.MASTERED || status == ExplorationStatus.SETTLED) now else null
            )
        }

        dao.upsertItem(baseItem)
        recalculateAutoMasteryIfNeeded(id)
        refreshWidgets()
        return id
    }

    suspend fun updateStatus(
        itemId: String,
        newStatus: ExplorationStatus,
        reflectionNote: String? = null
    ) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        val now = System.currentTimeMillis()
        val item = detail.item
        val updated = item.copy(
            status = newStatus.name,
            reflectionNote = reflectionNote?.trim() ?: item.reflectionNote,
            startedAt = item.startedAt ?: if (newStatus == ExplorationStatus.ACTIVE) now else null,
            completedAt = if (newStatus == ExplorationStatus.MASTERED || newStatus == ExplorationStatus.SETTLED) now else null,
            masteryPercent = if (newStatus == ExplorationStatus.MASTERED && item.masteryPercent < 90) 95 else item.masteryPercent,
            updatedAt = now
        )
        dao.updateItem(updated)
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    suspend fun updateMasteryManual(itemId: String, percent: Int, manualOverride: Boolean = true) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        val clamped = percent.coerceIn(0, 100)
        val updated = detail.item.copy(
            masteryPercent = clamped,
            manualMasteryOverride = manualOverride,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateItem(updated)
        if (!manualOverride) {
            recalculateAutoMasteryIfNeeded(itemId)
        }
        refreshWidgets()
    }

    suspend fun toggleExcludeFromGlobalAi(itemId: String, exclude: Boolean) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        dao.updateItem(detail.item.copy(excludeFromGlobalAi = exclude, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteItem(itemId: String) {
        dao.deleteItemById(itemId)
        refreshWidgets()
    }

    suspend fun addMilestone(itemId: String, title: String, note: String = "", isAiGenerated: Boolean = false) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        val nextOrder = (detail.milestones.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        dao.upsertMilestone(
            MilestoneEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = itemId,
                title = title.trim(),
                note = note.trim(),
                isCompleted = false,
                sortOrder = nextOrder,
                isAiGenerated = isAiGenerated,
                createdAt = now
            )
        )
        touchItem(itemId)
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    suspend fun importAiMilestones(itemId: String, selected: List<RoadmapMilestoneDto>) {
        if (selected.isEmpty()) return
        val detail = dao.getByIdWithDetails(itemId) ?: return
        val startOrder = (detail.milestones.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        val entities = selected.mapIndexed { idx, dto ->
            val noteWithHint = buildString {
                if (dto.stageHint.isNotBlank()) append("[${dto.stageHint}] ")
                append(dto.note.trim())
            }.trim()
            MilestoneEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = itemId,
                title = dto.title.trim(),
                note = noteWithHint,
                isCompleted = false,
                sortOrder = startOrder + idx,
                isAiGenerated = true,
                createdAt = now + idx
            )
        }
        dao.upsertMilestones(entities)
        // Auto-promote SPARK to ACTIVE if user imports a roadmap? Let's keep status gentle or update timestamp only
        touchItem(itemId)
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    suspend fun toggleMilestone(milestone: MilestoneEntity) {
        val now = System.currentTimeMillis()
        val nextCompleted = !milestone.isCompleted
        dao.updateMilestone(
            milestone.copy(
                isCompleted = nextCompleted,
                completedAt = if (nextCompleted) now else null
            )
        )
        // If item was still in SPARK and user ticks a milestone, smoothly promote to ACTIVE
        val detail = dao.getByIdWithDetails(milestone.sparkItemId)
        if (detail != null && nextCompleted && detail.item.statusEnum == ExplorationStatus.SPARK) {
            dao.updateItem(
                detail.item.copy(
                    status = ExplorationStatus.ACTIVE.name,
                    startedAt = detail.item.startedAt ?: now,
                    updatedAt = now
                )
            )
        } else {
            touchItem(milestone.sparkItemId)
        }
        recalculateAutoMasteryIfNeeded(milestone.sparkItemId)
        refreshWidgets()
    }

    suspend fun deleteMilestone(itemId: String, milestoneId: String) {
        dao.deleteMilestoneById(milestoneId)
        touchItem(itemId)
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    suspend fun addActionLog(
        itemId: String,
        content: String,
        blocker: String = "",
        durationMinutes: Int = 0
    ) {
        val now = System.currentTimeMillis()
        dao.upsertActionLog(
            ActionLogEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = itemId,
                content = content.trim(),
                blocker = blocker.trim(),
                durationMinutes = durationMinutes.coerceAtLeast(0),
                createdAt = now
            )
        )
        val detail = dao.getByIdWithDetails(itemId)
        if (detail != null && detail.item.statusEnum == ExplorationStatus.SPARK) {
            dao.updateItem(
                detail.item.copy(
                    status = ExplorationStatus.ACTIVE.name,
                    startedAt = detail.item.startedAt ?: now,
                    updatedAt = now
                )
            )
        } else {
            touchItem(itemId)
        }
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    suspend fun deleteActionLog(itemId: String, logId: String) {
        dao.deleteActionLogById(logId)
        touchItem(itemId)
        recalculateAutoMasteryIfNeeded(itemId)
        refreshWidgets()
    }

    private suspend fun touchItem(itemId: String) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        dao.updateItem(detail.item.copy(updatedAt = System.currentTimeMillis()))
    }

    private suspend fun recalculateAutoMasteryIfNeeded(itemId: String) {
        val detail = dao.getByIdWithDetails(itemId) ?: return
        if (detail.item.manualMasteryOverride) return
        val suggested = MasteryCalculator.computeSuggestedPercent(
            status = detail.item.statusEnum,
            milestones = detail.milestones,
            logs = detail.actionLogs
        )
        if (suggested != detail.item.masteryPercent) {
            dao.updateItem(detail.item.copy(masteryPercent = suggested))
        }
    }

    // --- AI Operations (strictly manual trigger) ---

    suspend fun testAiConnection(profile: AiProviderProfile): Result<AiClient.TestConnectionResult> {
        return aiClient.testConnection(profile)
    }

    suspend fun generateItemRoadmap(itemId: String): Result<RoadmapResponse> {
        val profile = settingsStore.getSettings().activeProfile
            ?: return Result.failure(IllegalStateException("请先在「设置」中配置并启用一个大模型 API"))
        val detail = dao.getByIdWithDetails(itemId)
            ?: return Result.failure(IllegalStateException("未找到对应探索项目"))

        val prompt = AiPromptBuilder.buildRoadmapPrompt(detail)
        val rawResult = aiClient.requestStructuredJson(profile, prompt)
        val raw = rawResult.getOrElse { return Result.failure(it) }
        val parsed = AiJsonParser.parseRoadmap(raw).getOrElse { return Result.failure(it) }

        dao.insertAiAnalysis(
            AiAnalysisEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = itemId,
                analysisType = AiAnalysisType.ITEM_ROADMAP.name,
                providerName = profile.name,
                modelName = profile.model,
                payloadJson = AiJsonParser.lenientJson.encodeToString(parsed),
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(parsed)
    }

    suspend fun generateItemDiagnosis(itemId: String): Result<ItemDiagnosisResponse> {
        val profile = settingsStore.getSettings().activeProfile
            ?: return Result.failure(IllegalStateException("请先在「设置」中配置并启用一个大模型 API"))
        val detail = dao.getByIdWithDetails(itemId)
            ?: return Result.failure(IllegalStateException("未找到对应探索项目"))

        val prompt = AiPromptBuilder.buildItemDiagnosisPrompt(detail)
        val rawResult = aiClient.requestStructuredJson(profile, prompt)
        val raw = rawResult.getOrElse { return Result.failure(it) }
        val parsed = AiJsonParser.parseItemDiagnosis(raw).getOrElse { return Result.failure(it) }

        dao.insertAiAnalysis(
            AiAnalysisEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = itemId,
                analysisType = AiAnalysisType.ITEM_DIAGNOSIS.name,
                providerName = profile.name,
                modelName = profile.model,
                payloadJson = AiJsonParser.lenientJson.encodeToString(parsed),
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(parsed)
    }

    suspend fun generateGlobalReview(): Result<GlobalReviewResponse> {
        val settings = settingsStore.getSettings()
        val profile = settings.activeProfile
            ?: return Result.failure(IllegalStateException("请先在「设置」中配置并启用一个大模型 API"))

        val allDetails = dao.getAllWithDetails()
        val eligible = allDetails.filterNot { it.item.excludeFromGlobalAi }
        if (eligible.isEmpty()) {
            return Result.failure(IllegalStateException("当前没有可参与全局分析的项目（或均已设为隐私屏蔽）"))
        }

        val snapshot = AnalyticsEngine.compute(
            details = eligible,
            staleDaysThreshold = settings.staleDaysThreshold
        )
        val prompt = AiPromptBuilder.buildGlobalReviewPrompt(eligible, snapshot)
        val rawResult = aiClient.requestStructuredJson(profile, prompt)
        val raw = rawResult.getOrElse { return Result.failure(it) }
        val parsed = AiJsonParser.parseGlobalReview(raw).getOrElse { return Result.failure(it) }

        dao.insertAiAnalysis(
            AiAnalysisEntity(
                id = UUID.randomUUID().toString(),
                sparkItemId = null,
                analysisType = AiAnalysisType.GLOBAL_REVIEW.name,
                providerName = profile.name,
                modelName = profile.model,
                payloadJson = AiJsonParser.lenientJson.encodeToString(parsed),
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(parsed)
    }

    suspend fun deleteAiAnalysis(analysisId: String) {
        dao.deleteAiAnalysisById(analysisId)
    }

    // --- Backup & Export ---

    suspend fun exportBackupJson(): String {
        val details = dao.getAllWithDetails()
        val analyses = dao.getAllAiAnalyses()
        return BackupManager.exportToJson(details, analyses)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> {
        val parsed = BackupManager.parseBackupJson(rawJson).getOrElse { return Result.failure(it) }
        dao.replaceAllData(
            items = parsed.items,
            milestones = parsed.milestones,
            logs = parsed.actionLogs,
            analyses = parsed.aiAnalyses
        )
        refreshWidgets()
        return Result.success(parsed.items.size)
    }

    suspend fun exportItemMarkdown(itemId: String): String? {
        val detail = dao.getByIdWithDetails(itemId) ?: return null
        return BackupManager.exportItemToMarkdown(detail)
    }

    fun refreshWidgets() {
        SparkWidgetProvider.requestUpdate(context)
    }
}
