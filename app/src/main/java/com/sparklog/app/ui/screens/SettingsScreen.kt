package com.sparklog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sparklog.app.BuildConfig
import com.sparklog.app.data.local.AiProfileDraft
import com.sparklog.app.data.local.DraftStore
import com.sparklog.app.data.local.SparkAppSettings
import com.sparklog.app.data.model.AiPresets
import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.data.model.AiProviderType
import com.sparklog.app.data.model.AppThemeMode
import com.sparklog.app.ui.components.DraftRestoredBanner
import com.sparklog.app.ui.components.PaperCard
import com.sparklog.app.ui.components.SectionEyebrow
import com.sparklog.app.ui.components.TagChip
import com.sparklog.app.ui.theme.LocalSparkColors
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SparkAppSettings,
    testingProfileId: String?,
    hasSampleItems: Boolean,
    totalItemCount: Int,
    onOpenCreateProfile: () -> Unit,
    onOpenEditProfile: (AiProviderProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onSetActiveProfile: (String) -> Unit,
    onTestProfile: (AiProviderProfile) -> Unit,
    onSetAutoAnalyzeOnCardChange: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onUpdateReminders: (enabled: Boolean, weeklyReview: Boolean, staleDays: Int) -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onClearSamples: () -> Unit,
    onRestoreSamples: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "设置与模型",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "BYOK 多厂商大模型配置、温和提醒与纯本地备份",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. BYOK Multi-Provider LLM Section
        item(key = "settings_ai") {
            PaperCard {
                SectionEyebrow(
                    title = "大模型 API 配置（BYOK）",
                    trailing = {
                        TextButton(onClick = onOpenCreateProfile) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("新增配置")
                        }
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "支持 DeepSeek（含 deepseek-flash 思考模式）、OpenAI 兼容接口（硅基流动/通义/自定义中转）与 Gemini 原生协议。API Key 仅保存在本机 DataStore，绝不随备份导出。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = LocalSparkColors.current.hairline)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "新增 / 修改卡片时自动 AI 分析",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "新增卡片自动生成路线图与诊断；编辑卡片、记日志或勾选里程碑后自动防抖刷新进度诊断",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.autoAnalyzeOnCardChange,
                        onCheckedChange = onSetAutoAnalyzeOnCardChange
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (settings.aiProfiles.isEmpty()) {
                    OutlinedButton(
                        onClick = onOpenCreateProfile,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("添加第一个大模型配置")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        settings.aiProfiles.forEach { profile ->
                            val isActive = settings.activeProfile?.id == profile.id
                            val isTesting = testingProfileId == profile.id
                            PaperCard(
                                contentPadding = 12.dp,
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                onClick = { onSetActiveProfile(profile.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary else LocalSparkColors.current.inkMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            TagChip(text = profile.providerType.label, highlighted = isActive)
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${profile.model}${if (profile.enableThinking) " · 思考模式(${profile.reasoningEffort})" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenEditProfile(profile) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "编辑", modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteProfile(profile.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = { onTestProfile(profile) },
                                        enabled = testingProfileId == null,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        if (isTesting) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("测试中…", style = MaterialTheme.typography.labelSmall)
                                        } else {
                                            Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("一键测连", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Appearance Theme
        item(key = "settings_theme") {
            PaperCard {
                SectionEyebrow(title = "外观主题")
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // 3. Gentle Local Reminders
        item(key = "settings_reminders") {
            PaperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "温和本地提醒", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "默认关闭，纯本地离线计算，绝不调用大模型或上传数据",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.reminderEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateReminders(enabled, settings.weeklyReviewReminder, settings.staleDaysThreshold)
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = LocalSparkColors.current.hairline)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "周日轻回顾提醒",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (settings.reminderEnabled) MaterialTheme.colorScheme.onSurface else LocalSparkColors.current.inkMuted
                    )
                    Switch(
                        checked = settings.weeklyReviewReminder,
                        enabled = settings.reminderEnabled,
                        onCheckedChange = { weekly ->
                            onUpdateReminders(settings.reminderEnabled, weekly, settings.staleDaysThreshold)
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "积灰预警天数阈值（同样作用于「洞察」看板）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 7, 14, 21).forEach { days ->
                        FilterChip(
                            selected = settings.staleDaysThreshold == days,
                            onClick = {
                                onUpdateReminders(settings.reminderEnabled, settings.weeklyReviewReminder, days)
                            },
                            label = { Text("${days} 天") }
                        )
                    }
                }
            }
        }

        // 4. Local Backup & Sample Management
        item(key = "settings_backup") {
            PaperCard {
                SectionEyebrow(title = "本地数据与备份")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "支持将全部探索条目、里程碑、行动日志与 AI 报告导出为纯 JSON 文件（严格不包含 API Key）；也可在单条详情页右上角导出 Markdown 复盘。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportJsonBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出 JSON")
                    }
                    OutlinedButton(
                        onClick = onImportJsonBackup,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("恢复备份")
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = LocalSparkColors.current.hairline)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "新手示范卡片", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (hasSampleItems) "当前仍保留示例条目，可一键清除" else "示范条目已清空",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasSampleItems) {
                        TextButton(onClick = onClearSamples) {
                            Text("一键清除")
                        }
                    } else if (totalItemCount == 0) {
                        TextButton(onClick = onRestoreSamples) {
                            Text("重新载入示例")
                        }
                    }
                }
            }
        }

        // 5. Widget Tip & About
        item(key = "settings_about") {
            PaperCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                Text(text = "桌面微件提示", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "在手机桌面长按空白处 → 添加小组件 → 搜索「拾趣」，即可在桌面实时查看进行中的新事物进度，并一键直达「+ 记灵感」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "拾趣 SparkLog v${BuildConfig.VERSION_NAME} · 本地优先 · 隐私可控",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalSparkColors.current.inkMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiProfileEditorScreen(
    initial: AiProviderProfile?,
    draftStore: DraftStore,
    onDraftSavedToast: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (AiProviderProfile) -> Unit
) {
    val savedDraft = remember(initial?.id) { draftStore.loadAiProfileDraft(initial?.id) }

    var restoredFromDraft by remember(initial?.id) { mutableStateOf(savedDraft != null) }
    var name by remember(initial?.id) { mutableStateOf(savedDraft?.name ?: initial?.name ?: "DeepSeek Chat") }
    var providerType by remember(initial?.id) {
        mutableStateOf(
            savedDraft?.providerTypeName?.takeIf { it.isNotBlank() }
                ?.let { raw -> AiProviderType.entries.firstOrNull { it.name == raw } }
                ?: initial?.providerType
                ?: AiProviderType.DEEPSEEK
        )
    }
    var baseUrl by remember(initial?.id) {
        mutableStateOf(savedDraft?.baseUrl ?: initial?.baseUrl ?: "https://api.deepseek.com/v1")
    }
    var apiKey by remember(initial?.id) { mutableStateOf(savedDraft?.apiKey ?: initial?.apiKey ?: "") }
    var model by remember(initial?.id) { mutableStateOf(savedDraft?.model ?: initial?.model ?: "deepseek-chat") }
    var enableThinking by remember(initial?.id) {
        mutableStateOf(savedDraft?.enableThinking ?: initial?.enableThinking ?: false)
    }
    var reasoningEffort by remember(initial?.id) {
        mutableStateOf(savedDraft?.reasoningEffort ?: initial?.reasoningEffort ?: "medium")
    }
    var showKey by remember { mutableStateOf(false) }

    fun currentDraft(): AiProfileDraft = AiProfileDraft(
        name = name,
        providerTypeName = providerType.name,
        baseUrl = baseUrl,
        apiKey = apiKey,
        model = model,
        enableThinking = enableThinking,
        reasoningEffort = reasoningEffort,
        updatedAt = System.currentTimeMillis()
    )

    fun hasChangesToPreserve(): Boolean {
        return if (initial == null) {
            apiKey.isNotBlank() ||
                name != "DeepSeek Chat" ||
                baseUrl != "https://api.deepseek.com/v1" ||
                model != "deepseek-chat" ||
                enableThinking
        } else {
            name != initial.name ||
                providerType != initial.providerType ||
                baseUrl != initial.baseUrl ||
                apiKey != initial.apiKey ||
                model != initial.model ||
                enableThinking != initial.enableThinking ||
                reasoningEffort != initial.reasoningEffort
        }
    }

    LaunchedEffect(name, providerType, baseUrl, apiKey, model, enableThinking, reasoningEffort) {
        if (hasChangesToPreserve()) {
            draftStore.saveAiProfileDraft(initial?.id, currentDraft())
        } else {
            draftStore.clearAiProfileDraft(initial?.id)
        }
    }

    fun handleBackPreservingDraft() {
        if (hasChangesToPreserve()) {
            draftStore.saveAiProfileDraft(initial?.id, currentDraft())
            onDraftSavedToast()
        }
        onDismiss()
    }

    fun submitProfile() {
        if (baseUrl.isBlank() || model.isBlank() || apiKey.isBlank()) return
        draftStore.clearAiProfileDraft(initial?.id)
        onSave(
            AiProviderProfile(
                id = initial?.id ?: UUID.randomUUID().toString(),
                name = name.trim().ifBlank { model.trim() },
                providerType = providerType,
                baseUrl = baseUrl.trim(),
                apiKey = apiKey.trim(),
                model = model.trim(),
                enableThinking = enableThinking,
                reasoningEffort = reasoningEffort
            )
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
                        text = if (initial == null) "新增大模型配置" else "编辑大模型配置",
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
                        onClick = { submitProfile() },
                        enabled = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
                    ) {
                        Text("保存")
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
                            onClick = { submitProfile() },
                            enabled = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank(),
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("保存并启用")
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
            if (restoredFromDraft) {
                DraftRestoredBanner(
                    text = "已自动恢复上次未保存的模型配置草稿",
                    resetLabel = if (initial == null) "清空草稿" else "恢复原值",
                    onReset = {
                        draftStore.clearAiProfileDraft(initial?.id)
                        restoredFromDraft = false
                        name = initial?.name ?: "DeepSeek Chat"
                        providerType = initial?.providerType ?: AiProviderType.DEEPSEEK
                        baseUrl = initial?.baseUrl ?: "https://api.deepseek.com/v1"
                        apiKey = initial?.apiKey ?: ""
                        model = initial?.model ?: "deepseek-chat"
                        enableThinking = initial?.enableThinking ?: false
                        reasoningEffort = initial?.reasoningEffort ?: "medium"
                    }
                )
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "快速套用预置厂商",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiPresets.all.forEach { preset ->
                    FilterChip(
                        selected = model == preset.model && baseUrl == preset.baseUrl,
                        onClick = {
                            name = preset.name
                            providerType = preset.providerType
                            baseUrl = preset.baseUrl
                            model = preset.model
                            enableThinking = preset.enableThinking
                            reasoningEffort = preset.reasoningEffort
                        },
                        label = { Text(preset.name) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "接口协议",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProviderType.entries.forEach { pt ->
                    FilterChip(
                        selected = providerType == pt,
                        onClick = {
                            providerType = pt
                            if (pt == AiProviderType.GEMINI && !baseUrl.contains("googleapis")) {
                                baseUrl = "https://generativelanguage.googleapis.com"
                                if (model.startsWith("deepseek")) model = "gemini-2.5-flash"
                            }
                        },
                        label = { Text(pt.label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("配置别名") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL") },
                placeholder = { Text("https://api.deepseek.com/v1") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("模型名称（Model）") },
                placeholder = { Text("deepseek-chat / deepseek-flash / gemini-2.5-flash") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "切换显示"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (providerType == AiProviderType.DEEPSEEK || model.contains("flash", ignoreCase = true) || model.contains("reasoner", ignoreCase = true)) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "启用思考模式（Thinking）", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "适配 deepseek-flash 等推理模型，分析更深入但耗时略增",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enableThinking,
                        onCheckedChange = { enableThinking = it }
                    )
                }

                if (enableThinking) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "思考强度（reasoning_effort）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("low", "medium", "high", "max").forEach { eff ->
                            FilterChip(
                                selected = reasoningEffort == eff,
                                onClick = { reasoningEffort = eff },
                                label = { Text(eff) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
