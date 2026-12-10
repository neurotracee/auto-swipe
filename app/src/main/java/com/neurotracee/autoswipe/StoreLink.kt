package com.neurotracee.autoswipe

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * F-Droid 版（[BuildConfig.SELF_UPDATE] = false）唯一的更新出口：把人送到商店页。
 *
 * 三级回落，尽量不让用户看到「打不开」：
 * 1. `market://details?id=…` —— 装了 F-Droid 客户端（或任何实现了 market 协议的商店）直接进应用详情页；
 * 2. `https://f-droid.org/packages/<包名>/` —— 没装客户端时进包页，页面自带下载入口与版本历史；
 * 3. 都不行就返回 false，由界面提示「去商店搜 AutoSwipe」。
 *
 * 只做「打开一个链接」这一件事，不往任何地方发东西。
 */
object StoreLink {

    /** 与 applicationId 一致；两个渠道共用同一个包名 */
    const val PACKAGE = "com.neurotracee.autoswipe"

    /** F-Droid 上这个应用的包页（不依赖客户端，浏览器直接能开） */
    const val STORE_PAGE = "https://f-droid.org/packages/$PACKAGE/"

    /** market 协议地址：F-Droid 客户端会接管 */
    const val MARKET_URL = "market://details?id=$PACKAGE"

    /** 手机上有没有能接 market 协议的商店 */
    fun hasStore(ctx: Context): Boolean = try {
        ctx.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse(MARKET_URL)),
            0
        ).isNotEmpty()
    } catch (e: Exception) {
        false
    }

    /** 打开商店页：先试客户端，再试网页。返回是否成功打开了某个界面 */
    fun open(ctx: Context): Boolean {
        if (hasStore(ctx)) {
            val ok = try {
                ctx.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(MARKET_URL))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (e: Exception) {
                false
            }
            if (ok) {
                LogBook.ev("更新", "已打开 F-Droid 客户端", "包名=" + PACKAGE,
                    LogBook.Outcome.OK, "跳到应用详情页")
                return true
            }
        }
        val ok = try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(STORE_PAGE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (e: Exception) {
            false
        }
        LogBook.ev(
            "更新", if (ok) "已打开 F-Droid 包页" else "打不开 F-Droid 页面", "地址=" + STORE_PAGE,
            if (ok) LogBook.Outcome.OK else LogBook.Outcome.ERROR,
            if (ok) "用浏览器打开" else "没有可用的浏览器或商店"
        )
        return ok
    }
}
