package com.linkbox.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.CategoryIcons
import com.linkbox.ui.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    onOpenCategory: (Long, String) -> Unit,
    viewModel: CategoryViewModel = containerViewModel { CategoryViewModel(it) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var actionTarget by remember { mutableStateOf<CategoryEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("分类") },
                actions = {
                    IconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "新建分类")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (state.rows.isEmpty() && !state.loading) {
            EmptyState(
                title = "还没有分类",
                description = "你的收藏会自动整理到这里。",
                actionLabel = "新建分类",
                onAction = { showCreate = true }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.rows, key = { it.category.id }) { row ->
                    CategoryRowItem(
                        row = row,
                        onClick = { onOpenCategory(row.category.id, row.category.name) },
                        onMore = { actionTarget = row.category }
                    )
                }
            }
        }
    }

    if (showCreate) {
        CategoryEditDialog(
            title = "新建分类",
            initial = null,
            onDismiss = { showCreate = false },
            onConfirm = { name, color, icon ->
                viewModel.createCategory(name, color, icon)
                showCreate = false
            }
        )
    }

    editing?.let { category ->
        CategoryEditDialog(
            title = "编辑分类",
            initial = category,
            onDismiss = { editing = null },
            onConfirm = { name, color, icon ->
                viewModel.updateCategory(category.copy(name = name, color = color, icon = icon))
                editing = null
            }
        )
    }

    actionTarget?.let { category ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(category.name) },
            text = {
                Column {
                    TextButton(onClick = {
                        actionTarget = null
                        editing = category
                    }) { Text("编辑名称与样式") }
                    TextButton(onClick = {
                        viewModel.toggleHidden(category)
                        actionTarget = null
                    }) { Text(if (category.isHidden) "恢复显示" else "隐藏分类") }
                    if (!category.isDefault) {
                        TextButton(onClick = {
                            viewModel.deleteCategory(category)
                            actionTarget = null
                        }) { Text("删除分类") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun CategoryRowItem(row: CategoryRow, onClick: () -> Unit, onMore: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        CategoryIcons.colorOf(row.category.color).copy(alpha = 0.16f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIcons.iconOf(row.category.icon),
                    contentDescription = null,
                    tint = CategoryIcons.colorOf(row.category.color),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(text = row.category.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (row.category.isHidden) "已隐藏" else "${row.count} 条链接",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多操作")
            }
        }
    }
}

@Composable
private fun CategoryEditDialog(
    title: String,
    initial: CategoryEntity?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: String, icon: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var color by remember { mutableStateOf(initial?.color ?: CategoryIcons.nextColor(0)) }
    var icon by remember { mutableStateOf(initial?.icon ?: "folder") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("分类名称") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("图标", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIcons.AVAILABLE.forEach { key ->
                        val selected = key == icon
                        IconButton(
                            onClick = { icon = key },
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = CategoryIcons.iconOf(key),
                                contentDescription = key,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("颜色", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0 until 7).forEach { index ->
                        val value = CategoryIcons.nextColor(index)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(CategoryIcons.colorOf(value), CircleShape)
                                .clickable { color = value }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), color, icon) },
                enabled = name.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
