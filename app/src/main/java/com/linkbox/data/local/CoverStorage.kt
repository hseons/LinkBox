package com.linkbox.data.local

import android.content.Context
import java.io.File

/**
 * 封面文件缓存（v1.3）。
 * 只存图片字节到私有目录，文件名用链接 id，删除链接时一并清理。
 */
class CoverStorage(context: Context) {

    private val dir: File = File(context.filesDir, "covers").apply { mkdirs() }

    fun fileFor(linkId: Long): File = File(dir, "$linkId.img")

    fun pathFor(linkId: Long): String? = fileFor(linkId).takeIf { it.isFile && it.length() > 0 }?.absolutePath

    fun save(linkId: Long, bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val target = fileFor(linkId)
            val temp = File(dir, "$linkId.tmp")
            temp.writeBytes(bytes)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                temp.delete()
            }
            target.absolutePath
        }.getOrNull()
    }

    fun delete(linkId: Long) {
        runCatching { fileFor(linkId).delete() }
    }

    fun totalBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun clearAll() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }
}
