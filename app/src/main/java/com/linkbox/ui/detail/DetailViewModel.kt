package com.linkbox.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.ArticleEntity
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.network.MetadataResult
import com.linkbox.ui.common.SnackMessage
import com.linkbox.worker.MetadataWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    private val container: AppContainer,
    private val linkId: Long
) : ViewModel() {

    private val repository = container.linkRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val item: StateFlow<LinkWithMeta?> = repository.observeLink(linkId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val categories: StateFlow<List<CategoryEntity>> = container.categoryRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** v1.2：是否已有离线正文。 */
    val article: StateFlow<ArticleEntity?> = container.articleRepository.observe(linkId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markOpened() {
        viewModelScope.launch { repository.markOpened(linkId) }
    }

    fun toggleFavorite() {
        val current = item.value?.link ?: return
        viewModelScope.launch { repository.setFavorite(linkId, !current.isFavorite) }
    }

    fun toggleRead() {
        val current = item.value?.link ?: return
        viewModelScope.launch { repository.setRead(linkId, !current.isRead) }
    }

    fun toggleReadLater() {
        val current = item.value?.link ?: return
        viewModelScope.launch {
            repository.setReadLater(linkId, !current.readLater)
            _messages.tryEmit(SnackMessage(if (current.readLater) "已从稍后阅读移除" else "已加入稍后阅读"))
        }
    }

    fun setCategory(categoryId: Long) {
        viewModelScope.launch {
            repository.setCategory(linkId, categoryId)
            _messages.tryEmit(SnackMessage("分类已更新"))
        }
    }

    fun saveNote(note: String) {
        viewModelScope.launch {
            repository.setNote(linkId, note)
            _messages.tryEmit(SnackMessage("备注已保存"))
        }
    }

    fun addTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addTagToLink(linkId, trimmed)
        }
    }

    fun removeTag(tag: TagEntity) {
        viewModelScope.launch { repository.removeTagFromLink(linkId, tag.id) }
    }

    /** v1.3：把封面缓存到本地。 */
    fun cacheCover() {
        viewModelScope.launch {
            val ok = repository.cacheCover(linkId)
            _messages.tryEmit(SnackMessage(if (ok) "封面已缓存到本地" else "封面缓存失败，稍后再试"))
        }
    }

    fun refreshMetadata() {
        viewModelScope.launch {
            when (val result = repository.refreshMetadata(linkId)) {
                is MetadataResult.Success -> _messages.tryEmit(SnackMessage("网页信息已更新"))
                is MetadataResult.Failure -> {
                    if (result.retryable) MetadataWorker.enqueue(container.appContext, linkId)
                    _messages.tryEmit(SnackMessage("${result.reason}，稍后会自动重试"))
                }
            }
        }
    }

    fun delete(onDeleted: (com.linkbox.data.local.entity.LinkEntity) -> Unit) {
        viewModelScope.launch {
            repository.deleteLink(linkId)?.let { removed ->
                onDeleted(removed)
            }
        }
    }
}
