package com.maplesu.core.ui.screen.stealth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maplesu.core.ui.navigation3.LocalNavigator
import com.maplesu.core.ui.security.Stealth
import com.maplesu.core.ui.security.StealthCodeStore
import dev.maplesu.manager.litehidden.NormalHiddenEnv
import dev.maplesu.manager.runtime.RootExec
import dev.maplesu.manager.workmode.ModeRuntime
import dev.maplesu.manager.workmode.WorkMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StealthScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var dialCode by remember { mutableStateOf("70707") }
    var stealthState by remember { mutableStateOf(-1) } // 1=on 0=off -1=unknown
    var busy by remember { mutableStateOf(false) }

    var showCodeEditor by remember { mutableStateOf(false) }
    var confirmHide by remember { mutableStateOf(false) }
    /** 明确失败原因弹窗——避免「点了没反应」。 */
    var errorDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    // 读取密令与内核隐身状态
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            dialCode = StealthCodeStore.effectiveCode(context)
            stealthState = Stealth.kernelState()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("隐身", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { navigator.pop() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // ── Hero 卡：暗色底 + 密令格式 ──
            item {
                HeroCard(
                    dialCode = dialCode,
                    stealthActive = stealthState == 1,
                    busy = busy,
                )
            }

            // ── 拨号密令 ──
            item { SectionTitle("拨号密令") }

            item {
                RowCard(onClick = { showCodeEditor = true }) {
                    IconBadge(Icons.Outlined.Key)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自定义拨号数字", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "当前：$dialCode（3-12 位数字）",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ChevronRight()
                }
            }

            item {
                RowCard {
                    IconBadge(Icons.Outlined.Phone)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("拨号格式", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "*#*#$dialCode#*#*",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // ── 隐身开关 ──
            item { SectionTitle("隐身") }

            item {
                RowCard(
                    onClick = {
                        if (busy) return@RowCard
                        if (stealthState == 1) {
                            // 已隐身时不提供关闭入口（拨号恢复），避免误点
                            scope.launch { snackbar.showSnackbar("已隐身：请拨号 *#*#$dialCode#*#* 恢复") }
                            return@RowCard
                        }
                        busy = true
                        scope.launch {
                            // 先做能力检查，不支持立刻说清楚，不进确认框
                            val gate = withContext(Dispatchers.IO) { stealthGateReason(context) }
                            busy = false
                            if (gate != null) {
                                errorDialog = "无法开启隐身" to gate
                            } else {
                                confirmHide = true
                            }
                        }
                    },
                ) {
                    IconBadge(Icons.Outlined.VisibilityOff, tint = if (stealthState == 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (stealthState == 1) "关闭隐身" else "开启隐身",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (stealthState == 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (stealthState == 1) "当前已隐身，拨号可恢复" else "开启后面具将被卸载，拨号可恢复",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        ChevronRight()
                    }
                }
            }

            // ── 说明 ──
            item {
                EmptyCard(
                    "怎么恢复",
                    "开启隐身后面具会被卸载。要恢复时，打开拨号盘输入 *#*#$dialCode#*#* ，" +
                        "面具会自动重新安装并出现在桌面。",
                )
            }
        }
    }

    // ── 密令编辑弹窗 ──
    if (showCodeEditor) {
        CodeEditDialog(
            initial = dialCode,
            onDismiss = { showCodeEditor = false },
            onConfirm = { code ->
                showCodeEditor = false
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            com.maplesu.core.data.repository.SettingsRepositoryImpl().stealthCode = code
                            StealthCodeStore.write(code)
                        }.isSuccess
                    }
                    if (ok) {
                        dialCode = code
                        snackbar.showSnackbar("密令已保存：$code")
                    } else {
                        snackbar.showSnackbar("保存失败，请重试")
                    }
                }
            },
        )
    }

    // ── 开启隐身确认弹窗 ──
    if (confirmHide) {
        AlertDialog(
            onDismissRequest = { confirmHide = false },
            title = { Text("开启隐身") },
            text = {
                Text(
                    "开启后管理器将被卸载，桌面上的面具图标消失。\n\n" +
                        "要恢复时，在拨号盘输入 *#*#$dialCode#*#* 即可。\n\n" +
                        "确定开启？",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmHide = false
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val controller = NormalHiddenEnv.create(context)
                                    ?: return@runCatching "NORMAL_NOT_SUPPORTED"
                                val prepared = controller.prepare()
                                if (!prepared.ok) return@runCatching prepared.code
                                val activated = controller.activate()
                                if (activated.ok) "SUCCESS"
                                else {
                                    // 激活回执可能随卸载丢失：包真没了就算成功
                                    val stillInstalled = runCatching {
                                        context.packageManager.getPackageInfo(context.packageName, 0)
                                        true
                                    }.getOrDefault(false)
                                    if (stillInstalled) activated.code else "SUCCESS"
                                }
                            }.getOrDefault("ERROR")
                        }
                        busy = false
                        when (result) {
                            "SUCCESS" -> {
                                snackbar.showSnackbar("已隐藏：管理器已卸载，拨号可恢复")
                                delay(800)
                                navigator.pop()
                            }
                            else -> errorDialog = "隐藏失败" to stealthErrorText(result)
                        }
                    }
                }) {
                    Text("开启", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmHide = false }) { Text("取消") }
            },
        )
    }

    // ── 失败原因弹窗（替代一闪而过的 snackbar，避免「没反应」） ──
    errorDialog?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorDialog = null }) { Text("知道了") }
            },
        )
    }
}

/** 开启前的能力检查：返回 null 表示可继续；否则返回不能开的中文原因。 */
private suspend fun stealthGateReason(context: android.content.Context): String? = withContext(Dispatchers.IO) {
    val mode = runCatching { ModeRuntime.awaitPageMode(1_500L) }.getOrNull() ?: ModeRuntime.active
    if (mode != WorkMode.KSU) {
        return@withContext "当前不是 Normal/KSU 工作模式（或模式尚未就绪），无法卸载面具。\n\n" +
            "包名 com.chen 不会被内核认主，没有 root，隐身链路跑不通。"
    }
    val cap = runCatching { RootExec.capability(context) }.getOrNull()
    if (cap == null || !cap.available) {
        return@withContext "没有可用的 root 通道，无法执行卸载。\n\n" +
            "需要内核认主的管理器（root）才能开启隐身。"
    }
    null
}

/** 把内部错误码翻成用户能看懂的句子。 */
private fun stealthErrorText(code: String): String = when (code) {
    "NORMAL_NOT_SUPPORTED",
    "NORMAL_MODE_CHANGED" -> "当前模式不支持隐身（需要 Normal/KSU）。"
    "NORMAL_RECOVERY_UNAVAILABLE" -> "恢复组件不可用：需要 root（内核认主）才能卸载面具。"
    "NORMAL_PARASITE_RESTORE_REQUIRED" -> "检测到寄生残留，请先完成恢复再开启隐身。"
    "NORMAL_SESSION_UNREADABLE" -> "无法写入会话凭据（root 文件系统不可写）。"
    "NORMAL_DAEMON_STOP_FAILED" -> "停止后台守护进程失败。"
    "NORMAL_RECOVERY_PREPARE_FAILED",
    "NORMAL_BOOT_RECOVERY_UNVERIFIED" -> "准备恢复包失败（多为 root 不足或磁盘不可写）。"
    "NORMAL_INDEPENDENT_RECOVERY_UNVERIFIED" -> "恢复通道自检未通过，已中止，避免卸载后无法找回。"
    "NORMAL_HIDDEN_BUSY" -> "上一次操作还在进行，请稍候。"
    "NORMAL_PREPARE_FAILED", "NORMAL_ACTIVATE_FAILED", "NORMAL_RECOVERY_NOT_PREPARED" -> "执行隐藏失败。"
    "ERROR" -> "执行时发生异常。"
    else -> "隐藏失败：$code"
}

// ─────────────────────── 组件 ───────────────────────

@Composable
private fun HeroCard(dialCode: String, stealthActive: Boolean, busy: Boolean) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = CatInk),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = if (stealthActive) CatLive else CatDim,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(if (stealthActive) Color(0xFFFF6B6B).copy(alpha = 0.18f) else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (stealthActive) Color(0xFFFF6B6B) else CatIdle),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (stealthActive) "隐身已开启" else "未隐身",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (stealthActive) "拨号 $dialCode 可恢复" else "拨号 $dialCode 可隐藏",
                        fontSize = 11.sp,
                        color = CatDim,
                        lineHeight = 15.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        "*#*#$dialCode#*#*",
                        fontSize = 11.sp,
                        color = CatLive,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.weight(1f))
                AccentBars()
            }
        }
    }
}

private val CatInk = Color(0xFF0A0B0E)
private val CatDim = Color(0xFF9AA0AC)
private val CatLive = Color(0xFF8FB8FF)
private val CatIdle = Color(0xFF5A6070)

@Composable
private fun AccentBars() {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.width(2.dp).height(6.dp).clip(RoundedCornerShape(1.dp)).background(CatDim.copy(alpha = 0.35f)))
        Box(Modifier.width(2.dp).height(10.dp).clip(RoundedCornerShape(1.dp)).background(CatLive.copy(alpha = 0.85f)))
        Box(Modifier.width(2.dp).height(7.dp).clip(RoundedCornerShape(1.dp)).background(CatDim.copy(alpha = 0.5f)))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 16.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0f),
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun RowCard(
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun IconBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = tint)
    }
}

@Composable
private fun ChevronRight() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    )
}

@Composable
private fun EmptyCard(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(body, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

// ─────────────────────── 密令编辑弹窗 ───────────────────────

@Composable
private fun CodeEditDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var code by remember { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    val valid = code.length in 3..12 && code.all { it.isDigit() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义拨号数字") },
        text = {
            Column {
                Text(
                    "设置你自己的拨号数字（3-12 位）。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = code,
                    onValueChange = { input -> code = input.filter { it.isDigit() }.take(12) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        letterSpacing = 4.sp,
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(vertical = 14.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (valid) "拨号格式：*#*#$code#*#*" else "请输入 3-12 位数字",
                    fontSize = 11.sp,
                    color = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(code) },
                enabled = valid,
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
