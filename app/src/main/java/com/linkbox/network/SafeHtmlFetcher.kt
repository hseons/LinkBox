package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * 安全地抓取一个网页的 HTML。
 *
 * 所有出站请求都经过这里，保证同一套规则：
 * 只允许 http/https、每次跳转前重新校验目标地址、限制响应体大小、只处理 HTML。
 */
class SafeHtmlFetcher(
    private val maxRedirects: Int = NetworkClient.MAX_REDIRECTS,
    private val maxBodyBytes: Long = NetworkClient.MAX_BODY_BYTES,
    private val maxAttempts: Int = 2
) {

    sealed interface Result {
        data class Ok(val html: String, val finalUrl: String) : Result
        data class Error(val reason: String, val retryable: Boolean = true) : Result
    }

    suspend fun fetch(rawUrl: String): Result = withContext(Dispatchers.IO) {
        var last: Result = Result.Error("抓取失败")
        repeat(maxAttempts) { attempt ->
            val result = runCatching { fetchFollowingRedirects(rawUrl) }
                .getOrElse { error -> Result.Error(friendlyMessage(error)) }
            if (result is Result.Ok) return@withContext result
            last = result
            if (result is Result.Error && !result.retryable) return@withContext result
            if (attempt < maxAttempts - 1) {
                runCatching { Thread.sleep(400L * (attempt + 1)) }
            }
        }
        last
    }

    private fun fetchFollowingRedirects(startUrl: String): Result {
        var current = startUrl
        var redirects = 0

        while (true) {
            when (val check = UrlValidator.validateBlocking(current)) {
                is UrlValidator.Result.Invalid -> return Result.Error(check.reason, retryable = false)
                is UrlValidator.Result.Valid -> current = check.url
            }

            val request = Request.Builder()
                .url(current)
                .header("User-Agent", NetworkClient.USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build()

            val response: Response = NetworkClient.client.newCall(request).execute()
            response.use { resp ->
                if (resp.isRedirect) {
                    redirects++
                    if (redirects > maxRedirects) return Result.Error("重定向次数过多", retryable = false)
                    val location = resp.header("Location")
                        ?: return Result.Error("重定向缺少目标地址", retryable = false)
                    val next = current.toHttpUrlOrNull()?.resolve(location)?.toString()
                        ?: return Result.Error("重定向地址无效", retryable = false)
                    current = next
                    return@use
                }

                if (!resp.isSuccessful) {
                    return Result.Error("网页返回 ${resp.code}", retryable = resp.code >= 500)
                }

                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html", ignoreCase = true)) {
                    return Result.Error("不是 HTML 页面", retryable = false)
                }

                val body = resp.body ?: return Result.Error("页面内容为空")
                if (body.contentLength() > maxBodyBytes) {
                    return Result.Error("页面体积超过限制", retryable = false)
                }

                val html = readBounded(body)
                if (html.isBlank()) return Result.Error("页面内容为空")
                return Result.Ok(html, current)
            }
        }
    }

    private fun readBounded(body: okhttp3.ResponseBody): String {
        val source = body.source()
        source.request(maxBodyBytes)
        val buffer = source.buffer
        val size = minOf(buffer.size, maxBodyBytes)
        val bytes = buffer.readByteArray(size)
        val charset = runCatching { body.contentType()?.charset() }.getOrNull() ?: Charsets.UTF_8
        return runCatching { String(bytes, charset) }.getOrDefault(String(bytes, Charsets.UTF_8))
    }

    private fun friendlyMessage(error: Throwable): String = when (error) {
        is UnknownHostException -> "域名无法解析"
        is SocketTimeoutException -> "连接超时"
        is SSLException -> "证书校验失败"
        is IOException -> "网络异常"
        else -> "抓取失败"
    }
}
