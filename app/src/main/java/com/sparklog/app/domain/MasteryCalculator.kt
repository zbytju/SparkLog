package com.sparklog.app.domain

import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.data.model.MasteryLevel
import kotlin.math.min
import kotlin.math.roundToInt

object MasteryCalculator {

    /**
     * Computes a reference mastery percentage (0..100) from exploration status,
     * milestone completion ratio, and logged practice effort.
     *
     * Rules:
     * - MASTERED status defaults to at least 90%.
     * - SPARK status with no milestones/logs stays in Seed (5%).
     * - ACTIVE / SETTLED blends milestone progress (up to 70 pts) + action momentum (up to 25 pts) + base 5 pts.
     *   If no milestones exist yet, action logs alone can advance up to 65 pts.
     */
    fun computeSuggestedPercent(
        status: ExplorationStatus,
        milestones: List<MilestoneEntity>,
        logs: List<ActionLogEntity>
    ): Int {
        if (status == ExplorationStatus.MASTERED) {
            return 95
        }
        val completedCount = milestones.count { it.isCompleted }
        val totalMilestones = milestones.size
        val logCount = logs.size
        val totalMinutes = logs.sumOf { it.durationMinutes.coerceAtLeast(0) }

        if (status == ExplorationStatus.SPARK && completedCount == 0 && logCount == 0) {
            return 5
        }

        val actionScore = computeActionMomentumScore(logCount, totalMinutes)

        val raw = if (totalMilestones > 0) {
            val milestoneRatio = completedCount.toDouble() / totalMilestones.toDouble()
            val milestonePts = milestoneRatio * 70.0
            val basePts = if (status == ExplorationStatus.ACTIVE || logCount > 0 || completedCount > 0) 5.0 else 0.0
            (basePts + milestonePts + actionScore * 0.25).roundToInt()
        } else {
            val basePts = if (status == ExplorationStatus.ACTIVE) 10.0 else 5.0
            (basePts + actionScore * 0.55).roundToInt()
        }

        val upperCap = if (status == ExplorationStatus.MASTERED) 100 else 92
        return raw.coerceIn(0, upperCap)
    }

    /**
     * Returns 0..100 momentum score derived from log count and total duration.
     */
    fun computeActionMomentumScore(logCount: Int, totalMinutes: Int): Double {
        if (logCount <= 0 && totalMinutes <= 0) return 0.0
        val countComponent = min(1.0, logCount / 10.0) * 60.0
        val minuteComponent = min(1.0, totalMinutes / 360.0) * 40.0
        return (countComponent + minuteComponent).coerceIn(0.0, 100.0)
    }

    fun effectiveMasteryPercent(detail: SparkWithDetails): Int {
        return if (detail.item.manualMasteryOverride) {
            detail.item.masteryPercent.coerceIn(0, 100)
        } else {
            computeSuggestedPercent(
                status = detail.item.statusEnum,
                milestones = detail.milestones,
                logs = detail.actionLogs
            )
        }
    }

    fun masteryLevelFor(percent: Int): MasteryLevel = MasteryLevel.fromPercent(percent)
}
