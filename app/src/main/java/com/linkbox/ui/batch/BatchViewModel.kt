package com.linkbox.ui.batch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.MetadataStatus
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** v1.1：批量管理可以按状态先筛一遍，再全选处理。 */
enum class BatchFilter(val label: String) {
    ALL("全部"),
    TIDY("待整理"),
    UNREAD("未读"),
    FAVORITE("收藏"),
    READ_LATER("稍后阅读")
}

data class BatchUiState(
    val items: List<LinkWithMeta> = emptyList(),
    val allCount: Int = 0,
    val selected: Set<Long> = emptySet(),
    val categories: List<CategoryEntity> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val filter: BatchFilter = BatchFilter.ALL
)

class BatchViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.linkRepository
    private val selection = MutableStateFlow<Set<Long>>(emptySet())
    private val filter = MutableStateFlow(BatchFilter.ALL)

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<BatchUiState> = combine(
        repository.links,
        selection,
        filter,
        container.categoryRepository.categories,
        container.settingsRepository.settings
    ) { links, selected, currentFilter, categories, settings ->
        val filtered = when (currentFilter) {
            BatchFilter.ALL -> links
            BatchFilter.TIDY -> links.filter {
                it.link.metadataStatus == MetadataStatus.FAILED.name ||
                    it.link.metadataStatus == MetadataStatus.PENDING.name ||
                    it.link.categoryId == null
            }
            BatchFilter.UNREAD -> links.filter { !it.link.isRead }
            BatchFilter.FAVORITE -> links.filter { it.link.isFavorite }
            BatchFilter.READ_LATER -> links.filter { it.link.readLater }
        }
        BatchUiState(
            items = filtered,
            allCount = links.size,
            selected = selected.intersect(filtered.map { it.link.id }.toSet()),
            categories = categories,
            settings = settings,
            filter = currentFilter
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatchUiState())

    fun setFilter(value: BatchFilter) {
        filter.value = value
        selection.value = emptySet()
    }

    fun toggle(id: Long) {
        selection.value = selection.value.let { if (it.contains(id)) it - id else it + id }
    }

    fun preselect(id: Long) {
        selection.value = selection.value + id
    }

    fun selectAll() {
        selection.value = uiState.value.items.map { it.link.id }.toSet()
    }

    fun clearSelection() {
        selection.value = emptySet()
    }

    fun favoriteSelected(value: Boolean) = withSelection { ids ->
        repository.batchSetFavorite(ids, value)
        if (value) "已收藏 ${ids.size} 条" else "已取消收藏 ${ids.size} 条"
    }

    fun readLaterSelected(value: Boolean) = withSelection { ids ->
        repository.batchSetReadLater(ids, value)
        if (value) "已加入稍后阅读 ${ids.size} 条" else "已移出稍后阅读 ${ids.size} 条"
    }

    fun markReadSelected(value: Boolean) = withSelection { ids ->
        repository.batchSetRead(ids, value)
        if (value) "已标记已读 ${ids.size} 条" else "已标记未读 ${ids.size} 条"
    }

    fun moveSelectedTo(categoryId: Long) = withSelection { ids ->
        repository.batchSetCategory(ids, categoryId)
        "已移动 ${ids.size} 条到新分类"
    }

    /** 批量打标签（v1.1）。 */
    fun tagSelected(name: String) {
        val ids = selection.value.toList()
        if (ids.isEmpty() || name.isBlank()) return
        viewModelScope.launch {
            repository.batchAddTag(ids, name)
            _messages.tryEmit(SnackMessage("已给 ${ids.size} 条加上标签 #${name.trim()}"))
            selection.value = emptySet()
        }
    }

    fun deleteSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val removed = repository.deleteLinks(ids)
            _messages.tryEmit(SnackMessage("已删除 ${removed.size} 条", undoLinks = removed))
            selection.value = emptySet()
        }
    }

    /** v1.5：把选中的链接导出成 Markdown。 */
    fun exportSelected(uri: android.net.Uri) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val result = container.markdownExportManager.export(uri, ids)
            result.fold(
                onSuccess = { count -> _messages.tryEmit(SnackMessage("已导出 $count 条到 Markdown")) },
                onFailure = { error -> _messages.tryEmit(SnackMessage("导出失败：${error.message ?: "写入被拒绝"}")) }
            )
            selection.value = emptySet()
        }
    }

    fun undoDelete(entities: List<LinkEntity>) {
        if (entities.isEmpty()) return
        viewModelScope.launch { repository.restoreLinks(entities) }
    }

    private fun withSelection(block: suspend (List<Long>) -> String) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val message = block(ids)
            _messages.tryEmit(SnackMessage(message))
            selection.value = emptySet()
        }
    }
}
