package com.sparklog.app.data.ai

import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.data.model.AiProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class AiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class TestConnectionResult(
        val latencyMs: Long,
        val replyPreview: String
    )

    suspend fun testConnection(profile: AiProviderProfile): Result<TestConnectionResult> {
        val start = System.currentTimeMillis()
        val prompt = AiPromptBuilder.PromptPair(
            system = "你是一个连通性测试助手。",
            user = "请只回复 OK 两个字母。"
        )
        return requestCompletion(
            profile = profile,
            prompt = prompt,
            expectJson = false,
            maxTokens = 256
        ).map { reply ->
            val clean = reply.replace(Regex("(?is)<think>.*?</think>"), "").trim()
            TestConnectionResult(
                latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                replyPreview = clean.take(60).ifBlank { "连接成功" }
            )
        }
    }

    suspend fun requestStructuredJson(
        profile: AiProviderProfile,
        prompt: AiPromptBuilder.PromptPair
    ): Result<String> {
        return requestCompletion(
            profile = profile,
            prompt = prompt,
            expectJson = true,
            maxTokens = 8192
        )
    }

    private suspend fun requestCompletion(
        profile: AiProviderProfile,
        prompt: AiPromptBuilder.PromptPair,
        expectJson: Boolean,
        maxTokens: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        if (profile.apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先在设置中填写 API Key"))
        }
        if (profile.model.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("请先填写模型名称"))
        }

        when (profile.providerType) {
            AiProviderType.GEMINI -> callGemini(profile, prompt, expectJson, maxTokens)
            AiProviderType.DEEPSEEK, AiProviderType.OPENAI_COMPATIBLE ->
                callOpenAiCompatible(profile, prompt, expectJson, maxTokens)
        }
    }

    private fun callOpenAiCompatible(
        profile: AiProviderProfile,
        prompt: AiPromptBuilder.PromptPair,
        expectJson: Boolean,
        maxTokens: Int
    ): Result<String> {
        val endpoint = resolveOpenAiEndpoint(profile.baseUrl)
        val isThinkingModel = isThinkingActive(profile)

        val primaryBody = buildOpenAiPayload(
            profile = profile,
            prompt = prompt,
            expectJson = expectJson,
            maxTokens = maxTokens,
            useExtendedParams = true,
            isThinkingModel = isThinkingModel
        )

        val firstAttempt = executeOpenAiRequest(endpoint, profile.apiKey, primaryBody)
        if (firstAttempt.isSuccess) {
            val content = firstAttempt.getOrThrow()
            if (content.isNotBlank()) return Result.success(content)
        }

        // Fallback retry with minimal universally-accepted payload (handles strict proxies / HTTP 400 / empty content)
        val err = firstAttempt.exceptionOrNull()
        val shouldFallback = err == null ||
            err is EmptyOrTruncatedResponseException ||
            (err is HttpStatusException && err.code == 400)

        if (!shouldFallback) {
            return firstAttempt
        }

        val fallbackBody = buildOpenAiPayload(
            profile = profile,
            prompt = prompt,
            expectJson = false,
            maxTokens = maxTokens,
            useExtendedParams = false,
            isThinkingModel = false
        )
        return executeOpenAiRequest(endpoint, profile.apiKey, fallbackBody)
    }

    private fun isThinkingActive(profile: AiProviderProfile): Boolean {
        val modelLower = profile.model.lowercase()
        return profile.enableThinking ||
            modelLower.contains("reasoner") ||
            modelLower.contains("r1") ||
            (profile.providerType == AiProviderType.DEEPSEEK && modelLower.contains("flash") && profile.enableThinking)
    }

    private fun buildOpenAiPayload(
        profile: AiProviderProfile,
        prompt: AiPromptBuilder.PromptPair,
        expectJson: Boolean,
        maxTokens: Int,
        useExtendedParams: Boolean,
        isThinkingModel: Boolean
    ): String {
        val payload = buildJsonObject {
            put("model", profile.model.trim())
            put("max_tokens", maxTokens)
            put("stream", false)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", prompt.system)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", prompt.user)
                })
            })

            if (useExtendedParams) {
                val modelLower = profile.model.lowercase()
                if (profile.providerType == AiProviderType.DEEPSEEK && modelLower.contains("flash")) {
                    put("thinking", buildJsonObject {
                        put("type", if (profile.enableThinking) "enabled" else "disabled")
                    })
                    val effort = if (profile.enableThinking) {
                        profile.reasoningEffort.ifBlank { "medium" }
                    } else {
                        "none"
                    }
                    put("reasoning_effort", effort)
                }

                if (!isThinkingModel) {
                    put("temperature", 0.5)
                    if (expectJson) {
                        put("response_format", buildJsonObject {
                            put("type", "json_object")
                        })
                    }
                }
            }
        }
        return payload.toString()
    }

    private fun executeOpenAiRequest(
        endpoint: String,
        apiKey: String,
        bodyJson: String
    ): Result<String> {
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(HttpStatusException(response.code, friendlyHttpError(response.code, rawBody)))
                }
                val root = json.parseToJsonElement(rawBody).jsonObject
                val choices = root["choices"]?.jsonArray
                val firstChoice = choices?.firstOrNull()?.jsonObject
                val message = firstChoice?.get("message")?.jsonObject
                val content = message?.get("content")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val finishReason = firstChoice?.get("finish_reason")?.jsonPrimitive?.contentOrNull

                if (content.isBlank()) {
                    return Result.failure(
                        EmptyOrTruncatedResponseException(
                            if (finishReason == "length") "模型思考耗尽了输出长度，正尝试重试" else "模型返回内容为空"
                        )
                    )
                }
                Result.success(content)
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(IOException("请求超时，请检查网络或切换响应更快的模型"))
        } catch (e: Exception) {
            Result.failure(IOException("网络请求失败：${e.message ?: "未知错误"}"))
        }
    }

    private fun callGemini(
        profile: AiProviderProfile,
        prompt: AiPromptBuilder.PromptPair,
        expectJson: Boolean,
        maxTokens: Int
    ): Result<String> {
        val base = profile.baseUrl.trim().trimEnd('/').ifBlank { "https://generativelanguage.googleapis.com" }
        val modelName = profile.model.trim().removePrefix("models/")
        val endpoint = "$base/v1beta/models/$modelName:generateContent?key=${profile.apiKey.trim()}"

        val firstAttempt = executeGeminiRequest(endpoint, prompt, expectJson, maxTokens)
        if (firstAttempt.isSuccess) return firstAttempt

        val err = firstAttempt.exceptionOrNull()
        if (expectJson && err is HttpStatusException && err.code == 400) {
            return executeGeminiRequest(endpoint, prompt, expectJson = false, maxTokens = maxTokens)
        }
        return firstAttempt
    }

    private fun executeGeminiRequest(
        endpoint: String,
        prompt: AiPromptBuilder.PromptPair,
        expectJson: Boolean,
        maxTokens: Int
    ): Result<String> {
        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", prompt.system) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", prompt.user) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("maxOutputTokens", maxTokens)
                put("temperature", 0.5)
                if (expectJson) {
                    put("responseMimeType", "application/json")
                }
            })
        }.toString()

        val request = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(HttpStatusException(response.code, friendlyHttpError(response.code, rawBody)))
                }
                val root = json.parseToJsonElement(rawBody).jsonObject
                val candidates = root["candidates"]?.jsonArray
                val parts = candidates?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?: JsonArray(emptyList())

                // Filter out Gemini thought parts when present
                val visibleText = parts.mapNotNull { partEl ->
                    val obj = partEl as? JsonObject ?: return@mapNotNull null
                    val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
                    if (isThought) null else obj["text"]?.jsonPrimitive?.contentOrNull
                }.joinToString("\n").trim()

                if (visibleText.isBlank()) {
                    Result.failure(EmptyOrTruncatedResponseException("Gemini 返回内容为空"))
                } else {
                    Result.success(visibleText)
                }
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(IOException("Gemini 请求超时，请检查网络连通性"))
        } catch (e: Exception) {
            Result.failure(IOException("Gemini 请求失败：${e.message ?: "未知错误"}"))
        }
    }

    private fun resolveOpenAiEndpoint(rawBaseUrl: String): String {
        val cleaned = rawBaseUrl.trim().trimEnd('/')
        if (cleaned.endsWith("/chat/completions")) return cleaned
        if (cleaned.endsWith("/v1") || cleaned.endsWith("/compatible-mode/v1")) {
            return "$cleaned/chat/completions"
        }
        return "$cleaned/chat/completions"
    }

    private fun friendlyHttpError(code: Int, rawBody: String): String {
        val snippet = runCatching {
            val obj = json.parseToJsonElement(rawBody).jsonObject
            val errObj = obj["error"]
            when (errObj) {
                is JsonObject -> errObj["message"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> errObj.contentOrNull
                else -> null
            }
        }.getOrNull()?.take(120)

        return when (code) {
            401, 403 -> "鉴权失败（HTTP $code），请检查 API Key 是否有效或余额是否充足"
            404 -> "接口路径或模型不存在（HTTP 404），请核对 Base URL 与模型名"
            429 -> "触发限流或配额不足（HTTP 429），请稍后再试"
            in 500..599 -> "模型服务端暂时异常（HTTP $code），请稍后重试"
            else -> "请求失败（HTTP $code）${if (!snippet.isNullOrBlank()) "：$snippet" else ""}"
        }
    }

    private class HttpStatusException(val code: Int, message: String) : IOException(message)
    private class EmptyOrTruncatedResponseException(message: String) : IOException(message)
}
