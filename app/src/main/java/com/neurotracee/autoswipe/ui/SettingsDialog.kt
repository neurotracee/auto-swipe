package com.neurotracee.autoswipe.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neurotracee.autoswipe.AppPrefs
import com.neurotracee.autoswipe.AppState
import com.neurotracee.autoswipe.AppVersion
import com.neurotracee.autoswipe.Profiles
import com.neurotracee.autoswipe.R
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置：两级页面。
 *
 * 一级是分组列表（语言 / 外观 / 悬浮球 / 息屏 / 更新 / 版本），
 * 二级是「关于与开源信息」。
 *
 * 这里每一项都真有作用，不是摆设：
 * - 语言：改 [AppPrefs.lang]，整页连同首页、更新弹窗立刻换文字；
 * - 外观：改 [AppPrefs.themeMode]，跟随系统 / 浅色 / 深色即时生效；
 * - 悬浮球：真的把球挂上或收掉；
 * - 息屏：改 [AppPrefs.pauseOnScreenOff]，服务按它决定黑屏时停不停；
 * - 检查方式与更新源：改 [AppPrefs.autoCheck] / [AppPrefs.updateSource]，更新器读这两个值；
 * - 版本行：当场发起一次检查。
 */
@Composable
fun SettingsDialog(
    onClose: () -> Unit,
    onCheckUpdate: () -> Unit,
    onToggleBall: () -> Unit,
    onOpenLogs: () -> Unit = {},
    onOpenGap: () -> Unit = {}
) {
    var page by remember { mutableStateOf(0) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        SettingsScreen(
            onClose = onClose,
            showDone = true,
            embedded = false,
            onCheckUpdate = onCheckUpdate,
            onToggleBall = onToggleBall,
            onOpenLogs = onOpenLogs,
            onOpenGap = onOpenGap
        )
    }
}

/**
 * 设置页正文，底部「设置」菜单直接铺整页；弹窗版只是把它塞进 Dialog。
 * [showDone] 为 false 时不显示右上角「完成」——整页里没必要。
 */
@Composable
fun SettingsScreen(
    onClose: () -> Unit,
    showDone: Boolean,
    embedded: Boolean = false,
    onCheckUpdate: () -> Unit,
    onToggleBall: () -> Unit,
    onOpenLogs: () -> Unit = {},
    onOpenGap: () -> Unit = {}
) {
    var page by remember { mutableStateOf(0) }

    Surface(
        color = if (embedded) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .then(if (embedded) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars))
        ) {
            if (page == 0) {
                SettingsHeader(
                    title = tr("设置", "Settings"),
                    done = if (showDone) tr("完成", "Done") else null,
                    onBack = null,
                    onDone = onClose,
                    compact = embedded
                )
                RootPage(
                    onCheckUpdate = onCheckUpdate,
                    onToggleBall = onToggleBall,
                    onOpenAbout = { page = 1 },
                    onOpenLogs = onOpenLogs,
                    onOpenGap = onOpenGap
                )
            } else {
                SettingsHeader(
                    title = tr("关于与开源信息", "About & open source"),
                    done = if (showDone) tr("完成", "Done") else null,
                    onBack = { page = 0 },
                    onDone = onClose,
                    compact = embedded
                )
                AboutPage()
            }
        }
    }

    BackHandler(enabled = page == 1) { page = 0 }
}

@Composable
private fun SettingsHeader(
    title: String,
    done: String?,
    onBack: (() -> Unit)?,
    onDone: () -> Unit,
    compact: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, top = if (compact) 2.dp else 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("‹", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 22.sp,
                lineHeight = 30.sp,
                letterSpacing = 0.3.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (onBack == null) tr("每一项都立即生效", "Everything applies instantly")
                else tr("自动滑屏器 · v" + AppVersion.name, "AutoSwipe · v" + AppVersion.name),
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (done != null) {
            Box(
                Modifier
                    .clip(PillShape)
                    .background(BrandBlue.copy(alpha = 0.10f))
                    .clickable { onDone() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(done, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = BrandBlue)
            }
        }
    }
}

// ---------------------------------------------------------------- 一级页

@Composable
private fun RootPage(
    onCheckUpdate: () -> Unit,
    onToggleBall: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenGap: () -> Unit
) {
    var lang by remember { mutableStateOf(AppPrefs.lang) }
    var theme by remember { mutableStateOf(AppPrefs.themeMode) }
    var autoCheck by remember { mutableStateOf(AppPrefs.autoCheck) }
    var source by remember { mutableStateOf(AppPrefs.updateSource) }
    var pauseOff by remember { mutableStateOf(AppPrefs.pauseOnScreenOff) }
    var volumeStop by remember { mutableStateOf(AppPrefs.volumeKeyStop) }
    var autoCollapse by remember { mutableStateOf(AppPrefs.ballAutoCollapse) }
    var collapseSec by remember { mutableStateOf(AppPrefs.ballCollapseSec) }
    val ballVisible = AppState.ballVisible
    var showProfiles by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 4.dp, bottom = 28.dp)
    ) {
        SoftCard {
            CardEyebrow(tr("界面语言", "Language"))
            Spacer(Modifier.height(11.dp))
            Segmented(
                options = listOf(
                    tr("中文", "中文"),
                    "English"
                ),
                selected = if (lang == "en") 1 else 0,
                onSelect = {
                    lang = if (it == 1) "en" else "zh"
                    AppPrefs.updateLang(lang)
                }
            )
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "切换后立即生效，不用重启；更新弹窗、首页文案也会一起换。",
                    "Applies immediately, no restart; the home screen and update dialogs switch too."
                )
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("外观", "Appearance"))
            Spacer(Modifier.height(11.dp))
            Segmented(
                options = listOf(
                    tr("跟随系统", "System"),
                    tr("浅色", "Light"),
                    tr("深色", "Dark")
                ),
                selected = when (theme) {
                    "light" -> 1
                    "dark" -> 2
                    else -> 0
                },
                onSelect = {
                    theme = when (it) {
                        1 -> "light"
                        2 -> "dark"
                        else -> "system"
                    }
                    AppPrefs.updateTheme(theme)
                }
            )
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "选「跟随系统」时，会随手机的深色模式自动切换。",
                    "With “System”, the app follows the phone's dark mode automatically."
                )
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("悬浮球", "Floating ball"))
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = tr("显示悬浮球", "Show floating ball"),
                desc = tr(
                    "只依赖悬浮窗权限，不需要先开无障碍；关掉时正在跑的循环会一起停。",
                    "Needs only the overlay permission, not accessibility. Turning it off also stops the loop."
                ),
                checked = ballVisible,
                onChecked = { onToggleBall() }
            )
            ThinLine()
            ToggleRow(
                title = tr("跑起来自动收回小球", "Shrink the ball while running"),
                desc = tr(
                    "开始滑之后静置一会儿就缩成小圆点，几乎不挡画面；点一下弹回大球。",
                    "Once swiping starts, the ball shrinks to a dot after a while and pops back on tap."
                ),
                checked = autoCollapse,
                onChecked = {
                    autoCollapse = it
                    AppPrefs.updateBallCollapse(it, collapseSec)
                }
            )
            if (autoCollapse) {
                Spacer(Modifier.height(10.dp))
                Segmented(
                    options = listOf(
                        tr("系统默认", "Default"),
                        "5 s",
                        "10 s",
                        "30 s"
                    ),
                    selected = when (collapseSec) {
                        5 -> 1
                        10 -> 2
                        30 -> 3
                        else -> 0
                    },
                    onSelect = {
                        collapseSec = when (it) {
                            1 -> 5
                            2 -> 10
                            3 -> 30
                            else -> 0
                        }
                        AppPrefs.updateBallCollapse(autoCollapse, collapseSec)
                    }
                )
                Spacer(Modifier.height(10.dp))
                CardHint(
                    tr(
                        "系统默认是 ${AppPrefs.DEFAULT_COLLAPSE_SEC} 秒。缩成点后点一下先弹回大球，不会误触开关。",
                        "Default is ${AppPrefs.DEFAULT_COLLAPSE_SEC}s. Tapping the dot only restores the big ball."
                    )
                )
            }
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("运行状态", "While running"))
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = tr("音量键强制停止", "Stop with the volume key"),
                desc = tr(
                    "跑着的时候按一下音量加或音量减，立刻停；没在跑的时候音量键照常调节。",
                    "Press volume up or down while swiping to stop at once. Normal volume control when idle."
                ),
                checked = volumeStop,
                onChecked = {
                    volumeStop = it
                    AppPrefs.updateVolumeKeyStop(it)
                }
            )
            ThinLine()
            ToggleRow(
                title = tr("息屏自动停止", "Stop when the screen turns off"),
                desc = tr(
                    "黑屏时滑也没意义，还会白耗电。关掉后息屏也继续按节奏滑。",
                    "Swiping with the screen off is pointless and drains battery. Turn off to keep going."
                ),
                checked = pauseOff,
                onChecked = {
                    pauseOff = it
                    AppPrefs.updatePauseOnScreenOff(it)
                }
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("滑动节奏", "Swipe pace"))
            Spacer(Modifier.height(10.dp))
            PaceRow(
                summary = gapSummary(),
                onClick = onOpenGap
            )
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "点开可以换成固定秒数，或者在区间里随机。正在自动滑的时候改，下一次就按新节奏走。",
                    "Tap to switch between a fixed interval and a random range. Changes apply from the next swipe."
                )
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("场景", "Scenes"))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        Profiles.active?.name ?: tr("默认", "Default"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        Profiles.active?.let { Profiles.sceneSummary(it.scene) }
                            ?: tr("方向 · 节奏 · 轨迹", "Direction · pace · path"),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(BrandBlue.copy(alpha = 0.12f))
                        .border(1.dp, BrandBlue.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .clickable { showProfiles = true }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        tr("管理", "Manage"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandBlue
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "一套 = 方向 + 节奏 + 速度 + 用哪条轨迹。刷视频、看小说各存一套，换 App 前点一下；长按小球也能切。",
                    "A scene bundles direction, pace, speed and which path to replay. Save one per app and switch with a tap — or hold the ball."
                )
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("更新", "Updates"))
            Spacer(Modifier.height(11.dp))
            Segmented(
                options = listOf(
                    tr("自动检查（启动时）", "Auto (on launch)"),
                    tr("手动检查", "Manual")
                ),
                selected = if (autoCheck) 0 else 1,
                onSelect = {
                    autoCheck = it == 0
                    AppPrefs.updateAutoCheck(autoCheck)
                }
            )
            Spacer(Modifier.height(9.dp))
            CardHint(
                tr(
                    "自动：每次启动在后台静默查一次，没网就不响。手动：只有点「检查更新」才联网。",
                    "Auto: one silent check per launch, skipped when offline. Manual: network only when you tap “Check”."
                )
            )

            Spacer(Modifier.height(14.dp))
            ThinLine()
            Spacer(Modifier.height(13.dp))
            Text(
                tr("更新源", "Update source"),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(9.dp))
            SourceRow(
                title = tr("自动（默认，按环境选择并允许回退）", "Auto (default: environment order with fallback)"),
                selected = source == "auto",
                onClick = {
                    source = "auto"
                    AppPrefs.updateUpdateSource("auto")
                }
            )
            Spacer(Modifier.height(8.dp))
            SourceRow(
                title = tr("Gitee（强制只用此源）", "Gitee (force this source only)"),
                selected = source == "gitee",
                onClick = {
                    source = "gitee"
                    AppPrefs.updateUpdateSource("gitee")
                }
            )
            Spacer(Modifier.height(8.dp))
            SourceRow(
                title = tr("CNB（强制只用此源）", "CNB (force this source only)"),
                selected = source == "cnb",
                onClick = {
                    source = "cnb"
                    AppPrefs.updateUpdateSource("cnb")
                }
            )
            Spacer(Modifier.height(8.dp))
            SourceRow(
                title = tr("AtomGit（强制只用此源）", "AtomGit (force this source only)"),
                selected = source == "atomgit",
                onClick = {
                    source = "atomgit"
                    AppPrefs.updateUpdateSource("atomgit")
                }
            )
            Spacer(Modifier.height(8.dp))
            SourceRow(
                title = tr("GitHub（强制只用此源）", "GitHub (force this source only)"),
                selected = source == "github",
                onClick = {
                    source = "github"
                    AppPrefs.updateUpdateSource("github")
                }
            )
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "自动：国内网络（中文系统或 UTC+8）按 Gitee → CNB → AtomGit → GitHub，海外网络按 GitHub → Gitee → CNB → AtomGit；每个源失败会先原地重试一次再换下一个。手动选 Gitee / CNB / AtomGit / GitHub 时，检查更新和下载安装包都强制只用所选源，失败不会自动换源。",
                    "Auto: in mainland-China environments (Chinese system or UTC+8) the order is Gitee → CNB → AtomGit → GitHub; overseas it is GitHub → Gitee → CNB → AtomGit. A failing source is retried once before moving on. Choosing Gitee / CNB / AtomGit / GitHub forces both update checks and APK downloads to use only that source, with no automatic fallback."
                )
            )

            Spacer(Modifier.height(14.dp))
            ThinLine()
            Spacer(Modifier.height(13.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("当前版本", "Current version") + " v" + AppVersion.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    CardHint(
                        tr(
                            "装新版直接覆盖，不用卸载。",
                            "New builds install over the old one."
                        )
                    )
                }
                Spacer(Modifier.width(8.dp))
                GhostButton(text = tr("检查更新", "Check"), onClick = onCheckUpdate, color = BrandBlue)
            }
        }

        CardGap(10)
        SoftCard {
            CardRow(
                title = tr("关于与开源信息", "About & open source"),
                subtitle = tr("协议、署名、权限与第三方组件", "Licence, credits, permissions, components"),
                onClick = onOpenAbout
            )
            Spacer(Modifier.height(12.dp))
            ThinLine()
            Spacer(Modifier.height(12.dp))
            CardRow(
                title = tr("查看日志", "View logs"),
                subtitle = tr(
                    "本次启动与 365 天内的记录；可复制、存 TXT、按范围删除。",
                    "This launch and the last 365 days — copy, save TXT, or clear a range."
                ),
                onClick = onOpenLogs
            )
            Spacer(Modifier.height(10.dp))
            CardHint(
                tr(
                    "日志只写在本机：不联网、不上传，也不申请存储权限。",
                    "Logs stay on this device: no network, no upload, no storage permission."
                )
            )
        }
    }

    if (showProfiles) {
        ProfileSheet(onClose = { showProfiles = false })
    }
}

// ---------------------------------------------------------------- 二级页

@Composable
private fun AboutPage() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showMoreRepos by remember { mutableStateOf(false) }

    fun fail(url: String) {
        clipboard.setText(AnnotatedString(url))
        Toast.makeText(
            ctx,
            tr("没能打开浏览器，链接已复制：$url", "Couldn't open a browser; link copied: $url"),
            Toast.LENGTH_LONG
        ).show()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 4.dp, bottom = 28.dp)
    ) {
        SoftCard {
            CardEyebrow(tr("这个应用是什么", "What this app is"))
            Spacer(Modifier.height(10.dp))
            Text(
                tr(
                    "一个只做一件事的小工具：按你设定的节奏（默认 2–30 秒随机），用无障碍手势替你从下往上滑一次；" +
                        "悬浮球点一下开始、再点一下停。它不读屏幕内容、不模拟点击按钮、不上传任何东西，" +
                        "唯一的联网是检查更新。",
                    "One small tool that does one thing: at the pace you set (2–30 s at random by default) it performs " +
                        "a swipe-up gesture for you. Tap the floating ball to start, tap again to stop. It does not read " +
                        "the screen, does not tap buttons, and uploads nothing; the only network use is the update check."
                ),
                fontSize = 12.5.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("署名", "Credits"))
            Spacer(Modifier.height(10.dp))
            CreditLine(tr("指导作者", "Advisor"), tr("项目创作时为初中生", "Was a junior high school student when this project was created"))
            CreditLine(tr("开发", "Developed by"), "豆包工作任务 × DeepSeek-V4.1-Flash")
            CreditLine(tr("模型", "Main model"), "DeepSeek-V4.1-Flash")
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("开源协议", "License"))
            Spacer(Modifier.height(10.dp))
            Text(
                "GNU AGPL-3.0-or-later",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(7.dp))
            CardHint(
                tr(
                    "允许商用与二次开发，但对外分发或商用前需要先向作者申请并取得批准；同时必须保留上面的署名、在程序里标注原项目地址；改过的版本要注明「非原作者发布」。" +
                        "另附 AGPL-3.0 第 7 条 (b) 项附加条款，详见仓库里的 ADDITIONAL-TERMS.md。",
                    "Commercial use and forks are allowed, but redistributing or shipping a build requires " +
                        "an application to the author and the author's approval. The credits above must stay, the original project URL " +
                        "must be visible in the app, and modified builds must say they are modified. Additional terms " +
                        "under AGPL-3.0 §7(b) are in ADDITIONAL-TERMS.md."
                )
            )
            Spacer(Modifier.height(14.dp))
            ThinLine()
            Spacer(Modifier.height(12.dp))
            CardEyebrow(tr("开源仓库", "Repositories"))
            Spacer(Modifier.height(6.dp))
            LinkRow(tr("官网（说明与截图）", "Official site"), siteUrl()) {
                if (!openUrlInBrowser(ctx, siteUrl())) fail(siteUrl())
            }
            LinkRow("GitHub", REPO_GITHUB) { if (!openUrlInBrowser(ctx, REPO_GITHUB)) fail(REPO_GITHUB) }
            LinkRow(tr("Gitee（国内镜像）", "Gitee (China mirror)"), REPO_GITEE) {
                if (!openUrlInBrowser(ctx, REPO_GITEE)) fail(REPO_GITEE)
            }
            MoreReposToggle(
                expanded = showMoreRepos,
                label = tr("更多平台（CNB、AtomGit）", "More platforms (CNB, AtomGit)"),
                onToggle = { showMoreRepos = !showMoreRepos }
            )
            if (showMoreRepos) {
                LinkRow(tr("CNB（国内镜像）", "CNB (China mirror)"), REPO_CNB) { if (!openUrlInBrowser(ctx, REPO_CNB)) fail(REPO_CNB) }
                LinkRow(tr("AtomGit（国内镜像）", "AtomGit (China mirror)"), REPO_ATOMGIT) { if (!openUrlInBrowser(ctx, REPO_ATOMGIT)) fail(REPO_ATOMGIT) }
            }
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("权限", "Permissions"))
            Spacer(Modifier.height(9.dp))
            CardHint(
                tr(
                    "无障碍服务：只用来画一条向上的滑动路径，不读屏幕、不点按钮。开启方式有三条：系统设置里手动开、手机装 Shizuku 一键开、电脑 ADB 开，三条写的是同一个系统开关。\n" +
                        "悬浮窗：只为把小球画在别的应用上面，不截屏、不录屏。\n" +
                        "网络：只在检查更新时读公开版本号；安装包只从 Gitee / CNB / AtomGit / GitHub 的官方发布地址下载。",
                    "Accessibility: only draws an upward swipe path; it never reads the screen or taps buttons. Three ways to turn it on — manually in Settings, one tap with Shizuku, or ADB from a computer; all three flip the same system switch.\n" +
                        "Overlay: only draws the ball above other apps; no screenshots, no screen recording.\n" +
                        "Network: reads a public version number during update checks only; downloads come only from " +
                        "official Gitee / CNB / AtomGit / GitHub release URLs."
                )
            )
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("第三方组件", "Third-party components"))
            Spacer(Modifier.height(9.dp))
            CardHint(
                tr(
                    "AndroidX、Jetpack Compose、Kotlin 标准库，均为 Apache License 2.0。" +
                        "没有广告、统计、崩溃上报 SDK，也没有原生库。完整清单见 NOTICE.md。",
                    "AndroidX, Jetpack Compose and the Kotlin standard library, all Apache License 2.0. " +
                        "No ads, analytics or crash-reporting SDKs, and no native libraries. Full list in NOTICE.md."
                )
            )
        }

        CardGap(10)
        ThanksBlock()

        CardGap(14)
        Text(
            tr("版本 v", "Version v") + AppVersion.name,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/** 赞赏码：白底本身是一张图，深浅色都放进同一张圆角白卡里，像一张贴纸 */
@Composable
private fun ThanksBlock() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    fun tip(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    // 8.0 / 9.0 没有相册写入权限，改用系统「保存到…」选择器，全程零权限
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        tip(
            if (ThanksQr.writeTo(ctx, uri)) tr("已保存", "Saved")
            else tr("保存失败，可以截屏后用微信提取文字", "Couldn't save — try a screenshot instead")
        )
    }

    fun saveQr() {
        if (saving) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!ThanksQr.canSaveToGallery()) {
            picker.launch(ThanksQr.FILE_NAME)
            return
        }
        saving = true
        scope.launch {
            val msg = try {
                val path = withContext(Dispatchers.IO) { ThanksQr.saveToGallery(ctx) }
                tr("已保存到相册：$path", "Saved to gallery: $path")
            } catch (e: Exception) {
                tr("保存失败，可以截屏后用微信提取文字", "Couldn't save — try a screenshot instead")
            }
            saving = false
            tip(msg)
        }
    }

    Column(Modifier.fillMaxWidth()) {
        SettingLabel(tr("如果这个应用帮到了你", "If this app helped you"))
        Text(
            tr(
                "本来就是顺手做的小工具，能派上用场就挺好。",
                "It began as a small side project, and I'm glad it's useful."
            ),
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // ---- 点 Star：不打赏也能帮上忙的那条路 ----
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    tr("给仓库点个 Star", "Star the repository"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    tr(
                        "不想花钱也没关系，点一颗 Star 就是最好的支持——别人搜得到，我才更有动力维护。" +
                            "四个仓库任选一个就行：GitHub 是主仓，Gitee、CNB、AtomGit 是国内镜像，访问快一些，代码完全一样。",
                        "No money needed — a star is the best support: it helps others find the project, " +
                            "and it keeps me motivated. Any of the four repositories works: GitHub is the main one; " +
                            "Gitee, CNB and AtomGit are China mirrors and load faster; the code is identical."
                    ),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(
                        "要是几个平台都用得上，每个平台各点一颗最省事也最管用：GitHub、Gitee、CNB、AtomGit 的 Star 各算各的，" +
                            "谁也替不了谁。国内的人多半在 Gitee、CNB、AtomGit 上搜，海外的人只翻 GitHub——" +
                            "你在四个平台都留一颗，这工具才更容易被下一个需要它的人找到。",
                        "If you use several of them, one star on each is the best help you can give: GitHub, Gitee, " +
                            "CNB and AtomGit count their stars separately, so none stands in for another. People in China " +
                            "mostly search Gitee, CNB and AtomGit; people elsewhere only look at GitHub — a star on all " +
                            "four is what makes this easy for the next person who needs it to find."
                    ),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val starTargets = listOf(
                    tr("去 GitHub 点 Star", "Star on GitHub") to REPO_GITHUB,
                    tr("去 Gitee 点 Star", "Star on Gitee") to REPO_GITEE,
                    tr("去 CNB 点 Star", "Star on CNB") to REPO_CNB,
                    tr("去 AtomGit 点 Star", "Star on AtomGit") to REPO_ATOMGIT
                )
                starTargets.chunked(2).forEach { pair ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        pair.forEach { (label, url) ->
                            TextButton(onClick = {
                                if (!openUrlInBrowser(ctx, url)) {
                                    clipboard.setText(AnnotatedString(url))
                                    Toast.makeText(
                                        ctx,
                                        tr("没能打开浏览器，链接已复制：$url", "No browser; link copied: $url"),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }) {
                                Text(label, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            tr(
                "国内用户：愿意的话可以请我喝杯奶茶，完全自愿，不打赏也一样免费、功能不缺。",
                "In China? You can buy me a milk tea if you feel like it — entirely optional; the app stays " +
                    "free and fully functional either way."
            ),
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(vertical = 12.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { saveQr() })
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.thanks_qr_only),
                contentDescription = tr("赞赏码", "Tip QR code"),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(302.dp)
                    .aspectRatio(950f / 505f)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tr(
                "“如果有帮助，可以请我喝杯奶茶”",
                "“If it helped, a cup of milk tea is welcome.”"
            ),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Text(
            tr(
                "微信扫码 · 金额随意 · 长按图片可保存",
                "Scan in WeChat · any amount · long-press to save"
            ),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(enabled = !saving, onClick = { saveQr() }) {
                Text(
                    if (saving) tr("保存中…", "Saving…") else tr("保存赞赏码", "Save the QR"),
                    fontSize = 12.sp
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 组件

@Composable
private fun SettingLabel(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun Hint(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(
        text,
        fontSize = 10.5.sp,
        lineHeight = 16.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
    )
}

@Composable
private fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(4.dp)) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .background(
                            if (on) MaterialTheme.colorScheme.surface else Color.Transparent,
                            RoundedCornerShape(9.dp)
                        )
                        .border(
                            width = if (on) 1.dp else 0.dp,
                            color = if (on) BrandBlue.copy(alpha = 0.55f) else Color.Transparent,
                            shape = RoundedCornerShape(9.dp)
                        )
                        .clickable { onSelect(i) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                desc,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
        )
    }
}

/** 滑动节奏一行：左边标题，右边当前摘要 + 箭头，点一下进节奏对话框 */
@Composable
private fun PaceRow(summary: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BrandBlue.copy(alpha = 0.06f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                tr("每一次间隔", "Interval"),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                summary,
                fontSize = 12.sp,
                color = BrandBlue
            )
        }
        Text("›", fontSize = 16.sp, color = BrandBlue.copy(alpha = 0.7f))
    }
}

@Composable
private fun SourceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (selected) BrandBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant,
                shape
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) BrandBlue else Color.Transparent,
                shape = shape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(18.dp)
                .border(
                    1.5.dp,
                    if (selected) BrandBlue else MaterialTheme.colorScheme.outline,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(BrandBlue, CircleShape)
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Text(
            title,
            fontSize = 13.5.sp,
            color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CreditLine(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp)
        )
        Text(
            value,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LinkRow(label: String, url: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                url,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "↗",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun MoreReposToggle(expanded: Boolean, label: String, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle() }
            .padding(vertical = 9.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            if (expanded) tr("收起 ▲", "Hide ▲") else tr("展开 ▼", "Show ▼"),
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DividerLine() {
    Surface(
        Modifier
            .fillMaxWidth()
            .height(1.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    ) {}
}


