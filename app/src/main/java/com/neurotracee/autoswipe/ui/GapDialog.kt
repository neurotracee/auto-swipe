package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neurotracee.autoswipe.AppPrefs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 当前节奏的一句话摘要，首页、顶栏、设置页、开始提示共用，保证几处说法一致 */
fun gapSummary(): String = if (AppPrefs.gapMode == "fixed") {
    tr("每 " + fmtSec(AppPrefs.gapFixedSec) + "一次", "every " + fmtSec(AppPrefs.gapFixedSec))
} else {
    tr(
        "每 " + fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec) + "随机",
        "every " + fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec) + " at random"
    )
}

/** 首页四入口卡片用的短摘要：去掉「每…随机」这类字眼，避免在窄卡片里折成两行 */
fun gapSummaryShort(): String = if (AppPrefs.gapMode == "fixed") {
    tr("每 " + fmtSec(AppPrefs.gapFixedSec), "every " + fmtSec(AppPrefs.gapFixedSec))
} else {
    tr(
        fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec),
        fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec)
    )
}

/**
 * 秒数转成人话：45 秒 / 2 分 30 秒 / 1 小时 / 3 小时 20 分 / 1 天。
 * 设置里允许到 86400 秒，光看五位数字没有体感，所以展示层统一换成时长。
 */
fun fmtSec(sec: Int): String {
    if (sec < 60) return tr(sec.toString() + " 秒", sec.toString() + " s")
    if (sec < 3600) {
        val m = sec / 60
        val s = sec % 60
        return if (s == 0) tr(m.toString() + " 分", m.toString() + " min")
        else tr(m.toString() + " 分 " + s + " 秒", m.toString() + " min " + s + " s")
    }
    if (sec < 86400) {
        val h = sec / 3600
        val m = sec % 3600 / 60
        return if (m == 0) tr(h.toString() + " 小时", h.toString() + " h")
        else tr(h.toString() + " 小时 " + m + " 分", h.toString() + " h " + m + " min")
    }
    return tr("1 天", "1 day")
}

private const val GAP_MIN = 1
private const val GAP_MAX = 86400
private const val SLIDER_STEPS = 1000f

/** 1 秒到 1 天跨了五个数量级，线性滑块动一下就飞到一天，所以滑轨走对数刻度 */
private val LOG_SPAN = ln(GAP_MAX.toDouble() / GAP_MIN)

private fun secToPos(sec: Int): Float {
    val v = sec.coerceIn(GAP_MIN, GAP_MAX).toDouble()
    return (ln(v / GAP_MIN) / LOG_SPAN * SLIDER_STEPS).toFloat().coerceIn(0f, SLIDER_STEPS)
}

private fun posToSec(pos: Float): Int {
    val p = pos.coerceIn(0f, SLIDER_STEPS).toDouble()
    return (exp(p / SLIDER_STEPS * LOG_SPAN) * GAP_MIN).roundToInt().coerceIn(GAP_MIN, GAP_MAX)
}

private fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }.take(5)

/**
 * 滑动节奏：首次启动问一遍，之后从设置里也能随时改。
 *
 * 版式照官网「节奏你自己定」那一块搬过来：
 * 分段切换（随机 / 固定）→ 每项「标签 + 输入框 + 对数滑块」→ 常用节奏胶囊 →
 * 大字号读数卡（人话 + 进度条）→ 保存。输入框与滑块双向同步，真值只存三个整数。
 */
@Composable
fun GapDialog(firstRun: Boolean, onDone: () -> Unit) {
    var mode by remember { mutableStateOf(AppPrefs.gapMode) }
    var lo by remember { mutableStateOf(AppPrefs.gapMinSec.coerceIn(GAP_MIN, GAP_MAX)) }
    var hi by remember { mutableStateOf(AppPrefs.gapMaxSec.coerceIn(GAP_MIN, GAP_MAX)) }
    var fix by remember { mutableStateOf(AppPrefs.gapFixedSec.coerceIn(GAP_MIN, GAP_MAX)) }

    var minText by remember { mutableStateOf(lo.toString()) }
    var maxText by remember { mutableStateOf(hi.toString()) }
    var fixText by remember { mutableStateOf(fix.toString()) }

    // 输入框的单位：秒 / 分 / 时。存储仍然是秒，换单位只是换个写法，避免老人对着 5400 发愣
    var unitSel by remember { mutableStateOf("s") }
    val factor = when (unitSel) {
        "m" -> 60
        "h" -> 3600
        else -> 1
    }
    val unitLabel = when (unitSel) {
        "m" -> tr("分", "min")
        "h" -> tr("时", "h")
        else -> tr("秒", "s")
    }
    fun display(sec: Int): String = if (factor == 1) sec.toString()
    else ((sec.toFloat() / factor).roundToInt().coerceAtLeast(1)).toString()

    fun resyncTexts() {
        minText = display(lo)
        maxText = display(hi)
        fixText = display(fix)
    }

    val bad = mode == "random" && lo > hi

    fun applyPreset(sec: Int) {
        if (mode == "random") {
            hi = sec
            lo = max(GAP_MIN, min(sec, max(1, sec / 3)))
        } else {
            fix = sec
        }
        resyncTexts()
    }

    SheetDialog(onDismiss = { if (!firstRun) onDone() }) {
        SheetHeader(
            eyebrow = if (firstRun) tr("第一次设置", "First run") else tr("设置", "Settings"),
            title = if (firstRun) tr("先定一下节奏", "Set the pace") else tr("滑动节奏", "Swipe pace"),
            subtitle = tr(
                "隔多久滑一次，由你说了算：范围 1 秒 – 1 天，两种任选，随时能改。",
                "How often it swipes is your call — 1 s to 1 day, two modes, change it any time."
            ),
            actionLabel = if (firstRun) null else tr("取消", "Cancel"),
            onAction = if (firstRun) null else onDone
        )

        CardGap(18)
        ModeSeg(mode) { m ->
            mode = m
        }

        CardGap(14)
        UnitSeg(unitSel) { u ->
            unitSel = u
            resyncTexts()
        }

        CardGap(14)
        if (mode == "random") {
            PaceSliderField(
                label = tr("最小秒数", "Minimum"),
                value = lo,
                text = minText,
                onSlider = { v -> lo = v; minText = display(v) },
                onText = { raw ->
                    minText = digitsOnly(raw)
                    minText.toIntOrNull()?.let { lo = (it * factor).coerceIn(GAP_MIN, GAP_MAX) }
                },
                unit = unitLabel
            )
            CardGap(14)
            PaceSliderField(
                label = tr("最大秒数", "Maximum"),
                value = hi,
                text = maxText,
                onSlider = { v -> hi = v; maxText = display(v) },
                onText = { raw ->
                    maxText = digitsOnly(raw)
                    maxText.toIntOrNull()?.let { hi = (it * factor).coerceIn(GAP_MIN, GAP_MAX) }
                },
                unit = unitLabel
            )
        } else {
            PaceSliderField(
                label = tr("固定间隔", "Fixed interval"),
                value = fix,
                text = fixText,
                onSlider = { v -> fix = v; fixText = display(v) },
                onText = { raw ->
                    fixText = digitsOnly(raw)
                    fixText.toIntOrNull()?.let { fix = (it * factor).coerceIn(GAP_MIN, GAP_MAX) }
                },
                unit = unitLabel
            )
            CardGap(8)
            CardHint(
                tr(
                    "每次都一样，适合要稳定速度的场景。",
                    "Same gap every time — for a steady, predictable pace."
                )
            )
        }

        CardGap(16)
        PresetChips(mode) { sec -> applyPreset(sec) }

        CardGap(16)
        PaceReadout(mode = mode, lo = lo, hi = hi, fix = fix, bad = bad)

        CardGap(12)
        Text(
            when {
                bad -> tr(
                    "最小秒数不能大于最大秒数：调小最小、或调大最大，再保存。",
                    "Minimum cannot exceed maximum — adjust one of them, then save."
                )
                else -> tr(
                    "这个值和首页徽章、底部说明、设置页那一行是同一处，填 5400 会显示成 1 小时 30 分。",
                    "This value is the same one used by the home badge, the footer note and the settings row — 5400 shows as 1 h 30 min."
                )
            },
            fontSize = 11.sp,
            lineHeight = 17.sp,
            color = if (bad) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
        )

        CardGap(18)
        PillButton(
            text = if (firstRun) tr("就这么用", "Start using it") else tr("保存", "Save"),
            enabled = !bad,
            onClick = {
                AppPrefs.updateGap(
                    mode = mode,
                    minSec = ((minText.toIntOrNull() ?: lo) * factor).coerceIn(GAP_MIN, GAP_MAX),
                    maxSec = ((maxText.toIntOrNull() ?: hi) * factor).coerceIn(GAP_MIN, GAP_MAX),
                    fixedSec = ((fixText.toIntOrNull() ?: fix) * factor).coerceIn(GAP_MIN, GAP_MAX)
                )
                if (firstRun) AppPrefs.markGapChosen()
                onDone()
            }
        )

        if (firstRun) {
            CardGap(10)
            Box(Modifier.fillMaxWidth()) {
                CardHint(
                    tr(
                        "之后想改：设置 → 滑动节奏。默认 2-30 秒随机，不改也能直接用。",
                        "To change it later: Settings → Swipe pace. Default is 2-30 s at random."
                    )
                )
            }
        }
    }
}

/** 分段切换：随机区间 / 固定秒数，选中项淡蓝底加蓝描边 */
@Composable
private fun ModeSeg(mode: String, onMode: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegButton(tr("随机区间", "Random range"), mode == "random", Modifier.weight(1f)) { onMode("random") }
        SegButton(tr("固定秒数", "Fixed interval"), mode == "fixed", Modifier.weight(1f)) { onMode("fixed") }
    }
}

/** 单位切换：秒 / 分 / 时。只改输入框的写法，底层始终存秒 */
@Composable
private fun UnitSeg(sel: String, onSel: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CardEyebrow(tr("填写单位", "Unit"))
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("s" to tr("秒", "s"), "m" to tr("分", "min"), "h" to tr("时", "h")).forEach { (key, label) ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (sel == key) BrandBlue.copy(alpha = 0.10f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                        .border(
                            1.dp,
                            if (sel == key) BrandBlue.copy(alpha = 0.55f) else cardStroke(),
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { onSel(key) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (sel == key) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel == key) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SegButton(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {    Box(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) BrandBlue.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                1.dp,
                if (on) BrandBlue.copy(alpha = 0.55f) else cardStroke(),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 13.5.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
            color = if (on) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 一项：标签 + 秒数输入框 + 对数滑块，滑块与输入框双向同步 */
@Composable
private fun PaceSliderField(
    label: String,
    value: Int,
    text: String,
    onSlider: (Int) -> Unit,
    onText: (String) -> Unit,
    unit: String
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                fmtSec(value),
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            NumberBox(text = text, onText = onText, unit = unit)
        }
        Spacer(Modifier.height(4.dp))
        Slider(
            value = secToPos(value),
            onValueChange = { p -> onSlider(posToSec(p)) },
            valueRange = 0f..SLIDER_STEPS,
            colors = SliderDefaults.colors(
                thumbColor = BrandBlue,
                activeTrackColor = BrandBlue,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1 " + unit, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            Text(
                tr("1 天", "1 day"),
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

/** 紧凑数字输入框：淡描边、右对齐，单位跟在框里 */
@Composable
private fun NumberBox(text: String, onText: (String) -> Unit, unit: String) {
    Box(
        Modifier
            .width(96.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = text,
                onValueChange = onText,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(BrandBlue),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            Text(unit, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 常用节奏：横滑一排胶囊，点一下把当前模式的值改成它 */
@Composable
private fun PresetChips(mode: String, onPick: (Int) -> Unit) {
    val presets = listOf(8, 30, 45, 150, 3600, 12000, 86400)
    Column {
        CardEyebrow(tr("常用节奏", "Common paces"))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { sec ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .border(1.dp, cardStroke(), RoundedCornerShape(999.dp))
                        .clickable { onPick(sec) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        fmtSec(sec),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        CardHint(
            if (mode == "random") tr("点一下把最大秒数设成它，最小秒数按三分之一跟着走。", "Sets the maximum; the minimum follows at one third.")
            else tr("点一下直接设成这个间隔。", "Sets the fixed interval to it.")
        )
    }
}

/** 读数卡：大字号人话 + 一句解释 + 一根对数刻度的进度条 */
@Composable
private fun PaceReadout(mode: String, lo: Int, hi: Int, fix: Int, bad: Boolean) {
    val fraction = when {
        bad -> 0f
        mode == "random" -> secToPos(hi) / SLIDER_STEPS
        else -> secToPos(fix) / SLIDER_STEPS
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFF3F6FF), Color(0xFFF7F3FF))
                )
            )
            .border(1.dp, Color(0xFFE2E5FA), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            CardEyebrow(tr("现在的效果", "What you get"))
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    bad -> tr("最小 > 最大", "Min > max")
                    mode == "fixed" -> tr("每 " + fmtSec(fix) + "一次", "One swipe every " + fmtSec(fix))
                    lo == hi -> tr(fmtSec(lo) + "（固定）", fmtSec(lo) + " (fixed)")
                    else -> tr(fmtSec(lo) + " – " + fmtSec(hi) + " 随机", fmtSec(lo) + " – " + fmtSec(hi) + " at random")
                },
                fontSize = 24.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = if (bad) DangerRed else Color(0xFF28307C)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    bad -> tr("调小最小秒数，或调大最大秒数。", "Lower the minimum or raise the maximum.")
                    mode == "fixed" -> tr("每次间隔完全一样，适合要稳定速度的场景。", "Exactly the same gap every time.")
                    lo == hi -> tr("每次都是这个间隔，不随机。", "The same interval every time — no randomness.")
                    else -> tr(
                        "每次在 " + lo + " 到 " + hi + " 秒之间重新抽一个，节奏更像人。",
                        "A fresh draw between " + lo + " and " + hi + " s each time, so the rhythm looks human."
                    )
                },
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Color(0xFF5A5F7A)
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFFE5E9F4))
            ) {
                if (fraction > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF2F6BFF), Color(0xFF6A4CFF))))
                    )
                }
            }
        }
    }
}
