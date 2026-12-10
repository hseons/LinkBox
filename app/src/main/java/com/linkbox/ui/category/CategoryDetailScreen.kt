package com.linkbox.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.domain.model.ReadState
import com.linkbox.ui.common.LinkListBody
import com.linkbox.ui.common.LinkListViewModel
import com.linkbox.ui.common.ListScope
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    categoryId: Long,
    categoryName: String,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    viewModel: LinkListViewModel = containerViewModel { LinkListViewModel(it) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(categoryId) {
        viewModel.configure(ListScope.CATEGORY, categoryId)
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) { entity -> viewModel.undoDelete(entity) } }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(categoryName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        androidx.compose.foundation.layout.Column(Modifier.padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.filter.readState == ReadState.ALL,
                    onClick = { viewModel.setReadState(ReadState.ALL) },
                    label = { Text("全部") }
                )
                FilterChip(
                    selected = state.filter.readState == ReadState.UNREAD,
                    onClick = { viewModel.setReadState(ReadState.UNREAD) },
                    label = { Text("未读") }
                )
                FilterChip(
                    selected = state.filter.onlyFavorites,
                    onClick = { viewModel.setOnlyFavorites(!state.filter.onlyFavorites) },
                    label = { Text("收藏") }
                )
            }
            LinkListBody(
                state = state,
                onOpenDetail = onOpenDetail,
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                emptyTitle = "这个分类还是空的",
                emptyDescription = "你的收藏会自动整理到这里。"
            )
        }
    }
}
