package com.maplesu.core.ui.screen.settings

/**
 * chen 二改开关：设置页「启动公告」入口行。
 *
 * 用户要求（2026-12-14）：设置页不再出现「启动公告」这一行。改回 `true` 即恢复该行，
 * 弹窗与偏好读写代码本身保留，不做删改。
 */
internal const val CHEN_SETTINGS_NOTICE_ROW_ENABLED: Boolean = false

/**
 * chen 二改开关：设置页「工作模式」入口行。
 *
 * 用户要求（2026-12-14）：设置页不再出现「工作模式」行（连同 Ultra 一起不要）。
 * 模式策略（[dev.maplesu.manager.workmode.ui.SettingsModePolicy]）与入口可见性计算保持原样，
 * 只把渲染这一行关掉；改回 `true` 即恢复。
 */
internal const val CHEN_SETTINGS_WORK_MODE_ROW_ENABLED: Boolean = false

/**
 * chen 二改开关：设置页「网页管理器」入口（三卡之一）。
 *
 * 用户要求（2026-12-14）：网页管理器不要了。改回 `true` 即恢复。
 */
internal const val CHEN_SETTINGS_WEB_ADMIN_ENABLED: Boolean = false
