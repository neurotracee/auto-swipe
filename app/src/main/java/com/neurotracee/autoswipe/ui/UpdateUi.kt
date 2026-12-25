package com.neurotracee.autoswipe.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.neurotracee.autoswipe.AppVersion
import com.neurotracee.autoswipe.AppPrefs
import com.neurotracee.autoswipe.BuildConfig
import com.neurotracee.autoswipe.LogBook
import com.neurotracee.autoswipe.ReleaseDigest
import com.neurotracee.autoswipe.SignCheck
import com.neurotracee.autoswipe.StoreLink
import com.neurotracee.autoswipe.UpdateApk
import com.neurotracee.autoswipe.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** 网络慢到什么程度才值得弹一个「正在检查」——快的时候连提示都不闪 */
private const val SLOW_HINT_MS = 1_200L

/** 自动检查的总预算：超了就当成网络不通，静默放行 */
private const val AUTO_BUDGET_MS = 20_000L

/**
 * 启动时的自动检查更新。与「设置 → 检查更新」共用 [Updater]，
 * 断网 / 超时 / 已是最新都不打扰，只有真发现新版本才弹窗。
 */
@Composable
fun AutoUpdateGate() {
    var checking by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Updater.Result?>(null) }

    LaunchedEffect(Unit) {
        if (!AppPrefs.autoCheck) return@LaunchedEffect
        val job = async(Dispatchers.IO) {
            Updater.check(AppVersion.name, AppPrefs.updateSource)
        }

        var r = withTimeoutOrNull(SLOW_HINT_MS) { job.await() }
        if (r == null) {
            checking = true
            r = withTimeoutOrNull(AUTO_BUDGET_MS - SLOW_HINT_MS) { job.await() }
            checking = false
        }

        val res = r ?: return@LaunchedEffect
        if (!res.ok || !res.hasUpdate) return@LaunchedEffect
        if (skipped) return@LaunchedEffect
        result = res
    }

    if (checking && !skipped && result == null) {
        UpdateShell(
            title = tr("正在检查更新", "Checking for updates"),
            accent = BrandBlue,
            busy = true,
            onClose = { skipped = true }
        ) {
            Text(
                tr("正在向更新源读一次版本号，不传任何文件。\n网络慢的话可以直接关掉，不影响使用。",
                "Reading one version number from the update source; no files are sent.\nIf the network is slow, just close it — nothing breaks."),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    result?.let { r ->
        UpdateResultDialog(r, onClose = { result = null })
    }
}

/** 设置里手动点「检查更新」时使用：先显示进度，再按结果展示 */
@Composable
fun ManualUpdateDialog(onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<Updater.Result?>(null) }

    LaunchedEffect(Unit) {
        result = withContext(Dispatchers.IO) {
            Updater.check(AppVersion.name, AppPrefs.updateSource)
        }
        loading = false
    }

    if (loading) {
        UpdateShell(title = tr("正在检查更新", "Checking for updates"), accent = BrandBlue, busy = true, onClose = onClose) {
            Text(
                tr("正在读取发布列表，只读版本号，不发送任何本机内容。", "Reading the release list — only a version number, nothing from your device."),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val r = result
    when {
        r == null -> UpdateShell(
            title = tr("检查更新没成功", "Update check failed"),
            accent = DangerRed,
            onClose = onClose
        ) {
            Text(
                tr("没能拿到结果，请检查网络后重试。", "No result. Check your network and try again."),
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        !r.ok -> UpdateShell(
            title = if (Updater.isForced(AppPrefs.updateSource)) tr("指定的更新源不可用", "Selected source unavailable") else tr("连不上下游", "Cannot reach the source"),
            accent = DangerRed,
            onClose = onClose
        ) {
            Text(
                tr("更新源这次没有回应，可能是网络、代理或安全软件拦住了。\n${r.detail}",
                "The source did not respond — network, a proxy or a security app may be blocking it.\n${r.detail}"),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        !r.hasUpdate -> UpdateShell(
            title = tr("已是最新版本 v${r.latest}", "Up to date — v${r.latest}"),
            accent = SuccessGreen,
            onClose = onClose
        ) {
            Text(
                tr("当前版本 v${r.current}，不需要更新。", "You are on v${r.current}; no update needed."),
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            SourceNote(r)
        }
        else -> UpdateResultDialog(r, onClose = onClose)
    }
}

/** 发现新版本时的窗口。两档都只是「建议」：永远留着关闭，只在真关之前劝一次 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdateResultDialog(r: Updater.Result, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val strong = r.strong
    val accent = if (strong) DangerRed else BrandBlue
    val dig = r.digest?.pick(AppPrefs.lang == "en")
    val hasDigest = dig != null && (dig.brief.isNotBlank() || dig.items.isNotEmpty())
    var pleading by remember(r) { mutableStateOf(false) }
    val tryClose: () -> Unit = { if (pleading) onClose() else pleading = true }

    // 两个渠道按钮名字不一样：官方版是「立即更新」，商店版只能是「去 F-Droid 更新」，
    // 说明文字里跟着换，免得用户去找一个不存在的按钮。
    val primaryLabel = if (BuildConfig.SELF_UPDATE) tr("立即更新", "Update now")
    else tr("去 F-Droid 更新", "Update in F-Droid")

    // 版本列表和翻页状态放在这里，让「下载」那一块也能看见用户翻到了哪一版
    val entries = remember(r) {
        r.history.ifEmpty { listOf(Updater.Entry(r.latest, r.url, r.page, r.strong, "", r.digest)) }
    }
    val pager = rememberPagerState { entries.size }
    val curEntry = entries[pager.currentPage.coerceIn(0, entries.lastIndex)]

    SheetDialog(onDismiss = tryClose, dismissOutside = true, maxHeightRatio = 0.86f) {
        SheetHeader(
            eyebrow = when {
                pleading -> tr("再确认一次", "One more time")
                strong -> tr("强烈建议更新", "Strongly recommended")
                else -> tr("有新版本", "Update available")
            },
            title = when {
                pleading && strong -> tr("再看一眼，好吗？", "One more look?")
                pleading -> tr("确定先不更新吗？", "Skip this update?")
                else -> tr("发现新版本 v", "New version v") + r.latest
            },
            actionLabel = if (pleading) tr("关闭", "Close") else tr("以后再说", "Later"),
            onAction = tryClose,
            accent = if (pleading) MaterialTheme.colorScheme.onSurfaceVariant else accent
        )

        Spacer(Modifier.height(12.dp))
        SourceNote(r)

        Spacer(Modifier.height(10.dp))
        SoftCard {
            Text(
                when {
                    pleading && strong ->
                        tr("这个版本修的是一上手就会碰到的问题——旧版里那些反复出错、只能一遍遍重来的地方，", "This version fixes things you hit right away — the spots that kept failing in the old build") +
                            tr("新版已经处理好了。花一分钟换上，往后能省下不少时间。\n\n", " have been sorted out. One minute to install saves you a lot of retries.\n\n") +
                            tr("当然，换不换还是你说了算：点「我还是要用旧版」就能继续用，下次打开只会再提醒你一次。", "It is still your call: tap “Keep the old version” and nothing changes; you'll be reminded once next time.")
                    pleading ->
                        tr("不更新也能照常用，只是新版顺手修了几个小毛病，用起来更稳。\n\n", "You can keep using the old build; the new one just smooths a few rough edges.\n\n") +
                            tr("下次打开还会再提醒一次，到时候想换也来得及。", "You'll be reminded once next launch, so there's still time to switch.")
                    hasDigest ->
                        tr("当前是 v", "You are on v") + r.current +
                            (if (entries.size > 1) tr(
                                "。共 ${entries.size} 个版本未更新（当前 v${r.current} → 最新 v${r.latest}）；下面一页一版，点两侧箭头或左右滑动翻看。说明只是说明，点「$primaryLabel」拿到的永远是最新版 v${r.latest}。",
                                "; ${entries.size} versions behind (v${r.current} → latest v${r.latest}). One version per page below — use the side arrows or swipe. Notes are notes only: “$primaryLabel” always gets the latest v${r.latest}."
                            ) else tr(
                                "。下面是这一版的说明，点「" + primaryLabel + "」拿到的就是最新版 v" + r.latest + "。",
                                "; the notes for this version are below — “" + primaryLabel + "” gets you the latest v" + r.latest + "."
                            ))
                    strong ->
                        tr("当前是 v", "You are on v") + r.current + tr("。这一版修了一直在影响使用的问题，强烈建议尽快换上——", "; this build fixes problems that were affecting normal use, so updating soon is worth it —") +
                            tr("更新只要一分钟，原来的设置和用法都不变。", " it takes a minute and your settings stay as they are.")
                    else ->
                        tr("当前是 v", "You are on v") + r.current + tr("。新版修了几个已知问题，用起来更稳——", "; the new build fixes a few known issues and runs steadier —") +
                            tr("不更新也能继续用，但新版更省心。", " the old one still works, the new one is just less fuss.")
                },
                fontSize = 12.5.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!pleading) {
            Spacer(Modifier.height(10.dp))
            SoftCard {
                VersionPager(r = r, entries = entries, state = pager, accent = accent)
            }

            // 侧载安装提示：不是病毒告警，只是国产系统对新包的一次例行确认。
            // 用户点「不再提醒」后写进 AppPrefs，之后任何版本都不再显示这条。
            if (BuildConfig.SELF_UPDATE && !AppPrefs.sideloadHintMuted) {
                Spacer(Modifier.height(10.dp))
                SideloadHintCard(onMute = { AppPrefs.muteSideloadHint() })
            }

            Spacer(Modifier.height(10.dp))
            SoftCard(tint = accent.copy(alpha = 0.06f), stroke = accent.copy(alpha = 0.20f)) {
                if (BuildConfig.SELF_UPDATE) {
                    UpdateActionBlock(
                        latest = entries.first(),
                        viewing = curEntry,
                        installed = r.current,
                        accent = accent,
                        channelId = r.channelId,
                        onCopyLink = { copyLink(ctx, entries.first().url) },
                        onSaveApk = {
                            scope.launch {
                                val msg = UpdateApk.saveApk(
                                    ctx,
                                    Updater.downloadCandidates(curEntry.version, AppPrefs.updateSource, r.channelId),
                                    curEntry.version
                                )
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onSaveLog = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    UpdateApk.saveText(
                                        ctx,
                                        "AutoSwipe-log-" + curEntry.version + ".txt",
                                        LogBook.readAll(ctx)
                                    )
                                }
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                } else {
                    StoreActionBlock(
                        latest = entries.first(),
                        installed = r.current,
                        accent = accent,
                        onSaveLog = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    UpdateApk.saveText(
                                        ctx,
                                        "AutoSwipe-log-" + curEntry.version + ".txt",
                                        LogBook.readAll(ctx)
                                    )
                                }
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }
        }

        // 平时不重复放底部取消按钮（右上角已有「以后再说」）；只有挽留确认时才出现这一行
        if (pleading) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) {
                    Text(
                        if (strong) tr("我还是要用旧版", "Keep the old version")
                        else tr("先这样，下次再说", "Leave it for now"),
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { pleading = false },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text(
                        if (BuildConfig.SELF_UPDATE) tr("好，现在更新", "Update now")
                        else tr("好，去 F-Droid", "Open F-Droid"),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/** 通用外壳：一条标题 + 一段内容 + 一个关闭按钮 */
@Composable
private fun UpdateShell(
    title: String,
    accent: Color,
    busy: Boolean = false,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    SheetDialog(onDismiss = onClose, dismissOutside = true) {
        SheetHeader(
            eyebrow = tr("更新检查", "Update check"),
            title = title,
            accent = accent,
            actionLabel = if (busy) null else null,
            onAction = null
        )
        if (busy) {
            Spacer(Modifier.height(10.dp))
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
        }
        Spacer(Modifier.height(12.dp))
        SoftCard {
            content()
        }
        Spacer(Modifier.height(16.dp))
        PillButton(
            text = if (busy) tr("跳过，先进入", "Skip and continue") else tr("知道了", "Got it"),
            onClick = onClose,
            container = accent
        )
    }
}

/**
 * 这次结果是从哪个通道读到的。发生自动切换时据实说明一句，
 * 免得用户以为「我明明默认 Gitee，怎么跑去 GitHub 了」。
 */
@Composable
private fun SourceNote(r: Updater.Result) {
    if (r.channel.isBlank()) return
    val text = if (r.fallbackFrom.isNotBlank()) {
        r.fallbackFrom + tr(" 这次没连上，已自动改用 ", " did not respond; this check uses ") + r.channel +
            tr(" 查询，本次下载也优先走 ", " and this download prefers ") + r.channel + tr("。", " too.")
    } else {
        tr("本次从 ", "Read from ") + r.channel + tr(" 读取，下载也优先走该源。", "; downloads use it first too.")
    }
    Text(
        text,
        fontSize = 10.5.sp,
        lineHeight = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    )
}

/**
 * 「立即更新」这一块：应用内下载 + 交给系统安装器。
 * 启动自动检查与设置里的手动检查共用，保证两处行为一字不差。
 *
 * 铁律：这里永远只下 [latest]——不管用户把说明翻到哪一版。
 * 旧版页面只用来读说明；真要回到旧版，安卓不允许覆盖降级，
 * 所以只提供「保存这一版安装包 / 保存日志」，让用户先备好再自己卸载重装。
 */
@Composable
private fun UpdateActionBlock(
    latest: Updater.Entry,
    viewing: Updater.Entry,
    installed: String,
    accent: Color,
    channelId: String,
    onCopyLink: () -> Unit,
    onSaveApk: () -> Unit,
    onSaveLog: () -> Unit,
    onDone: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val version = latest.version
    val viewingOlder = remember(viewing.version, installed) {
        val a = Updater.ver(viewing.version)
        val b = Updater.ver(installed)
        a != null && b != null && Updater.cmp(a, b) < 0
    }
    val onOtherPage = viewing.version != latest.version

    var downloading by remember(version) { mutableStateOf(false) }
    var percent by remember(version) { mutableStateOf(0) }
    var needPerm by remember(version) { mutableStateOf(false) }
    var started by remember(version) { mutableStateOf(false) }
    var error by remember(version) { mutableStateOf("") }
    var apk by remember(version) { mutableStateOf<File?>(null) }

    fun begin() {
        downloading = true
        percent = 0
        error = ""
        needPerm = false
        scope.launch {
            val f = UpdateApk.fetchAndInstall(
                ctx = ctx,
                urls = Updater.downloadCandidates(version, AppPrefs.updateSource, channelId),
                version = version
            ) { done, total ->
                percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
            }
            apk = f.apk
            downloading = false
            when (val o = f.outcome) {
                is UpdateApk.Outcome.Started -> {
                    started = true
                    onDone()
                }
                is UpdateApk.Outcome.NeedPermission -> needPerm = true
                is UpdateApk.Outcome.Failed -> error = o.reason
            }
        }
    }

    fun resume() {
        val f = apk ?: run { begin(); return }
        when (val o = UpdateApk.retryInstall(ctx, f)) {
            is UpdateApk.Outcome.Started -> {
                started = true
                needPerm = false
                onDone()
            }
            is UpdateApk.Outcome.NeedPermission -> needPerm = true
            is UpdateApk.Outcome.Failed -> error = o.reason
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && needPerm && UpdateApk.canInstall(ctx)) {
                needPerm = false
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            when {
                downloading -> tr("正在下载最新版 v", "Downloading the latest v") + version + "… $percent%" + tr("（不用离开这个页面，下完直接弹出安装）", " (stay here; the installer opens when it finishes)")
                needPerm -> tr("安装包已经下好了，但系统还没允许本应用「安装应用」。点「继续安装」会带你去开那个开关，开完回来再点一次就好。", "The APK is downloaded, but the system has not allowed this app to install packages. “Continue” takes you to that switch; come back and tap it again.")
                started -> tr("已经打开系统安装界面。装完覆盖旧版即可，不用先卸载。", "The system installer is open. Install over the old version; no need to uninstall first.")
                error.isNotBlank() -> error
                else -> tr(
                    "点「立即更新」直接在这里下载并安装最新版 v$version，不用经过浏览器，也不用自己去文件夹里找文件。",
                    "Tap “Update now” to download and install the latest v$version right here — no browser, no hunting for files."
                )
            },
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = if (error.isNotBlank() && !downloading) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (onOtherPage) {
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "你正在看 v${viewing.version} 的说明；这一页只是说明，「立即更新」装的始终是最新版 v$version。",
                    "You are reading the notes for v${viewing.version}; they are notes only — “Update now” always installs the latest v$version."
                ),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = accent
            )
        }

        if (downloading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = accent
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !downloading,
                onClick = {
                    when {
                        needPerm && UpdateApk.canInstall(ctx) -> resume()
                        needPerm -> {
                            UpdateApk.openInstallPermission(ctx)
                            Toast.makeText(
                                ctx,
                                tr("打开开关后回到这里点「继续安装」", "Turn the switch on, then come back and tap “Continue”"),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        apk != null -> resume()
                        else -> begin()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    when {
                        downloading -> tr("下载中 $percent%", "Downloading $percent%")
                        needPerm -> tr("继续安装", "Continue")
                        apk != null -> tr("继续安装", "Continue")
                        error.isNotBlank() -> tr("重试", "Retry")
                        else -> tr("立即更新", "Update now")
                    },
                    fontSize = 12.5.sp
                )
            }
            OutlinedButton(
                onClick = { openUrlInBrowser(ctx, latest.page) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(tr("或去浏览器下载", "Or in browser"), fontSize = 12.sp)
            }
        }
        TextButton(onClick = onCopyLink, modifier = Modifier.align(Alignment.End)) {
            Text(tr("复制下载链接", "Copy download link"), fontSize = 11.sp)
        }

        if (viewingOlder) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            )
            Spacer(Modifier.height(10.dp))
            Text(
                tr(
                    "想回到 v${viewing.version}？安卓不允许覆盖降级，只能用安装包自己重装：先保存这一版的安装包（需要的话顺手存一份日志），再卸载本应用，然后装上保存好的包。卸载会把设置和日志一起清掉。",
                    "Want to go back to v${viewing.version}? Android does not allow in-place downgrades: save this build's APK (and a copy of the logs if you need them), uninstall the app, then install the saved file. Uninstalling clears settings and logs."
                ),
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSaveApk,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text(tr("保存 v${viewing.version} 安装包", "Save v${viewing.version} APK"), fontSize = 11.5.sp) }
                OutlinedButton(
                    onClick = onSaveLog,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text(tr("保存日志", "Save logs"), fontSize = 11.5.sp) }
            }
        }

        if (error.isNotBlank() || started) {
            Text(
                tr("如果改用浏览器下载：Gitee 有时会把文件存成「…apk.zip」，把结尾的 .zip 删掉就能正常安装。", "If you use a browser: Gitee sometimes saves the file as “…apk.zip”; delete the trailing .zip and it installs fine."),
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/**
 * F-Droid 版（[BuildConfig.SELF_UPDATE] = false）的更新块。
 *
 * 这一版在编译期就没有「下载并覆盖安装」的能力，所以这里只做三件事：
 * 1. 先把原因说清楚：商店版和官方版是两个签名，互相覆盖安装必然失败；
 * 2. 给一个去商店的主按钮（`market://` 优先，没客户端就落到 f-droid.org 包页）；
 * 3. 顺手留 GitHub / Gitee 发布页的入口，但把「切过去要先卸载、轨迹会丢」写明。
 *
 * 附带一条自检：把本机签名指纹读出来，判断当前装的是商店版还是官方签名版，
 * 据此换用不同的说法——这比去猜「是哪个市场装的」可靠得多。
 */
@Composable
private fun StoreActionBlock(
    latest: Updater.Entry,
    installed: String,
    accent: Color,
    onSaveLog: () -> Unit
) {
    val ctx = LocalContext.current
    val official = remember(ctx) { SignCheck.isOfficial(ctx) }
    val finger = remember(ctx) { SignCheck.current(ctx) }
    val hasStore = remember(ctx) { StoreLink.hasStore(ctx) }
    var note by remember { mutableStateOf("") }

    Column(Modifier.fillMaxWidth()) {
        Text(
            tr(
                "当前 v$installed，最新 v${latest.version}。这一版由 F-Droid 编译并签名：应用内不下载、也不安装任何安装包，更新统一在 F-Droid 里完成。",
                "You are on v$installed; latest is v${latest.version}. This build is compiled and signed by F-Droid, so it never downloads or installs a package itself — updates happen inside F-Droid."
            ),
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))
        Text(
            tr(
                "自检：本机签名 ${SignCheck.short(finger)}（" +
                    (if (official) "官方签名，不是商店版" else "F-Droid 商店签名") + "）· " +
                    (if (hasStore) "已检测到 F-Droid 客户端" else "未检测到 F-Droid 客户端，将打开网页"),
                "Check: signature ${SignCheck.short(finger)} (" +
                    (if (official) "official build, not from F-Droid" else "signed by F-Droid") + ") · " +
                    (if (hasStore) "F-Droid client found" else "no F-Droid client; the web page will open")
            ),
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        )

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val ok = StoreLink.open(ctx)
                note = if (ok) "" else tr(
                    "没能打开商店页，请手动打开 F-Droid 搜 AutoSwipe。",
                    "Could not open the store page — open F-Droid and search for AutoSwipe."
                )
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (official) tr("去 F-Droid 看这一版", "Open this app on F-Droid")
                else tr("去 F-Droid 更新到 v${latest.version}", "Update to v${latest.version} in F-Droid"),
                fontSize = 12.5.sp
            )
        }

        if (note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(note, fontSize = 11.sp, lineHeight = 16.sp, color = DangerRed)
        }

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { openUrlInBrowser(ctx, Updater.RELEASES_PAGE) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(tr("GitHub 发布页", "GitHub releases"), fontSize = 11.sp) }
            OutlinedButton(
                onClick = { openUrlInBrowser(ctx, Updater.GITEE_PAGE) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(tr("Gitee 发布页", "Gitee releases"), fontSize = 11.sp) }
        }

        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { copyLink(ctx, StoreLink.STORE_PAGE) }) {
                Text(tr("复制商店链接", "Copy store link"), fontSize = 11.sp)
            }
            TextButton(onClick = onSaveLog) {
                Text(tr("保存日志", "Save logs"), fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        )
        Spacer(Modifier.height(8.dp))
        Text(
            tr(
                "为什么建议走商店：商店版和这里的官方包是两个签名，谁也不能覆盖谁——" +
                    "硬装只会得到一句「应用未安装」。真的想从 GitHub / Gitee 的包换过来（或者换回去），" +
                    "必须先卸载，而卸载会把设置和录好的轨迹一起清掉。",
                "Why the store is the recommended path: the F-Droid build and the official package here are " +
                    "signed with different keys, so neither can overwrite the other — trying only yields " +
                    "“App not installed”. Switching between them requires uninstalling first, and that clears " +
                    "your settings and recorded paths."
            ),
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
        )

        if (official) {
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "你现在装的是官方签名版，商店那一版盖不上去。要用商店版，得先卸载本应用（轨迹会丢），再去 F-Droid 装。",
                    "You are on the official build, which the store version cannot overwrite. To use the store " +
                        "build, uninstall this app first (your paths will be lost), then install from F-Droid."
                ),
                fontSize = 10.5.sp,
                lineHeight = 16.sp,
                color = accent
            )
        }
    }
}

/**
 * 更新说明区：一条横向分页器，可以在最近几版之间左右滑。
 *
 * 「立即更新」永远装最新版（entries 第 0 条）；翻页只是看各版说明，
 * 只有翻到比已装更旧的版本时出现的「保存 vX 安装包」才会存当前这一页。
 * 每页的正文自己可上下滚动（高度封顶），所以再长的发布正文也能读完，
 * 不会把整个弹窗顶到屏幕外。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VersionPager(
    r: Updater.Result,
    entries: List<Updater.Entry>,
    state: PagerState,
    accent: Color
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = entries[state.currentPage.coerceIn(0, entries.lastIndex)]

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("更新说明", "Release notes"),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (entries.size > 1)
                    tr("共 ${entries.size} 个版本 · 左右滑动查看", "${entries.size} versions · swipe sideways")
                else "",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))

        // 主卡片（对应设计稿里带边框的大框）：顶部居中「当前版本号」，
        // 中间是可上下滚动的 Release 说明，两侧是圆形翻页箭头。
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr("当前版本号 ", "Version "),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "v" + cur.version,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent
                            )
                            if (state.currentPage == 0) {
                                Spacer(Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(999.dp), color = accent.copy(alpha = 0.16f)) {
                                    Text(
                                        tr("最新", "Latest"),
                                        Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        fontSize = 9.sp,
                                        color = accent
                                    )
                                }
                            } else if (cur.version == r.current) {
                                Spacer(Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        tr("当前安装", "Installed"),
                                        Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    listOfNotNull(
                        cur.date.ifBlank { null },
                        tr("你当前是 v" + r.current, "You are on v" + r.current)
                    ).joinToString(" · "),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PagerArrow(enabled = state.currentPage > 0, label = "←", accent = accent) {
                        scope.launch { state.animateScrollToPage(state.currentPage - 1) }
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(186.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.03f))
                    ) {
                        HorizontalPager(state = state, modifier = Modifier.fillMaxSize()) { page ->
                            val e = entries[page]
                            // 图文说明：优先按发布正文原文渲染（标题 / 条目 / 图片 / GIF 动图都能出来），
                            // 只有原文为空的老数据才退回以前的纯文字摘要。
                            val blocks = remember(e.version, AppPrefs.lang) {
                                com.neurotracee.autoswipe.ReleaseNotes.blocks(e.rawBody, AppPrefs.lang == "en")
                            }
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                if (blocks.isNotEmpty()) {
                                    RichNotesBody(blocks = blocks, accent = accent)
                                } else {
                                    NotesBody(notes = e.digest?.pick(AppPrefs.lang == "en"), accent = accent)
                                }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { openUrlInBrowser(ctx, e.page) }) {
                                        Text(tr("这一版的发布页 →", "This version's release page →"), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    PagerArrow(enabled = state.currentPage < entries.lastIndex, label = "→", accent = accent) {
                        scope.launch { state.animateScrollToPage(state.currentPage + 1) }
                    }
                }

                if (entries.size > 1) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        entries.indices.forEach { i ->
                            Box(
                                Modifier
                                    .padding(horizontal = 2.5.dp)
                                    .size(if (i == state.currentPage) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i == state.currentPage) accent
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    if (state.currentPage == 0)
                        tr(
                            "这一页就是最新版 v${cur.version}，点「立即更新」下的是它；说明较长时在框内上下滑动。",
                            "This page is the latest v${cur.version}; “Update now” installs it. Scroll inside this box for longer notes."
                        )
                    else
                        tr(
                            "这只是 v${cur.version} 的旧说明；「立即更新」不会下这一版，永远装最新版；说明较长时在框内上下滑动。",
                            "These are the notes for v${cur.version}; “Update now” never installs this one — always the latest. Scroll inside this box for longer notes."
                        ),
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}

/** 说明卡片两侧的圆形翻页箭头（对应设计稿里的 ← / →） */
@Composable
private fun PagerArrow(enabled: Boolean, label: String, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) accent else MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

/** 单页正文：摘要一句 + 按平台分组的条目 */
@Composable
private fun NotesBody(notes: ReleaseDigest.Notes?, accent: Color) {
    if (notes == null || (notes.brief.isBlank() && notes.items.isEmpty())) {
        Text(
            tr(
                "这一版没有写说明，可以点下面的发布页看正文。",
                "No notes were written for this build — open its release page below."
            ),
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    if (notes.brief.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.07f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                Text(
                    notes.brief,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    if (notes.items.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        notes.items.forEachIndexed { i, n ->
            if (i > 0) {
                Surface(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ) {}
            }
            Column(Modifier.padding(vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlatformTag(n.platform)
                    Text(
                        n.title,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                if (n.lines.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        n.lines.joinToString("\n"),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 平台小标签，颜色只用来区分平台，不做好坏暗示 */
@Composable
private fun PlatformTag(platform: String) {
    val (label, fg, bg) = when (platform) {
        "win" -> Triple("Windows", Color(0xFF2B5BD0), Color(0xFFEEF4FF))
        "android" -> Triple(tr("安卓", "Android"), Color(0xFF1A7F45), Color(0xFFEAF7EE))
        else -> Triple(tr("两端", "Both"), Color(0xFF6B3FC4), Color(0xFFF3EEFE))
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            label,
            Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}

/**
 * 侧载安装提示（2026-11 起国产系统的新包例行确认）。
 *
 * 用户看到「开发者身份未验证」很容易以为下载到了有风险的包，所以把「这是什么、
 * 怎么继续装」直接写在更新弹窗里。下方「不再提醒」一点就永久收起（[AppPrefs.sideloadHintMuted]），
 * 不点则每次更新都展示——只是告知，不影响下载与安装流程。
 */
@Composable
private fun SideloadHintCard(onMute: () -> Unit) {
    val warn = Color(0xFFB45309)
    SoftCard(tint = warn.copy(alpha = 0.06f), stroke = warn.copy(alpha = 0.30f)) {
        Text(
            tr("装的时候若提示「开发者身份未验证」", "If the installer says “unverified developer”"),
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            tr(
                "别担心，这不是查出了病毒，也不是安装包有问题。AutoSwipe 是个人开发、公开源码的作品，没有上架任何应用商店，" +
                    "所以 OPPO / vivo / 小米 / 荣耀 从 2026 年 11 月起会把它当作「侧载应用」例行提醒一次：" +
                    "勾选「已知悉应用风险」，再点「仍然安装」就能装（个别机型还要输一次锁屏密码或验证指纹）。" +
                    "安装包与官方发布的一致，功能不受影响。不想每次更新都看到这条说明，点下面「不再提醒」即可，之后更新都不再展示。",
                "Don't worry — this is not a virus warning and nothing is wrong with the package. AutoSwipe is an open-source " +
                    "project by an individual developer and is not listed on any app store, so OPPO / vivo / Xiaomi / HONOR " +
                    "(mainland models, since November 2026) flag it once as a sideloaded app: tick “I understand the risk”, " +
                    "then tap “Install anyway” (some phones ask for your screen-lock PIN or fingerprint). The package is " +
                    "exactly what was published and nothing is lost. To stop seeing this note on future updates, tap " +
                    "“Don't show again” below."
            ),
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = onMute,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    tr("不再提醒", "Don't show again"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = warn
                )
            }
        }
    }
}

internal fun openUrlInBrowser(ctx: Context, url: String): Boolean = try {
    ctx.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    true
} catch (e: Exception) {
    copyLink(ctx, url)
    false
}

private fun copyLink(ctx: Context, url: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("releases", url))
    Toast.makeText(ctx, tr("链接已复制，粘到浏览器里打开", "Link copied — paste it into a browser"), Toast.LENGTH_SHORT).show()
}

/** 首页/关于页复用的仓库地址 */
internal const val REPO_URL = "https://github.com/neurotracee/auto-swipe"

/** 预览/示例数据 */
internal fun sampleResultForNotes(): Updater.Result = Updater.Result(
    ok = true,
    current = "1.0.0.0",
    latest = "1.0.0.1",
    hasUpdate = true,
    strong = false,
    digest = ReleaseDigest.of(
        "更新级别：建议\n\n" +
            "> **一句话**：翻页节奏更接近手指，悬浮球位置不再重置。\n\n" +
            "## 1. 修复：个别机型上悬浮球会回到默认位置（安卓）\n\n" +
            "拖动后保存的坐标现在会正确恢复。\n"
    )
)
