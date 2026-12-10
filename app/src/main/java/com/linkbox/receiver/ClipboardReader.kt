package com.linkbox.receiver

import android.content.ClipboardManager
import android.content.Context
import com.linkbox.domain.usecase.UrlExtractor

/**
 * 用户主动触发时才读取剪贴板，不做后台监听，也不记录非链接文本。
 */
class ClipboardReader(private val context: Context) {

    data class Result(val urls: List<String>, val rawText: String?)

    fun readUrls(): Result {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return Result(emptyList(), null)
        val clip = manager.primaryClip
        if (clip == null || clip.itemCount == 0) return Result(emptyList(), null)

        val builder = StringBuilder()
        for (index in 0 until clip.itemCount) {
            val item = clip.getItemAt(index)
            item.text?.let { builder.append(it).append('\n') }
            item.uri?.toString()?.takeIf { it.startsWith("http") }?.let { builder.append(it).append('\n') }
        }
        val raw = builder.toString().trim().takeIf { it.isNotBlank() } ?: return Result(emptyList(), null)
        val extracted = UrlExtractor.extract(raw)
        return Result(extracted.urls, raw)
    }
}
