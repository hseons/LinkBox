package com.linkbox.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.SearchHistoryEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.model.LinkFilter
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.domain.model.ReadState
import com.linkbox.domain.model.SortOptionValue
import com.linkbox.domain.model.TimeRange
import com.linkbox.ui.common.LinkQuery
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

data class SearchUiState(
    val items: List<LinkWithMeta> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val query: String = "",
    val filter: LinkFilter = LinkFilter(),
    val categories: List<CategoryEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val loading: Boolean = true
) {
    val hasCondition: Boolean get() = query.isNotBlank() || filter.isActive
}

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.linkRepository
    private val historyRepository = container.searchHistoryRepository

    private val queryState = MutableStateFlow("")
    private val filterState = MutableStateFlow(LinkFilter())

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val history: StateFlow<List<SearchHistoryEntity>> = historyRepository.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<SearchUiState> = combine(
        repository.links,
        container.settingsRepository.settings,
        queryState,
        filterState,
        container.categoryRepository.categories
    ) { links, settings, query, filter, categories ->
        val effective = filter.copy(query = query)
        SearchUiState(
            items = if (query.isBlank() && !filter.isActive) emptyList() else LinkQuery.apply(links, effective),
            settings = settings,
            query = query,
            filter = effective,
            categories = categories,
            tags = emptyList(),
            loading = false
        )
    }.combine(container.categoryRepository.tags) { state, tags ->
        state.copy(tags = tags)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(query: String) {
        queryState.value = query
    }

    /** 用户回车或点历史时才落一条搜索记录。 */
    fun submitQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        queryState.value = trimmed
        viewModelScope.launch { historyRepository.record(trimmed) }
    }

    fun setCategory(categoryId: Long?) {
        filterState.value = filterState.value.copy(categoryId = categoryId)
    }

    fun setTag(tagId: Long?) {
        filterState.value = filterState.value.copy(tagId = tagId)
    }

    fun setTimeRange(range: TimeRange) {
        filterState.value = filterState.value.copy(timeRange = range)
    }

    fun setSort(sort: SortOptionValue) {
        filterState.value = filterState.value.copy(sort = sort)
    }

    fun cycleSort() {
        val options = SortOptionValue.entries
        val next = options[(options.indexOf(filterState.value.sort) + 1) % options.size]
        setSort(next)
    }

    fun toggleOnlyFavorites() {
        filterState.value = filterState.value.copy(onlyFavorites = !filterState.value.onlyFavorites)
    }

    fun setReadState(state: ReadState) {
        filterState.value = filterState.value.copy(readState = state)
    }

    fun clearFilters() {
        filterState.value = LinkFilter()
    }

    fun removeHistory(keyword: String) {
        viewModelScope.launch { historyRepository.remove(keyword) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyRepository.clear() }
    }

    fun toggleFavorite(item: LinkWithMeta) {
        viewModelScope.launch { repository.setFavorite(item.link.id, !item.link.isFavorite) }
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

    fun markOpened(id: Long) {
        viewModelScope.launch { repository.markOpened(id) }
    }
}
