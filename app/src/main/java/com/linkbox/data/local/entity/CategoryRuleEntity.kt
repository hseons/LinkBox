package com.linkbox.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * v1.3：用户自定义分类规则。命中优先级高于内置规则。
 * 一条规则可以只有域名，也可以只有关键词，三者都是「命中即加分」。
 */
@Entity(
    tableName = "category_rules",
    indices = [Index(value = ["category_id"])],
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CategoryRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    val domain: String? = null,
    @ColumnInfo(name = "title_keywords") val titleKeywords: String? = null,
    @ColumnInfo(name = "desc_keywords") val descKeywords: String? = null,
    val priority: Int = 0,
    val enabled: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
) {
    val isEmpty: Boolean
        get() = domain.isNullOrBlank() && titleKeywords.isNullOrBlank() && descKeywords.isNullOrBlank()

    fun domainList(): List<String> =
        domain.orEmpty().split(',', '，').map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    fun titleKeywordList(): List<String> =
        titleKeywords.orEmpty().split(',', '，').map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    fun descKeywordList(): List<String> =
        descKeywords.orEmpty().split(',', '，').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
}
