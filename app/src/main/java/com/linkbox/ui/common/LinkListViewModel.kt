package com.linkbox.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.domain.model.LinkFilter
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.domain.model.ReadState
import com.linkbox.domain.model.SortOptionValue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ListScope { ALL, FAVORITES, READ_LATER, CATEGORY, TIDY }

data class ListUiState(
    val items: List<LinkWithMeta> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val filter: LinkFilter = LinkFilter(),
    val scope: ListScope = ListScope.ALL,
    val categoryName: String? = null,
    val loading: Boolean = true
)

/** 分类详情、收藏、待整理等列表页共用的 ViewModel。 */
class LinkListViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.linkRepository
    private val scopeState = MutableStateFlow(ListScope.ALL)
    private val categoryState = MutableStateFlow<Long?>(null)
    private val filterState = MutableStateFlow(LinkFilter())

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<ListUiState> = combine(
        repository.links,
        container.settingsRepository.settings,
        filterState,
        scopeState,
        categoryState
    ) { links, settings, filter, scope, categoryId ->
        val scoped = when (scope) {
            ListScope.ALL -> links
            ListScope.FAVORITES -> links.filter { it.link.isFavorite }
            ListScope.READ_LATER -> links.filter { it.link.readLater }
            ListScope.CATEGORY -> links.filter { it.link.categoryId == categoryId }
            ListScope.TIDY -> links.filter {
                it.link.metadataStatus == com.linkbox.data.local.entity.MetadataStatus.FAILED.name ||
                    it.link.metadataStatus == com.linkbox.data.local.entity.MetadataStatus.PENDING.name
            }
        }
        val effectiveFilter = filter.copy(categoryId = null)
        ListUiState(
            items = LinkQuery.apply(scoped, effectiveFilter),
            settings = settings,
            filter = effectiveFilter,
            scope = scope,
            categoryName = scoped.firstOrNull { it.category != null }?.category?.name,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListUiState())

    fun configure(scope: ListScope, categoryId: Long? = null, sort: SortOptionValue = SortOptionValue.CREATED_DESC) {
        scopeState.value = scope
        categoryState.value = categoryId
        filterState.value = filterState.value.copy(sort = sort)
    }

    fun setQuery(query: String) {
        filterState.value = filterState.value.copy(query = query)
    }

    fun setReadState(state: ReadState) {
        filterState.value = filterState.value.copy(readState = state)
    }

    fun setOnlyFavorites(value: Boolean) {
        filterState.value = filterState.value.copy(onlyFavorites = value)
    }

    fun setSort(sort: SortOptionValue) {
        filterState.value = filterState.value.copy(sort = sort)
    }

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
            repository.deleteLink(item.link.id)?.let { removed ->
                _messages.tryEmit(SnackMessage("已删除", undoLink = removed))
            }
        }
    }

    fun undoDelete(entity: LinkEntity) {
        viewModelScope.launch { repository.restoreLink(entity) }
    }
}
