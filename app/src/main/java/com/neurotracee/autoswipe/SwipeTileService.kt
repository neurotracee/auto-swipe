package com.neurotracee.autoswipe

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

/**
 * 通知栏（下拉快捷设置）磁贴：一键开始 / 停止，不用先切回桌面找球。
 *
 * 状态完全跟着真实循环走：跑着显示「正在滑」，停了显示「已停止」。
 * 点下去分三种情况：
 *   · 无障碍已连上 → 直接切换循环；
 *   · 无障碍没开 → 提示一句并打开应用，让人自己去开，不偷偷跳系统设置；
 *   · 磁贴被系统在后台唤起、服务还没连上 → 同样是提示 + 打开应用。
 *
 * 只在「磁贴可见」时轮询状态，收起来就停，避免后台空转。
 */
class SwipeTileService : TileService() {

    private val handler = Handler(Looper.getMainLooper())
    private var listening = false

    private val tick = object : Runnable {
        override fun run() {
            if (!listening) return
            render()
            handler.postDelayed(this, 800L)
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        listening = true
        render()
        handler.postDelayed(tick, 800L)
    }

    override fun onStopListening() {
        listening = false
        handler.removeCallbacks(tick)
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val svc = SwipeAccessibilityService.instance
        if (svc == null || !SwipeAccessibilityService.isEnabled(this)) {
            LogBook.ev("磁贴", "点击磁贴", outcome = LogBook.Outcome.DENY,
                result = "无障碍未连接，已提示并打开应用",
                context = "instance=" + (svc != null))
            toast(com.neurotracee.autoswipe.ui.tr(
                "先在应用里开启无障碍服务，磁贴才能用",
                "Enable the accessibility service in the app first"
            ))
            openApp()
            render()
            return
        }
        val wasRunning = AppState.running
        svc.toggleLoop()
        LogBook.ev("磁贴", "点击磁贴", "旧=" + (if (wasRunning) "运行中" else "已停止"),
            LogBook.Outcome.OK, "切换为" + (if (wasRunning) "停止" else "开始"))
        render()
    }

    private fun render() {
        val tile: Tile = qsTile ?: return
        val running = AppState.running
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = com.neurotracee.autoswipe.ui.tr("自动滑屏器", "AutoSwipe")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (running) {
                com.neurotracee.autoswipe.ui.tr("正在滑", "Swiping")
            } else {
                com.neurotracee.autoswipe.ui.tr("已停止", "Stopped")
            }
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_swipe)
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = android.app.PendingIntent.getActivity(
                    this, 0, intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_IMMUTABLE
                )
                @Suppress("DEPRECATION")
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (e: Exception) {
            runCatching { startActivity(intent) }
        }
    }

    private fun toast(text: String) {
        runCatching { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
    }
}
