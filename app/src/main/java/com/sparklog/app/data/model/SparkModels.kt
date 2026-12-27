package com.sparklog.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ExplorationStatus(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    SPARK("灵感池", "想试试", "先记下来，有空再点亮"),
    ACTIVE("行动中", "正在试", "已经迈出步子，持续推进中"),
    MASTERED("已掌握", "已掌握", "达到预期熟练度，沉淀为能力"),
    SETTLED("已沉淀", "已沉淀", "尝鲜体验结束，或清醒地选择放下");

    companion object {
        fun fromName(name: String): ExplorationStatus =
            entries.firstOrNull { it.name == name } ?: SPARK
    }
}

@Serializable
enum class MasteryLevel(
    val label: String,
    val minPercent: Int,
    val maxPercent: Int,
    val defaultPercent: Int,
    val summary: String
) {
    SEED("萌芽", 0, 19, 10, "刚产生兴趣或做过初步了解"),
    BEGINNER("入门", 20, 39, 30, "迈出第一步，跑通基础流程"),
    PRACTICING("上手", 40, 69, 55, "能独立练习与复现，正在打磨"),
    PROFICIENT("熟练", 70, 89, 80, "稳定产出，能灵活处理变化"),
    MASTERED("精通", 90, 100, 95, "融会贯通，可形成方法或分享他人");

    companion object {
        fun fromPercent(percent: Int): MasteryLevel {
            val clamped = percent.coerceIn(0, 100)
            return entries.firstOrNull { clamped in it.minPercent..it.maxPercent } ?: SEED
        }
    }
}

@Serializable
enum class EntryBarrier(val label: String) {
    LOW("低门槛 · 随手可试"),
    MEDIUM("中门槛 · 需一点准备"),
    HIGH("高门槛 · 需系统投入");

    val shortLabel: String
        get() = when (this) {
            LOW -> "低门槛"
            MEDIUM -> "中门槛"
            HIGH -> "高门槛"
        }

    companion object {
        fun fromName(name: String): EntryBarrier =
            entries.firstOrNull { it.name == name } ?: LOW
    }
}

object SparkCategories {
    val defaults = listOf(
        "技能学习",
        "技术探索",
        "生活体验",
        "创意手作",
        "运动健康",
        "阅读视野",
        "器乐影音",
        "其他灵感"
    )
}

@Serializable
enum class AiProviderType(val label: String, val protocolNote: String) {
    DEEPSEEK("DeepSeek", "OpenAI 兼容 · 支持 deepseek-flash 思考模式"),
    OPENAI_COMPATIBLE("OpenAI 兼容", "适用于 OpenAI / 硅基流动 / 通义千问 / 自定义中转"),
    GEMINI("Gemini 原生", "Google Generative Language API")
}

@Serializable
data class AiProviderProfile(
    val id: String,
    val name: String,
    val providerType: AiProviderType,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val enableThinking: Boolean = false,
    val reasoningEffort: String = "medium"
)

object AiPresets {
    data class Preset(
        val name: String,
        val providerType: AiProviderType,
        val baseUrl: String,
        val model: String,
        val enableThinking: Boolean = false,
        val reasoningEffort: String = "medium",
        val hint: String
    )

    val all = listOf(
        Preset(
            name = "DeepSeek Chat",
            providerType = AiProviderType.DEEPSEEK,
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-chat",
            hint = "高性价比通用对话与结构化分析"
        ),
        Preset(
            name = "DeepSeek Flash（思考）",
            providerType = AiProviderType.DEEPSEEK,
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-flash",
            enableThinking = true,
            reasoningEffort = "medium",
            hint = "原生思考模式，深度路线规划与复盘"
        ),
        Preset(
            name = "Gemini 2.5 Flash",
            providerType = AiProviderType.GEMINI,
            baseUrl = "https://generativelanguage.googleapis.com",
            model = "gemini-2.5-flash",
            hint = "Google 原生协议，速度快、结构化稳定"
        ),
        Preset(
            name = "硅基流动 SiliconFlow",
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.siliconflow.cn/v1",
            model = "deepseek-ai/DeepSeek-V3",
            hint = "聚合多家开源大模型"
        ),
        Preset(
            name = "通义千问 DashScope",
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            model = "qwen-plus",
            hint = "阿里云百炼 OpenAI 兼容端点"
        ),
        Preset(
            name = "OpenAI",
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-4o-mini",
            hint = "OpenAI 官方或兼容代理"
        )
    )
}

@Serializable
enum class AiAnalysisType(val label: String) {
    ITEM_ROADMAP("AI 路线图"),
    ITEM_DIAGNOSIS("AI 掌握诊断"),
    GLOBAL_REVIEW("全局探索复盘")
}

@Serializable
enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("纸墨浅色"),
    DARK("炭墨深色")
}
