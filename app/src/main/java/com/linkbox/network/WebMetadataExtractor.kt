package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException

/**
 * 网页元数据提取器。
 *
 * 设计原则：
 * 1. 各字段独立提取，一个字段缺失不影响其他字段。
 * 2. 任何异常都只返回 Failure，绝不抛出到调用方。
 * 3. 只处理 HTML，限制响应体大小，每一跳重定向都重新校验地址。
 */
class WebMetadataExtractor(
    private val maxRedirects: Int = NetworkClient.MAX_REDIRECTS,
    private val maxBodyBytes: Long = NetworkClient.MAX_BODY_BYTES,
    private val maxAttempts: Int = 2
) {

    suspend fun extract(rawUrl: String): MetadataResult {
        val result = withTimeoutOrNull(NetworkClient.TOTAL_PARSE_TIMEOUT_MS) {
            withContext(Dispatchers.IO) { attemptWithRetry(rawUrl) }
        }
        return result ?: MetadataResult.Failure("解析超时")
    }

    private fun attemptWithRetry(rawUrl: String): MetadataResult {
        var last: MetadataResult = MetadataResult.Failure("解析失败")
        repeat(maxAttempts) { index ->
            val result = runCatching { fetchFollowingRedirects(rawUrl) }
                .getOrElse { e -> MetadataResult.Failure(friendlyMessage(e)) }
            if (result is MetadataResult.Success) return result
            last = result
            // 只有网络类错误才重试，4xx/5xx 与格式错误重试没有意义。
            if (result is MetadataResult.Failure && !result.retryable) return result
            if (index < maxAttempts - 1) Thread.sleep(400L * (index + 1))
        }
        return last
    }

    private fun fetchFollowingRedirects(startUrl: String): MetadataResult {
        var current = startUrl
        var redirects = 0
        while (true) {
            when (val check = UrlValidator.validateBlocking(current)) {
                is UrlValidator.Result.Invalid -> return MetadataResult.Failure(check.reason)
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
                    if (redirects > maxRedirects) return MetadataResult.Failure("重定向次数过多")
                    val location = resp.header("Location") ?: return MetadataResult.Failure("重定向缺少目标地址")
                    val next = current.toHttpUrlOrNull()?.resolve(location)?.toString()
                        ?: return MetadataResult.Failure("重定向地址无效")
                    current = next
                    return@use
                }

                if (!resp.isSuccessful) {
                    return MetadataResult.Failure("网页返回 ${resp.code}", retryable = resp.code >= 500)
                }

                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html", ignoreCase = true)) {
                    return MetadataResult.Failure("不是 HTML 页面")
                }

                val body = resp.body ?: return MetadataResult.Failure("页面内容为空")
                val declaredLength = body.contentLength()
                if (declaredLength > maxBodyBytes) return MetadataResult.Failure("页面体积超过限制")

                val html = readBounded(body)
                if (html.isBlank()) return MetadataResult.Failure("页面内容为空")
                return parse(html, current)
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

    private fun parse(html: String, url: String): MetadataResult {
        val document = runCatching { Jsoup.parse(html, url) }
            .getOrElse { return MetadataResult.Failure("HTML 解析失败") }
        val metadata = readMetadata(document, url)
        val hasTitle = !metadata.title.isNullOrBlank()
        val complete = hasTitle && !metadata.description.isNullOrBlank() && !metadata.imageUrl.isNullOrBlank()
        return MetadataResult.Success(metadata, partial = !complete)
    }

    /** 字段按 PRD 优先级独立提取。 */
    private fun readMetadata(document: Document, url: String): WebMetadata {
        val title = firstNonBlank(
            metaContent(document, "property", "og:title"),
            metaContent(document, "name", "twitter:title"),
            document.title()?.trim()
        )
        val description = firstNonBlank(
            metaContent(document, "property", "og:description"),
            metaContent(document, "name", "description"),
            metaContent(document, "name", "twitter:description")
        )
        val image = firstNonBlank(
            absolute(document, "property", "og:image"),
            absolute(document, "name", "twitter:image"),
            absolute(document, "name", "twitter:image:src")
        )
        val siteName = firstNonBlank(
            metaContent(document, "property", "og:site_name"),
            UrlNormalizer.hostOf(url)
        )
        val favicon = firstNonBlank(
            faviconFromLinks(document),
            defaultFavicon(url)
        )
        return WebMetadata(
            originalUrl = url,
            title = title,
            description = description,
            imageUrl = image,
            siteName = siteName,
            faviconUrl = favicon
        )
    }

    private fun metaContent(document: Document, attr: String, value: String): String? =
        runCatching {
            document.selectFirst("meta[$attr=\"$value\"]")?.attr("content")?.trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun absolute(document: Document, attr: String, value: String): String? =
        runCatching {
            val element = document.selectFirst("meta[$attr=\"$value\"]") ?: return null
            element.absUrl("content").ifBlank { element.attr("content") }.trim()
        }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun faviconFromLinks(document: Document): String? =
        runCatching {
            document.select("link[rel]").firstOrNull { link ->
                val rel = link.attr("rel").lowercase()
                rel.contains("icon") || rel.contains("apple-touch-icon")
            }?.absUrl("href")?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()

    private fun defaultFavicon(url: String): String? =
        runCatching {
            val httpUrl = url.toHttpUrlOrNull() ?: return null
            "${httpUrl.scheme}://${httpUrl.host}/favicon.ico"
        }.getOrNull()

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    private fun friendlyMessage(error: Throwable): String = when (error) {
        is java.net.UnknownHostException -> "域名无法解析"
        is java.net.SocketTimeoutException -> "连接超时"
        is javax.net.ssl.SSLException -> "证书校验失败"
        is IOException -> "网络异常"
        else -> "解析失败"
    }
}
