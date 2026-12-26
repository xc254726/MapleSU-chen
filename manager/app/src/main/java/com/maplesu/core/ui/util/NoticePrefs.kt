// SPDX-License-Identifier: GPL-3.0-or-later
package com.maplesu.core.ui.util

import android.content.Context
import androidx.core.content.edit

/**
 * 启动公告的本地自定义文本。
 *
 * 三态语义（与远端公告的优先级）：
 * - [read] 返回 `null`：从未设置过 → 沿用远端公告（T3 下发）；
 * - [read] 返回 `""`：用户明确清空 → 启动时**完全不弹**；
 * - [read] 返回非空文本：显示用户自己的公告，远端公告不覆盖。
 *
 * 用独立的 prefs 文件，避免和主题/设置那份大 prefs 的导入导出互相干扰。
 */
object NoticePrefs {

    private const val PREFS = "chen_notice"
    private const val KEY_TEXT = "custom_notice"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 未设置返回 null（区别于"设为空"）。 */
    fun read(context: Context): String? {
        val sp = prefs(context)
        return if (sp.contains(KEY_TEXT)) sp.getString(KEY_TEXT, "") ?: "" else null
    }

    /** 写入自定义公告；空串表示"启动不弹"。 */
    fun write(context: Context, text: String) {
        prefs(context).edit { putString(KEY_TEXT, text) }
    }

    /** 清除自定义，回到"沿用远端公告"。 */
    fun clear(context: Context) {
        prefs(context).edit { remove(KEY_TEXT) }
    }
}
