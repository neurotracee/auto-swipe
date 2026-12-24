package com.neurotracee.autoswipe

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast

/**
 * 悬浮球宿主（独立于无障碍服务）。
 *
 * 为什么单独一个服务：小球属于「悬浮窗」这件事，只依赖 SYSTEM_ALERT_WINDOW；
 * 无障碍服务负责「滑」，但它没被系统绑定时不存在。把球托管在无障碍里，
 * 用户给了悬浮窗权限却看不到球——这正是 v1.0.0.0 的问题。
 *
 * 现在：给了悬浮窗权限 → 球就能出来；点球时如果无障碍还没开，
 * 明确提示去开（并跳到系统设置），而不是毫无反应。
 * 球的图标仍然跟着真实的运行状态走：▶ 待开始 / ⏸ 正在翻。
 */
class BallService : Service() {

    companion object {
        @Volatile
        var instance: BallService? = null
            private set

        /** 从别的组件（Activity / 无障碍服务）把球拉起来 */
        fun start(ctx: Context): Boolean {
            val existing = instance
            if (existing != null) {
                // 服务实例在但球视图未挂载：重试挂载，不能空返回 true
                if (existing.ball == null) existing.showBall()
                return AppState.ballVisible
            }
            return try {
                ctx.startService(Intent(ctx, BallService::class.java))
                true
            } catch (e: Exception) {
                false
            }
        }

        /** 收起球（用户在应用里点了「隐藏小球」） */
        fun stop(ctx: Context): Boolean {
            val was = instance != null
            return try {
                ctx.stopService(Intent(ctx, BallService::class.java))
                was
            } catch (e: Exception) {
                LogBook.ev("悬浮球", "停止悬浮球服务", outcome = LogBook.Outcome.ERROR,
                    result = "可忽略：服务本来没起来", error = LogBook.brief(e))
                false
            }
        }
    }

    private var ball: BallController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LogBook.ev("悬浮球", "悬浮球服务启动", "startId=$startId", LogBook.Outcome.OK, "进入 showBall")
        showBall()
        // 被系统回收后尽量自己回来（用户是明确打开过小球的）
        return START_STICKY
    }

    private fun showBall() {
        if (ball != null) {
            AppState.ballVisible = true
            return
        }
        if (!SwipeAccessibilityService.canOverlay(this)) {
            // 没有悬浮窗权限：直接收掉自己，界面那边会引导去授权
            LogBook.ev("悬浮球", "显示悬浮球", outcome = LogBook.Outcome.DENY,
                result = "无悬浮窗权限，服务自行停止", context = "canOverlay=false")
            AppState.ballVisible = false
            stopSelf()
            return
        }
        val ctl = BallController(this) { onBallTap() }
        if (!ctl.show()) {
            LogBook.ev("悬浮球", "挂载悬浮窗", outcome = LogBook.Outcome.ERROR,
                result = "WindowManager.addView 失败，服务自行停止", error = "BallController.show() 返回 false")
            AppState.ballVisible = false
            stopSelf()
            return
        }
        ctl.setRunning(AppState.running)
        ball = ctl
        AppState.ballVisible = true
        AppPrefs.markBallVisible(true)
        LogBook.ev("悬浮球", "悬浮球已挂载", "位置=上次记忆/默认", LogBook.Outcome.OK, "可点击切换播放/暂停")
    }

    fun setRunning(v: Boolean) {
        ball?.setRunning(v)
    }

    /** 设置里改了「自动收回」开关或秒数：照着新值重新排一次收起计时 */
    fun refreshAutoCollapse() {
        ball?.refreshAutoCollapse()
    }

    /** 立刻缩成小点（设置里点「现在就试一次」用不到，留给以后） */
    fun collapseNow() {
        ball?.collapse()
    }

    /** 点球：无障碍在就切换播放/暂停；不在就明确告诉用户缺哪一步 */
    private fun onBallTap() {
        val svc = SwipeAccessibilityService.instance
        if (svc == null || !SwipeAccessibilityService.isEnabled(this)) {
            LogBook.ev("悬浮球", "点击悬浮球", "来源=悬浮球", LogBook.Outcome.DENY,
                "无障碍未开启，已提示并跳转设置",
                context = "instance=" + (svc != null) + " enabled=" + SwipeAccessibilityService.isEnabled(this))
            toast(com.neurotracee.autoswipe.ui.tr("还差一步：请先在系统设置里开启「自动滑屏器」的无障碍服务", "One more step: enable the “AutoSwipe” accessibility service in system settings"))
            openAccessibilitySettings()
            return
        }
        LogBook.ev("悬浮球", "点击悬浮球", "来源=悬浮球", LogBook.Outcome.OK,
            "切换为" + (if (AppState.running) "暂停" else "开始"))
        svc.toggleLoop()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            toast(com.neurotracee.autoswipe.ui.tr("请手动到 系统设置 → 无障碍 中开启「自动滑屏器」", "Please enable “AutoSwipe” in Settings → Accessibility"))
        }
    }

    override fun onDestroy() {
        // 球没了就没有「一键停」的入口了，顺手把正在跑的循环停掉，免得它背地里一直滑
        SwipeAccessibilityService.instance?.stop("悬浮球被收起")
        ball?.hide()
        ball = null
        if (instance === this) instance = null
        AppState.ballVisible = false
        LogBook.ev("悬浮球", "悬浮球服务销毁", outcome = LogBook.Outcome.OK, result = "球已移除，循环一并停止")
        super.onDestroy()
    }

    private fun toast(text: String) {
        runCatching { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }
    }
}

