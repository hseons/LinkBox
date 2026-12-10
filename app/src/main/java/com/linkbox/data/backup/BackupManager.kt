package com.linkbox.data.backup

import android.content.Context
import android.net.Uri
import com.linkbox.data.local.database.LinkBoxDatabase
import com.linkbox.domain.category.DefaultCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 导出 .linkbox 文件（本质是带版本号的 JSON）。
 * 使用 SAF，用户自己选择保存位置，不需要存储权限。
 * 图片缓存不进入备份，恢复后按需重新加载。
 */
class BackupManager(
    private val context: Context,
    private val database: LinkBoxDatabase
) {

    data class Result(val linkCount: Int, val categoryCount: Int, val tagCount: Int)

    suspend fun exportTo(uri: Uri): kotlin.Result<Result> = withContext(Dispatchers.IO) {
        runCatching {
            val links = database.linkDao().getAllOnce()
            val categories = database.categoryDao().getAllOnce()
            val tags = database.tagDao().getAllOnce()
            val relations = database.tagDao().getAllLinkTagsOnce()

            val json = BackupJson.write(
                categories = categories,
                links = links,
                tags = tags,
                linkTags = relations
            )

            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("无法写入目标文件")
            stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }

            Result(linkCount = links.size, categoryCount = categories.size, tagCount = tags.size)
        }
    }

    /** 备份文件名：linkbox-20261210-1030.linkbox */
    fun suggestedFileName(now: Long = System.currentTimeMillis()): String {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
            .format(java.util.Date(now))
        return "linkbox-$stamp.linkbox"
    }

    fun fallbackCategoryName(): String = DefaultCategories.fallbackName()
}
