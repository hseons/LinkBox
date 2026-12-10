package com.linkbox.data.backup

import android.content.Context
import android.net.Uri
import com.linkbox.data.repository.LinkRepository
import com.linkbox.domain.model.AddLinkOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 浏览器书签导入（v1.4）：读取导出的 HTML，批量落库并按规则归类。
 * 与备份恢复一样走 SAF，不申请存储权限。
 */
class BookmarkImportManager(
    private val context: Context,
    private val linkRepository: LinkRepository
) {

    /** v1.5：导入时文件夹的处理方式。 */
    enum class FolderMode { AS_TAG, AS_CATEGORY }

    data class Summary(
        val added: Int,
        val duplicate: Int,
        val rejected: Int,
        val folders: List<String>
    )

    suspend fun importFrom(
        uri: Uri,
        mode: FolderMode = FolderMode.AS_TAG
    ): kotlin.Result<Summary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val html = context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBounded(stream)
                } ?: error("无法读取所选文件")

                if (!BookmarkImporter.looksLikeBookmarks(html)) {
                    error("这不像浏览器导出的书签文件")
                }
                val parsed = BookmarkImporter.parse(html)
                if (parsed.entries.isEmpty()) error("文件里没有可导入的链接")

                var added = 0
                var duplicate = 0
                var rejected = 0

                parsed.entries.forEach { entry ->
                    when (val outcome = linkRepository.importLink(entry.url, titleHint = entry.title)) {
                        is AddLinkOutcome.Added -> {
                            added++
                            entry.folder?.let { folder ->
                                when (mode) {
                                    FolderMode.AS_TAG -> linkRepository.addTagToLink(outcome.linkId, folder)
                                    FolderMode.AS_CATEGORY ->
                                        linkRepository.assignCategoryForImport(outcome.linkId, folder)
                                }
                            }
                        }
                        is AddLinkOutcome.Duplicate -> duplicate++
                        is AddLinkOutcome.Rejected -> rejected++
                    }
                }
                // 导入后按规则重新整理一次分类（不影响已锁定的链接）
                runCatching { linkRepository.recategorizeUnlocked() }

                Summary(added = added, duplicate = duplicate, rejected = rejected, folders = parsed.folders)
            }
        }

    /** 用手写循环读取，避免 InputStream.readNBytes（Android 13 才提供）。 */
    private fun readBounded(stream: java.io.InputStream): String {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(chunk)
            if (read <= 0) break
            total += read
            if (total > MAX_BYTES) error("书签文件过大")
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray().toString(Charsets.UTF_8)
    }

    private companion object {
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
