package com.linkbox.receiver

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Collections

/**
 * 剪贴板事件的中转站。
 *
 * Android 10（API 29）起系统禁止后台应用读取剪贴板，只有在有窗口焦点时才可用，
 * 因此 LinkBox 的「自动识别」只能在应用处于前台时工作：
 * - 打开 / 回到应用时自动检测一次
 * - 应用在前台期间监听剪贴板变化
 * - 快速设置磁贴一键打开并保存
 * 这不是权限问题，任何应用都无法在后台偷读剪贴板。
 */
class ClipboardBridge {

    data class Suggestion(
        val urls: List<String>,
        val rawText: String?,
        /** true = 磁贴触发的直接保存；false = 需要用户确认的建议条 */
        val autoSave: Boolean
    )

    private val _suggestion = MutableStateFlow<Suggestion?>(null)
    val suggestion: StateFlow<Suggestion?> = _suggestion

    /** 设置里的自动识别开关，由 Application 从数据库同步过来。 */
    @Volatile
    var autoEnabled: Boolean = false

    /** 已建议过的内容指纹，避免同一个剪贴板反复弹提示。 */
    private val suggestedKeys = Collections.synchronizedSet(HashSet<String>())

    @Volatile
    var pendingExplicitSave: Boolean = false
        private set

    fun requestExplicitSave() {
        pendingExplicitSave = true
    }

    fun consumeExplicitSave(): Boolean {
        val value = pendingExplicitSave
        pendingExplicitSave = false
        return value
    }

    /**
     * @return true 表示这次内容需要提示或保存；false 表示已处理过 / 无链接。
     */
    fun offer(urls: List<String>, rawText: String?, autoSave: Boolean): Boolean {
        if (urls.isEmpty()) return false
        val key = urls.joinToString("|")
        if (!autoSave && !suggestedKeys.add(key)) return false
        if (autoSave) suggestedKeys.add(key)
        _suggestion.value = Suggestion(urls = urls, rawText = rawText, autoSave = autoSave)
        return true
    }

    fun clear() {
        _suggestion.value = null
    }

    /** 用户忽略后，同一内容不再重复提示，除非剪贴板变化或应用重启。 */
    fun dismiss() {
        _suggestion.value = null
    }

    fun resetHistory() {
        suggestedKeys.clear()
    }
}
