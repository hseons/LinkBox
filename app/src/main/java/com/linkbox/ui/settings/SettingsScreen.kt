package com.linkbox.ui.settings

import androidx.compose.foundation.layout.heightIn
import com.linkbox.ui.common.ExternalActions
import com.linkbox.BuildConfig
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.linkbox.data.backup.RestoreManager
import com.linkbox.data.local.entity.ListDensity
import com.linkbox.data.local.entity.ThemeMode
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenRules: () -> Unit,
    viewModel: SettingsViewModel = containerViewModel { SettingsViewModel(it) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var showAiConfig by remember { mutableStateOf(false) }
    var pendingBookmarkUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.export(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.readBackup(it) } }

    val bookmarkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { pendingBookmarkUri = it } }

    val markdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri -> uri?.let { viewModel.exportMarkdown(it) } }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showLinkMessage(it) }
    }
    LaunchedEffect(Unit) { viewModel.refreshCoverStats() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("设置") },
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
            SettingsGroup("外观") {
                Text("主题", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = ThemeMode.of(state.settings.themeMode) == mode,
                            onClick = { viewModel.setTheme(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "跟随系统"
                                        ThemeMode.LIGHT -> "浅色"
                                        ThemeMode.DARK -> "深色"
                                    }
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("列表样式", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ListDensity.of(state.settings.listDensity) == ListDensity.STANDARD,
                        onClick = { viewModel.setDensity(ListDensity.STANDARD) },
                        label = { Text("标准卡片") }
                    )
                    FilterChip(
                        selected = ListDensity.of(state.settings.listDensity) == ListDensity.COMPACT,
                        onClick = { viewModel.setDensity(ListDensity.COMPACT) },
                        label = { Text("紧凑列表") }
                    )
                }
            }

            SettingsGroup("收集") {
                SwitchRow(
                    title = "显示网页封面",
                    subtitle = "关闭后列表只显示标题与域名，加载更快",
                    checked = state.settings.showCover,
                    onCheckedChange = { viewModel.setShowCover(it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "封面缓存到本地",
                    subtitle = "保存链接时下载封面，离线也能看到（单张上限 4MB）",
                    checked = state.settings.autoCover,
                    onCheckedChange = { viewModel.setAutoCover(it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "剪贴板识别入口",
                    subtitle = "首页的「识别剪贴板」按钮，只有你点击时才读取",
                    checked = state.settings.clipboardEnabled,
                    onCheckedChange = { viewModel.setClipboardEnabled(it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "自动识别剪贴板",
                    subtitle = "打开或回到 LinkBox 时自动检测剪贴板里的链接（仅前台可用）",
                    checked = state.settings.autoClipboardEnabled && state.settings.clipboardEnabled,
                    onCheckedChange = { viewModel.setAutoClipboardEnabled(it) }
                )
                Text(
                    text = "Android 10 起系统禁止后台应用读取剪贴板，这是系统限制而不是权限问题。" +
                        "想要更快的入口，可以把「保存剪贴板链接」磁贴加到下拉快捷设置里。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            SettingsGroup("分类") {
                ClickRow(
                    title = "自定义分类规则",
                    subtitle = "按域名或关键词自动归类，优先于内置规则"
                ) { onOpenRules() }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("封面缓存", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${state.coverCacheCount} 张 · ${state.coverCacheBytes / 1024} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { viewModel.clearCoverCache() }) { Text("清理") }
                }
            }

            SettingsGroup("离线阅读") {
                SwitchRow(
                    title = "保存正文",
                    subtitle = "保存链接时顺带抓取正文，没网也能读（失败不影响收藏）",
                    checked = state.settings.autoOfflineArticle,
                    onCheckedChange = { viewModel.setAutoOfflineArticle(it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("阅读字号", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.9f to "小", 1.0f to "标准", 1.2f to "大", 1.4f to "特大").forEach { (scale, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(state.settings.readerFontScale - scale) < 0.05f,
                            onClick = { viewModel.setReaderFontScale(scale) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            SettingsGroup("数据") {
                ClickRow(
                    title = "导出备份",
                    subtitle = "生成 .linkbox 文件，包含链接、分类与标签"
                ) {
                    exportLauncher.launch(viewModel.suggestedBackupName())
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "恢复备份",
                    subtitle = "支持合并恢复与完整恢复，失败自动回滚"
                ) {
                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "导入浏览器书签",
                    subtitle = "支持 Chrome / Edge / Firefox / Safari 导出的 HTML"
                ) {
                    bookmarkLauncher.launch(arrayOf("text/html", "application/octet-stream", "*/*"))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "导出 Markdown",
                    subtitle = "按分类整理成 .md，方便贴进笔记软件"
                ) {
                    markdownLauncher.launch(viewModel.markdownFileName())
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("本地数据", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${state.linkCount} 条链接 · ${state.categoryCount} 个分类 · ${state.tagCount} 个标签",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsGroup("AI 摘要（可选）") {
                ClickRow(
                    title = "接口配置",
                    subtitle = viewModel.aiStatus(state)
                ) { showAiConfig = true }
                Text(
                    text = "只用你自己的 OpenAI 兼容接口。开启后，生成摘要时会把该条链接的标题与正文发送给你填写的服务，" +
                        "LinkBox 本身不上传任何数据。密钥以明文保存在本机数据库，仅建议在自有设备上使用。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            SettingsGroup("关于") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("版本", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "更新日志",
                    subtitle = "与仓库 docs/CHANGELOG.md 同步，当前 ${BuildConfig.VERSION_NAME}"
                ) { showChangelog = true }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "项目主页",
                    subtitle = BuildConfig.GITHUB_REPO_URL
                ) { ExternalActions.openUrl(context, BuildConfig.GITHUB_REPO_URL) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "检查更新",
                    subtitle = "在 GitHub Releases 查看最新版本"
                ) { ExternalActions.openUrl(context, BuildConfig.GITHUB_RELEASES_URL) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(
                    title = "反馈问题",
                    subtitle = "GitHub Issues"
                ) { ExternalActions.openUrl(context, BuildConfig.GITHUB_ISSUES_URL) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ClickRow(title = "隐私说明", subtitle = "数据只存在这台手机里") { showPrivacy = true }
            }
            Spacer(Modifier.height(32.dp))
            Text(
                text = "LinkBox · 让收藏变简单，让找回变容易。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("隐私说明") },
            text = {
                Text(
                    "1. 所有收藏数据保存在本机 Room 数据库中，不上传任何服务器。\n" +
                        "2. 只有在保存链接或点击「解析」时才会访问该链接所属网站。\n" +
                        "3. 剪贴板只在用户主动点击「识别剪贴板」时读取，不记录非链接内容。\n" +
                        "4. 备份文件由用户自行选择保存位置，LinkBox 不上传备份。\n" +
                        "5. 应用不含账号体系、统计 SDK 与广告。"
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("知道了") } }
        )
    }

    pendingBookmarkUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingBookmarkUri = null },
            title = { Text("导入书签") },
            text = {
                Text(
                    "文件夹怎么处理？\n\n" +
                        "· 当标签：链接进入「其他收藏」，文件夹名写成标签（可按标签筛选）\n" +
                        "· 当分类：同名分类不存在时自动创建，链接直接进该分类并锁定"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.importBookmarks(
                        uri,
                        com.linkbox.data.backup.BookmarkImportManager.FolderMode.AS_CATEGORY
                    )
                    pendingBookmarkUri = null
                }) { Text("文件夹当分类") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.importBookmarks(
                            uri,
                            com.linkbox.data.backup.BookmarkImportManager.FolderMode.AS_TAG
                        )
                        pendingBookmarkUri = null
                    }) { Text("文件夹当标签") }
                    TextButton(onClick = { pendingBookmarkUri = null }) { Text("取消") }
                }
            }
        )
    }

    if (showAiConfig) {
        var endpoint by remember { mutableStateOf(state.settings.aiEndpoint) }
        var model by remember { mutableStateOf(state.settings.aiModel) }
        var apiKey by remember { mutableStateOf(state.settings.aiApiKey) }
        AlertDialog(
            onDismissRequest = { showAiConfig = false },
            title = { Text("AI 摘要接口") },
            text = {
                Column {
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        label = { Text("接口地址") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("模型") },
                        placeholder = { Text("gpt-4o-mini") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "密钥只保存在本机数据库，不会同步或上传。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    TextButton(onClick = {
                        viewModel.clearAiConfig()
                        endpoint = ""
                        model = ""
                        apiKey = ""
                    }) { Text("清除配置") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveAiConfig(endpoint, model, apiKey)
                    showAiConfig = false
                }, enabled = endpoint.isNotBlank() && model.isNotBlank()) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showAiConfig = false }) { Text("取消") } }
        )
    }

    if (showChangelog) {
        val changelog = remember { loadChangelog(context) }
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("更新日志") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(text = changelog, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        ExternalActions.openUrl(context, BuildConfig.GITHUB_RELEASES_URL)
                    }) { Text("查看发布页") }
                    TextButton(onClick = { showChangelog = false }) { Text("知道了") }
                }
            }
        )
    }

    pendingRestore?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelRestore() },
            title = { Text("恢复备份") },
            text = {
                Text(
                    "备份时间：${pending.fileName}\n" +
                        "包含 ${pending.payload.links.size} 条链接、${pending.payload.categories.size} 个分类。\n\n" +
                        "合并恢复：保留现有数据，跳过重复链接。\n" +
                        "完整恢复：先清空现有链接，再写入备份内容。"
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.applyRestore(RestoreManager.Mode.MERGE) }) { Text("合并恢复") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.applyRestore(RestoreManager.Mode.REPLACE) }) {
                        Text("完整恢复")
                    }
                    TextButton(onClick = { viewModel.cancelRestore() }) { Text("取消") }
                }
            }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 14.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ClickRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 更新日志随 APK 打包（来源：仓库 docs/CHANGELOG.md），发版时只改那一个文件。 */
private fun loadChangelog(context: android.content.Context): String =
    runCatching {
        context.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
    }.getOrDefault("更新日志读取失败，可到 ${BuildConfig.GITHUB_RELEASES_URL} 查看。")
