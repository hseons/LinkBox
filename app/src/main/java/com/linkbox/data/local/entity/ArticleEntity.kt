package com.linkbox.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * v1.2：离线正文。一条链接最多一份正文，随链接删除级联清理。
 * 只保存提取后的纯文本，不保存原始 HTML 和图片。
 */
@Entity(
    tableName = "articles",
    foreignKeys = [
        ForeignKey(
            entity = LinkEntity::class,
            parentColumns = ["id"],
            childColumns = ["link_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ArticleEntity(
    @PrimaryKey @ColumnInfo(name = "link_id") val linkId: Long,
    val title: String? = null,
    val byline: String? = null,
    @ColumnInfo(name = "site_name") val siteName: String? = null,
    val text: String,
    val paragraphs: Int = 0,
    /** 中文按字、英文按词折算的内容量，用于估算阅读时间。 */
    val units: Int = 0,
    @ColumnInfo(name = "reading_minutes") val readingMinutes: Int = 1,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long = System.currentTimeMillis(),
    val status: String = ArticleStatus.SUCCESS.name
)

enum class ArticleStatus {
    SUCCESS,
    PARTIAL,
    FAILED
}
