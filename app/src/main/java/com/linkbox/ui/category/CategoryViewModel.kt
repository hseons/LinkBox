package com.linkbox.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryRow(val category: CategoryEntity, val count: Int)

data class CategoryUiState(
    val rows: List<CategoryRow> = emptyList(),
    val totalCategories: Int = 0,
    val loading: Boolean = true
)

class CategoryViewModel(private val container: AppContainer) : ViewModel() {

    private val categoryRepository = container.categoryRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<CategoryUiState> = combine(
        categoryRepository.allCategories,
        container.linkRepository.links
    ) { categories, links ->
        val counts = links.groupingBy { it.link.categoryId }.eachCount()
        CategoryUiState(
            rows = categories.map { category ->
                CategoryRow(category, counts[category.id] ?: 0)
            },
            totalCategories = categories.size,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryUiState())

    fun createCategory(name: String, color: String, icon: String) {
        viewModelScope.launch {
            val id = categoryRepository.createCategory(name, color, icon)
            _messages.tryEmit(
                SnackMessage(if (id > 0) "分类已创建" else "分类已存在或名称为空")
            )
        }
    }

    fun renameCategory(category: CategoryEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            categoryRepository.updateCategory(category.copy(name = trimmed))
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch { categoryRepository.updateCategory(category) }
    }

    fun toggleHidden(category: CategoryEntity) {
        viewModelScope.launch {
            categoryRepository.setHidden(category.id, !category.isHidden)
            _messages.tryEmit(SnackMessage(if (category.isHidden) "分类已恢复" else "分类已隐藏"))
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            val deleted = categoryRepository.deleteCategory(category.id)
            _messages.tryEmit(
                SnackMessage(
                    if (deleted) "已删除分类，链接已移动到「其他收藏」" else "默认分类不能删除，可以隐藏"
                )
            )
        }
    }
}
