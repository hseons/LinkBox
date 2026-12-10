package com.linkbox

import com.linkbox.data.backup.BackupJson
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.TagEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {

    private val category = CategoryEntity(id = 1, name = "技术开发", icon = "code", color = "#3F5E8C", isDefault = true)
    private val link = LinkEntity(
        id = 7,
        originalUrl = "https://example.com/a",
        normalizedUrl = "https://example.com/a",
        title = "示例文章",
        categoryId = 1,
        createdAt = 1_700_000_000_000,
        updatedAt = 1_700_000_000_000,
        isFavorite = true
    )
    private val tag = TagEntity(id = 3, name = "Kotlin")
    private val relation = LinkTagEntity(linkId = 7, tagId = 3)

    @Test
    fun `导出再导入保持核心字段`() {
        val json = BackupJson.write(listOf(category), listOf(link), listOf(tag), listOf(relation))
        val payload = BackupJson.parse(json)
        assertEquals(1, payload.links.size)
        assertEquals("示例文章", payload.links.first().title)
        assertTrue(payload.links.first().isFavorite)
        assertEquals(1, payload.linkTags.size)
        assertEquals(BackupJson.VERSION, payload.version)
    }

    @Test
    fun `空字段可以往返`() {
        val json = BackupJson.write(emptyList(), listOf(link.copy(description = null, imageUrl = null, note = null)), emptyList(), emptyList())
        val payload = BackupJson.parse(json)
        assertNull(payload.links.first().description)
        assertNull(payload.links.first().imageUrl)
        assertNull(payload.links.first().note)
    }

    @Test(expected = BackupJson.BackupException::class)
    fun `拒绝非 LinkBox 文件`() {
        BackupJson.parse("{\"format\":\"something-else\",\"version\":1}")
    }

    @Test(expected = BackupJson.BackupException::class)
    fun `拒绝过高版本`() {
        BackupJson.parse("{\"format\":\"linkbox-backup\",\"version\":99,\"categories\":[],\"links\":[]}")
    }

    @Test(expected = BackupJson.BackupException::class)
    fun `拒绝缺少必要字段的链接`() {
        BackupJson.parse(
            "{\"format\":\"linkbox-backup\",\"version\":1,\"categories\":[]," +
                "\"links\":[{\"id\":1,\"original_url\":\"\"}]}"
        )
    }

    @Test(expected = BackupJson.BackupException::class)
    fun `拒绝非法 JSON`() {
        BackupJson.parse("not-json")
    }
}
