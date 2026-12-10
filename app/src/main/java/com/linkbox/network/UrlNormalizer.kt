package com.linkbox.network

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * URL 规范化：用于重复检测。
 * 规则：小写 scheme/host、去 fragment、去默认端口、去末尾多余的 "/"、
 * 去掉常见跟踪参数后按参数名排序，保证同一篇文章不同分享来源得到同一 key。
 */
object UrlNormalizer {

    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "fbclid", "gclid", "dclid", "msclkid", "yclid",
        "spm", "scm", "from", "from_source", "share_source", "share_token", "share_medium",
        "sharer", "share_from", "ref", "refer", "referer", "referrer",
        "scene", "srcid", "clicktime", "enterid", "sessionid", "timestamp", "_t", "spmid",
        "isappinstalled", "wxshare", "tt_from", "source", "channel"
    )

    fun normalize(raw: String): String {
        val trimmed = raw.trim().trim('\u3000')
        if (trimmed.isEmpty()) return trimmed
        var candidate = trimmed
        if (!candidate.contains("://")) {
            candidate = "https://$candidate"
        }
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return candidate
        val scheme = uri.scheme?.lowercase() ?: return candidate
        if (scheme != "http" && scheme != "https") return candidate
        val host = uri.host?.lowercase() ?: return candidate
        if (host.isBlank()) return candidate

        val port = uri.port
        val keepPort = port != -1 && !((scheme == "http" && port == 80) || (scheme == "https" && port == 443))

        var path = uri.rawPath.orEmpty()
        if (path.isEmpty()) {
            path = "/"
        } else if (path.length > 1 && path.endsWith("/")) {
            path = path.dropLast(1)
        }

        val query = buildQuery(uri.rawQuery)
        val authority = if (keepPort) "$host:$port" else host
        return buildString {
            append(scheme).append("://").append(authority).append(path)
            if (query.isNotEmpty()) append('?').append(query)
        }
    }

    private fun buildQuery(rawQuery: String?): String {
        if (rawQuery.isNullOrBlank()) return ""
        val kept = rawQuery.split('&')
            .filter { it.isNotBlank() }
            .mapNotNull { pair ->
                val name = pair.substringBefore('=')
                val decoded = decode(name).lowercase()
                if (decoded in TRACKING_PARAMS) null else decode(name) to decode(pair.substringAfter('=', ""))
            }
            .sortedWith(compareBy({ it.first.lowercase() }, { it.second }))
        return kept.joinToString("&") { (name, value) ->
            if (value.isEmpty()) encode(name) else "${encode(name)}=${encode(value)}"
        }
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun encode(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8") }.getOrDefault(value)

    /** 用于展示与匹配的域名，去掉 www 前缀。 */
    fun hostOf(url: String): String {
        val uri = runCatching { URI(if (url.contains("://")) url else "https://$url") }.getOrNull()
        return uri?.host?.lowercase()?.removePrefix("www.") ?: url
    }
}
