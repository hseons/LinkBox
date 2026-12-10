package com.linkbox.data.backup

import android.content.Context
import android.net.Uri
import com.linkbox.data.repository.LinkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 批量导出 Markdown（v1.4）。 */
class MarkdownExportManager(
    private val context: Context,
    private val linkRepository: LinkRepository
) {

    suspend fun export(uri: Uri, linkIds: List<Long>? = null): kotlin.Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val all = linkRepository.links.first()
                val target = if (linkIds.isNullOrEmpty()) all else all.filter { it.link.id in linkIds }
                val markdown = MarkdownExporter.build(target)
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error("无法写入目标文件")
                stream.use { it.write(markdown.toByteArray(Charsets.UTF_8)) }
                target.size
            }
        }
}
