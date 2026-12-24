package com.neurotracee.autoswipe

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        AppVersion.init(this)
        // LogBook 要在 Profiles 之前：Profiles 首次建档会写日志，顺序反了这条日志会被丢掉
        LogBook.init(this)
        LogBook.installCrashHandler(this)
        // 场景要在 AppPrefs 与 LogBook 之后：没有存档时它会拿「当前设置」建第一套并写日志
        Profiles.init(this)
        if (LogBook.lastCrashAt > 0) AppState.crashNotice = true
    }
}
