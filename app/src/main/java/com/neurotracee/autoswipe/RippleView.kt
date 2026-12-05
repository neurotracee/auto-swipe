package com.neurotracee.autoswipe

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * 悬浮球点下去时，从球心向外扩散的一圈水波。
 *
 * 单独开一个小窗口画，不占球的触摸区域，也不改球的尺寸：
 * 窗口 120dp 见方、FLAG_NOT_TOUCHABLE，动画结束自己把自己摘掉。
 * 只扩散、不填充，环形描边，淡出用 (1-p)² 让它收尾干净。
 */
class RippleView(ctx: Context) : View(ctx) {

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFFFFFFF.toInt()
        strokeWidth = 1.6f * density
    }

    private var progress = 0f
    private var anim: ValueAnimator? = null

    var onFinished: (() -> Unit)? = null

    fun start() {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 460L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onFinished?.invoke()
                }
            })
        }
        anim?.start()
    }

    fun stop() {
        anim?.cancel()
        anim = null
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        // 从球边缘（约 0.26 倍窗口）扩到贴住窗口边，留 2dp 余量
        val start = minOf(width, height) * 0.26f
        val end = minOf(width, height) / 2f - 2f * density
        val r = start + (end - start) * progress
        val a = ((1f - progress) * (1f - progress) * 200f).toInt()
        if (a <= 2) return
        paint.alpha = a
        canvas.drawCircle(cx, cy, r, paint)
    }
}
