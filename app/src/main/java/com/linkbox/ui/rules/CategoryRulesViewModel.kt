package com.linkbox.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.linkbox.AppContainer
import com.linkbox.data.local.entity.CategoryEntity
import com.linkbox.data.local.entity.CategoryRuleEntity
import com.linkbox.data.repository.CategoryRuleRepository
import com.linkbox.ui.common.SnackMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoryRulesViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.categoryRuleRepository

    private val _messages = MutableSharedFlow<SnackMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackMessage> = _messages.asSharedFlow()

    val rules: StateFlow<List<CategoryRuleRepository.RuleRow>> = repository.rules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = container.categoryRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(rule: CategoryRuleEntity) {
        if (rule.isEmpty) {
            _messages.tryEmit(SnackMessage("至少填一个域名或关键词"))
            return
        }
        viewModelScope.launch {
            val id = repository.save(rule)
            _messages.tryEmit(SnackMessage(if (id > 0) "规则已保存" else "规则保存失败"))
        }
    }

    fun toggle(row: CategoryRuleRepository.RuleRow) {
        viewModelScope.launch { repository.setEnabled(row.rule.id, !row.rule.enabled) }
    }

    fun delete(row: CategoryRuleRepository.RuleRow) {
        viewModelScope.launch {
            repository.delete(row.rule.id)
            _messages.tryEmit(SnackMessage("规则已删除"))
        }
    }

    /** 按现有规则重新整理未锁定的链接。 */
    fun recategorize() {
        viewModelScope.launch {
            val changed = repository.recategorize()
            _messages.tryEmit(SnackMessage("已按规则重新整理，变更 $changed 条"))
        }
    }

    fun newRule(categoryId: Long) = CategoryRuleEntity(categoryId = categoryId)
}
