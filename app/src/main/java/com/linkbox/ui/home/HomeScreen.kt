package com.linkbox.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.EmptyState
import com.linkbox.ui.components.LinkCard
import com.linkbox.ui.components.LinkCardSkeleton
import com.linkbox.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDetail: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onAddLink: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenReadLater: () -> Unit,
    onOpenBatch: () -> Unit,
    onLongPressLink: (Long) -> Unit,
    viewModel: HomeViewModel = containerViewModel { HomeViewModel(it) },
    appViewModel: com.linkbox.ui.common.AppViewModel = containerViewModel { com.linkbox.ui.common.AppViewModel(it) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showLinkMessage(message) { viewModel.undoDelete(it) }
        }
    }
    LaunchedEffect(Unit) {
        appViewModel.messages.collect { message ->
            snackbarHostState.showLinkMessage(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("LinkBox", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "让收藏变简单，让找回变容易。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Filled.Search, contentDescription = "搜索")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddLink,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("添加链接") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                StatHeader(
                    total = state.total,
                    unread = state.unread,
                    favorites = state.favorites
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        icon = { Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        title = "识别剪贴板",
                        subtitle = "从剪贴板读取链接",
                        modifier = Modifier.weight(1f),
                        onClick = { appViewModel.importClipboard() }
                    )
                    QuickAction(
                        icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        title = "待整理",
                        subtitle = "${state.needsTidy} 条等待补全",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBatch
                    )
                }
            }

            if (state.loading) {
                items(3) { LinkCardSkeleton() }
            } else if (state.all.isEmpty()) {
                item {
                    EmptyState(
                        title = "还没有收藏任何链接",
                        description = "在其他应用点击分享，选择 LinkBox，就能把内容保存到这里。",
                        actionLabel = "添加第一个链接",
                        onAction = onAddLink,
                        icon = Icons.Outlined.BookmarkBorder
                    )
                }
            } else {
                if (state.recent.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "最近收集",
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            TextButton(onClick = onOpenFavorites) { Text("收藏箱") }
                        }
                    }
                    items(state.recent, key = { "recent-${it.link.id}" }) { item ->
                        LinkCard(
                            item = item,
                            density = ListDensity.of(state.settings.listDensity),
                            showCover = state.settings.showCover,
                            onClick = {
                                viewModel.openLink(item)
                                onOpenDetail(item.link.id)
                            },
                            onLongClick = { onLongPressLink(item.link.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(item) }
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "全部链接（${state.total}）",
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        TextButton(onClick = onOpenReadLater) { Text("稍后阅读") }
                    }
                }
                items(state.all, key = { it.link.id }) { item ->
                    LinkCard(
                        item = item,
                        density = ListDensity.of(state.settings.listDensity),
                        showCover = state.settings.showCover,
                        onClick = {
                            viewModel.openLink(item)
                            onOpenDetail(item.link.id)
                        },
                        onLongClick = { onLongPressLink(item.link.id) },
                        onToggleFavorite = { viewModel.toggleFavorite(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatHeader(total: Int, unread: Int, favorites: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = "全部收藏 $total",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "收集的每一份灵感，都值得被找回。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                MiniStat("未读", unread)
                MiniStat("收藏", favorites)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int) {
    Column {
        Text(text = "$value", style = MaterialTheme.typography.titleMedium)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickAction(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            Modifier
                .clickable(onClick = onClick)
                .padding(14.dp)
        ) {
            Box(Modifier.size(20.dp)) { icon() }
            Spacer(Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
