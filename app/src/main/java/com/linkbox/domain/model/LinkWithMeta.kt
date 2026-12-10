package com.linkbox.domain.model

import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.TagEntity

/** 列表与详情页使用的组合模型。 */
data class LinkWithMeta(
    val link: LinkEntity,
    val category: CategoryEntity?,
    val tags: List<TagEntity>
) {
    val host: String
        get() = com.linkbox.network.UrlNormalizer.hostOf(link.originalUrl)
}

sealed interface AddLinkOutcome {
    data class Added(val linkId: Long) : AddLinkOutcome
    data class Duplicate(val existingId: Long) : AddLinkOutcome
    data class Rejected(val reason: String) : AddLinkOutcome
}

/** 链接列表筛选条件。 */
data class LinkFilter(
    val query: String = "",
    val categoryId: Long? = null,
    val tagId: Long? = null,
    val onlyFavorites: Boolean = false,
    val onlyReadLater: Boolean = false,
    val readState: ReadState = ReadState.ALL,
    val timeRange: TimeRange = TimeRange.ALL,
    val sort: SortOptionValue = SortOptionValue.CREATED_DESC
) {
    val isActive: Boolean
        get() = query.isNotBlank() || categoryId != null || tagId != null || onlyFavorites ||
            onlyReadLater || readState != ReadState.ALL || timeRange != TimeRange.ALL
}

/** v1.1 增强搜索：按保存时间筛选。 */
enum class TimeRange(val label: String, val days: Int) {
    ALL("不限时间", 0),
    TODAY("今天", 1),
    WEEK("近 7 天", 7),
    MONTH("近 30 天", 30)
}

enum class ReadState { ALL, UNREAD, READ }

enum class SortOptionValue { CREATED_DESC, CREATED_ASC, TITLE_ASC, LAST_OPENED_DESC }
