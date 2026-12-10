package com.linkbox.ui.favorite

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.ui.common.LinkListBody
import com.linkbox.ui.common.LinkListViewModel
import com.linkbox.ui.common.ListScope
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoriteScreen(
    onOpenDetail: (Long) -> Unit,
    onAddLink: () -> Unit,
    viewModel: LinkListViewModel = containerViewModel { LinkListViewModel(it) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by remember { mutableIntStateOf(0) }

    LaunchedEffect(tab) {
        viewModel.configure(if (tab == 0) ListScope.FAVORITES else ListScope.READ_LATER)
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) { entity -> viewModel.undoDelete(entity) } }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("收藏") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("星标收藏") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("稍后阅读") })
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding)) {
            LinkListBody(
                state = state,
                onOpenDetail = onOpenDetail,
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                emptyTitle = if (tab == 0) "还没有星标收藏" else "还没有稍后阅读",
                emptyDescription = if (tab == 0) {
                    "在链接卡片上点星标，重要的内容会集中在这里。"
                } else {
                    "把暂时没时间看的内容加入稍后阅读，稍后再来找回。"
                },
                emptyActionLabel = if (tab == 0) "添加链接" else null,
                onEmptyAction = if (tab == 0) onAddLink else null
            )
        }
    }
}
