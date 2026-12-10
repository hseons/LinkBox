package com.linkbox

import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.model.LinkFilter
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.domain.model.ReadState
import com.linkbox.domain.model.SortOptionValue
import com.linkbox.domain.model.TimeRange
import com.linkbox.ui.common.LinkQuery
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkQueryTest {

    private val category = CategoryEntity(id = 2, name = "技术开发", icon = "code", color = "#000000")
    private val tag = TagEntity(id = 5, name = "Kotlin")

    private fun item(
        id: Long,
        title: String,
        host: String,
        favorite: Boolean = false,
        read: Boolean = false,
        createdAt: Long = id * 1000
    ) = LinkWithMeta(
        link = LinkEntity(
            id = id,
            originalUrl = "https://$host/path",
            normalizedUrl = "https://$host/path",
            title = title,
            categoryId = 2,
            isFavorite = favorite,
            isRead = read,
            createdAt = createdAt,
            updatedAt = createdAt
        ),
        category = category,
        tags = listOf(tag)
    )

    private val items = listOf(
        item(1, "Kotlin 协程入门", "github.com", favorite = true),
        item(2, "一个视频", "bilibili.com", read = true),
        item(3, "新闻速递", "36kr.com")
    )

    @Test
    fun `按标题搜索`() {
        val result = LinkQuery.apply(items, LinkFilter(query = "协程"))
        assertEquals(1, result.size)
        assertEquals(1L, result.first().link.id)
    }

    @Test
    fun `按域名搜索`() {
        val result = LinkQuery.apply(items, LinkFilter(query = "bilibili"))
        assertEquals(1, result.size)
    }

    @Test
    fun `按标签搜索`() {
        assertEquals(3, LinkQuery.apply(items, LinkFilter(query = "kotlin")).size)
    }

    @Test
    fun `收藏筛选`() {
        assertEquals(1, LinkQuery.apply(items, LinkFilter(onlyFavorites = true)).size)
    }

    @Test
    fun `未读筛选`() {
        val unread = LinkQuery.apply(items, LinkFilter(readState = ReadState.UNREAD))
        assertEquals(2, unread.size)
    }

    @Test
    fun `按标签筛选`() {
        val other = item(4, "别的文章", "example.com").copy(tags = emptyList())
        val result = LinkQuery.apply(items + other, LinkFilter(tagId = 5L))
        assertEquals(3, result.size)
    }

    @Test
    fun `按时间范围筛选只保留近一天`() {
        val now = System.currentTimeMillis()
        val fresh = item(10, "刚保存", "github.com", createdAt = now - 60_000)
        val old = item(11, "很久以前", "github.com", createdAt = now - 10 * 86_400_000L)
        val result = LinkQuery.apply(listOf(fresh, old), LinkFilter(timeRange = TimeRange.WEEK), now)
        assertEquals(listOf(10L), result.map { it.link.id })
    }

    @Test
    fun `按时间倒序`() {
        val sorted = LinkQuery.apply(items, LinkFilter(sort = SortOptionValue.CREATED_DESC))
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.link.id })
    }
}
