package com.linkbox.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

object ExternalActions {

    fun openUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "没有可以打开该链接的应用", Toast.LENGTH_SHORT).show() }
    }

    fun shareUrl(context: Context, url: String, title: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "分享链接"))
        }
    }

    fun copyUrl(context: Context, url: String) {
        val manager = ContextCompat.getSystemService(context, ClipboardManager::class.java)
        manager?.setPrimaryClip(ClipData.newPlainText("LinkBox", url))
        Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
    }

    fun openExternalUri(context: Context, uri: Uri) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
}
