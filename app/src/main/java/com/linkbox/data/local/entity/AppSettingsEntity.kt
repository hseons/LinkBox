package com.linkbox.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** 单行设置表，id 恒为 1。 */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "theme_mode") val themeMode: String = ThemeMode.SYSTEM.value,
    @ColumnInfo(name = "default_sort") val defaultSort: String = SortOption.CREATED_DESC.value,
    @ColumnInfo(name = "list_density") val listDensity: String = ListDensity.STANDARD.value,
    @ColumnInfo(name = "clipboard_enabled") val clipboardEnabled: Boolean = true,
    /** v1.1：应用在前台时自动读取剪贴板并给出保存建议。 */
    @ColumnInfo(name = "auto_clipboard_enabled", defaultValue = "0") val autoClipboardEnabled: Boolean = false,
    @ColumnInfo(name = "show_cover") val showCover: Boolean = true,
    /** v1.2：保存链接后是否自动抓取正文用于离线阅读。 */
    @ColumnInfo(name = "auto_offline_article", defaultValue = "0") val autoOfflineArticle: Boolean = false,
    /** v1.4：可选 AI 摘要配置（OpenAI 兼容接口）。 */
    @ColumnInfo(name = "ai_endpoint", defaultValue = "") val aiEndpoint: String = "",
    @ColumnInfo(name = "ai_model", defaultValue = "") val aiModel: String = "",
    @ColumnInfo(name = "ai_api_key", defaultValue = "") val aiApiKey: String = "",
    /** v1.3：保存链接后把封面下载到本地。 */
    @ColumnInfo(name = "auto_cover", defaultValue = "0") val autoCover: Boolean = false,
    /** v1.2：阅读页字号倍率。 */
    @ColumnInfo(name = "reader_font_scale", defaultValue = "1.0") val readerFontScale: Float = 1.0f,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

enum class ThemeMode(val value: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark");

    companion object {
        fun of(value: String?): ThemeMode = entries.firstOrNull { it.value == value } ?: SYSTEM
    }
}

enum class SortOption(val value: String, val label: String) {
    CREATED_DESC("created_desc", "最新保存"),
    CREATED_ASC("created_asc", "最早保存"),
    TITLE_ASC("title_asc", "标题 A→Z"),
    LAST_OPENED_DESC("last_opened_desc", "最近打开");

    companion object {
        fun of(value: String?): SortOption = entries.firstOrNull { it.value == value } ?: CREATED_DESC
    }
}

enum class ListDensity(val value: String) {
    STANDARD("standard"), COMPACT("compact");

    companion object {
        fun of(value: String?): ListDensity = entries.firstOrNull { it.value == value } ?: STANDARD
    }
}
