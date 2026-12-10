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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    /** 正文全文命中的链接 id（v1.2）。 */
    private val articleMatches = MutableStateFlow<Set<Long>>(emptySet())
    private var searchJob: Job? = null

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val history: StateFlow<List<SearchHistoryEntity>> = historyRepository.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private data class Raw(
        val links: List<LinkWithMeta>,
        val settings: AppSettingsEntity,
        val query: String,
        val filter: LinkFilter,
        val categories: List<CategoryEntity>
    )

    private val rawFlow = combine(
        repository.links,
        container.settingsRepository.settings,
        queryState,
        filterState,
        container.categoryRepository.categories
    ) { links, settings, query, filter, categories ->
        Raw(links, settings, query, filter, categories)
    }

    val uiState: StateFlow<SearchUiState> = combine(
        rawFlow,
        container.categoryRepository.tags,
        articleMatches
    ) { raw, tags, matches ->
        buildState(raw, tags, matches)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    private fun buildState(
        raw: Raw,
        tags: List<TagEntity>,
        matches: Set<Long>
    ): SearchUiState {
        val effective = raw.filter.copy(query = raw.query)
        val hasCondition = raw.query.isNotBlank() || raw.filter.isActive
        val base = if (!hasCondition) emptyList() else LinkQuery.apply(raw.links, effective)
        val extra = if (raw.query.isNotBlank() && matches.isNotEmpty()) {
            val baseIds = base.map { it.link.id }.toSet()
            LinkQuery.apply(raw.links, effective.copy(query = ""))
                .filter { it.link.id in matches && it.link.id !in baseIds }
        } else {
            emptyList()
        }
        val items = if (extra.isEmpty()) base else LinkQuery.sort(base + extra, effective.sort)
        return SearchUiState(
            items = items,
            settings = raw.settings,
            query = raw.query,
            filter = effective,
            categories = raw.categories,
            tags = tags,
            loading = false
        )
    }

    /** 正文搜索防抖：标题命中和正文命中合并成一份结果。 */
    private fun scheduleArticleSearch(query: String, immediate: Boolean = false) {
        searchJob?.cancel()
        if (query.isBlank()) {
            articleMatches.value = emptySet()
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(220)
            articleMatches.value = container.articleRepository.searchLinkIds(query)
        }
    }

    fun setQuery(query: String) {
        queryState.value = query
        scheduleArticleSearch(query)
    }

    /** 用户回车或点历史时才落一条搜索记录。 */
    fun submitQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        queryState.value = trimmed
        scheduleArticleSearch(trimmed, immediate = true)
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
