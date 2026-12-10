package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 可选的 AI 摘要（v1.4）。
 *
 * 只对接 OpenAI 兼容的 /chat/completions 接口，用户自己填地址、模型和密钥，
 * 密钥只存在本机数据库里，不上传任何收藏数据到第三方以外的服务。
 */
class AiSummaryService {

    data class Config(val endpoint: String, val model: String, val apiKey: String) {
        val isReady: Boolean
            get() = endpoint.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
    }

    sealed interface Result {
        data class Ok(val summary: String) : Result
        data class Error(val reason: String) : Result
    }

    private val client by lazy {
        NetworkClient.client.newBuilder()
            .callTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun summarize(
        config: Config,
        title: String?,
        text: String
    ): Result = withContext(Dispatchers.IO) {
        if (!config.isReady) return@withContext Result.Error("还没有配置 AI 接口")
        val content = buildString {
            title?.takeIf { it.isNotBlank() }?.let { append("标题：").append(it).append("\n\n") }
            append("正文：\n")
            append(text.take(MAX_INPUT_CHARS))
        }
        val payload = JSONObject().apply {
            put("model", config.model.trim())
            put("temperature", 0.3)
            put("max_tokens", 500)
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put(
                            "content",
                            "你是阅读助手。请用中文输出 3 条要点，每条不超过 40 字，" +
                                "不要复述整个原文，不要使用 Markdown 标题。"
                        )
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", content)
                    })
                }
            )
        }

        val request = runCatching {
            Request.Builder()
                .url(endpointOf(config.endpoint))
                .header("Authorization", "Bearer ${config.apiKey.trim()}")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
        }.getOrElse { return@withContext Result.Error("接口地址不合法") }

        runCatching {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use Result.Error("接口返回 ${response.code}：${body.take(120)}")
                }
                val content = runCatching {
                    JSONObject(body)
                        .getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                }.getOrNull()
                if (content.isNullOrBlank()) Result.Error("接口没有返回摘要") else Result.Ok(content.trim())
            }
        }.getOrElse { error -> Result.Error("请求失败：${error.message ?: "网络异常"}") }
    }

    /** 允许用户填 base（.../v1）或完整地址（.../chat/completions）。 */
    fun endpointOf(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    private companion object {
        const val MAX_INPUT_CHARS = 6000
    }
}
