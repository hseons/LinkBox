package com.linkbox

import com.linkbox.data.backup.BookmarkImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkImporterTest {

    private val sample = """
        <!DOCTYPE NETSCAPE-Bookmark-file-1>
        <META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">
        <TITLE>Bookmarks</TITLE>
        <H1>Bookmarks</H1>
        <DL><p>
            <DT><H3>技术</H3>
            <DL><p>
                <DT><A HREF="https://github.com/kotlin/kotlinx.coroutines">kotlinx.coroutines</A>
                <DT><A HREF="https://developer.android.com/jetpack">Jetpack</A>
                <DT><H3>Android</H3>
                <DL><p>
                    <DT><A HREF="https://developer.android.com/compose">Compose</A>
                </DL><p>
            </DL><p>
            <DT><H3>随便看看</H3>
            <DL><p>
                <DT><A HREF="https://example.com/post">一篇博客</A>
                <DT><A HREF="javascript:void(0)">忽略我</A>
                <DT><A HREF="https://example.com/post">重复的博客</A>
            </DL><p>
        </DL><p>
    """.trimIndent()

    @Test
    fun `解析出所有 http 链接`() {
        val parsed = BookmarkImporter.parse(sample)
        assertEquals(4, parsed.count)
        assertEquals(listOf("https://github.com/kotlin/kotlinx.coroutines", "https://developer.android.com/jetpack",
            "https://developer.android.com/compose", "https://example.com/post"), parsed.entries.map { it.url })
    }

    @Test
    fun `按最近的文件夹标题归属`() {
        val parsed = BookmarkImporter.parse(sample)
        assertEquals("技术", parsed.entries[0].folder)
        assertEquals("技术", parsed.entries[1].folder)
        assertEquals("Android", parsed.entries[2].folder)
        assertEquals("随便看看", parsed.entries[3].folder)
    }

    @Test
    fun `文件夹列表去重`() {
        val parsed = BookmarkImporter.parse(sample)
        assertEquals(listOf("技术", "Android", "随便看看"), parsed.folders)
    }

    @Test
    fun `非 http 链接与重复链接被跳过`() {
        val parsed = BookmarkImporter.parse(sample)
        assertTrue(parsed.entries.none { it.url.startsWith("javascript") })
        assertEquals(1, parsed.entries.count { it.url == "https://example.com/post" })
    }

    @Test
    fun `标题被保留`() {
        val parsed = BookmarkImporter.parse(sample)
        assertEquals("kotlinx.coroutines", parsed.entries.first().title)
    }

    @Test
    fun `识别书签文件`() {
        assertTrue(BookmarkImporter.looksLikeBookmarks(sample))
        assertTrue(!BookmarkImporter.looksLikeBookmarks("<html><body>hello</body></html>"))
    }
}
