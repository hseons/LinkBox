package com.linkbox.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.domain.model.ReadState
import com.linkbox.domain.model.TimeRange
import com.linkbox.ui.common.LinkListBody
import com.linkbox.ui.common.LinkListStateHolder
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    viewModel: SearchViewModel = containerViewModel { SearchViewModel(it) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) { entity -> viewModel.undoDelete(entity) } }
    }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("搜索") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    actions = {
                        TextButton(onClick = { viewModel.cycleSort() }) {
                            Icon(
                                Icons.Filled.SwapVert,
                                contentDescription = "切换排序",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(text = " " + sortLabel(state.filter.sort.name), style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { viewModel.setQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .focusRequester(focusRequester),
                    placeholder = { Text("搜索标题、域名、备注、标签") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setQuery("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "清空")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.submitQuery(state.query) })
                )

                // 状态筛选
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = state.filter.readState == ReadState.ALL && !state.filter.onlyFavorites,
                            onClick = {
                                viewModel.setReadState(ReadState.ALL)
                                viewModel.clearFilters()
                            },
                            label = { Text("全部") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.filter.readState == ReadState.UNREAD,
                            onClick = {
                                viewModel.setReadState(
                                    if (state.filter.readState == ReadState.UNREAD) ReadState.ALL else ReadState.UNREAD
                                )
                            },
                            label = { Text("未读") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.filter.onlyFavorites,
                            onClick = { viewModel.toggleOnlyFavorites() },
                            label = { Text("仅收藏") }
                        )
                    }
                    items(TimeRange.entries, key = { it.name }) { range ->
                        FilterChip(
                            selected = state.filter.timeRange == range,
                            onClick = {
                                viewModel.setTimeRange(if (state.filter.timeRange == range) TimeRange.ALL else range)
                            },
                            label = { Text(range.label) }
                        )
                    }
                }

                // 分类筛选
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.categories, key = { it.id }) { category ->
                        FilterChip(
                            selected = state.filter.categoryId == category.id,
                            onClick = {
                                viewModel.setCategory(
                                    if (state.filter.categoryId == category.id) null else category.id
                                )
                            },
                            label = { Text(category.name) }
                        )
                    }
                }

                // 标签筛选
                if (state.tags.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.tags, key = { it.id }) { tag ->
                            FilterChip(
                                selected = state.filter.tagId == tag.id,
                                onClick = {
                                    viewModel.setTag(if (state.filter.tagId == tag.id) null else tag.id)
                                },
                                label = { Text("#${tag.name}") }
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (!state.hasCondition) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "搜索历史",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (history.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearHistory() }) { Text("清除") }
                        }
                    }
                    if (history.isEmpty()) {
                        Text(
                            text = "还没有搜索记录。试试搜索域名、标签，或者几个月前存的备注。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(history, key = { it.id }) { item ->
                                AssistChip(
                                    onClick = { viewModel.submitQuery(item.keyword) },
                                    label = { Text(item.keyword) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { viewModel.removeHistory(item.keyword) },
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Clear,
                                                contentDescription = "删除这条历史",
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            LinkListBody(
                state = LinkListStateHolder.fromSearch(state),
                onOpenDetail = { id ->
                    viewModel.markOpened(id)
                    onOpenDetail(id)
                },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                emptyTitle = "没有找到相关内容",
                emptyDescription = "试试其他关键词，或者减少筛选条件。"
            )
        }
    }
}

private fun sortLabel(name: String): String = when (name) {
    "CREATED_DESC" -> "最新"
    "CREATED_ASC" -> "最早"
    "TITLE_ASC" -> "标题"
    "LAST_OPENED_DESC" -> "最近打开"
    else -> "排序"
}
