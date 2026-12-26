// SPDX-License-Identifier: GPL-3.0-or-later
package com.maplesu.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maplesu.core.R

/**
 * 启动公告编辑器 · Material 皮肤。
 *
 * 三态由调用方落地（见 `com.maplesu.core.ui.util.NoticePrefs`）：
 * 保存空文本 = 启动不弹；点「恢复默认」= 清掉自定义、回到远端公告。
 */
@Composable
fun NoticeEditorDialogMaterial(
    show: Boolean,
    initialText: String,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    var text by rememberSaveable(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notice_editor_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.notice_editor_desc),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.heightIn(min = 140.dp),
                    placeholder = { Text(stringResource(R.string.notice_editor_hint)) },
                    maxLines = 10,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.notice_editor_reset))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()); onDismiss() }) {
                Text(stringResource(R.string.notice_editor_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
