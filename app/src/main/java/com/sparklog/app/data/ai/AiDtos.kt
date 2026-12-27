package com.sparklog.app.data.ai

import kotlinx.serialization.Serializable

@Serializable
data class RoadmapMilestoneDto(
    val title: String = "",
    val note: String = "",
    val stageHint: String = ""
)

@Serializable
data class RoadmapResponse(
    val overview: String = "",
    val estimatedEffort: String = "",
    val firstStep15Min: String = "",
    val pitfalls: List<String> = emptyList(),
    val milestones: List<RoadmapMilestoneDto> = emptyList()
)

@Serializable
data class ItemDiagnosisResponse(
    val estimatedMasteryPercent: Int = 0,
    val estimatedStageLabel: String = "萌芽",
    val verdictHeadline: String = "",
    val momentumSummary: String = "",
    val blockers: List<String> = emptyList(),
    val nextMicroAction: String = "",
    val recommendedPath: String = "继续推进",
    val pathReason: String = ""
)

@Serializable
data class GlobalReviewResponse(
    val personaTitle: String = "",
    val overviewSummary: String = "",
    val interestTendency: String = "",
    val focusDiagnosis: String = "",
    val recommendedNextSparkTitle: String = "",
    val recommendedNextSparkReason: String = "",
    val weeklyActionPlan: List<String> = emptyList(),
    val gentleReminder: String = ""
)
