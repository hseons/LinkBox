package com.linkbox

import com.linkbox.data.backup.MarkdownExporter
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.model.LinkWithMeta
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownExporterTest {

    private val tech = CategoryEntity(id = 1, name = "技术开发", icon = "code", color = "#000000")
    private val other = CategoryEntity(id = 2, name = "其他收藏", icon = "bookmark", color = "#000000")

    private fun item(
        id: Long,
        title: String,
        url: String,
        category: CategoryEntity,
        tags: List<TagEntity> = emptyList(),
        note: String? = null,
        favorite: Boolean = false
    ) = LinkWithMeta(
        link = LinkEntity(
            id = id,
            originalUrl = url,
            normalizedUrl = url,
            title = title,
            categoryId = category.id,
            note = note,
            isFavorite = favorite,
            createdAt = 1_700_000_000_000 + id * 1000,
            updatedAt = 1_700_000_000_000 + id * 1000
        ),
        category = category,
        tags = tags
    )

    @Test
    fun `导出包含标题链接与分类分组`() {
        val md = MarkdownExporter.build(
            listOf(
                item(1, "Compose 笔记", "https://developer.android.com/compose", tech),
                item(2, "随手一存", "https://example.com/a", other)
            )
        )
        assertTrue(md.contains("# LinkBox 导出"))
        assertTrue(md.contains("## 技术开发（1）"))
        assertTrue(md.contains("## 其他收藏（1）"))
        assertTrue(md.contains("[Compose 笔记](https://developer.android.com/compose)"))
        assertTrue(md.contains("`developer.android.com`"))
    }

    @Test
    fun `标签 备注 收藏 标记都会写进去`() {
        val md = MarkdownExporter.build(
            listOf(
                item(
                    id = 3,
                    title = "带标签的文章",
                    url = "https://example.com/b",
                    category = tech,
                    tags = listOf(TagEntity(id = 1, name = "Kotlin")),
                    note = "以后再看",
                    favorite = true
                )
            )
        )
        assertTrue(md.contains("#Kotlin"))
        assertTrue(md.contains("> 以后再看"))
        assertTrue(md.contains("★"))
    }

    @Test
    fun `空列表也能导出`() {
        val md = MarkdownExporter.build(emptyList())
        assertTrue(md.contains("没有可导出的链接"))
    }

    @Test
    fun `分类顺序固定 学习资料在前 其他在后`() {
        val md = MarkdownExporter.build(
            listOf(
                item(4, "杂项", "https://example.com/c", other),
                item(5, "技术", "https://example.com/d", tech)
            )
        )
        assertTrue(md.indexOf("## 技术开发") < md.indexOf("## 其他收藏"))
    }
}
