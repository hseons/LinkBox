package com.linkbox.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.MetadataStatus
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.network.UrlNormalizer
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val total: Int = 0,
    val unread: Int = 0,
    val favorites: Int = 0,
    val needsTidy: Int = 0,
    val recent: List<LinkWithMeta> = emptyList(),
    val all: List<LinkWithMeta> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val loading: Boolean = true
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.linkRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.links,
        repository.totalCount,
        container.settingsRepository.settings
    ) { links, _, settings ->
        HomeUiState(
            total = links.size,
            unread = links.count { !it.link.isRead },
            favorites = links.count { it.link.isFavorite },
            needsTidy = links.count {
                it.link.metadataStatus == MetadataStatus.FAILED.name ||
                    it.link.metadataStatus == MetadataStatus.PENDING.name ||
                    it.link.categoryId == null
            },
            recent = links.take(3),
            all = links,
            settings = settings,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun toggleFavorite(item: LinkWithMeta) {
        viewModelScope.launch { repository.setFavorite(item.link.id, !item.link.isFavorite) }
    }

    fun toggleRead(item: LinkWithMeta) {
        viewModelScope.launch { repository.setRead(item.link.id, !item.link.isRead) }
    }

    fun toggleReadLater(item: LinkWithMeta) {
        viewModelScope.launch { repository.setReadLater(item.link.id, !item.link.readLater) }
    }

    fun delete(item: LinkWithMeta) {
        viewModelScope.launch {
            val removed = repository.deleteLink(item.link.id)
            if (removed != null) {
                _messages.tryEmit(SnackMessage("已删除", undoLink = removed))
            }
        }
    }

    fun undoDelete(entity: LinkEntity) {
        viewModelScope.launch { repository.restoreLink(entity) }
    }

    fun openLink(item: LinkWithMeta) {
        viewModelScope.launch { repository.markOpened(item.link.id) }
    }

    fun hostOf(item: LinkWithMeta): String = UrlNormalizer.hostOf(item.link.originalUrl)
}
