package com.sparklog.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sparklog.app.data.local.ActionLogDraft
import com.sparklog.app.data.local.DraftStore
import com.sparklog.app.data.local.MilestoneDraft
import com.sparklog.app.data.local.ReflectionDraft
import com.sparklog.app.data.local.SparkItemDraft
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.model.EntryBarrier
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.data.model.SparkCategories
import com.sparklog.app.ui.theme.LocalSparkColors

@Composable
fun DraftRestoredBanner(
    text: String,
    resetLabel: String,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LocalSparkColors.current.amberContainer.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = LocalSparkColors.current.onAmberContainer,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onReset,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(resetLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * Full-screen editor for creating or editing a Spark item.
 * Never uses a swipe-to-dismiss bottom sheet so vertical scrolling never conflicts with dismissal.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCaptureSheet(
    editingItem: SparkItemEntity? = null,
    draftStore: DraftStore,
    onDraftSavedToast: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: String,
        tags: String,
        status: ExplorationStatus,
        motivation: String,
        excitement: Int,
        barrier: EntryBarrier,
        referenceNotes: String,
        excludeFromGlobalAi: Boolean
    ) -> Unit
) {
    val savedDraft = remember(editingItem?.id) { draftStore.loadItemDraft(editingItem?.id) }

    var restoredFromDraft by remember(editingItem?.id) { mutableStateOf(savedDraft != null) }
    var title by remember(editingItem?.id) {
        mutableStateOf(savedDraft?.title ?: editingItem?.title.orEmpty())
    }
    var category by remember(editingItem?.id) {
        mutableStateOf(
            savedDraft?.category?.takeIf { it.isNotBlank() }
                ?: editingItem?.category
                ?: SparkCategories.defaults.first()
        )
    }
    var status by remember(editingItem?.id) {
        mutableStateOf(
            savedDraft?.statusName?.takeIf { it.isNotBlank() }?.let { ExplorationStatus.fromName(it) }
                ?: editingItem?.statusEnum
                ?: ExplorationStatus.SPARK
        )
    }
    var showAdvanced by remember(editingItem?.id) {
        mutableStateOf(
            savedDraft?.showAdvanced
                ?: (editingItem != null)
        )
    }

    var motivation by remember(editingItem?.id) {
        mutableStateOf(savedDraft?.motivation ?: editingItem?.motivation.orEmpty())
    }
    var excitement by remember(editingItem?.id) {
        mutableIntStateOf(savedDraft?.excitement ?: editingItem?.excitement ?: 4)
    }
    var barrier by remember(editingItem?.id) {
        mutableStateOf(
            savedDraft?.barrierName?.takeIf { it.isNotBlank() }?.let { EntryBarrier.fromName(it) }
                ?: editingItem?.barrierEnum
                ?: EntryBarrier.LOW
        )
    }
    var tags by remember(editingItem?.id) {
        mutableStateOf(savedDraft?.tags ?: editingItem?.tags.orEmpty())
    }
    var referenceNotes by remember(editingItem?.id) {
        mutableStateOf(savedDraft?.referenceNotes ?: editingItem?.referenceNotes.orEmpty())
    }
    var excludeFromGlobalAi by remember(editingItem?.id) {
        mutableStateOf(savedDraft?.excludeFromGlobalAi ?: editingItem?.excludeFromGlobalAi ?: false)
    }

    fun buildCurrentDraft(): SparkItemDraft = SparkItemDraft(
        title = title,
        category = category,
        tags = tags,
        statusName = status.name,
        motivation = motivation,
        excitement = excitement,
        barrierName = barrier.name,
        referenceNotes = referenceNotes,
        excludeFromGlobalAi = excludeFromGlobalAi,
        showAdvanced = showAdvanced,
        updatedAt = System.currentTimeMillis()
    )

    fun hasChangesToPreserve(): Boolean {
        val current = buildCurrentDraft()
        return if (editingItem == null) {
            current.hasMeaningfulContent()
        } else {
            title != editingItem.title ||
                category != editingItem.category ||
                tags != editingItem.tags ||
                status != editingItem.statusEnum ||
                motivation != editingItem.motivation ||
                excitement != editingItem.excitement ||
                barrier != editingItem.barrierEnum ||
                referenceNotes != editingItem.referenceNotes ||
                excludeFromGlobalAi != editingItem.excludeFromGlobalAi
        }
    }

    LaunchedEffect(
        title, category, status, showAdvanced, motivation,
        excitement, barrier, tags, referenceNotes, excludeFromGlobalAi
    ) {
        if (hasChangesToPreserve()) {
            draftStore.saveItemDraft(editingItem?.id, buildCurrentDraft())
        } else {
            draftStore.clearItemDraft(editingItem?.id)
        }
    }

    fun handleBackPreservingDraft() {
        if (hasChangesToPreserve()) {
            draftStore.saveItemDraft(editingItem?.id, buildCurrentDraft())
            onDraftSavedToast()
        }
        onDismiss()
    }

    fun submitSave() {
        if (title.isBlank()) return
        draftStore.clearItemDraft(editingItem?.id)
        onSave(
            title,
            category,
            tags,
            status,
            motivation,
            excitement,
            barrier,
            referenceNotes,
            excludeFromGlobalAi
        )
    }

    BackHandler { handleBackPreservingDraft() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (editingItem == null) "记一条新事物" else "编辑探索条目",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBackPreservingDraft() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回并暂存")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { submitSave() },
                        enabled = title.isNotBlank()
                    ) {
                        Text(if (editingItem == null) "保存" else "保存修改")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = LocalSparkColors.current.hairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handleBackPreservingDraft() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("暂存返回")
                        }
                        Button(
                            onClick = { submitSave() },
                            enabled = title.isNotBlank(),
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (editingItem == null) "收进手账" else "保存修改")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "先填标题和分类就能入池，其余细节随时补充；返回时会自动暂存未提交内容。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (restoredFromDraft) {
                Spacer(Modifier.height(10.dp))
                DraftRestoredBanner(
                    text = "已自动恢复上次未保存的编辑内容",
                    resetLabel = if (editingItem == null) "清空草稿" else "恢复原值",
                    onReset = {
                        draftStore.clearItemDraft(editingItem?.id)
                        restoredFromDraft = false
                        title = editingItem?.title.orEmpty()
                        category = editingItem?.category ?: SparkCategories.defaults.first()
                        status = editingItem?.statusEnum ?: ExplorationStatus.SPARK
                        showAdvanced = editingItem != null
                        motivation = editingItem?.motivation.orEmpty()
                        excitement = editingItem?.excitement ?: 4
                        barrier = editingItem?.barrierEnum ?: EntryBarrier.LOW
                        tags = editingItem?.tags.orEmpty()
                        referenceNotes = editingItem?.referenceNotes.orEmpty()
                        excludeFromGlobalAi = editingItem?.excludeFromGlobalAi ?: false
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("想尝试什么技能或新鲜事？") },
                placeholder = { Text("例如：学手冲咖啡、学 Rust、尝试攀岩") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "分类",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SparkCategories.defaults.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "初始阶段",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExplorationStatus.entries.forEach { st ->
                    val chipText = if (st.label == st.shortLabel) st.label else "${st.label} · ${st.shortLabel}"
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(chipText) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (showAdvanced) "收起更多细节" else "展开更多细节（初衷、心动、门槛、标签、线索）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = motivation,
                        onValueChange = { motivation = it },
                        label = { Text("为什么想试（初衷）") },
                        placeholder = { Text("它吸引你的地方是什么？想达到什么样的小成果？") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "心动指数",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ExcitementStars(
                            rating = excitement,
                            starSize = 26.dp,
                            onRatingChange = { excitement = it }
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "预期上手门槛",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EntryBarrier.entries.forEach { b ->
                            FilterChip(
                                selected = barrier == b,
                                onClick = { barrier = b },
                                label = { Text(b.shortLabel) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("自定义标签（逗号分隔，可选）") },
                        placeholder = { Text("例如：周末, 户外, 独处") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = referenceNotes,
                        onValueChange = { referenceNotes = it },
                        label = { Text("参考资料 / 灵感线索（可选）") },
                        placeholder = { Text("教程链接、书名、设备清单或一句话备忘") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "不参与全局 AI 复盘分析",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "开启后，全局探索复盘不会把此条目发送给大模型",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = excludeFromGlobalAi,
                            onCheckedChange = { excludeFromGlobalAi = it }
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * Full-screen editor for logging an action session without swipe-down dismiss conflicts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionLogSheet(
    itemId: String,
    itemTitle: String,
    draftStore: DraftStore,
    onDraftSavedToast: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (content: String, blocker: String, durationMinutes: Int) -> Unit
) {
    val savedDraft = remember(itemId) { draftStore.loadActionLogDraft(itemId) }

    var restoredFromDraft by remember(itemId) { mutableStateOf(savedDraft != null) }
    var content by remember(itemId) { mutableStateOf(savedDraft?.content.orEmpty()) }
    var blocker by remember(itemId) { mutableStateOf(savedDraft?.blocker.orEmpty()) }
    var minutesText by remember(itemId) { mutableStateOf(savedDraft?.minutesText ?: "30") }

    val quickDurations = listOf(15, 30, 45, 60, 90)

    LaunchedEffect(content, blocker, minutesText) {
        val draft = ActionLogDraft(
            content = content,
            blocker = blocker,
            minutesText = minutesText,
            updatedAt = System.currentTimeMillis()
        )
        if (draft.hasMeaningfulContent()) {
            draftStore.saveActionLogDraft(itemId, draft)
        } else {
            draftStore.clearActionLogDraft(itemId)
        }
    }

    fun handleBackPreservingDraft() {
        val draft = ActionLogDraft(content = content, blocker = blocker, minutesText = minutesText)
        if (draft.hasMeaningfulContent()) {
            draftStore.saveActionLogDraft(itemId, draft)
            onDraftSavedToast()
        }
        onDismiss()
    }

    fun submitLog() {
        if (content.isBlank()) return
        draftStore.clearActionLogDraft(itemId)
        onSave(content, blocker, minutesText.toIntOrNull() ?: 0)
    }

    BackHandler { handleBackPreservingDraft() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = "记一笔行动日志", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = itemTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { handleBackPreservingDraft() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回并暂存")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { submitLog() },
                        enabled = content.isNotBlank()
                    ) {
                        Text("记录")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = LocalSparkColors.current.hairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handleBackPreservingDraft() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("暂存返回")
                        }
                        Button(
                            onClick = { submitLog() },
                            enabled = content.isNotBlank(),
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("记录行动")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            if (restoredFromDraft) {
                DraftRestoredBanner(
                    text = "已自动恢复上次未提交的行动日志草稿",
                    resetLabel = "清空草稿",
                    onReset = {
                        draftStore.clearActionLogDraft(itemId)
                        restoredFromDraft = false
                        content = ""
                        blocker = ""
                        minutesText = "30"
                    }
                )
                Spacer(Modifier.height(14.dp))
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("这次做了什么 / 有什么新体会？") },
                placeholder = { Text("哪怕只练了 15 分钟、看了一章文档也值得记下来") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = blocker,
                onValueChange = { blocker = it },
                label = { Text("遇到的卡点或疑惑（可选，AI 诊断会重点参考）") },
                placeholder = { Text("例如：某个概念没理解、练习时手感不稳定") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "本次投入时长（分钟，可留空）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickDurations.forEach { mins ->
                    FilterChip(
                        selected = minutesText == mins.toString(),
                        onClick = { minutesText = mins.toString() },
                        label = { Text("${mins} 分钟") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = minutesText,
                onValueChange = { input -> minutesText = input.filter { it.isDigit() }.take(4) },
                label = { Text("自定义分钟数") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun AddMilestoneDialog(
    itemId: String,
    draftStore: DraftStore,
    onDraftSavedToast: () -> Unit = {},
    onDismiss: () -> Unit,
    onAdd: (title: String, note: String) -> Unit
) {
    val savedDraft = remember(itemId) { draftStore.loadMilestoneDraft(itemId) }
    var restoredFromDraft by remember(itemId) { mutableStateOf(savedDraft != null) }
    var title by remember(itemId) { mutableStateOf(savedDraft?.title.orEmpty()) }
    var note by remember(itemId) { mutableStateOf(savedDraft?.note.orEmpty()) }

    LaunchedEffect(title, note) {
        val draft = MilestoneDraft(title = title, note = note, updatedAt = System.currentTimeMillis())
        if (draft.hasMeaningfulContent()) {
            draftStore.saveMilestoneDraft(itemId, draft)
        } else {
            draftStore.clearMilestoneDraft(itemId)
        }
    }

    fun handleDismissPreservingDraft() {
        val draft = MilestoneDraft(title = title, note = note)
        if (draft.hasMeaningfulContent()) {
            draftStore.saveMilestoneDraft(itemId, draft)
            onDraftSavedToast()
        }
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = { handleDismissPreservingDraft() },
        title = { Text("添加里程碑步骤", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (restoredFromDraft) {
                    DraftRestoredBanner(
                        text = "已恢复上次未提交的步骤草稿",
                        resetLabel = "清空",
                        onReset = {
                            draftStore.clearMilestoneDraft(itemId)
                            restoredFromDraft = false
                            title = ""
                            note = ""
                        }
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("步骤标题") },
                    placeholder = { Text("例如：独立完成第一首完整曲目") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("验收标准或备注（可选）") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    draftStore.clearMilestoneDraft(itemId)
                    onAdd(title, note)
                },
                enabled = title.isNotBlank()
            ) {
                Text("添加")
            }
        },
        dismissButton = {
            TextButton(onClick = { handleDismissPreservingDraft() }) { Text("暂存返回") }
        }
    )
}

@Composable
fun StatusReflectionDialog(
    itemId: String,
    targetStatus: ExplorationStatus,
    initialReflection: String,
    draftStore: DraftStore,
    onDraftSavedToast: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (reflection: String) -> Unit
) {
    val savedDraft = remember(itemId, targetStatus.name) {
        draftStore.loadReflectionDraft(itemId, targetStatus.name)
    }
    var restoredFromDraft by remember(itemId, targetStatus.name) { mutableStateOf(savedDraft != null) }
    var note by remember(itemId, targetStatus.name) {
        mutableStateOf(savedDraft?.note ?: initialReflection)
    }

    LaunchedEffect(note) {
        if (note != initialReflection && note.isNotBlank()) {
            draftStore.saveReflectionDraft(itemId, targetStatus.name, ReflectionDraft(note = note))
        } else if (note == initialReflection) {
            draftStore.clearReflectionDraft(itemId, targetStatus.name)
        }
    }

    fun handleDismissPreservingDraft() {
        if (note != initialReflection && note.isNotBlank()) {
            draftStore.saveReflectionDraft(itemId, targetStatus.name, ReflectionDraft(note = note))
            onDraftSavedToast()
        }
        onDismiss()
    }

    val heading = when (targetStatus) {
        ExplorationStatus.MASTERED -> "标记为「已掌握」"
        ExplorationStatus.SETTLED -> "标记为「已沉淀」"
        else -> "切换为「${targetStatus.label}」"
    }
    val hint = when (targetStatus) {
        ExplorationStatus.MASTERED -> "写一句掌握后的成就感、关键心得或以后复盘时的提醒（可选）"
        ExplorationStatus.SETTLED -> "尝试过就不算白来：记录这次体验的收获，或为什么此刻决定放下（可选）"
        else -> "补充一段阶段备注（可选）"
    }

    AlertDialog(
        onDismissRequest = { handleDismissPreservingDraft() },
        title = { Text(heading, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (restoredFromDraft) {
                    DraftRestoredBanner(
                        text = "已恢复上次未提交的复盘草稿",
                        resetLabel = "恢复原值",
                        onReset = {
                            draftStore.clearReflectionDraft(itemId, targetStatus.name)
                            restoredFromDraft = false
                            note = initialReflection
                        }
                    )
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                draftStore.clearReflectionDraft(itemId, targetStatus.name)
                onConfirm(note)
            }) {
                Text("确认更新")
            }
        },
        dismissButton = {
            TextButton(onClick = { handleDismissPreservingDraft() }) { Text("暂存返回") }
        }
    )
}
