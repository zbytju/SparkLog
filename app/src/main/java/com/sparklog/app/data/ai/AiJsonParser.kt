package com.sparklog.app.data.ai

import kotlinx.serialization.json.Json

object AiJsonParser {

    val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    /**
     * Strips <think>...</think> reasoning sections, extracts the JSON payload from
     * markdown code fences or surrounding prose, and repairs common trailing-comma
     * or raw-newline JSON syntax errors emitted by LLMs.
     */
    fun extractCleanJson(raw: String): String {
        var text = raw.trim()
        if (text.isEmpty()) return ""

        // 1. Remove completed <think>...</think> blocks (case-insensitive, dotall)
        text = text.replace(Regex("(?is)<think>.*?</think>"), "").trim()
        // If an unclosed <think> precedes a JSON object, drop up to the first '{'
        if (text.contains("<think>", ignoreCase = true)) {
            val braceIdx = text.indexOf('{')
            if (braceIdx >= 0) {
                text = text.substring(braceIdx)
            }
        }

        // 2. Unwrap ```json ... ``` or ``` ... ``` fences if present
        val fenceMatch = Regex("(?is)```(?:json)?\\s*(\\{.*?\\})\\s*```").find(text)
        if (fenceMatch != null) {
            text = fenceMatch.groupValues[1].trim()
        } else {
            // 3. Slice from first '{' to last '}'
            val firstBrace = text.indexOf('{')
            val lastBrace = text.lastIndexOf('}')
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                text = text.substring(firstBrace, lastBrace + 1)
            }
        }

        return repairCommonJsonIssues(text)
    }

    fun repairCommonJsonIssues(jsonText: String): String {
        var repaired = jsonText.trim()
        // Remove trailing commas before '}' or ']'
        repaired = repaired.replace(Regex(",\\s*([}\\]])"), "$1")
        // Escape unescaped literal newlines inside quoted JSON strings
        repaired = escapeNewlinesInsideStrings(repaired)
        return repaired
    }

    private fun escapeNewlinesInsideStrings(input: String): String {
        val sb = StringBuilder(input.length + 16)
        var inString = false
        var escaped = false
        for (ch in input) {
            when {
                escaped -> {
                    sb.append(ch)
                    escaped = false
                }
                ch == '\\' && inString -> {
                    sb.append(ch)
                    escaped = true
                }
                ch == '"' -> {
                    inString = !inString
                    sb.append(ch)
                }
                inString && ch == '\n' -> sb.append("\\n")
                inString && ch == '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseRoadmap(raw: String): Result<RoadmapResponse> = runCatching {
        val cleaned = extractCleanJson(raw)
        require(cleaned.isNotBlank()) { "大模型返回内容为空，无法解析路线图" }
        val decoded = lenientJson.decodeFromString<RoadmapResponse>(cleaned)
        require(decoded.milestones.isNotEmpty() || decoded.overview.isNotBlank()) {
            "路线图结构不完整，请重试"
        }
        decoded.copy(
            milestones = decoded.milestones
                .filter { it.title.isNotBlank() }
                .take(10)
        )
    }

    fun parseItemDiagnosis(raw: String): Result<ItemDiagnosisResponse> = runCatching {
        val cleaned = extractCleanJson(raw)
        require(cleaned.isNotBlank()) { "大模型返回内容为空，无法解析诊断结果" }
        val decoded = lenientJson.decodeFromString<ItemDiagnosisResponse>(cleaned)
        require(decoded.verdictHeadline.isNotBlank() || decoded.nextMicroAction.isNotBlank()) {
            "诊断结果字段缺失，请重试"
        }
        decoded.copy(estimatedMasteryPercent = decoded.estimatedMasteryPercent.coerceIn(0, 100))
    }

    fun parseGlobalReview(raw: String): Result<GlobalReviewResponse> = runCatching {
        val cleaned = extractCleanJson(raw)
        require(cleaned.isNotBlank()) { "大模型返回内容为空，无法解析复盘报告" }
        val decoded = lenientJson.decodeFromString<GlobalReviewResponse>(cleaned)
        require(decoded.overviewSummary.isNotBlank() || decoded.personaTitle.isNotBlank()) {
            "全局复盘字段缺失，请重试"
        }
        decoded
    }
}
