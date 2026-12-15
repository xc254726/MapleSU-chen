package dev.maplesu.manager

/**
 * 管理器自身包名的**唯一来源**。
 *
 * 改品牌时只改这里：运行时身份判定（谁能卸载自己、谁算「管理器」、谁受保护、
 * 恢复后回装哪个包、谁不能当寄生宿主）全部引用本对象。
 *
 * 反面教材：`.github` 之外的改名如果只改 `applicationId` 而漏掉这里的判定，
 * 会出现「清单写 com.chen、判定比 dev.maplesu.manager」的自锁 —— 恢复包校验
 * 永远不过，Web 管理器就报 `NORMAL_INDEPENDENT_RECOVERY_UNVERIFIED`。
 */
object ManagerPackage {
    /**
     * 当前 applicationId，必须与 `manager/build.gradle.kts` 的 applicationId 一致。
     * 方案 C：改回 `me.weishu.kernelsu`，与设备上能工作的官方 ko 认主包名对齐。
     */
    const val CURRENT = "me.weishu.kernelsu"

    /** 上一版品牌包名：只用于识别残留、排除自我，永不作为卸载或回装目标。 */
    const val LEGACY = "com.chen"

    /** 更早的历史包名：同上。 */
    const val LEGACY_OLDEST = "dev.maplesu.manager"

    /** 自身包集合：永不当作寄生宿主、永不撤销授权、永不改写其 su 记录。 */
    val SELF: Set<String> = setOf(CURRENT, LEGACY, LEGACY_OLDEST)
}
