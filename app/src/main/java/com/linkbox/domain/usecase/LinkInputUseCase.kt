package com.linkbox.domain.usecase

import com.linkbox.network.UrlNormalizer

/**
 * 从分享文本或剪贴板内容中提取链接。
 * 分享文本经常是「标题 + 一段话 + 链接」，因此不能整段当 URL。
 */
object UrlExtractor {

    private val URL_REGEX = Regex(
        "(?i)\\b(?:https?://|www\\.)[^\\s<>\"'`（）【】「」《》，。；！？]+"
    )

    private val TRAILING_JUNK = charArrayOf(
        ',', '.', ';', ':', '!', '?', ')', ']', '}', '>', '、', '。', '，', '；', '：',
        '！', '？', '）', '】', '》', '」', '』', '"', '\''
    )

    data class Extracted(val urls: List<String>, val seenDuplicates: Int)

    fun extract(text: String?): Extracted {
        if (text.isNullOrBlank()) return Extracted(emptyList(), 0)
        val found = URL_REGEX.findAll(text).map { match -> clean(match.value) }.filter { it.isNotBlank() }
        val unique = LinkedHashMap<String, String>()
        var duplicates = 0
        found.forEach { url ->
            val key = UrlNormalizer.normalize(url)
            if (unique.containsKey(key)) {
                duplicates++
            } else {
                unique[key] = url
            }
        }
        return Extracted(unique.values.toList(), duplicates)
    }

    private fun clean(raw: String): String {
        var value = raw.trim()
        while (value.isNotEmpty() && TRAILING_JUNK.contains(value.last())) {
            value = value.dropLast(1)
        }
        return value
    }
}
