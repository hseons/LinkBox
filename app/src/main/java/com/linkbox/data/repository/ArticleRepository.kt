package com.linkbox.data.repository

import com.linkbox.data.local.database.ArticleDao
import com.linkbox.data.local.database.LinkDao
import com.linkbox.data.local.entity.ArticleEntity
import com.linkbox.data.local.entity.ArticleStatus
import com.linkbox.network.ArticleExtractor
import com.linkbox.network.SafeHtmlFetcher
import kotlinx.coroutines.flow.Flow

/**
 * 离线正文仓库：抓取 → 提取 → 落库。
 * 正文失败不影响链接本身，只返回失败原因让界面提示。
 */
class ArticleRepository(
    private val articleDao: ArticleDao,
    private val linkDao: LinkDao,
    private val fetcher: SafeHtmlFetcher = SafeHtmlFetcher()
) {

    sealed interface FetchResult {
        data class Saved(val article: ArticleEntity) : FetchResult
        data class Failed(val reason: String) : FetchResult
    }

    fun observe(linkId: Long): Flow<ArticleEntity?> = articleDao.observe(linkId)

    fun observeCount(): Flow<Int> = articleDao.observeCount()

    suspend fun get(linkId: Long): ArticleEntity? = articleDao.get(linkId)

    suspend fun count(): Int = articleDao.count()

    suspend fun fetchAndSave(linkId: Long): FetchResult {
        val link = linkDao.getById(linkId) ?: return FetchResult.Failed("链接不存在")
        val fetched = when (val result = fetcher.fetch(link.originalUrl)) {
            is SafeHtmlFetcher.Result.Ok -> result
            is SafeHtmlFetcher.Result.Error -> return FetchResult.Failed(result.reason)
        }
        val article = ArticleExtractor.extract(
            html = fetched.html,
            baseUri = fetched.finalUrl,
            fallbackTitle = link.title
        ) ?: return FetchResult.Failed("没能从页面里提取到正文")

        val entity = ArticleEntity(
            linkId = linkId,
            title = article.title,
            byline = article.byline,
            siteName = article.siteName,
            text = article.text,
            paragraphs = article.paragraphs,
            units = article.units,
            readingMinutes = article.readingMinutes,
            fetchedAt = System.currentTimeMillis(),
            status = if (article.units >= 80) ArticleStatus.SUCCESS.name else ArticleStatus.PARTIAL.name
        )
        articleDao.upsert(entity)
        return FetchResult.Saved(entity)
    }

    suspend fun delete(linkId: Long) = articleDao.delete(linkId)

    /** 全文搜索：返回正文命中关键词的链接 id。 */
    suspend fun searchLinkIds(keyword: String): Set<Long> {
        val trimmed = keyword.trim()
        if (trimmed.length < 2) return emptySet()
        // 用户输入的 % 和 _ 是 LIKE 通配符，必须转义，否则会命中所有正文
        val escaped = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return runCatching { articleDao.searchLinkIds(escaped).toSet() }.getOrDefault(emptySet())
    }
}
