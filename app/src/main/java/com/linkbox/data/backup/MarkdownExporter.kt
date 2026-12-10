package com.linkbox.data.backup

import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.network.UrlNormalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 批量导出 Markdown（v1.4）。纯函数，便于单元测试。
 */
object MarkdownExporter {

    fun build(items: List<LinkWithMeta>, generatedAt: Long = System.currentTimeMillis()): String {
        if (items.isEmpty()) return "# LinkBox 导出\n\n没有可导出的链接。\n"

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val builder = StringBuilder()
        builder.append("# LinkBox 导出\n\n")
        builder.append("共 ${items.size} 条 · 导出于 ${dateFormat.format(Date(generatedAt))}\n\n")

        val grouped = items.groupBy { it.category?.name ?: "未分类" }
            .toList()
            .sortedWith(compareBy({ sortKeyOf(it.first) }, { it.first }))

        grouped.forEach { (categoryName, group) ->
            builder.append("## ").append(categoryName).append("（").append(group.size).append("）\n\n")
            group.sortedByDescending { it.link.createdAt }.forEach { item ->
                val link = item.link
                val title = link.displayTitle.replace("[", "\\[").replace("]", "\\]")
                builder.append("- [").append(title).append("](").append(link.originalUrl).append(")")
                builder.append(" — `").append(UrlNormalizer.hostOf(link.originalUrl)).append("`")
                builder.append(" · ").append(dateFormat.format(Date(link.createdAt)))
                if (link.isFavorite) builder.append(" · ★")
                if (link.readLater) builder.append(" · 稍后读")
                builder.append('\n')
                if (item.tags.isNotEmpty()) {
                    builder.append("  ").append(item.tags.joinToString(" ") { "#${it.name}" }).append('\n')
                }
                link.note?.takeIf { it.isNotBlank() }?.let { note ->
                    builder.append("  > ").append(note.replace("\n", " ")).append('\n')
                }
            }
            builder.append('\n')
        }
        return builder.toString()
    }

    private fun sortKeyOf(categoryName: String): Int = when (categoryName) {
        "学习资料" -> 0
        "技术开发" -> 1
        "视频内容" -> 2
        "新闻资讯" -> 3
        "购物清单" -> 4
        "其他收藏" -> 6
        else -> 5
    }

    fun suggestedFileName(now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now))
        return "linkbox-$stamp.md"
    }
}
