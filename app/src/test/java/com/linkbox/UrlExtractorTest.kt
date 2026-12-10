package com.linkbox

import com.linkbox.domain.usecase.UrlExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlExtractorTest {

    @Test
    fun `从分享文本里取出链接`() {
        val result = UrlExtractor.extract("【好文】这篇文章不错 https://example.com/a?b=1 推荐看看")
        assertEquals(1, result.urls.size)
        assertEquals("https://example.com/a?b=1", result.urls.first())
    }

    @Test
    fun `多链接按出现顺序提取`() {
        val result = UrlExtractor.extract("https://a.com/1\nhttps://b.com/2")
        assertEquals(listOf("https://a.com/1", "https://b.com/2"), result.urls)
    }

    @Test
    fun `去掉中文标点尾巴`() {
        val result = UrlExtractor.extract("看这个 https://example.com/x。")
        assertEquals("https://example.com/x", result.urls.first())
    }

    @Test
    fun `重复链接只保留一条`() {
        val result = UrlExtractor.extract("https://example.com/x https://example.com/x/")
        assertEquals(1, result.urls.size)
    }

    @Test
    fun `纯文本没有链接时返回空列表`() {
        assertTrue(UrlExtractor.extract("今天天气不错").urls.isEmpty())
        assertTrue(UrlExtractor.extract(null).urls.isEmpty())
    }
}
