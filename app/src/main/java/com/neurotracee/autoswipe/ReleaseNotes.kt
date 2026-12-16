package com.neurotracee.autoswipe

/**
 * 发布正文 → 更新弹窗里真正能看懂的「图文说明」。
 *
 * 为什么另起一份、不用 [ReleaseDigest]：Digest 是给「一句话摘要 + 按平台分组条目」
 * 那种窄弹窗用的，只留纯文字，图片和动图会被整段扔掉；而发布正文里最常见的恰恰是
 * 一张演示动图（GIF）加一行小字说明。这里把正文拆成块：
 *
 * - 标题 / 段落 / 列表项 / 引用（`> `） / 小字说明（`<sub>`）
 * - 图片：Markdown 的 `![alt](url)` 和旧正文里的 `<p align="center"><img src=... width="46%"></p>` 都认
 *
 * 解析只做「看得懂就显示」：认不出的 HTML 标签直接脱掉，绝不把 `<p align="center">`
 * 这种原始记号糊到用户脸上。图片的下载与动画由界面层负责（这里只出 URL）。
 */
object ReleaseNotes {

    sealed class Block {
        data class Heading(val level: Int, val text: String) : Block()
        data class Para(val text: String, val quote: Boolean = false) : Block()
        data class Bullet(val text: String) : Block()
        data class Caption(val text: String) : Block()
        /** widthPct 是相对弹窗宽度的百分比（25–100） */
        data class Image(val url: String, val alt: String, val widthPct: Int) : Block()
    }

    private const val MAX_IMAGES = 8
    private const val MAX_BLOCKS = 120

    private val IMG_TAG = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val SUB_BLOCK = Regex("""<sub\b[^>]*>(.*?)</sub>""", RegexOption.IGNORE_CASE)
    private val MD_IMAGE = Regex("""!\[([^\]]*)]\(\s*([^)\s]+)(?:\s+"[^"]*")?\s*\)""")
    private val MD_HEAD = Regex("""^(#{1,6})\s+(.*)$""")
    private val FENCE = Regex("""^\s*(`{3,}|~{3,})""")
    private val HTML_COMMENT = Regex("""<!--.*?-->""")
    private val TAG = Regex("""</?[a-zA-Z][^>]*>""")
    private val QUOTE = Regex("""^(?:>\s?)+""")
    private val BULLET = Regex("""^\s*[-*+]\s+""")
    private val NUMBERED = Regex("""^\s*\d+\s*[.、)]\s+""")
    private val HR = Regex("""^\s*(?:-{3,}|\*{3,}|_{3,})\s*$""")

    private val SKIP_LINE = listOf(
        Regex("""更新级别\s*[：:]"""),
        Regex("""^\s*\*{0,2}\s*update\s*level\s*[：:]""", RegexOption.IGNORE_CASE),
        Regex("""^\s*发布时间\s*[：:]"""),
        Regex("""^\s*\*{0,2}\s*published\b""", RegexOption.IGNORE_CASE),
        Regex("""点击返回首页\s*README"""),
        Regex("""^\s*click\s+to\s+return\s+to\s+the\s+readme""", RegexOption.IGNORE_CASE),
        Regex("""^\s*<h2\b[^>]*>\s*english\s*</h2>\s*$""", RegexOption.IGNORE_CASE),
        Regex("""^\s*\*{0,2}\s*中文\s*\|"""),
        Regex("""^\s*\*{0,2}\s*english\s*\|""", RegexOption.IGNORE_CASE)
    )

    fun blocks(body: String?, en: Boolean): List<Block> {
        val section = ReleaseDigest.sectionFor(body, en)
        if (section.isBlank()) return emptyList()
        val out = ArrayList<Block>()
        val para = ArrayList<String>()
        var inCode = false
        var images = 0

        fun add(b: Block) {
            if (out.size < MAX_BLOCKS) out.add(b)
        }

        fun flushPara() {
            if (para.isEmpty()) return
            val text = para.joinToString(" ").trim()
            para.clear()
            if (text.isNotBlank()) add(Block.Para(cleanInline(text)))
        }

        fun emitImage(url: String, alt: String, widthPct: Int) {
            if (images >= MAX_IMAGES) return
            if (!url.startsWith("https://", ignoreCase = true) &&
                !url.startsWith("http://", ignoreCase = true)
            ) return
            images++
            add(Block.Image(url.trim(), alt.trim(), widthPct.coerceIn(25, 100)))
        }

        for (raw in section.replace("\r\n", "\n").replace("\r", "\n").split("\n")) {
            var s = raw.trim()
            if (FENCE.containsMatchIn(s)) { inCode = !inCode; continue }
            if (inCode) continue
            if (s.isEmpty()) { flushPara(); continue }
            s = HTML_COMMENT.replace(s, "").trim()
            if (s.isEmpty()) continue
            if (HR.matches(s)) { flushPara(); continue }

            // ---- 小字说明：整行就是一个 <sub>（外面常包着 <p align="center">） ----
            val restAfterSub = SUB_BLOCK.replace(s) { m -> "\u0000" + m.groupValues[1] + "\u0000" }.trim()
            if (restAfterSub.contains('\u0000')) {
                flushPara()
                // 拆成 普通文字 / 小字说明 两截；图片另外算
                for (part in restAfterSub.split('\u0000')) {
                    val p = TAG.replace(part, "").trim()
                    if (p.isNotEmpty()) add(Block.Caption(cleanInline(p)))
                }
                continue
            }

            // ---- 图片：HTML <img>（旧正文）与 Markdown ![alt](url) ----
            var handledImage = false
            for (m in IMG_TAG.findAll(s)) {
                val tag = m.value
                val src = attr(tag, "src")
                if (src.isNotBlank()) {
                    flushPara()
                    emitImage(src, attr(tag, "alt"), widthFrom(tag))
                    handledImage = true
                }
            }
            if (handledImage) {
                s = IMG_TAG.replace(s, "").trim()
                s = TAG.replace(s, "").trim()
                if (s.isEmpty()) continue
            }
            if (MD_IMAGE.containsMatchIn(s)) {
                flushPara()
                MD_IMAGE.findAll(s).forEach { m ->
                    emitImage(m.groupValues[2], m.groupValues[1], 100)
                }
                s = MD_IMAGE.replace(s, "").trim()
                s = TAG.replace(s, "").trim()
                if (s.isEmpty()) continue
            }

            // ---- 剩下的可能还带 <p> / <b> / <br> 之类的壳 ----
            val hadTag = TAG.containsMatchIn(s)
            s = TAG.replace(s, " ").replace(Regex("""\s+"""), " ").trim()
            if (s.isEmpty()) continue
            if (isConfigLine(s)) { flushPara(); continue }

            // ---- Markdown 块级语法 ----
            val h = MD_HEAD.find(s)
            if (h != null) {
                flushPara()
                val lvl = h.groupValues[1].length
                if (lvl == 1) continue // 一级标题是版本名，弹窗里已经单独显示了
                val t = cleanInline(h.groupValues[2])
                if (t.isNotBlank()) add(Block.Heading(lvl - 1, t))
                continue
            }
            if (s.startsWith("|") || s.startsWith("<")) continue

            if (QUOTE.containsMatchIn(s)) {
                flushPara()
                val t = cleanInline(QUOTE.replace(s, ""))
                if (t.isNotBlank()) add(Block.Para(t, quote = true))
                continue
            }
            if (BULLET.containsMatchIn(s) || NUMBERED.containsMatchIn(s)) {
                flushPara()
                val t = cleanInline(BULLET.replace(s, "").let { NUMBERED.replace(it, "") })
                if (t.isNotBlank()) add(Block.Bullet(t))
                continue
            }
            if (hadTag) {
                // 拆过 HTML 壳的整行当独立段落，避免和下一行粘成一句读不通
                flushPara()
                add(Block.Para(cleanInline(s)))
                continue
            }
            para.add(s)
        }
        flushPara()
        return out
    }

    /** 行内只认粗体与行内代码：粗体保留记号交给界面层加粗，链接退化成文字 */
    fun cleanInline(raw: String): String {
        var s = raw
        s = Regex("""\[([^\]]+)]\([^)]*\)""").replace(s) { it.groupValues[1] }
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
            .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        return s.trim()
    }

    private fun isConfigLine(s: String): Boolean =
        SKIP_LINE.any { it.containsMatchIn(s) } ||
            Regex("""^\s*\*{0,2}中文\s*\|\s*\[English]""", RegexOption.IGNORE_CASE).containsMatchIn(s)

    private fun attr(tag: String, name: String): String {
        val m = Regex("""\b""" + name + """\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
            .find(tag) ?: return ""
        return (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
    }

    private fun widthFrom(tag: String): Int {
        val m = Regex("""\bwidth\s*=\s*"?\s*(\d+)\s*%""", RegexOption.IGNORE_CASE).find(tag) ?: return 100
        return m.groupValues[1].toIntOrNull() ?: 100
    }
}