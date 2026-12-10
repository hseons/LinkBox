package com.linkbox.receiver

import android.content.Intent
import com.linkbox.domain.usecase.UrlExtractor

/**
 * 解析系统分享 Intent。
 * 支持 ACTION_SEND 与 ACTION_SEND_MULTIPLE，也兼容部分应用只把文本放进 ClipData 的情况。
 */
object ShareIntentParser {

    data class Payload(
        val urls: List<String>,
        val subject: String?,
        val rawText: String?,
        val sourceApp: String?
    ) {
        val isEmpty: Boolean get() = urls.isEmpty()
    }

    fun isShareIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        return action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE
    }

    fun parse(intent: Intent): Payload? {
        if (!isShareIntent(intent)) return null
        val texts = mutableListOf<String>()

        when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { texts += it }
                intent.getStringExtra(Intent.EXTRA_HTML_TEXT)?.let { texts += it }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.let { texts += it }
                @Suppress("DEPRECATION")
                intent.getStringArrayListExtra(Intent.EXTRA_HTML_TEXT)?.let { texts += it }
            }
        }

        // 有些 App 把正文放在 ClipData 里，EXTRA_TEXT 为空。
        val clipData = intent.clipData
        if (clipData != null) {
            for (index in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(index)
                item.text?.let { texts += it.toString() }
                item.htmlText?.let { texts += it.toString() }
                item.uri?.toString()?.takeIf { it.startsWith("http") }?.let { texts += it }
            }
        }

        val joined = texts.joinToString("\n")
        val extracted = UrlExtractor.extract(joined)
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotBlank() }
        val sourceApp = intent.`package`

        return Payload(
            urls = extracted.urls,
            subject = subject,
            rawText = joined.takeIf { it.isNotBlank() },
            sourceApp = sourceApp
        )
    }
}
