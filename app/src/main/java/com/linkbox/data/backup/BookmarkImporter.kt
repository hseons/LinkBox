package com.linkbox.data.backup

import org.jsoup.Jsoup

/**
 * 浏览器书签导入解析（v1.4）。
 *
 * 支持 Chrome / Edge / Firefox / Safari 导出的 Netscape 书签 HTML：
 * 按文档顺序记录「最近出现的 H3 标题」作为该链接所在文件夹名。
 * 只做解析，不碰数据库，方便单元测试。
 */
object BookmarkImporter {

    data class Entry(val url: String, val title: String?, val folder: String?)

    data class Parsed(val entries: List<Entry>, val folders: List<String>) {
        val count: Int get() = entries.size
    }

    fun parse(html: String): Parsed {
        if (html.isBlank()) return Parsed(emptyList(), emptyList())
        val document = runCatching { Jsoup.parse(html) }.getOrNull()
            ?: return Parsed(emptyList(), emptyList())

        val entries = mutableListOf<Entry>()
        val folders = LinkedHashSet<String>()
        val seen = HashSet<String>()
        var currentFolder: String? = null

        document.select("h3, a[href]").forEach { element ->
            if (element.tagName().equals("h3", ignoreCase = true)) {
                val name = element.text().trim()
                if (name.isNotEmpty()) {
                    currentFolder = name
                    folders += name
                }
                return@forEach
            }
            val href = element.attr("href").trim()
            if (!href.startsWith("http://") && !href.startsWith("https://")) return@forEach
            if (!seen.add(href)) return@forEach
            val title = element.text().trim().takeIf { it.isNotEmpty() }
            entries += Entry(url = href, title = title, folder = currentFolder)
        }
        return Parsed(entries, folders.toList())
    }

    /** 判断是不是书签文件：含 <!DOCTYPE NETSCAPE-Bookmark-file 或大量 A 标签。 */
    fun looksLikeBookmarks(html: String): Boolean {
        val lower = html.take(4096).lowercase()
        return lower.contains("netscape-bookmark-file") ||
            (lower.contains("<dl") && lower.contains("<a href"))
    }
}
