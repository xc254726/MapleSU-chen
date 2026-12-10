package com.maplesu.core.ui.util

import android.content.Context
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast
import com.maplesu.core.R
import kotlin.concurrent.thread

/**
 * 快捷设置磁贴「软重启」：下拉通知栏一点即重启用户空间。
 *
 * 系统电源菜单里的「重启」是 SystemUI 直接调 PowerManagerService，任何 App / 模块
 * 都拦不住（要走改框架或重编 ROM），所以把等价动作放到磁贴上 —— 一步可达，
 * 而且磁贴本身能在系统的快捷设置编辑器里随时添加/删除，开关自然就自由了。
 *
 * 走的是和重启菜单里「软重启」同一个 [requestSystemReboot]，不是另开一条路径。
 */
class SoftRebootTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        render()
    }

    private fun render() {
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.label = getString(R.string.qs_soft_reboot)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_soft_reboot)
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val context: Context = applicationContext
        render()
        // 根命令是阻塞的，别占着系统回调线程；软重启会让本进程一起死掉，所以不设进度态。
        thread(name = "qs-soft-reboot") {
            val accepted = runCatching { requestSystemReboot(context, "soft_reboot") }
                .getOrDefault(false)
            if (!accepted) {
                Log.w("MapleSUReboot", "QS tile soft reboot rejected")
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, R.string.reboot_request_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
