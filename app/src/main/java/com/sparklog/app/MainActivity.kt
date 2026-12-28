package com.sparklog.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sparklog.app.data.local.SparkItemEntity
import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.ui.components.QuickCaptureSheet
import com.sparklog.app.ui.screens.AiProfileEditorScreen
import com.sparklog.app.ui.screens.DetailScreen
import com.sparklog.app.ui.screens.ExploreScreen
import com.sparklog.app.ui.screens.InsightsScreen
import com.sparklog.app.ui.screens.SettingsScreen
import com.sparklog.app.ui.state.SparkViewModel
import com.sparklog.app.ui.theme.SparkLogTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val viewModel: SparkViewModel by viewModels()

    private val pendingOpenItemId = mutableStateOf<String?>(null)
    private val pendingQuickCapture = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            SparkLogTheme(themeMode = settings.themeMode) {
                SparkLogRoot(
                    viewModel = viewModel,
                    pendingOpenItemId = pendingOpenItemId.value,
                    pendingQuickCapture = pendingQuickCapture.value,
                    onConsumeDeepLink = {
                        pendingOpenItemId.value = null
                        pendingQuickCapture.value = false
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_QUICK_CAPTURE -> pendingQuickCapture.value = true
            ACTION_OPEN_ITEM -> {
                val id = intent.getStringExtra(EXTRA_ITEM_ID)
                if (!id.isNullOrBlank()) {
                    pendingOpenItemId.value = id
                }
            }
        }
    }

    companion object {
        const val ACTION_QUICK_CAPTURE = "com.sparklog.app.action.QUICK_CAPTURE"
        const val ACTION_OPEN_ITEM = "com.sparklog.app.action.OPEN_ITEM"
        const val EXTRA_ITEM_ID = "extra_item_id"
    }
}

private enum class MainTab(val label: String) {
    EXPLORE("探索"),
    INSIGHTS("洞察"),
    SETTINGS("设置")
}

@Composable
private fun SparkLogRoot(
    viewModel: SparkViewModel,
    pendingOpenItemId: String?,
    pendingQuickCapture: Boolean,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val allItems by viewModel.allItems.collectAsState()
    val insights by viewModel.localInsights.collectAsState()
    val globalReviews by viewModel.globalReviews.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val aiBusy by viewModel.aiBusy.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.EXPLORE) }
    var activeDetailId by remember { mutableStateOf<String?>(null) }
    var showCaptureSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<SparkItemEntity?>(null) }
    var showAiProfileEditor by remember { mutableStateOf(false) }
    var editingAiProfile by remember { mutableStateOf<AiProviderProfile?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    // Handle widget deep links
    LaunchedEffect(pendingOpenItemId, pendingQuickCapture) {
        if (pendingQuickCapture) {
            activeDetailId = null
            currentTab = MainTab.EXPLORE
            editingItem = null
            showCaptureSheet = true
            onConsumeDeepLink()
        } else if (!pendingOpenItemId.isNullOrBlank()) {
            activeDetailId = pendingOpenItemId
            onConsumeDeepLink()
        }
    }

    // Snackbar messages
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF Export JSON Backup
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val payload = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }.fold(
                    onSuccess = { snackbarHostState.showSnackbar("备份已导出（不含 API Key）") },
                    onFailure = { snackbarHostState.showSnackbar("导出失败：${it.message}") }
                )
            }
        }
    }

    // SAF Import JSON Backup
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.fold(
                    onSuccess = { raw ->
                        if (!raw.isNullOrBlank()) {
                            pendingImportJson = raw
                        }
                    },
                    onFailure = { snackbarHostState.showSnackbar("读取文件失败：${it.message}") }
                )
            }
        }
    }

    // Notification permission launcher (Android 13+)
    var pendingReminderUpdate by remember { mutableStateOf<Triple<Boolean, Boolean, Int>?>(null) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingReminderUpdate
        pendingReminderUpdate = null
        if (pending != null) {
            if (granted) {
                viewModel.updateReminderSettings(pending.first, pending.second, pending.third)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("未授予通知权限，本地提醒未开启")
                }
            }
        }
    }

    val activeDetail = remember(allItems, activeDetailId) {
        activeDetailId?.let { id -> allItems.firstOrNull { it.item.id == id } }
    }

    if (activeDetail != null) {
        BackHandler { activeDetailId = null }
        Box(modifier = Modifier.fillMaxSize()) {
            DetailScreen(
                detail = activeDetail,
                draftStore = viewModel.draftStore,
                hasAiProfile = settings.activeProfile != null,
                aiBusy = aiBusy,
                onDraftSavedToast = {
                    viewModel.showInfoMessage("已自动保留刚才编辑的内容，下次打开自动恢复")
                },
                onBack = { activeDetailId = null },
                onEdit = {
                    editingItem = activeDetail.item
                    showCaptureSheet = true
                },
                onDelete = {
                    val id = activeDetail.item.id
                    activeDetailId = null
                    viewModel.deleteItem(id)
                },
                onExportMarkdown = {
                    scope.launch {
                        val md = viewModel.exportItemMarkdown(activeDetail.item.id)
                        if (md != null) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_SUBJECT, "${activeDetail.item.title} · 拾趣探索复盘")
                                putExtra(Intent.EXTRA_TEXT, md)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "导出 Markdown 复盘"))
                        }
                    }
                },
                onUpdateStatus = { st, note -> viewModel.updateStatus(activeDetail.item.id, st, note) },
                onUpdateMastery = { pct, manual, triggerAi -> viewModel.updateMastery(activeDetail.item.id, pct, manual, triggerAi) },
                onToggleExcludeGlobalAi = { ex -> viewModel.toggleExcludeFromGlobalAi(activeDetail.item.id, ex) },
                onAddMilestone = { t, n -> viewModel.addMilestone(activeDetail.item.id, t, n) },
                onImportAiMilestones = { list -> viewModel.importAiMilestones(activeDetail.item.id, list) },
                onToggleMilestone = { ms -> viewModel.toggleMilestone(ms) },
                onDeleteMilestone = { msId -> viewModel.deleteMilestone(activeDetail.item.id, msId) },
                onAddActionLog = { c, b, m -> viewModel.addActionLog(activeDetail.item.id, c, b, m) },
                onDeleteActionLog = { logId -> viewModel.deleteActionLog(activeDetail.item.id, logId) },
                onGenerateRoadmap = { viewModel.generateItemRoadmap(activeDetail.item.id) },
                onGenerateDiagnosis = { viewModel.generateItemDiagnosis(activeDetail.item.id) },
                onGoToSettings = {
                    activeDetailId = null
                    currentTab = MainTab.SETTINGS
                }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == MainTab.EXPLORE) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingItem = null
                            showCaptureSheet = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("记灵感") }
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = currentTab == MainTab.EXPLORE,
                        onClick = { currentTab = MainTab.EXPLORE },
                        icon = { Icon(Icons.Rounded.Explore, contentDescription = null) },
                        label = { Text(MainTab.EXPLORE.label) }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainTab.INSIGHTS,
                        onClick = { currentTab = MainTab.INSIGHTS },
                        icon = { Icon(Icons.Rounded.Insights, contentDescription = null) },
                        label = { Text(MainTab.INSIGHTS.label) }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainTab.SETTINGS,
                        onClick = { currentTab = MainTab.SETTINGS },
                        icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        label = { Text(MainTab.SETTINGS.label) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    MainTab.EXPLORE -> ExploreScreen(
                        items = allItems,
                        insights = insights,
                        staleDaysThreshold = settings.staleDaysThreshold,
                        aiBusy = aiBusy,
                        onItemClick = { id -> activeDetailId = id },
                        onQuickCapture = {
                            editingItem = null
                            showCaptureSheet = true
                        },
                        onClearSamples = { viewModel.clearSampleItems() }
                    )

                    MainTab.INSIGHTS -> InsightsScreen(
                        items = allItems,
                        insights = insights,
                        globalReviews = globalReviews,
                        hasAiProfile = settings.activeProfile != null,
                        isGlobalAiRunning = aiBusy.globalReviewRunning,
                        onRunGlobalReview = { viewModel.generateGlobalReview() },
                        onDeleteReview = { viewModel.deleteAiAnalysis(it) },
                        onOpenItem = { id -> activeDetailId = id },
                        onGoToSettings = { currentTab = MainTab.SETTINGS }
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        testingProfileId = aiBusy.testingProfileId,
                        hasSampleItems = allItems.any { it.item.isSample },
                        totalItemCount = allItems.size,
                        onOpenCreateProfile = {
                            editingAiProfile = null
                            showAiProfileEditor = true
                        },
                        onOpenEditProfile = { profile ->
                            editingAiProfile = profile
                            showAiProfileEditor = true
                        },
                        onDeleteProfile = { viewModel.deleteAiProfile(it) },
                        onSetActiveProfile = { viewModel.setActiveAiProfile(it) },
                        onTestProfile = { profile -> viewModel.testAiProfile(profile) {} },
                        onSetAutoAnalyzeOnCardChange = { viewModel.setAutoAnalyzeOnCardChange(it) },
                        onSetThemeMode = { viewModel.setThemeMode(it) },
                        onUpdateReminders = { enabled, weekly, staleDays ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    pendingReminderUpdate = Triple(enabled, weekly, staleDays)
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@SettingsScreen
                                }
                            }
                            viewModel.updateReminderSettings(enabled, weekly, staleDays)
                        },
                        onExportJsonBackup = {
                            exportBackupLauncher.launch("SparkLog-Backup-${LocalDate.now()}.json")
                        },
                        onImportJsonBackup = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onClearSamples = { viewModel.clearSampleItems() },
                        onRestoreSamples = { viewModel.restoreSampleItems() }
                    )
                }
            }
        }
    }

    if (showCaptureSheet) {
        QuickCaptureSheet(
            editingItem = editingItem,
            draftStore = viewModel.draftStore,
            onDraftSavedToast = {
                viewModel.showInfoMessage("已自动保留刚才编辑的内容，下次打开自动恢复")
            },
            onDismiss = {
                showCaptureSheet = false
                editingItem = null
            },
            onSave = { title, category, tags, status, motivation, excitement, barrier, refNotes, excludeAi ->
                val editingId = editingItem?.id
                viewModel.createOrUpdateItem(
                    existingId = editingId,
                    title = title,
                    category = category,
                    tags = tags,
                    status = status,
                    motivation = motivation,
                    excitement = excitement,
                    barrier = barrier,
                    referenceNotes = refNotes,
                    excludeFromGlobalAi = excludeAi
                )
                showCaptureSheet = false
                editingItem = null
            }
        )
    }

    if (showAiProfileEditor) {
        AiProfileEditorScreen(
            initial = editingAiProfile,
            draftStore = viewModel.draftStore,
            onDraftSavedToast = {
                viewModel.showInfoMessage("已自动保留刚才填写的配置内容")
            },
            onDismiss = {
                showAiProfileEditor = false
                editingAiProfile = null
            },
            onSave = { profile ->
                viewModel.saveAiProfile(profile)
                showAiProfileEditor = false
                editingAiProfile = null
            }
        )
    }

    pendingImportJson?.let { raw ->
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text("确认从备份恢复？") },
            text = { Text("恢复备份将用文件中的探索条目、里程碑、行动日志与历史 AI 报告覆盖当前本地数据（不会修改你的 API Key 设置）。") },
            confirmButton = {
                Button(onClick = {
                    viewModel.importBackupJson(raw)
                    pendingImportJson = null
                }) {
                    Text("确认恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportJson = null }) { Text("取消") }
            }
        )
    }
}
