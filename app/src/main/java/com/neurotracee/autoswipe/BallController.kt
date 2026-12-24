package com.neurotracee.autoswipe

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 悬浮球的挂载、拖动，以及「跑起来就缩成小点、点一下再弹回来」。
 *
 * 窗口类型用 TYPE_APPLICATION_OVERLAY（Android 8 起）——所以必须先拿到
 * SYSTEM_ALERT_WINDOW 权限，否则 addView 会抛 BadTokenException，这里统一吞掉
 * 并返回 false，由界面引导用户去授权。
 *
 * 两层尺寸：
 *   · 大球 58dp：能看清 ▶ / ⏸，也是拖动、点击的范围
 *   · 小点 32dp：开始跑之后静置若干秒就缩到这么小，够小不挡画面，又不至于找不着
 * 缩放就是老实缩：以原中心为锚点改窗口宽高，一条平缓曲线走完，不晃、不压扁、不回弹。
 */
class BallController(
    private val ctx: Context,
    private val onTap: () -> Unit
) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = ctx.resources.displayMetrics.density
    private val bigPx = (58 * density).toInt()
    private val dotPx = (32 * density).toInt()
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val view = BallView(ctx)

    private var params: WindowManager.LayoutParams? = null
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false
    /** 本次长按已触发过非小点的动作（含只弹提示/菜单没弹出），松手不再当点击开关循环 */
    private var longPressConsumed = false

    /** 按下时刻，用来区分「点一下」和「长按开环形菜单」 */
    private var downAt = 0L

    /** 长按门槛：500ms，和系统 LongPress 一致，太短会和拖动抢 */
    private val longPressMs = 500L

    /** 按住到点就弹环形菜单；手指一动（判成拖动）就撤掉这个任务 */
    private val longPressTask = Runnable { beginRadial() }

    /** 弹出的环形场景菜单；非空期间手指的移动/抬起都归它处理，球不再跟着走 */
    private var radial: RadialMenu? = null

    /** 1 = 大球，0 = 小点；动画期间取中间值 */
    private var frac = 1f
    private var anim: ValueAnimator? = null
    private var running = false
    private var ripple: RippleView? = null

    private val handler = Handler(Looper.getMainLooper())
    private val collapseTask = Runnable { if (running) collapse() }

    val collapsed: Boolean get() = frac < 0.5f

    fun show(): Boolean {
        if (params != null) return true
        val p = WindowManager.LayoutParams(
            bigPx,
            bigPx,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val (sw, sh) = screenSize()
        val defX = sw - bigPx - (10 * density).toInt()
        val defY = (sh * 0.66f).toInt()
        p.x = clamp(if (AppPrefs.ballX >= 0) AppPrefs.ballX else defX, 0, sw - bigPx)
        p.y = clamp(if (AppPrefs.ballY >= 0) AppPrefs.ballY else defY, 0, sh - bigPx)

        view.setOnTouchListener { _, event -> handleTouch(event) }
        return try {
            wm.addView(view, p)
            params = p
            frac = 1f
            view.setShape(1f)
            true
        } catch (e: Exception) {
            // 没有悬浮窗权限 / 系统不允许：交给界面提示，不在后台反复重试
            false
        }
    }

    fun hide() {
        cancelAutoCollapse()
        handler.removeCallbacks(longPressTask)
        longPressConsumed = false
        dragging = false
        radial?.dismiss()
        radial = null
        anim?.cancel()
        ripple?.let {
            it.stop()
            runCatching { wm.removeView(it) }
            ripple = null
        }
        if (params == null) return
        runCatching { wm.removeView(view) }
        params = null
    }

    fun setRunning(v: Boolean) {
        val was = running
        running = v
        view.setRunning(v)
        // 从「没跑」切到「跑起来」的这一刻，从球心散一圈水波，和演示动画一致
        if (v && !was) showRipple()
        if (v) scheduleAutoCollapse() else {
            cancelAutoCollapse()
            // 停下来就把球弹回大球，用户一眼能看到「已停」
            if (collapsed) expand()
        }
    }

    /** 在球心位置叠一个小窗口画水波纹，动画结束自动摘除，不挡触摸 */
    private fun showRipple() {
        val p = params ?: return
        val cx = p.x + p.width / 2
        val cy = p.y + p.height / 2
        val size = (120 * density).toInt()
        val lp = WindowManager.LayoutParams(
            size, size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cx - size / 2
            y = cy - size / 2
        }
        val rv = RippleView(ctx).also { ripple = it }
        rv.onFinished = {
            rv.stop()
            if (ripple === rv) ripple = null
            runCatching { wm.removeView(rv) }
        }
        if (runCatching { wm.addView(rv, lp) }.isSuccess) rv.start() else ripple = null
    }

    /** 设置里改了开关或秒数，下一次调度就按新值走 */
    fun refreshAutoCollapse() {
        if (running) scheduleAutoCollapse() else cancelAutoCollapse()
    }

    fun scheduleAutoCollapse() {
        cancelAutoCollapse()
        if (!running || !AppPrefs.ballAutoCollapse || collapsed) return
        handler.postDelayed(collapseTask, AppPrefs.collapseDelayMs())
    }

    private fun cancelAutoCollapse() {
        handler.removeCallbacks(collapseTask)
    }

    fun collapse() {
        if (params == null || collapsed) return
        LogBook.ev("悬浮球", "小球自动收回", "等待=" + AppPrefs.collapseSummaryLog(),
            LogBook.Outcome.OK, "已缩成小圆点，点一下恢复大球")
        animateTo(0f, expand = false)
    }

    fun expand() {
        if (params == null) return
        animateTo(1f, expand = true)
        if (running) scheduleAutoCollapse()
    }

    /**
     * 逐帧改窗口宽高做缩放：锚点钉在原中心，缩完还是那个位置，不挪窝。
     * 曲线只用减速，不带过冲——不会先缩过头再弹回来。
     */
    private fun animateTo(target: Float, expand: Boolean) {
        anim?.cancel()
        val p = params ?: return
        val (sw, sh) = screenSize()
        val cx = p.x + p.width / 2f
        val cy = p.y + p.height / 2f
        val from = frac
        anim = ValueAnimator.ofFloat(from, target).apply {
            duration = if (expand) 200L else 220L
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { a ->
                val f = (a.animatedValue as Float).coerceIn(0f, 1f)
                frac = f
                val size = lerp(dotPx, bigPx, f).roundToInt()
                p.width = size
                p.height = size
                p.x = clamp((cx - size / 2f).roundToInt(), 0, (sw - size).coerceAtLeast(0))
                p.y = clamp((cy - size / 2f).roundToInt(), 0, (sh - size).coerceAtLeast(0))
                view.setShape(f)
                runCatching { wm.updateViewLayout(view, p) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    frac = target
                    val size = if (target >= 0.5f) bigPx else dotPx
                    p.width = size
                    p.height = size
                    p.x = clamp((cx - size / 2f).roundToInt(), 0, (sw - size).coerceAtLeast(0))
                    p.y = clamp((cy - size / 2f).roundToInt(), 0, (sh - size).coerceAtLeast(0))
                    view.setShape(target)
                    runCatching { wm.updateViewLayout(view, p) }
                    // 只记大球的位置，免得下次启动按小点的坐标摆一个大球，看着偏了
                    if (target >= 0.5f) AppPrefs.saveBallPos(p.x, p.y)
                }
            })
            start()
        }
    }

    private fun lerp(a: Int, b: Int, t: Float): Float = a + (b - a) * t

    private fun handleTouch(event: MotionEvent): Boolean {
        val p = params ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                downAt = SystemClock.uptimeMillis()
                startX = p.x
                startY = p.y
                dragging = false
                longPressConsumed = false
                view.setPressedState(true)
                // 按住不动到 500ms 就弹环形菜单；中途一旦被判定成拖动，这里会被撤掉
                handler.postDelayed(longPressTask, longPressMs)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                // 菜单已经摊开：手指的移动全部变成「指到了哪一片」，球待着别动
                radial?.let {
                    // 用相对按下点的位移映射到菜单圆心：菜单贴边被推偏也不影响扇区判断
                    it.trackDelta(event.rawX - downRawX, event.rawY - downRawY)
                    return true
                }
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                    dragging = true
                    handler.removeCallbacks(longPressTask)
                }
                if (dragging) {
                    val (sw, sh) = screenSize()
                    p.x = clamp(startX + dx.toInt(), 0, (sw - p.width).coerceAtLeast(0))
                    p.y = clamp(startY + dy.toInt(), 0, (sh - p.height).coerceAtLeast(0))
                    runCatching { wm.updateViewLayout(view, p) }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                view.setPressedState(false)
                handler.removeCallbacks(longPressTask)

                // 环形菜单这段：松手就按当时指到的那一片算数，没指到等于取消
                radial?.let { menu ->
                    val at = menu.release()
                    menu.dismiss()
                    radial = null
                    dragging = false
                    if (event.actionMasked == MotionEvent.ACTION_UP && at >= 0) {
                        applyPicked(at)
                    }
                    longPressConsumed = false
                    return true
                }

                if (longPressConsumed) {
                    longPressConsumed = false
                    dragging = false
                    return true
                }

                val tapped = !dragging && event.actionMasked == MotionEvent.ACTION_UP
                if (dragging) {
                    AppPrefs.saveBallPos(p.x, p.y)
                } else if (tapped) {
                    if (collapsed) {
                        // 缩成点时点一下只负责「弹回来」，不误触开关
                        expand()
                    } else {
                        onTap()
                        if (running) scheduleAutoCollapse()
                    }
                }
                dragging = false
                return true
            }
        }
        return false
    }

    /**
     * 长按到点：绕球摊开场景菜单。
     * 只有一套场景时不值得弹东西，直接说一句去设置里加。
     */
    private fun beginRadial() {
        if (params == null || radial != null || dragging) return
        val p = params ?: return
        // 缩成小点时球很小，误触长按的概率高，不给它开菜单（松手仍走展开小点逻辑）
        if (collapsed) return
        longPressConsumed = true
        val list = Profiles.items
        if (list.size < 2) {
            toastScene(null)
            return
        }
        val (sw, sh) = screenSize()
        val menu = RadialMenu(
            ctx = ctx,
            labels = list.map { it.name },
            currentIndex = list.indexOfFirst { it.id == Profiles.activeId },
            centerX = p.x + p.width / 2,
            centerY = p.y + p.height / 2,
            screenW = sw,
            screenH = sh
        )
        if (!menu.show()) {
            runCatching {
                android.widget.Toast.makeText(
                    ctx,
                    if (AppPrefs.lang == "en") "Couldn't open the radial menu — try again" else "环形菜单没弹出来，请稍后再试",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        radial = menu
        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        LogBook.ev("场景", "长按弹出环形菜单", "共=" + menu.count + " 套", LogBook.Outcome.OK,
            "把球往某一片转过去，松手生效")
    }

    /** 环形菜单松手后真正切过去 */
    private fun applyPicked(index: Int) {
        val list = Profiles.items
        val p = list.getOrNull(index) ?: return
        LogBook.ev("场景", "环形菜单选场景", "名=" + p.name, LogBook.Outcome.OK,
            "手指方向第 " + (index + 1) + " 片")
        Profiles.apply(p.id)
        toastScene(p.name)
        if (running) scheduleAutoCollapse()
    }

    private fun toastScene(name: String?) {
        val zh = AppPrefs.lang != "en"
        val msg = when {
            name == null && zh -> "只有这一套场景，去设置里可以再加几套"
            name == null -> "Only one scene — add more in Settings"
            // 切完没在跑：提醒一下还得点球才开始，不然用户会以为没生效
            zh && !running -> "已切到「" + name + "」，点小球开始"
            zh -> "已切到「" + name + "」"
            !running -> "Scene: " + name + " · tap the ball to start"
            else -> "Scene: " + name
        }
        runCatching {
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun clamp(v: Int, lo: Int, hi: Int): Int =
        if (hi <= lo) lo else v.coerceIn(lo, hi)

    @Suppress("unused")
    private fun now() = SystemClock.uptimeMillis()
}
