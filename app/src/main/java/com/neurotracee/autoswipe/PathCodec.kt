package com.neurotracee.autoswipe

import kotlin.math.abs

/**
 * 录制轨迹的序列化。
 *
 * 一条轨迹 = 「方向 + 一串带相对时间的归一化点」：x、y 是相对录制框的 0–1 坐标，
 * t 是相对手势起点的毫秒数（保留用户自己的快慢）。多条用 `|` 分隔，点用 `;` 分隔，
 * 每条前面带一个方向前缀（`up~` / `down~` / `left~` / `right~`）。
 *
 * 兼容旧数据：早期没有方向前缀，也有的只存 `x,y`——解出来按几何走向推断方向，
 * 缺时间按 16ms 一帧补一条均匀时间轴。
 */
object PathCodec {

    const val MAX_PATHS = 5
    const val MAX_POINTS = 120

    val DIRECTIONS = listOf("up", "down", "left", "right")

    /** 一个采样点：归一化坐标 + 相对手势起点的时间（毫秒） */
    data class PT(val x: Float, val y: Float, val t: Long)

    /** 一条录制轨迹：归到哪个方向 + 点串 */
    data class Rec(val dir: String, val pts: List<PT>)

    fun encode(paths: List<Rec>): String =
        paths.take(MAX_PATHS).joinToString("|") { rec ->
            rec.dir + "~" + rec.pts.take(MAX_POINTS).joinToString(";") { p ->
                String.format(java.util.Locale.US, "%.3f,%.3f,%d", p.x, p.y, p.t)
            }
        }

    fun decode(raw: String): List<Rec> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|").mapNotNull { seg ->
            val bar = seg.indexOf('~')
            val segDir = if (bar > 0) seg.substring(0, bar).trim().lowercase() else ""
            val body = if (bar > 0) seg.substring(bar + 1) else seg
            val pts = body.split(";").mapIndexedNotNull { index, p ->
                val parts = p.split(",")
                if (parts.size < 2) return@mapIndexedNotNull null
                val x = parts[0].trim().toFloatOrNull() ?: return@mapIndexedNotNull null
                val y = parts[1].trim().toFloatOrNull() ?: return@mapIndexedNotNull null
                if (x.isNaN() || y.isNaN()) return@mapIndexedNotNull null
                val t = parts.getOrNull(2)?.trim()?.toLongOrNull() ?: (index * 16L)
                PT(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), t.coerceAtLeast(0L))
            }.sortedBy { it.t }
            pts.takeIf { it.size >= 2 }?.let { list ->
                Rec(if (segDir in DIRECTIONS) segDir else inferDir(list), list)
            }
        }.take(MAX_PATHS)
    }

    /**
     * 从点串判断实际滑向：看首尾位移的主轴与符号。
     * 屏幕坐标 y 向下增大，所以 dy < 0 是上滑。
     */
    fun inferDir(pts: List<PT>): String {
        if (pts.size < 2) return "up"
        val first = pts.first()
        val last = pts.last()
        val dx = last.x - first.x
        val dy = last.y - first.y
        return if (abs(dy) >= abs(dx)) {
            if (dy <= 0f) "up" else "down"
        } else {
            if (dx <= 0f) "left" else "right"
        }
    }

    /** 粗采样：按距离抽稀到几十个点，但时间戳原样带着，回放才能保持节奏 */
    fun simplify(points: List<PT>, max: Int = 40): List<PT> {
        if (points.size <= max) return points
        val out = ArrayList<PT>(max)
        val step = (points.size - 1).toFloat() / (max - 1)
        for (i in 0 until max) out.add(points[(i * step).toInt().coerceIn(0, points.size - 1)])
        return out
    }

    /** 这一条记录用了多久（毫秒），至少按 2 点算 */
    fun durationMs(path: List<PT>): Long = (path.lastOrNull()?.t ?: 0L).coerceAtLeast(0L)

    fun dirLabelZh(dir: String): String = when (dir) {
        "down" -> "下滑"
        "left" -> "左滑"
        "right" -> "右滑"
        else -> "上滑"
    }

    fun dirLabelEn(dir: String): String = when (dir) {
        "down" -> "down"
        "left" -> "left"
        "right" -> "right"
        else -> "up"
    }
}
