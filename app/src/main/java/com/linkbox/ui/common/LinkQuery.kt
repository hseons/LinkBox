package com.linkbox.ui.common

import com.linkbox.domain.model.LinkFilter
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.domain.model.ReadState
import com.linkbox.domain.model.SortOptionValue
import com.linkbox.domain.model.TimeRange
import com.linkbox.network.UrlNormalizer

/** 纯函数筛选，方便单元测试；数据量级不大时在内存里过滤足够快。 */
object LinkQuery {

    fun apply(items: List<LinkWithMeta>, filter: LinkFilter, now: Long = System.currentTimeMillis()): List<LinkWithMeta> {
        val keyword = filter.query.trim().lowercase()
        val since = when (filter.timeRange) {
            TimeRange.ALL -> 0L
            TimeRange.TODAY -> startOfToday(now)
            else -> now - filter.timeRange.days * DAY_MS
        }
        val filtered = items.filter { item ->
            val link = item.link
            if (link.isArchived) return@filter false
            if (filter.onlyFavorites && !link.isFavorite) return@filter false
            if (filter.onlyReadLater && !link.readLater) return@filter false
            when (filter.readState) {
                ReadState.READ -> if (!link.isRead) return@filter false
                ReadState.UNREAD -> if (link.isRead) return@filter false
                ReadState.ALL -> Unit
            }
            if (filter.categoryId != null && link.categoryId != filter.categoryId) return@filter false
            if (filter.tagId != null && item.tags.none { it.id == filter.tagId }) return@filter false
            if (since > 0L && link.createdAt < since) return@filter false
            if (keyword.isNotEmpty() && !matches(item, keyword)) return@filter false
            true
        }
        return sort(filtered, filter.sort)
    }

    fun matches(item: LinkWithMeta, keyword: String): Boolean {
        val link = item.link
        if (link.title?.lowercase()?.contains(keyword) == true) return true
        if (link.description?.lowercase()?.contains(keyword) == true) return true
        if (link.note?.lowercase()?.contains(keyword) == true) return true
        if (link.siteName?.lowercase()?.contains(keyword) == true) return true
        if (link.originalUrl.lowercase().contains(keyword)) return true
        if (UrlNormalizer.hostOf(link.originalUrl).contains(keyword)) return true
        if (item.category?.name?.lowercase()?.contains(keyword) == true) return true
        return item.tags.any { it.name.lowercase().contains(keyword) }
    }

    /** 当天 00:00 的时间戳。 */
    fun startOfToday(now: Long): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.timeInMillis = now
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private const val DAY_MS = 86_400_000L

    fun sort(items: List<LinkWithMeta>, sort: SortOptionValue): List<LinkWithMeta> = when (sort) {
        SortOptionValue.CREATED_DESC -> items.sortedByDescending { it.link.createdAt }
        SortOptionValue.CREATED_ASC -> items.sortedBy { it.link.createdAt }
        SortOptionValue.TITLE_ASC -> items.sortedBy { (it.link.title ?: it.link.normalizedUrl).lowercase() }
        SortOptionValue.LAST_OPENED_DESC -> items.sortedByDescending { it.link.lastOpenedAt ?: it.link.createdAt }
    }
}
