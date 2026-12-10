package com.linkbox

import android.content.Context
import com.linkbox.data.backup.BackupManager
import com.linkbox.data.backup.BookmarkImportManager
import com.linkbox.data.backup.MarkdownExportManager
import com.linkbox.data.backup.RestoreManager
import com.linkbox.data.local.CoverStorage
import com.linkbox.data.local.database.LinkBoxDatabase
import com.linkbox.data.repository.ArticleRepository
import com.linkbox.data.repository.CategoryRepository
import com.linkbox.data.repository.CategoryRuleRepository
import com.linkbox.data.repository.LinkRepository
import com.linkbox.data.repository.SearchHistoryRepository
import com.linkbox.data.repository.SettingsRepository
import com.linkbox.receiver.ClipboardBridge
import com.linkbox.receiver.ClipboardReader

/**
 * 轻量手写依赖容器。
 * MVP 不引入 Hilt，避免为架构完整而增加构建复杂度。
 */
class AppContainer(context: Context) {

    val appContext: android.content.Context = context.applicationContext

    val database: LinkBoxDatabase = LinkBoxDatabase.get(appContext)

    val settingsRepository = SettingsRepository(database.settingsDao())

    val categoryRepository = CategoryRepository(
        categoryDao = database.categoryDao(),
        linkDao = database.linkDao(),
        tagDao = database.tagDao()
    )

    val coverStorage = CoverStorage(appContext)

    val linkRepository = LinkRepository(
        database = database,
        categoryRepository = categoryRepository,
        coverStorage = coverStorage
    )

    val categoryRuleRepository = CategoryRuleRepository(
        ruleDao = database.categoryRuleDao(),
        categoryDao = database.categoryDao(),
        linkRepository = linkRepository
    )

    /** 离线正文（v1.2）。 */
    val articleRepository = ArticleRepository(
        articleDao = database.articleDao(),
        linkDao = database.linkDao()
    )

    val backupManager = BackupManager(appContext, database)

    val restoreManager = RestoreManager(appContext, database)

    /** v1.4：浏览器书签导入与 Markdown 导出。 */
    val bookmarkImportManager = BookmarkImportManager(appContext, linkRepository)

    val markdownExportManager = MarkdownExportManager(appContext, linkRepository)

    /** v1.4：可选 AI 摘要。 */
    val aiSummaryService = com.linkbox.network.AiSummaryService()

    val clipboardReader = ClipboardReader(appContext)

    /** 搜索历史（v1.1 起落库）。 */
    val searchHistoryRepository = SearchHistoryRepository(database.searchHistoryDao())

    /** 剪贴板事件中转，Application 与 UI 共用。 */
    val clipboardBridge = ClipboardBridge()

    /** 首次启动写入默认分类与默认设置，重复调用安全。 */
    suspend fun seed() {
        categoryRepository.ensureDefaultCategories()
        settingsRepository.current()
    }
}
