package com.linkbox.domain.category

import com.linkbox.data.local.entity.CategoryEntity

/** 系统默认分类，只初始化一次，不可真正删除（可隐藏）。 */
object DefaultCategories {

    const val LEARNING = "学习资料"
    const val TECH = "技术开发"
    const val SHOPPING = "购物清单"
    const val VIDEO = "视频内容"
    const val NEWS = "新闻资讯"
    const val OTHER = "其他收藏"

    data class Definition(val name: String, val icon: String, val color: String, val sortOrder: Int)

    val ALL: List<Definition> = listOf(
        Definition(LEARNING, "book", "#8C6A3F", 0),
        Definition(TECH, "code", "#3F5E8C", 1),
        Definition(SHOPPING, "shopping", "#8C4A4A", 2),
        Definition(VIDEO, "video", "#4A6B5A", 3),
        Definition(NEWS, "news", "#6B6B68", 4),
        Definition(OTHER, "bookmark", "#7A6F63", 5)
    )

    fun entities(now: Long = System.currentTimeMillis()): List<CategoryEntity> =
        ALL.map { definition ->
            CategoryEntity(
                name = definition.name,
                icon = definition.icon,
                color = definition.color,
                isDefault = true,
                isHidden = false,
                sortOrder = definition.sortOrder,
                createdAt = now
            )
        }

    fun fallbackName(): String = OTHER
}
