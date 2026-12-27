package com.sparklog.app

import com.sparklog.app.data.ai.AiJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiJsonParserTest {

    @Test
    fun stripsThinkTagsMarkdownFencesAndTrailingCommas() {
        val raw = """
            <think>
            先分析用户的探索目标，然后给出 5 个低阻力步骤。
            </think>
            ```json
            {
              "overview": "从基础器具入手，先跑通第一杯稳定萃取。",
              "estimatedEffort": "约 5 小时上手",
              "firstStep15Min": "看一篇 5 分钟三段式注水图解并记录粉水比。",
              "pitfalls": [
                "一开始买太贵器材",
                "同时改动水温与研磨度",
              ],
              "milestones": [
                {
                  "title": "准备基础手冲三件套",
                  "note": "滤杯、手冲壶与电子秤",
                  "stageHint": "萌芽",
                },
                {
                  "title": "完成三次 1:15 稳定出品",
                  "note": "控制总时间在 2 分 15 秒内",
                  "stageHint": "入门"
                },
              ],
            }
            ```
        """.trimIndent()

        val result = AiJsonParser.parseRoadmap(raw)
        assertTrue(result.isSuccess)
        val roadmap = result.getOrThrow()
        assertEquals("约 5 小时上手", roadmap.estimatedEffort)
        assertEquals(2, roadmap.pitfalls.size)
        assertEquals(2, roadmap.milestones.size)
        assertEquals("准备基础手冲三件套", roadmap.milestones.first().title)
    }

    @Test
    fun parsesDiagnosisAndClampsPercentAndEscapesRawNewlines() {
        val raw = """
            这里给出分析结果：
            {
              "estimatedMasteryPercent": 125,
              "estimatedStageLabel": "精通",
              "verdictHeadline": "进步明显，距离稳定上手只差临门一脚",
              "momentumSummary": "最近两周保持了不错节奏，
            每次都有针对性复盘。",
              "blockers": ["尾段水流不稳定"],
              "nextMicroAction": "用冷水练习绕圈注水 10 分钟",
              "recommendedPath": "继续推进",
              "pathReason": "兴趣高且反馈清晰"
            }
        """.trimIndent()

        val res = AiJsonParser.parseItemDiagnosis(raw)
        assertTrue(res.isSuccess)
        val diag = res.getOrThrow()
        assertEquals(100, diag.estimatedMasteryPercent)
        assertEquals("继续推进", diag.recommendedPath)
        assertTrue(diag.momentumSummary.contains("每次都有针对性复盘"))
    }

    @Test
    fun parsesGlobalReviewCleanly() {
        val raw = """
            {
              "personaTitle": "务实派生活探索者",
              "overviewSummary": "你的启动转化率较高，能把灵感落到行动。",
              "interestTendency": "偏爱低中门槛、有即时正反馈的实践技能。",
              "focusDiagnosis": "当前同时进行 2 项节奏健康。",
              "recommendedNextSparkTitle": "胶片街拍",
              "recommendedNextSparkReason": "心动高且周末可随时起步。",
              "weeklyActionPlan": ["本周推进 Rust 30 分钟", "周末拍一组黑白街景"],
              "gentleReminder": "一次点亮一盏灯，就已经很棒。"
            }
        """.trimIndent()

        val res = AiJsonParser.parseGlobalReview(raw)
        assertTrue(res.isSuccess)
        assertEquals("务实派生活探索者", res.getOrThrow().personaTitle)
        assertEquals(2, res.getOrThrow().weeklyActionPlan.size)
    }
}
