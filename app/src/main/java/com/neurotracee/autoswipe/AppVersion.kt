package com.neurotracee.autoswipe

import android.content.Context

/**
 * 版本号统一入口。
 *
 * 为什么不在界面里直接用 BuildConfig.VERSION_NAME：那是编译期常量，会被内联进 dex。
 * 增量构建时出现过「清单写了 1.1.2.2、dex 里还是 1.1.2.1」的情况，
 * 结果装的是新版、界面和更新检查却按旧版走，反复提示更新。
 * 这里改成启动时从 PackageManager 读已安装包的真实版本，界面显示与更新比较都以它为准。
 */
object AppVersion {

    @Volatile
    private var cached: String? = null

    fun init(ctx: Context) {
        cached = read(ctx)
    }

    val name: String
        get() = cached ?: BuildConfig.VERSION_NAME

    private fun read(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
            ?.takeIf { it.isNotBlank() }
            ?: BuildConfig.VERSION_NAME
    } catch (e: Exception) {
        BuildConfig.VERSION_NAME
    }
}