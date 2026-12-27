package com.maplesu.core.ui.util

import android.content.Context
import android.util.Log
import com.topjohnwu.superuser.Shell
import java.util.concurrent.atomic.AtomicBoolean

/**
 * chen 二改（2026-12-27）：「监听 / 自动输入」功能已从管理器中**整体移除**。
 *
 * 老版本（BUNDLED_VERSION ≤ 33）会把常驻脚本装到设备上：
 *   * `/data/adb/auto_input/`：keeper / supervisor / daemon 三层常驻进程（监听前台应用）
 *   * `/data/adb/service.d/chen-auto-input.sh` + `/data/adb/late-load.d/chen-auto-input.sh`：开机自启
 *
 * 只从 APK 里删页面是不够的 —— 已装老版本的用户设备上这些进程**还会继续跑**。
 * 这里负责把残留一次性清干净：
 *   1. 杀掉 keeper / supervisor / daemon 及其喂脚本子进程；
 *   2. 删掉两处开机自启脚本；
 *   3. 删掉整个 `/data/adb/auto_input` 目录（配置一起清，功能已不存在）。
 *
 * 铁律（与 [LegacyDataMigration] 一致）：
 *   * 只在**后台 daemon 线程**跑，绝不阻塞启动、绝不影响首帧；
 *   * 全程 `runCatching`，失败只记一行日志；
 *   * 拿不到 root（`id -u` != 0）时静默跳过，**不落"已完成"标记**，
 *     下次启动拿到 root 后再试，直到清干净为止。
 */
object AutoInputResidueCleanup {

    private const val TAG = "chen-autoinput-cleanup"
    private const val PREFS = "autoinput_residue_cleanup"
    private const val KEY_DONE = "done"

    /** 每个进程只起一次线程 */
    private val started = AtomicBoolean(false)

    /**
     * 幂等清理脚本。存在性预检：设备上本来就干净时输出 ABSENT，
     * 有残留时执行清理并输出 CLEANED；两者都跟 CLEANUP_DONE（root 确认成功的标志）。
     * 注意 pgrep 模式里带 `[s]` 方括号技巧，避免 pgrep 匹配到自己这条命令行。
     */
    private const val CLEANUP_SCRIPT = """
CONF=/data/adb/auto_input
if [ "${'$'}(id -u 2>/dev/null)" != "0" ]; then
    echo NO_ROOT
    exit 0
fi
if [ ! -e "${'$'}CONF" ] && [ ! -e /data/adb/service.d/chen-auto-input.sh ] && [ ! -e /data/adb/late-load.d/chen-auto-input.sh ]; then
    echo ABSENT
    echo CLEANUP_DONE
    exit 0
fi
for p in ${'$'}(pgrep -f 'auto_input/bin/[s]upervisor\.sh' 2>/dev/null); do kill -9 ${'$'}p 2>/dev/null; done
for p in ${'$'}(pgrep -f 'auto_input/bin/[k]eeper\.sh' 2>/dev/null); do kill -9 ${'$'}p 2>/dev/null; done
for p in ${'$'}(pgrep -f 'auto_input/bin/[d]aemon\.sh' 2>/dev/null); do kill -9 ${'$'}p 2>/dev/null; done
hp=${'$'}(cat "${'$'}CONF/.script_hold_pid" 2>/dev/null)
[ -n "${'$'}hp" ] && kill -9 "${'$'}hp" 2>/dev/null
cp=${'$'}(cat "${'$'}CONF/.script_child" 2>/dev/null)
[ -n "${'$'}cp" ] && kill -9 "${'$'}cp" 2>/dev/null
rm -f /data/adb/service.d/chen-auto-input.sh
rm -f /data/adb/late-load.d/chen-auto-input.sh
rm -rf "${'$'}CONF"
echo CLEANED
echo CLEANUP_DONE
"""

    /** App 启动时调用一次（Application.onCreate，非阻塞）。 */
    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DONE, false)) return
        val t = Thread({
            val out = runCatching {
                Shell.cmd(CLEANUP_SCRIPT).exec().out.joinToString("\n")
            }.onFailure { Log.w(TAG, "清理脚本执行失败（下次启动重试）: ", it) }
                .getOrDefault("")
            // 只有 root 确认、脚本完整跑完（拿到 CLEANUP_DONE）才算清干净
            if (out.lineSequence().any { it.trim() == "CLEANUP_DONE" }) {
                prefs.edit().putBoolean(KEY_DONE, true).apply()
                val verdict = if (out.lineSequence().any { it.trim() == "CLEANED" }) "已清除残留" else "无残留"
                Log.i(TAG, "监听残留清理完成：$verdict")
            } else {
                Log.i(TAG, "暂无法清理（无 root / 未完成），下次启动重试")
            }
        }, "chen-autoinput-cleanup")
        t.isDaemon = true
        t.start()
    }
}
