package com.linkbox.data.repository

import androidx.room.withTransaction
import com.linkbox.data.local.database.LinkBoxDatabase
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.MetadataStatus
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.category.AutoCategoryEngine
import com.linkbox.domain.category.DefaultCategories
import com.linkbox.domain.model.AddLinkOutcome
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.network.MetadataResult
import com.linkbox.network.UrlNormalizer
import com.linkbox.network.UrlValidator
import com.linkbox.network.WebMetadataExtractor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * 链接数据的唯一入口。
 *
 * 关键约束：
 * - 先落库，再补元数据，任何网络问题都不能导致链接丢失。
 * - 元数据写回时不会覆盖用户手动改过的标题和分类。
 */
class LinkRepository(
    private val database: LinkBoxDatabase,
    private val categoryRepository: CategoryRepository,
    private val extractor: WebMetadataExtractor = WebMetadataExtractor(),
    private val categoryEngine: AutoCategoryEngine = AutoCategoryEngine()
) {
    private val linkDao = database.linkDao()
    private val categoryDao = database.categoryDao()
    private val tagDao = database.tagDao()

    val links: Flow<List<LinkWithMeta>> = combine(
        linkDao.observeActive(),
        categoryDao.observeAll(),
        tagDao.observeAll(),
        tagDao.observeLinkTags()
    ) { links, categories, tags, relations ->
        val categoryById = categories.associateBy { it.id }
        val tagById = tags.associateBy { it.id }
        val tagsByLink = relations.groupBy({ it.linkId }, { it.tagId })
        links.map { link ->
            LinkWithMeta(
                link = link,
                category = link.categoryId?.let { categoryById[it] },
                tags = tagsByLink[link.id].orEmpty().mapNotNull { tagById[it] }
                    .sortedBy { it.name.lowercase() }
            )
        }
    }

    val totalCount: Flow<Int> = linkDao.observeTotalCount()

    fun observeLink(id: Long): Flow<LinkWithMeta?> = combine(
        linkDao.observeById(id),
        categoryDao.observeAll(),
        tagDao.observeAll(),
        tagDao.observeLinkTags()
    ) { link, categories, tags, relations ->
        if (link == null) return@combine null
        val tagById = tags.associateBy { it.id }
        LinkWithMeta(
            link = link,
            category = link.categoryId?.let { id2 -> categories.firstOrNull { it.id == id2 } },
            tags = relations.filter { it.linkId == link.id }.mapNotNull { tagById[it.tagId] }
                .sortedBy { it.name.lowercase() }
        )
    }

    suspend fun ensureSeeded() {
        categoryRepository.ensureDefaultCategories()
    }

    /**
     * 新增链接：校验 → 规范化 → 去重 → 立即入库。
     * 返回的 id 交给前台做一次快速元数据解析。
     */
    suspend fun addLink(
        rawUrl: String,
        sourceApp: String? = null,
        titleHint: String? = null,
        categoryId: Long? = null
    ): AddLinkOutcome {
        val validated = when (val check = UrlValidator.validate(rawUrl)) {
            is UrlValidator.Result.Invalid -> return AddLinkOutcome.Rejected(check.reason)
            is UrlValidator.Result.Valid -> check.url
        }
        val normalized = UrlNormalizer.normalize(validated)
        linkDao.findByNormalizedUrl(normalized)?.let { existing ->
            return AddLinkOutcome.Duplicate(existing.id)
        }

        val now = System.currentTimeMillis()
        val assignedCategory = categoryId ?: categoryRepository.fallbackCategoryId()
        val entity = LinkEntity(
            originalUrl = validated,
            normalizedUrl = normalized,
            title = titleHint?.trim()?.takeIf { it.isNotBlank() },
            categoryId = assignedCategory,
            sourceApp = sourceApp,
            createdAt = now,
            updatedAt = now,
            metadataStatus = MetadataStatus.PENDING.name,
            categoryLocked = categoryId != null
        )
        return try {
            val id = linkDao.insert(entity)
            AddLinkOutcome.Added(id)
        } catch (e: Exception) {
            // 唯一索引冲突：并发分享同一链接时也不能报错给用户。
            linkDao.findByNormalizedUrl(normalized)?.let { return AddLinkOutcome.Duplicate(it.id) }
            AddLinkOutcome.Rejected("保存失败：${e.message ?: "未知错误"}")
        }
    }

    suspend fun addLinks(
        urls: List<String>,
        sourceApp: String? = null,
        titleHint: String? = null
    ): List<AddLinkOutcome> = urls.map { addLink(it, sourceApp, titleHint) }

    /**
     * 抓取并写回元数据。失败时只更新 metadata_status，不删除、不清空已有字段。
     */
    suspend fun refreshMetadata(linkId: Long): MetadataResult {
        val link = linkDao.getById(linkId) ?: return MetadataResult.Failure("链接不存在", retryable = false)
        linkDao.setMetadataStatus(linkId, MetadataStatus.LOADING.name, System.currentTimeMillis())

        val result = extractor.extract(link.originalUrl)
        val now = System.currentTimeMillis()

        when (result) {
            is MetadataResult.Failure -> {
                linkDao.setMetadataStatus(linkId, MetadataStatus.FAILED.name, now)
                return result
            }

            is MetadataResult.Success -> {
                val meta = result.metadata
                val auto = if (link.categoryLocked) null else {
                    categoryEngine.classify(
                        host = UrlNormalizer.hostOf(link.originalUrl),
                        title = meta.title ?: link.title,
                        description = meta.description ?: link.description
                    )
                }
                val resolvedCategoryId = when {
                    link.categoryLocked -> link.categoryId
                    auto != null -> categoryRepository.findByName(auto.categoryName)?.id ?: link.categoryId
                    else -> categoryRepository.fallbackCategoryId() ?: link.categoryId
                }

                database.withTransaction {
                    val fresh = linkDao.getById(linkId) ?: return@withTransaction
                    linkDao.update(
                        fresh.copy(
                            // 用户手动改过的标题优先，自动解析只填补空值
                            title = fresh.title?.takeIf { it.isNotBlank() } ?: meta.title,
                            description = fresh.description?.takeIf { it.isNotBlank() } ?: meta.description,
                            imageUrl = fresh.imageUrl?.takeIf { it.isNotBlank() } ?: meta.imageUrl,
                            faviconUrl = fresh.faviconUrl?.takeIf { it.isNotBlank() } ?: meta.faviconUrl,
                            siteName = fresh.siteName?.takeIf { it.isNotBlank() } ?: meta.siteName,
                            categoryId = resolvedCategoryId,
                            metadataStatus = if (result.partial) MetadataStatus.PARTIAL.name else MetadataStatus.SUCCESS.name,
                            updatedAt = now
                        )
                    )
                }
            }
        }
        return result
    }

    /** 编辑器里的「解析」预览：不落库，只返回抓取结果。 */
    suspend fun previewMetadata(rawUrl: String): MetadataResult {
        val validated = when (val check = UrlValidator.validate(rawUrl)) {
            is UrlValidator.Result.Invalid -> return MetadataResult.Failure(check.reason, retryable = false)
            is UrlValidator.Result.Valid -> check.url
        }
        return extractor.extract(validated)
    }

    suspend fun getById(id: Long): LinkEntity? = linkDao.getById(id)

    suspend fun getByIds(ids: List<Long>): List<LinkEntity> = linkDao.getByIds(ids)

    suspend fun getLinksNeedingMetadata(limit: Int = 20): List<LinkEntity> =
        linkDao.getLinksNeedingMetadata(limit)

    suspend fun getLinkTags(linkId: Long): List<TagEntity> =
        tagDao.getTagsForLink(linkId).mapNotNull { relation -> tagDao.getById(relation.tagId) }

    suspend fun markOpened(id: Long) {
        linkDao.markOpened(id, System.currentTimeMillis())
    }

    suspend fun setFavorite(id: Long, value: Boolean) =
        linkDao.setFavorite(id, value, System.currentTimeMillis())

    suspend fun setReadLater(id: Long, value: Boolean) =
        linkDao.setReadLater(id, value, System.currentTimeMillis())

    suspend fun setRead(id: Long, value: Boolean) = linkDao.setRead(id, value, System.currentTimeMillis())

    suspend fun setNote(id: Long, note: String?) =
        linkDao.setNote(id, note?.trim()?.takeIf { it.isNotBlank() }, System.currentTimeMillis())

    suspend fun setCategory(id: Long, categoryId: Long) =
        linkDao.setCategory(id, categoryId, locked = true, now = System.currentTimeMillis())

    suspend fun updateFields(id: Long, title: String?, description: String?, categoryId: Long?, note: String?) {
        val current = linkDao.getById(id) ?: return
        linkDao.update(
            current.copy(
                title = title?.trim()?.takeIf { it.isNotBlank() },
                description = description?.trim()?.takeIf { it.isNotBlank() },
                categoryId = categoryId ?: current.categoryId,
                categoryLocked = categoryId != null || current.categoryLocked,
                note = note?.trim()?.takeIf { it.isNotBlank() },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setTags(linkId: Long, tagNames: List<String>) {
        database.withTransaction {
            tagDao.clearTagsForLink(linkId)
            tagNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
                .forEach { name ->
                    val tagId = tagDao.findByName(name)?.id ?: tagDao.insert(TagEntity(name = name))
                    if (tagId > 0L) tagDao.insertLinkTag(LinkTagEntity(linkId = linkId, tagId = tagId))
                }
        }
    }

    suspend fun addTagToLink(linkId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val tagId = tagDao.findByName(trimmed)?.id ?: tagDao.insert(TagEntity(name = trimmed))
        if (tagId > 0L) tagDao.insertLinkTag(LinkTagEntity(linkId = linkId, tagId = tagId))
    }

    suspend fun removeTagFromLink(linkId: Long, tagId: Long) {
        tagDao.deleteLinkTag(linkId, tagId)
        if (tagDao.countTagUsage(tagId) == 0) tagDao.deleteTag(tagId)
    }

    /** 删除单条；返回原记录用于撤销。 */
    suspend fun deleteLink(id: Long): LinkEntity? {
        val entity = linkDao.getById(id) ?: return null
        linkDao.deleteById(id)
        return entity
    }

    suspend fun deleteLinks(ids: List<Long>): List<LinkEntity> {
        val entities = linkDao.getByIds(ids)
        linkDao.deleteByIds(ids)
        return entities
    }

    /** 撤销删除：保留原 id 与时间戳。 */
    suspend fun restoreLink(entity: LinkEntity) {
        linkDao.insertOrReplace(entity)
    }

    suspend fun restoreLinks(entities: List<LinkEntity>) {
        linkDao.insertAll(entities)
    }

    suspend fun batchSetFavorite(ids: List<Long>, value: Boolean) {
        val now = System.currentTimeMillis()
        database.withTransaction { ids.forEach { linkDao.setFavorite(it, value, now) } }
    }

    suspend fun batchSetReadLater(ids: List<Long>, value: Boolean) {
        val now = System.currentTimeMillis()
        database.withTransaction { ids.forEach { linkDao.setReadLater(it, value, now) } }
    }

    /** 批量打标签：标签名不区分大小写，已存在则复用。 */
    suspend fun batchAddTag(ids: List<Long>, rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty() || ids.isEmpty()) return
        database.withTransaction {
            val tagId = tagDao.findByName(name)?.id ?: tagDao.insert(TagEntity(name = name))
            if (tagId > 0L) {
                ids.forEach { linkId ->
                    tagDao.insertLinkTag(LinkTagEntity(linkId = linkId, tagId = tagId))
                }
            }
        }
    }

    suspend fun batchSetRead(ids: List<Long>, value: Boolean) {
        val now = System.currentTimeMillis()
        database.withTransaction { ids.forEach { linkDao.setRead(it, value, now) } }
    }

    suspend fun batchSetCategory(ids: List<Long>, categoryId: Long) {
        val now = System.currentTimeMillis()
        database.withTransaction { ids.forEach { linkDao.setCategory(it, categoryId, true, now) } }
    }

    /** 备份/恢复专用：直接写入完整实体。 */
    suspend fun insertRaw(entity: LinkEntity): Long = linkDao.insertOrReplace(entity)

    suspend fun upsertLinks(entities: List<LinkEntity>) {
        database.withTransaction { linkDao.insertAll(entities) }
    }

    suspend fun replaceAll(links: List<LinkEntity>, clearFirst: Boolean) {
        database.withTransaction {
            if (clearFirst) {
                linkDao.deleteByIds(linkDao.getAllOnce().map { it.id })
            }
            linkDao.insertAll(links)
        }
    }

    suspend fun allLinksOnce(): List<LinkEntity> = linkDao.getAllOnce()

    suspend fun allLinkTagsOnce() = tagDao.getAllLinkTagsOnce()

    suspend fun allTagsOnce(): List<TagEntity> = tagDao.getAllOnce()

    suspend fun seedTag(name: String, color: String): Long = categoryRepository.createTag(name, color)

    fun fallbackCategoryName(): String = DefaultCategories.fallbackName()

    /** 搜索：标题 / 描述 / URL / 域名 / 备注 / 标签，均不区分大小写。 */
    fun searchableText(item: LinkWithMeta): String = buildString {
        append(item.link.title.orEmpty()).append(' ')
        append(item.link.description.orEmpty()).append(' ')
        append(item.link.originalUrl).append(' ')
        append(item.link.normalizedUrl).append(' ')
        append(item.link.siteName.orEmpty()).append(' ')
        append(item.link.note.orEmpty()).append(' ')
        append(item.tags.joinToString(" ") { it.name })
    }.lowercase()

    fun observeCount(): Flow<Int> = totalCount.map { it }
}
