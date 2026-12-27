package com.sparklog.app.data.backup

import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.AiAnalysisEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.domain.MasteryCalculator
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable
data class SparkBackupEnvelope(
    val schemaVersion: Int = 1,
    val appName: String = "SparkLog",
    val exportedAt: Long,
    val items: List<SparkItemEntity>,
    val milestones: List<MilestoneEntity>,
    val actionLogs: List<ActionLogEntity>,
    val aiAnalyses: List<AiAnalysisEntity>
)

object BackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /**
     * Exports all exploration records, milestones, action logs, and AI reports.
     * Deliberately excludes SettingsStore / AI API keys to guarantee zero credential leakage.
     */
    fun exportToJson(
        details: List<SparkWithDetails>,
        allAnalyses: List<AiAnalysisEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val items = details.map { it.item }
        val milestones = details.flatMap { it.milestones }
        val logs = details.flatMap { it.actionLogs }
        val validItemIds = items.map { it.id }.toSet()
        val filteredAnalyses = allAnalyses.filter { it.sparkItemId == null || it.sparkItemId in validItemIds }

        val envelope = SparkBackupEnvelope(
            schemaVersion = 1,
            appName = "SparkLog",
            exportedAt = nowMillis,
            items = items,
            milestones = milestones,
            actionLogs = logs,
            aiAnalyses = filteredAnalyses
        )
        return json.encodeToString(envelope)
    }

    fun parseBackupJson(rawJson: String): Result<SparkBackupEnvelope> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "备份文件为空" }
            val envelope = json.decodeFromString<SparkBackupEnvelope>(trimmed)
            require(envelope.schemaVersion >= 1) { "不支持的备份格式版本" }
            // Keep referential integrity for milestones/logs/analyses
            val itemIds = envelope.items.map { it.id }.toSet()
            envelope.copy(
                milestones = envelope.milestones.filter { it.sparkItemId in itemIds },
                actionLogs = envelope.actionLogs.filter { it.sparkItemId in itemIds },
                aiAnalyses = envelope.aiAnalyses.filter { it.sparkItemId == null || it.sparkItemId in itemIds }
            )
        }
    }

    fun exportItemToMarkdown(
        detail: SparkWithDetails,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val item = detail.item
        val percent = MasteryCalculator.effectiveMasteryPercent(detail)
        val level = MasteryCalculator.masteryLevelFor(percent)
        val sb = StringBuilder()

        sb.appendLine("# ${item.title}")
        sb.appendLine()
        sb.appendLine("- **状态**：${item.statusEnum.label}（${item.statusEnum.shortLabel}）")
        sb.appendLine("- **分类**：${item.category}")
        if (item.tagList().isNotEmpty()) {
            sb.appendLine("- **标签**：${item.tagList().joinToString(" / ") { "#$it" }}")
        }
        sb.appendLine("- **掌握进度**：${level.label} · ${percent}%")
        sb.appendLine("- **心动指数**：${"★".repeat(item.excitement.coerceIn(1, 5))}${"☆".repeat(5 - item.excitement.coerceIn(1, 5))}")
        sb.appendLine("- **预期门槛**：${item.barrierEnum.label}")
        if (detail.totalMinutes > 0) {
            sb.appendLine("- **累计投入**：${formatDuration(detail.totalMinutes)}（${detail.actionLogs.size} 次行动记录）")
        }
        sb.appendLine("- **创建时间**：${formatTime(item.createdAt, zoneId)}")
        sb.appendLine()

        if (item.motivation.isNotBlank()) {
            sb.appendLine("## 为什么想试")
            sb.appendLine(item.motivation.trim())
            sb.appendLine()
        }

        if (item.referenceNotes.isNotBlank()) {
            sb.appendLine("## 参考笔记与线索")
            sb.appendLine(item.referenceNotes.trim())
            sb.appendLine()
        }

        if (detail.sortedMilestones.isNotEmpty()) {
            sb.appendLine("## 里程碑清单（${detail.completedMilestonesCount}/${detail.sortedMilestones.size}）")
            detail.sortedMilestones.forEach { ms ->
                val mark = if (ms.isCompleted) "x" else " "
                val noteSuffix = if (ms.note.isNotBlank()) " — ${ms.note}" else ""
                sb.appendLine("- [$mark] ${ms.title}$noteSuffix")
            }
            sb.appendLine()
        }

        if (detail.sortedLogs.isNotEmpty()) {
            sb.appendLine("## 行动记录")
            detail.sortedLogs.forEach { log ->
                val dur = if (log.durationMinutes > 0) " · ${log.durationMinutes} 分钟" else ""
                sb.appendLine("### ${formatTime(log.createdAt, zoneId)}$dur")
                sb.appendLine(log.content.trim())
                if (log.blocker.isNotBlank()) {
                    sb.appendLine("> **卡点 / 疑惑**：${log.blocker.trim()}")
                }
                sb.appendLine()
            }
        }

        if (item.reflectionNote.isNotBlank()) {
            sb.appendLine("## 阶段总结 / 沉淀复盘")
            sb.appendLine(item.reflectionNote.trim())
            sb.appendLine()
        }

        sb.appendLine("---")
        sb.appendLine("*由 拾趣 SparkLog 导出*")
        return sb.toString()
    }

    fun formatDuration(minutes: Int): String {
        if (minutes <= 0) return "0 分钟"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h} 小时 ${m} 分钟"
            h > 0 -> "${h} 小时"
            else -> "${m} 分钟"
        }
    }

    private fun formatTime(epochMillis: Long, zoneId: ZoneId): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(dateFormatter)
    }
}
