package com.neurotracee.autoswipe

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * 长按悬浮球时绕球铺开的 360° 环形场景菜单。
 *
 * 为什么另开一层窗口而不是画在球里：球只有 58dp 大，环要铺到 230dp 直径，
 * 画在球窗口里必被裁掉。这里挂一个全屏、**不接收触摸**的 overlay
 * （FLAG_NOT_TOUCHABLE），只负责画；手指的移动事件还是由按下时捕获它的球窗口
 * 一直收着——Android 里 DOWN 之后同一根手指的 MOVE/UP 都会送回同一个 View，
 * 哪怕手指早就移出它自己的边界了。所以不需要做触摸转发，也不用抢焦点。
 *
 * 交互：手指从球心往外指到哪个扇区，哪个扇区就亮起来；原地不动或指着中间圈
 * 都算「没选」；松手时亮着的那个才生效，没亮就等于取消。
 */
class RadialMenu(
    private val ctx: Context,
    private val labels: List<String>,
    /** 当前正在用的那一套在这份列表里的位置，用来在中心圈里写「现在是谁」 */
    private val currentIndex: Int,
    centerX: Int,
    centerY: Int,
    screenW: Int,
    screenH: Int
) {

    companion object {
        /** 一次最多摊几片。再多扇区就窄得写不下字了，超出的去设置里切 */
        const val MAX_SLOTS = 8
    }

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val d = ctx.resources.displayMetrics.density

    /** 实际摊出来的片数（列表超长时按顺序取前 MAX_SLOTS 套） */
    val count: Int = labels.size.coerceIn(1, MAX_SLOTS)

    /**
     * 环的外径：不写死 116dp——窄屏上 232dp 的环会被屏幕边切掉半个扇区，
     * 所以同时受屏宽 30%、屏高 22% 限制，取最小的那个。
     */
    private val rOut = min(116 * d, min(screenW * 0.30f, screenH * 0.22f)).coerceAtLeast(72 * d)

    /** 内径：中间留一块圆盘放「松手取消」，也保证球本身被盖住不露半个 */
    private val rIn = rOut * 0.44f

    /** 菜单中心。贴边时整体往屏内推，推完扇区才不会缺一块 */
    private val cx = clampF(centerX.toFloat(), rOut + 8 * d, screenW - rOut - 8 * d)
    private val cy = clampF(centerY.toFloat(), rOut + 8 * d, screenH - rOut - 8 * d)

    private val ring = Ring(ctx)
    private var lp: WindowManager.LayoutParams? = null
    private var open: ValueAnimator? = null

    /** 当前指到第几片，-1 = 没指到（指着中心或甩得太远） */
    var picked: Int = -1
        private set

    fun show(): Boolean {
        if (lp != null) return true
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        return try {
            wm.addView(ring, p)
            lp = p
            startOpenAnimation()
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 扇区从内圈往外展开，150ms 收尾，不弹跳 */
    private fun startOpenAnimation() {
        open?.cancel()
        open = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
            interpolator = DecelerateInterpolator(1.7f)
            addUpdateListener {
                ring.progress = (it.animatedValue as Float).coerceIn(0f, 1f)
                ring.invalidate()
            }
            start()
        }
    }

    /** 传屏幕绝对坐标（兼容/测试入口），算出这次指到哪一片 */
    fun track(rawX: Float, rawY: Float): Int = trackAt(rawX, rawY)

    /**
     * 手指相对按下点移动了 (dx, dy)。菜单圆心可能被钳制到屏幕内侧（贴近边缘的球），
     * 若直接拿「手指 - 菜单圆心」算方向，手指原地不动就会误中偏右/偏上的扇区；
     * 改成把位移叠加到菜单圆心上：原地不动永远是圆心取消圈，推往哪边就选中哪边。
     */
    fun trackDelta(dx: Float, dy: Float): Int = trackAt(cx + dx, cy + dy)

    private fun trackAt(rawX: Float, rawY: Float): Int {
        picked = radialPickIndex(rawX - cx, rawY - cy, count, rIn, rOut)
        ring.invalidate()
        return picked
    }

    /** 松手：返回选中的下标，-1 表示取消 */
    fun release(): Int = picked

    fun dismiss() {
        open?.cancel()
        open = null
        lp?.let { runCatching { wm.removeView(ring) } }
        lp = null
    }

    // ------------------------------------------------------------------ 绘制

    private inner class Ring(c: Context) : View(c) {

        /** 0 = 刚出现（还没展开），1 = 完全展开 */
        var progress = 1f

        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
        }
        private val arc = RectF()

        override fun onDraw(canvas: Canvas) {
            val p = progress.coerceIn(0f, 1f)
            if (p <= 0.01f) return
            // 展开过程中外径从内径长到满；判定用的始终是满径，跟动画无关
            val outer = rIn + (rOut - rIn) * p
            arc.set(cx - outer, cy - outer, cx + outer, cy + outer)

            val sweep = 360f / count
            val gap = if (count <= 1) 0f else min(4.5f, sweep * 0.15f)
            val body = sweep - gap
            val midR = (rIn + outer) / 2f

            for (i in 0 until count) {
                val start = -90f - sweep / 2f + i * sweep + gap / 2f
                val on = i == picked

                // 饼形扇区铺满到圆心，中心盘随后盖住，省得拼环形 Path
                fill.style = Paint.Style.FILL
                fill.color = if (on) 0xF03B82F6.toInt() else 0xE6343C49.toInt()
                canvas.drawArc(arc, start, body, true, fill)

                line.strokeWidth = 1.1f * d
                line.color = if (on) 0xFFFFFFFF.toInt() else 0x2BFFFFFF
                canvas.drawArc(arc, start, body, true, line)

                drawLabel(canvas, i, start, body, midR, on)
            }

            drawHub(canvas)
        }

        /** 扇区名：字号固定 11sp，太长就先缩到 9.5sp，还放不下再截断加省略号 */
        private fun drawLabel(
            canvas: Canvas,
            i: Int,
            start: Float,
            body: Float,
            midR: Float,
            on: Boolean
        ) {
            val name = shortName(labels.getOrElse(i) { "场景" })
            // 这一片中间角度，文字就摆在这条半径的中点上
            val at = Math.toRadians((start + body / 2f).toDouble())
            val tx = cx + (cos(at) * midR).toFloat()
            val ty = cy + (sin(at) * midR).toFloat()

            // 可用宽度按扇区在这个半径上的弧长估算，留一成余量
            val room = (2f * Math.PI.toFloat() * midR * body / 360f) * 0.92f

            text.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            text.alpha = if (on) 255 else 235
            var size = 11 * d
            text.textSize = size
            if (text.measureText(name) > room) {
                size = 9.5f * d
                text.textSize = size
            }
            var shown = name
            while (shown.length > 1 && text.measureText(shown) > room) {
                shown = shown.substring(0, shown.length - 1)
            }
            if (shown != name) shown = shown.dropLast(1) + "…"

            // 垂直居中：把基线往下抬半个字高
            val baseline = ty - (text.descent() + text.ascent()) / 2f
            canvas.drawText(shown, tx, baseline, text)
        }

        /** 中心盘：没指着任何一片就读当前场景名，指到了就报要切到哪 */
        private fun drawHub(canvas: Canvas) {
            fill.style = Paint.Style.FILL
            fill.color = if (picked >= 0) 0xF0203A66.toInt() else 0xF020262F.toInt()
            canvas.drawCircle(cx, cy, rIn * 0.96f, fill)

            line.strokeWidth = 1.1f * d
            line.color = if (picked >= 0) 0x66FFFFFF else 0x2BFFFFFF
            canvas.drawCircle(cx, cy, rIn * 0.96f, line)

            val top: String
            val bottom: String
            if (picked >= 0) {
                top = shortName(labels.getOrElse(picked) { "" })
                bottom = trText("松手切换", "Release to switch")
            } else {
                top = if (currentIndex in 0 until count) {
                    shortName(labels[currentIndex])
                } else {
                    trText("当前", "Current")
                }
                bottom = trText("松手取消", "Release to cancel")
            }

            text.typeface = Typeface.DEFAULT_BOLD
            text.alpha = 255
            text.textSize = 11.5f * d
            var t = top
            val room = rIn * 1.5f
            while (t.length > 1 && text.measureText(t) > room) t = t.dropLast(1)
            if (t != top && t.isNotEmpty()) t = t.dropLast(1) + "…"
            canvas.drawText(t, cx, cy - 1.5f * d, text)

            text.typeface = Typeface.DEFAULT
            text.alpha = 170
            text.textSize = 9 * d
            canvas.drawText(bottom, cx, cy + 12.5f * d, text)
            text.alpha = 255
        }
    }

    // ------------------------------------------------------------------ 小工具

    /** 名字压到 6 字以内，扇区里放得下，太长的那种自己在设置里改名更好看 */
    private fun shortName(s: String): String {
        val t = s.trim()
        return if (t.length <= 6) t else t.take(5) + "…"
    }

    private fun clampF(v: Float, lo: Float, hi: Float): Float =
        if (hi <= lo) lo else v.coerceIn(lo, hi)

    /** 菜单上的固定文案，跟着应用语言走（这里不依赖 Compose 的 tr） */
    private fun trText(zh: String, en: String): String =
        if (AppPrefs.lang == "en") en else zh

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
}

/**
 * 纯几何计算（不依赖 Android 类，方便 JVM 单元测试）：
 * dx/dy 为相对菜单圆心的偏移，0° 取正上方、顺时针增大。
 * 中心圈以内或甩到环外太远返回 -1（取消）。
 */
internal fun radialPickIndex(dx: Float, dy: Float, count: Int, rIn: Float, rOut: Float): Int {
    val n = count.coerceAtLeast(1)
    val r = kotlin.math.hypot(dx, dy)
    if (r < rIn * 1.02f || r > rOut * 1.8f) return -1
    val sweep = 360f / n
    var rel = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
    rel = ((rel % 360f) + 360f) % 360f
    var idx = ((rel + sweep / 2f) / sweep).toInt() % n
    if (idx < 0) idx += n
    return idx
}
