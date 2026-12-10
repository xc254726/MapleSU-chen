package com.maplesu.core.ui.component.rebootlistpopup

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.maplesu.core.R
import com.maplesu.core.data.repository.isSoftRebootSettingOn

@Composable
fun RebootDropdownItems(preferSoftReboot: Boolean = false, onItemClick: (String) -> Unit) {
    val options = getRebootListOption(preferSoftReboot)
    options.forEachIndexed { index, option ->
        SelectableDropdownMenuItem(
            selected = false,
            onClick = { onItemClick(option.reason) },
            text = { Text("  " + stringResource(option.labelRes)) },
            shapes = MenuDefaults.itemShape(index = index, count = options.size),
        )
    }
}

@Composable
fun RebootListPopupMaterial(lateLoad: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }

    val onReboot = rememberRebootAction(lateLoad)
    // 跟随设置里的「使用软重启代替重启」：开了就把菜单第一项换成软重启。
    // 只读设置本身，不叠加 late-load 强制值 —— 否则关掉开关菜单也回不到原样。
    val preferSoftReboot = remember { runCatching { isSoftRebootSettingOn() }.getOrDefault(false) }

    IconButton(onClick = { expanded = true }) {
        Icon(
            imageVector = Icons.Filled.PowerSettingsNew,
            contentDescription = stringResource(id = R.string.reboot)
        )
    }

    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
            RebootDropdownItems(preferSoftReboot = preferSoftReboot) { reason ->
                expanded = false
                onReboot(reason)
            }
        }
    }
}
