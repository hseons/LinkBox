package com.linkbox.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.linkbox.AppContainer
import com.linkbox.LinkBoxApplication

/** 统一从这里拿到带 AppContainer 的 ViewModel，避免每个页面重复写工厂。 */
@Composable
inline fun <reified T : ViewModel> containerViewModel(
    crossinline create: (AppContainer) -> T
): T {
    val context = LocalContext.current
    val container = (context.applicationContext as LinkBoxApplication).container
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}

/** 一次性提示消息。 */
data class UiMessage(val text: String, val id: Long = System.currentTimeMillis())
