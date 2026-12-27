package com.sparklog.app

import com.sparklog.app.data.local.ActionLogEntity
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.data.model.MasteryLevel
import com.sparklog.app.domain.MasteryCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryCalculatorTest {

    @Test
    fun sparkWithoutProgressStaysInSeed() {
        val pct = MasteryCalculator.computeSuggestedPercent(
            status = ExplorationStatus.SPARK,
            milestones = emptyList(),
            logs = emptyList()
        )
        assertEquals(5, pct)
        assertEquals(MasteryLevel.SEED, MasteryCalculator.masteryLevelFor(pct))
    }

    @Test
    fun activeWithMilestonesAndLogsAdvancesSmoothly() {
        val milestones = listOf(
            MilestoneEntity("m1", "i1", "步骤1", isCompleted = true, createdAt = 1L),
            MilestoneEntity("m2", "i1", "步骤2", isCompleted = true, createdAt = 2L),
            MilestoneEntity("m3", "i1", "步骤3", isCompleted = false, createdAt = 3L),
            MilestoneEntity("m4", "i1", "步骤4", isCompleted = false, createdAt = 4L)
        )
        val logs = listOf(
            ActionLogEntity("l1", "i1", "第一次练习", durationMinutes = 60, createdAt = 10L),
            ActionLogEntity("l2", "i1", "第二次练习", durationMinutes = 60, createdAt = 20L)
        )

        val pct = MasteryCalculator.computeSuggestedPercent(
            status = ExplorationStatus.ACTIVE,
            milestones = milestones,
            logs = logs
        )
        assertTrue("Expected pct between 40 and 65, got $pct", pct in 40..65)
        assertEquals(MasteryLevel.PRACTICING, MasteryCalculator.masteryLevelFor(pct))
    }

    @Test
    fun masteredAlwaysReturnsProficientOrHigher() {
        val pct = MasteryCalculator.computeSuggestedPercent(
            status = ExplorationStatus.MASTERED,
            milestones = emptyList(),
            logs = emptyList()
        )
        assertEquals(95, pct)
        assertEquals(MasteryLevel.MASTERED, MasteryCalculator.masteryLevelFor(pct))
    }

    @Test
    fun manualOverrideTakesPrecedence() {
        val detail = SparkWithDetails(
            item = SparkItemEntity(
                id = "i1",
                title = "手冲咖啡",
                status = ExplorationStatus.ACTIVE.name,
                masteryPercent = 78,
                manualMasteryOverride = true,
                createdAt = 1L,
                updatedAt = 2L
            )
        )
        assertEquals(78, MasteryCalculator.effectiveMasteryPercent(detail))
        assertEquals(MasteryLevel.PROFICIENT, MasteryCalculator.masteryLevelFor(78))
    }
}
