package com.linkbox.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.domain.model.AddLinkOutcome
import com.linkbox.domain.usecase.UrlExtractor
import com.linkbox.network.MetadataResult
import com.linkbox.network.WebMetadata
import com.linkbox.ui.common.SnackMessage
import com.linkbox.worker.MetadataWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EditorUiState(
    val urlInput: String = "",
    val title: String = "",
    val tagInput: String = "",
    val tags: List<String> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: Long? = null,
    val preview: WebMetadata? = null,
    val previewError: String? = null,
    val parsing: Boolean = false,
    val saving: Boolean = false,
    val editingId: Long? = null,
    val originalUrl: String? = null
) {
    val canParse: Boolean get() = urlInput.isNotBlank() && !parsing
    val canSave: Boolean get() = urlInput.isNotBlank() && !saving
}

class EditorViewModel(
    private val container: AppContainer,
    private val editingId: Long?
) : ViewModel() {

    private val repository = container.linkRepository

    private val _state = MutableStateFlow(EditorUiState(editingId = editingId))
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            container.categoryRepository.categories.collect { categories ->
                _state.value = _state.value.copy(categories = categories)
            }
        }
        if (editingId != null) {
            viewModelScope.launch { loadForEdit(editingId) }
        }
    }

    private suspend fun loadForEdit(id: Long) {
        val link = repository.getById(id) ?: return
        val tags = repository.getLinkTags(id).map { it.name }
        _state.value = _state.value.copy(
            urlInput = link.originalUrl,
            originalUrl = link.originalUrl,
            title = link.title.orEmpty(),
            selectedCategoryId = link.categoryId,
            tags = tags
        )
    }

    fun setUrlInput(value: String) {
        _state.value = _state.value.copy(urlInput = value, previewError = null)
    }

    fun setTitle(value: String) {
        _state.value = _state.value.copy(title = value)
    }

    fun setTagInput(value: String) {
        _state.value = _state.value.copy(tagInput = value)
    }

    fun addTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val tags = (_state.value.tags + trimmed).distinctBy { it.lowercase() }
        _state.value = _state.value.copy(tags = tags, tagInput = "")
    }

    fun removeTag(name: String) {
        _state.value = _state.value.copy(tags = _state.value.tags.filterNot { it == name })
    }

    fun selectCategory(id: Long?) {
        _state.value = _state.value.copy(selectedCategoryId = id)
    }

    /** 解析第一个链接，只做预览；真正保存一定不依赖解析结果。 */
    fun parse() {
        val urls = UrlExtractor.extract(_state.value.urlInput).urls
        if (urls.isEmpty()) {
            _state.value = _state.value.copy(previewError = "没有识别到有效链接")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(parsing = true, previewError = null)
            when (val result = repository.previewMetadata(urls.first())) {
                is MetadataResult.Success -> {
                    _state.value = _state.value.copy(
                        parsing = false,
                        preview = result.metadata,
                        title = _state.value.title.ifBlank { result.metadata.title.orEmpty() }
                    )
                }
                is MetadataResult.Failure -> {
                    _state.value = _state.value.copy(parsing = false, previewError = result.reason)
                }
            }
        }
    }

    fun save(onSaved: (String) -> Unit) {
        val current = _state.value
        if (current.saving) return
        val urls = UrlExtractor.extract(current.urlInput).urls
        if (urls.isEmpty()) {
            _state.value = current.copy(previewError = "没有识别到有效链接")
            return
        }

        viewModelScope.launch {
            _state.value = current.copy(saving = true)

            if (editingId != null) {
                repository.updateFields(
                    id = editingId,
                    title = current.title.ifBlank { null },
                    description = null,
                    categoryId = current.selectedCategoryId,
                    note = null
                )
                repository.setTags(editingId, current.tags)
                _state.value = _state.value.copy(saving = false)
                onSaved("已保存修改")
                return@launch
            }

            val outcomes = urls.map { url ->
                repository.addLink(
                    rawUrl = url,
                    sourceApp = null,
                    titleHint = current.title.ifBlank { null },
                    categoryId = current.selectedCategoryId
                )
            }
            outcomes.filterIsInstance<AddLinkOutcome.Added>().forEach { added ->
                if (current.tags.isNotEmpty()) repository.setTags(added.linkId, current.tags)
            }
            outcomes.filterIsInstance<AddLinkOutcome.Added>()
                .drop(FOREGROUND_LIMIT)
                .forEach { MetadataWorker.enqueue(container.appContext, it.linkId) }
            outcomes.filterIsInstance<AddLinkOutcome.Added>()
                .take(FOREGROUND_LIMIT)
                .forEach { added ->
                    when (val result = repository.refreshMetadata(added.linkId)) {
                        is MetadataResult.Failure -> if (result.retryable) {
                            MetadataWorker.enqueue(container.appContext, added.linkId)
                        }
                        else -> Unit
                    }
                }

            val added = outcomes.filterIsInstance<AddLinkOutcome.Added>().size
            val duplicated = outcomes.filterIsInstance<AddLinkOutcome.Duplicate>().size
            val rejected = outcomes.filterIsInstance<AddLinkOutcome.Rejected>()
            val text = buildString {
                if (added > 0) append("已保存 $added 条")
                if (duplicated > 0) {
                    if (isNotEmpty()) append("，")
                    append("$duplicated 条已存在")
                }
                if (rejected.isNotEmpty()) {
                    if (isNotEmpty()) append("，")
                    append(rejected.first().reason)
                }
                if (isEmpty()) append("没有需要保存的链接")
            }
            _state.value = _state.value.copy(saving = false)
            onSaved(text)
        }
    }

    private companion object {
        const val FOREGROUND_LIMIT = 3
    }
}
