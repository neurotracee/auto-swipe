package com.neurotracee.autoswipe

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        // 场景要在 AppPrefs 之后：没有存档时它会拿「当前设置」建第一套
        Profiles.init(this)
        AppVersion.init(this)
        LogBook.init(this)
        LogBook.installCrashHandler(this)
        if (LogBook.lastCrashAt > 0) AppState.crashNotice = true
    }
}
