package com.linkbox.ui.common

import com.linkbox.ui.search.SearchUiState

/** 把搜索页状态映射成通用列表状态，复用 LinkListBody。 */
object LinkListStateHolder {
    fun fromSearch(state: SearchUiState): ListUiState = ListUiState(
        items = state.items,
        settings = state.settings,
        filter = state.filter,
        loading = state.loading
    )
}
