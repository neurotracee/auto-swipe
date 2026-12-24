package com.neurotracee.autoswipe

import com.neurotracee.autoswipe.ui.tr
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.TimeZone

/**
 * 检查更新：Gitee / CNB / AtomGit / GitHub 四通道。
 *
 * 只向发布页读一次公开的发布列表，不发送任何本地内容。
 * 用系统自带的 HttpURLConnection + org.json，不额外引依赖，也不放宽证书校验。
 *
 * 默认（auto）：国内环境 Gitee → CNB → AtomGit → GitHub；海外环境 GitHub 提到最前，
 * 每个源失败先原地重试一次再换下一个，连不上、解析失败或没有安卓包都算失败，全部失败才报错。
 * 设置里明确选了 Gitee / CNB / AtomGit / GitHub 时视为「强制只用该源」，检查更新与下载都不自动回退。
 *
 * 版本号优先从安装包文件名里取（AutoSwipe-1.0.0.1.apk），
 * 文件名没带版本号时退回 release 的 tag（v1.0.0.1）。
 *
 * 更新级别由发布正文决定，只有两档，都只是「建议」，用户永远能关掉：
 * - 正文里写「更新级别：强烈建议」→ 强烈建议更新（提醒更醒目，关掉前多说一句挽留）；
 * - 没写 / 写成「更新级别：建议」→ 普通建议更新。
 * 没有任何「不更新就不给用」的路径。
 */
object Updater {

    // 发布仓库：仓库名与本地其他端保持一致的命名习惯
    const val GITHUB_REPO = "neurotracee/auto-swipe"
    const val GITEE_REPO = "bio234/auto-swipe"
    const val CNB_REPO = "neurotracee/auto-swipe"
    const val ATOMGIT_REPO = "neurotracee/auto-swipe"

    /** 允许设置里强制指定的源；auto 表示按环境自动选择并允许回退 */
    val SOURCE_IDS = listOf("gitee", "cnb", "atomgit", "github")

    /** 网络不通时唯一还能用的地址：发布页 */
    const val RELEASES_PAGE = "https://github.com/$GITHUB_REPO/releases/latest"
    const val GITEE_PAGE = "https://gitee.com/$GITEE_REPO/releases/latest"
    const val CNB_PAGE = "https://cnb.cool/$CNB_REPO/-/releases"
    const val ATOMGIT_PAGE = "https://atomgit.com/$ATOMGIT_REPO/releases"

    /** 本平台安装包的后缀 */
    private const val ASSET_SUFFIX = ".apk"

    /** 弹窗里最多能往回翻几版：留够「好几个版本没更新」的人看说明 */
    const val MAX_HISTORY = 6

    /**
     * 允许的下载域名：GitHub 的发布资产走 objects./release-assets. 两个 CDN，
     * Gitee 的附件走 gitee.com（含 foruda.gitee.com）；CNB 附件走 cnb.cool（含 asset.cnb.cool）；
     * AtomGit 的附件实际存放在 gitcode.com CDN（如 file-cdn.gitcode.com，下载必跳到这里）。
     * 白名单外的一律只给发布页。
     */
    val ALLOWED_HOSTS = listOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "codeload.github.com",
        "gitee.com",
        "cnb.cool",
        "api.cnb.cool",
        "atomgit.com",
        "api.atomgit.com",
        "gitcode.com"
    )

    // 每个源失败（连不上 / 超时 / 解析失败）先原地重试一次，再换下一个源。
    // 国内源偶尔会瞬时抖动，直接换走得绕一整圈。
    private const val SOURCE_ATTEMPTS = 2

    /** 一条更新通道 */
    data class Channel(val name: String, val label: String, val api: String, val page: String)

    val GITHUB = Channel(
        "github", "GitHub",
        "https://api.github.com/repos/$GITHUB_REPO/releases?per_page=100", RELEASES_PAGE
    )
    // Gitee 的 /releases 默认按创建时间「从旧到新」返回，只取第一页等于只看到最老的 20 条，
    // 最新几版根本不在返回里（1.1.8.0 就是这么被读成 latest=1.1.4.0 的）。
    // 显式要倒序，才会把最新版放在第一页。
    val GITEE = Channel(
        "gitee", "Gitee",
        "https://gitee.com/api/v5/repos/$GITEE_REPO/releases" +
            "?per_page=100&sort=created_at&direction=desc", GITEE_PAGE
    )
    // CNB 的公开页面接口不带令牌也能读，但必须带 Accept: application/json；带 /api 的接口要登录。
    // 默认一页只回 10 条且按资产/发布创建时间倒序（补传老包会把老版本顶到最前），必须显式加大分页。
    val CNB = Channel(
        "cnb", "CNB",
        "https://cnb.cool/$CNB_REPO/-/releases?page=1&page_size=100", CNB_PAGE
    )
    // AtomGit 的 Release 列表允许匿名读取；接口偶发 429 时自动回退到下一个源。
    // 同样要取满一页并按版本号排序，避免补传旧版挤掉新版。
    val ATOMGIT = Channel(
        "atomgit", "AtomGit",
        "https://api.atomgit.com/api/v5/repos/$ATOMGIT_REPO/releases?per_page=100",
        ATOMGIT_PAGE
    )

    /**
     * 一个可翻阅的版本条目。弹窗里左右滑动就是翻这一串；
     * 「立即更新」始终安装第 0 条（最新那版），翻页只翻说明；
     * 只有「保存 vX 安装包」才会保存当前翻到的那一条。
     */
    data class Entry(
        val version: String,
        /** 这一版自己的安装包地址；取不到时退回该版的发布页 */
        val url: String,
        /** 这一版的发布页，用来点「具体详见发布页」 */
        val page: String,
        val strong: Boolean,
        /** 发布日期（yyyy-mm-dd），读不到就是空串 */
        val date: String,
        val digest: ReleaseDigest.Digest?,
        /** 发布正文原文：弹窗里图文说明用（图片 / 动图 / 标题都能还原出来） */
        val rawBody: String = ""
    )

    data class Result(
        val ok: Boolean,
        val current: String,
        val latest: String = "",
        val hasUpdate: Boolean = false,
        val url: String = RELEASES_PAGE,
        val detail: String = "",
        /** 强烈建议：发布正文里标了「更新级别：强烈建议」。仍然可以关掉，只是关的时候多劝一句 */
        val strong: Boolean = false,
        /** 这次结果来自哪个通道：Gitee / CNB / AtomGit / GitHub */
        val channel: String = "",
        /** 这次成功通道的固定 id（gitee / cnb / atomgit / github），只用于本次更新内调整下载顺序 */
        val channelId: String = "",
        /** 发布正文拆出来的弹窗文案：一行摘要 + 按平台归类的详细条目 */
        val digest: ReleaseDigest.Digest? = null,
        /** 这个通道的发布页：详细说明都在那儿 */
        val page: String = RELEASES_PAGE,
        /**
         * 本来该走的是哪个通道，但它连不上、于是换了一个。
         * 空串表示没有发生切换；界面上据实说明一句，用户就不会以为「明明选了 Gitee 怎么用了 GitHub」。
         */
        val fallbackFrom: String = "",
        /**
         * 最新的若干正式版（按版本号从高到低，最多 [MAX_HISTORY] 条；平台标了最新版标记时第 0 条为该标记版本）。
         * 第 0 条永远是「立即更新」要装的那一版。
         */
        val history: List<Entry> = emptyList()
    )

    /** 下载地址是否可信：必须 https，域名在白名单内（含其子域） */
    fun allowedDownload(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = try {
            URL(url).host?.lowercase() ?: return false
        } catch (e: Exception) {
            return false
        }
        if (!url.startsWith("https://", ignoreCase = true)) return false
        return ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /**
     * auto 时是否把国内镜像放第一位：
     * 中文系统，或系统时区为 UTC+8，都优先 Gitee → CNB → AtomGit → GitHub；
     * 非中文且不在 UTC+8（典型海外环境）则把 GitHub 放第一位。
     * 显式选择由 [resolve] 处理，不经过这里。
     */
    fun preferGitee(): Boolean {
        val lang = Locale.getDefault().language.lowercase()
        if (lang == "zh") return true
        val tz = TimeZone.getDefault()
        return tz.rawOffset == 8 * 60 * 60 * 1000
    }

    /** 设置里的更新源解析成「是否优先国内镜像」；auto 跟随环境，显式选择优先 */
    fun resolve(source: String? = "auto"): Boolean = when ((source ?: "auto").lowercase()) {
        "github" -> false
        "gitee" -> true
        else -> preferGitee()
    }

    /** 国内默认 Gitee → CNB → AtomGit → GitHub；海外环境时 GitHub 提到最前 */
    fun order(preferGitee: Boolean = true): List<Channel> =
        if (preferGitee) listOf(GITEE, CNB, ATOMGIT, GITHUB)
        else listOf(GITHUB, GITEE, CNB, ATOMGIT)

    /** 设置值是否强制指定了某一个源（不是 auto） */
    fun isForced(source: String? = "auto"): Boolean =
        (source ?: "auto").lowercase() in SOURCE_IDS

    /**
     * 当前更新源对应的通道列表：
     * - auto：按环境给出默认顺序，允许逐源回退；
     * - gitee / cnb / atomgit / github：只返回该通道，强制只用它，失败也不换源。
     */
    fun channels(source: String? = "auto"): List<Channel> {
        val key = (source ?: "auto").lowercase()
        if (key in SOURCE_IDS) {
            val forced = listOf(GITEE, CNB, ATOMGIT, GITHUB).firstOrNull { it.name == key }
            if (forced != null) return listOf(forced)
        }
        return order(resolve("auto"))
    }

    /**
     * 本次更新内的下载通道顺序。
     *
     * auto 模式下，如果检查更新是回退到某个源才成功的（结果里的 channelId），
     * 本次下载就把这个刚才可用的源排到第一位，剩下的源仍按原顺序全部保留；
     * 这只是一次性的顺序调整，不会把任何源永久拉黑，下次检查仍按默认顺序重新尝试。
     * 强制源模式不做任何重排，永远只走用户指定的那一个。
     */
    fun downloadChannels(source: String? = "auto", preferredChannel: String? = null): List<Channel> {
        val base = channels(source)
        if (isForced(source) || preferredChannel.isNullOrBlank()) return base
        val preferred = base.firstOrNull { it.name == preferredChannel.lowercase() } ?: return base
        return listOf(preferred) + base.filterNot { it.name == preferred.name }
    }

    /**
     * 生成某一版安装包在四个源上的候选下载地址，顺序与检查更新一致；
     * 本次检查若发生自动回退，则把成功的那个源排到候选列表第一位（其余源仍保留兜底）。
     * 下载时按顺序逐个试：前一个源连不上、返回错误或校验不通过，就自动换下一个。
     */
    fun downloadCandidates(
        version: String,
        source: String = "auto",
        preferredChannel: String? = null
    ): List<String> {
        val tag = "v" + version.trim().removePrefix("v")
        val name = "AutoSwipe-" + tag.removePrefix("v") + ".apk"
        val tail = "$tag/" + java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        val byName = mapOf(
            "gitee" to "https://gitee.com/$GITEE_REPO/releases/download/$tail",
            "cnb" to "https://cnb.cool/$CNB_REPO/-/releases/download/$tail",
            "atomgit" to "https://atomgit.com/$ATOMGIT_REPO/releases/download/$tail",
            "github" to "https://github.com/$GITHUB_REPO/releases/download/$tail"
        )
        return downloadChannels(source, preferredChannel)
            .mapNotNull { byName[it.name] }
            .filter { allowedDownload(it) }
    }

    fun check(current: String, source: String = "auto"): Result {
        val errors = ArrayList<String>()
        var noAsset: Channel? = null
        val ordered = channels(source)
        val forced = isForced(source)
        val wanted = ordered.first()
        LogBook.ev("更新", "检查更新", "当前=" + current + " 源=" + source +
            " 强制=" + (if (forced) "是" else "否") +
            " 顺序=" + ordered.joinToString(">") { it.label }, LogBook.Outcome.INCOMPLETE, "已发起请求")

        for (ch in ordered) {
            var text: String? = null
            var lastError: Exception? = null
            for (attempt in 1..SOURCE_ATTEMPTS) {
                try {
                    text = fetch(ch.api)
                    lastError = null
                    break
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < SOURCE_ATTEMPTS) {
                        LogBook.ev("更新", "同一源重试一次", "通道=" + ch.label + " 第" + attempt + "次失败",
                            LogBook.Outcome.INCOMPLETE, "原地重试后再换下一个源", error = LogBook.brief(e))
                    }
                }
            }
            if (text == null) {
                val e = lastError
                errors.add(ch.label + ": " + (e?.message ?: e?.javaClass?.simpleName ?: "request failed"))
                LogBook.ev("更新", "拉取发布列表失败", "通道=" + ch.label,
                    LogBook.Outcome.ERROR, "已重试一次，换下一个源", error = e?.let { LogBook.brief(it) } ?: "")
                continue
            }
            val got = try {
                parse(text, current, ch.page)
            } catch (e: Exception) {
                errors.add(ch.label + ": JSON " + (e.message ?: "parse error"))
                continue
            }
            if (got == null) {
                errors.add(ch.label + tr(": 没有适用于安卓的安装包", ": no Android package found"))
                noAsset = ch
                continue
            }
            return got.copy(
                channel = ch.label,
                channelId = ch.name,
                fallbackFrom = if (ch.label == wanted.label) "" else wanted.label
            ).also {
                LogBook.ev("更新", "检查更新完成", "通道=" + it.channel,
                    LogBook.Outcome.OK, "latest=" + it.latest + " 有更新=" + it.hasUpdate)
            }
        }

        val detail = errors.joinToString(" | ")
        if (noAsset != null) {
            LogBook.ev("更新", "检查更新完成", "通道=" + noAsset.label,
                LogBook.Outcome.INCOMPLETE, "没有安卓安装包，给出发布页兜底")
            return Result(ok = false, current = current, url = noAsset.page, detail = detail)
        }
        LogBook.ev("更新", "检查更新失败", "已试=" + ordered.size + " 个源",
            LogBook.Outcome.ERROR, if (forced) "强制源不可用" else "所有通道都不可用", error = detail.take(300))
        val failDetail = if (forced) {
            tr("你已强制只使用 ${wanted.label}，但这次没有读到可用版本。可以换回「自动」或其他源再试，或检查网络。",
                "You forced ${wanted.label} only, but no usable release could be read. Switch back to Auto or another source, or check your network.") +
                (if (detail.isBlank()) "" else "\n$detail")
        } else {
            tr("连不上 Gitee、CNB、AtomGit 和 GitHub，可能是网络、代理或安全软件拦住了。", "Cannot reach Gitee, CNB, AtomGit or GitHub — network, proxy or a security app may be blocking them.") +
                (if (detail.isBlank()) "" else "\n$detail")
        }
        return Result(ok = false, current = current, detail = failDetail)
    }

    /**
     * 解析一段 releases JSON。返回 null 表示「没有本平台的安装包」。
     * - 跳过草稿、预发布（prerelease）版本；
     * - 只收带白名单内 APK 下载地址的条目，没有 APK 的版本不拿 tag 或网页地址冒充；
     * - 最新版优先取平台标记（CNB is_latest / AtomGit release_status=latest），没标记再按版本号最高取；
     * - Gitee / CNB / AtomGit 的接口不返回 html_url 时，按 tag 拼出精确发布页，方便「这一版的发布页」直达。
     */
    fun parse(text: String, current: String, pageFallback: String): Result? {
        val cur = ver(current) ?: intArrayOf(0, 0, 0, 0)
        val arr = JSONArray(text)
        val entries = ArrayList<Entry>()
        val markedLatest = ArrayList<Entry>()

        for (i in 0 until arr.length()) {
            val rel = arr.optJSONObject(i) ?: continue
            if (rel.optBoolean("draft") || rel.optBoolean("prerelease")) continue
            val tag = rel.optString("tag_name").trim()
            val tagPage = tagPageUrl(tag, pageFallback)
            val rawHtml = rel.optString("html_url")
            val page = when {
                rawHtml.isNotBlank() && allowedDownload(rawHtml) -> rawHtml
                tagPage.isNotBlank() && allowedDownload(tagPage) -> tagPage
                else -> pageFallback
            }
            val body = rel.optString("body")
            val strong = isStrongUpdate(body)
            // GitHub 给 published_at，Gitee 给 created_at；都只取到「天」
            val date = rel.optString("published_at").ifBlank { rel.optString("created_at") }.take(10)
            val isMarked = rel.optBoolean("is_latest", false) ||
                rel.optString("release_status").equals("latest", ignoreCase = true)

            val assets = rel.optJSONArray("assets") ?: continue

            // 一条发布里可能有多个安装包，取版本号最高的那个当这一版的下载地址
            var entryVer: IntArray? = null
            var entryUrl = ""
            // 安装包名里没写版本（如 app-release.apk）时留个兜底地址，版本号改从 tag 取
            var apkUrl: String? = null
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val name = a.optString("name")
                if (!name.lowercase().endsWith(ASSET_SUFFIX)) continue
                val raw = a.optString("browser_download_url").ifBlank { a.optString("url") }
                if (!allowedDownload(raw)) continue
                val url = raw
                if (apkUrl == null) apkUrl = url
                val v = ver(name) ?: continue
                val old = entryVer
                if (old == null || cmp(v, old) > 0) {
                    entryVer = v
                    entryUrl = url
                }
            }
            if (apkUrl == null) continue
            // 版本号优先取安装包名里的；取不到就用这条发布自己的 tag（v1.1.2.0 → 1.1.2.0）
            val vv = entryVer ?: ver(tag) ?: continue
            val dl = if (entryVer != null) entryUrl else apkUrl!!
            val entry = Entry(fmt(vv), dl, page, strong, date, ReleaseDigest.of(body), body)
            entries.add(entry)
            if (isMarked) markedLatest.add(entry)
        }

        // 按版本号从高到低，同版本只留一条，最多留 MAX_HISTORY 条
        val sorted = entries
            .sortedWith { a, b ->
                val va = ver(a.version) ?: intArrayOf(0, 0, 0, 0)
                val vb = ver(b.version) ?: intArrayOf(0, 0, 0, 0)
                -cmp(va, vb)
            }
            .distinctBy { it.version }
            .take(MAX_HISTORY)

        val top = markedLatest.maxWithOrNull { a, b ->
            cmp(ver(a.version) ?: intArrayOf(0, 0, 0, 0), ver(b.version) ?: intArrayOf(0, 0, 0, 0))
        } ?: sorted.firstOrNull()

        top?.let {
            val tv = ver(it.version) ?: intArrayOf(0, 0, 0, 0)
            // history 第 0 条必须就是 latest，界面把 history[0] 当作「立即更新」的目标版本
            val history = if (sorted.firstOrNull()?.version == it.version) sorted
            else listOf(it) + sorted.filter { e -> e.version != it.version }.take(MAX_HISTORY - 1)
            return Result(
                ok = true,
                current = current,
                latest = it.version,
                hasUpdate = cmp(tv, cur) > 0,
                url = it.url,
                strong = it.strong,
                digest = it.digest,
                page = it.page,
                history = history
            )
        }
        return null
    }

    /** 三家不返回 html_url 的平台按 tag 拼精确发布页；其余平台退回列表页 */
    private fun tagPageUrl(tag: String, pageFallback: String): String {
        if (tag.isBlank()) return pageFallback
        val t = java.net.URLEncoder.encode(tag, "UTF-8").replace("+", "%20")
        return when {
            pageFallback.contains("cnb.cool") -> "https://cnb.cool/$CNB_REPO/-/releases/tag/$t"
            pageFallback.contains("atomgit.com") -> "https://atomgit.com/$ATOMGIT_REPO/releases/tag/$t"
            pageFallback.contains("gitee.com") -> "https://gitee.com/$GITEE_REPO/releases/tag/$t"
            else -> pageFallback
        }
    }

    /**
     * 发布正文里的更新级别标记。只认行首的两种写法：
     * - 单独一行「更新级别：强烈建议」（普通建议写「更新级别：建议」或干脆不写）
     * - 单独一行的旧注释 <!-- update:force -->（兼容早期写法，降级成「强烈建议」）
     * 刻意不认正文里出现的「强烈建议」几个字，避免正文举例时误判。
     */
    private val STRONG_RE = Regex(
        "^[ \\t]*(?:更新级别\\s*[：:]\\s*强烈建议|<!--\\s*update\\s*:\\s*force\\s*-->)",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )

    fun isStrongUpdate(body: String?): Boolean =
        !body.isNullOrBlank() && STRONG_RE.containsMatchIn(body)

    /** 取版本号的前四段（主.次.修订.补丁）；不足四段补 0，取不到返回 null */
    fun ver(text: String): IntArray? {
        val m = VER_RE.find(text) ?: return null
        return intArrayOf(
            m.groupValues[1].toIntOrNull() ?: 0,
            m.groupValues[2].toIntOrNull() ?: 0,
            m.groupValues[3].toIntOrNull() ?: 0,
            m.groupValues[4].toIntOrNull() ?: 0
        )
    }

    /** 四段版本号：主.次.修订.补丁。老的三段写法（1.0.1）在这里补 0，与 1.0.1.0 同版 */
    private val VER_RE = Regex("(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?")

    fun cmp(a: IntArray, b: IntArray): Int {
        for (i in 0 until 4) {
            val x = if (i < a.size) a[i] else 0
            val y = if (i < b.size) b[i] else 0
            if (x != y) return if (x > y) 1 else -1
        }
        return 0
    }

    fun fmt(v: IntArray): String = "${v[0]}.${v[1]}.${v[2]}.${v[3]}"

    private fun fetch(api: String): String {
        val conn = URL(api).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", "AutoSwipe-Android")
        // 四个源都接受 application/json；CNB 不带这个头会返回 406
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw RuntimeException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

/** 给测试用的假数据入口：解析一段 JSON 文本，不发网络请求 */
internal fun parseReleasesForTest(text: String, current: String): Updater.Result {
    return Updater.parse(text, current, Updater.RELEASES_PAGE)
        ?: Updater.Result(false, current, detail = "no apk")
}

