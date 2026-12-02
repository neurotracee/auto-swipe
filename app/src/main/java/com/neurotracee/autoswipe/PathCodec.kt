package com.neurotracee.autoswipe

/**
 * 录制轨迹的序列化。
 *
 * 一条轨迹 = 一串归一化坐标（0–1，相对录制区域），多条用 `|` 分隔，点用 `;` 分隔，
 * 单点写成 `x,y`（三位小数）。存成这个格式是为了：体积小、能直接塞进
 * SharedPreferences、跨分辨率不失效（回放时再乘屏幕宽高）。
 */
object PathCodec {

    private const val MAX_PATHS = 5
    private const val MAX_POINTS = 120

    fun encode(paths: List<List<Pair<Float, Float>>>): String =
        paths.take(MAX_PATHS).joinToString("|") { path ->
            path.take(MAX_POINTS).joinToString(";") { (x, y) ->
                String.format(java.util.Locale.US, "%.3f,%.3f", x, y)
            }
        }

    fun decode(raw: String): List<List<Pair<Float, Float>>> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|").mapNotNull { seg ->
            val pts = seg.split(";").mapNotNull { p ->
                val xy = p.split(",")
                if (xy.size != 2) return@mapNotNull null
                val x = xy[0].trim().toFloatOrNull() ?: return@mapNotNull null
                val y = xy[1].trim().toFloatOrNull() ?: return@mapNotNull null
                if (x.isNaN() || y.isNaN()) null else x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
            }
            pts.takeIf { it.size >= 2 }
        }.take(MAX_PATHS)
    }

    /** 粗采样：录制时手指点很密，回放只需要形状，按距离抽稀到几十个点 */
    fun simplify(points: List<Pair<Float, Float>>, max: Int = 40): List<Pair<Float, Float>> {
        if (points.size <= max) return points
        val out = ArrayList<Pair<Float, Float>>(max)
        val step = (points.size - 1).toFloat() / (max - 1)
        for (i in 0 until max) {
            out.add(points[(i * step).toInt().coerceIn(0, points.size - 1)])
        }
        return out
    }
}
