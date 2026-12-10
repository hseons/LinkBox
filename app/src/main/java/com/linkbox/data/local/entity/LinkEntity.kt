package com.linkbox.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "links",
    indices = [
        Index(value = ["normalized_url"], unique = true),
        Index(value = ["category_id"]),
        Index(value = ["created_at"]),
        Index(value = ["is_favorite"]),
        Index(value = ["is_read"]),
        Index(value = ["read_later"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class LinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "original_url") val originalUrl: String,
    @ColumnInfo(name = "normalized_url") val normalizedUrl: String,
    val title: String? = null,
    val description: String? = null,
    @ColumnInfo(name = "image_url") val imageUrl: String? = null,
    @ColumnInfo(name = "favicon_url") val faviconUrl: String? = null,
    @ColumnInfo(name = "site_name") val siteName: String? = null,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    @ColumnInfo(name = "source_app") val sourceApp: String? = null,
    val note: String? = null,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_read") val isRead: Boolean = false,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean = false,
    @ColumnInfo(name = "read_later") val readLater: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long? = null,
    @ColumnInfo(name = "metadata_status") val metadataStatus: String = MetadataStatus.PENDING.name,
    /** 用户手动改过分类后置为 true，自动分类不再覆盖。 */
    @ColumnInfo(name = "category_locked") val categoryLocked: Boolean = false,
    /** v1.3：本地封面文件路径，为空时回落到 imageUrl。 */
    @ColumnInfo(name = "cover_path") val coverPath: String? = null,
    /** v1.4：可选的 AI 摘要（用户手动生成）。 */
    @ColumnInfo(name = "ai_summary") val aiSummary: String? = null,
    @ColumnInfo(name = "ai_summary_at") val aiSummaryAt: Long? = null
) {
    /** 列表中展示的标题，标题为空时回落域名，绝不展示空行。 */
    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: normalizedUrl
}
