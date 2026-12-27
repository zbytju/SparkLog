package com.sparklog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sparklog.app.data.ai.AiJsonParser
import com.sparklog.app.data.backup.BackupManager
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.AiAnalysisType
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.LocalInsightsSnapshot
import com.sparklog.app.domain.MasteryCalculator
import com.sparklog.app.ui.components.EmptyEditorialState
import com.sparklog.app.ui.components.ExcitementStars
import com.sparklog.app.ui.components.MasteryProgressTrack
import com.sparklog.app.ui.components.PaperCard
import com.sparklog.app.ui.components.SparkDateFormatters
import com.sparklog.app.ui.components.StatusPill
import com.sparklog.app.ui.components.TagChip
import com.sparklog.app.ui.state.AiTaskBusyState
import com.sparklog.app.ui.theme.LocalSparkColors

@Composable
fun ExploreScreen(
    items: List<SparkWithDetails>,
    insights: LocalInsightsSnapshot,
    staleDaysThreshold: Int,
    aiBusy: AiTaskBusyState,
    onItemClick: (String) -> Unit,
    onQuickCapture: () -> Unit,
    onClearSamples: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedStatus by remember { mutableStateOf<ExplorationStatus?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val hasSamples = remember(items) { items.any { it.item.isSample } }
    val categories = remember(items) {
        items.map { it.item.category }.filter { it.isNotBlank() }.distinct()
    }
    val staleMap = remember(insights) {
        insights.staleAlerts.associateBy { it.itemId }
    }

    val filtered = remember(items, selectedStatus, selectedCategory, query) {
        items.filter { detail ->
            val stMatch = selectedStatus == null || detail.item.statusEnum == selectedStatus
            val catMatch = selectedCategory == null || detail.item.category == selectedCategory
            val q = query.trim()
            val qMatch = q.isEmpty() ||
                detail.item.title.contains(q, ignoreCase = true) ||
                detail.item.category.contains(q, ignoreCase = true) ||
                detail.item.tags.contains(q, ignoreCase = true) ||
                detail.item.motivation.contains(q, ignoreCase = true)
            stMatch && catMatch && qMatch
        }.sortedWith(
            compareBy<SparkWithDetails> {
                when (it.item.statusEnum) {
                    ExplorationStatus.ACTIVE -> 0
                    ExplorationStatus.SPARK -> 1
                    ExplorationStatus.MASTERED -> 2
                    ExplorationStatus.SETTLED -> 3
                }
            }.thenByDescending { it.item.updatedAt }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editorial Masthead
        item(key = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "拾趣",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "记下心动的微光，看清每一步成长",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    }) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "搜索"
                        )
                    }
                }

                if (searchOpen) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索新事物标题、标签、初衷…") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Compact editorial funnel strip
                PaperCard(
                    contentPadding = 14.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FunnelMiniStat("灵感池", insights.funnel.sparkCount, ExplorationStatus.SPARK, selectedStatus) {
                            selectedStatus = if (selectedStatus == ExplorationStatus.SPARK) null else ExplorationStatus.SPARK
                        }
                        FunnelMiniStat("行动中", insights.funnel.activeCount, ExplorationStatus.ACTIVE, selectedStatus) {
                            selectedStatus = if (selectedStatus == ExplorationStatus.ACTIVE) null else ExplorationStatus.ACTIVE
                        }
                        FunnelMiniStat("已掌握", insights.funnel.masteredCount, ExplorationStatus.MASTERED, selectedStatus) {
                            selectedStatus = if (selectedStatus == ExplorationStatus.MASTERED) null else ExplorationStatus.MASTERED
                        }
                        FunnelMiniStat("已沉淀", insights.funnel.settledCount, ExplorationStatus.SETTLED, selectedStatus) {
                            selectedStatus = if (selectedStatus == ExplorationStatus.SETTLED) null else ExplorationStatus.SETTLED
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Status & Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStatus == null && selectedCategory == null,
                        onClick = {
                            selectedStatus = null
                            selectedCategory = null
                        },
                        label = { Text("全部 (${items.size})") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        // Starter sample banner
        if (hasSamples) {
            item(key = "sample_banner") {
                PaperCard(
                    contentPadding = 12.dp,
                    containerColor = LocalSparkColors.current.amberContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LocalSparkColors.current.onAmberContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "当前包含示范卡片，熟悉玩法后可随时一键清除",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalSparkColors.current.onAmberContainer
                            )
                        }
                        TextButton(onClick = onClearSamples) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("清除示例")
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty_state") {
                EmptyEditorialState(
                    title = if (items.isEmpty()) "灵感池还是空的" else "当前筛选下暂无条目",
                    subtitle = if (items.isEmpty()) {
                        "突然觉得某项技能或体验很有意思？点击下方按钮，3 秒记入你的探索手账。"
                    } else {
                        "可以切换其他状态、清空搜索关键词，或直接记一条新灵感。"
                    },
                    action = {
                        Button(
                            onClick = onQuickCapture,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("记一条新灵感")
                        }
                    }
                )
            }
        } else {
            items(
                items = filtered,
                key = { "spark_${it.item.id}" }
            ) { detail ->
                val staleAlert = staleMap[detail.item.id]
                SparkExploreCard(
                    detail = detail,
                    staleIdleDays = staleAlert?.idleDays,
                    staleThreshold = staleDaysThreshold,
                    isAnalyzing = aiBusy.isItemAnalyzing(detail.item.id),
                    onClick = { onItemClick(detail.item.id) }
                )
            }
        }
    }
}

@Composable
private fun FunnelMiniStat(
    label: String,
    count: Int,
    status: ExplorationStatus,
    selectedStatus: ExplorationStatus?,
    onClick: () -> Unit
) {
    val isSelected = selectedStatus == status
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SparkExploreCard(
    detail: SparkWithDetails,
    staleIdleDays: Int?,
    staleThreshold: Int,
    isAnalyzing: Boolean,
    onClick: () -> Unit
) {
    val item = detail.item
    val percent = remember(detail) { MasteryCalculator.effectiveMasteryPercent(detail) }
    val level = remember(percent) { MasteryCalculator.masteryLevelFor(percent) }
    val latestAiTeaser = remember(detail.aiAnalyses) {
        val latestDiag = detail.aiAnalyses
            .filter { it.analysisType == AiAnalysisType.ITEM_DIAGNOSIS.name }
            .maxByOrNull { it.createdAt }
            ?.let { AiJsonParser.parseItemDiagnosis(it.payloadJson).getOrNull() }
        if (latestDiag != null) {
            latestDiag.verdictHeadline.ifBlank { latestDiag.nextMicroAction }
        } else {
            val latestRoad = detail.aiAnalyses
                .filter { it.analysisType == AiAnalysisType.ITEM_ROADMAP.name }
                .maxByOrNull { it.createdAt }
                ?.let { AiJsonParser.parseRoadmap(it.payloadJson).getOrNull() }
            latestRoad?.firstStep15Min?.ifBlank { latestRoad.overview }.orEmpty()
        }
    }

    PaperCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(status = item.statusEnum)
                TagChip(text = item.category)
                if (item.isSample) {
                    TagChip(text = "示例", highlighted = false)
                }
            }
            ExcitementStars(rating = item.excitement, starSize = 13.dp)
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (item.motivation.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.motivation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(12.dp))

        MasteryProgressTrack(
            percent = percent,
            level = level,
            compact = true
        )

        if (isAnalyzing) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "AI 正在自动分析这张卡片…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (latestAiTeaser.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = latestAiTeaser,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val milestoneSummary = if (detail.milestones.isEmpty()) {
                "待拆里程碑"
            } else {
                "里程碑 ${detail.completedMilestonesCount}/${detail.milestones.size}"
            }
            val logSummary = if (detail.actionLogs.isEmpty()) {
                "暂无行动"
            } else if (detail.totalMinutes > 0) {
                "${detail.actionLogs.size} 次 · ${BackupManager.formatDuration(detail.totalMinutes)}"
            } else {
                "${detail.actionLogs.size} 次行动"
            }
            Text(
                text = "$milestoneSummary  ·  $logSummary",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = LocalSparkColors.current.inkMuted
            )

            if (staleIdleDays != null && staleIdleDays >= staleThreshold && item.statusEnum == ExplorationStatus.ACTIVE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = LocalSparkColors.current.amber,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${staleIdleDays}天未动",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalSparkColors.current.amber,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Text(
                    text = SparkDateFormatters.relativeDays(item.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalSparkColors.current.inkMuted
                )
            }
        }
    }
}
