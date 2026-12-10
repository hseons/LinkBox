package com.linkbox.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star as StarFilled
import androidx.compose.material.icons.outlined.Star as StarOutlined
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.ui.common.TextFormat
import com.linkbox.ui.common.TimeFormat

/**
 * 链接卡片。默认展示封面 + 标题；紧凑模式只保留缩略图与文字。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkCard(
    item: LinkWithMeta,
    density: ListDensity,
    showCover: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false
) {
    val surfaceColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = surfaceColor,
        shape = MaterialTheme.shapes.medium
    ) {
        if (density == ListDensity.STANDARD && showCover && !item.link.imageUrl.isNullOrBlank()) {
            Column {
                AsyncImage(
                    model = item.link.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                CardText(item, onToggleFavorite, selectionMode, Modifier.padding(14.dp))
            }
        } else {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinkThumbnail(item)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    CardText(item, onToggleFavorite, selectionMode, Modifier)
                }
            }
        }
    }
}

@Composable
private fun LinkThumbnail(item: LinkWithMeta) {
    val modifier = Modifier
        .size(56.dp)
        .clip(RoundedCornerShape(12.dp))
    if (!item.link.imageUrl.isNullOrBlank()) {
        AsyncImage(
            model = item.link.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(MaterialTheme.colorScheme.outlineVariant)
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.outlineVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CategoryIcons.iconOf(item.category?.icon),
                contentDescription = null,
                tint = CategoryIcons.colorOf(item.category?.color),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun CardText(
    item: LinkWithMeta,
    onToggleFavorite: () -> Unit,
    selectionMode: Boolean,
    modifier: Modifier
) {
    val link = item.link
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = link.displayTitle,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = TextFormat.shortDomain(link.originalUrl),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = " · ${TimeFormat.relative(link.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (!selectionMode) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (link.isFavorite) Icons.Filled.StarFilled else Icons.Outlined.StarOutlined,
                        contentDescription = if (link.isFavorite) "取消收藏" else "收藏",
                        tint = if (link.isFavorite) {
                            CategoryIcons.colorOf("#8C6A3F")
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item.category?.let { category ->
                Surface(
                    color = CategoryIcons.colorOf(category.color).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            TagChips(tags = item.tags, max = 2)
            Spacer(Modifier.weight(1f))
            when {
                link.isRead -> StatusDot("已读")
                link.readLater -> StatusDot("稍后阅读")
                else -> Unit
            }
        }
        if (!link.note.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = link.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
