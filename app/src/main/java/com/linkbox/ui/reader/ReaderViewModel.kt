package com.linkbox.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.ArticleEntity
import com.linkbox.domain.model.LinkWithMeta
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReaderViewModel(
    private val container: AppContainer,
    private val linkId: Long
) : ViewModel() {

    private val articleRepository = container.articleRepository

    val article: StateFlow<ArticleEntity?> = articleRepository.observe(linkId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val link: StateFlow<LinkWithMeta?> = container.linkRepository.observeLink(linkId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val fontScale: StateFlow<Float> = container.settingsRepository.settings
        .map { it.readerFontScale }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1.0f)

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    var fetching by mutableStateOf(false)
        private set

    fun fetchArticle() {
        if (fetching) return
        viewModelScope.launch {
            fetching = true
            when (val result = articleRepository.fetchAndSave(linkId)) {
                is com.linkbox.data.repository.ArticleRepository.FetchResult.Saved ->
                    _messages.tryEmit(SnackMessage("正文已保存到本地"))
                is com.linkbox.data.repository.ArticleRepository.FetchResult.Failed ->
                    _messages.tryEmit(SnackMessage("${result.reason}，稍后再试"))
            }
            fetching = false
        }
    }

    fun deleteArticle() {
        viewModelScope.launch {
            articleRepository.delete(linkId)
            _messages.tryEmit(SnackMessage("离线正文已删除"))
        }
    }

    fun changeFontScale(delta: Float) {
        viewModelScope.launch {
            container.settingsRepository.setReaderFontScale(fontScale.value + delta)
        }
    }
}
