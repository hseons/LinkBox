package com.linkbox.ui.settings

import android.net.Uri
import com.linkbox.network.AiSummaryService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.backup.BackupJson
import com.linkbox.data.backup.RestoreManager
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.data.local.entity.ThemeMode
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val linkCount: Int = 0,
    val categoryCount: Int = 0,
    val tagCount: Int = 0,
    val coverCacheCount: Int = 0,
    val coverCacheBytes: Long = 0L,
    val busy: Boolean = false
)

data class PendingRestore(val payload: BackupJson.Payload, val fileName: String)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val repository = container.linkRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    private val busyState = MutableStateFlow(false)
    private val coverStats = MutableStateFlow(0 to 0L)
    val pendingRestore = MutableStateFlow<PendingRestore?>(null)

    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        repository.totalCount,
        container.categoryRepository.allCategories,
        container.categoryRepository.tags
    ) { settings, linkCount, categories, tags ->
        SettingsUiState(
            settings = settings,
            linkCount = linkCount,
            categoryCount = categories.size,
            tagCount = tags.size
        )
    }.combine(coverStats) { state, stats ->
        state.copy(coverCacheCount = stats.first, coverCacheBytes = stats.second)
    }.combine(busyState) { state, busy -> state.copy(busy = busy) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDensity(density: ListDensity) {
        viewModelScope.launch { settingsRepository.setListDensity(density) }
    }

    fun setShowCover(value: Boolean) {
        viewModelScope.launch { settingsRepository.setShowCover(value) }
    }

    /** v1.2：保存链接后自动抓取正文。 */
    fun setAutoOfflineArticle(value: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoOfflineArticle(value) }
    }

    /** v1.2：阅读字号倍率。 */
    fun setReaderFontScale(scale: Float) {
        viewModelScope.launch { settingsRepository.setReaderFontScale(scale) }
    }

    fun setClipboardEnabled(value: Boolean) {
        viewModelScope.launch { settingsRepository.setClipboardEnabled(value) }
    }

    /** v1.1：前台自动识别剪贴板。 */
    fun setAutoClipboardEnabled(value: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoClipboardEnabled(value) }
    }

    /** v1.3：保存链接后自动缓存封面。 */
    fun setAutoCover(value: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoCover(value) }
    }

    /** 刷新封面缓存统计（进入设置页时调用）。 */
    fun refreshCoverStats() {
        viewModelScope.launch {
            val count = container.linkRepository.links.firstOrNull()
                ?.count { !it.link.coverPath.isNullOrBlank() } ?: 0
            val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                container.coverStorage.totalBytes()
            }
            coverStats.value = count to bytes
        }
    }

    fun clearCoverCache() {
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                container.coverStorage.clearAll()
            }
            container.linkRepository.links.firstOrNull()?.forEach { item ->
                if (!item.link.coverPath.isNullOrBlank()) {
                    container.linkRepository.clearCoverCache(item.link.id)
                }
            }
            coverStats.value = 0 to 0L
            _messages.tryEmit(SnackMessage("封面缓存已清理"))
        }
    }

    /** v1.4：保存 AI 接口配置。 */
    fun saveAiConfig(endpoint: String, model: String, apiKey: String) {
        viewModelScope.launch {
            settingsRepository.setAiConfig(endpoint, model, apiKey)
            _messages.tryEmit(SnackMessage("AI 接口配置已保存"))
        }
    }

    fun clearAiConfig() {
        viewModelScope.launch {
            settingsRepository.clearAiConfig()
            _messages.tryEmit(SnackMessage("已清除 AI 配置"))
        }
    }

    /** v1.4：导入浏览器书签 HTML。 */
    fun importBookmarks(
        uri: Uri,
        mode: com.linkbox.data.backup.BookmarkImportManager.FolderMode =
            com.linkbox.data.backup.BookmarkImportManager.FolderMode.AS_TAG
    ) {
        viewModelScope.launch {
            busyState.value = true
            val result = container.bookmarkImportManager.importFrom(uri, mode)
            busyState.value = false
            result.fold(
                onSuccess = { summary ->
                    _messages.tryEmit(
                        SnackMessage(
                            "导入完成：新增 ${summary.added} 条，跳过重复 ${summary.duplicate} 条" +
                                if (summary.rejected > 0) "，${summary.rejected} 条无法保存" else ""
                        )
                    )
                },
                onFailure = { error ->
                    _messages.tryEmit(SnackMessage("导入失败：${error.message ?: "文件不可用"}"))
                }
            )
        }
    }

    /** v1.4：导出 Markdown。 */
    fun exportMarkdown(uri: Uri) {
        viewModelScope.launch {
            busyState.value = true
            val result = container.markdownExportManager.export(uri)
            busyState.value = false
            result.fold(
                onSuccess = { count -> _messages.tryEmit(SnackMessage("已导出 $count 条链接到 Markdown")) },
                onFailure = { error -> _messages.tryEmit(SnackMessage("导出失败：${error.message ?: "写入被拒绝"}")) }
            )
        }
    }

    fun markdownFileName(): String = com.linkbox.data.backup.MarkdownExporter.suggestedFileName()

    fun aiStatus(state: SettingsUiState): String {
        val config = AiSummaryService.Config(state.settings.aiEndpoint, state.settings.aiModel, state.settings.aiApiKey)
        return if (config.isReady) "已配置 · ${state.settings.aiModel}" else "未配置（可选，用你自己的 OpenAI 兼容接口）"
    }

    fun suggestedBackupName(): String = container.backupManager.suggestedFileName()

    fun export(uri: Uri) {
        viewModelScope.launch {
            busyState.value = true
            val result = container.backupManager.exportTo(uri)
            busyState.value = false
            result.fold(
                onSuccess = { data ->
                    _messages.tryEmit(SnackMessage("已导出 ${data.linkCount} 条链接"))
                },
                onFailure = { error ->
                    _messages.tryEmit(SnackMessage("导出失败：${error.message ?: "写入被拒绝"}"))
                }
            )
        }
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            busyState.value = true
            val result = container.restoreManager.read(uri)
            busyState.value = false
            result.fold(
                onSuccess = { payload ->
                    pendingRestore.value = PendingRestore(payload, payload.createdAt ?: "所选文件")
                },
                onFailure = { error ->
                    _messages.tryEmit(SnackMessage("备份校验失败：${error.message ?: "文件不可用"}"))
                }
            )
        }
    }

    fun cancelRestore() {
        pendingRestore.value = null
    }

    fun applyRestore(mode: RestoreManager.Mode) {
        val pending = pendingRestore.value ?: return
        pendingRestore.value = null
        viewModelScope.launch {
            busyState.value = true
            val result = container.restoreManager.apply(pending.payload, mode)
            busyState.value = false
            result.fold(
                onSuccess = { summary ->
                    val action = if (mode == RestoreManager.Mode.REPLACE) "完整恢复" else "合并恢复"
                    _messages.tryEmit(
                        SnackMessage("${action}完成：新增 ${summary.linksAdded} 条，跳过重复 ${summary.linksSkipped} 条")
                    )
                },
                onFailure = { error ->
                    _messages.tryEmit(SnackMessage("恢复失败，数据未改动：${error.message ?: "未知错误"}"))
                }
            )
        }
    }
}
