package com.linkbox.ui.rules

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.data.local.entity.CategoryRuleEntity
import com.linkbox.data.repository.CategoryRuleRepository
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.EmptyState

/**
 * v1.3 自定义分类规则：域名或关键词命中就归到指定分类，优先于内置规则。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryRulesScreen(
    onBack: () -> Unit,
    viewModel: CategoryRulesViewModel = containerViewModel { CategoryRulesViewModel(it) }
) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<CategoryRuleEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("分类规则") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.recategorize() }) { Text("重新整理") }
                    IconButton(
                        onClick = {
                            categories.firstOrNull()?.let { editing = CategoryRuleEntity(categoryId = it.id) }
                        },
                        enabled = categories.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "新建规则")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (rules.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    title = "还没有自定义规则",
                    description = "例如：域名填 notion.so、分类选「学习资料」，以后来自该域名的链接就会自动归类。\n用户规则优先于内置规则。",
                    actionLabel = "新建规则",
                    onAction = {
                        categories.firstOrNull()?.let { editing = CategoryRuleEntity(categoryId = it.id) }
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rules, key = { it.rule.id }) { row ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "→ ${row.categoryName}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = descriptionOf(row.rule),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = row.rule.enabled,
                                onCheckedChange = { viewModel.toggle(row) }
                            )
                            IconButton(onClick = { viewModel.delete(row) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "删除规则",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { rule ->
        RuleEditDialog(
            rule = rule,
            categories = categories,
            onDismiss = { editing = null },
            onConfirm = { updated ->
                viewModel.save(updated)
                editing = null
            }
        )
    }
}

private fun descriptionOf(rule: CategoryRuleEntity): String {
    val parts = buildList {
        rule.domain?.takeIf { it.isNotBlank() }?.let { add("域名 $it") }
        rule.titleKeywords?.takeIf { it.isNotBlank() }?.let { add("标题含 $it") }
        rule.descKeywords?.takeIf { it.isNotBlank() }?.let { add("描述含 $it") }
    }
    return parts.joinToString(" · ").ifEmpty { "未配置条件" }
}

@Composable
private fun RuleEditDialog(
    rule: CategoryRuleEntity,
    categories: List<com.linkbox.data.local.entity.CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (CategoryRuleEntity) -> Unit
) {
    var categoryId by remember { mutableStateOf(rule.categoryId) }
    var domain by remember { mutableStateOf(rule.domain.orEmpty()) }
    var titleKeywords by remember { mutableStateOf(rule.titleKeywords.orEmpty()) }
    var descKeywords by remember { mutableStateOf(rule.descKeywords.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule.id == 0L) "新建规则" else "编辑规则") },
        text = {
            Column {
                Text("归到哪个分类", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { category ->
                        FilterChip(
                            selected = categoryId == category.id,
                            onClick = { categoryId = category.id },
                            label = { Text(category.name) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("域名（逗号分隔，可留空）") },
                    placeholder = { Text("notion.so, figma.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = titleKeywords,
                    onValueChange = { titleKeywords = it },
                    label = { Text("标题关键词（逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = descKeywords,
                    onValueChange = { descKeywords = it },
                    label = { Text("描述关键词（逗号分隔）") },
                    singleLine = true,
                    keyboardActions = KeyboardActions.Default,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(
                    rule.copy(
                        categoryId = categoryId,
                        domain = domain.trim().takeIf { it.isNotEmpty() },
                        titleKeywords = titleKeywords.trim().takeIf { it.isNotEmpty() },
                        descKeywords = descKeywords.trim().takeIf { it.isNotEmpty() }
                    )
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
