package com.neurotracee.autoswipe

/**
 * 录制轨迹的序列化。
 *
 * 一条轨迹 = 一串带相对时间的归一化点：x、y 是相对录制框的 0–1 坐标，
 * t 是相对手势起点的毫秒数（保留用户自己的快慢）。多条用 `|` 分隔，点用 `;` 分隔，
 * 单点写成 `x,y,t`。体积小、能直接塞进 SharedPreferences、跨分辨率不失效。
 *
 * 兼容旧数据：早期只存 `x,y`，解出来按 16ms 一帧补一个均匀时间轴。
 */
object PathCodec {

    const val MAX_PATHS = 5
    const val MAX_POINTS = 120

    /** 一个采样点：归一化坐标 + 相对手势起点的时间（毫秒） */
    data class PT(val x: Float, val y: Float, val t: Long)

    fun encode(paths: List<List<PT>>): String =
        paths.take(MAX_PATHS).joinToString("|") { path ->
            path.take(MAX_POINTS).joinToString(";") { p ->
                String.format(java.util.Locale.US, "%.3f,%.3f,%d", p.x, p.y, p.t)
            }
        }

    fun decode(raw: String): List<List<PT>> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|").mapNotNull { seg ->
            val pts = seg.split(";").mapIndexedNotNull { index, p ->
                val parts = p.split(",")
                if (parts.size < 2) return@mapIndexedNotNull null
                val x = parts[0].trim().toFloatOrNull() ?: return@mapIndexedNotNull null
                val y = parts[1].trim().toFloatOrNull() ?: return@mapIndexedNotNull null
                if (x.isNaN() || y.isNaN()) return@mapIndexedNotNull null
                val t = parts.getOrNull(2)?.trim()?.toLongOrNull() ?: (index * 16L)
                PT(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), t.coerceAtLeast(0L))
            }.sortedBy { it.t }
            pts.takeIf { it.size >= 2 }
        }.take(MAX_PATHS)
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
}