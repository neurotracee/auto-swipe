package com.neurotracee.autoswipe

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.neurotracee.autoswipe.ui.AgreementDialog
import com.neurotracee.autoswipe.ui.AutoUpdateGate
import com.neurotracee.autoswipe.ui.AutoSwipeTheme
import com.neurotracee.autoswipe.ui.BrandBlue
import com.neurotracee.autoswipe.ui.DirectionDialog
import com.neurotracee.autoswipe.ui.GapDialog
import com.neurotracee.autoswipe.ui.HomeScreen
import com.neurotracee.autoswipe.ui.LimitsDialog
import com.neurotracee.autoswipe.ui.LogDialog
import com.neurotracee.autoswipe.ui.ManualUpdateDialog
import com.neurotracee.autoswipe.ui.RecordDialog
import com.neurotracee.autoswipe.ui.RiskDialog
import com.neurotracee.autoswipe.ui.SettingsDialog
import com.neurotracee.autoswipe.ui.SettingsScreen
import com.neurotracee.autoswipe.ui.BottomBar
import com.neurotracee.autoswipe.ui.SwipeTab
import com.neurotracee.autoswipe.ui.PathTab
import com.neurotracee.autoswipe.ui.Tab
import com.neurotracee.autoswipe.ui.TourDialog
import com.neurotracee.autoswipe.ui.gapSummary
import com.neurotracee.autoswipe.ui.tr

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AutoSwipeTheme {
                AppRoot()
            }
        }
    }
}

/**
 * 首页总装：顶栏、状态卡片、两个权限入口、设置与更新对话框。
 *
 * 从系统设置回来（ON_RESUME）就重新读一次权限状态——用户去开了无障碍 / 悬浮窗，
 * 回来时界面必须立刻反映，而不是让他反复进出应用。
 */
@Composable
private fun AppRoot() {
    val ctx = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    // 「开启无障碍」三通道面板：手动 / Shizuku / ADB
    var showPerm by remember { mutableStateOf(false) }
    // 首次启动的节奏引导：装完第一次打开时问一遍，选过就再也不弹
    var showGap by remember { mutableStateOf(!AppPrefs.gapChosen) }
    var gapFirstRun by remember { mutableStateOf(!AppPrefs.gapChosen) }
    // 风险告知：只在第一次读到时出现一次，之后无论升级多少次都不再弹
    var showRisk by remember { mutableStateOf(AppPrefs.riskAckVersion.isEmpty()) }
    // 首次打开必须先过「协议 + 隐私 + 风险」合并页，同意之前不进主界面
    var showAgree by remember { mutableStateOf(AppPrefs.agreeVersion != AppPrefs.AGREEMENT_VERSION) }
    // 新功能引导（「这次能自己定滑法了」）：整台手机只出现一次，升版本、重启都不再弹
    var showTour by remember {
        mutableStateOf(!AppPrefs.tourMuted && AppPrefs.tourVersion.isEmpty())
    }
    // 首页底部四个常用入口打开的弹窗
    var showDirection by remember { mutableStateOf(false) }
    var showLimits by remember { mutableStateOf(false) }
    var showRecord by remember { mutableStateOf(false) }
    var accessibilityOn by remember { mutableStateOf(SwipeAccessibilityService.isEnabled(ctx)) }
    var overlayOn by remember { mutableStateOf(SwipeAccessibilityService.canOverlay(ctx)) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val accBefore = accessibilityOn
                val ovBefore = overlayOn
                accessibilityOn = SwipeAccessibilityService.isEnabled(ctx)
                overlayOn = SwipeAccessibilityService.canOverlay(ctx)
                // 从系统设置回来：权限状态一变就落一条，方便排查「授权了但没生效」
                if (accBefore != accessibilityOn) {
                    LogBook.ev("权限", "无障碍服务状态变化",
                        "旧=" + if (accBefore) "已开启" else "未开启",
                        if (accessibilityOn) LogBook.Outcome.OK else LogBook.Outcome.DENY,
                        "当前=" + if (accessibilityOn) "已开启" else "未开启",
                        context = "来源=ON_RESUME 回读系统设置")
                }
                if (ovBefore != overlayOn) {
                    LogBook.ev("权限", "悬浮窗权限状态变化",
                        "旧=" + if (ovBefore) "已允许" else "未允许",
                        if (overlayOn) LogBook.Outcome.OK else LogBook.Outcome.DENY,
                        "当前=" + if (overlayOn) "已允许" else "未允许",
                        context = "来源=ON_RESUME 回读系统设置")
                }
                AppState.serviceEnabled = accessibilityOn
                if (!accessibilityOn) {
                    // 开关被关掉了：服务已经断开，界面上的小球状态一并归零
                    AppState.ballVisible = false
                    AppState.running = false
                    AppState.leftSeconds = 0
                }
                if (accessibilityOn && SwipeAccessibilityService.instance != null) {
                    AppState.serviceEnabled = true
                }
                // 进程被系统回收过：小球按上次的开关状态恢复
                if (AppPrefs.ballVisible && !AppState.ballVisible && overlayOn) {
                    BallService.start(ctx)
                }
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    fun toast(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

    fun openAccessibility() {
        LogBook.ev(
            "权限", "申请无障碍服务", "入口=首页/设置", LogBook.Outcome.INCOMPLETE,
            "已跳转系统无障碍设置", context = "当前=" + (if (accessibilityOn) "已开启" else "未开启")
        )
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            LogBook.ev("权限", "申请无障碍服务", outcome = LogBook.Outcome.ERROR,
                result = "跳转失败，已提示手动开启", error = LogBook.brief(e))
            toast(tr("请到系统设置 → 无障碍 中手动开启「自动滑屏器」", "Please enable “AutoSwipe” in Settings → Accessibility"))
        }
    }

    fun openOverlay() {
        LogBook.ev(
            "权限", "申请悬浮窗权限", "入口=首页/设置", LogBook.Outcome.INCOMPLETE,
            "已跳转悬浮窗设置", context = "当前=" + (if (overlayOn) "已允许" else "未允许")
        )
        try {
            ctx.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + ctx.packageName)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            LogBook.ev("权限", "申请悬浮窗权限", outcome = LogBook.Outcome.ERROR,
                result = "跳转失败，已提示手动允许", error = LogBook.brief(e))
            toast(tr("请到系统设置 → 应用 → 特殊权限 → 悬浮窗 中允许本应用", "Please allow this app under Settings → Apps → Special access → Display over other apps"))
        }
    }

    fun toggleBall() {
        if (AppState.ballVisible) {
            val ok = BallService.stop(ctx)
            AppPrefs.markBallVisible(false)
            AppState.ballVisible = false
            LogBook.ev("悬浮球", "隐藏小球", "来源=用户点击", LogBook.Outcome.OK,
                if (ok) "已隐藏" else "服务未在运行，状态已同步为隐藏")
            toast(tr("小球已隐藏", "Floating ball hidden"))
            return
        }
        if (!SwipeAccessibilityService.canOverlay(ctx)) {
            LogBook.ev("悬浮球", "显示小球", "来源=用户点击", LogBook.Outcome.DENY,
                "悬浮窗权限未授予，已跳转申请", context = "AppState.ballVisible=false")
            toast(tr("请先授予悬浮窗权限", "Overlay permission is required"))
            openOverlay()
            return
        }
        if (BallService.start(ctx)) {
            AppState.ballVisible = true
            AppPrefs.markBallVisible(true)
            LogBook.ev("悬浮球", "显示小球", "来源=用户点击", LogBook.Outcome.OK, "已显示，等待用户点 ▶")
            toast(tr("小球已显示：点 ▶ 开始，再点 ⏸ 暂停", "Ball shown: tap ▶ to start, ❚❚ to stop"))
        } else {
            LogBook.ev("悬浮球", "显示小球", "来源=用户点击", LogBook.Outcome.ERROR,
                "启动悬浮球服务失败", error = "startService 返回 null/异常")
            toast(tr("没能显示小球，请检查悬浮窗权限", "Could not show the ball; check the overlay permission"))
            openOverlay()
        }
    }

    fun startAuto() {
        val svc = SwipeAccessibilityService.instance
        if (!SwipeAccessibilityService.isEnabled(ctx) || svc == null) {
            LogBook.ev("翻页", "开启自动滑屏", "来源=首页按钮", LogBook.Outcome.DENY,
                "无障碍服务未连接，已跳转设置并提示",
                context = "isEnabled=" + SwipeAccessibilityService.isEnabled(ctx) + " instance=" + (svc != null))
            toast(tr("请先开启无障碍服务", "Enable the accessibility service first"))
            openAccessibility()
            return
        }
        val snap = "方向=" + AppPrefs.direction + " 来源=" + AppPrefs.pathSource +
            " 顺序=" + AppPrefs.seqDigits.ifBlank { "无" } + " 速度=" + AppPrefs.speedSummary() +
            " 节奏=" + gapSummary() + " 限时=" + AppPrefs.limitSec + "s 限次=" + AppPrefs.limitSwipes
        val ok = svc.start()
        LogBook.ev("翻页", "开启自动滑屏", snap,
            if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
            if (ok) "已开始，首次延迟 1.5s" else "start() 返回 false，未进入循环")
        toast(
            tr(
                "已开始：第一次约 1.5 秒后上滑，之后" + gapSummary(),
                "Started: first swipe in ~1.5 s, then " + gapSummary()
            )
        )
    }

    fun stopAuto() {
        val svc = SwipeAccessibilityService.instance
        val before = AppState.swipeCount
        if (svc == null) {
            LogBook.ev("翻页", "暂停自动滑屏", "来源=用户点击", LogBook.Outcome.ERROR,
                "服务实例为空，无法暂停", context = "已滑=$before 页")
            toast(tr("已暂停", "Paused"))
            return
        }
        svc.stop("用户点击暂停")
        LogBook.ev("翻页", "暂停自动滑屏", "来源=用户点击", LogBook.Outcome.OK,
            "已停止，本次共滑 $before 页")
        toast(tr("已暂停", "Paused"))
    }

    var tab by remember { mutableStateOf(Tab.Home) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(onSettings = { tab = Tab.Settings })
        },
        bottomBar = {
            BottomBar(current = tab, onSelect = {
                if (it != tab) {
                    LogBook.ev("导航", "切换标签", "旧=" + tab.labelZh + " 新=" + it.labelZh,
                        LogBook.Outcome.OK, "已切到「" + it.labelZh + "」页")
                }
                tab = it
            })
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.Path -> PathTab()
                Tab.Swipe -> SwipeTab(onOpenPace = {
                    gapFirstRun = false
                    showGap = true
                })
                Tab.Settings -> SettingsScreen(
                    onClose = { tab = Tab.Home },
                    showDone = false,
                    embedded = true,
                    onCheckUpdate = { showUpdate = true },
                    onToggleBall = { toggleBall() },
                    onOpenLogs = { showLogs = true },
                    onOpenGap = {
                        tab = Tab.Swipe
                        gapFirstRun = false
                        showGap = true
                    }
                )
                Tab.Home -> HomeScreen(
                accessibilityOn = accessibilityOn,
                overlayOn = overlayOn,
                onOpenAccessibility = { showPerm = true },
                onOpenOverlay = { openOverlay() },
                onToggleBall = { toggleBall() },
                onStart = { startAuto() },
                onStop = { stopAuto() },
                onOpenSite = {
                    val url = com.neurotracee.autoswipe.ui.siteUrl()
                    val ok = com.neurotracee.autoswipe.ui.openUrlInBrowser(ctx, url)
                    LogBook.ev("外链", "打开官网", "地址=" + url,
                        if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
                        if (ok) "已交给浏览器" else "没有可用的浏览器，已提示手动访问")
                    if (!ok) {
                        toast(tr("没能打开浏览器，请手动访问官网：$url", "Could not open a browser; visit the site manually: $url"))
                    }
                },
                onOpenRepo = {
                    val url = "https://github.com/neurotracee/auto-swipe"
                    val ok = com.neurotracee.autoswipe.ui.openUrlInBrowser(ctx, url)
                    LogBook.ev("外链", "打开 GitHub 仓库", "地址=" + url,
                        if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
                        if (ok) "已交给浏览器" else "没有可用的浏览器")
                    if (!ok) {
                        toast(tr("没能打开浏览器，请手动访问仓库地址", "Could not open a browser; visit the repository manually"))
                    }
                },
                crashNotice = AppState.crashNotice,
                crashTitle = LogBook.lastCrashTitle,
                onOpenLogs = { showLogs = true },
                onDismissCrash = {
                    LogBook.dismissCrash(ctx)
                    AppState.crashNotice = false
                },
                onOpenGitee = {
                    val url = "https://gitee.com/bio234/auto-swipe"
                    val ok = com.neurotracee.autoswipe.ui.openUrlInBrowser(ctx, url)
                    LogBook.ev("外链", "打开 Gitee 仓库", "地址=" + url,
                        if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
                        if (ok) "已交给浏览器" else "没有可用的浏览器")
                    if (!ok) {
                        toast(tr("没能打开浏览器，请手动访问仓库地址", "Could not open a browser; visit the repository manually"))
                    }
                },
                    onOpenPace = {
                        gapFirstRun = false
                        showGap = true
                    }
                )
            }
        }
    }

    // 还有弹窗没关（协议 / 风险 / 新功能 / 首次引导）就先不查更新，免得几个弹窗叠在一起
    if (!showAgree && !showRisk && !showTour && !showGap) AutoUpdateGate()

    if (showSettings) {
        SettingsDialog(
            onClose = { showSettings = false },
            onCheckUpdate = {
                showSettings = false
                showUpdate = true
            },
            onToggleBall = { toggleBall() },
            onOpenLogs = { showLogs = true },
            onOpenGap = {
                showSettings = false
                showGap = true
            }
        )
    }

    if (showPerm) {
        com.neurotracee.autoswipe.ui.PermSheet(
            accessibilityOn = accessibilityOn,
            onClose = { showPerm = false },
            onOpenSystemSettings = { openAccessibility() },
            onAskRefresh = {
                // 三条通道写完后都回到这里：只重读系统设置，不碰别的东西
                val before = accessibilityOn
                accessibilityOn = SwipeAccessibilityService.isEnabled(ctx)
                AppState.serviceEnabled = accessibilityOn
                if (!before && accessibilityOn) {
                    LogBook.ev("权限", "无障碍已通过外部通道开启", "来源=面板刷新",
                        LogBook.Outcome.OK, "读到系统开关已打开")
                }
            },
            onToast = { toast(it) }
        )
    }

    // 前置门槛按这个顺序：合并协议 → 本版风险告知 → 新功能引导 → 首次节奏
    when {
        showAgree -> AgreementDialog(
            onAgree = {
                AppPrefs.markAgreed(AppPrefs.AGREEMENT_VERSION)
                // 合并页里已经包含风险告知，这一版就不再单独弹第二次
                AppPrefs.markRiskAck(AppVersion.name)
                LogBook.ev("协议", "同意合并协议", "版本=" + AppPrefs.AGREEMENT_VERSION,
                    LogBook.Outcome.OK, "已记录同意，风险告知同步确认")
                showRisk = false
                showAgree = false
            },
            onQuit = {
                LogBook.ev("协议", "拒绝并退出", "版本=" + AppPrefs.AGREEMENT_VERSION,
                    LogBook.Outcome.DENY, "用户选择退出应用")
                (ctx as? android.app.Activity)?.finishAffinity()
            }
        )
        showRisk -> RiskDialog(
            onAccept = {
                AppPrefs.markRiskAck(AppVersion.name)
                LogBook.ev("协议", "确认风险告知", "版本=" + AppVersion.name, LogBook.Outcome.OK, "已记录")
                showRisk = false
            }
        )
        showTour -> TourDialog(
            onFinish = { remember, muted ->
                AppPrefs.updateRememberChoice(remember)
                AppPrefs.markTourDone(AppVersion.name, muted)
                LogBook.ev("引导", "完成新功能引导",
                    "记住选择=" + remember + " 不再询问=" + muted, LogBook.Outcome.OK, "已记录")
                showTour = false
            }
        )
        showGap -> GapDialog(firstRun = gapFirstRun, onDone = {
            LogBook.ev("引导", "完成节奏设置",
                "首次=" + gapFirstRun + " 节奏=" + AppPrefs.gapSummaryLog(),
                LogBook.Outcome.OK, "已保存并关闭")
            showGap = false
        })
    }

    if (showDirection) {
        DirectionDialog(onDone = { showDirection = false })
    }

    if (showLimits) {
        LimitsDialog(
            onOpenPace = {
                showLimits = false
                gapFirstRun = false
                showGap = true
            },
            onDone = { showLimits = false }
        )
    }

    if (showRecord) {
        RecordDialog(onDone = { showRecord = false })
    }

    if (showLogs) {
        AppState.crashNotice = false
        LogDialog(onClose = {
            LogBook.dismissCrash(ctx)
            showLogs = false
        })
    }

    if (showUpdate) {
        ManualUpdateDialog(onClose = { showUpdate = false })
    }
}

@Composable
private fun AppTopBar(onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("自动滑屏器", "AutoSwipe"),
                fontSize = 20.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.4.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BrandBlue.copy(alpha = 0.12f)
            ) {
                Text(
                    gapSummary(),
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.3.sp,
                    color = BrandBlue
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSettings, modifier = Modifier.size(46.dp)) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = tr("设置", "Settings"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
