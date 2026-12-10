package com.linkbox.data.repository

import com.linkbox.data.local.database.CategoryDao
import com.linkbox.data.local.database.CategoryRuleDao
import com.linkbox.data.local.entity.CategoryRuleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** v1.3：自定义分类规则的读写与「按规则重新整理」。 */
class CategoryRuleRepository(
    private val ruleDao: CategoryRuleDao,
    private val categoryDao: CategoryDao,
    private val linkRepository: LinkRepository
) {

    data class RuleRow(val rule: CategoryRuleEntity, val categoryName: String)

    val rules: Flow<List<RuleRow>> = combine(
        ruleDao.observeAll(),
        categoryDao.observeAll()
    ) { rules, categories ->
        val names = categories.associate { it.id to it.name }
        rules.mapNotNull { rule ->
            names[rule.categoryId]?.let { RuleRow(rule, it) }
        }
    }

    suspend fun save(rule: CategoryRuleEntity): Long {
        if (rule.isEmpty) return -1L
        return if (rule.id == 0L) {
            ruleDao.insert(rule)
        } else {
            ruleDao.update(rule)
            rule.id
        }
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = ruleDao.setEnabled(id, enabled)

    suspend fun delete(id: Long) = ruleDao.delete(id)

    suspend fun deleteByCategory(categoryId: Long) = ruleDao.deleteByCategory(categoryId)

    /** 按当前规则重新整理未锁定的链接，返回变化条数。 */
    suspend fun recategorize(): Int = linkRepository.recategorizeUnlocked()
}
