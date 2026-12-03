package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neurotracee.autoswipe.AppPrefs
import com.neurotracee.autoswipe.PathCodec

/** 底部四个菜单：首页 / 滑动 / 轨迹 / 设置 */
enum class Tab(val labelZh: String, val labelEn: String) {
    Home("首页", "Home"),
    Swipe("滑动", "Swipe"),
    Path("轨迹", "Path"),
    Settings("设置", "Settings")
}

/**
 * 底部导航条。按主流工具类 App 的样子做：图标在上、字在下，选中项整块变蓝，
 * 未选中是灰；顶部一条极淡分隔线，底部吃导航栏 inset，不会被手势条压住。
 */
@Composable
fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val idleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
            Tab.entries.forEach { t ->
                val on = t == current
                val iconColor = if (on) BrandBlue else idleColor
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) BrandBlue.copy(alpha = 0.07f) else Color.Transparent)
                        .clickable { onSelect(t) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        drawTabIcon(t, iconColor)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tr(t.labelZh, t.labelEn),
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.2.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) BrandBlue else idleColor
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTabIcon(t: Tab, c: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.085f
    when (t) {
        // 首页：一栋带屋顶的房子
        Tab.Home -> {
            val p = Path().apply {
                moveTo(w * 0.16f, h * 0.46f)
                lineTo(w * 0.5f, h * 0.16f)
                lineTo(w * 0.84f, h * 0.46f)
                moveTo(w * 0.26f, h * 0.44f)
                lineTo(w * 0.26f, h * 0.84f)
                lineTo(w * 0.74f, h * 0.84f)
                lineTo(w * 0.74f, h * 0.44f)
            }
            drawPath(p, c, style = Stroke(width = sw, cap = StrokeCap.Round))
        }
        // 滑动：一支向上的箭头 + 一条底轨
        Tab.Swipe -> {
            val p = Path().apply {
                moveTo(w * 0.5f, h * 0.84f)
                lineTo(w * 0.5f, h * 0.2f)
                moveTo(w * 0.24f, h * 0.44f)
                lineTo(w * 0.5f, h * 0.18f)
                lineTo(w * 0.76f, h * 0.44f)
            }
            drawPath(p, c, style = Stroke(width = sw, cap = StrokeCap.Round))
            drawLine(
                c.copy(alpha = 0.45f),
                Offset(w * 0.2f, h * 0.88f), Offset(w * 0.8f, h * 0.88f),
                strokeWidth = sw * 0.9f, cap = StrokeCap.Round
            )
        }
        // 轨迹：一条 S 曲线 + 两端点
        Tab.Path -> {
            val p = Path().apply {
                moveTo(w * 0.18f, h * 0.78f)
                cubicTo(w * 0.82f, h * 0.72f, w * 0.18f, h * 0.3f, w * 0.82f, h * 0.22f)
            }
            drawPath(p, c, style = Stroke(width = sw, cap = StrokeCap.Round))
            drawCircle(c, radius = w * 0.085f, center = Offset(w * 0.18f, h * 0.78f))
            drawCircle(c.copy(alpha = 0.5f), radius = w * 0.085f, center = Offset(w * 0.82f, h * 0.22f))
        }
        // 设置：齿轮（八个齿，够用又不糊）
        Tab.Settings -> {
            drawCircle(c, radius = w * 0.3f, style = Stroke(width = sw))
            for (i in 0 until 8) {
                val a = i * Math.PI / 4
                val x1 = (w * 0.5f + Math.cos(a).toFloat() * w * 0.3f)
                val y1 = (h * 0.5f + Math.sin(a).toFloat() * h * 0.3f)
                val x2 = (w * 0.5f + Math.cos(a).toFloat() * w * 0.43f)
                val y2 = (h * 0.5f + Math.sin(a).toFloat() * h * 0.43f)
                drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
            }
            drawCircle(c, radius = w * 0.1f)
        }
    }
}

/**
 * 「滑动」页：方向、节奏、定时、次数、每页停留都在这一页，改完立刻生效。
 * 节奏仍走原来的弹窗，因为那里面有对数滑杆和单位切换，塞进这一页会太挤。
 */
@Composable
fun SwipeTab(onOpenPace: () -> Unit) {
    var dir by remember { mutableStateOf(AppPrefs.direction) }
    var secOn by remember { mutableStateOf(AppPrefs.limitSec > 0) }
    var secUnit by remember { mutableStateOf(if (AppPrefs.limitSec >= 3600) "h" else "m") }
    var secValue by remember { mutableStateOf(if (AppPrefs.limitSec > 0) (AppPrefs.limitSec / if (AppPrefs.limitSec >= 3600) 3600 else 60).toString() else "30") }
    var swOn by remember { mutableStateOf(AppPrefs.limitSwipes > 0) }
    var swValue by remember { mutableStateOf(if (AppPrefs.limitSwipes > 0) AppPrefs.limitSwipes.toString() else "100") }
    // 轨迹来源与自定义顺序：改一次存一次，下次进来还是这套
    var src by remember { mutableStateOf(AppPrefs.pathSource) }
    var seqDigits by remember { mutableStateOf(AppPrefs.seqDigits) }
    var seqModes by remember { mutableStateOf(AppPrefs.seqModes) }
    var sMode by remember { mutableStateOf(AppPrefs.speedMode) }
    var sMin by remember { mutableStateOf(AppPrefs.speedMin) }
    var sMax by remember { mutableStateOf(AppPrefs.speedMax) }
    var sFixed by remember { mutableStateOf(AppPrefs.speedFixed) }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    /** 这一方向有没有录过（录过才能在该步选「手动」） */
    fun hasRec(dir: String): Boolean =
        PathCodec.decode(AppPrefs.recordedPaths).any { it.dir == dir && it.pts.size >= 2 }

    // 进页面先纠一次：之前存下的「手动」如果对应方向没录过，悄悄改回系统默认
    LaunchedEffect(Unit) {
        if (seqDigits.isNotBlank()) {
            var changed = false
            val fixed = buildString {
                seqDigits.forEachIndexed { i, c ->
                    val want = seqModes.getOrNull(i) ?: 'a'
                    if (want == 'm' && !hasRec(AppPrefs.dirOfDigit(c))) {
                        append('a'); changed = true
                    } else append(want)
                }
            }
            if (changed) {
                seqModes = fixed
                AppPrefs.updateSequence(seqDigits, fixed, src == "sequence")
            }
        }
    }

    fun saveLimits() {
        val factor = if (secUnit == "h") 3600 else 60
        AppPrefs.updateLimits(
            sec = if (secOn) ((secValue.toIntOrNull() ?: 0) * factor).coerceIn(60, AppPrefs.MAX_LIMIT_SEC) else 0,
            swipes = if (swOn) (swValue.toIntOrNull() ?: 0).coerceIn(0, AppPrefs.MAX_LIMIT_SWIPES) else 0
        )
    }

    // 1/2/3/4 → 上/下/左/右，拼成一句人话，如「上滑 → 左滑 → 右滑」
    fun seqSummary(d: String): String =
        if (d.isBlank()) tr("还没设置，默认不启用", "Not set — off by default")
        else d.map { PathCodec.dirLabelZh(AppPrefs.dirOfDigit(it)) }.joinToString(" → ")

    fun padModes(m: String, n: Int): String = buildString {
        for (i in 0 until n) append(if (m.getOrNull(i) == 'm') 'm' else 'a')
    }

    fun setMode(m: String, i: Int, c: Char): String {
        val b = StringBuilder(padModes(m, maxOf(m.length, i + 1)))
        b.setCharAt(i, c)
        return b.toString()
    }

    // 速度对应的“一下多久”，按系统默认轨迹 520ms 折算，给个直观感受
    fun fmtSpeed(v: Float): String =
        if (v >= 10f) String.format(java.util.Locale.US, "%.0f×", v)
        else String.format(java.util.Locale.US, "%.1f×", v)

    // 倍率落在档位表的哪一格（滑杆按格走，避免 0.5–15 线性时低段太挤）
    fun idxOf(v: Float): Int {
        var best = 0
        var bestD = Float.MAX_VALUE
        AppPrefs.SPEED_STEPS.forEachIndexed { i, s ->
            val d = kotlin.math.abs(s - v)
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    fun stepAt(i: Int): Float =
        AppPrefs.SPEED_STEPS[i.coerceIn(0, AppPrefs.SPEED_STEPS.size - 1)]

    fun msAt(v: Float): Int = (520f / v).toInt()

    fun swingMsLabel(v: Float): String =
        "约 " + String.format(java.util.Locale.US, "%.2f", msAt(v) / 1000f) + " 秒/下"

    fun swingMsLabelEn(v: Float): String =
        String.format(java.util.Locale.US, "%.2f", msAt(v) / 1000f) + "s per swipe"

    fun swingRangeLabel(lo: Float, hi: Float): String = "约 " +
        String.format(java.util.Locale.US, "%.2f", msAt(hi.coerceAtLeast(0.1f)) / 1000f) + "–" +
        String.format(java.util.Locale.US, "%.2f", msAt(lo.coerceAtLeast(0.1f)) / 1000f) + " 秒/下"

    fun swingRangeLabelEn(lo: Float, hi: Float): String =
        String.format(java.util.Locale.US, "%.2f", msAt(hi.coerceAtLeast(0.1f)) / 1000f) + "–" +
            String.format(java.util.Locale.US, "%.2f", msAt(lo.coerceAtLeast(0.1f)) / 1000f) + "s per swipe"

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp, bottom = 26.dp)
    ) {
        Text(
            tr("滑动", "Swipe"),
            fontSize = 22.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            tr("方向 · 轨迹 · 节奏", "Direction · path · pace"),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CardGap(14)
        SoftCard {
            CardEyebrow(tr("方向", "Direction"))
            CardGap(10)
            val options = listOf(
                Triple("up", tr("向上", "Up"), true),
                Triple("down", tr("向下", "Down"), false),
                Triple("left", tr("向左", "Left"), false),
                Triple("right", tr("向右", "Right"), false)
            )
            options.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label, recommended) ->
                        DirectionChip(
                            label = label,
                            recommended = recommended,
                            selected = dir == key && src != "sequence",
                            modifier = Modifier.weight(1f)
                        ) {
                            dir = key
                            AppPrefs.updateDirection(key)
                            // 选了单个方向就退出自定义顺序，避免“选了却没按这个走”
                            if (src == "sequence") {
                                src = "auto"
                                AppPrefs.updatePathSource("auto")
                                AppPrefs.updateSequence(seqDigits, seqModes, false)
                            }
                        }
                    }
                }
                CardGap(8)
            }
            if (src == "sequence") {
                CardHint(
                    tr(
                        "自定义顺序进行中，方向由每一步决定。",
                        "Sequence running — each step sets its own direction."
                    )
                )
            }
        }

        // ---------- 轨迹来源：三选一，选完记住 ----------
        CardGap(10)
        SoftCard {
            CardEyebrow(tr("轨迹来源", "Path source"))
            CardGap(10)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SourceChip(
                    tr("系统默认", "Built-in"),
                    src == "auto",
                    Modifier.weight(1f)
                ) {
                    src = "auto"
                    AppPrefs.updatePathSource("auto")
                }
                SourceChip(
                    tr("我录的", "Mine"),
                    src == "manual",
                    Modifier.weight(1f),
                    enabled = AppPrefs.recordedPaths.isNotBlank()
                ) {
                    AppPrefs.updatePathSource("manual")
                    src = AppPrefs.pathSource
                }
                SourceChip(
                    tr("自定义顺序", "Sequence"),
                    src == "sequence",
                    Modifier.weight(1f)
                ) {
                    if (seqDigits.isNotBlank()) {
                        AppPrefs.updateSequence(seqDigits, seqModes, true)
                        AppPrefs.updatePathSource("sequence")
                        src = AppPrefs.pathSource
                    } else {
                        src = "auto"
                        AppPrefs.updatePathSource("auto")
                    }
                }
            }
            CardGap(8)
            CardHint(
                tr(
                    when (src) {
                        "manual" -> "用你录下的轨迹，按当前方向挑一条；那方向没录过就用系统默认。"
                        "sequence" -> "按下面这套顺序轮流滑，每一步可单独指定。"
                        else -> "系统按方向现生成，不用录。"
                    },
                    when (src) {
                        "manual" -> "Plays your saved path for the chosen direction; falls back to built-in if that direction was never recorded."
                        "sequence" -> "Cycles through the order below; each step can be set on its own."
                        else -> "Generated per direction — nothing to record."
                    }
                )
            )
        }

        // ---------- 自定义顺序 ----------
        CardGap(10)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("自定义顺序", "Custom sequence"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        seqSummary(seqDigits),
                        fontSize = 13.sp,
                        color = if (seqDigits.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = src == "sequence" && seqDigits.isNotBlank(),
                    onCheckedChange = { on ->
                        if (on && seqDigits.isBlank()) {
                            seqDigits = "1"
                            seqModes = "a"
                        }
                        AppPrefs.updateSequence(seqDigits, seqModes, on)
                        AppPrefs.updatePathSource(if (on) "sequence" else "auto")
                        src = AppPrefs.pathSource
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
            CardGap(10)
            IntField(seqDigits, tr("例如 134", "e.g. 134")) { raw ->
                seqDigits = raw.filter { it in '1'..'4' }.take(8)
                seqModes = padModes(seqModes, seqDigits.length)
                AppPrefs.updateSequence(seqDigits, seqModes, src == "sequence")
            }
            CardGap(8)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "1" to tr("上滑", "Up"),
                    "2" to tr("下滑", "Down"),
                    "3" to tr("左滑", "Left"),
                    "4" to tr("右滑", "Right")
                ).forEach { (d, label) ->
                    TinyChip("$d $label") {
                        seqDigits = (seqDigits + d).take(8)
                        seqModes = padModes(seqModes, seqDigits.length)
                        AppPrefs.updateSequence(seqDigits, seqModes, src == "sequence")
                    }
                }
            }
            if (seqDigits.isNotBlank()) {
                CardGap(12)
                // 每一步：方向 + 用哪条轨迹（手动录制 / 系统默认），可单独改
                seqDigits.forEachIndexed { i, c ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${i + 1}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(16.dp)
                        )
                        Text(
                            PathCodec.dirLabelZh(AppPrefs.dirOfDigit(c)),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StepModeChip(
                            tr("系统默认", "Built-in"),
                            seqModes.getOrNull(i) != 'm'
                        ) {
                            seqModes = setMode(seqModes, i, 'a')
                            AppPrefs.updateSequence(seqDigits, seqModes, src == "sequence")
                        }
                        Spacer(Modifier.width(6.dp))
                        StepModeChip(
                            tr("手动", "Mine"),
                            seqModes.getOrNull(i) == 'm',
                            enabled = hasRec(AppPrefs.dirOfDigit(c))
                        ) {
                            if (!hasRec(AppPrefs.dirOfDigit(c))) {
                                // 没录过就不许选：说明去哪录，并保证这一格仍是系统默认
                                seqModes = setMode(seqModes, i, 'a')
                                AppPrefs.updateSequence(seqDigits, seqModes, src == "sequence")
                                android.widget.Toast.makeText(
                                    ctx,
                                    tr(
                                        "这个方向还没录制，先到「轨迹」页录一条；现在按系统默认走",
                                        "Nothing recorded for this direction yet — record one on the Path tab; using built-in for now"
                                    ),
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                seqModes = setMode(seqModes, i, 'm')
                                AppPrefs.updateSequence(seqDigits, seqModes, src == "sequence")
                            }
                        }
                    }
                    if (i != seqDigits.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
                                .height(1.dp)
                                .background(cardStroke())
                        )
                    }
                }
                CardGap(6)
                CardHint(
                    tr(
                        "「手动」用你在轨迹页录的那条；那一方向没录过会自动退回系统默认。",
                        "“Mine” plays the path you recorded for that direction; falls back to built-in if none."
                    )
                )
            }
        }

        CardGap(10)
        SoftCard {
            CardEyebrow(tr("滑动节奏", "Swipe pace"))
            CardGap(10)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(BrandBlue.copy(alpha = 0.07f))
                    .clickable { onOpenPace() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("每页停留", "Dwell per page"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(gapSummary(), fontSize = 12.sp, color = BrandBlue)
                }
                Text(tr("调整 ›", "Adjust ›"), fontSize = 12.5.sp, color = BrandBlue)
            }
            CardGap(8)
            CardHint(
                tr(
                    "可以按秒 / 分 / 时填写，随机区间或固定间隔都行。",
                    "Type seconds, minutes or hours; random range or fixed interval."
                )
            )
        }

        // ---------- 滑动速度：固定 / 随机，拖一下就是这一下的快慢 ----------
        CardGap(10)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("滑动速度", "Swipe speed"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (sMode == "fixed") tr(
                            fmtSpeed(sFixed) + " · " + swingMsLabel(sFixed),
                            fmtSpeed(sFixed) + " · " + swingMsLabelEn(sFixed)
                        ) else tr(
                            fmtSpeed(sMin) + " – " + fmtSpeed(sMax) + " · " +
                                swingRangeLabel(sMin, sMax),
                            fmtSpeed(sMin) + " – " + fmtSpeed(sMax) + " · " +
                                swingRangeLabelEn(sMin, sMax)
                        ),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                MiniPill(tr("固定", "Fixed"), sMode == "fixed") {
                    sMode = "fixed"
                    AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed)
                }
                Spacer(Modifier.width(6.dp))
                MiniPill(tr("随机", "Random"), sMode == "random") {
                    sMode = "random"
                    AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed)
                }
            }

            if (sMode == "fixed") {
                CardGap(6)
                SpeedSlider(
                    value = sFixed,
                    lo = AppPrefs.MIN_SPEED,
                    hi = AppPrefs.MAX_SPEED,
                    onValue = { sFixed = it },
                    onDone = { AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed) }
                )
            } else {
                CardGap(10)
                SpeedRow(
                    tr("最慢", "Slowest"),
                    sMin,
                    hiBound = sMax,
                    onValue = { sMin = it },
                    onDone = { AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed) }
                )
                CardGap(6)
                SpeedRow(
                    tr("最快", "Fastest"),
                    sMax,
                    loBound = sMin,
                    onValue = { sMax = it },
                    onDone = { AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed) }
                )
            }

            CardGap(8)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    0.6f to tr("很慢", "Very slow"),
                    1.0f to tr("标准", "Normal"),
                    2.0f to tr("偏快", "Fast"),
                    4.0f to tr("很快", "Very fast"),
                    8.0f to tr("极快", "Extreme")
                ).forEach { (v, label) ->
                    TinyChip(label) {
                        if (sMode == "fixed") {
                            sFixed = v
                            AppPrefs.updateSpeed(sMode, sMin, sMax, v)
                        } else {
                            // 随机档下点快捷值：围绕这个值给一个上下各两档的区间
                            val i = idxOf(v)
                            sMin = stepAt(i - 2)
                            sMax = stepAt(i + 2)
                            sFixed = v
                            AppPrefs.updateSpeed(sMode, sMin, sMax, sFixed)
                        }
                    }
                }
            }
            CardGap(8)
            CardHint(
                tr(
                    "只改这一下从按下到抬起的快慢，和「每页停留」无关；随机档每一下都在区间里重抽，录制的轨迹也跟着变。",
                    "Only sets how long one swipe lasts, separate from the dwell above; random re-rolls every swipe, recorded paths included."
                )
            )
        }

        CardGap(10)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("定时时长", "Run for"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (secOn) fmtSec((secValue.toIntOrNull() ?: 0) * (if (secUnit == "h") 3600 else 60))
                        else tr("不限", "No limit"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = secOn,
                    onCheckedChange = { secOn = it; saveLimits() },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
            if (secOn) {
                CardGap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniPill(tr("分钟", "min"), secUnit == "m") {
                        val v = secValue.toIntOrNull() ?: 30
                        secValue = if (secUnit == "h") (v * 60).toString() else v.toString()
                        secUnit = "m"; saveLimits()
                    }
                    MiniPill(tr("小时", "h"), secUnit == "h") {
                        val v = secValue.toIntOrNull() ?: 30
                        secValue = if (secUnit == "m") ((v + 59) / 60).toString() else v.toString()
                        secUnit = "h"; saveLimits()
                    }
                }
                CardGap(10)
                IntField(secValue, if (secUnit == "h") tr("小时", "h") else tr("分钟", "min")) { raw ->
                    secValue = raw.filter { it.isDigit() }.take(4)
                    saveLimits()
                }
                CardGap(8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 30, 60, 120).forEach { m ->
                        TinyChip(fmtSec(m * 60)) { secUnit = "m"; secValue = m.toString(); saveLimits() }
                    }
                }
            }
        }

        CardGap(10)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("滑屏次数", "Swipe count"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (swOn) (swValue.toIntOrNull() ?: 0).toString() + tr(" 页", " swipes")
                        else tr("不限", "No limit"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = swOn,
                    onCheckedChange = { swOn = it; saveLimits() },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
            if (swOn) {
                CardGap(10)
                IntField(swValue, tr("页", "swipes")) { raw ->
                    swValue = raw.filter { it.isDigit() }.take(4)
                    saveLimits()
                }
                CardGap(8)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 50, 100, 200).forEach { n ->
                        TinyChip(n.toString()) { swValue = n.toString(); saveLimits() }
                    }
                }
            }
            CardGap(8)
            CardHint(
                tr(
                    "到点会自己停并提示，限次是先判断再滑，不会多滑一页。",
                    "It stops itself at the limit and says so; the count is checked before each swipe."
                )
            )
        }

        CardGap(10)
        SoftCard(tint = BrandBlue.copy(alpha = 0.05f), stroke = BrandBlue.copy(alpha = 0.14f)) {
            CardEyebrow(tr("拟人化", "Human-like"))
            CardGap(6)
            CardHint(
                tr(
                    "每次的起止点、弯曲幅度、耗时都会小幅随机；三段速度靠 willContinue 连笔实现，手指全程不抬起。",
                    "Start/end, curvature and duration are re-randomised every swipe; three-stage speed is chained with willContinue so the finger never lifts."
                )
            )
        }
    }
}

@Composable
private fun speedSliderColors() = SliderDefaults.colors(
    thumbColor = BrandBlue,
    activeTrackColor = BrandBlue,
    inactiveTrackColor = BrandBlue.copy(alpha = 0.16f)
)

/** 按档位走的滑杆：位置是档位下标，回调给的是倍率 */
@Composable
private fun SpeedSlider(
    value: Float,
    lo: Float,
    hi: Float,
    onValue: (Float) -> Unit,
    onDone: () -> Unit
) {
    val loIdx = AppPrefs.SPEED_STEPS.indexOfFirst { it >= lo }.coerceAtLeast(0)
    val hiIdx = AppPrefs.SPEED_STEPS.indexOfLast { it <= hi }.let {
        if (it < 0) AppPrefs.SPEED_STEPS.lastIndex else it
    }
    val curIdx = AppPrefs.SPEED_STEPS.indices.minByOrNull {
        kotlin.math.abs(AppPrefs.SPEED_STEPS[it] - value)
    } ?: loIdx
    Slider(
        value = curIdx.coerceIn(loIdx, hiIdx).toFloat(),
        onValueChange = { onValue(AppPrefs.SPEED_STEPS[it.toInt().coerceIn(loIdx, hiIdx)]) },
        onValueChangeFinished = onDone,
        valueRange = loIdx.toFloat()..hiIdx.toFloat(),
        steps = (hiIdx - loIdx - 1).coerceAtLeast(0),
        colors = speedSliderColors()
    )
}

/** 随机档的一根滑杆：左边名字、右边当前倍率，下面一条轨道 */
@Composable
private fun SpeedRow(
    label: String,
    value: Float,
    loBound: Float = AppPrefs.MIN_SPEED,
    hiBound: Float = AppPrefs.MAX_SPEED,
    onValue: (Float) -> Unit,
    onDone: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (value >= 10f) String.format(java.util.Locale.US, "%.0f×", value)
                else String.format(java.util.Locale.US, "%.1f×", value),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = BrandBlue
            )
        }
        SpeedSlider(value = value, lo = loBound, hi = hiBound, onValue = onValue, onDone = onDone)
    }
}

@Composable
private fun SourceChip(
    label: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (on) BrandBlue.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f * alpha)
            )
            .border(
                1.dp,
                if (on) BrandBlue.copy(alpha = 0.55f) else cardStroke().copy(alpha = alpha),
                RoundedCornerShape(12.dp)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 12.5.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) BrandBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
        )
    }
}

@Composable
private fun StepModeChip(
    label: String,
    on: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) BrandBlue.copy(alpha = 0.10f) else Color.Transparent)
            .border(1.dp, if (on) BrandBlue.copy(alpha = 0.45f) else cardStroke(), RoundedCornerShape(999.dp))
            // 不能选也照样接点击：点了弹提示，告诉用户去「轨迹」页录
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            fontSize = 10.5.sp,
            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                on -> BrandBlue
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun DirectionChip(
    label: String,
    recommended: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) BrandBlue.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, if (selected) BrandBlue.copy(alpha = 0.55f) else cardStroke(), RoundedCornerShape(13.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurface
        )
        if (recommended) {
            Spacer(Modifier.size(4.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(BrandBlue.copy(alpha = 0.12f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(tr("推荐", "best"), fontSize = 7.5.sp, lineHeight = 10.sp, color = BrandBlue)
            }
        }
    }
}

@Composable
private fun MiniPill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) BrandBlue.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, if (on) BrandBlue.copy(alpha = 0.5f) else cardStroke(), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            fontSize = 11.5.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TinyChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .border(1.dp, cardStroke(), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun IntField(text: String, unit: String, onText: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(BrandBlue),
                modifier = Modifier.weight(1f)
            )
            Text(unit, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 「轨迹」页：直接把录制面板铺满整页。
 * 录制中锁住外层滚动，否则竖划会被滚动容器吃掉——这正是「划了半天还是 0 条」的原因。
 */
@Composable
fun PathTab() {
    // 轨迹页自身不滚动：选方向、示范、录制三步各自一屏，用户不需要上下滑
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        RecordPanel(embedded = true, onDone = {})
    }
}
