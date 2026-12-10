package com.linkbox

import com.linkbox.network.ArticleExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleExtractorTest {

    private fun html(body: String, head: String = ""): String = """
        <!doctype html>
        <html>
        <head>
          <meta charset="utf-8">
          <title>页面标题 - 示例站</title>
          <meta property="og:title" content="真正的文章标题">
          <meta property="og:site_name" content="示例站">
          <meta name="author" content="张三">
          $head
        </head>
        <body>
          <header><nav><a href="/">首页</a><a href="/hot">热门</a></nav></header>
          <div class="layout">
            <aside class="sidebar"><p>侧边栏广告：快来买</p></aside>
            <article class="post-content">
              $body
            </article>
            <div class="comments"><p>评论区第一楼</p></div>
          </div>
          <footer>版权所有 © 示例站</footer>
          <script>console.log('tracking')</script>
        </body>
        </html>
    """.trimIndent()

    private fun paragraphs(count: Int): String = (1..count).joinToString("") { index ->
        "<p>这是第 $index 段正文，用来验证段落提取。它需要足够长，才能让打分器选中文章容器而不是其它区块。</p>"
    }

    @Test
    fun `提取正文并保留段落`() {
        val article = ArticleExtractor.extract(html(paragraphs(6)), "https://example.com/post")
        assertNotNull(article)
        assertEquals("真正的文章标题", article!!.title)
        assertEquals("示例站", article.siteName)
        assertEquals("张三", article.byline)
        assertEquals(6, article.paragraphs)
        assertTrue(article.text.contains("第 3 段正文"))
    }

    @Test
    fun `剔除导航 广告 评论与脚本`() {
        val article = ArticleExtractor.extract(html(paragraphs(5)), "https://example.com/post")!!
        assertTrue(!article.text.contains("侧边栏广告"))
        assertTrue(!article.text.contains("评论区第一楼"))
        assertTrue(!article.text.contains("tracking"))
        assertTrue(!article.text.contains("版权所有"))
        assertTrue(!article.text.contains("热门"))
    }

    @Test
    fun `阅读时间至少一分钟`() {
        val article = ArticleExtractor.extract(html(paragraphs(2)), "https://example.com/post")!!
        assertTrue(article.readingMinutes >= 1)
        assertTrue(article.units > 0)
    }

    @Test
    fun `正文太短时返回 null`() {
        assertNull(ArticleExtractor.extract("<html><body><p>短</p></body></html>", "https://example.com"))
    }

    @Test
    fun `没有 og 标题时回退到 title 标签`() {
        val raw = """
            <html><head><title>只有 title</title></head>
            <body><article>${paragraphs(4)}</article></body></html>
        """.trimIndent()
        val article = ArticleExtractor.extract(raw, "https://example.com/post")
        assertEquals("只有 title", article?.title)
    }

    @Test
    fun `中英文混排的内容量按字数加词数计算`() {
        val units = ArticleExtractor.unitsOf("这是一个中文句子 hello world 123")
        assertTrue(units >= 8)
    }
}
