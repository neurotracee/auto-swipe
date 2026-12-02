package com.neurotracee.autoswipe.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neurotracee.autoswipe.AppPrefs
import com.neurotracee.autoswipe.PathCodec

// ============================================================ 主界面底部常用入口

enum class EntryIcon { Pace, Direction, Limits, Path }

data class QuickEntry(
    val title: String,
    val value: String,
    val icon: EntryIcon,
    val onClick: () -> Unit
)

/**
 * 主界面底部的四个常用入口：图标 + 文字 + 一行当前值。
 *
 * 这些是每天都要摸的开关，不该藏在「设置 → 二级菜单 → 再点一下」里，
 * 所以按主流工具类 App 的做法平铺在首页，点一下直接进对应弹窗。
 */
@Composable
fun QuickEntryGrid(entries: List<QuickEntry>) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            entries.take(2).forEach { e ->
                QuickEntryCard(e, Modifier.weight(1f))
            }
            if (entries.size < 2) Spacer(Modifier.weight(1f))
        }
        if (entries.size > 2) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                entries.drop(2).take(2).forEach { e ->
                    QuickEntryCard(e, Modifier.weight(1f))
                }
                if (entries.size < 4) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QuickEntryCard(e: QuickEntry, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, cardStroke(), CardShape)
            .clickable { e.onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BrandBlue.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(18.dp)) { drawEntryIcon(e.icon, BrandBlue) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                e.title,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                e.value,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEntryIcon(
    icon: EntryIcon,
    c: Color
) {
    val w = size.width
    val h = size.height
    when (icon) {
        // 节奏：三根高低不同的竖条 + 一根底线
        EntryIcon.Pace -> {
            val bars = listOf(0.45f, 0.75f, 0.55f)
            bars.forEachIndexed { i, f ->
                val x = w * (0.18f + i * 0.28f)
                drawLine(
                    c,
                    Offset(x, h * 0.85f),
                    Offset(x, h * (0.85f - f * 0.7f)),
                    strokeWidth = w * 0.11f,
                    cap = StrokeCap.Round
                )
            }
        }
        // 方向：一个圆 + 箭头
        EntryIcon.Direction -> {
            drawCircle(c.copy(alpha = 0.25f), radius = w * 0.42f, style = Stroke(width = w * 0.09f))
            val p = Path().apply {
                moveTo(w * 0.5f, h * 0.78f)
                lineTo(w * 0.5f, h * 0.24f)
                moveTo(w * 0.32f, h * 0.42f)
                lineTo(w * 0.5f, h * 0.22f)
                lineTo(w * 0.68f, h * 0.42f)
            }
            drawPath(p, c, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
        }
        // 定时：钟面
        EntryIcon.Limits -> {
            drawCircle(c, radius = w * 0.4f, center = Offset(w * 0.5f, h * 0.52f), style = Stroke(width = w * 0.09f))
            drawLine(c, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.5f, h * 0.26f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
            drawLine(c, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.68f, h * 0.60f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        }
        // 轨迹：一条 S 形曲线 + 端点
        EntryIcon.Path -> {
            val p = Path().apply {
                moveTo(w * 0.15f, h * 0.78f)
                cubicTo(w * 0.85f, h * 0.70f, w * 0.15f, h * 0.32f, w * 0.85f, h * 0.24f)
            }
            drawPath(p, c, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
            drawCircle(c, radius = w * 0.09f, center = Offset(w * 0.15f, h * 0.78f))
            drawCircle(c, radius = w * 0.09f, center = Offset(w * 0.85f, h * 0.24f))
        }
    }
}

// ============================================================ 方向

/** 方向的一句话摘要，首页入口和弹窗里共用 */
fun directionSummary(): String = when (AppPrefs.direction) {
    "down" -> tr("向下翻", "Down")
    "left" -> tr("向左滑", "Left")
    "right" -> tr("向右滑", "Right")
    else -> tr("向上 · 短视频推荐", "Up · for short video")
}

@Composable
fun DirectionDialog(onDone: () -> Unit) {
    var sel by remember { mutableStateOf(AppPrefs.direction) }
    val options = listOf(
        Triple("up", tr("向上滑", "Swipe up"), tr("短视频、信息流（推荐）", "Short video / feeds (recommended)")),
        Triple("down", tr("向下滑", "Swipe down"), tr("回看、浏览历史", "Scrolling back")),
        Triple("left", tr("向左滑", "Swipe left"), tr("横向阅读器、图集", "Horizontal readers, galleries")),
        Triple("right", tr("向右滑", "Swipe right"), tr("横向列表往回翻", "Back through a horizontal list"))
    )

    SheetDialog(onDismiss = onDone) {
        SheetHeader(
            eyebrow = tr("方向", "Direction"),
            title = tr("往哪边滑", "Which way it swipes"),
            subtitle = tr(
                "四个方向都保留随机抖动和「起步慢、中间快、收尾缓」的三段速度，不是机械直推。",
                "All four directions keep the jitter and the slow–fast–slow three-stage speed, never a robotic straight push."
            ),
            actionLabel = tr("取消", "Cancel"),
            onAction = onDone
        )

        CardGap(16)
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (key, title, sub) ->
                    DirectionCard(
                        title = title,
                        sub = sub,
                        selected = sel == key,
                        dir = key,
                        modifier = Modifier.weight(1f)
                    ) { sel = key }
                }
            }
            CardGap(10)
        }

        CardGap(6)
        SoftCard(tint = BrandBlue.copy(alpha = 0.05f), stroke = BrandBlue.copy(alpha = 0.14f)) {
            CardEyebrow(tr("拟人化照旧", "Still human-like"))
            CardGap(6)
            CardHint(
                tr(
                    "每次起止点、弯曲幅度、耗时都会小幅随机；方向只决定主轴的朝向，不影响这一点。",
                    "Start/end points, curvature and duration are re-randomised every swipe; direction only sets the main axis."
                )
            )
        }

        CardGap(18)
        PillButton(tr("保存方向", "Save direction"), onClick = {
            AppPrefs.updateDirection(sel)
            onDone()
        })
    }
}

@Composable
private fun DirectionCard(
    title: String,
    sub: String,
    selected: Boolean,
    dir: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .clip(CardShape)
            .background(if (selected) BrandBlue.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) BrandBlue.copy(alpha = 0.55f) else cardStroke(),
                CardShape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Column {
            Canvas(Modifier.size(26.dp)) { drawDirArrow(dir, if (selected) BrandBlue else BrandBlue.copy(alpha = 0.6f)) }
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(sub, fontSize = 10.5.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDirArrow(dir: String, c: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.1f
    val p = Path()
    when (dir) {
        "down" -> {
            p.moveTo(w * 0.5f, h * 0.12f); p.lineTo(w * 0.5f, h * 0.86f)
            p.moveTo(w * 0.26f, h * 0.62f); p.lineTo(w * 0.5f, h * 0.88f); p.lineTo(w * 0.74f, h * 0.62f)
        }
        "left" -> {
            p.moveTo(w * 0.88f, h * 0.5f); p.lineTo(w * 0.14f, h * 0.5f)
            p.moveTo(w * 0.38f, h * 0.26f); p.lineTo(w * 0.12f, h * 0.5f); p.lineTo(w * 0.38f, h * 0.74f)
        }
        "right" -> {
            p.moveTo(w * 0.12f, h * 0.5f); p.lineTo(w * 0.86f, h * 0.5f)
            p.moveTo(w * 0.62f, h * 0.26f); p.lineTo(w * 0.88f, h * 0.5f); p.lineTo(w * 0.62f, h * 0.74f)
        }
        else -> {
            p.moveTo(w * 0.5f, h * 0.88f); p.lineTo(w * 0.5f, h * 0.14f)
            p.moveTo(w * 0.26f, h * 0.38f); p.lineTo(w * 0.5f, h * 0.12f); p.lineTo(w * 0.74f, h * 0.38f)
        }
    }
    drawPath(p, c, style = Stroke(width = sw, cap = StrokeCap.Round))
}

// ============================================================ 定时 / 次数

fun limitSummary(): String {
    val parts = ArrayList<String>()
    if (AppPrefs.limitSec > 0) parts.add(fmtSec(AppPrefs.limitSec))
    if (AppPrefs.limitSwipes > 0) parts.add(AppPrefs.limitSwipes.toString() + tr(" 次", " swipes"))
    return if (parts.isEmpty()) tr("不限时 · 不限次", "No limits") else parts.joinToString(" · ")
}

@Composable
fun LimitsDialog(onOpenPace: () -> Unit, onDone: () -> Unit) {
    var secOn by remember { mutableStateOf(AppPrefs.limitSec > 0) }
    var secUnit by remember { mutableStateOf(if (AppPrefs.limitSec >= 3600) "h" else "m") }
    var secValue by remember {
        mutableStateOf(
            when {
                AppPrefs.limitSec <= 0 -> "30"
                AppPrefs.limitSec >= 3600 -> (AppPrefs.limitSec / 3600).toString()
                else -> (AppPrefs.limitSec / 60).toString()
            }
        )
    }
    var swOn by remember { mutableStateOf(AppPrefs.limitSwipes > 0) }
    var swValue by remember { mutableStateOf(if (AppPrefs.limitSwipes > 0) AppPrefs.limitSwipes.toString() else "100") }

    val factor = if (secUnit == "h") 3600 else 60
    val secTotal = (secValue.toIntOrNull() ?: 0) * factor

    SheetDialog(onDismiss = onDone) {
        SheetHeader(
            eyebrow = tr("定时与次数", "Time & count"),
            title = tr("跑多久、滑多少页", "How long, how many"),
            subtitle = tr(
                "不限就留空关掉。到点时循环自己停下，不会多滑一页。",
                "Turn either off to run without a limit. The loop stops itself when the limit is hit."
            ),
            actionLabel = tr("取消", "Cancel"),
            onAction = onDone
        )

        CardGap(16)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("定时时长", "Run for"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (secOn) fmtSec(secTotal.coerceIn(0, AppPrefs.MAX_LIMIT_SEC))
                        else tr("不限", "No limit"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = secOn,
                    onCheckedChange = { secOn = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
            if (secOn) {
                CardGap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("m" to tr("分钟", "min"), "h" to tr("小时", "h")).forEach { (k, label) ->
                        MiniSeg(label, secUnit == k) { secUnit = k }
                    }
                }
                CardGap(10)
                NumberInput(
                    text = secValue,
                    unit = if (secUnit == "h") tr("小时", "h") else tr("分钟", "min"),
                    onText = { raw -> secValue = raw.filter { it.isDigit() }.take(4) }
                )
                CardGap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 30, 60, 120).forEach { m ->
                        MiniChip(fmtSec(m * 60)) {
                            secUnit = "m"
                            secValue = m.toString()
                        }
                    }
                }
            }
        }

        CardGap(12)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("滑屏次数", "Swipe count"))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (swOn) (swValue.toIntOrNull() ?: 0).toString() + tr(" 页", " swipes")
                        else tr("不限", "No limit"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = swOn,
                    onCheckedChange = { swOn = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
            if (swOn) {
                CardGap(10)
                NumberInput(
                    text = swValue,
                    unit = tr("页", "swipes"),
                    onText = { raw -> swValue = raw.filter { it.isDigit() }.take(4) }
                )
                CardGap(10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 50, 100, 200).forEach { n ->
                        MiniChip(n.toString()) { swValue = n.toString() }
                    }
                }
            }
        }

        CardGap(12)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardEyebrow(tr("每页停留", "Dwell per page"))
                    Spacer(Modifier.height(4.dp))
                    Text(gapSummary(), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    CardGap(4)
                    CardHint(tr("就是两次滑动之间的间隔，含随机区间。", "The gap between two swipes, random range included."))
                }
                GhostButton(tr("去改", "Change"), onClick = onOpenPace)
            }
        }

        CardGap(18)
        PillButton(tr("保存", "Save"), onClick = {
            AppPrefs.updateLimits(
                sec = if (secOn) secTotal.coerceIn(60, AppPrefs.MAX_LIMIT_SEC) else 0,
                swipes = if (swOn) (swValue.toIntOrNull() ?: 0).coerceIn(0, AppPrefs.MAX_LIMIT_SWIPES) else 0
            )
            onDone()
        })
    }
}

@Composable
private fun MiniSeg(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) BrandBlue.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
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
private fun MiniChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .border(1.dp, cardStroke(), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun NumberInput(text: String, unit: String, onText: (String) -> Unit) {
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

// ============================================================ 轨迹录制

/**
 * 轨迹录制（2026-12 重做）。
 *
 * 三步各自独立，页面本身不滚动，用户不需要上下滑去找东西：
 * 1. 选方向：居中一屏，四个方向随便点；
 * 2. 示范：选完方向浮出一层窗口播这个方向的示范，可重播，也可直接开录；
 * 3. 录制：进入单独一屏，点「开始录制」才接收手指，划的时候实时显示笔迹。
 *
 * 录下来的每个点都带相对时间，回放按用户当时的手速走。
 */
@Composable
fun RecordDialog(onDone: () -> Unit) {
    SheetDialog(onDismiss = onDone) {
        RecordPanel(embedded = false, onDone = onDone)
    }
}

/** 三步：选方向 / 看示范（浮层）/ 录制（独立一屏） */
private enum class PathStage { Pick, Demo, Rec }

@Composable
fun RecordPanel(
    embedded: Boolean,
    onDone: () -> Unit,
    onRecordingChange: (Boolean) -> Unit = {}
) {
    val maxPaths = PathCodec.MAX_PATHS
    var stage by remember { mutableStateOf(PathStage.Pick) }
    var dir by remember { mutableStateOf(AppPrefs.direction) }
    var demoToken by remember { mutableStateOf(0) }
    var paths by remember {
        mutableStateOf(
            PathCodec.decode(AppPrefs.recordedPaths).filter { p ->
                // 旧版本曾把坐标钳成 (1,1)，这类“一整条压成一个点”的数据直接丢掉
                p.size >= 2 && p.any { kotlin.math.abs(it.x - p[0].x) > 0.02f || kotlin.math.abs(it.y - p[0].y) > 0.02f }
            }
        )
    }
    var useRec by remember { mutableStateOf(AppPrefs.useRecorded) }
    var jitter by remember { mutableStateOf(AppPrefs.pathJitter) }
    var redo by remember { mutableStateOf<List<List<PathCodec.PT>>>(emptyList()) }
    var selected by remember { mutableStateOf((paths.size - 1).coerceAtLeast(0)) }
    var recording by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf<List<PathCodec.PT>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    LaunchedEffect(recording) { onRecordingChange(recording) }
    DisposableEffect(Unit) { onDispose { onRecordingChange(false) } }

    fun commit(path: List<PathCodec.PT>) {
        if (path.size < 2) return
        val next = (paths + listOf(PathCodec.simplify(path, 60))).take(maxPaths)
        paths = next
        selected = next.lastIndex
        redo = emptyList()
    }

    fun undo() {
        if (paths.isEmpty()) return
        redo = redo + listOf(paths.last())
        paths = paths.dropLast(1)
        selected = (paths.size - 1).coerceAtLeast(0)
    }

    fun restore() {
        if (redo.isEmpty()) return
        paths = (paths + listOf(redo.last())).take(maxPaths)
        redo = redo.dropLast(1)
        selected = paths.lastIndex
    }

    Box(Modifier.fillMaxSize()) {
        when (stage) {

            // ---------- ① 选方向：整页居中，不滚动 ----------
            PathStage.Pick -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        tr("轨迹 · 第一步", "Path · step 1"),
                        fontSize = 11.5.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Medium,
                        color = BrandBlue
                    )
                    CardGap(12)
                    Text(
                        tr("你平时往哪个方向滑？", "Which way do you swipe?"),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    CardGap(8)
                    Text(
                        tr(
                            "选一个方向，先看它怎么滑，再录你自己的划法。",
                            "Pick one, watch how it goes, then record your own."
                        ),
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    CardGap(24)

                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DirTile("up", tr("上滑", "Up"), tr("推荐", "best"), Modifier.weight(1f)) {
                                dir = "up"; AppPrefs.updateDirection("up"); demoToken++; stage = PathStage.Demo
                            }
                            DirTile("down", tr("下滑", "Down"), null, Modifier.weight(1f)) {
                                dir = "down"; AppPrefs.updateDirection("down"); demoToken++; stage = PathStage.Demo
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DirTile("right", tr("左 → 右", "Left → right"), null, Modifier.weight(1f)) {
                                dir = "right"; AppPrefs.updateDirection("right"); demoToken++; stage = PathStage.Demo
                            }
                            DirTile("left", tr("右 → 左", "Right → left"), null, Modifier.weight(1f)) {
                                dir = "left"; AppPrefs.updateDirection("left"); demoToken++; stage = PathStage.Demo
                            }
                        }
                    }

                    CardGap(20)
                    Text(
                        tr(
                            "短视频、信息流一般是上滑；横版内容选横向那两个。",
                            "Short video feeds usually go up; horizontal ones use the side arrows."
                        ),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (paths.isNotEmpty()) {
                        CardGap(22)
                        GhostButton(
                            tr("继续录制（已有 " + paths.size + " 条）", "Keep recording (" + paths.size + " saved)"),
                            onClick = { stage = PathStage.Rec }
                        )
                    }
                }
            }

            // ---------- ② 示范：浮在上面的窗口 ----------
            PathStage.Demo -> {
                val d = dir ?: "up"
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x5A0E1526))
                ) {
                    Column(
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, cardStroke(), RoundedCornerShape(26.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            tr("第二步 · 示范", "Step 2 · demo"),
                            fontSize = 11.5.sp,
                            letterSpacing = 1.2.sp,
                            color = BrandBlue,
                            fontWeight = FontWeight.Medium
                        )
                        CardGap(6)
                        Text(
                            demoCaption(d),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        CardGap(12)
                        DemoStrip(direction = d, token = demoToken, modifier = Modifier.height(210.dp))
                        CardGap(14)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GhostButton(tr("重播", "Replay"), onClick = { demoToken++ })
                            GhostButton(tr("返回", "Back"), onClick = { stage = PathStage.Pick })
                            PillButton(
                                tr("去录制", "Record"),
                                modifier = Modifier.weight(1f),
                                onClick = { stage = PathStage.Rec; recording = false }
                            )
                        }
                    }
                }
            }

            // ---------- ③ 录制：独立一屏，自己带顶部栏 ----------
            PathStage.Rec -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    if (!recording) {
                                        live = emptyList()
                                        stage = if (paths.isEmpty()) PathStage.Pick else PathStage.Demo
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                tr("‹ 返回", "‹ Back"),
                                fontSize = 12.5.sp,
                                color = if (recording) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else BrandBlue
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (recording) tr("正在录制", "Recording") else tr("第三步 · 录制", "Step 3 · record"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (recording) BrandBlue else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "已录 " + paths.size + " / " + maxPaths,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 录制建议：多录几条 + 照自己平时的节奏划
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BrandBlue.copy(alpha = 0.06f))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Column {
                            Text(
                                tr("建议录 3–5 条，每条都按你平时刷视频的节奏来", "Record 3–5 paths, each at your normal pace"),
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF2F55D4)
                            )
                            Text(
                                tr(
                                    "该快手就快手、该慢就慢，什么时候松手也照旧——回放会按你这一条的速度走。",
                                    "Fast stays fast, slow stays slow, release when you normally would — playback follows that pace."
                                ),
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                color = Color(0xFF5B6B8F)
                            )
                        }
                    }

                    CardGap(8)

                    // 提示单独一行放在画布上方，保证任何时候都看得见
                    Text(
                        when {
                            live.size >= 2 -> tr(
                                "松手存下这一条 · " + fmtSec(live.last().t),
                                "Release to save · " + fmtSec(live.last().t)
                            )
                            recording -> tr("在下面的框里，按你自己的划法划一条", "Draw your own swipe in the box below")
                            paths.isEmpty() -> tr("先点「开始录制」，再在框里划", "Tap Start, then swipe in the box")
                            else -> tr("点「开始录制」继续加，或用下面这行改其中一条", "Tap Start to add, or use the row below to redo one")
                        },
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = if (recording) BrandBlue else Color(0xFF5B6B8F),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    CardGap(8)

                    // 画布：纯白底 + 明显描边，和页面底色拉开对比
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { canvasSize = it }
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .border(
                                if (recording) 2.dp else 1.5.dp,
                                if (recording) BrandBlue.copy(alpha = 0.7f) else Color(0xFFC9D3EE),
                                RoundedCornerShape(20.dp)
                            )
                            .pointerInput(recording) {
                                if (!recording) return@pointerInput
                                var t0 = 0L
                                detectDragGestures(
                                    onDragStart = { off ->
                                        t0 = System.currentTimeMillis()
                                        val n = toNorm(off, canvasSize)
                                        live = listOf(PathCodec.PT(n.first, n.second, 0L))
                                    },
                                    onDragEnd = {
                                        val done = live
                                        live = emptyList()
                                        if (done.size >= 2) commit(done)
                                    },
                                    onDragCancel = { live = emptyList() }
                                ) { change, _ ->
                                    change.consume()
                                    val n = toNorm(change.position, canvasSize)
                                    val t = (System.currentTimeMillis() - t0).coerceAtLeast(0L)
                                    live = live + PathCodec.PT(n.first, n.second, t)
                                }
                            }
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            // 淡网格，让画布看起来是「一块可以写东西的地方」
                            val step = size.width / 6f
                            var gx = step
                            while (gx < size.width) {
                                drawLine(
                                    Color(0xFFEDF1FB), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f
                                )
                                gx += step
                            }
                            var gy = step
                            while (gy < size.height) {
                                drawLine(
                                    Color(0xFFEDF1FB), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f
                                )
                                gy += step
                            }

                            paths.forEachIndexed { i, path ->
                                val isSel = i == selected
                                val a = if (isSel) 0.9f else (0.22f + 0.10f * i).coerceAtMost(0.55f)
                                drawPolyline(
                                    path.map { it.x to it.y },
                                    Color(0xFF3B5BDB).copy(alpha = a),
                                    size.width,
                                    size.height,
                                    if (isSel) 3.4f else 2f
                                )
                            }
                            if (live.size >= 2) {
                                // 实时笔迹：外发光 + 主线 + 笔尖，指到哪线到哪
                                val pts = live.map { it.x to it.y }
                                drawPolyline(pts, BrandBlue.copy(alpha = 0.18f), size.width, size.height, 14f)
                                drawPolyline(pts, BrandBlue, size.width, size.height, 3.5f)
                                val head = live.last()
                                drawCircle(
                                    BrandBlue.copy(alpha = 0.22f),
                                    radius = 13f,
                                    center = Offset(head.x * size.width, head.y * size.height)
                                )
                                drawCircle(
                                    BrandBlue,
                                    radius = 5.5f,
                                    center = Offset(head.x * size.width, head.y * size.height)
                                )
                            }
                        }
                        if (live.isEmpty() && paths.isEmpty()) {
                            Column(
                                Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    tr("在这里划一条", "Draw here"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFA9B4D0)
                                )
                                CardGap(4)
                                Text(
                                    tr("按住、拖、松手即存", "Press, drag, release to save"),
                                    fontSize = 11.sp,
                                    color = Color(0xFFBFC8DE)
                                )
                            }
                        }
                    }

                    CardGap(10)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillButton(
                            if (recording) tr("结束录制", "Stop") else tr("开始录制", "Start"),
                            enabled = recording || paths.size < maxPaths,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                recording = !recording
                                if (!recording) live = emptyList()
                            }
                        )
                        GhostButton(tr("撤销", "Undo"), enabled = paths.isNotEmpty(), onClick = { undo() })
                        GhostButton(tr("恢复", "Redo"), enabled = redo.isNotEmpty(), onClick = { restore() })
                    }

                    if (paths.isNotEmpty()) {
                        CardGap(6)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GhostButton(tr("‹ 上一条", "‹ Prev"), enabled = selected > 0, onClick = { selected-- })
                            Text(
                                tr(
                                    "第 " + (selected + 1) + " / " + paths.size + " 条 · " + fmtSec(PathCodec.durationMs(paths[selected])),
                                    "Path " + (selected + 1) + " of " + paths.size + " · " + fmtSec(PathCodec.durationMs(paths[selected]))
                                ),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GhostButton(tr("下一条 ›", "Next ›"), enabled = selected < paths.lastIndex, onClick = { selected++ })
                            Spacer(Modifier.weight(1f))
                            GhostButton(tr("重录这条", "Re-record"), enabled = !recording, onClick = {
                                redo = redo + listOf(paths[selected])
                                paths = paths.filterIndexed { i, _ -> i != selected }
                                selected = (paths.size - 1).coerceAtLeast(0)
                                recording = true
                            })
                        }
                    }

                    CardGap(10)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                tr("加一点随机抖动", "Add random jitter"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                tr(
                                    "在你这条轨迹上小幅变化起止点、缩放与速度，更像真人反复划",
                                    "Small variation in start/end, scale and speed, like a real person"
                                ),
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = jitter,
                            onCheckedChange = {
                                jitter = it
                                AppPrefs.updatePathJitter(it)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                        )
                    }

                    CardGap(8)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                tr("按录制的轨迹滑", "Use recorded paths"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                tr("开着时每次随机挑一条", "On = use a random saved path"),
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = useRec && paths.isNotEmpty(),
                            enabled = paths.isNotEmpty(),
                            onCheckedChange = { useRec = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                        )
                    }

                    CardGap(8)
                    PillButton(
                        tr(if (embedded) "保存" else "保存并关闭", if (embedded) "Save" else "Save & close"),
                        enabled = paths.isNotEmpty(),
                        onClick = {
                            AppPrefs.updateRecordedPaths(PathCodec.encode(paths))
                            AppPrefs.updateUseRecorded(useRec)
                            recording = false
                            onDone()
                        }
                    )
                    CardGap(12)
                }
            }
        }
    }
}

/** 方向选择的大方块 */
@Composable
private fun DirTile(
    key: String,
    label: String,
    badge: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, cardStroke(), RoundedCornerShape(16.dp))
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        if (badge != null) {
            Spacer(Modifier.size(5.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(BrandBlue.copy(alpha = 0.12f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(badge, fontSize = 7.5.sp, lineHeight = 10.sp, color = BrandBlue)
            }
        }
    }
}

/** 秒数展示：0.86 秒 */
private fun fmtSec(ms: Long): String =
    String.format(java.util.Locale.US, "%.2f 秒", ms.coerceAtLeast(0L) / 1000f)

/**
 * 按方向给出示范轨迹：四条都以中线为轴、几乎笔直，只有 1% 级的极轻弧线，
 * 避免早期那版「斜着飞」和「拐大弯」的观感。
 */
private fun demoPoints(dir: String): List<Pair<Float, Float>> {
    val pts = ArrayList<Pair<Float, Float>>(48)
    if (dir == "up" || dir == "down") {
        for (i in 0..47) {
            val t = i / 47f
            val x = 0.5f + 0.009f * kotlin.math.sin(Math.PI.toFloat() * t)
            val yUp = 0.84f - 0.68f * t
            pts.add(x to if (dir == "up") yUp else 1f - yUp)
        }
        // 下滑 = 上滑的 y 取反（已经是自上而下，不要再倒序）
    } else {
        for (i in 0..47) {
            val t = i / 47f
            val y = 0.5f + 0.010f * kotlin.math.sin(Math.PI.toFloat() * t)
            val xRight = 0.17f + 0.66f * t
            pts.add((if (dir == "right") xRight else 1f - xRight) to y)
        }
        // 右→左 = 左→右 的 x 取反（已经是自右而左，不要再倒序）
    }
    return pts
}

private fun demoCaption(dir: String): String = when (dir) {
    "up" -> tr("示范：从下往上滑", "Demo: swipe up")
    "down" -> tr("示范：从上往下滑", "Demo: swipe down")
    "right" -> tr("示范：从左往右滑", "Demo: swipe left → right")
    else -> tr("示范：从右往左滑", "Demo: swipe right → left")
}

/** 示范动画：选完方向播一遍（可重播），白点沿这个方向的真实形状走 */
@Composable
private fun DemoStrip(direction: String, token: Int, modifier: Modifier = Modifier) {
    val pts = remember(direction) { demoPoints(direction) }
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(direction, token) {
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            androidx.compose.animation.core.tween(
                durationMillis = 1100,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        )
    }

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2F55D4), Color(0xFF6A8DFF))))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // 底图：整条淡线
            val base = Path().apply {
                moveTo(pts[0].first * w, pts[0].second * h)
                for (i in 1 until pts.size) lineTo(pts[i].first * w, pts[i].second * h)
            }
            drawPath(base, Color.White.copy(alpha = 0.22f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))

            // 已经走过的部分
            val p = progress.value.coerceIn(0f, 1f)
            val upto = (p * (pts.size - 1)).toInt().coerceIn(0, pts.size - 1)
            val done = Path().apply {
                moveTo(pts[0].first * w, pts[0].second * h)
                for (i in 1..upto) lineTo(pts[i].first * w, pts[i].second * h)
            }
            drawPath(done, Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))

            val cur = pts[upto]
            val cx = cur.first * w
            val cy = cur.second * h
            drawCircle(Color.White.copy(alpha = 0.25f), radius = 15f, center = Offset(cx, cy))
            drawCircle(Color.White, radius = 6.5f, center = Offset(cx, cy))
        }
    }
}

private fun norm(x: Float, y: Float): Pair<Float, Float> =
    x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)

/** 像素坐标 → 0–1 归一化坐标；[size] 为画布实测像素尺寸 */
private fun toNorm(p: androidx.compose.ui.geometry.Offset, size: androidx.compose.ui.unit.IntSize): Pair<Float, Float> {
    val w = size.width.toFloat().coerceAtLeast(1f)
    val h = size.height.toFloat().coerceAtLeast(1f)
    return norm(p.x / w, p.y / h)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPolyline(
    pts: List<Pair<Float, Float>>,
    color: Color,
    w: Float,
    h: Float,
    width: Float
) {
    if (pts.size < 2) return
    val p = Path()
    p.moveTo(pts[0].first * w, pts[0].second * h)
    for (i in 1 until pts.size) p.lineTo(pts[i].first * w, pts[i].second * h)
    drawPath(p, color, style = Stroke(width = width, cap = StrokeCap.Round))
}

// ============================================================ 新功能引导

/**
 * 新功能引导：首次安装、以及从旧版升到这个版本的第一次都会弹。
 *
 * 两个开关的含义按用户的说法来：
 * - 记住上次选择：把这次选的方向 / 定时记下来，下次直接沿用；
 * - 下次不再询问：记到偏好里，后续版本也不再弹这个引导。
 */
@Composable
fun TourDialog(onFinish: (remember: Boolean, muted: Boolean) -> Unit) {
    var remember by remember { mutableStateOf(AppPrefs.rememberChoice) }
    var muted by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        androidx.compose.material3.Surface(
            shape = SheetShape,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, cardStroke()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                HeroStrip(
                    label = tr("新版本", "NEW"),
                    title = tr("这次能自己定滑法了", "Now you set the rules"),
                    subtitle = tr("四件事，都在首页底部，一眼能找到。", "Four things, all at the bottom of the home screen.")
                )

                CardGap(16)
                FeatureRow(tr("方向自选", "Pick a direction"), tr("上下左右都行，短视频场景推荐向上。", "Up, down, left, right — up is best for short video."))
                FeatureRow(tr("定时 · 限次", "Time and count limits"), tr("跑多久、滑多少页，到点自己停。", "Run for N minutes or N swipes, then stop."))
                FeatureRow(tr("轨迹录制", "Path recording"), tr("先看示范，再录 3–5 条自己的滑法，可选启用。", "Watch a demo, record 3–5 of your own swipes, optional."))
                FeatureRow(tr("每页停留", "Dwell time"), tr("两次滑动之间隔多久，秒 / 分 / 时都能填。", "Gap between swipes, in seconds, minutes or hours."))

                CardGap(14)
                SwitchRow(
                    title = tr("记住上次选择", "Remember my choices"),
                    hint = tr("下次打开沿用这次的方向与定时。", "Keep this direction and limit next time."),
                    checked = remember,
                    onChange = { remember = it }
                )
                CardGap(8)
                SwitchRow(
                    title = tr("下次不再询问", "Don't ask again"),
                    hint = tr("以后升级也不再弹这个说明。", "Skip this intro in future versions too."),
                    checked = muted,
                    onChange = { muted = it }
                )

                CardGap(18)
                PillButton(tr("开始体验", "Try it now"), onClick = { onFinish(remember, muted) })
            }
        }
    }
}

@Composable
private fun FeatureRow(title: String, hint: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .background(BrandBlue, CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            CardGap(3)
            CardHint(hint)
        }
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            CardGap(3)
            CardHint(hint)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
        )
    }
}

// ============================================================ 协议 + 隐私 + 风险（合并）

/**
 * 首次打开必须过的一道门：用户协议、隐私说明、风险告知合并成一页，
 * 勾选后才能点「同意并继续」。不同意就只能退出，不进主界面。
 *
 * 只做本地说明，不联网、不收集、不申请存储权限——条款里写的和代码里做的一致。
 */
@Composable
fun AgreementDialog(onAgree: () -> Unit, onQuit: () -> Unit) {
    var checked by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        androidx.compose.material3.Surface(
            shape = SheetShape,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, cardStroke()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
                SheetHeader(
                    eyebrow = tr("首次使用", "First run"),
                    title = tr("用之前，请先读这三段", "Read these three first"),
                    subtitle = tr(
                        "用户协议、隐私说明、风险告知合并成一页，一次读完。",
                        "Terms, privacy and risk notice in one page."
                    )
                )

                CardGap(14)
                Column(
                    Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    TermBlock(
                        tr("一、用户协议（要点）", "1. Terms (summary)"),
                        tr(
                            "本应用按 AGPL-3.0-or-later 及附加条款开源发布，可自由使用、修改、再分发；" +
                                "再分发时须保留同样的开源许可与版权声明。软件按「现状」提供，不承诺适用性。",
                            "Released under AGPL-3.0-or-later with additional terms: free to use, modify and redistribute, " +
                                "keeping the same licence and notices. Provided as-is, without warranty of fitness."
                        )
                    )
                    TermBlock(
                        tr("二、隐私说明", "2. Privacy"),
                        tr(
                            "不联网、不上传、不收集任何个人信息；不申请存储权限，不读取屏幕内容，" +
                                "不记录你看了什么。所有设置与录制的轨迹只存在本机，卸载即删除。",
                            "No network, no upload, no personal data collected. No storage permission, no screen reading, " +
                                "no logs of what you view. Settings and recorded paths stay on this device and die with the app."
                        )
                    )
                    TermBlock(
                        tr("三、风险告知（务必读）", "3. Risk notice (read this)"),
                        tr(
                            "本应用通过系统无障碍服务模拟手指滑动，可能被部分 App 判定为自动化行为，" +
                                "进而触发验证、限制功能或封禁账号。是否使用、用在哪些 App，由你自行判断并承担全部后果；" +
                                "作者不承担任何账号、数据或收益损失。请遵守目标平台的服务条款与当地法律，" +
                                "不要用于刷量、作弊、绕过风控等用途。",
                            "This app simulates swipes through the system accessibility service. Some apps may treat that as " +
                                "automation and respond with verification, feature limits or account bans. You decide whether and " +
                                "where to use it, and you bear all consequences; the author accepts no liability for lost accounts, " +
                                "data or earnings. Follow each platform's terms and local law — no view farming, cheating or " +
                                "risk-control bypassing."
                        )
                    )
                }

                CardGap(12)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { checked = !checked }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (checked) BrandBlue else Color.Transparent)
                            .border(1.5.dp, if (checked) BrandBlue else MaterialTheme.colorScheme.outline, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) {
                            Text("✓", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        tr("我已阅读并同意以上协议、隐私说明与风险告知", "I have read and agree to the terms, privacy and risk notice"),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                CardGap(14)
                PillButton(
                    tr("同意并继续", "Agree and continue"),
                    enabled = checked,
                    onClick = onAgree
                )
                CardGap(8)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        tr("不同意", "Decline"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onQuit() }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TermBlock(title: String, body: String) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        CardGap(4)
        Text(body, fontSize = 11.5.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
