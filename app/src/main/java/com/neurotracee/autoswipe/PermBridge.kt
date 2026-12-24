package com.neurotracee.autoswipe

import android.content.Context
import android.content.pm.PackageManager
import java.util.concurrent.TimeUnit

/**
 * 开启无障碍服务的三条通道，统一收在这里：
 *
 *   1. 手动   —— 跳系统「无障碍」页自己点开关（最稳，任何机器都能用）；
 *   2. Shizuku —— 手机上装了 Shizuku 并给了本应用授权，就直接用它的 shell 身份写系统设置；
 *   3. ADB    —— 电脑上跑一行命令，写的东西和 Shizuku 完全一样。
 *
 * 2 和 3 走的是同一段 shell 脚本：先读现有的 enabled_accessibility_services，
 * 已经有本应用就不动，没有就追加在末尾再用冒号拼回去 ——
 * 这样不会把用户另外开着的其它无障碍服务顺手关掉。
 * 最后补 accessibility_enabled 1，部分机型只写前者不生效。
 */
object PermBridge {

    /** Shizuku 授权请求的 requestCode，随便挑一个不和别处撞的数 */
    const val SHIZUKU_REQUEST = 4931

    private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"

    /** 系统里认的那个组件名：包名/完整类名 */
    fun component(ctx: Context): String =
        ctx.packageName + "/" + SwipeAccessibilityService::class.java.name

    /** 直接给电脑用的两行命令（只开本应用，会覆盖其它无障碍，界面上有说明） */
    fun adbSimple(ctx: Context): String =
        "adb shell settings put secure enabled_accessibility_services " + component(ctx) + "\n" +
            "adb shell settings put secure accessibility_enabled 1"

    /** 保留其它无障碍的追加版，一行，给懂命令行的人 */
    fun adbAppend(ctx: Context): String =
        "adb shell 'v=\$(settings get secure enabled_accessibility_services); " +
            "case \":\$v:\" in *\":${component(ctx)}:\"*) ;; *) v=\${v:+\$v:}${component(ctx)};; esac; " +
            "settings put secure enabled_accessibility_services \"\$v\"; " +
            "settings put secure accessibility_enabled 1'"

    // ------------------------------------------------------------ Shizuku

    fun shizukuInstalled(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    }.getOrDefault(false)

    /** Shizuku 服务在跑（用户启动了它，且本进程连上了 binder） */
    fun shizukuAlive(): Boolean = runCatching {
        rikka.shizuku.Shizuku.pingBinder()
    }.getOrDefault(false)

    fun shizukuGranted(): Boolean = runCatching {
        rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** 已连上但还没给权限：请求一次，结果从 ResultListener 回来 */
    fun requestShizuku(): Boolean = runCatching {
        rikka.shizuku.Shizuku.requestPermission(SHIZUKU_REQUEST)
        true
    }.getOrDefault(false)

    /**
     * 用 Shizuku 的 shell 身份执行脚本。会阻塞，必须放到子线程。
     * 返回 (是否成功, 一句给人看的结果)
     *
     * 说明：Shizuku 13 把 newProcess 收成了私有静态方法（官方推荐改走 user service，
     * 那要额外一个 AIDL + 常驻子进程，对一个「写一次系统设置」来说太重）。
     * 这里直接反射调那一个私有方法，签名写死 (String[], String[], String) → Process；
     * 万一以后换版本签名变了，catch 里会回落到一句可读的提示，不会崩。
     */
    fun runAsShell(script: String): Pair<Boolean, String> = try {
        val m = rikka.shizuku.Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", script), null, null) as Process
        // 同时并发读 stdout 和 stderr：先读满一个管道再读另一个，会被 stderr 管道缓冲写满卡死
        val outSb = StringBuilder()
        val errSb = StringBuilder()
        fun drain(input: java.io.InputStream, sink: StringBuilder) = Thread {
            runCatching {
                input.bufferedReader().use { reader ->
                    val buf = CharArray(1024)
                    while (true) {
                        val n = reader.read(buf)
                        if (n < 0) break
                        synchronized(sink) { sink.append(buf, 0, n) }
                    }
                }
            }
        }.apply { isDaemon = true; start() }
        val tOut = drain(p.inputStream, outSb)
        val tErr = drain(p.errorStream, errSb)
        val done = p.waitFor(12, TimeUnit.SECONDS)
        if (!done) {
            runCatching { p.destroy() }
            runCatching { p.destroyForcibly() }
            false to "命令 12 秒没返回"
        } else {
            tOut.join(1500)
            tErr.join(1500)
            val out = synchronized(outSb) { outSb.toString() }.trim()
            val err = synchronized(errSb) { errSb.toString() }.trim()
            val code = p.exitValue()
            if (code == 0) {
                true to out.ifBlank { "exit 0" }
            } else {
                false to ("exit " + code + (if (err.isBlank()) "" else "：" + err))
            }
        }
    } catch (e: Throwable) {
        false to (e.message ?: e.javaClass.simpleName)
    }

    /** 由外部（Shizuku 回调）拼好的脚本：开启 */
    fun enableScript(ctx: Context): String {
        val c = component(ctx)
        return "v=\$(settings get secure enabled_accessibility_services); " +
            "case \":\$v:\" in *\":$c:\"*) ;; *) v=\${v:+\$v:}$c;; esac; " +
            "settings put secure enabled_accessibility_services \"\$v\"; " +
            "settings put secure accessibility_enabled 1"
    }
}
