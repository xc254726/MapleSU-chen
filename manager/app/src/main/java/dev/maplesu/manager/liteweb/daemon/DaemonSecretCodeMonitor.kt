package dev.maplesu.manager.liteweb.daemon

import androidx.annotation.RequiresApi
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.telecom.TelecomManager
import dev.maplesu.manager.ManagerPackage

/**
 * 拨号密令判定的纯逻辑（主机可测，不碰 Android 类）。
 *
 * 语义与 App 侧 `StealthCodeStore.acceptedCodes` 保持一致：
 * 只收数字、最多 12 位、**取并集**，全部来源都没配时才退回默认值
 * （不把默认值当万能钥匙塞进集合，理由同 StealthCodeStore 的注释）。
 */
internal object SecretCodePolicy {
    const val DEFAULT_CODE = "70707"
    private const val MAX_LENGTH = 12

    fun sanitize(raw: String?): String? =
        raw?.trim()?.filter { it.isDigit() }?.take(MAX_LENGTH)?.takeIf { it.isNotBlank() }

    fun accepted(vararg raw: String?): Set<String> {
        val codes = LinkedHashSet<String>()
        for (value in raw) sanitize(value)?.let(codes::add)
        return if (codes.isEmpty()) setOf(DEFAULT_CODE) else codes
    }

    fun matches(dialed: String?, accepted: Set<String>): Boolean =
        sanitize(dialed)?.let { it in accepted } == true
}

/**
 * 真卸载后的拨号密令监听：root 进程（app_process）用系统 Context 动态注册
 * `SECRET_CODE` 接收器，管理器已卸载时由它接手「拨号 → 恢复」。
 *
 * 与 App 侧 `StealthReceiver` 的分工（**拨号只做恢复，隐藏走设置页**）：
 * - 隐藏：设置页「隐身」行触发（NormalHiddenEnv → activate → daemon 执行 `pm uninstall -k`）；
 * - 恢复：拨号密令。
 *   · 管理器还在（隐身开着）→ App 的接收器关掉隐身（原有路径）；
 *   · 管理器已卸载 → 本监听负责恢复。且只有 `hidden=1` 时才动手，
 *     避免把用户自己手动卸载的管理器又装回去。
 *
 * 为什么不做成第二个 APK：拨号码广播只能被"已安装的组件"收到，
 * 所以真卸载后必须有人替它接着听；root 守护进程本来就要常驻
 * （service.d 在 hidden=1 时拉起），让它顺手注册一个接收器最省事。
 *
 * ⚠️ 依赖非公开 API `ActivityThread.getSystemContext()`，
 * 不同 ROM 的兼容性**待真机验证**；注册失败只记一条日志、不改变既有行为
 * （浏览器 WebUI 恢复照旧可用）。
 *
 * 隐私与安全（与 StealthReceiver 同一套判据）：
 * - 密令内容一个字都不进日志，只记数量与状态；
 * - 连错 [MAX_FAILS] 次临时锁 [BLOCK_MILLIS]（纯内存，进程重启即清）；
 * - 只认拨号盘那一路的发送方（uid 1000/1001/自己、默认拨号器或系统应用），
 *   adb / 其它 App 伪造的广播一律忽略。
 */
class DaemonSecretCodeMonitor(
    private val codePaths: List<String> = listOf(
        "/data/adb/ksu/stealth_code",
        "/data/adb/sevenk/stealth_code",
    ),
    private val hiddenState: dev.maplesu.manager.liteweb.LiteHiddenPort,
    private val managerPackage: String = ManagerPackage.CURRENT,
    private val shell: DaemonShell = DaemonRuntimeShell,
    private val onRestore: () -> Boolean,
    private val logger: (String) -> Unit = { System.err.println(it) },
) {
    private val lock = Any()
    private var fails = 0
    private var blockedUntil = 0L

    /** 注册成功返回 true；失败只记日志并返回 false（调用方继续按原有路径服务）。 */
    fun start(): Boolean {
        val ok = runCatching {
            val context = systemContext() ?: return@runCatching false
            val thread = HandlerThread("maplesu-secret-code").apply { start() }
            val filter = IntentFilter(ACTION_SECRET_CODE).apply { addDataScheme(SCHEME) }
            context.registerReceiver(CodeReceiver(), filter, null, Handler(thread.looper))
            true
        }.getOrDefault(false)
        logger(if (ok) "MAPLESU_SECRET_CODE_MONITOR_READY" else "MAPLESU_SECRET_CODE_MONITOR_UNAVAILABLE")
        return ok
    }

    private inner class CodeReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_SECRET_CODE) return
            if (!senderTrusted(context, this)) return
            val dialed = intent.data?.host ?: return
            if (System.currentTimeMillis() < blockedUntil) return
            val pending = goAsync()
            Thread {
                try {
                    handle(dialed)
                } catch (t: Throwable) {
                    logger("MAPLESU_SECRET_CODE_FAILED:${t.javaClass.simpleName}")
                } finally {
                    runCatching { pending.finish() }
                }
            }.start()
        }
    }

    private fun handle(dialed: String) {
        val accepted = SecretCodePolicy.accepted(*codePaths.map { readFile(it) }.toTypedArray())
        if (!SecretCodePolicy.matches(dialed, accepted)) {
            synchronized(lock) {
                fails++
                if (fails >= MAX_FAILS) {
                    blockedUntil = System.currentTimeMillis() + BLOCK_MILLIS
                    fails = 0
                }
            }
            logger("MAPLESU_SECRET_CODE_MISMATCH")
            return
        }
        synchronized(lock) { fails = 0 }
        // 分工：管理器还在时由 App 侧接收器处理（关隐身/拉起界面），这里只管恢复。
        if (managerInstalled()) {
            logger("MAPLESU_SECRET_CODE_SKIPPED manager_present")
            return
        }
        if (hiddenState.currentHidden() != true) {
            logger("MAPLESU_SECRET_CODE_SKIPPED not_hidden")
            return
        }
        logger("MAPLESU_SECRET_CODE_RESTORE_BEGIN")
        val ok = runCatching { onRestore() }.getOrDefault(false)
        logger("MAPLESU_SECRET_CODE_RESTORE_" + if (ok) "OK" else "FAILED")
    }

    private fun readFile(path: String): String? = runCatching {
        val result = shell.run("cat '$path' 2>/dev/null")
        if (result.code == 0) result.output else null
    }.getOrNull()

    private fun managerInstalled(): Boolean = runCatching {
        val result = shell.run("pm list packages --user 0 '$managerPackage'")
        result.code == 0 && result.output.lineSequence().any { it.trim() == "package:$managerPackage" }
    }.getOrDefault(false)

    /**
     * 只认「拨号盘那一路」。判据与 StealthReceiver.senderTrusted 一致：
     * uid 1000/1001/自己放行；其余要有包身份且是默认拨号器或系统应用；
     * 查不出包身份（adb、uid 2000）拒绝。API < 34 拿不到发送方 → 放行
     * （fail-open：识别不出拨号器就拒 = 用户退不出隐身 = 锁死）。
     */
    private fun senderTrusted(context: Context, receiver: BroadcastReceiver): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val uid = runCatching { sentFromUidCompat(receiver) }.getOrDefault(-1)
        if (uid < 0) return true
        if (uid == Process.SYSTEM_UID || uid == Process.PHONE_UID || uid == Process.myUid()) return true
        val pkgs = LinkedHashSet<String>()
        runCatching { sentFromPackageCompat(receiver) }.getOrNull()
            ?.takeIf { it.isNotBlank() }?.let { pkgs.add(it) }
        runCatching { context.packageManager.getPackagesForUid(uid) }
            .getOrNull()?.forEach { pkgs.add(it) }
        if (pkgs.isEmpty()) return false
        val dialer = runCatching {
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        }.getOrNull()
        if (dialer != null && pkgs.contains(dialer)) return true
        return pkgs.any { pkg ->
            runCatching {
                val ai = context.packageManager.getApplicationInfo(pkg, 0)
                (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            }.getOrDefault(false)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun sentFromUidCompat(receiver: BroadcastReceiver): Int = receiver.sentFromUid

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun sentFromPackageCompat(receiver: BroadcastReceiver): String? = receiver.sentFromPackage

    /**
     * `app_process` 进程里拿一个可用 Context：反射 `ActivityThread.getSystemContext()`。
     * 非公开 API，失败返回 null（调用方保持现状）。
     */
    private fun systemContext(): Context? = runCatching {
        val threadClass = Class.forName("android.app.ActivityThread")
        val thread = threadClass.getMethod("currentActivityThread").invoke(null) ?: return@runCatching null
        threadClass.getMethod("getSystemContext").invoke(thread) as? Context
    }.getOrNull()

    private companion object {
        const val ACTION_SECRET_CODE = "android.provider.Telephony.SECRET_CODE"
        const val SCHEME = "android_secret_code"
        const val MAX_FAILS = 5
        const val BLOCK_MILLIS = 30_000L
    }
}
