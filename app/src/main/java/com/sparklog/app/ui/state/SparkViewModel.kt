package com.sparklog.app.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sparklog.app.SparkLogApp
import com.sparklog.app.data.ai.AiClient
import com.sparklog.app.data.ai.RoadmapMilestoneDto
import com.sparklog.app.data.local.AiAnalysisEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkAppSettings
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.data.model.AppThemeMode
import com.sparklog.app.data.model.EntryBarrier
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.AnalyticsEngine
import com.sparklog.app.domain.LocalInsightsSnapshot
import com.sparklog.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiTaskBusyState(
    val roadmapItemId: String? = null,
    val diagnosisItemId: String? = null,
    val globalReviewRunning: Boolean = false,
    val testingProfileId: String? = null
)

class SparkViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SparkLogApp
    private val repo = app.repository

    val allItems: StateFlow<List<SparkWithDetails>> = repo.allItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalReviews: StateFlow<List<AiAnalysisEntity>> = repo.globalReviewsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<SparkAppSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SparkAppSettings())

    val localInsights: StateFlow<LocalInsightsSnapshot> = combine(allItems, settings) { items, cfg ->
        AnalyticsEngine.compute(
            details = items,
            staleDaysThreshold = cfg.staleDaysThreshold
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsEngine.compute(emptyList())
    )

    private val _aiBusy = MutableStateFlow(AiTaskBusyState())
    val aiBusy: StateFlow<AiTaskBusyState> = _aiBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private fun toast(msg: String) {
        _messages.tryEmit(msg)
    }

    fun createOrUpdateItem(
        existingId: String? = null,
        title: String,
        category: String,
        tags: String,
        status: ExplorationStatus,
        motivation: String,
        excitement: Int,
        barrier: EntryBarrier,
        referenceNotes: String,
        excludeFromGlobalAi: Boolean,
        onDone: (String) -> Unit = {}
    ) {
        if (title.isBlank()) {
            toast("请先填写想尝试的新事物标题")
            return
        }
        viewModelScope.launch {
            val id = repo.createOrUpdateItem(
                existingId = existingId,
                title = title,
                category = category,
                tags = tags,
                status = status,
                motivation = motivation,
                excitement = excitement,
                barrier = barrier,
                referenceNotes = referenceNotes,
                excludeFromGlobalAi = excludeFromGlobalAi
            )
            toast(if (existingId == null) "已记入${status.label}" else "已更新条目")
            onDone(id)
        }
    }

    fun updateStatus(itemId: String, status: ExplorationStatus, reflectionNote: String? = null) {
        viewModelScope.launch {
            repo.updateStatus(itemId, status, reflectionNote)
            toast("状态已更新为「${status.label}」")
        }
    }

    fun updateMastery(itemId: String, percent: Int, manualOverride: Boolean) {
        viewModelScope.launch {
            repo.updateMasteryManual(itemId, percent, manualOverride)
            if (!manualOverride) {
                toast("已恢复按里程碑与行动自动估算掌握度")
            }
        }
    }

    fun toggleExcludeFromGlobalAi(itemId: String, exclude: Boolean) {
        viewModelScope.launch {
            repo.toggleExcludeFromGlobalAi(itemId, exclude)
            toast(if (exclude) "已设为不参与全局 AI 分析" else "已恢复参与全局 AI 分析")
        }
    }

    fun deleteItem(itemId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repo.deleteItem(itemId)
            toast("已删除该条目")
            onDeleted()
        }
    }

    fun addMilestone(itemId: String, title: String, note: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.addMilestone(itemId, title, note, isAiGenerated = false)
            toast("已添加里程碑")
        }
    }

    fun importAiMilestones(itemId: String, selected: List<RoadmapMilestoneDto>) {
        if (selected.isEmpty()) {
            toast("请至少勾选 1 个要导入的里程碑")
            return
        }
        viewModelScope.launch {
            repo.importAiMilestones(itemId, selected)
            toast("已导入 ${selected.size} 个 AI 里程碑")
        }
    }

    fun toggleMilestone(milestone: MilestoneEntity) {
        viewModelScope.launch {
            repo.toggleMilestone(milestone)
        }
    }

    fun deleteMilestone(itemId: String, milestoneId: String) {
        viewModelScope.launch {
            repo.deleteMilestone(itemId, milestoneId)
        }
    }

    fun addActionLog(itemId: String, content: String, blocker: String, durationMinutes: Int) {
        if (content.isBlank()) {
            toast("请写下本次行动内容")
            return
        }
        viewModelScope.launch {
            repo.addActionLog(itemId, content, blocker, durationMinutes)
            toast("已记下一笔行动日志")
        }
    }

    fun deleteActionLog(itemId: String, logId: String) {
        viewModelScope.launch {
            repo.deleteActionLog(itemId, logId)
            toast("已删除该条日志")
        }
    }

    fun clearSampleItems() {
        viewModelScope.launch {
            repo.clearSampleItems()
            toast("已一键清除所有示例卡片")
        }
    }

    fun restoreSampleItems() {
        viewModelScope.launch {
            repo.restoreSampleItems()
            toast("已恢复示范卡片（仅当清单为空时）")
        }
    }

    // --- AI Actions (manual trigger only) ---

    fun generateItemRoadmap(itemId: String) {
        if (_aiBusy.value.roadmapItemId != null) return
        viewModelScope.launch {
            _aiBusy.value = _aiBusy.value.copy(roadmapItemId = itemId)
            val result = repo.generateItemRoadmap(itemId)
            _aiBusy.value = _aiBusy.value.copy(roadmapItemId = null)
            result.fold(
                onSuccess = { toast("AI 上手路线图已生成，可勾选导入里程碑") },
                onFailure = { toast(it.message ?: "生成路线图失败") }
            )
        }
    }

    fun generateItemDiagnosis(itemId: String) {
        if (_aiBusy.value.diagnosisItemId != null) return
        viewModelScope.launch {
            _aiBusy.value = _aiBusy.value.copy(diagnosisItemId = itemId)
            val result = repo.generateItemDiagnosis(itemId)
            _aiBusy.value = _aiBusy.value.copy(diagnosisItemId = null)
            result.fold(
                onSuccess = { toast("AI 掌握度与卡点诊断已完成") },
                onFailure = { toast(it.message ?: "进度诊断失败") }
            )
        }
    }

    fun generateGlobalReview() {
        if (_aiBusy.value.globalReviewRunning) return
        viewModelScope.launch {
            _aiBusy.value = _aiBusy.value.copy(globalReviewRunning = true)
            val result = repo.generateGlobalReview()
            _aiBusy.value = _aiBusy.value.copy(globalReviewRunning = false)
            result.fold(
                onSuccess = { toast("全局探索复盘报告已生成") },
                onFailure = { toast(it.message ?: "生成全局复盘失败") }
            )
        }
    }

    fun deleteAiAnalysis(analysisId: String) {
        viewModelScope.launch {
            repo.deleteAiAnalysis(analysisId)
            toast("已移除该条 AI 报告")
        }
    }

    // --- Settings & Providers ---

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repo.settingsStore.setThemeMode(mode)
        }
    }

    fun saveAiProfile(profile: AiProviderProfile, setActive: Boolean = true) {
        viewModelScope.launch {
            repo.settingsStore.saveAiProfile(profile, setActive)
            toast("已保存模型配置「${profile.name}」")
        }
    }

    fun deleteAiProfile(profileId: String) {
        viewModelScope.launch {
            repo.settingsStore.deleteAiProfile(profileId)
            toast("已删除模型配置")
        }
    }

    fun setActiveAiProfile(profileId: String) {
        viewModelScope.launch {
            repo.settingsStore.setActiveAiProfile(profileId)
            toast("已切换当前生效模型")
        }
    }

    fun testAiProfile(profile: AiProviderProfile, onResult: (Result<AiClient.TestConnectionResult>) -> Unit) {
        viewModelScope.launch {
            _aiBusy.value = _aiBusy.value.copy(testingProfileId = profile.id)
            val res = repo.testAiConnection(profile)
            _aiBusy.value = _aiBusy.value.copy(testingProfileId = null)
            res.fold(
                onSuccess = { toast("连接成功（${it.latencyMs}ms）：${it.replyPreview}") },
                onFailure = { toast(it.message ?: "连接测试失败") }
            )
            onResult(res)
        }
    }

    fun updateReminderSettings(enabled: Boolean, weeklyReview: Boolean, staleDaysThreshold: Int) {
        viewModelScope.launch {
            repo.settingsStore.updateReminderSettings(enabled, weeklyReview, staleDaysThreshold)
            ReminderScheduler.sync(app, enabled)
            toast(if (enabled) "已开启本地温和提醒" else "已关闭本地提醒")
        }
    }

    // --- Backup & Export ---

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val res = repo.importBackupJson(rawJson)
            res.fold(
                onSuccess = { count -> toast("已恢复 $count 条探索记录（不含 API Key）") },
                onFailure = { toast("导入失败：${it.message ?: "JSON 格式错误"}") }
            )
        }
    }

    suspend fun exportItemMarkdown(itemId: String): String? = repo.exportItemMarkdown(itemId)
}
