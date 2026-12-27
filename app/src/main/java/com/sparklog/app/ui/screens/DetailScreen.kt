package com.sparklog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sparklog.app.data.ai.AiJsonParser
import com.sparklog.app.data.ai.ItemDiagnosisResponse
import com.sparklog.app.data.ai.RoadmapMilestoneDto
import com.sparklog.app.data.ai.RoadmapResponse
import com.sparklog.app.data.backup.BackupManager
import com.sparklog.app.data.local.DraftStore
import com.sparklog.app.data.local.MilestoneEntity
import com.sparklog.app.data.local.SparkWithDetails
import com.sparklog.app.data.model.AiAnalysisType
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.data.model.MasteryLevel
import com.sparklog.app.domain.MasteryCalculator
import com.sparklog.app.ui.components.ActionLogSheet
import com.sparklog.app.ui.components.AddMilestoneDialog
import com.sparklog.app.ui.components.ExcitementStars
import com.sparklog.app.ui.components.MasteryProgressTrack
import com.sparklog.app.ui.components.PaperCard
import com.sparklog.app.ui.components.SectionEyebrow
import com.sparklog.app.ui.components.SparkDateFormatters
import com.sparklog.app.ui.components.StatusPill
import com.sparklog.app.ui.components.StatusReflectionDialog
import com.sparklog.app.ui.components.TagChip
import com.sparklog.app.ui.state.AiTaskBusyState
import com.sparklog.app.ui.theme.LocalSparkColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    detail: SparkWithDetails,
    draftStore: DraftStore,
    hasAiProfile: Boolean,
    aiBusy: AiTaskBusyState,
    onDraftSavedToast: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExportMarkdown: () -> Unit,
    onUpdateStatus: (ExplorationStatus, String?) -> Unit,
    onUpdateMastery: (Int, Boolean, Boolean) -> Unit,
    onToggleExcludeGlobalAi: (Boolean) -> Unit,
    onAddMilestone: (String, String) -> Unit,
    onImportAiMilestones: (List<RoadmapMilestoneDto>) -> Unit,
    onToggleMilestone: (MilestoneEntity) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onAddActionLog: (String, String, Int) -> Unit,
    onDeleteActionLog: (String) -> Unit,
    onGenerateRoadmap: () -> Unit,
    onGenerateDiagnosis: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val item = detail.item
    val effectivePercent = remember(detail) { MasteryCalculator.effectiveMasteryPercent(detail) }
    val masteryLevel = remember(effectivePercent) { MasteryCalculator.masteryLevelFor(effectivePercent) }

    var showAddMilestone by remember { mutableStateOf(false) }
    var showAddLog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingStatusDialog by remember { mutableStateOf<ExplorationStatus?>(null) }
    var sliderDraft by remember(item.id, effectivePercent) { mutableFloatStateOf(effectivePercent.toFloat()) }

    val latestRoadmapEntity = remember(detail.aiAnalyses) {
        detail.aiAnalyses
            .filter { it.analysisType == AiAnalysisType.ITEM_ROADMAP.name }
            .maxByOrNull { it.createdAt }
    }
    val latestRoadmap = remember(latestRoadmapEntity?.id) {
        latestRoadmapEntity?.let { AiJsonParser.parseRoadmap(it.payloadJson).getOrNull() }
    }

    val latestDiagnosisEntity = remember(detail.aiAnalyses) {
        detail.aiAnalyses
            .filter { it.analysisType == AiAnalysisType.ITEM_DIAGNOSIS.name }
            .maxByOrNull { it.createdAt }
    }
    val latestDiagnosis = remember(latestDiagnosisEntity?.id) {
        latestDiagnosisEntity?.let { AiJsonParser.parseItemDiagnosis(it.payloadJson).getOrNull() }
    }

    val isRoadmapBusy = aiBusy.isRoadmapBusy(item.id)
    val isDiagnosisBusy = aiBusy.isDiagnosisBusy(item.id)

    if (showAddLog) {
        ActionLogSheet(
            itemId = item.id,
            itemTitle = item.title,
            draftStore = draftStore,
            onDraftSavedToast = onDraftSavedToast,
            onDismiss = { showAddLog = false },
            onSave = { content, blocker, mins ->
                onAddActionLog(content, blocker, mins)
                showAddLog = false
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onExportMarkdown) {
                        Icon(Icons.Rounded.IosShare, contentDescription = "导出 Markdown")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "编辑")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "删除",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Editorial Header Card
            item(key = "detail_hero") {
                PaperCard {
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
                            TagChip(text = item.barrierEnum.shortLabel)
                            if (item.excludeFromGlobalAi) {
                                TagChip(text = "不参与全局AI")
                            }
                        }
                        ExcitementStars(rating = item.excitement, starSize = 15.dp)
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (item.tagList().isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.tagList().forEach { tag ->
                                TagChip(text = "#$tag")
                            }
                        }
                    }

                    if (item.motivation.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "初衷",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalSparkColors.current.inkMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.motivation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (item.referenceNotes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "参考线索与笔记",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalSparkColors.current.inkMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.referenceNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (item.reflectionNote.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "阶段总结 / 沉淀复盘",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.reflectionNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = LocalSparkColors.current.hairline)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "切换探索阶段",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExplorationStatus.entries.forEach { st ->
                            FilterChip(
                                selected = item.statusEnum == st,
                                onClick = {
                                    if (st != item.statusEnum) {
                                        if (st == ExplorationStatus.MASTERED || st == ExplorationStatus.SETTLED) {
                                            pendingStatusDialog = st
                                        } else {
                                            onUpdateStatus(st, null)
                                        }
                                    }
                                },
                                label = { Text(st.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleExcludeGlobalAi(!item.excludeFromGlobalAi) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (item.excludeFromGlobalAi) MaterialTheme.colorScheme.primary else LocalSparkColors.current.inkMuted
                        )
                        Text(
                            text = if (item.excludeFromGlobalAi) {
                                "隐私保护已开：不参与全局 AI 复盘（点击切换）"
                            } else {
                                "允许参与全局 AI 探索复盘（点击可屏蔽此条）"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalSparkColors.current.inkMuted
                        )
                    }
                }
            }

            // 2. Mastery 5-Tier Control Card
            item(key = "detail_mastery") {
                PaperCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "掌握度阶梯",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (item.manualMasteryOverride) {
                            TextButton(
                                onClick = { onUpdateMastery(effectivePercent, false, true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("恢复自动估算", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Text(
                                text = "按里程碑与行动自动估算",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalSparkColors.current.inkMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    MasteryProgressTrack(
                        percent = sliderDraft.roundToInt(),
                        level = MasteryLevel.fromPercent(sliderDraft.roundToInt())
                    )

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = masteryLevel.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    // 5-tier quick pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MasteryLevel.entries.forEach { lvl ->
                            val active = lvl == MasteryLevel.fromPercent(sliderDraft.roundToInt())
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        sliderDraft = lvl.defaultPercent.toFloat()
                                        onUpdateMastery(lvl.defaultPercent, true, true)
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lvl.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Slider(
                        value = sliderDraft,
                        onValueChange = { sliderDraft = it },
                        onValueChangeFinished = {
                            onUpdateMastery(sliderDraft.roundToInt(), true, true)
                        },
                        valueRange = 0f..100f
                    )
                }
            }

            // 3. AI Structured Assistant Section
            item(key = "detail_ai_actions") {
                PaperCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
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
                                text = "AI 探索助手",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (!hasAiProfile) {
                            TextButton(
                                onClick = onGoToSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("去配置 API", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "每次新增或修改卡片会自动调用已配置的大模型更新分析，也可随时手动重新生成。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onGenerateRoadmap,
                            enabled = !isRoadmapBusy && !isDiagnosisBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            if (isRoadmapBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("拆解中…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("生成路线图", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        OutlinedButton(
                            onClick = onGenerateDiagnosis,
                            enabled = !isRoadmapBusy && !isDiagnosisBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            if (isDiagnosisBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("诊断中…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("掌握度诊断", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // AI Diagnosis Structured Card (if exists)
            if (latestDiagnosis != null && latestDiagnosisEntity != null) {
                item(key = "ai_diag_${latestDiagnosisEntity.id}") {
                    AiDiagnosisCard(
                        diagnosis = latestDiagnosis,
                        metaText = "${latestDiagnosisEntity.providerName} · ${SparkDateFormatters.dateTime(latestDiagnosisEntity.createdAt)}",
                        onApplyMastery = { pct ->
                            sliderDraft = pct.toFloat()
                            onUpdateMastery(pct, true, false)
                        }
                    )
                }
            }

            // AI Roadmap Structured Card (if exists)
            if (latestRoadmap != null && latestRoadmapEntity != null) {
                item(key = "ai_road_${latestRoadmapEntity.id}") {
                    AiRoadmapCard(
                        roadmap = latestRoadmap,
                        metaText = "${latestRoadmapEntity.providerName} · ${SparkDateFormatters.dateTime(latestRoadmapEntity.createdAt)}",
                        onImportSelected = onImportAiMilestones
                    )
                }
            }

            // 4. Milestones Checklist Section
            item(key = "section_milestones") {
                SectionEyebrow(
                    title = "里程碑清单（${detail.completedMilestonesCount}/${detail.sortedMilestones.size}）",
                    trailing = {
                        TextButton(onClick = { showAddMilestone = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加步骤")
                        }
                    }
                )
            }

            if (detail.sortedMilestones.isEmpty()) {
                item(key = "ms_empty") {
                    PaperCard(contentPadding = 14.dp) {
                        Text(
                            text = "还没有拆解里程碑。你可以手动添加 3~5 个关键步骤，或者点上方「生成路线图」让 AI 帮你起草后一键导入。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = detail.sortedMilestones,
                    key = { "ms_${it.id}" }
                ) { ms ->
                    PaperCard(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            IconButton(
                                onClick = { onToggleMilestone(ms) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (ms.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "切换完成状态",
                                    tint = if (ms.isCompleted) MaterialTheme.colorScheme.primary else LocalSparkColors.current.inkMuted
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ms.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            textDecoration = if (ms.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (ms.isCompleted) LocalSparkColors.current.inkMuted else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ms.isAiGenerated) {
                                        TagChip(text = "AI", highlighted = true)
                                    }
                                }
                                if (ms.note.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = ms.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteMilestone(ms.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除里程碑",
                                    tint = LocalSparkColors.current.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Action Logs Timeline
            item(key = "section_logs") {
                Spacer(Modifier.height(4.dp))
                SectionEyebrow(
                    title = "行动日志（${detail.actionLogs.size} 次 · ${BackupManager.formatDuration(detail.totalMinutes)}）",
                    trailing = {
                        TextButton(onClick = { showAddLog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("记一笔")
                        }
                    }
                )
            }

            if (detail.sortedLogs.isEmpty()) {
                item(key = "log_empty") {
                    PaperCard(contentPadding = 14.dp) {
                        Text(
                            text = "每次练习、试水或遇到卡点都可以随手记一笔。积累几条后，本地热力图和 AI 掌握度诊断会越来越准确。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = detail.sortedLogs,
                    key = { "log_${it.id}" }
                ) { log ->
                    PaperCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = SparkDateFormatters.dateTime(log.createdAt),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = LocalSparkColors.current.inkMuted
                                )
                                if (log.durationMinutes > 0) {
                                    TagChip(text = "${log.durationMinutes} 分钟", highlighted = true)
                                }
                            }
                            IconButton(
                                onClick = { onDeleteActionLog(log.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除日志",
                                    tint = LocalSparkColors.current.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = log.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (log.blocker.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LocalSparkColors.current.amberContainer.copy(alpha = 0.7f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = LocalSparkColors.current.onAmberContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "卡点：${log.blocker}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalSparkColors.current.onAmberContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMilestone) {
        AddMilestoneDialog(
            itemId = item.id,
            draftStore = draftStore,
            onDraftSavedToast = onDraftSavedToast,
            onDismiss = { showAddMilestone = false },
            onAdd = { t, n ->
                onAddMilestone(t, n)
                showAddMilestone = false
            }
        )
    }

    pendingStatusDialog?.let { target ->
        StatusReflectionDialog(
            itemId = item.id,
            targetStatus = target,
            initialReflection = item.reflectionNote,
            draftStore = draftStore,
            onDraftSavedToast = onDraftSavedToast,
            onDismiss = { pendingStatusDialog = null },
            onConfirm = { note ->
                onUpdateStatus(target, note)
                pendingStatusDialog = null
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条探索记录？") },
            text = { Text("将同时删除「${item.title}」下的所有里程碑、行动日志与 AI 报告，此操作不可撤销。") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun AiDiagnosisCard(
    diagnosis: ItemDiagnosisResponse,
    metaText: String,
    onApplyMastery: (Int) -> Unit
) {
    PaperCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TagChip(text = "AI 掌握度诊断", highlighted = true)
                TagChip(text = diagnosis.recommendedPath)
            }
            Text(
                text = "${diagnosis.estimatedStageLabel} · ${diagnosis.estimatedMasteryPercent}%",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(10.dp))

        if (diagnosis.verdictHeadline.isNotBlank()) {
            Text(
                text = diagnosis.verdictHeadline,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
        }

        if (diagnosis.momentumSummary.isNotBlank()) {
            Text(
                text = diagnosis.momentumSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
        }

        if (diagnosis.blockers.isNotEmpty()) {
            Text(
                text = "诊断卡点与注意点",
                style = MaterialTheme.typography.labelMedium,
                color = LocalSparkColors.current.amber
            )
            Spacer(Modifier.height(4.dp))
            diagnosis.blockers.forEach { b ->
                Text(
                    text = "• $b",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (diagnosis.nextMicroAction.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "下一步最小可执行动作",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = diagnosis.nextMicroAction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (diagnosis.pathReason.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "方向建议（${diagnosis.recommendedPath}）：${diagnosis.pathReason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall,
                color = LocalSparkColors.current.inkMuted
            )
            TextButton(
                onClick = { onApplyMastery(diagnosis.estimatedMasteryPercent) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text("采纳此掌握度", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AiRoadmapCard(
    roadmap: RoadmapResponse,
    metaText: String,
    onImportSelected: (List<RoadmapMilestoneDto>) -> Unit
) {
    var selectedIndices by remember(roadmap) {
        mutableStateOf(roadmap.milestones.indices.toSet())
    }

    PaperCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TagChip(text = "AI 上手路线图", highlighted = true)
            if (roadmap.estimatedEffort.isNotBlank()) {
                Text(
                    text = roadmap.estimatedEffort,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (roadmap.overview.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = roadmap.overview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (roadmap.firstStep15Min.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LocalSparkColors.current.amberContainer.copy(alpha = 0.65f))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "今天 15 分钟零阻力起步",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalSparkColors.current.onAmberContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = roadmap.firstStep15Min,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalSparkColors.current.onAmberContainer
                    )
                }
            }
        }

        if (roadmap.milestones.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "推荐里程碑（可勾选一键导入）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            roadmap.milestones.forEachIndexed { idx, ms ->
                val checked = idx in selectedIndices
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedIndices = if (checked) selectedIndices - idx else selectedIndices + idx
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selectedIndices = if (isChecked) selectedIndices + idx else selectedIndices - idx
                        },
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ms.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (ms.stageHint.isNotBlank()) {
                                TagChip(text = ms.stageHint)
                            }
                        }
                        if (ms.note.isNotBlank()) {
                            Text(
                                text = ms.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val chosen = roadmap.milestones.filterIndexed { i, _ -> i in selectedIndices }
                    onImportSelected(chosen)
                },
                enabled = selectedIndices.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("一键导入选中的 ${selectedIndices.size} 个里程碑")
            }
        }

        if (roadmap.pitfalls.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "避坑提醒",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            roadmap.pitfalls.forEach { p ->
                Text(
                    text = "• $p",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = metaText,
            style = MaterialTheme.typography.labelSmall,
            color = LocalSparkColors.current.inkMuted
        )
    }
}
