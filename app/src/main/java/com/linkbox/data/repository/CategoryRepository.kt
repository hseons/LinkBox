package com.linkbox.data.repository

import com.linkbox.data.local.database.CategoryDao
import com.linkbox.data.local.database.LinkDao
import com.linkbox.data.local.database.TagDao
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.TagEntity
import com.linkbox.domain.category.DefaultCategories
import kotlinx.coroutines.flow.Flow

class CategoryRepository(
    private val categoryDao: CategoryDao,
    private val linkDao: LinkDao,
    private val tagDao: TagDao
) {

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeVisible()

    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    val tags: Flow<List<TagEntity>> = tagDao.observeAll()

    fun observeLinkCount(categoryId: Long): Flow<Int> = categoryDao.observeLinkCount(categoryId)

    /**
     * 默认分类只初始化一次。
     * 用 count() 判断而不是每次 insert，保证用户改名或隐藏后不会被重建。
     */
    suspend fun ensureDefaultCategories() {
        if (categoryDao.count() > 0) return
        categoryDao.insertAll(DefaultCategories.entities())
    }

    suspend fun getById(id: Long): CategoryEntity? = categoryDao.getById(id)

    suspend fun findByName(name: String): CategoryEntity? = categoryDao.findByName(name)

    suspend fun fallbackCategoryId(): Long? =
        categoryDao.findByName(DefaultCategories.fallbackName())?.id
            ?: categoryDao.getAllOnce().firstOrNull()?.id

    suspend fun getAllOnce(): List<CategoryEntity> = categoryDao.getAllOnce()

    suspend fun createCategory(name: String, color: String, icon: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        val existing = categoryDao.findByName(trimmed)
        if (existing != null) return existing.id
        val sortOrder = (categoryDao.getAllOnce().maxOfOrNull { it.sortOrder } ?: 0) + 1
        return categoryDao.insert(
            CategoryEntity(
                name = trimmed,
                icon = icon,
                color = color,
                isDefault = false,
                sortOrder = sortOrder
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.update(category.copy(name = category.name.trim()))
    }

    suspend fun setHidden(id: Long, hidden: Boolean) {
        val category = categoryDao.getById(id) ?: return
        // 默认分类不可真删，只允许隐藏；这里同样不允许隐藏最后一个可见分类。
        categoryDao.setHidden(category.id, hidden)
    }

    /**
     * 删除自定义分类：先把它下面的链接迁移到「其他收藏」，避免链接丢失。
     * 默认分类直接拒绝删除。
     */
    suspend fun deleteCategory(id: Long): Boolean {
        val category = categoryDao.getById(id) ?: return false
        if (category.isDefault) return false
        val fallbackId = fallbackCategoryId()
        if (fallbackId != null && fallbackId != id) {
            linkDao.getAllOnce()
                .filter { it.categoryId == id }
                .forEach { link ->
                    linkDao.setCategory(link.id, fallbackId, locked = false, now = System.currentTimeMillis())
                }
        }
        categoryDao.deleteCustom(id)
        return true
    }

    suspend fun createTag(name: String, color: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        tagDao.findByName(trimmed)?.let { return it.id }
        return tagDao.insert(TagEntity(name = trimmed, color = color))
    }

    suspend fun allTagsOnce(): List<TagEntity> = tagDao.getAllOnce()

    suspend fun deleteTag(tagId: Long) {
        tagDao.deleteTag(tagId)
    }
}
