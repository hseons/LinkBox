package com.linkbox

import com.linkbox.network.UrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UrlNormalizerTest {

    @Test
    fun `去掉协议与域名大小写差异后视为同一链接`() {
        val a = UrlNormalizer.normalize("HTTPS://Example.COM/Article")
        val b = UrlNormalizer.normalize("https://example.com/Article")
        assertEquals(a, b)
    }

    @Test
    fun `去掉跟踪参数后同一篇文章得到同一个 key`() {
        val a = UrlNormalizer.normalize("https://example.com/post?id=42&utm_source=wechat")
        val b = UrlNormalizer.normalize("https://example.com/post?id=42")
        assertEquals(a, b)
    }

    @Test
    fun `保留有意义的查询参数并排序`() {
        val a = UrlNormalizer.normalize("https://example.com/s?b=2&a=1")
        val b = UrlNormalizer.normalize("https://example.com/s?a=1&b=2")
        assertEquals(a, b)
    }

    @Test
    fun `去掉 fragment 与末尾斜杠`() {
        assertEquals(
            UrlNormalizer.normalize("https://example.com/path"),
            UrlNormalizer.normalize("https://example.com/path/#section")
        )
    }

    @Test
    fun `不同路径不会被误判为重复`() {
        assertNotEquals(
            UrlNormalizer.normalize("https://example.com/a"),
            UrlNormalizer.normalize("https://example.com/b")
        )
    }

    @Test
    fun `缺少 scheme 时补全为 https`() {
        assertEquals("https://example.com/x", UrlNormalizer.normalize("example.com/x"))
    }

    @Test
    fun `hostOf 去掉 www 前缀`() {
        assertEquals("github.com", UrlNormalizer.hostOf("https://www.github.com/a/b"))
    }
}
