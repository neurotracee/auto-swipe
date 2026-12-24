package com.neurotracee.autoswipe

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.neurotracee.autoswipe.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 应用内下载新安装包并交给系统安装器（与本地 PDF 隐私打码项目同一套做法）。
 *
 * 为什么要自己下，而不是交给浏览器：
 * Gitee 的附件 CDN 对 .apk 返回的 Content-Type 是 `application/zip`，浏览器会把文件
 * 存成 `AutoSwipe-1.0.0.1.apk.zip`，用户点了装不上。这是服务端的类型标注问题，
 * 我们改不了，只能不经过浏览器：自己把字节存成自己起的文件名，再走系统安装器。
 *
 * 顺带的好处：能当场校验下载到的确实是本应用的安装包（包名 + 版本号对得上），
 * 万一下到错误页或者别人的包，立刻发现并按失败处理。
 *
 * 隐私：只下载用户点击的那个安装包地址，不发任何本地内容；文件写在应用自己的
 * 缓存目录，装完或取消后清除。
 */
object UpdateApk {

    /** 与 AndroidManifest 里 FileProvider 的 authorities 保持一致 */
    const val AUTHORITY = "com.neurotracee.autoswipe.updatefile"

    private const val DIR = "update"
    private const val MAX_REDIRECTS = 5
    private const val MIN_BYTES = 512L * 1024          // 正常安装包 3MB 左右，低于 512KB 肯定不对
    private const val MAX_BYTES = 300L * 1024 * 1024
    private const val PROGRESS_GAP_MS = 120L

    sealed class Outcome {
        /** 已经拉起系统安装界面 */
        object Started : Outcome()

        /** 系统还没允许本应用安装应用，需要用户去开一下 */
        object NeedPermission : Outcome()

        /** 下载或校验失败，reason 是给用户看的一句话 */
        data class Failed(val reason: String) : Outcome()
    }

    data class Fetched(val outcome: Outcome, val apk: File? = null)

    fun dir(ctx: Context): File = File(ctx.cacheDir, DIR).apply { if (!exists()) mkdirs() }

    /** 清掉上次留下的安装包，避免缓存目录越堆越大 */
    fun clean(ctx: Context, keep: File? = null) {
        dir(ctx).listFiles()?.forEach { f ->
            if (keep == null || f.canonicalPath != keep.canonicalPath) f.delete()
        }
    }

    /**
     * 把某一版安装包存到「下载」里（不安装）。
     *
     * 用途只有一个：用户想回到旧版时，安卓不允许覆盖降级，只能先留个安装包，
     * 自己卸载当前版本再装回去。返回值是给用户看的一句话。
     */
    suspend fun saveApk(
        ctx: Context,
        urls: List<String>,
        version: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.IO) {
        try {
            val apk = downloadAny(ctx, urls, version, onProgress)
            publish(ctx, apk, "AutoSwipe-$version.apk", "application/vnd.android.package-archive")
        } catch (e: Exception) {
            tr("保存失败：", "Could not save: ") + (e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName)
        }
    }

    /** 把一段文本（比如日志）存到「下载」里，返回给用户看的一句话 */
    fun saveText(ctx: Context, name: String, text: String): String {
        val safeName = File(name).name.ifBlank { "AutoSwipe-log.txt" }
        val tmp = File(ctx.cacheDir, "export-$safeName")
        return try {
            tmp.writeText(text)
            publish(ctx, tmp, safeName, "text/plain")
        } catch (e: Exception) {
            tr("保存失败：", "Could not save: ") + (e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName)
        } finally {
            runCatching { tmp.delete() }
        }
    }

    /**
     * 落盘到系统「下载」目录。Android 10 起走 MediaStore，不需要任何存储权限；
     * 更老的系统退到应用自己的外部目录（同样不需要权限，路径会写在提示里）。
     */
    private fun publish(ctx: Context, src: File, name: String, mime: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AutoSwipe")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException(tr("系统没给写入位置", "The system refused a target location"))
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { it.copyTo(out) }
                } ?: throw IOException(tr("写不进「下载」目录", "Could not write into Download"))
                val doneValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                ctx.contentResolver.update(uri, doneValues, null, null)
            } catch (e: Exception) {
                // 写一半失败时把条目删掉，不在「下载/AutoSwipe」里留残缺坏文件
                runCatching { ctx.contentResolver.delete(uri, null, null) }
                throw e
            }
            return tr("已保存到「下载/AutoSwipe/$name」", "Saved to Download/AutoSwipe/$name")
        }
        val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.cacheDir
        val dst = File(dir, name)
        src.copyTo(dst, overwrite = true)
        return tr("已保存到 $dst", "Saved to $dst")
    }

    /**
     * 下载 + 校验 + 拉起安装。整个过程在 IO 线程，进度回调切回主线程。
     *
     * @param version 期望的版本号（来自发布页），用来核对下载到的包确实是这一版
     */    suspend fun fetchAndInstall(
        ctx: Context,
        urls: List<String>,
        version: String,
        onProgress: (done: Long, total: Long) -> Unit = { _, _ -> }
    ): Fetched {
        val apk = try {
            withContext(Dispatchers.IO) { downloadAny(ctx, urls, version, onProgress) }
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: tr("下载没完成", "Download did not finish")
            return Fetched(Outcome.Failed(msg))
        }

        // 装之前先自己验一遍签名：签名不同的话系统只会丢一句「应用未安装」，
        // 用户完全看不出原因。这里提前说清楚，比让系统闷着拒绝好。
        if (!SignCheck.canOverwrite(ctx, apk)) {
            val mine = SignCheck.current(ctx)
            val theirs = SignCheck.ofApk(ctx, apk)
            LogBook.ev(
                "更新", "签名不一致，拒绝安装", "本机=" + SignCheck.short(mine) + " 包=" + SignCheck.short(theirs),
                LogBook.Outcome.DENY, "签名不同，覆盖安装必被系统拒绝"
            )
            return Fetched(
                Outcome.Failed(
                    tr(
                        "下载到的安装包签名和当前应用不一样，系统不会允许覆盖安装（只会显示「应用未安装」）。\n" +
                            "你现在装的可能是 F-Droid 商店版：商店版与本页的官方包签名不同，只能回 F-Droid 更新；" +
                            "确实想换成官方包，需要先卸载（设置与轨迹会一起清掉）再装。",
                        "The downloaded APK is signed differently, so Android will refuse to overwrite " +
                            "(it only says “App not installed”). You may be on the F-Droid build: its signature " +
                            "differs from the official package here, so please update through F-Droid. To switch to " +
                            "the official build, uninstall first (settings and paths are cleared)."
                    )
                ),
                apk
            )
        }
        return Fetched(install(ctx, apk), apk)
    }

    /** 已经下好了（比如上次卡在权限那步），直接再拉一次安装界面 */
    fun retryInstall(ctx: Context, apk: File): Outcome =
        if (apk.exists()) install(ctx, apk)
        else Outcome.Failed(tr("安装包已经不在了，请重新下载", "The APK is gone; please download again"))

    /**
     * 按候选地址顺序下载：每个源失败先原地重试一次，再换下一个源。
     * 全部失败才把最后一个错误抛给界面。
     */
    private fun downloadAny(
        ctx: Context,
        urls: List<String>,
        version: String,
        onProgress: (Long, Long) -> Unit
    ): File {
        val candidates = urls.distinct().filter { Updater.allowedDownload(it) }
        if (candidates.isEmpty()) {
            throw IOException(tr("没有可用的下载地址", "No allowed download address"))
        }
        var lastError: Exception? = null
        for ((index, u) in candidates.withIndex()) {
            val host = try { URL(u).host } catch (_: Exception) { "unknown" }
            for (attempt in 1..2) {
                try {
                    LogBook.ev("更新", "尝试下载源", "第" + (index + 1) + "/" + candidates.size +
                        "个 源=" + host + " 第" + attempt + "次", LogBook.Outcome.INCOMPLETE, "已发起请求")
                    return download(ctx, u, version, onProgress)
                } catch (e: Exception) {
                    lastError = e
                    LogBook.ev("更新", "下载源失败", "源=" + host + " 第" + attempt + "次",
                        LogBook.Outcome.ERROR,
                        if (attempt < 2) "原地重试一次" else "换下一个源", error = LogBook.brief(e))
                    if (e.message?.contains("签名") == true || e.message?.contains("signature", true) == true) {
                        // 签名不对不是网络抖动，换源重试也没用，直接如实报错
                        throw e
                    }
                }
            }
        }
        throw lastError ?: IOException(tr("下载没完成", "Download did not finish"))
    }

    /**
     * 下载安装包到缓存目录。完成时返回文件；任何一步不对都抛异常，由调用方转成提示。
     */
    fun download(
        ctx: Context,
        url: String,
        version: String,
        onProgress: (Long, Long) -> Unit
    ): File {
        if (!Updater.allowedDownload(url)) {
            LogBook.ev("更新", "下载被拒", "地址=" + url, LogBook.Outcome.DENY,
                "地址不在白名单内，直接中止")
            throw IOException(tr("下载地址不在允许的范围内", "Download URL is not an allowed address"))
        }

        LogBook.ev("更新", "开始下载安装包", "版本=" + version + " 地址=" + url,
            LogBook.Outcome.INCOMPLETE, "已发起请求")
        clean(ctx)
        val part = File(dir(ctx), "download.part")
        part.delete()

        val conn = open(url)
        try {
            val total = conn.contentLengthLong
            if (total > MAX_BYTES) throw IOException(tr("安装包比预期大得多，已中止", "The APK is far larger than expected; aborted"))

            val main = Handler(Looper.getMainLooper())
            var lastPush = 0L
            var done = 0L

            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done > MAX_BYTES) throw IOException(tr("安装包比预期大得多，已中止", "The APK is far larger than expected; aborted"))
                        val now = System.currentTimeMillis()
                        if (now - lastPush >= PROGRESS_GAP_MS) {
                            lastPush = now
                            if (total > 0) main.post { onProgress(done, total) }
                        }
                    }
                }
            }
            if (total > 0) main.post { onProgress(done, total) }

            if (total > 0 && done != total) {
                throw IOException(tr("下载不完整（$done / $total 字节）", "Incomplete download ($done / $total bytes)"))
            }
            if (done < MIN_BYTES) {
                throw IOException(tr("下载到的文件太小，可能下到了错误页", "The file is too small; probably an error page"))
            }
            // APK 就是 zip 包，头 2 字节必须是 PK
            val head = ByteArray(4)
            part.inputStream().use { it.read(head) }
            if (!(head[0] == 0x50.toByte() && head[1] == 0x4B.toByte())) {
                throw IOException(tr("下载到的不是安装包（可能被网络劫持或 CDN 出错）", "That is not an APK (network tampering or a CDN error)"))
            }

            // 认包名和版本，确认这就是本应用的这一版
            val info = packageInfo(ctx, part)
            if (info == null || info.first != ctx.packageName) {
                throw IOException(tr("下载到的不是本应用的安装包", "The downloaded file is not this app's APK"))
            }
            val got = info.second
            if (got.isNotBlank() && version.isNotBlank()) {
                val a = Updater.ver(got)
                val b = Updater.ver(version)
                if (a != null && b != null && Updater.cmp(a, b) != 0) {
                    throw IOException(tr("下载到的版本是 v$got，不是 v$version", "Got v$got, expected v$version"))
                }
            }
        } finally {
            conn.disconnect()
        }

        val target = File(dir(ctx), "AutoSwipe-$version.apk")
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            // 个别机型缓存目录不支持改名，退回复制
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        LogBook.ev("更新", "安装包下载完成", "版本=" + version + " 大小=" + target.length() + "B",
            LogBook.Outcome.OK, "已校验包名与版本，可直接安装")
        return target
    }

    /** 读 APK 里的包名与版本号；读不出来返回 null */
    @Suppress("DEPRECATION")
    private fun packageInfo(ctx: Context, apk: File): Pair<String, String>? {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(apk.absolutePath, 0) ?: return null
        return info.packageName to (info.versionName ?: "")
    }

    /** 系统是否已允许本应用安装应用（Android 8 起需要用户单独开一次） */
    fun canInstall(ctx: Context): Boolean = try {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()
    } catch (e: Exception) {
        false
    }

    /** 拉起系统安装界面；没权限时只返回 NeedPermission，让界面去引导 */
    fun install(ctx: Context, apk: File): Outcome {
        if (!canInstall(ctx)) {
            LogBook.ev("更新", "安装被拒", "文件=" + apk.name, LogBook.Outcome.DENY,
                "未授予「安装未知应用」，需引导用户去开")
            return Outcome.NeedPermission
        }
        val uri: Uri = try {
            FileProvider.getUriForFile(ctx, AUTHORITY, apk)
        } catch (e: Exception) {
            LogBook.ev("更新", "安装失败", "文件=" + apk.name, LogBook.Outcome.ERROR,
                "FileProvider 取 URI 失败", error = LogBook.brief(e))
            return Outcome.Failed(tr("没法把安装包交给系统（${e.javaClass.simpleName}）", "Could not hand the APK to the system (${e.javaClass.simpleName})"))
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            ctx.startActivity(intent)
            LogBook.ev("更新", "拉起系统安装界面", "文件=" + apk.name + " 大小=" + apk.length() + "B",
                LogBook.Outcome.OK, "已交给系统安装器，后续由用户确认")
            Outcome.Started
        } catch (e: Exception) {
            LogBook.ev("更新", "拉起安装界面失败", "文件=" + apk.name, LogBook.Outcome.ERROR,
                "startActivity 抛异常", error = LogBook.brief(e))
            Outcome.Failed(tr("没能打开安装界面（${e.javaClass.simpleName}）", "Could not open the installer (${e.javaClass.simpleName})"))
        }
    }

    /** 跳到「允许安装未知应用」的本应用页面；个别机型没有这个页面时退回总设置 */
    fun openInstallPermission(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val direct = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + ctx.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(direct)
                return
            } catch (e: Exception) {
                // 落到下面的通用设置
            }
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                // 什么都不做，用户自己去找
            }
        }
    }

    /** 发请求并手动跟重定向：每一跳都必须是 https + 白名单域名 */
    private fun open(url: String): HttpURLConnection {
        var current = url
        var hops = 0
        while (true) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "AutoSwipe-Android")
            conn.setRequestProperty("Accept", "*/*")
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank() || hops >= MAX_REDIRECTS) {
                    throw IOException(tr("下载地址跳转异常", "Unexpected redirect on the download URL"))
                }
                val next = URL(URL(current), loc).toString()
                if (!Updater.allowedDownload(next)) {
                    throw IOException(tr("下载被转到了不允许的地址", "The download was redirected to a disallowed address"))
                }
                current = next
                hops++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IOException(tr("下载失败（HTTP $code）", "Download failed (HTTP $code)"))
            }
            return conn
        }
    }
}
