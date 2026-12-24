package com.neurotracee.autoswipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 针对本次 bug 修复的离线回归测试（纯 JVM 运行，不需要真机/模拟器）。
 */
class BugFixRegressionTest {

    private fun apkAsset(url: String, name: String = "AutoSwipe-1.1.9.1003.apk") =
        """{"name":"$name","browser_download_url":"$url"}"""

    // ------------------------------------------------------------ 1. 域名白名单与下载跳转

    @Test
    fun atomGitRedirectCdnIsAllowed() {
        assertTrue(Updater.allowedDownload("https://atomgit.com/neurotracee/auto-swipe/releases/download/v1.1.9.1003/AutoSwipe-1.1.9.1003.apk"))
        assertTrue(Updater.allowedDownload("https://file-cdn.gitcode.com/abc/def/AutoSwipe.apk"))
        assertTrue(Updater.allowedDownload("https://asset.cnb.cool/abc.apk"))
        assertTrue(Updater.allowedDownload("https://foruda.gitee.com/abc.apk"))
        // 非 https 或伪装子域一律拒绝
        assertFalse(Updater.allowedDownload("http://file-cdn.gitcode.com/abc.apk"))
        assertFalse(Updater.allowedDownload("https://file-cdn.gitcode.com.evil.example/abc.apk"))
    }

    // ------------------------------------------------------------ 2. Updater.parse

    @Test
    fun parseUsesExactTagPagesAndHonorsIsLatestForCnb() {
        // 模拟 CNB：补传老包时间更晚排在前面，真正最新版排在第 3 位且带 is_latest=true
        val json = """
        [
          {"tag_name":"v1.1.9.1000","prerelease":false,"draft":false,"is_latest":false,"published_at":"2026-12-22T06:55:00Z",
           "body":"旧版","assets":[${apkAsset("https://cnb.cool/neurotracee/auto-swipe/-/releases/download/v1.1.9.1000/AutoSwipe-1.1.9.1000.apk", "AutoSwipe-1.1.9.1000.apk")}]},
          {"tag_name":"v1.1.8.1034","prerelease":false,"draft":false,"is_latest":false,"published_at":"2026-12-22T06:56:00Z",
           "body":"老版","assets":[${apkAsset("https://cnb.cool/neurotracee/auto-swipe/-/releases/download/v1.1.8.1034/AutoSwipe-1.1.8.1034.apk", "AutoSwipe-1.1.8.1034.apk")}]},
          {"tag_name":"v1.1.9.1003","prerelease":false,"draft":false,"is_latest":true,"published_at":"2026-12-22T06:32:06Z",
           "body":"最新版","assets":[${apkAsset("https://cnb.cool/neurotracee/auto-swipe/-/releases/download/v1.1.9.1003/AutoSwipe-1.1.9.1003.apk", "AutoSwipe-1.1.9.1003.apk")}]}
        ]
        """.trimIndent()
        val r = Updater.parse(json, "1.1.9.1000", "https://cnb.cool/neurotracee/auto-swipe/-/releases")
        assertNotNull(r)
        assertEquals("1.1.9.1003", r!!.latest)
        assertTrue(r.hasUpdate)
        assertEquals("1.1.9.1003", r.history.first().version)
        assertEquals("https://cnb.cool/neurotracee/auto-swipe/-/releases/tag/v1.1.9.1003", r.page)
        assertEquals("https://cnb.cool/neurotracee/auto-swipe/-/releases/tag/v1.1.9.1000", r.history[1].page)
        assertEquals("https://cnb.cool/neurotracee/auto-swipe/-/releases/tag/v1.1.8.1034", r.history[2].page)
    }

    @Test
    fun parseHonorsAtomGitReleaseStatusAndBuildsTagPage() {
        val json = """
        [
          {"tag_name":"v1.1.9.1001","release_status":"none","prerelease":false,
           "assets":[{"type":"source","name":"src.zip","browser_download_url":"https://raw.atomgit.com/zip"} ,
                     {"type":"attach","name":"AutoSwipe-1.1.9.1001.apk","browser_download_url":"https://atomgit.com/neurotracee/auto-swipe/releases/download/v1.1.9.1001/AutoSwipe-1.1.9.1001.apk"}]},
          {"tag_name":"v1.1.9.1003","release_status":"latest","prerelease":false,
           "assets":[{"type":"attach","name":"AutoSwipe-1.1.9.1003.apk","browser_download_url":"https://atomgit.com/neurotracee/auto-swipe/releases/download/v1.1.9.1003/AutoSwipe-1.1.9.1003.apk"}]}
        ]
        """.trimIndent()
        val r = Updater.parse(json, "1.1.9.1003", "https://atomgit.com/neurotracee/auto-swipe/releases")!!
        assertEquals("1.1.9.1003", r.latest)
        assertFalse(r.hasUpdate)
        assertEquals("https://atomgit.com/neurotracee/auto-swipe/releases/tag/v1.1.9.1003", r.page)
        assertEquals("https://atomgit.com/neurotracee/auto-swipe/releases/tag/v1.1.9.1001", r.history[1].page)
    }

    @Test
    fun parseSkipsPrereleaseDraftEmptyAndNonApkReleases() {
        val json = """
        [
          {"tag_name":"v1.3.0.0","prerelease":true,"draft":false,
           "assets":[{"name":"AutoSwipe-1.3.0.0.apk","browser_download_url":"https://github.com/neurotracee/auto-swipe/releases/download/v1.3.0.0/AutoSwipe-1.3.0.0.apk"}]},
          {"tag_name":"v1.2.9.0","draft":true,"prerelease":false,
           "assets":[{"name":"AutoSwipe-1.2.9.0.apk","browser_download_url":"https://github.com/neurotracee/auto-swipe/releases/download/v1.2.9.0/AutoSwipe-1.2.9.0.apk"}]},
          {"tag_name":"v1.2.8.0","prerelease":false,"assets":[]},
          {"tag_name":"v1.2.7.0","prerelease":false,"assets":[{"name":"source.zip","browser_download_url":"https://github.com/neurotracee/auto-swipe/releases/download/v1.2.7.0/source.zip"}]},
          {"tag_name":"v1.2.6.0","prerelease":false,"assets":[{"name":"evil.apk","browser_download_url":"https://evil.example/a.apk"}]},
          {"tag_name":"v1.2.5.0","prerelease":false,"html_url":"https://gitee.com/bio234/auto-swipe/releases/tag/v1.2.5.0",
           "assets":[{"name":"app-release.apk","browser_download_url":"https://gitee.com/bio234/auto-swipe/releases/download/v1.2.5.0/AutoSwipe.apk"}]}
        ]
        """.trimIndent()
        val r = Updater.parse(json, "1.2.4.0", "https://gitee.com/bio234/auto-swipe/releases")!!
        assertEquals("1.2.5.0", r.latest)
        assertEquals(1, r.history.size)
        // app-release.apk 文件名里没版本号：退回 tag 的版本号，下载地址仍指向 APK 本身而不是网页
        assertTrue(r.url.endsWith(".apk"))
        assertEquals("https://gitee.com/bio234/auto-swipe/releases/tag/v1.2.5.0", r.page)
        // 全列表都没有可下载的 APK 时返回 null（触发换下一个源，而不是拿网页去下载）
        assertNull(Updater.parse("""[{"tag_name":"v9.9.9.9","assets":[]}]""", "1.0.0.0", "https://gitee.com/bio234/auto-swipe/releases"))
    }

    @Test
    fun channelsRequestEnoughPageSize() {
        assertTrue(Updater.CNB.api.contains("page_size=100"))
        assertTrue(Updater.ATOMGIT.api.contains("per_page=100"))
        assertTrue(Updater.GITEE.api.contains("per_page=100"))
        assertTrue(Updater.GITHUB.api.contains("per_page=100"))
    }

    // ------------------------------------------------------------ 3. ReleaseDigest 摘要

    @Test
    fun digestDoesNotTreatTimestampAsBrief() {
        // 对齐仓库实际 v1.1.9.1003 正文模板：<h2 id="english">English</h2> + 「### 下载...」子标题
        val body = """
            # 1.1.9.1003 · 更新源回退后下载同步改道，更新说明框缩短

            **中文 | [English](#english)**

            更新级别：建议

            发布时间：2026-12-22（北京时间）· 适用于 Android（minSdk 26）

            ## 这次改了什么

            ### 下载安装包跟随本次检查结果

            - 自动模式下，如果本次检查是回退到某个源才成功的，本次下载就把那个刚成功的源排到第一位；

            ### 更新说明框缩短并独立滚动

            - Release 说明框最大高度从 280dp 缩到 176dp；

            ## 升级方式

            设置 → 关于与开源信息 → 检查更新，或直接下载附件覆盖安装。

            点击返回首页README → https://github.com/neurotracee/auto-swipe/blob/main/README.md

            ---

            <h2 id="english">English</h2>

            # 1.1.9.1003 · Download follows the working source

            Update level: recommended

            Published 2026-12-22 (Beijing time) · Android (minSdk 26)

            ## What changed

            ### APK download follows the working source

            - When the check falls back to another source, APK download tries that source first;

            ## Upgrade

            Check updates in Settings.

            Click to return to README → https://github.com/neurotracee/auto-swipe/blob/main/README.md
        """.trimIndent()
        val d = ReleaseDigest.of(body)
        assertNotNull(d.zh)
        assertNotNull(d.en)
        val zh = d.zh!!
        val en = d.en!!
        assertFalse("zh brief was: " + zh.brief, zh.brief.contains("发布时间"))
        assertFalse("en brief was: " + en.brief, en.brief.contains("Published", ignoreCase = true))
        assertFalse("en brief should not be Chinese: " + en.brief, Regex("[\\u4e00-\\u9fff]").containsMatchIn(en.brief))
        assertFalse("zh brief must not be upgrade instructions: " + zh.brief, zh.brief.contains("关于与开源信息"))
        assertTrue("zh brief should describe feature: " + zh.brief, zh.brief.contains("回退") || zh.brief.contains("下载"))
        assertTrue("zh items: " + zh.items.map { it.title }, zh.items.any { it.title.contains("下载安装包跟随") })
        assertTrue("en items: " + en.items.map { it.title }, en.items.any { it.title.contains("APK download") })
        assertTrue(zh.items.all { n -> n.lines.none { it.contains("返回首页") } })
    }

    // ------------------------------------------------------------ 4. 轨迹抽稀与录制分段节奏

    @Test
    fun simplifyAlwaysKeepsExactEndpoints() {
        for (n in 2..160) {
            val pts = (0 until n).map { PathCodec.PT(it / n.toFloat(), 0.5f, it * 7L) }
            val out = PathCodec.simplify(pts, 36)
            assertEquals(pts.first(), out.first())
            assertEquals(pts.last(), out.last())
        }
    }

    @Test
    fun segmentRecordedKeepsRhythmAndExactTotal() {
        // 前 3 段慢（每段间隔 200ms），后 7 段快（每段间隔 20ms），总跨度 740ms
        val ts = listOf(0L, 200, 400, 600, 620, 640, 660, 680, 700, 740)
        val total = 740L
        val parts = PathCodec.segmentRecorded(ts, total, minSegMs = 40L, maxSegs = 6)
        assertEquals(total, parts.sumOf { it.second })
        assertTrue(parts.all { it.second >= 40L })
        assertEquals(0, parts.first().first)
        // 起始下标严格递增且不越界
        for (i in 0 until parts.size - 1) {
            assertTrue(parts[i].first < parts[i + 1].first)
        }
        assertTrue(parts.last().first < ts.lastIndex)
        // 慢的前半段时长占比应明显大于快的后半段
        assertTrue(parts.first().second > parts.last().second)

        // 极端参数：时间戳全相等、极小总时长，仍满足总时长守恒且每段为正
        val sameTs = List(30) { 100L }
        val tiny = PathCodec.segmentRecorded(sameTs, 60L, minSegMs = 40L, maxSegs = 6)
        assertEquals(60L, tiny.sumOf { it.second })
        assertTrue(tiny.all { it.second > 0L })
        val single = PathCodec.segmentRecorded(listOf(0L), 520L)
        assertEquals(listOf(0 to 520L), single)
    }

    // ------------------------------------------------------------ 5. 环形菜单方向判定

    @Test
    fun radialMenuSectorsAreCenteredAndCancelAtHub() {
        // 4 片：0=上，1=右，2=下，3=左
        assertEquals(-1, radialPickIndex(0f, 0f, 4, rIn = 100f, rOut = 220f))
        assertEquals(-1, radialPickIndex(30f, 0f, 4, rIn = 100f, rOut = 220f)) // 中心盘内取消
        assertEquals(-1, radialPickIndex(1000f, 0f, 4, rIn = 100f, rOut = 220f)) // 甩太远取消
        assertEquals(0, radialPickIndex(0f, -160f, 4, rIn = 100f, rOut = 220f))   // 正上
        assertEquals(1, radialPickIndex(160f, 0f, 4, rIn = 100f, rOut = 220f))    // 正右
        assertEquals(2, radialPickIndex(0f, 160f, 4, rIn = 100f, rOut = 220f))    // 正下
        assertEquals(3, radialPickIndex(-160f, 0f, 4, rIn = 100f, rOut = 220f))   // 正左
        // 菜单被推离球心 231px 时，trackDelta(0,0) 等价于 dx=0,dy=0 依然落中心取消圈
        assertEquals(-1, radialPickIndex(0f, 0f, 4, rIn = 110f, rOut = 250f))

        // 遍历所有角度、1..8 片，下标必须始终落在合法范围
        for (n in 1..8) {
            for (deg in -180..180) {
                val rad = Math.toRadians(deg.toDouble())
                val dx = (Math.sin(rad) * 160.0).toFloat()
                val dy = (-Math.cos(rad) * 160.0).toFloat()
                val idx = radialPickIndex(dx, dy, n, rIn = 100f, rOut = 220f)
                assertTrue("idx=$idx out of range for n=$n deg=$deg", idx in 0 until n)
            }
        }
    }

    // ------------------------------------------------------------ 6. 日志多行归属一致性

    @Test
    fun logContinuationLinesFollowHeaderForReadCountAndDelete() {
        val lines = listOf(
            "2026-12-23 10:00:00.000 I/App      启动",
            "2026-12-23 11:00:00.000 E/Crash    线程 main 崩了：java.lang.RuntimeException",
            "    java.lang.RuntimeException: boom",
            "        at com.example.Main.onCreate(Main.kt:10)",
            "2026-12-23 12:00:00.000 I/翻页      执行滑动"
        )
        val t1 = LogBook.startOfDay(2026, 11, 23) + 10 * 3600_000L
        val t11 = t1 + 3600_000L

        // 只查 10:00–11:00：崩溃的 2 行堆栈续行必须一起被读到
        val (readHit, readKeep) = LogBook.partitionByRange(lines, t1, t11 + 999L)
        assertEquals(4, readHit.size)
        assertEquals(1, readKeep.size)

        // 只删 11:00 那一刻：标题 + 2 行堆栈一起删掉，绝不留孤儿堆栈残行；10 点和 12 点保留
        val (delHit, delKeep) = LogBook.partitionByRange(lines, t11, t11 + 999L)
        assertEquals(3, delHit.size)
        assertEquals(listOf(lines[0], lines[4]), delKeep)

        // 全部区间包含续行
        val (allHit, allMiss) = LogBook.partitionByRange(lines, 0L, Long.MAX_VALUE)
        assertEquals(5, allHit.size)
        assertEquals(0, allMiss.size)
    }
}
