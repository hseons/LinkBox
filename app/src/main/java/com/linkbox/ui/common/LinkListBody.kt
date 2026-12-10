package com.linkbox.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.ui.components.EmptyState
import com.linkbox.ui.components.LinkCard
import com.linkbox.ui.components.LinkCardSkeleton

/** 分类详情、收藏、搜索共用的列表主体。 */
@Composable
fun LinkListBody(
    state: ListUiState,
    onOpenDetail: (Long) -> Unit,
    onToggleFavorite: (LinkWithMeta) -> Unit,
    onLongPress: ((LinkWithMeta) -> Unit)? = null,
    emptyTitle: String = "这里还没有内容",
    emptyDescription: String = "去其他应用分享一个链接，或在首页手动添加。",
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        header?.let { item { it() } }
        when {
            state.loading -> items(3) { LinkCardSkeleton() }
            state.items.isEmpty() -> item {
                EmptyState(
                    title = emptyTitle,
                    description = emptyDescription,
                    actionLabel = emptyActionLabel,
                    onAction = onEmptyAction,
                    icon = Icons.Outlined.Search,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> items(state.items, key = { it.link.id }) { item ->
                LinkCard(
                    item = item,
                    density = ListDensity.of(state.settings.listDensity),
                    showCover = state.settings.showCover,
                    onClick = { onOpenDetail(item.link.id) },
                    onLongClick = { onLongPress?.invoke(item) },
                    onToggleFavorite = { onToggleFavorite(item) }
                )
            }
        }
        if (!state.loading && state.items.isNotEmpty()) {
            item {
                Column(Modifier.padding(vertical = 12.dp)) {
                    androidx.compose.material3.Text(
                        text = "共 ${state.items.size} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
