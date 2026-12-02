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
    // 首次启动的节奏引导：装完第一次打开时问一遍，选过就再也不弹
    var showGap by remember { mutableStateOf(!AppPrefs.gapChosen) }
    var gapFirstRun by remember { mutableStateOf(!AppPrefs.gapChosen) }
    // 风险告知：装完第一次、以及每次升级后第一次打开时弹，同一个版本只弹一次
    var showRisk by remember { mutableStateOf(AppPrefs.riskAckVersion != AppVersion.name) }
    // 首次打开必须先过「协议 + 隐私 + 风险」合并页，同意之前不进主界面
    var showAgree by remember { mutableStateOf(AppPrefs.agreeVersion != AppPrefs.AGREEMENT_VERSION) }
    // 新功能引导：首装、以及第一次升到带这个功能的版本时弹；勾了「不再询问」就彻底不弹
    var showTour by remember {
        mutableStateOf(!AppPrefs.tourMuted && AppPrefs.tourVersion != AppVersion.name)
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
                accessibilityOn = SwipeAccessibilityService.isEnabled(ctx)
                overlayOn = SwipeAccessibilityService.canOverlay(ctx)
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
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            toast(tr("请到系统设置 → 无障碍 中手动开启「自动滑屏器」", "Please enable “AutoSwipe” in Settings → Accessibility"))
        }
    }

    fun openOverlay() {
        try {
            ctx.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + ctx.packageName)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            toast(tr("请到系统设置 → 应用 → 特殊权限 → 悬浮窗 中允许本应用", "Please allow this app under Settings → Apps → Special access → Display over other apps"))
        }
    }

    fun toggleBall() {
        if (AppState.ballVisible) {
            LogBook.log("Ball", "隐藏小球")
            BallService.stop(ctx)
            AppPrefs.markBallVisible(false)
            toast(tr("小球已隐藏", "Floating ball hidden"))
            return
        }
        if (!SwipeAccessibilityService.canOverlay(ctx)) {
            toast(tr("请先授予悬浮窗权限", "Overlay permission is required"))
            openOverlay()
            return
        }
        LogBook.log("Ball", "显示小球")
        if (BallService.start(ctx)) {
            toast(tr("小球已显示：点 ▶ 开始，再点 ⏸ 暂停", "Ball shown: tap ▶ to start, ❚❚ to stop"))
        } else {
            toast(tr("没能显示小球，请检查悬浮窗权限", "Could not show the ball; check the overlay permission"))
            openOverlay()
        }
    }

    fun startAuto() {
        val svc = SwipeAccessibilityService.instance
        if (!SwipeAccessibilityService.isEnabled(ctx) || svc == null) {
            toast(tr("请先开启无障碍服务", "Enable the accessibility service first"))
            openAccessibility()
            return
        }
        LogBook.log("Swipe", "开始自动滑屏")
        svc.start()
        toast(
            tr(
                "已开始：第一次约 1.5 秒后上滑，之后" + gapSummary(),
                "Started: first swipe in ~1.5 s, then " + gapSummary()
            )
        )
    }

    fun stopAuto() {
        LogBook.log("Swipe", "暂停自动滑屏，已滑 " + AppState.swipeCount + " 页")
        SwipeAccessibilityService.instance?.stop()
        toast(tr("已暂停", "Paused"))
    }

    var tab by remember { mutableStateOf(Tab.Home) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(onSettings = { tab = Tab.Settings })
        },
        bottomBar = {
            BottomBar(current = tab, onSelect = { tab = it })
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
                onOpenAccessibility = { openAccessibility() },
                onOpenOverlay = { openOverlay() },
                onToggleBall = { toggleBall() },
                onStart = { startAuto() },
                onStop = { stopAuto() },
                onOpenSite = {
                    val url = com.neurotracee.autoswipe.ui.siteUrl()
                    if (!com.neurotracee.autoswipe.ui.openUrlInBrowser(ctx, url)) {
                        toast(tr("没能打开浏览器，请手动访问官网：$url", "Could not open a browser; visit the site manually: $url"))
                    }
                },
                onOpenRepo = {
                    if (!com.neurotracee.autoswipe.ui.openUrlInBrowser(
                            ctx, "https://github.com/neurotracee/auto-swipe"
                        )
                    ) {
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
                    if (!com.neurotracee.autoswipe.ui.openUrlInBrowser(
                            ctx, "https://gitee.com/bio234/auto-swipe"
                        )
                    ) {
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

    // 前置门槛按这个顺序：合并协议 → 本版风险告知 → 新功能引导 → 首次节奏
    when {
        showAgree -> AgreementDialog(
            onAgree = {
                AppPrefs.markAgreed(AppPrefs.AGREEMENT_VERSION)
                // 合并页里已经包含风险告知，这一版就不再单独弹第二次
                AppPrefs.markRiskAck(AppVersion.name)
                showRisk = false
                showAgree = false
            },
            onQuit = { (ctx as? android.app.Activity)?.finishAffinity() }
        )
        showRisk -> RiskDialog(
            onAccept = {
                AppPrefs.markRiskAck(AppVersion.name)
                showRisk = false
            }
        )
        showTour -> TourDialog(
            onFinish = { remember, muted ->
                AppPrefs.updateRememberChoice(remember)
                AppPrefs.markTourDone(AppVersion.name, muted)
                showTour = false
            }
        )
        showGap -> GapDialog(firstRun = gapFirstRun, onDone = { showGap = false })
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
