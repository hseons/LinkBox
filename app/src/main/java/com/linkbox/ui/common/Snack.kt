package com.linkbox.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.linkbox.data.local.entity.LinkEntity

/**
 * 删除必须有撤销。撤销窗口按 PRD 建议为 5 秒左右（Long 时长）。
 */
suspend fun SnackbarHostState.showLinkMessage(
    message: SnackMessage,
    onUndoMany: (List<LinkEntity>) -> Unit = {},
    onUndo: (LinkEntity) -> Unit = {}
) {
    val result = showSnackbar(
        message = message.text,
        actionLabel = if (message.hasUndo) "撤销" else null,
        duration = if (message.hasUndo) SnackbarDuration.Long else SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed) {
        message.undoLink?.let(onUndo)
        if (message.undoLinks.isNotEmpty()) onUndoMany(message.undoLinks)
    }
}
