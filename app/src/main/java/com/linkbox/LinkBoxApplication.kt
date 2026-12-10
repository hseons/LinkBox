package com.linkbox

import android.app.Application
import android.content.Intent
import com.linkbox.receiver.ShareIntentParser
import com.linkbox.worker.MetadataWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class LinkBoxApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 待处理的分享内容，由 UI 消费一次后清空。 */
    private val _pendingShare = MutableStateFlow<ShareIntentParser.Payload?>(null)
    val pendingShare: StateFlow<ShareIntentParser.Payload?> = _pendingShare

    /** 已处理过的 Intent 标记，避免配置变更或重复创建时把同一次分享存两遍。 */
    private val handledIntents = ConcurrentHashMap.newKeySet<Int>()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            runCatching { container.seed() }
            runCatching { MetadataWorker.enqueueSweep(this@LinkBoxApplication) }
        }
        // 把「自动识别剪贴板」开关同步到内存，供监听器同步判断。
        appScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.clipboardBridge.autoEnabled = settings.clipboardEnabled && settings.autoClipboardEnabled
            }
        }
    }

    /**
     * 冷启动与热启动都必须处理分享 Intent。
     * 同一个 Intent 对象只消费一次。
     */
    fun offerShareIntent(intent: Intent?) {
        if (!ShareIntentParser.isShareIntent(intent) || intent == null) return
        val token = System.identityHashCode(intent)
        if (!handledIntents.add(token)) return
        val payload = ShareIntentParser.parse(intent) ?: return
        _pendingShare.value = payload
    }

    fun consumeShare() {
        _pendingShare.value = null
    }

    /** 磁贴或通知入口请求「立即保存剪贴板」。 */
    fun requestClipboardSave() {
        container.clipboardBridge.requestExplicitSave()
    }
}
