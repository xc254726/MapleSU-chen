package com.maplesu.core.ui.screen.home

/**
 * chen 二改开关：首页「切换工作模式」入口是否启用。
 *
 * 用户要求（2026-12-14）：设置页与首页都不要再出现工作模式入口（Ultra 一并不要）。
 * 判据、状态机、选择框与导航落点全部保留，只让两套皮肤的入口组件提前返回；
 * 改回 `true` 即恢复上游原行为。
 *
 * 注意：`HomeWorkModeSwitchEntryContractTest` 用源码字符串断言入口组件必须保留
 * `if (!state.visible || current == null) return`，所以这里只**追加**前置判断，不改原判据。
 */
internal const val CHEN_HOME_WORK_MODE_ENTRY_ENABLED: Boolean = false
