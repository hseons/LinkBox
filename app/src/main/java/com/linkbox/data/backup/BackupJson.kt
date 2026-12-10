package com.linkbox.data.backup

import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.LinkEntity
import com.linkbox.data.local.entity.LinkTagEntity
import com.linkbox.data.local.entity.MetadataStatus
import com.linkbox.data.local.entity.TagEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * .linkbox 备份格式：带版本信息的 JSON 数据包（PRD 3.6）。
 * 使用 org.json 而不是序列化库，避免额外依赖，也方便未来版本做字段兼容。
 */
object BackupJson {

    const val FORMAT = "linkbox-backup"
    const val VERSION = 1

    class BackupException(message: String) : Exception(message)

    data class Payload(
        val categories: List<CategoryEntity>,
        val links: List<LinkEntity>,
        val tags: List<TagEntity>,
        val linkTags: List<LinkTagEntity>,
        val version: Int,
        val createdAt: String?
    )

    fun write(
        categories: List<CategoryEntity>,
        links: List<LinkEntity>,
        tags: List<TagEntity>,
        linkTags: List<LinkTagEntity>,
        now: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("created_at", isoTime(now))

        val categoryArray = JSONArray()
        categories.forEach { category ->
            categoryArray.put(JSONObject().apply {
                put("id", category.id)
                put("name", category.name)
                put("icon", category.icon)
                put("color", category.color)
                put("is_default", category.isDefault)
                put("is_hidden", category.isHidden)
                put("sort_order", category.sortOrder)
                put("created_at", category.createdAt)
            })
        }
        root.put("categories", categoryArray)

        val linkArray = JSONArray()
        links.forEach { link ->
            linkArray.put(JSONObject().apply {
                put("id", link.id)
                put("original_url", link.originalUrl)
                put("normalized_url", link.normalizedUrl)
                putNullable("title", link.title)
                putNullable("description", link.description)
                putNullable("image_url", link.imageUrl)
                putNullable("favicon_url", link.faviconUrl)
                putNullable("site_name", link.siteName)
                link.categoryId?.let { put("category_id", it) } ?: put("category_id", JSONObject.NULL)
                putNullable("source_app", link.sourceApp)
                putNullable("note", link.note)
                put("is_favorite", link.isFavorite)
                put("is_read", link.isRead)
                put("is_archived", link.isArchived)
                put("read_later", link.readLater)
                put("created_at", link.createdAt)
                put("updated_at", link.updatedAt)
                link.lastOpenedAt?.let { put("last_opened_at", it) } ?: put("last_opened_at", JSONObject.NULL)
                put("metadata_status", link.metadataStatus)
                put("category_locked", link.categoryLocked)
            })
        }
        root.put("links", linkArray)

        val tagArray = JSONArray()
        tags.forEach { tag ->
            tagArray.put(JSONObject().apply {
                put("id", tag.id)
                put("name", tag.name)
                put("color", tag.color)
                put("created_at", tag.createdAt)
            })
        }
        root.put("tags", tagArray)

        val relationArray = JSONArray()
        linkTags.forEach { relation ->
            relationArray.put(JSONObject().apply {
                put("link_id", relation.linkId)
                put("tag_id", relation.tagId)
            })
        }
        root.put("link_tags", relationArray)

        return root.toString(2)
    }

    fun parse(text: String): Payload {
        val root = runCatching { JSONObject(text) }
            .getOrElse { throw BackupException("文件不是有效的 JSON") }

        val format = root.optString("format")
        if (format != FORMAT) throw BackupException("不是 LinkBox 备份文件")

        val version = root.optInt("version", -1)
        if (version <= 0) throw BackupException("备份缺少版本号")
        if (version > VERSION) throw BackupException("备份版本过高（v$version），请升级 LinkBox")

        val categoriesJson = root.optJSONArray("categories") ?: throw BackupException("备份缺少分类数据")
        val linksJson = root.optJSONArray("links") ?: throw BackupException("备份缺少链接数据")
        val tagsJson = root.optJSONArray("tags") ?: JSONArray()
        val relationsJson = root.optJSONArray("link_tags") ?: JSONArray()

        val categories = categoriesJson.mapObjects { item ->
            val name = item.optString("name").trim()
            if (name.isEmpty()) throw BackupException("存在名称为空的分类")
            CategoryEntity(
                id = item.optLong("id"),
                name = name,
                icon = item.optString("icon", "bookmark"),
                color = item.optString("color", "#7A6F63"),
                isDefault = item.optBoolean("is_default", false),
                isHidden = item.optBoolean("is_hidden", false),
                sortOrder = item.optInt("sort_order", 0),
                createdAt = item.optLong("created_at", System.currentTimeMillis())
            )
        }

        val links = linksJson.mapObjects { item ->
            val original = item.optString("original_url").trim()
            val normalized = item.optString("normalized_url").trim()
            if (original.isEmpty()) throw BackupException("存在缺少 original_url 的记录")
            if (normalized.isEmpty()) throw BackupException("存在缺少 normalized_url 的记录")
            LinkEntity(
                id = item.optLong("id"),
                originalUrl = original,
                normalizedUrl = normalized,
                title = item.nullableString("title"),
                description = item.nullableString("description"),
                imageUrl = item.nullableString("image_url"),
                faviconUrl = item.nullableString("favicon_url"),
                siteName = item.nullableString("site_name"),
                categoryId = if (item.isNull("category_id")) null else item.optLong("category_id"),
                sourceApp = item.nullableString("source_app"),
                note = item.nullableString("note"),
                isFavorite = item.optBoolean("is_favorite", false),
                isRead = item.optBoolean("is_read", false),
                isArchived = item.optBoolean("is_archived", false),
                readLater = item.optBoolean("read_later", false),
                createdAt = item.optLong("created_at", System.currentTimeMillis()),
                updatedAt = item.optLong("updated_at", System.currentTimeMillis()),
                lastOpenedAt = if (item.isNull("last_opened_at")) null else item.optLong("last_opened_at"),
                metadataStatus = runCatching { MetadataStatus.valueOf(item.optString("metadata_status", "PENDING")) }
                    .getOrDefault(MetadataStatus.PENDING).name,
                categoryLocked = item.optBoolean("category_locked", false)
            )
        }

        val tags = tagsJson.mapObjects { item ->
            val name = item.optString("name").trim()
            if (name.isEmpty()) throw BackupException("存在名称为空的标签")
            TagEntity(
                id = item.optLong("id"),
                name = name,
                color = item.optString("color", "#8C6A3F"),
                createdAt = item.optLong("created_at", System.currentTimeMillis())
            )
        }

        val relations = relationsJson.mapObjects { item ->
            LinkTagEntity(linkId = item.optLong("link_id"), tagId = item.optLong("tag_id"))
        }

        if (links.isEmpty() && categories.isEmpty()) throw BackupException("备份内容为空")

        return Payload(
            categories = categories,
            links = links,
            tags = tags,
            linkTags = relations,
            version = version,
            createdAt = root.optString("created_at").takeIf { it.isNotBlank() }
        )
    }

    private inline fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> {
        val result = ArrayList<T>(length())
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            result += transform(item)
        }
        return result
    }

    private fun JSONObject.putNullable(key: String, value: String?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.nullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    fun isoTime(timestamp: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
        format.timeZone = TimeZone.getDefault()
        return format.format(Date(timestamp))
    }
}
