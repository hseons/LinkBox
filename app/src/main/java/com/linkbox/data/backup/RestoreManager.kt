package com.linkbox.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.linkbox.data.local.database.LinkBoxDatabase
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.category.DefaultCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 恢复备份。
 *
 * 安全要求（PRD 3.6）：
 * - 校验文件格式与版本号
 * - 校验必要字段
 * - 检查重复 URL
 * - 全程使用数据库事务，失败自动回滚
 */
class RestoreManager(
    private val context: Context,
    private val database: LinkBoxDatabase
) {

    enum class Mode { MERGE, REPLACE }

    data class Summary(
        val mode: Mode,
        val linksAdded: Int,
        val linksSkipped: Int,
        val categoriesAdded: Int,
        val tagsAdded: Int
    )

    /** 只做读取与校验，不改动数据库。 */
    suspend fun read(uri: Uri): kotlin.Result<BackupJson.Payload> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("无法读取所选文件")
            if (text.isBlank()) error("文件内容为空")
            if (text.length > MAX_FILE_CHARS) error("备份文件过大")
            BackupJson.parse(text)
        }
    }

    suspend fun apply(payload: BackupJson.Payload, mode: Mode): kotlin.Result<Summary> =
        withContext(Dispatchers.IO) {
            runCatching { database.withTransaction { applyInternal(payload, mode) } }
        }

    private suspend fun applyInternal(payload: BackupJson.Payload, mode: Mode): Summary {
        val linkDao = database.linkDao()
        val categoryDao = database.categoryDao()
        val tagDao = database.tagDao()

        if (mode == Mode.REPLACE) {
            // 完整恢复：清空用户链接与标签（link_tags 由外键级联清理）。
            // 分类不物理删除，因为默认分类不可删；下面按名称合并。
            linkDao.deleteByIds(linkDao.getAllOnce().map { it.id })
            tagDao.getAllOnce().forEach { tagDao.deleteTag(it.id) }
            categoryDao.getAllOnce().filter { !it.isDefault }.forEach { categoryDao.deleteCustom(it.id) }
        }

        val existingCategories = categoryDao.getAllOnce().toMutableList()
        val categoryIdMap = HashMap<Long, Long>()
        var categoriesAdded = 0

        payload.categories.forEach { incoming ->
            val matched = existingCategories.firstOrNull { it.name.equals(incoming.name, ignoreCase = true) }
            val targetId = if (matched != null) {
                matched.id
            } else {
                val newId = categoryDao.insert(
                    CategoryEntity(
                        name = incoming.name,
                        icon = incoming.icon,
                        color = incoming.color,
                        isDefault = incoming.isDefault,
                        isHidden = incoming.isHidden,
                        sortOrder = incoming.sortOrder,
                        createdAt = incoming.createdAt
                    )
                )
                if (newId > 0) categoriesAdded++
                existingCategories += incoming.copy(id = newId)
                newId
            }
            categoryIdMap[incoming.id] = targetId
        }

        val existingTags = tagDao.getAllOnce().toMutableList()
        val tagIdMap = HashMap<Long, Long>()
        var tagsAdded = 0

        payload.tags.forEach { incoming ->
            val matched = existingTags.firstOrNull { it.name.equals(incoming.name, ignoreCase = true) }
            val targetId = if (matched != null) {
                matched.id
            } else {
                val newId = tagDao.insert(
                    TagEntity(name = incoming.name, color = incoming.color, createdAt = incoming.createdAt)
                )
                if (newId > 0) {
                    tagsAdded++
                    existingTags += incoming.copy(id = newId)
                }
                newId
            }
            tagIdMap[incoming.id] = targetId
        }

        val fallbackId = categoryDao.findByName(DefaultCategories.fallbackName())?.id
            ?: categoryDao.getAllOnce().firstOrNull()?.id

        var added = 0
        var skipped = 0
        val linkIdMap = HashMap<Long, Long>()

        payload.links.forEach { incoming ->
            val duplicate = linkDao.findByNormalizedUrl(incoming.normalizedUrl)
            if (duplicate != null) {
                skipped++
                linkIdMap[incoming.id] = duplicate.id
                return@forEach
            }
            val mappedCategory = incoming.categoryId?.let { categoryIdMap[it] ?: fallbackId } ?: fallbackId
            val newId = linkDao.insertOrReplace(incoming.copy(id = 0L, categoryId = mappedCategory))
            linkIdMap[incoming.id] = newId
            if (newId > 0) added++
        }

        payload.linkTags.forEach { relation ->
            val linkId = linkIdMap[relation.linkId] ?: return@forEach
            val tagId = tagIdMap[relation.tagId] ?: return@forEach
            if (linkId > 0 && tagId > 0) {
                tagDao.insertLinkTag(LinkTagEntity(linkId = linkId, tagId = tagId))
            }
        }

        return Summary(
            mode = mode,
            linksAdded = added,
            linksSkipped = skipped,
            categoriesAdded = categoriesAdded,
            tagsAdded = tagsAdded
        )
    }

    companion object {
        private const val MAX_FILE_CHARS = 20 * 1024 * 1024
    }
}
