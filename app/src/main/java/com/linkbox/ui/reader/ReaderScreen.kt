package com.linkbox.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.ui.common.ExternalActions
import com.linkbox.ui.common.TimeFormat
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.EmptyState

/**
 * 离线阅读页：只渲染提取后的纯文本，按段落排版，字号可调。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    linkId: Long,
    onBack: () -> Unit,
    viewModel: ReaderViewModel = containerViewModel { ReaderViewModel(it, linkId) }
) {
    val article by viewModel.article.collectAsStateWithLifecycle()
    val link by viewModel.link.collectAsStateWithLifecycle()
    val fontScale by viewModel.fontScale.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "离线阅读",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.changeFontScale(-0.1f) }) {
                        Icon(Icons.Filled.TextDecrease, contentDescription = "减小字号")
                    }
                    IconButton(onClick = { viewModel.changeFontScale(0.1f) }) {
                        Icon(Icons.Filled.TextIncrease, contentDescription = "增大字号")
                    }
                    IconButton(onClick = { viewModel.fetchArticle() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "重新抓取")
                    }
                    link?.let { item ->
                        IconButton(onClick = {
                            ExternalActions.openUrl(context, item.link.originalUrl)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "打开原文")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val current = article
        if (current == null) {
            Column(Modifier.padding(padding)) {
                if (viewModel.fetching) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(48.dp)
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("正在抓取正文…", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    EmptyState(
                        title = "还没有离线正文",
                        description = "把正文抓到本地，没网也能读。抓不到时会保留原始链接。",
                        actionLabel = "保存正文到本地",
                        onAction = { viewModel.fetchArticle() }
                    )
                }
            }
        } else {
            val paragraphs = remember(current.text) {
                current.text.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                item {
                    Text(
                        text = current.title ?: link?.link?.displayTitle ?: "未命名文章",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = current.siteName.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "· ${current.readingMinutes} 分钟 · ${current.paragraphs} 段",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    current.byline?.let { byline ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = byline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "抓取于 ${TimeFormat.fullDate(current.fetchedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(16.dp))
                }

                items(paragraphs) { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (17 * fontScale).sp,
                            lineHeight = (29 * fontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }

                item {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { viewModel.deleteArticle() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除离线正文")
                        }
                        Text(
                            text = "正文已保存在本机 · 仅文本",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}
