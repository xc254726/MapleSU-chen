// SPDX-License-Identifier: GPL-3.0-or-later
package com.maplesu.core.ui.component.miuix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maplesu.core.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/**
 * 启动公告编辑器 · Miuix 皮肤（与 [NoticeEditorDialogMaterial] 成对，行为完全一致）。
 */
@Composable
fun NoticeEditorDialogMiuix(
    show: Boolean,
    initialText: String,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    var text by rememberSaveable(initialText) { mutableStateOf(initialText) }
    OverlayDialog(
        show = show,
        title = stringResource(R.string.notice_editor_title),
        summary = stringResource(R.string.notice_editor_desc),
        onDismissRequest = onDismiss,
        content = {
            Column {
                TextField(
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .height(160.dp),
                    value = text,
                    maxLines = 8,
                    onValueChange = { text = it },
                )
                Row(horizontalArrangement = Arrangement.End) {
                    TextButton(
                        text = stringResource(R.string.notice_editor_reset),
                        onClick = onReset,
                    )
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(20.dp))
                    TextButton(
                        text = stringResource(R.string.notice_editor_save),
                        onClick = { onSave(text.trim()); onDismiss() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}
