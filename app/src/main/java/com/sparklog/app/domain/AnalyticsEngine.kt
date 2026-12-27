package com.sparklog.app.domain

import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.ExplorationStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class FunnelMetrics(
    val totalCount: Int,
    val sparkCount: Int,
    val activeCount: Int,
    val masteredCount: Int,
    val settledCount: Int,
    val startConversionRate: Int, // (active + mastered + settled) / total
    val masteryConversionRate: Int // mastered / (active + mastered + settled)
)

data class CategoryBreakdown(
    val category: String,
    val count: Int,
    val activeCount: Int,
    val masteredCount: Int,
    val avgMasteryPercent: Int,
    val totalMinutes: Int
)

data class HeatmapDay(
    val date: LocalDate,
    val logCount: Int,
    val minutes: Int,
    val intensityLevel: Int // 0..4
)

data class StaleAlert(
    val itemId: String,
    val title: String,
    val category: String,
    val status: ExplorationStatus,
    val idleDays: Int,
    val reason: String
)

data class LocalInsightsSnapshot(
    val funnel: FunnelMetrics,
    val totalActionLogs: Int,
    val totalMinutes: Int,
    val recent14DaysLogs: Int,
    val avgActiveMastery: Int,
    val activeDaysLast12Weeks: Int,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val heatmapDays: List<HeatmapDay>, // 84 days ordered oldest -> today
    val staleAlerts: List<StaleAlert>
)

object AnalyticsEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun compute(
        details: List<SparkWithDetails>,
        staleDaysThreshold: Int = 7,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalInsightsSnapshot {
        val sparkCount = details.count { it.item.statusEnum == ExplorationStatus.SPARK }
        val activeItems = details.filter { it.item.statusEnum == ExplorationStatus.ACTIVE }
        val activeCount = activeItems.size
        val masteredCount = details.count { it.item.statusEnum == ExplorationStatus.MASTERED }
        val settledCount = details.count { it.item.statusEnum == ExplorationStatus.SETTLED }
        val total = details.size
        val startedTotal = activeCount + masteredCount + settledCount

        val startRate = if (total == 0) 0 else ((startedTotal * 100.0) / total).roundToInt()
        val masteryRate = if (startedTotal == 0) 0 else ((masteredCount * 100.0) / startedTotal).roundToInt()

        val allLogs = details.flatMap { it.actionLogs }
        val totalMinutes = allLogs.sumOf { it.durationMinutes.coerceAtLeast(0) }
        val recentCutoff = nowMillis - 14L * DAY_MS
        val recent14DaysLogs = allLogs.count { it.createdAt >= recentCutoff }

        val avgActiveMastery = if (activeItems.isEmpty()) {
            0
        } else {
            activeItems.map { MasteryCalculator.effectiveMasteryPercent(it) }.average().roundToInt()
        }

        val categoryBreakdowns = details
            .groupBy { it.item.category.ifBlank { "其他灵感" } }
            .map { (cat, list) ->
                CategoryBreakdown(
                    category = cat,
                    count = list.size,
                    activeCount = list.count { it.item.statusEnum == ExplorationStatus.ACTIVE },
                    masteredCount = list.count { it.item.statusEnum == ExplorationStatus.MASTERED },
                    avgMasteryPercent = list.map { MasteryCalculator.effectiveMasteryPercent(it) }.average().roundToInt(),
                    totalMinutes = list.sumOf { it.totalMinutes }
                )
            }
            .sortedWith(compareByDescending<CategoryBreakdown> { it.count }.thenByDescending { it.avgMasteryPercent })

        // 12-week (84 days) activity heatmap
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val startDate = today.minusDays(83)
        val logsByDate = allLogs.groupBy { log ->
            Instant.ofEpochMilli(log.createdAt).atZone(zoneId).toLocalDate()
        }

        val heatmapDays = (0L..83L).map { offset ->
            val date = startDate.plusDays(offset)
            val dayLogs = logsByDate[date].orEmpty()
            val mins = dayLogs.sumOf { it.durationMinutes.coerceAtLeast(0) }
            val count = dayLogs.size
            val level = when {
                count == 0 -> 0
                count == 1 && mins < 30 -> 1
                count == 1 || mins < 60 -> 2
                count == 2 || mins < 120 -> 3
                else -> 4
            }
            HeatmapDay(date = date, logCount = count, minutes = mins, intensityLevel = level)
        }
        val activeDaysLast12Weeks = heatmapDays.count { it.logCount > 0 }

        // Stale / dust-gathering alerts
        val alerts = mutableListOf<StaleAlert>()
        val safeThreshold = staleDaysThreshold.coerceAtLeast(1)

        for (detail in details) {
            when (detail.item.statusEnum) {
                ExplorationStatus.ACTIVE -> {
                    val lastTouch = maxOf(
                        detail.lastActionTime ?: 0L,
                        detail.item.startedAt ?: 0L,
                        detail.item.updatedAt
                    )
                    val idleDays = ((nowMillis - lastTouch).coerceAtLeast(0L) / DAY_MS).toInt()
                    if (idleDays >= safeThreshold) {
                        alerts += StaleAlert(
                            itemId = detail.item.id,
                            title = detail.item.title,
                            category = detail.item.category,
                            status = ExplorationStatus.ACTIVE,
                            idleDays = idleDays,
                            reason = "行动中已 $idleDays 天未推进，建议记一步极小动作或重新评估是否沉淀"
                        )
                    }
                }

                ExplorationStatus.SPARK -> {
                    val idleDays = ((nowMillis - detail.item.createdAt).coerceAtLeast(0L) / DAY_MS).toInt()
                    if (detail.item.excitement >= 4 && idleDays >= safeThreshold * 2) {
                        alerts += StaleAlert(
                            itemId = detail.item.id,
                            title = detail.item.title,
                            category = detail.item.category,
                            status = ExplorationStatus.SPARK,
                            idleDays = idleDays,
                            reason = "高心动灵感已静置 $idleDays 天，不妨让 AI 拆一个 15 分钟上手微步骤"
                        )
                    }
                }

                else -> Unit
            }
        }

        val sortedAlerts = alerts.sortedWith(
            compareBy<StaleAlert> { if (it.status == ExplorationStatus.ACTIVE) 0 else 1 }
                .thenByDescending { it.idleDays }
        )

        return LocalInsightsSnapshot(
            funnel = FunnelMetrics(
                totalCount = total,
                sparkCount = sparkCount,
                activeCount = activeCount,
                masteredCount = masteredCount,
                settledCount = settledCount,
                startConversionRate = startRate,
                masteryConversionRate = masteryRate
            ),
            totalActionLogs = allLogs.size,
            totalMinutes = totalMinutes,
            recent14DaysLogs = recent14DaysLogs,
            avgActiveMastery = avgActiveMastery,
            activeDaysLast12Weeks = activeDaysLast12Weeks,
            categoryBreakdowns = categoryBreakdowns,
            heatmapDays = heatmapDays,
            staleAlerts = sortedAlerts
        )
    }
}
