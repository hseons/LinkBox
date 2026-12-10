package com.linkbox.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.domain.model.AddLinkOutcome
import com.linkbox.network.MetadataResult
import com.linkbox.receiver.ShareIntentParser
import com.linkbox.worker.MetadataWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

data class SnackMessage(
    val text: String,
    val undoLink: LinkEntity? = null,
    val undoLinks: List<LinkEntity> = emptyList()
) {
    val hasUndo: Boolean get() = undoLink != null || undoLinks.isNotEmpty()
}

/**
 * 应用级操作：接收系统分享、识别剪贴板、批量导入。
 * 逻辑放在这里而不是 HomeScreen，保证用户在任何页面分享都不会丢链接。
 */
class AppViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.linkRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    var importing by mutableStateOf(false)
        private set

    /** 剪贴板建议条（v1.1）。 */
    val clipboardSuggestion = container.clipboardBridge.suggestion

    init {
        // 磁贴触发的「立即保存」不需要用户再确认一次。
        viewModelScope.launch {
            container.clipboardBridge.suggestion.collect { suggestion ->
                if (suggestion != null && suggestion.autoSave) {
                    importUrls(suggestion.urls, titleHint = null)
                    container.clipboardBridge.clear()
                }
            }
        }
    }

    fun acceptClipboardSuggestion() {
        val suggestion = container.clipboardBridge.suggestion.value ?: return
        container.clipboardBridge.clear()
        importUrls(suggestion.urls, titleHint = null)
    }

    fun dismissClipboardSuggestion() {
        container.clipboardBridge.clear()
    }

    /** 处理系统分享进来的内容。 */
    fun importShare(payload: ShareIntentParser.Payload) {
        if (payload.urls.isEmpty()) {
            _messages.tryEmit(SnackMessage("分享内容里没有找到链接"))
            return
        }
        importUrls(payload.urls, titleHint = payload.subject, sourceApp = payload.sourceApp)
    }

    /** 用户主动点击「识别剪贴板」时才读取。 */
    fun importClipboard(): List<String> {
        val result = container.clipboardReader.readUrls()
        if (result.urls.isEmpty()) {
            _messages.tryEmit(SnackMessage("剪贴板里没有可保存的链接"))
            return emptyList()
        }
        importUrls(result.urls)
        return result.urls
    }

    /** 统一的导入入口：剪贴板、分享、磁贴都走这里。 */
    fun importUrls(urls: List<String>, titleHint: String? = null, sourceApp: String? = null) {
        if (urls.isEmpty()) return
        viewModelScope.launch {
            importing = true
            val outcomes = repository.addLinks(urls, sourceApp = sourceApp, titleHint = titleHint)
            _messages.tryEmit(SnackMessage(summaryText(outcomes)))
            startMetadata(outcomes)
            importing = false
        }
    }

    /** 手动添加多条链接（编辑器里使用）。 */
    suspend fun addUrls(urls: List<String>): List<AddLinkOutcome> {
        val outcomes = repository.addLinks(urls, sourceApp = null, titleHint = null)
        startMetadata(outcomes)
        return outcomes
    }

    /**
     * 先在前台快速解析一次，用户马上就能看到标题；
     * 失败的链接交给 WorkManager 在网络可用时重试。
     */
    private fun startMetadata(outcomes: List<AddLinkOutcome>) {
        val ids = outcomes.filterIsInstance<AddLinkOutcome.Added>().map { it.linkId }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.take(FOREGROUND_PARSE_LIMIT).forEach { id ->
                when (val result = repository.refreshMetadata(id)) {
                    is MetadataResult.Failure -> if (result.retryable) {
                        MetadataWorker.enqueue(container.appContext, id)
                    }
                    else -> Unit
                }
            }
            ids.drop(FOREGROUND_PARSE_LIMIT).forEach { id ->
                MetadataWorker.enqueue(container.appContext, id)
            }
            val settings = container.settingsRepository.current()
            // v1.2：开了「保存正文」时顺手抓一次，失败也不影响收藏
            if (settings.autoOfflineArticle) {
                ids.take(ARTICLE_PREFETCH_LIMIT).forEach { id ->
                    container.articleRepository.fetchAndSave(id)
                }
            }
            // v1.3：开了「封面缓存」时把封面下载到本地
            if (settings.autoCover) {
                ids.take(COVER_PREFETCH_LIMIT).forEach { id ->
                    repository.cacheCover(id)
                }
            }
        }
    }

    private fun summaryText(outcomes: List<AddLinkOutcome>): String {
        val added = outcomes.filterIsInstance<AddLinkOutcome.Added>().size
        val duplicated = outcomes.filterIsInstance<AddLinkOutcome.Duplicate>().size
        val rejected = outcomes.filterIsInstance<AddLinkOutcome.Rejected>()

        if (added == 0 && duplicated == 0 && rejected.isNotEmpty()) {
            return rejected.first().reason
        }
        return buildString {
            if (added > 0) append("已保存 $added 条")
            if (duplicated > 0) {
                if (isNotEmpty()) append("，") else append("")
                append("$duplicated 条已存在")
            }
            if (rejected.isNotEmpty()) {
                if (isNotEmpty()) append("，")
                append("${rejected.size} 条无法保存")
            }
            if (isEmpty()) append("没有需要保存的链接")
        }
    }

    private companion object {
        const val FOREGROUND_PARSE_LIMIT = 5
        const val ARTICLE_PREFETCH_LIMIT = 3
        const val COVER_PREFETCH_LIMIT = 5
    }
}
