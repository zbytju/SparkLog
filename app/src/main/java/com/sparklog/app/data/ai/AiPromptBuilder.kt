package com.sparklog.app.data.ai

import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.domain.LocalInsightsSnapshot
import com.sparklog.app.domain.MasteryCalculator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object AiPromptBuilder {

    private val shortDate = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    data class PromptPair(
        val system: String,
        val user: String
    )

    fun buildRoadmapPrompt(detail: SparkWithDetails): PromptPair {
        val item = detail.item
        val existingMilestones = detail.sortedMilestones.map { it.title }
        val system = """
            你是「拾趣 SparkLog」的个人探索与技能上手教练。你的风格务实、克制、温和，擅长把一个让人心动的新想法拆解成低阻力、可立即动手的阶段路线图。
            你必须只输出严格合法的 JSON 对象，不要输出任何 Markdown 代码块以外的解释文字。
            JSON 结构必须严格遵守：
            {
              "overview": "一句到两句话说明这项探索的核心路径与乐趣所在",
              "estimatedEffort": "例如：约 6–10 小时可跑通基础上手",
              "firstStep15Min": "今天只需 15 分钟就能完成的零阻力第一步",
              "pitfalls": ["新手常见误区1", "新手常见误区2"],
              "milestones": [
                { "title": "简洁可勾选的里程碑动作（18字内）", "note": "实操提示或验收标准", "stageHint": "萌芽/入门/上手/熟练/精通" }
              ]
            }
            milestones 给出 5 到 7 个由浅入深、具体可验收的步骤。
        """.trimIndent()

        val user = buildString {
            appendLine("请为以下我想尝试的新事物生成一套实用上手路线图：")
            appendLine("- 标题：${item.title}")
            appendLine("- 分类：${item.category}")
            if (item.tagList().isNotEmpty()) appendLine("- 标签：${item.tagList().joinToString("、")}")
            appendLine("- 当前状态：${item.statusEnum.label}")
            appendLine("- 心动指数：${item.excitement}/5")
            appendLine("- 预期门槛：${item.barrierEnum.label}")
            if (item.motivation.isNotBlank()) appendLine("- 为什么想试：${item.motivation}")
            if (item.referenceNotes.isNotBlank()) appendLine("- 已有参考/线索：${item.referenceNotes}")
            if (existingMilestones.isNotEmpty()) {
                appendLine("- 已有里程碑（请尽量补充而非简单重复）：${existingMilestones.joinToString("；")}")
            }
        }
        return PromptPair(system, user)
    }

    fun buildItemDiagnosisPrompt(
        detail: SparkWithDetails,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PromptPair {
        val item = detail.item
        val currentPercent = MasteryCalculator.effectiveMasteryPercent(detail)
        val system = """
            你是「拾趣 SparkLog」的掌握度与行动进度分析师。你需要结合用户的里程碑完成情况、行动日志、投入时长和遇到的卡点，客观、温和且切中要害地评估真实掌握进度，并给出下一步最小可执行动作。
            不要空泛鸡汤，不要指责拖延；如果用户已经体验够了或方向不合适，也可以真诚建议「适合体面沉淀」。
            你必须只输出严格合法的 JSON 对象：
            {
              "estimatedMasteryPercent": 0到100的整数,
              "estimatedStageLabel": "萌芽/入门/上手/熟练/精通 之一",
              "verdictHeadline": "一句话进度总评（24字内）",
              "momentumSummary": "2–3 句分析目前的推进节奏、投入质量与亮点",
              "blockers": ["提炼出的卡点或潜在瓶颈1", "卡点2（如无明显卡点可给1条进阶注意点）"],
              "nextMicroAction": "下一次最推荐执行的 15–30 分钟具体微动作",
              "recommendedPath": "继续推进 / 调整节奏 / 已达掌握 / 适合体面沉淀 四选一",
              "pathReason": "选择该建议方向的简短理由"
            }
        """.trimIndent()

        val user = buildString {
            appendLine("请分析以下探索项目的当前掌握度与行动进度：")
            appendLine("- 标题：${item.title}（${item.category}）")
            appendLine("- 当前状态：${item.statusEnum.label} | 当前记录掌握度：${currentPercent}%（${MasteryCalculator.masteryLevelFor(currentPercent).label}）")
            appendLine("- 心动指数：${item.excitement}/5 | 门槛：${item.barrierEnum.label}")
            if (item.motivation.isNotBlank()) appendLine("- 初衷：${item.motivation}")
            appendLine("- 累计记录：${detail.actionLogs.size} 次行动，共 ${detail.totalMinutes} 分钟")
            appendLine()
            appendLine("里程碑进度（${detail.completedMilestonesCount}/${detail.sortedMilestones.size}）：")
            if (detail.sortedMilestones.isEmpty()) {
                appendLine("（暂无里程碑）")
            } else {
                detail.sortedMilestones.forEach { ms ->
                    val status = if (ms.isCompleted) "已完成" else "未完成"
                    appendLine("- [$status] ${ms.title}${if (ms.note.isNotBlank()) "（${ms.note}）" else ""}")
                }
            }
            appendLine()
            appendLine("最近行动日志（最多 12 条）：")
            val logs = detail.sortedLogs.take(12)
            if (logs.isEmpty()) {
                appendLine("（尚无行动日志）")
            } else {
                logs.forEach { log ->
                    val d = Instant.ofEpochMilli(log.createdAt).atZone(zoneId).format(shortDate)
                    val dur = if (log.durationMinutes > 0) "，耗时 ${log.durationMinutes} 分钟" else ""
                    appendLine("- [$d$dur] ${log.content}")
                    if (log.blocker.isNotBlank()) {
                        appendLine("  卡点：${log.blocker}")
                    }
                }
            }
        }
        return PromptPair(system, user)
    }

    fun buildGlobalReviewPrompt(
        eligibleDetails: List<SparkWithDetails>,
        snapshot: LocalInsightsSnapshot
    ): PromptPair {
        val system = """
            你是「拾趣 SparkLog」的个人好奇心与探索复盘顾问。你将通读用户允许参与分析的全部新事物清单、转化漏斗、近期投入与积灰情况，输出一份洞察敏锐、克制、有温度的结构化探索复盘报告。
            请避免陈词滥调，结合用户真实记录的项目名称与数字给出具体建议。
            你必须只输出严格合法的 JSON 对象：
            {
              "personaTitle": "4–10字的当下探索者画像标签，例如「动手派跨域体验家」",
              "overviewSummary": "2–3 句概括整体探索节奏、转化表现与亮点",
              "interestTendency": "分析用户的兴趣偏好结构（偏重哪些领域、门槛偏好等）",
              "focusDiagnosis": "诊断是否同时开坑过多、是否有三分钟热度或积灰风险，并给具体收敛建议",
              "recommendedNextSparkTitle": "从灵感池或行动中最推荐优先推进的 1 个具体项目标题（如无合适填「维持当前焦点」）",
              "recommendedNextSparkReason": "为什么现在最值得推进它",
              "weeklyActionPlan": ["本周具体行动建议1", "本周具体行动建议2", "本周具体行动建议3"],
              "gentleReminder": "一句克制温暖的收尾提醒（35字内）"
            }
        """.trimIndent()

        val user = buildString {
            appendLine("以下是我的个人探索数据汇总（已自动过滤掉标记为不参与 AI 分析的私密条目）：")
            appendLine("- 总数：${eligibleDetails.size} 项（全量漏斗：灵感池 ${snapshot.funnel.sparkCount} / 行动中 ${snapshot.funnel.activeCount} / 已掌握 ${snapshot.funnel.masteredCount} / 已沉淀 ${snapshot.funnel.settledCount}）")
            appendLine("- 启动转化率：${snapshot.funnel.startConversionRate}% | 行动中平均掌握度：${snapshot.avgActiveMastery}%")
            appendLine("- 累计行动记录：${snapshot.totalActionLogs} 次，总投入 ${snapshot.totalMinutes} 分钟，近 14 天行动 ${snapshot.recent14DaysLogs} 次")
            if (snapshot.staleAlerts.isNotEmpty()) {
                appendLine("- 积灰预警条目：${snapshot.staleAlerts.take(5).joinToString("；") { "${it.title}（${it.idleDays}天未动）" }}")
            }
            appendLine()
            appendLine("参与分析的项目明细（最多 30 项）：")
            eligibleDetails.take(30).forEach { d ->
                val item = d.item
                val pct = MasteryCalculator.effectiveMasteryPercent(d)
                val blockers = d.sortedLogs.mapNotNull { it.blocker.takeIf { b -> b.isNotBlank() } }.take(2)
                appendLine(
                    "- [${item.statusEnum.label}] ${item.title} | 分类:${item.category} | 掌握:${pct}% | 心动:${item.excitement}/5 | 门槛:${item.barrierEnum.shortLabel} | 里程碑:${d.completedMilestonesCount}/${d.milestones.size} | 日志:${d.actionLogs.size}次/${d.totalMinutes}分"
                )
                if (item.motivation.isNotBlank()) {
                    appendLine("  初衷：${item.motivation.take(80)}")
                }
                if (blockers.isNotEmpty()) {
                    appendLine("  近期卡点：${blockers.joinToString("；").take(100)}")
                }
            }
        }
        return PromptPair(system, user)
    }
}
