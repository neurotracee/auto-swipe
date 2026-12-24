package com.neurotracee.autoswipe

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 本地日志：只写本机文件，不上传、不申请存储权限。
 *
 * 结构上参考了 Apache-2.0 的 Timber 那套「tag + 级别 + 一次性挂上」的用法，
 * 但落盘部分是自己的：按天一个文件，最多留 365 天。
 *
 * 目录：`filesDir/logs/log-2026-11-23.txt`
 * 行格式：`2026-11-23 22:41:07.318 I/Home    点了开始`
 */
object LogBook {

    /** 保留天数：超过一年的日志在启动时自动删除 */
    const val RETAIN_DAYS = 365

    private const val DIR_NAME = "logs"
    private const val CRASH_FLAG = "crash-pending.txt"

    /** 崩溃提示只对最近 7 天有效，避免旧记录一直挂着 */
    private const val CRASH_FRESH_MS = 7L * 24 * 60 * 60 * 1000

    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    /** SimpleDateFormat 非线程安全：后台写日志线程与界面读/删线程都会用到，统一加同一把锁 */
    private val fmtLock = Any()

    /** 日志文件读写互斥：避免 clearRange 覆写文件时与后台 appendText 并发导致丢行或读到半截 */
    private val fileLock = Any()
    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "logbook").apply { isDaemon = true }
    }

    /** 本次进程启动的时刻：默认页「本次启动」就按它过滤 */
    @Volatile
    var sessionStart: Long = System.currentTimeMillis()
        private set

    @Volatile
    private var app: Context? = null

    @Volatile
    var lastCrashAt: Long = 0L
        private set

    @Volatile
    var lastCrashTitle: String = ""
        private set

    /** 本次进程的短会话号：同一次开应用里的日志能串起来，反馈时也好对 */
    val sessionTag: String
        get() = "S" + (sessionStart / 1000 % 100000)

    fun init(context: Context) {
        app = context.applicationContext
        sessionStart = System.currentTimeMillis()
        readCrashFlag()
        val ctx = app!!
        io.execute {
            prune(ctx)
            write(ctx, "I", "App", "启动 " + summary(ctx) + " · 会话 " + sessionTag)
            write(ctx, "I", "App", "界面语言=" + AppPrefs.lang + " 主题=" + AppPrefs.themeMode +
                " 无障碍=" + (SwipeAccessibilityService.isEnabled(ctx)) +
                " 悬浮窗=" + (SwipeAccessibilityService.canOverlay(ctx)))
            val crash = lastCrashAt
            if (crash > 0) {
                write(ctx, "W", "App", "上次崩溃于 " + formatStamp(crash) + "：" + lastCrashTitle + "（堆栈见当日日志 E/Crash）")
            }
        }
    }

    fun log(tag: String, msg: String) = write(app, "I", tag, msg)

    fun warn(tag: String, msg: String) = write(app, "W", tag, msg)

    fun error(tag: String, msg: String) = write(app, "E", tag, msg)

    // ------------------------------------------------------------ 结构化事件

    /**
     * 每次操作的结果状态。字段固定，界面按它上色，排查时先看这一列。
     */
    enum class Outcome(val zh: String, val en: String) {
        OK("正常", "OK"),
        ERROR("异常", "Error"),
        CANCEL("取消", "Cancelled"),
        DENY("拒绝", "Denied"),
        TIMEOUT("超时", "Timeout"),
        INCOMPLETE("未完成", "Incomplete")
    }

    /**
     * 写一条结构化事件。一行里带齐：模块、动作、关键参数、结果、状态、异常、上下文。
     *
     * 例：
     * `2026-12-03 14:02:11.318 I/Perm    权限/无障碍 申请 | 参数: 入口=首页权限卡 |
     *  结果: 已跳到系统设置 | 状态: 未完成 | 上下文: 之前=未开启`
     */
    fun ev(
        module: String,
        action: String,
        params: String = "",
        outcome: Outcome = Outcome.OK,
        result: String = "",
        error: String = "",
        context: String = "",
        tag: String = module
    ) {
        val sb = StringBuilder()
        sb.append(action)
        if (params.isNotBlank()) sb.append(" | 参数: ").append(params)
        if (result.isNotBlank()) sb.append(" | 结果: ").append(result)
        sb.append(" | 状态: ").append(outcome.zh)
        if (error.isNotBlank()) sb.append(" | 异常: ").append(error)
        if (context.isNotBlank()) sb.append(" | 上下文: ").append(context)
        val level = when (outcome) {
            Outcome.OK -> "I"
            Outcome.ERROR -> "E"
            Outcome.CANCEL, Outcome.DENY, Outcome.TIMEOUT, Outcome.INCOMPLETE -> "W"
        }
        write(app, level, tag, sb.toString())
    }

    /** 把异常压成一行：类型 + 消息 + 第一帧位置，够定位又不刷屏 */
    fun brief(t: Throwable): String {
        val frame = t.stackTrace.firstOrNull()
            ?.let { " @ " + (it.fileName ?: "?") + ":" + it.lineNumber } ?: ""
        return t.javaClass.simpleName + ": " + (t.message ?: "无消息") + frame
    }

    // ------------------------------------------------------------ 崩溃

    /**
     * 「崩溃」的判定边界（只按这条规则写标记，不扩大、不靠猜）：
     *
     * 计入崩溃并在首页提示：
     *  - 只有某线程抛出了未捕获的 Throwable，被全局未捕获异常处理器接住，
     *    才会写堆栈、落 [CRASH_FLAG] 标记。
     *
     * 一律不计入崩溃、不写标记、不弹提示：
     *  - 按 Home 键或多任务切到别的应用、进程留在后台；
     *  - 系统低内存把后台进程回收（自清）；
     *  - 用户或系统强制停止应用；
     *  - 正常按返回退出；
     *  - 系统重启、更新后再打开。
     *  这些情形下次启动只是普通启动，日志留一条 I/App 启动行即可。
     *
     * 暂不识别，避免误报：
     *  - ANR（应用无响应）、原生层崩溃（段错误等）走不到 Java 未捕获异常处理器，
     *    本版本不据此推断崩溃。
     */

    /**
     * 挂上全局崩溃捕获：把堆栈写进日志、留一个标记，下次打开时首页和关于页都会提示去看日志，
     * 然后照旧交给系统处理，不吞掉崩溃。标记只在这里写；上面边界列出的其它退出路径都不写。
     */
    fun installCrashHandler(context: Context) {
        app = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val ctx = app
                if (ctx != null) {
                    val sb = StringBuilder()
                    sb.append("线程 ").append(thread.name).append(" 崩了：")
                        .append(throwable.javaClass.name).append(": ").append(throwable.message ?: "")
                    sb.append('\n').append(throwable.stackTraceToString())
                    writeNow(ctx, "E", "Crash", sb.toString())
                    synchronized(fileLock) {
                        File(dir(ctx), CRASH_FLAG).writeText(
                            System.currentTimeMillis().toString() + "\n" +
                                (throwable.javaClass.simpleName + ": " + (throwable.message ?: ""))
                        )
                    }
                }
            } catch (_: Throwable) {
                // 记录失败也不能再抛，否则就无限循环了
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    /**
     * 只在「上一次确实是未捕获异常」时才留标记：进程被系统回收、用户切到别的应用、
     * 正常退出，都不会在这里凭空生成记录。7 天内的标记在启动时读出来保留文件，
     * 直到用户点「知道了」（或打开并关闭日志页）调 [dismissCrash] 才删除——
     * 用户没点确认直接关应用，下次启动依然看得到崩溃提示；超过 7 天的过期标记直接清掉。
     */
    private fun readCrashFlag() {
        val ctx = app ?: return
        val f = File(dir(ctx), CRASH_FLAG)
        if (!f.exists()) return
        var keep = false
        runCatching {
            val lines = f.readLines()
            val at = lines.getOrNull(0)?.toLongOrNull() ?: 0L
            if (at > 0 && System.currentTimeMillis() - at <= CRASH_FRESH_MS) {
                lastCrashAt = at
                lastCrashTitle = lines.getOrNull(1).orEmpty()
                keep = true
            }
        }
        if (!keep) runCatching { f.delete() }
    }

    /** 用户确认「知道了」或关闭日志页时调用：删除标记文件并收起首页提示 */
    fun dismissCrash(ctx: Context) {
        runCatching { File(dir(ctx), CRASH_FLAG).delete() }
        lastCrashAt = 0L
        lastCrashTitle = ""
        AppState.crashNotice = false
    }

    // ------------------------------------------------------------ 读

    fun readSession(ctx: Context): String = readRange(ctx, sessionStart, Long.MAX_VALUE)

    fun readAll(ctx: Context): String = readRange(ctx, 0L, Long.MAX_VALUE)

    /** 读 [from, to] 之间的日志（含该区间内多行日志的续行）；没有内容返回空串 */
    fun readRange(ctx: Context, from: Long, to: Long): String {
        val sb = StringBuilder()
        synchronized(fileLock) {
            days(ctx).forEach { file ->
                runCatching {
                    val (hit, _) = partitionByRange(file.readLines(), from, to)
                    hit.forEach { line -> sb.append(line).append('\n') }
                }
            }
        }
        return sb.toString()
    }

    fun countRange(ctx: Context, from: Long, to: Long): Int {
        var n = 0
        synchronized(fileLock) {
            days(ctx).forEach { file ->
                runCatching { n += partitionByRange(file.readLines(), from, to).first.size }
            }
        }
        return n
    }

    /** 日志覆盖到的最早一天，用于界面提示 */
    fun oldestDay(ctx: Context): String = days(ctx).firstOrNull()?.name?.removePrefix("log-")?.removeSuffix(".txt").orEmpty()

    fun newestDay(ctx: Context): String = days(ctx).lastOrNull()?.name?.removePrefix("log-")?.removeSuffix(".txt").orEmpty()

    // ------------------------------------------------------------ 清

    /** 删除 [from, to] 之间的行；整天的文件直接删。返回删掉的行数 */
    fun clearRange(ctx: Context, from: Long, to: Long): Int {
        var removed = 0
        synchronized(fileLock) {
            days(ctx).forEach { file ->
                runCatching {
                    val (hit, keep) = partitionByRange(file.readLines(), from, to)
                    removed += hit.size
                    // 保留行末尾补回换行符，否则下一条 appendText 会直接粘到最后一行后面
                    if (keep.isEmpty()) file.delete() else file.writeText(keep.joinToString("\n") + "\n")
                }
            }
        }
        return removed
    }

    // ------------------------------------------------------------ 内部

    fun summary(ctx: Context): String {
        val model = (Build.MANUFACTURER + " " + Build.MODEL).trim()
        return "v" + AppVersion.name + " · " + model + " · Android " + Build.VERSION.RELEASE +
            "(API " + Build.VERSION.SDK_INT + ")"
    }

    private fun dir(ctx: Context): File =
        File(ctx.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun dayFile(ctx: Context, ms: Long): File = File(dir(ctx), "log-" + dayString(ms) + ".txt")

    private fun formatStamp(ms: Long): String = synchronized(fmtLock) { stamp.format(Date(ms)) }
    private fun dayString(ms: Long): String = synchronized(fmtLock) { dayFmt.format(Date(ms)) }

    private fun write(ctx: Context?, level: String, tag: String, msg: String) {
        if (ctx == null) return
        io.execute { writeNow(ctx, level, tag, msg) }
    }

    private fun writeNow(ctx: Context, level: String, tag: String, msg: String) {
        runCatching {
            val now = System.currentTimeMillis()
            val line = formatStamp(now) + " " + level + "/" + tag.padEnd(7) + " " +
                msg.replace("\r\n", "\n").replace("\n", "\n    ")
            synchronized(fileLock) { dayFile(ctx, now).appendText(line + "\n") }
        }
    }

    /** 超过 365 天的日志文件直接删掉 */
    private fun prune(ctx: Context) {
        val cutoff = System.currentTimeMillis() - RETAIN_DAYS.toLong() * 24 * 3600 * 1000
        synchronized(fileLock) {
            days(ctx).forEach { f ->
                val ms = fileDayStart(f)
                if (ms in 1 until cutoff) f.delete()
            }
        }
    }

    /** 有日志的日期，倒序（最近的在前面），每项是当天 00:00 的毫秒 */
    fun recentDays(ctx: Context, limit: Int = 6): List<Long> =
        days(ctx).map { fileDayStart(it) }.filter { it > 0L }.sortedDescending().take(limit)

    private fun days(ctx: Context): List<File> =
        dir(ctx).listFiles { f -> f.name.startsWith("log-") && f.name.endsWith(".txt") }
            ?.sortedBy { it.name } ?: emptyList()

    private fun fileDayStart(f: File): Long {
        val name = f.name.removePrefix("log-").removeSuffix(".txt")
        return runCatching { synchronized(fmtLock) { dayFmt.parse(name)?.time ?: 0L } }.getOrDefault(0L)
    }

    private fun lineToTs(line: String): Long {
        if (line.length < 23 || line[4] != '-' || line[7] != '-' || line[10] != ' ') return 0L
        return runCatching { synchronized(fmtLock) { stamp.parse(line.substring(0, 23))?.time ?: 0L } }.getOrDefault(0L)
    }

    /**
     * 把时间范围内的日志按行拆成「命中」和「保留」两组（纯逻辑，便于 JVM 单元测试）。
     * 多行日志（例如崩溃堆栈）的续行没有时间戳前缀，沿用所属上一条日志的时间戳，
     * 因此读、计数、删除三处口径完全一致：按范围删日志不会留下无头的堆栈残行。
     */
    internal fun partitionByRange(
        lines: List<String>,
        from: Long,
        to: Long
    ): Pair<List<String>, List<String>> {
        val hit = ArrayList<String>()
        val keep = ArrayList<String>()
        var lastTs = 0L
        for (line in lines) {
            val ts = lineToTs(line)
            val eff = if (ts > 0L) { lastTs = ts; ts } else lastTs
            if (eff in from..to) hit.add(line) else keep.add(line)
        }
        return hit to keep
    }

    /** 日期选择用的当天 00:00 */
    fun startOfDay(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply {
        clear(); set(y, m, d, 0, 0, 0)
    }.timeInMillis

    /** 某天某一刻，秒和毫秒按 0 / 999 收口，避免漏掉边界那一行 */
    fun atMinute(y: Int, m: Int, d: Int, hour: Int, minute: Int, end: Boolean): Long =
        Calendar.getInstance().apply {
            clear(); set(y, m, d, hour, minute, if (end) 59 else 0)
            if (end) set(Calendar.MILLISECOND, 999)
        }.timeInMillis
}
