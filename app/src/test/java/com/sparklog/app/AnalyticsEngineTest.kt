package com.sparklog.app

import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.AnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AnalyticsEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun computesFunnelHeatmapAndStaleAlertsAccurately() {
        val now = 1_767_000_000_000L
        val activeFresh = SparkWithDetails(
            item = SparkItemEntity(
                id = "a1",
                title = "手冲咖啡",
                category = "生活体验",
                status = ExplorationStatus.ACTIVE.name,
                masteryPercent = 60,
                manualMasteryOverride = true,
                createdAt = now - 10 * dayMs,
                updatedAt = now - 1 * dayMs,
                startedAt = now - 8 * dayMs
            ),
            actionLogs = listOf(
                ActionLogEntity("l1", "a1", "试了一支日晒豆", durationMinutes = 40, createdAt = now - 1 * dayMs),
                ActionLogEntity("l2", "a1", "调整研磨度", durationMinutes = 30, createdAt = now)
            )
        )

        val activeStale = SparkWithDetails(
            item = SparkItemEntity(
                id = "a2",
                title = "Rust 入门",
                category = "技术探索",
                status = ExplorationStatus.ACTIVE.name,
                masteryPercent = 30,
                manualMasteryOverride = true,
                createdAt = now - 25 * dayMs,
                updatedAt = now - 10 * dayMs,
                startedAt = now - 20 * dayMs
            ),
            actionLogs = listOf(
                ActionLogEntity("l3", "a2", "看完了所有权章节", durationMinutes = 50, createdAt = now - 10 * dayMs)
            )
        )

        val highExcitementStaleSpark = SparkWithDetails(
            item = SparkItemEntity(
                id = "s1",
                title = "胶片街拍",
                category = "创意手作",
                status = ExplorationStatus.SPARK.name,
                excitement = 5,
                createdAt = now - 20 * dayMs,
                updatedAt = now - 20 * dayMs
            )
        )

        val mastered = SparkWithDetails(
            item = SparkItemEntity(
                id = "m1",
                title = "居家拉花",
                category = "生活体验",
                status = ExplorationStatus.MASTERED.name,
                masteryPercent = 95,
                manualMasteryOverride = true,
                createdAt = now - 40 * dayMs,
                updatedAt = now - 3 * dayMs
            )
        )

        val snapshot = AnalyticsEngine.compute(
            details = listOf(activeFresh, activeStale, highExcitementStaleSpark, mastered),
            staleDaysThreshold = 7,
            nowMillis = now,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(4, snapshot.funnel.totalCount)
        assertEquals(1, snapshot.funnel.sparkCount)
        assertEquals(2, snapshot.funnel.activeCount)
        assertEquals(1, snapshot.funnel.masteredCount)
        assertEquals(75, snapshot.funnel.startConversionRate)
        assertEquals(33, snapshot.funnel.masteryConversionRate)
        assertEquals(45, snapshot.avgActiveMastery)
        assertEquals(120, snapshot.totalMinutes)
        assertEquals(84, snapshot.heatmapDays.size)
        assertEquals(3, snapshot.activeDaysLast12Weeks)

        // Stale alerts should contain activeStale first, then highExcitementStaleSpark
        assertEquals(2, snapshot.staleAlerts.size)
        assertEquals("a2", snapshot.staleAlerts[0].itemId)
        assertEquals("s1", snapshot.staleAlerts[1].itemId)
        assertTrue(snapshot.categoryBreakdowns.any { it.category == "生活体验" && it.count == 2 })
    }
}
