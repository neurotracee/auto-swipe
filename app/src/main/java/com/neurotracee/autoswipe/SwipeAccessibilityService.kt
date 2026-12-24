package com.neurotracee.autoswipe

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 自动上滑的核心。
 *
 * 只做一件事：按用户选好的节奏（固定秒数，或在区间里随机），在屏幕上模拟一次「从下往上滑」。
 * 手势是标准 AccessibilityService.dispatchGesture，不点击、不读取屏幕内容、
 * 不碰输入框，也不联网。
 *
 * 轨迹按真人的样子生成：起点与终点每次都小幅漂移，路径带轻微横向弯曲与抖动，
 * 并且拆成「起步慢 → 中间快 → 收尾缓」三段不同速度（用 willContinue 连续笔画实现，
 * 手指全程不抬起）。漂移幅度被压得很小，纵向始终单调向上，保证一定滑得上去。
 *
 * 生命周期完全由系统管：用户在系统设置里打开「自动滑屏器」后，系统绑定这个服务；
 * 关掉开关或服务被系统回收时，循环、悬浮球、状态一并收干净。
 *
 * 循环本身的开关来自悬浮球：点一下开始，再点一下停止（见 [toggleLoop]）。
 */
class SwipeAccessibilityService : AccessibilityService() {

    companion object {
        /** 界面上要「现在有没有连上」时读这个；null 表示还没连上 */
        @Volatile
        var instance: SwipeAccessibilityService? = null
            private set

        /** 点小球后到第一次上滑之间的固定等待：留出切回视频 App 的时间 */
        const val FIRST_DELAY_MS = 1_500L

        /**
         * 出厂默认的随机区间：2–30 秒。
         * 用户可以在首次启动的引导里改，也可以在设置里随时换（见 [AppPrefs.gapMode]）。
         */
        const val DEFAULT_MIN_GAP_SEC = 2
        const val DEFAULT_MAX_GAP_SEC = 30

        /** 一次上滑的总时长范围：慢一点更像手指，太快会被识别成甩动 */
        private const val SWIPE_MS_MIN = 380L
        private const val SWIPE_MS_MAX = 640L

        /** 三段速度的时间分配：起步占 42%，中间 36%，收尾 22% */
        private const val SEG1_SHARE = 0.42f
        private const val SEG2_SHARE = 0.36f

        /**
         * 系统里「自动滑屏器」的开关是否真的打开。
         * 不依赖服务实例：应用冷启动、服务还没回调时也能正确显示状态。
         */
        fun isEnabled(ctx: Context): Boolean {
            val expected = ctx.packageName + "/" + SwipeAccessibilityService::class.java.name
            val flat = try {
                Settings.Secure.getString(
                    ctx.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ).orEmpty()
            } catch (e: Exception) {
                return false
            }
            return flat.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        /** 悬浮窗权限是否已授予 */
        fun canOverlay(ctx: Context): Boolean = try {
            Settings.canDrawOverlays(ctx)
        } catch (e: Exception) {
            false
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var loop = false
    private var count = 0
    private var nextAt = 0L
    private var screenReceiver: BroadcastReceiver? = null

    /** 本次运行的限时 / 限次（0 表示不限），开始跑的时候从偏好里拷一份 */
    private var runLimitSec = 0
    private var runLimitSwipes = 0
    private var runStartAt = 0L

    // ------------------------------------------------------------ 生命周期

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AppState.serviceEnabled = true
        registerScreenOff()
        val dm = resources.displayMetrics
        LogBook.ev("无障碍", "服务连接", "屏幕=" + dm.widthPixels + "×" + dm.heightPixels +
            " dpi=" + dm.densityDpi, LogBook.Outcome.OK, "已注册息屏监听，状态置为已开启",
            context = "上次小球开关=" + AppPrefs.ballVisible)
        // 小球由独立的 BallService 托管：上次开着就恢复，这里只负责把它拉起来
        if (AppPrefs.ballVisible) BallService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不需要任何屏幕内容：这里刻意什么都不做
    }

    /**
     * 音量键强制停止：跑着的时候按一下音量加或音量减，立刻停。
     * 只认「按下」这一下，抬起不管；没在跑的时候完全放行，音量调节照常。
     * 需要无障碍配置里声明 canRequestFilterKeyEvents + flagRequestFilterKeyEvents，
     * 否则系统根本不会把这些按键送到这里。
     */
    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val e = event ?: return false
        if (!AppPrefs.volumeKeyStop) return false
        val isVolume = e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            e.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (!isVolume || e.action != KeyEvent.ACTION_DOWN) return false
        if (!loop) return false
        LogBook.ev("翻页", "音量键停止", "按键=" + if (e.keyCode == KeyEvent.KEYCODE_VOLUME_UP) "音量+" else "音量-",
            LogBook.Outcome.OK, "已拦下这一次按键，循环停止")
        stopWithReason(
            com.neurotracee.autoswipe.ui.tr("已按音量键停止", "Stopped by volume key"),
            "Stopped by volume key"
        )
        return true
    }

    override fun onInterrupt() {
        LogBook.ev("无障碍", "服务被系统中断", outcome = LogBook.Outcome.INCOMPLETE,
            result = "收到 onInterrupt，正在停止循环")
        stop("系统中断")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        LogBook.ev("无障碍", "服务断开", outcome = LogBook.Outcome.INCOMPLETE,
            result = "系统解绑服务，循环与小球状态归零", context = "onUnbind")
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        LogBook.ev("无障碍", "服务销毁", outcome = LogBook.Outcome.INCOMPLETE,
            result = "onDestroy，清理监听与状态")
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        stop()
        AppState.running = false
        AppState.leftSeconds = 0
        unregisterScreenOff()
        instance = null
        AppState.serviceEnabled = false
    }

    /** 息屏时先停下：屏幕黑着滑也没意义，还会白耗电 */
    private fun registerScreenOff() {
        if (screenReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                // 设置里可以关掉这一条：关掉之后息屏也继续按节奏滑
                if (intent?.action == Intent.ACTION_SCREEN_OFF && AppPrefs.pauseOnScreenOff) stop()
            }
        }
        screenReceiver = r
        try {
            ContextCompat.registerReceiver(
                this, r, IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            screenReceiver = null
        }
    }

    private fun unregisterScreenOff() {
        screenReceiver?.let {
            runCatching { unregisterReceiver(it) }
        }
        screenReceiver = null
    }

    // ------------------------------------------------------------ 循环

    /** 点悬浮球的唯一分支：跑着就停，停着就跑 */
    fun toggleLoop() {
        if (loop) stop("悬浮球点击切换") else start()
    }

    fun start(): Boolean {
        if (loop) {
            LogBook.ev("翻页", "重复开启", outcome = LogBook.Outcome.CANCEL,
                result = "已在运行，本次不做处理", context = "count=$count")
            return true
        }
        loop = true
        count = 0
        // 自定义顺序从头走，不接着上一轮的进度
        seqStep = 0
        AppState.running = true
        AppState.swipeCount = 0
        AppState.lastGapSeconds = 0
        BallService.instance?.setRunning(true)

        // 限时 / 限次在「开始」这一刻快照，跑到一半改设置不影响本轮
        runLimitSec = AppPrefs.limitSec.coerceIn(0, AppPrefs.MAX_LIMIT_SEC)
        runLimitSwipes = AppPrefs.limitSwipes.coerceIn(0, AppPrefs.MAX_LIMIT_SWIPES)
        runStartAt = SystemClock.uptimeMillis()
        AppState.limitLeftSeconds = if (runLimitSec > 0) runLimitSec else -1
        AppState.swipesLeft = if (runLimitSwipes > 0) runLimitSwipes else -1

        LogBook.ev(
            "翻页", "进入循环",
            "来源=" + AppPrefs.pathSource + " 方向=" + AppPrefs.direction +
                " 速度=" + AppPrefs.speedSummary() + " 节奏=" + AppPrefs.gapSummaryLog() +
                " 限时=" + runLimitSec + "s 限次=" + runLimitSwipes,
            LogBook.Outcome.OK, "已排入首拍，1.5 秒后执行"
        )

        nextAt = SystemClock.uptimeMillis() + FIRST_DELAY_MS
        handler.post(ticker)
        handler.postDelayed(swiper, FIRST_DELAY_MS)
        return true
    }

    fun stop(reason: String = "未注明") {
        // 手指若正按在屏幕上滑到一半，立即停止并抬指收尾，不等回调超时（最多拖 1~3 秒）
        handler.removeCallbacks(watchdog)
        if (plan != null) abortGesture(fromStop = true)
        if (!loop) {
            AppState.running = false
            AppState.leftSeconds = 0
            AppState.limitLeftSeconds = -1
            AppState.swipesLeft = -1
            BallService.instance?.setRunning(false)
            if (reason != "未注明") {
                LogBook.ev("翻页", "停止循环", "原因=" + reason, LogBook.Outcome.CANCEL,
                    "本就没在跑，仅同步状态", context = "count=$count")
            }
            return
        }
        loop = false
        handler.removeCallbacks(swiper)
        handler.removeCallbacks(ticker)
        AppState.running = false
        AppState.leftSeconds = 0
        AppState.limitLeftSeconds = -1
        AppState.swipesLeft = -1
        BallService.instance?.setRunning(false)
        val elapsed = (SystemClock.uptimeMillis() - runStartAt) / 1000
        LogBook.ev("翻页", "停止循环", "原因=" + reason, LogBook.Outcome.OK,
            "共滑 $count 页，运行 ${elapsed}s")
    }

    /** 每 0.5 秒刷新一次「下次还有几秒」，只为界面好看，不参与调度 */
    private val ticker = object : Runnable {
        override fun run() {
            if (!loop) return
            val left = nextAt - SystemClock.uptimeMillis()
            AppState.leftSeconds = ((left + 999) / 1000).toInt().coerceAtLeast(0)
            AppState.limitLeftSeconds = if (runLimitSec > 0) {
                val rest = runLimitSec * 1000L - (SystemClock.uptimeMillis() - runStartAt)
                ((rest + 999) / 1000).toInt().coerceAtLeast(0)
            } else -1
            handler.postDelayed(this, 500)
        }
    }

    /** 真正的节拍：滑一次 → 取一个新的随机间隔 → 再排下一次 */
    private val swiper = object : Runnable {
        override fun run() {
            if (!loop) return
            // 限次到点：先停，再提示，避免多滑一页
            if (runLimitSwipes > 0 && count >= runLimitSwipes) {
                stopWithReason(
                    "已到设定的 $runLimitSwipes 次，自动停下",
                    "Stopped after $runLimitSwipes swipes"
                )
                return
            }
            // 限时到点同理
            if (runLimitSec > 0 && SystemClock.uptimeMillis() - runStartAt >= runLimitSec * 1000L) {
                stopWithReason(
                    "已跑满设定时长，自动停下",
                    "Stopped after the set duration"
                )
                return
            }
            val res = swipeOnce()
            // swipeOnce 内部若已调 stop（如无障碍被关），这里直接收工，不再改状态或排下一拍
            if (!loop) return
            when (res) {
                SwipeResult.OK -> {
                    count++
                    AppState.swipeCount = count
                    if (runLimitSwipes > 0) AppState.swipesLeft = (runLimitSwipes - count).coerceAtLeast(0)
                }
                // 跳过与失败的具体原因 swipeOnce 已各写一条准确日志，这里不再重复刷「未受理」
                SwipeResult.SKIPPED_BUSY, SwipeResult.FAILED -> Unit
            }
            val gap = randomGap()
            AppState.lastGapSeconds = (gap / 1000).toInt()
            nextAt = SystemClock.uptimeMillis() + gap
            handler.postDelayed(this, gap)
        }
    }

    private fun stopWithReason(zh: String, en: String) {
        stop("限额触发：" + zh)
        toast(if (AppPrefs.lang == "en") en else zh)
    }

    /**
     * 下一个间隔，按用户选的节奏来：
     * - fixed：固定秒数，每次一样；
     * - random：在 [AppPrefs.gapMinSec]–[AppPrefs.gapMaxSec] 之间随机（含两端，毫秒级）。
     * 上下限在设置里已经夹过，这里再兜一次底，避免存进历史偏好里的旧值越界。
     */
    private fun randomGap(): Long {
        val minSec = AppPrefs.gapMinSec.coerceIn(AppPrefs.MIN_GAP_SEC, AppPrefs.MAX_GAP_SEC)
        val maxSec = AppPrefs.gapMaxSec.coerceIn(minSec, AppPrefs.MAX_GAP_SEC)
        return if (AppPrefs.gapMode == "fixed") {
            AppPrefs.gapFixedSec.coerceIn(AppPrefs.MIN_GAP_SEC, AppPrefs.MAX_GAP_SEC) * 1000L
        } else {
            if (maxSec <= minSec) minSec * 1000L
            else Random.nextLong(minSec * 1000L, maxSec * 1000L + 1)
        }
    }

    /**
     * 一次上滑手势。
     *
     * 轨迹不是固定直线：起点在横向 40%–60%、纵向 73.5%–80% 的带状区域里随机落点，
     * 终点在 27.5%–34.5% 之间，起止横向差最多 5% 屏宽；路径带一点 S 形弯曲和
     * 0.2%–0.5% 屏宽的细波动。幅度都压在很小的范围里，纵向始终单调向上——
     * 宁可少漂一点，也不能漂到侧边栏或导航条上导致滑不上去。
     *
     * 速度也不是匀速：整条轨迹切成「起步（30% 距离 / 42% 时间）、主体（50% / 36%）、
     * 收尾（20% / 22%）」三段，用 willContinue 连续笔画串起来，手指全程不抬起，
     * 所以看起来是先慢、中间快、末尾缓，而不是机器那样一口气匀速推上去。
     *
     * 返回值区分「已派发」「上一拍没走完跳过」「派发失败」，调用方不再把所有非成功都记成「未受理」。
     */
    private enum class SwipeResult { OK, SKIPPED_BUSY, FAILED }

    private fun swipeOnce(): SwipeResult {
        if (!isEnabled(this)) {
            // 用户在系统里把开关关掉了，循环没有意义
            LogBook.ev("翻页", "滑动被拦下", outcome = LogBook.Outcome.DENY,
                result = "系统里无障碍开关已关，循环自动停止", context = "isEnabled=false")
            stop("无障碍被关闭")
            return SwipeResult.FAILED
        }
        val (w, h) = screenSize()
        if (w <= 0f || h <= 0f) {
            LogBook.ev("翻页", "滑动被跳过", "屏幕=" + w + "×" + h, LogBook.Outcome.ERROR,
                "取不到有效屏幕尺寸")
            return SwipeResult.FAILED
        }
        // 上一次手势还没走完：这一拍跳过，避免两条轨迹叠在一起
        if (plan != null) {
            LogBook.ev("翻页", "滑动被跳过", outcome = LogBook.Outcome.INCOMPLETE,
                result = "上一拍手势还没走完，避免两条轨迹叠加", context = "第 " + (count + 1) + " 次")
            return SwipeResult.SKIPPED_BUSY
        }

        val p = buildPlan(w, h)
        plan = p
        segIndex = 0
        if (!dispatchSegment(0)) {
            plan = null
            lastStroke = null
            LogBook.ev("翻页", "手势派发失败", lastPlanDesc, LogBook.Outcome.ERROR,
                "dispatchGesture 返回 false，本拍放弃", context = "第 " + (count + 1) + " 次")
            return SwipeResult.FAILED
        }
        // 自定义顺序只在第 0 段真正派发成功后才前进：派发失败不白跳一步
        val seqActive = AppPrefs.pathSource == "sequence" && AppPrefs.seqOn && AppPrefs.seqDigits.isNotEmpty()
        if (seqActive) seqStep++
        LogBook.ev("翻页", "执行滑动", lastPlanDesc + " 时长=" + p.totalMs + "ms",
            LogBook.Outcome.OK, "第 " + (count + 1) + " 次，手势已派发")
        // 兜底：万一某一拍的回调没回来，别让手指一直按在屏幕上
        handler.postDelayed(watchdog, p.totalMs + 900L)
        return SwipeResult.OK
    }

    // ------------------------------------------------------------ 手势轨迹

    private data class Seg(val path: Path, val ms: Long, val endX: Float, val endY: Float)
    private data class Plan(val segs: List<Seg>, val totalMs: Long)

    private var plan: Plan? = null
    private var segIndex = 0

    /** 自定义顺序走到第几步（每次 start 归零） */
    private var seqStep = 0

    /** 上一段的笔画对象：继续笔画必须由它派生（continueStroke 是实例方法） */
    private var lastStroke: GestureDescription.StrokeDescription? = null

    /** 回调超时兜底：抬手，别把手指留在屏幕上 */
    private val watchdog = Runnable { abortGesture() }

    /** 取这一方向下用户录过的轨迹；没有就返回 null，回落到系统默认轨迹 */
    private fun recordedFor(dir: String): List<PathCodec.PT>? {
        val all = PathCodec.decode(AppPrefs.recordedPaths)
        val same = all.filter { it.dir == dir }
        return (same.ifEmpty { emptyList() }).randomOrNull()?.pts
    }

    /**
     * 决定这一拍按什么滑：
     * - 系统默认：按当前方向生成；
     * - 我录的轨迹：按当前方向挑一条录过的，没有就用系统默认；
     * - 自定义顺序：按 1/2/3/4 依次走，每步可以是录制的或系统默认。
     */
    private fun buildPlan(w: Float, h: Float): Plan {
        val seqActive = AppPrefs.seqOn && AppPrefs.seqDigits.isNotEmpty()
        val source = AppPrefs.pathSource

        if (source == "sequence" && seqActive) {
            val digits = AppPrefs.seqDigits
            val idx = seqStep % digits.length
            val dir = AppPrefs.dirOfDigit(digits[idx])
            val manual = AppPrefs.seqModes.getOrNull(idx) == 'm'
            val rec = if (manual) recordedFor(dir) else null
            lastPlanDesc = "来源=自定义顺序 第" + (idx + 1) + "/" + digits.length + "步 方向=" +
                PathCodec.dirLabelZh(dir) + " 轨迹=" + (if (rec != null) "我录的" else "系统默认") +
                (if (manual && rec == null) "（该方向没录制，已回退）" else "")
            if (rec != null) return buildRecordedPlan(w, h, rec)
            return buildDefaultPlan(w, h, dir)
        }

        if (source == "manual") {
            val dir = AppPrefs.direction
            val rec = recordedFor(dir)
            lastPlanDesc = "来源=我录的 方向=" + PathCodec.dirLabelZh(dir) + " 轨迹=" +
                (if (rec != null) "我录的" else "系统默认（该方向没录制，已回退）")
            if (rec != null) return buildRecordedPlan(w, h, rec)
            return buildDefaultPlan(w, h, dir)
        }

        lastPlanDesc = "来源=系统默认 方向=" + PathCodec.dirLabelZh(AppPrefs.direction)
        return buildDefaultPlan(w, h, AppPrefs.direction)
    }

    /** 这一拍用了什么来源/方向/轨迹，写日志和排查都用它 */
    private var lastPlanDesc = ""

    /**
     * 把基础时长按用户设的速度倍率缩放：1.0 原速，0.5 慢一倍，2.0 快一倍。
     * 随机档时每一下都重新抽一次，节奏才有变化。
     * 结果夹在 60–2400ms：太快会被系统当成甩动或直接丢弃，太慢像手指卡住。
     * 60ms 是给 15× 留的下限，再快没有意义。
     */
    private fun speedAdjusted(ms: Long): Long {
        val speed = AppPrefs.currentSpeed().coerceIn(AppPrefs.MIN_SPEED, AppPrefs.MAX_SPEED)
        return (ms / speed).toLong().coerceIn(60L, 2400L)
    }

    /** 系统默认轨迹：按方向生成一条「像手指」的线，再按速度切三段 */    private fun buildDefaultPlan(w: Float, h: Float, dir: String): Plan {
        val vertical = dir == "up" || dir == "down"
        val lateralSize = if (vertical) w else h

        val startX: Float
        val startY: Float
        val endX: Float
        val endY: Float
        when (dir) {
            // 向下：起点在上 20%–26.5%，终点落在 65.5%–72.5%
            "down" -> {
                startX = w * (0.40f + Random.nextFloat() * 0.20f)
                endX = startX + w * (Random.nextFloat() - 0.5f) * 0.05f
                startY = h * (0.20f + Random.nextFloat() * 0.065f)
                endY = h * (0.655f + Random.nextFloat() * 0.070f)
            }
            // 向左：横向阅读器、横向列表用，纵向落在屏幕中线附近
            "left" -> {
                startY = h * (0.45f + Random.nextFloat() * 0.10f)
                endY = startY + h * (Random.nextFloat() - 0.5f) * 0.05f
                startX = w * (0.78f + Random.nextFloat() * 0.07f)
                endX = w * (0.15f + Random.nextFloat() * 0.07f)
            }
            "right" -> {
                startY = h * (0.45f + Random.nextFloat() * 0.10f)
                endY = startY + h * (Random.nextFloat() - 0.5f) * 0.05f
                startX = w * (0.15f + Random.nextFloat() * 0.07f)
                endX = w * (0.78f + Random.nextFloat() * 0.07f)
            }
            // 默认向上：短视频 / 信息流最自然的翻页方向
            else -> {
                startX = w * (0.40f + Random.nextFloat() * 0.20f)          // 40%–60%
                endX = startX + w * (Random.nextFloat() - 0.5f) * 0.05f    // 起止横向差 ≤5% 宽
                startY = h * (0.735f + Random.nextFloat() * 0.065f)        // 73.5%–80%
                endY = h * (0.275f + Random.nextFloat() * 0.070f)          // 27.5%–34.5%
            }
        }

        val amp = lateralSize * (0.006f + Random.nextFloat() * 0.010f)   // 弯曲 0.6%–1.6%
        val micro = lateralSize * (0.002f + Random.nextFloat() * 0.005f) // 细波动 0.2%–0.7%
        val bend = (Random.nextFloat() - 0.5f) * 1.2f                    // 弯曲方向、强弱
        val total = speedAdjusted(Random.nextLong(SWIPE_MS_MIN, SWIPE_MS_MAX + 1))

        val n = 30
        val xs = FloatArray(n + 1)
        val ys = FloatArray(n + 1)
        for (i in 0..n) {
            val t = i.toFloat() / n
            // 主轴严格单调，保证一定从起点滑到终点，不会滑到一半折回来
            xs[i] = startX + (endX - startX) * t
            ys[i] = startY + (endY - startY) * t
            val sway = amp * sin(PI * t.toDouble()).toFloat() * bend
            val wiggle = micro * sin(PI * (2.1 * t + 0.35)).toFloat()
            // 摆动加在垂直于运动方向的那一根轴上
            if (vertical) xs[i] += sway + wiggle else ys[i] += sway + wiggle
        }

        return planFromPoints(xs, ys, total)
    }

    /** 把一串点按「起步 30% / 主体 50% / 收尾 20%」切三段，时间 42% / 36% / 22% */
    private fun planFromPoints(xs: FloatArray, ys: FloatArray, total: Long): Plan {
        val n = xs.size - 1
        val cut1 = (n * 0.30f).toInt().coerceIn(1, n - 1)
        val cut2 = (n * 0.80f).toInt().coerceIn(cut1 + 1, n - 1)

        fun subPath(from: Int, to: Int): Path = Path().apply {
            moveTo(xs[from], ys[from])
            for (i in from + 1..to) lineTo(xs[i], ys[i])
        }

        val ms1 = (total * SEG1_SHARE).toLong().coerceAtLeast(90L)
        val ms2 = (total * SEG2_SHARE).toLong().coerceAtLeast(70L)
        val ms3 = (total - ms1 - ms2).coerceAtLeast(60L)
        return Plan(
            listOf(
                Seg(subPath(0, cut1), ms1, xs[cut1], ys[cut1]),
                Seg(subPath(cut1, cut2), ms2, xs[cut2], ys[cut2]),
                Seg(subPath(cut2, n), ms3, xs[n], ys[n])
            ),
            ms1 + ms2 + ms3
        )
    }

    /**
     * 按用户录制的轨迹回放。
     *
     * 录的时候 x、y 分别按白板宽、高归一化，所以这里必须先按白板的宽高比
     * （[AppPrefs.pathAspect]）等比放大，横竖用同一个缩放——否则一条轻微左弯的线
     * 会被拉成大弧。整体再缩放 0.96–1.04、平移 ±0.35% 屏宽、叠 0.15% 级微抖。
     */
    private fun buildRecordedPlan(w: Float, h: Float, path: List<PathCodec.PT>): Plan {
        val pts = PathCodec.simplify(path, 36)
        if (pts.size < 2) return buildDefaultPlan(w, h, AppPrefs.direction)
        // 抖动开关：开着才做整体缩放、起止点平移和逐点微抖；关掉就是逐点复刻
        val jitter = AppPrefs.pathJitter
        val k = if (jitter) 0.96f + Random.nextFloat() * 0.08f else 1f
        val aspect = AppPrefs.pathAspect.coerceIn(0.3f, 5f)
        // 等比缩放：宽度优先，太高就按高度收一点，保证整条轨迹都在屏内
        val s = minOf(w, h * 0.98f / aspect) * k
        val strokeH = s * aspect
        val ox = (w - s) / 2f + if (jitter) (Random.nextFloat() - 0.5f) * w * 0.007f else 0f
        val oy = ((h - strokeH) / 2f).coerceAtLeast(0f) +
            if (jitter) (Random.nextFloat() - 0.5f) * h * 0.006f else 0f
        val jx = if (jitter) w * 0.0015f else 0f
        val jy = if (jitter) h * 0.0015f else 0f
        val xs = FloatArray(pts.size)
        val ys = FloatArray(pts.size)
        for (i in pts.indices) {
            xs[i] = ox + pts[i].x * s + (Random.nextFloat() - 0.5f) * jx
            ys[i] = oy + pts[i].y * s + (Random.nextFloat() - 0.5f) * jy
        }
        // 时间按用户录制时的手速走：拿从按下到抬手的总时长，收敛到可用区间并按速度倍率缩放。
        // 段内各小段仍按录制时的相对耗时分配（停顿久的那段就滑得慢），保留快慢分布。
        val ts = pts.map { it.t }
        val span = (ts.last() - ts.first()).coerceAtLeast(0L)
        val base = if (span > 0L) span else (PathCodec.durationMs(pts).takeIf { it > 0L } ?: 520L)
        val total = if (jitter) (base * (0.92f + Random.nextFloat() * 0.16f)).toLong() else base
        val totalClamped = speedAdjusted(total.coerceIn(260L, 1200L))
        val layout = PathCodec.segmentRecorded(ts, totalClamped, minSegMs = 40L, maxSegs = 6)
        val segs = ArrayList<Seg>(layout.size)
        for (j in layout.indices) {
            val from = layout[j].first
            val to = if (j + 1 < layout.size) layout[j + 1].first else xs.size - 1
            val p = Path().apply {
                moveTo(xs[from], ys[from])
                for (i in from + 1..to) lineTo(xs[i], ys[i])
            }
            segs.add(Seg(p, layout[j].second, xs[to], ys[to]))
        }
        return Plan(segs, segs.sumOf { it.ms })
    }
    /**
     * 派发第 [i] 段。
     * 第一段是新的按下（StrokeDescription），后面两段用 continueStroke 接着上一段走，
     * 手指不抬起，所以是一整次滑动而不是三次。
     */
    private fun dispatchSegment(i: Int): Boolean {
        val p = plan ?: return false
        if (i !in p.segs.indices) return false
        val seg = p.segs[i]
        val more = i < p.segs.size - 1
        val stroke = if (i == 0) {
            GestureDescription.StrokeDescription(seg.path, 0, seg.ms, more)
        } else {
            val prev = lastStroke ?: return false
            prev.continueStroke(seg.path, 0, seg.ms, more)
        }
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val cb = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                // 只认当前这一段的结果，旧回调直接忽略
                if (i != segIndex || plan == null) return
                val size = plan?.segs?.size ?: return
                if (i + 1 < size) {
                    segIndex = i + 1
                    if (!dispatchSegment(i + 1)) abortGesture()
                } else {
                    finishGesture()
                }
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (i == segIndex) {
                    LogBook.ev("翻页", "手势被系统取消", lastPlanDesc + " 段=" + (i + 1) + "/" + p.segs.size,
                        LogBook.Outcome.ERROR, "onCancelled 回调，正在抬指收尾")
                    abortGesture()
                }
            }
        }

        return runCatching { dispatchGesture(gesture, cb, handler) }.getOrDefault(false).also { ok ->
            if (ok) {
                // 只有真正派发成功才把它记为 lastStroke，失败时不污染 continueStroke 的前一段
                lastStroke = stroke
            } else {
                LogBook.ev("翻页", "派发段落失败", "段=" + (i + 1) + "/" + p.segs.size + " 时长=" + seg.ms + "ms",
                    LogBook.Outcome.ERROR, "dispatchGesture 抛异常或返回 false")
            }
        }
    }

    private fun finishGesture() {
        plan = null
        segIndex = 0
        lastStroke = null
        handler.removeCallbacks(watchdog)
    }

    /** 中断时把手指抬起来：从上一段派生一个 1px 的收尾笔画，不会留下按住的指针，也不会变成一次点击 */
    private fun abortGesture(fromStop: Boolean = false) {
        val p = plan ?: return
        if (fromStop) {
            LogBook.ev("翻页", "停止时主动抬指", lastPlanDesc + " 段=" + (segIndex + 1) + "/" + p.segs.size,
                LogBook.Outcome.CANCEL, "循环停止，立即结束未完成的手势")
        } else {
            LogBook.ev("翻页", "手势异常中断", lastPlanDesc + " 段=" + (segIndex + 1) + "/" + p.segs.size,
                LogBook.Outcome.ERROR, "回调超时或派发失败，抬指收尾",
                error = "watchdog/abort")
        }
        val idx = (segIndex - 1).coerceAtLeast(0)
        val seg = p.segs.getOrNull(idx)
        val prev = lastStroke
        finishGesture()
        if (seg == null || prev == null) return
        val liftPath = Path().apply {
            moveTo(seg.endX, seg.endY)
            lineTo(seg.endX, seg.endY - 1f)
        }
        val lift = GestureDescription.Builder()
            .addStroke(prev.continueStroke(liftPath, 0, 50L, false))
            .build()
        runCatching { dispatchGesture(lift, null, null) }
    }

    /** 真实屏幕尺寸（含状态栏与导航栏），不同机型上都能滑到该到的高度 */
    private fun screenSize(): Pair<Float, Float> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width().toFloat() to b.height().toFloat()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels.toFloat() to dm.heightPixels.toFloat()
        }
    }

    private fun toast(text: String) {
        runCatching { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
    }
}
