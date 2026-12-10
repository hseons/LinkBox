package com.linkbox.receiver

import android.content.ClipboardManager
import android.content.Context
import android.util.Log

/**
 * 仅在 Activity 处于前台时注册的剪贴板监听。
 * 监听器随 Activity 生命周期注册/注销，不做后台常驻。
 */
class ClipboardMonitor(
    context: Context,
    private val bridge: ClipboardBridge,
    private val reader: ClipboardReader,
    private val onSuggestion: (ClipboardReader.Result, Boolean) -> Unit
) : ClipboardManager.OnPrimaryClipChangedListener {

    private val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private var registered = false

    fun start() {
        if (registered) return
        runCatching {
            manager?.addPrimaryClipChangedListener(this)
            registered = true
        }.onFailure { Log.w(TAG, "注册剪贴板监听失败：${it.message}") }
    }

    fun stop() {
        if (!registered) return
        runCatching { manager?.removePrimaryClipChangedListener(this) }
        registered = false
    }

    override fun onPrimaryClipChanged() {
        inspect(autoSave = false)
    }

    /** 窗口拿到焦点后调用：Android 10+ 只有这时才读得到剪贴板。 */
    fun inspectOnFocus() {
        inspect(autoSave = false)
    }

    fun saveNow() {
        inspect(autoSave = true)
    }

    private fun inspect(autoSave: Boolean) {
        if (!autoSave && !bridge.autoEnabled) return
        val result = runCatching { reader.readUrls() }.getOrNull() ?: return
        if (result.urls.isEmpty()) return
        onSuggestion(result, autoSave)
    }

    private companion object {
        const val TAG = "LinkBoxClipboard"
    }
}
