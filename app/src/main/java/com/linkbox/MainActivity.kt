package com.linkbox

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.linkbox.data.local.entity.AppSettingsEntity
import com.linkbox.data.local.entity.ThemeMode
import com.linkbox.receiver.ClipboardMonitor
import com.linkbox.ui.navigation.LinkBoxApp
import com.linkbox.ui.theme.LinkBoxTheme

class MainActivity : ComponentActivity() {

    private lateinit var clipboardMonitor: ClipboardMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LinkBoxApplication

        clipboardMonitor = ClipboardMonitor(
            context = this,
            bridge = app.container.clipboardBridge,
            reader = app.container.clipboardReader
        ) { result, autoSave ->
            app.container.clipboardBridge.offer(result.urls, result.rawText, autoSave)
        }

        app.offerShareIntent(intent)
        handleClipboardAction(intent)

        setContent {
            val settings by app.container.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = AppSettingsEntity())

            LinkBoxTheme(themeMode = ThemeMode.of(settings.themeMode)) {
                LinkBoxApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as LinkBoxApplication).offerShareIntent(intent)
        handleClipboardAction(intent)
    }

    override fun onResume() {
        super.onResume()
        clipboardMonitor.start()
    }

    override fun onPause() {
        clipboardMonitor.stop()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        val bridge = (application as LinkBoxApplication).container.clipboardBridge
        // Android 10+ 只有在窗口有焦点时才能读剪贴板，所以放在这里。
        if (bridge.consumeExplicitSave()) {
            clipboardMonitor.saveNow()
        } else {
            clipboardMonitor.inspectOnFocus()
        }
    }

    private fun handleClipboardAction(intent: Intent?) {
        if (intent?.action == ACTION_SAVE_CLIPBOARD) {
            (application as LinkBoxApplication).requestClipboardSave()
        }
    }

    companion object {
        /** 快速设置磁贴 / 外部快捷入口：立即保存剪贴板。 */
        const val ACTION_SAVE_CLIPBOARD = "com.linkbox.action.SAVE_CLIPBOARD"
    }
}
