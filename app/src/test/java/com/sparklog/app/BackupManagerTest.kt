package com.sparklog.app

import com.sparklog.app.data.backup.BackupManager
import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.AiAnalysisEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.ExplorationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BackupManagerTest {

    @Test
    fun jsonBackupRoundTripPreservesDataAndNeverContainsSecrets() {
        val item = SparkItemEntity(
            id = "item-1",
            title = "学陶艺拉坯",
            category = "创意手作",
            tags = "手作,周末",
            status = ExplorationStatus.ACTIVE.name,
            motivation = "想亲手做一个顺手的咖啡杯",
            excitement = 5,
            masteryPercent = 42,
            manualMasteryOverride = true,
            createdAt = 1_767_000_000_000L,
            updatedAt = 1_767_050_000_000L
        )
        val ms = MilestoneEntity(
            id = "ms-1",
            sparkItemId = "item-1",
            title = "完成一次定中心练习",
            isCompleted = true,
            createdAt = 1_767_010_000_000L
        )
        val log = ActionLogEntity(
            id = "log-1",
            sparkItemId = "item-1",
            content = "上了第一次体验课，拉出了一个小碗雏形。",
            blocker = "手腕稳度还不够，杯壁厚薄不均。",
            durationMinutes = 90,
            createdAt = 1_767_020_000_000L
        )
        val globalAnalysis = AiAnalysisEntity(
            id = "ai-1",
            sparkItemId = null,
            analysisType = "GLOBAL_REVIEW",
            providerName = "DeepSeek",
            modelName = "deepseek-chat",
            payloadJson = """{"personaTitle":"手作探索家"}""",
            createdAt = 1_767_030_000_000L
        )

        val detail = SparkWithDetails(
            item = item,
            milestones = listOf(ms),
            actionLogs = listOf(log),
            aiAnalyses = emptyList()
        )

        val exported = BackupManager.exportToJson(
            details = listOf(detail),
            allAnalyses = listOf(globalAnalysis),
            nowMillis = 1_767_060_000_000L
        )

        assertFalse(exported.contains("apiKey"))
        assertFalse(exported.contains("sk-"))

        val parsed = BackupManager.parseBackupJson(exported)
        assertTrue(parsed.isSuccess)
        val env = parsed.getOrThrow()
        assertEquals(1, env.items.size)
        assertEquals("学陶艺拉坯", env.items.first().title)
        assertEquals(1, env.milestones.size)
        assertEquals(1, env.actionLogs.size)
        assertEquals(1, env.aiAnalyses.size)

        val md = BackupManager.exportItemToMarkdown(detail, ZoneOffset.UTC)
        assertTrue(md.contains("# 学陶艺拉坯"))
        assertTrue(md.contains("- [x] 完成一次定中心练习"))
        assertTrue(md.contains("卡点 / 疑惑"))
        assertTrue(md.contains("1 小时 30 分钟"))
    }
}
