package com.linkbox

import com.linkbox.domain.category.AutoCategoryEngine
import com.linkbox.domain.category.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCategoryEngineTest {

    private val engine = AutoCategoryEngine()

    @Test
    fun `github 命中技术开发`() {
        val result = engine.classify("github.com", "一个开源项目", null)
        assertEquals(DefaultCategories.TECH, result?.categoryName)
        assertTrue((result?.score ?: 0) >= 60)
    }

    @Test
    fun `bilibili 命中视频内容`() {
        assertEquals(DefaultCategories.VIDEO, engine.classify("bilibili.com", "某视频", null)?.categoryName)
    }

    @Test
    fun `域名加标题关键词得分更高`() {
        val withKeyword = engine.scoreAll("github.com", "源码解析", "工程实践")
        val withoutKeyword = engine.scoreAll("github.com", "随便看看", null)
        assertTrue((withKeyword[DefaultCategories.TECH] ?: 0) > (withoutKeyword[DefaultCategories.TECH] ?: 0))
    }

    @Test
    fun `无法识别的域名返回 null 由调用方落其他收藏`() {
        assertNull(engine.classify("example.org", null, null))
    }

    @Test
    fun `子域名同样能匹配规则`() {
        assertEquals(
            DefaultCategories.TECH,
            engine.classify("gist.github.com", null, null)?.categoryName
        )
    }
}
