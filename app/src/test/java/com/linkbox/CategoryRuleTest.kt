package com.linkbox

import com.linkbox.data.local.entity.CategoryRuleEntity
import com.linkbox.domain.category.AutoCategoryEngine
import com.linkbox.domain.category.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRuleTest {

    private val engine = AutoCategoryEngine()

    private fun userRule(
        categoryId: Long = 10L,
        domain: String? = null,
        title: String? = null,
        desc: String? = null,
        enabled: Boolean = true
    ) = CategoryRuleEntity(
        id = 1L,
        categoryId = categoryId,
        domain = domain,
        titleKeywords = title,
        descKeywords = desc,
        enabled = enabled
    )

    private val names = mapOf(10L to "我的收藏", 11L to "灵感库")

    @Test
    fun `用户规则域名命中优先于内置规则`() {
        val result = engine.classify(
            host = "github.com",
            title = null,
            description = null,
            userRules = listOf(userRule(domain = "github.com")),
            categoryNames = names
        )
        assertEquals("我的收藏", result?.categoryName)
        assertTrue((result?.score ?: 0) > AutoCategoryEngine.DOMAIN_SCORE)
    }

    @Test
    fun `用户规则可以只靠标题关键词命中`() {
        val result = engine.classify(
            host = "unknown-site.dev",
            title = "本周周报：三件小事",
            description = null,
            userRules = listOf(userRule(title = "周报")),
            categoryNames = names
        )
        assertEquals("我的收藏", result?.categoryName)
    }

    @Test
    fun `禁用的用户规则不生效`() {
        val result = engine.classify(
            host = "github.com",
            title = null,
            description = null,
            userRules = listOf(userRule(domain = "github.com", enabled = false)),
            categoryNames = names
        )
        assertEquals(DefaultCategories.TECH, result?.categoryName)
    }

    @Test
    fun `没有用户规则时行为与内置规则一致`() {
        val result = engine.classify("bilibili.com", null, null, emptyList(), emptyMap())
        assertEquals(DefaultCategories.VIDEO, result?.categoryName)
    }

    @Test
    fun `用户规则分类名不存在时忽略该规则`() {
        val result = engine.classify(
            host = "bilibili.com",
            title = null,
            description = null,
            userRules = listOf(userRule(categoryId = 999L, domain = "bilibili.com")),
            categoryNames = names
        )
        assertEquals(DefaultCategories.VIDEO, result?.categoryName)
    }

    @Test
    fun `逗号分隔的条件会被拆开并小写化`() {
        val rule = userRule(domain = "Notion.so, figma.com ，canva.com", title = "周报, 复盘")
        assertEquals(listOf("notion.so", "figma.com", "canva.com"), rule.domainList())
        assertEquals(listOf("周报", "复盘"), rule.titleKeywordList())
        assertTrue(rule.titleKeywordList().none { it != it.lowercase() || it.isEmpty() })
    }

    @Test
    fun `空规则被识别为空`() {
        assertTrue(userRule().isEmpty)
        assertTrue(!userRule(domain = "a.com").isEmpty)
    }
}
