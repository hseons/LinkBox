package com.linkbox.data.repository

import com.linkbox.data.local.database.SettingsDao
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.data.local.entity.SortOption
import com.linkbox.data.local.entity.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val settingsDao: SettingsDao) {

    val settings: Flow<AppSettingsEntity> = settingsDao.observe().map { it ?: AppSettingsEntity() }

    suspend fun current(): AppSettingsEntity {
        settingsDao.get()?.let { return it }
        val fresh = AppSettingsEntity()
        settingsDao.upsert(fresh)
        return fresh
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode.value) }

    suspend fun setDefaultSort(sort: SortOption) = update { it.copy(defaultSort = sort.value) }

    suspend fun setListDensity(density: ListDensity) = update { it.copy(listDensity = density.value) }

    suspend fun setClipboardEnabled(enabled: Boolean) = update { it.copy(clipboardEnabled = enabled) }

    suspend fun setShowCover(enabled: Boolean) = update { it.copy(showCover = enabled) }

    /** v1.1：前台自动识别剪贴板开关。 */
    suspend fun setAutoClipboardEnabled(enabled: Boolean) =
        update { it.copy(autoClipboardEnabled = enabled) }

    /** v1.2：保存链接后自动抓取正文。 */
    suspend fun setAutoOfflineArticle(enabled: Boolean) = update { it.copy(autoOfflineArticle = enabled) }

    /** v1.4：AI 摘要接口配置（密钥只存本机）。 */
    suspend fun setAiConfig(endpoint: String, model: String, apiKey: String) =
        update { it.copy(aiEndpoint = endpoint.trim(), aiModel = model.trim(), aiApiKey = apiKey.trim()) }

    suspend fun clearAiConfig() = update { it.copy(aiEndpoint = "", aiModel = "", aiApiKey = "") }

    /** v1.3：保存链接后把封面缓存到本地。 */
    suspend fun setAutoCover(enabled: Boolean) = update { it.copy(autoCover = enabled) }

    /** v1.2：阅读页字号倍率。 */
    suspend fun setReaderFontScale(scale: Float) =
        update { it.copy(readerFontScale = scale.coerceIn(0.85f, 1.6f)) }

    private suspend fun update(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = current()
        settingsDao.upsert(transform(current).copy(id = 1, updatedAt = System.currentTimeMillis()))
    }
}
