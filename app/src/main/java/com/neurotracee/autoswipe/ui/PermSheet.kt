package com.neurotracee.autoswipe.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neurotracee.autoswipe.LogBook
import com.neurotracee.autoswipe.PermBridge
import rikka.shizuku.Shizuku

/**
 * 「开启无障碍」三种方式的选择页：手动 / Shizuku / ADB。
 *
 * 为什么要有这一页：无障碍开关在系统设置里埋得很深（设置 → 无障碍 → 已下载的服务 → 本应用），
 * 老人和第一次用的人经常找不到；而 Shizuku、ADB 两种能直接把它打开，省掉这一趟。
 * 三条路写进去的是同一份系统设置，谁先成就算谁，剩下的只当备用。
 */
@Composable
fun PermSheet(
    accessibilityOn: Boolean,
    onClose: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onAskRefresh: () -> Unit,
    onToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(if (accessibilityOn) "shizuku" else "manual") }
    // 每次需要重新探测 Shizuku 状态就 +1，靠它触发 recomposition 重算
    var probe by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var noteBad by remember { mutableStateOf(false) }

    val main = remember { Handler(Looper.getMainLooper()) }

    fun copy(text: String) {
        runCatching {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("autoswipe", text))
            onToast(tr("命令已复制，粘到电脑终端里执行", "Copied — paste it into your computer terminal"))
            LogBook.ev("权限", "复制 ADB 命令", "入口=开启无障碍面板", LogBook.Outcome.OK, "已写入剪贴板")
        }
    }

    // 授权结果回来：成功后自动接着写设置，不用再点一次
    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { req, grant ->
            if (req == PermBridge.SHIZUKU_REQUEST) {
                probe++
                if (grant == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    note = tr("授权成功，点一下「用 Shizuku 开启」即可", "Granted — tap “Enable via Shizuku”")
                    noteBad = false
                } else {
                    note = tr("你拒绝了 Shizuku 授权，可以改用手动或 ADB", "Shizuku permission denied — use manual or ADB instead")
                    noteBad = true
                }
            }
        }
        runCatching { Shizuku.addRequestPermissionResultListener(listener) }
        onDispose { runCatching { Shizuku.removeRequestPermissionResultListener(listener) } }
    }

    fun runShizuku() {
        if (busy) return
        if (!PermBridge.shizukuInstalled(ctx)) {
            note = tr("这台机器上没装 Shizuku", "Shizuku is not installed on this device")
            noteBad = true
            return
        }
        if (!PermBridge.shizukuAlive()) {
            note = tr("Shizuku 服务没在运行：先打开 Shizuku，按它的提示启动服务（无线调试或 root），再回来点这里",
                "Shizuku isn't running — open Shizuku and start its service (wireless debugging or root), then come back")
            noteBad = true
            return
        }
        if (!PermBridge.shizukuGranted()) {
            val ok = PermBridge.requestShizuku()
            note = if (ok) tr("已弹出授权请求，点「允许」就会自动继续", "Permission prompt shown — tap Allow and it continues by itself")
            else tr("请求授权失败，请到 Shizuku 里手动给本应用授权", "Couldn't request permission — grant it inside Shizuku manually")
            noteBad = !ok
            LogBook.ev("权限", "请求 Shizuku 授权", "", LogBook.Outcome.INCOMPLETE,
                if (ok) "已弹出授权弹窗" else "请求失败")
            return
        }
        busy = true
        note = tr("正在写入系统设置…", "Writing system settings…")
        noteBad = false
        val script = PermBridge.enableScript(ctx)
        Thread {
            val (ok, detail) = PermBridge.runAsShell(script)
            main.post {
                busy = false
                noteBad = !ok
                note = if (ok) tr("已通过 Shizuku 开启，正在刷新状态…", "Enabled via Shizuku — refreshing…")
                else tr("没成功：" + detail, "Failed: " + detail)
                LogBook.ev("权限", "Shizuku 开启无障碍", "通道=Shizuku",
                    if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
                    if (ok) "系统设置写入成功" else "写入失败", detail)
                probe++
                if (ok) onAskRefresh()
            }
        }.start()
    }

    SheetDialog(onDismiss = onClose) {
        SheetHeader(
            eyebrow = tr("开启无障碍", "Enable accessibility"),
            title = tr("三种方式，挑一种", "Three ways, pick one"),
            subtitle = tr(
                "系统那一路最稳；手机装了 Shizuku 或者手边有电脑，可以一步开完，不用在设置里翻。",
                "The system route always works; with Shizuku or a computer you can skip the settings maze."
            ),
            actionLabel = tr("关闭", "Close"),
            onAction = onClose
        )

        CardGap(14)
        if (accessibilityOn) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuccessGreen.copy(alpha = 0.10f))
                    .border(1.dp, SuccessGreen.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    tr("当前已开启，直接用就行", "Already enabled — you're good to go"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SuccessGreen
                )
            }
            CardGap(14)
        }

        ModeSeg3(mode) { mode = it }

        CardGap(16)
        when (mode) {
            "manual" -> {
                CardEyebrow(tr("手动开启", "Manual"))
                CardGap(8)
                CardHint(
                    tr(
                        "点下面的按钮会跳到系统的无障碍页：找到「已下载的服务」里的「自动滑屏器」，把开关打开，再返回本应用即可。",
                        "The button opens Accessibility: find AutoSwipe under “Downloaded services”, turn it on, then come back."
                    )
                )
                CardGap(16)
                PillButton(
                    text = tr("去系统设置开启", "Open system settings"),
                    onClick = {
                        LogBook.ev("权限", "手动开启无障碍", "通道=系统设置", LogBook.Outcome.INCOMPLETE, "已跳转")
                        onOpenSystemSettings()
                    }
                )
            }
            "shizuku" -> {
                val installed = remember(probe) { PermBridge.shizukuInstalled(ctx) }
                val alive = remember(probe) { PermBridge.shizukuAlive() }
                val granted = remember(probe) { PermBridge.shizukuGranted() }
                val stateText = when {
                    !installed -> tr("未检测到 Shizuku", "Shizuku not found")
                    !alive -> tr("已装 Shizuku，服务未运行", "Installed, service not running")
                    !granted -> tr("已连上，未授权本应用", "Connected, permission not granted")
                    else -> tr("已就绪", "Ready")
                }
                val stateColor = if (installed && alive && granted) SuccessGreen else WarnRed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardEyebrow(tr("通过 Shizuku", "Via Shizuku"))
                    Spacer(Modifier.weight(1f))
                    TagPill(stateText, stateColor)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("重新检测", "Re-check"),
                        fontSize = 11.sp,
                        color = BrandBlue,
                        modifier = Modifier
                            .clip(PillShape)
                            .clickable { probe++; note = null }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                CardGap(8)
                CardHint(
                    tr(
                        "Shizuku 让普通应用借用 shell 身份。装了并给过授权，点一下就开，不用插线。",
                        "Shizuku lends apps the shell identity. Installed and granted, one tap does it — no cable."
                    )
                )
                CardGap(16)
                PillButton(
                    text = when {
                        busy -> tr("正在处理…", "Working…")
                        !alive -> tr("启动 Shizuku 后再来", "Start Shizuku first")
                        !granted -> tr("授权并开启", "Grant and enable")
                        else -> tr("用 Shizuku 开启", "Enable via Shizuku")
                    },
                    enabled = !busy,
                    onClick = { runShizuku() }
                )
                if (!installed) {
                    CardGap(8)
                    CardHint(
                        tr("没装的话可以先去装一个 Shizuku（应用商店或 GitHub 都能找到），或者直接用另外两种方式。",
                            "If it isn't installed, get Shizuku from an app store or GitHub — or just use another route.")
                    )
                }
            }
            else -> {
                val simple = remember { PermBridge.adbSimple(ctx) }
                val append = remember { PermBridge.adbAppend(ctx) }
                CardEyebrow(tr("用电脑 ADB 开启", "Via ADB from a computer"))
                CardGap(8)
                CardHint(
                    tr(
                        "USB 连上电脑，打开手机的「USB 调试」，在电脑终端里执行下面两行。执行完回到本应用，状态会自动刷新。",
                        "Connect USB, enable USB debugging, run these two lines in a terminal. Come back and it refreshes by itself."
                    )
                )
                CardGap(12)
                SoftCard(padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                    Text(
                        simple,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                CardGap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(tr("复制这两行", "Copy these two lines"), onClick = { copy(simple) })
                    GhostButton(
                        tr("复制追加版", "Copy append version"),
                        onClick = { copy(append) },
                        modifier = Modifier.weight(1f)
                    )
                }
                CardGap(10)
                CardHint(
                    tr(
                        "上面两行会只留本应用一个无障碍服务；如果你还开着别的（比如自动点击器），用「复制追加版」，它会把你原有的服务保留在冒号前面。",
                        "The two lines leave only this app enabled; if you use other accessibility services, copy the append version instead — it keeps the existing ones."
                    )
                )
                CardGap(12)
                GhostButton(
                    tr("我已经执行了，重新检测", "I've run it — re-check"),
                    onClick = {
                        onAskRefresh()
                        note = tr("已重新读取系统设置", "Re-read system settings")
                        noteBad = false
                        LogBook.ev("权限", "ADB 后重新检测", "通道=ADB", LogBook.Outcome.INCOMPLETE, "已请求刷新")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        note?.let { msg ->
            CardGap(14)
            Text(
                msg,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                color = if (noteBad) WarnRed else SuccessGreen
            )
        }

        CardGap(18)
        CardHint(
            tr(
                "无障碍只用来画一条向上的滑动路径：不读屏幕内容、不点别人的按钮。三条路写的都是同一个系统开关，随时可以在设置里关掉。",
                "Accessibility is only used to draw an upward swipe path — it doesn't read the screen or tap other apps. All three routes flip the same system switch."
            )
        )
    }
}

/** 三选一的分段控件，样式沿用弹窗里的胶囊按钮 */
@Composable
private fun ModeSeg3(sel: String, onSel: (String) -> Unit) {
    val items = listOf(
        "manual" to tr("手动", "Manual"),
        "shizuku" to tr("Shizuku", "Shizuku"),
        "adb" to tr("ADB", "ADB")
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (key, label) ->
            val on = sel == key
            Box(
                Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) BrandBlue.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .border(1.dp, if (on) BrandBlue.copy(alpha = 0.55f) else cardStroke(), RoundedCornerShape(12.dp))
                    .clickable { onSel(key) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.5.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (on) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
