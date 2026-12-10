package com.linkbox.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Category
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** 分类图标 key → 图标资源，避免把 Drawable 写进数据库。 */
object CategoryIcons {

    val AVAILABLE: List<String> = listOf("book", "code", "shopping", "video", "news", "bookmark", "folder")

    fun iconOf(key: String?): ImageVector = when (key) {
        "book" -> Icons.AutoMirrored.Filled.MenuBook
        "code" -> Icons.Filled.Code
        "shopping" -> Icons.Filled.ShoppingBag
        "video" -> Icons.Filled.PlayCircle
        "news" -> Icons.Filled.Newspaper
        "bookmark" -> Icons.Filled.Bookmark
        else -> Icons.Filled.Category
    }

    private val palette = listOf(
        "#8C6A3F", "#3F5E8C", "#8C4A4A", "#4A6B5A", "#6B6B68", "#7A6F63", "#5C5470"
    )

    fun colorOf(hex: String?): Color {
        val value = hex?.removePrefix("#")?.toLongOrNull(16)
        return if (value != null && hex.length == 7) {
            Color(0xFF000000 or value)
        } else {
            Color(0xFF7A6F63)
        }
    }

    fun nextColor(index: Int): String = palette[index % palette.size]
}
