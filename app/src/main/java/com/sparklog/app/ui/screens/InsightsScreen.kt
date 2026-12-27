package com.sparklog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sparklog.app.data.ai.AiJsonParser
import com.sparklog.app.data.ai.GlobalReviewResponse
import com.sparklog.app.data.backup.BackupManager
import com.sparklog.app.data.local.AiAnalysisEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.domain.LocalInsightsSnapshot
import com.sparklog.app.ui.components.ActivityHeatmapGrid
import com.sparklog.app.ui.components.PaperCard
import com.sparklog.app.ui.components.SectionEyebrow
import com.sparklog.app.ui.components.SparkDateFormatters
import com.sparklog.app.ui.components.StatusPill
import com.sparklog.app.ui.components.TagChip
import com.sparklog.app.ui.theme.LocalSparkColors

@Composable
fun InsightsScreen(
    items: List<SparkWithDetails>,
    insights: LocalInsightsSnapshot,
    globalReviews: List<AiAnalysisEntity>,
    hasAiProfile: Boolean,
    isGlobalAiRunning: Boolean,
    onRunGlobalReview: () -> Unit,
    onDeleteReview: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val excludedCount = remember(items) { items.count { it.item.excludeFromGlobalAi } }
    val eligibleCount = items.size - excludedCount

    val parsedReviews = remember(globalReviews) {
        globalReviews.mapNotNull { entity ->
            AiJsonParser.parseGlobalReview(entity.payloadJson).getOrNull()?.let { entity to it }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item(key = "insights_header") {
            Column {
                Text(
                    text = "洞察与复盘",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "离线统计一目了然，大模型按需提供全局探索复盘",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // KPI Grid
        item(key = "insights_kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "启动转化率",
                        value = "${insights.funnel.startConversionRate}%",
                        hint = "已付诸行动 ${insights.funnel.totalCount - insights.funnel.sparkCount}/${insights.funnel.totalCount}",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "行动平均掌握度",
                        value = "${insights.avgActiveMastery}%",
                        hint = "当前 ${insights.funnel.activeCount} 项进行中",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "累计投入时长",
                        value = BackupManager.formatDuration(insights.totalMinutes),
                        hint = "共 ${insights.totalActionLogs} 次行动记录",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "近 12 周活跃",
                        value = "${insights.activeDaysLast12Weeks} 天",
                        hint = "近 14 天记了 ${insights.recent14DaysLogs} 笔",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Global AI Review Trigger & Latest Report
        item(key = "insights_global_ai") {
            PaperCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "AI 全局探索复盘",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (!hasAiProfile) {
                        TextButton(
                            onClick = onGoToSettings,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("去配置 API")
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (excludedCount > 0) {
                        "将基于 $eligibleCount 条公开探索记录生成画像、聚焦诊断与下一步建议（已自动排除 $excludedCount 条隐私屏蔽项）。"
                    } else {
                        "综合全部 $eligibleCount 条探索记录，分析兴趣倾向、开坑聚焦度与当下最值得启动的灵感。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRunGlobalReview,
                    enabled = !isGlobalAiRunning && eligibleCount > 0,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isGlobalAiRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在通读探索手账并生成复盘…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("立即生成全局探索复盘")
                    }
                }
            }
        }

        // Latest + Historical Global AI Reviews
        if (parsedReviews.isNotEmpty()) {
            items(
                items = parsedReviews.take(3),
                key = { "global_ai_${it.first.id}" }
            ) { (entity, report) ->
                GlobalReviewReportCard(
                    report = report,
                    meta = "${entity.providerName} · ${SparkDateFormatters.dateTime(entity.createdAt)}",
                    onDelete = { onDeleteReview(entity.id) },
                    onFindAndOpenSpark = { title ->
                        val matched = items.firstOrNull {
                            it.item.title.equals(title.trim(), ignoreCase = true) ||
                                it.item.title.contains(title.trim(), ignoreCase = true)
                        }
                        if (matched != null) {
                            onOpenItem(matched.item.id)
                        }
                    }
                )
            }
        }

        // Funnel Breakdown
        item(key = "insights_funnel") {
            PaperCard {
                SectionEyebrow(title = "探索转化漏斗")
                Spacer(Modifier.height(12.dp))
                val maxBar = maxOf(1, insights.funnel.totalCount)
                FunnelBarRow("灵感池 · 想试试", insights.funnel.sparkCount, maxBar, LocalSparkColors.current.amber)
                Spacer(Modifier.height(8.dp))
                FunnelBarRow("行动中 · 正在试", insights.funnel.activeCount, maxBar, MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                FunnelBarRow("已掌握 · 成能力", insights.funnel.masteredCount, maxBar, MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                Spacer(Modifier.height(8.dp))
                FunnelBarRow("已沉淀 · 阶段结案", insights.funnel.settledCount, maxBar, LocalSparkColors.current.inkMuted)
            }
        }

        // 12-Week Activity Heatmap
        item(key = "insights_heatmap") {
            PaperCard {
                SectionEyebrow(title = "近 12 周行动热力图")
                Spacer(Modifier.height(12.dp))
                ActivityHeatmapGrid(days = insights.heatmapDays)
            }
        }

        // Category Mastery Distribution
        if (insights.categoryBreakdowns.isNotEmpty()) {
            item(key = "insights_categories") {
                PaperCard {
                    SectionEyebrow(title = "分类掌握分布")
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        insights.categoryBreakdowns.forEach { cat ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${cat.category}（${cat.count} 项）",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "均掌握 ${cat.avgMasteryPercent}% · ${BackupManager.formatDuration(cat.totalMinutes)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = LocalSparkColors.current.inkMuted
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction = (cat.avgMasteryPercent / 100f).coerceIn(0.04f, 1f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stale / Dust-Gathering Alerts
        item(key = "section_stale") {
            SectionEyebrow(title = "积灰提醒（${insights.staleAlerts.size}）")
        }

        if (insights.staleAlerts.isEmpty()) {
            item(key = "stale_none") {
                PaperCard(contentPadding = 14.dp) {
                    Text(
                        text = "当前没有长时间静置的行动项或高心动灵感，节奏保持得很稳。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = insights.staleAlerts,
                key = { "stale_${it.itemId}" }
            ) { alert ->
                PaperCard(
                    onClick = { onOpenItem(alert.itemId) },
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(status = alert.status)
                                TagChip(text = alert.category)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = LocalSparkColors.current.amber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${alert.idleDays} 天未动",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LocalSparkColors.current.amber,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = alert.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = LocalSparkColors.current.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    hint: String,
    modifier: Modifier = Modifier
) {
    PaperCard(modifier = modifier, contentPadding = 14.dp) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = LocalSparkColors.current.inkMuted
        )
    }
}

@Composable
private fun FunnelBarRow(
    label: String,
    count: Int,
    maxCount: Int,
    color: androidx.compose.ui.graphics.Color
) {
    val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = "$count 项",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = ratio.coerceAtLeast(0.05f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun GlobalReviewReportCard(
    report: GlobalReviewResponse,
    meta: String,
    onDelete: () -> Unit,
    onFindAndOpenSpark: (String) -> Unit
) {
    PaperCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TagChip(text = report.personaTitle.ifBlank { "探索复盘报告" }, highlighted = true)
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除报告",
                    tint = LocalSparkColors.current.inkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (report.overviewSummary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = report.overviewSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (report.interestTendency.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "兴趣倾向分析",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = report.interestTendency,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (report.focusDiagnosis.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "聚焦与开坑诊断",
                style = MaterialTheme.typography.labelMedium,
                color = LocalSparkColors.current.amber
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = report.focusDiagnosis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (report.recommendedNextSparkTitle.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                    .padding(12.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "最推荐优先推进",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        TextButton(
                            onClick = { onFindAndOpenSpark(report.recommendedNextSparkTitle) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("查看条目", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        text = report.recommendedNextSparkTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (report.recommendedNextSparkReason.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = report.recommendedNextSparkReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        if (report.weeklyActionPlan.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "本周轻行动建议",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            report.weeklyActionPlan.forEach { step ->
                Text(
                    text = "• $step",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        if (report.gentleReminder.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "“${report.gentleReminder}”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = LocalSparkColors.current.inkMuted
        )
    }
}
