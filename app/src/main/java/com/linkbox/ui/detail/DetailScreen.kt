package com.linkbox.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star as StarFilled
import androidx.compose.material.icons.outlined.Star as StarOutlined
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.linkbox.data.local.entity.MetadataStatus
import com.linkbox.ui.common.ExternalActions
import com.linkbox.ui.common.TextFormat
import com.linkbox.ui.common.TimeFormat
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.CategoryIcons
import com.linkbox.ui.components.ConfirmDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    linkId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit,
    onOpenReader: (Long) -> Unit,
    viewModel: DetailViewModel = containerViewModel { DetailViewModel(it, linkId) }
) {
    val item by viewModel.item.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val article by viewModel.article.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var noteText by remember { mutableStateOf("") }
    var tagInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var noteInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(item?.link?.id) {
        if (!noteInitialized && item != null) {
            noteText = item?.link?.note.orEmpty()
            noteInitialized = true
        }
    }
    LaunchedEffect(Unit) {
        viewModel.markOpened()
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) }
    }

    if (item == null) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(600)
            if (item == null) onBack()
        }
        return
    }

    val current = item ?: return
    val link = current.link

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("链接详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(link.id) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            if (com.linkbox.ui.components.coverModelOf(link) != null) {
                com.linkbox.ui.components.CoverImage(
                    link = link,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.height(14.dp))
            }

            Text(
                text = link.displayTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = TextFormat.shortDomain(link.originalUrl),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = " · ${TimeFormat.relative(link.createdAt)}保存",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionPill(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    label = "打开",
                    onClick = { ExternalActions.openUrl(context, link.originalUrl) }
                )
                ActionPill(
                    icon = if (link.isFavorite) Icons.Filled.StarFilled else Icons.Outlined.StarOutlined,
                    label = if (link.isFavorite) "已收藏" else "收藏",
                    onClick = { viewModel.toggleFavorite() }
                )
                ActionPill(
                    icon = Icons.Outlined.Schedule,
                    label = if (link.readLater) "已稍后" else "稍后读",
                    onClick = { viewModel.toggleReadLater() }
                )
                ActionPill(
                    icon = Icons.Outlined.CheckCircle,
                    label = if (link.isRead) "已读" else "标已读",
                    onClick = { viewModel.toggleRead() }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionPill(
                    icon = Icons.Filled.ContentCopy,
                    label = "复制",
                    onClick = { ExternalActions.copyUrl(context, link.originalUrl) }
                )
                ActionPill(
                    icon = Icons.Filled.Share,
                    label = "分享",
                    onClick = { ExternalActions.shareUrl(context, link.originalUrl, link.title) }
                )
                ActionPill(
                    icon = Icons.Filled.Refresh,
                    label = "重新解析",
                    onClick = { viewModel.refreshMetadata() }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionPill(
                    icon = Icons.Filled.MenuBook,
                    label = if (article == null) "离线阅读" else "离线阅读 · 已存",
                    onClick = { onOpenReader(link.id) }
                )
                if (article != null) {
                    Text(
                        text = "${article?.readingMinutes ?: 1} 分钟 · ${article?.paragraphs ?: 0} 段",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
                ActionPill(
                    icon = Icons.Filled.Download,
                    label = if (!link.coverPath.isNullOrBlank()) "封面已缓存" else "缓存封面",
                    onClick = { viewModel.cacheCover() }
                )
                ActionPill(
                    icon = Icons.Filled.AutoAwesome,
                    label = when {
                        viewModel.generatingSummary -> "生成中…"
                        link.aiSummary.isNullOrBlank() -> "AI 摘要"
                        else -> "重新生成"
                    },
                    onClick = { viewModel.generateAiSummary() }
                )
            }

            if (link.metadataStatus == MetadataStatus.FAILED.name) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "网页信息没有解析成功，链接已经安全保存，可以稍后重试。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionTitle("分类")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id }) { category ->
                    FilterChip(
                        selected = link.categoryId == category.id,
                        onClick = { viewModel.setCategory(category.id) },
                        label = { Text(category.name) },
                        leadingIcon = {
                            Icon(
                                imageVector = CategoryIcons.iconOf(category.icon),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("标签")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    placeholder = { Text("回车添加标签") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardActions = KeyboardActions(onDone = {
                        viewModel.addTag(tagInput)
                        tagInput = ""
                    })
                )
                TextButton(onClick = {
                    viewModel.addTag(tagInput)
                    tagInput = ""
                }) { Text("添加") }
            }
            if (current.tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(current.tags, key = { it.id }) { tag ->
                        AssistChip(
                            onClick = { viewModel.removeTag(tag) },
                            label = { Text(tag.name) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "移除标签",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle("备注")
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = { Text("写一句自己的话，方便以后想起来") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = MaterialTheme.shapes.medium
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { viewModel.saveNote(noteText) }) { Text("保存备注") }
            }

            if (!link.aiSummary.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("AI 摘要", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { viewModel.clearAiSummary() }) { Text("删除") }
                        }
                        Text(
                            text = link.aiSummary.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (!link.description.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                SectionTitle("网页摘要")
                Text(
                    text = link.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle("原始链接")
            Text(
                text = link.originalUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "保存于 ${TimeFormat.fullDate(link.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "删除这条收藏？",
            message = "删除后可以在提示条里点「撤销」恢复。",
            confirmLabel = "删除",
            onConfirm = {
                showDeleteConfirm = false
                viewModel.delete { onDeleted() }
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(15.dp))
            Spacer(Modifier.size(5.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Box(Modifier.size(0.dp))
        }
    }
}
