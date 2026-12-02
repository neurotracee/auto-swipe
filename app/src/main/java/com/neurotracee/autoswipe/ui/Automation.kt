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
 * 轨迹录制：先看一段示范动画，再自己画 3–5 条，存下来之后可以按自己画的走。
 *
 * 不收系统触摸事件（AccessibilityService 拿不到普通触摸流，也不该去拿），
 * 而是在这个框里用 Compose 的手势采集，归一化成 0–1 的坐标再回放，所以
 * 对屏幕分辨率不敏感，也不会申请任何额外权限。
 */
@Composable
fun RecordDialog(onDone: () -> Unit) {
    SheetDialog(onDismiss = onDone) {
        RecordPanel(embedded = false, onDone = onDone)
    }
}

/**
 * 轨迹页正文：底部「轨迹」菜单直接铺在整页里，弹窗里则复用同一份内容。
 * [embedded] 只决定标题区是否显示「关闭」这个动作。
 */
@Composable
fun RecordPanel(embedded: Boolean, onDone: () -> Unit) {
    var paths by remember { mutableStateOf(PathCodec.decode(AppPrefs.recordedPaths)) }
    var useRec by remember { mutableStateOf(AppPrefs.useRecorded) }
    var live by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

        SheetHeader(
            eyebrow = tr("轨迹", "Path"),
            title = tr("录一条自己的滑法", "Record your own swipe"),
            subtitle = tr(
                "看示范 → 在下面的框里用手指划 3–5 条 → 保存。不录也能用，默认轨迹本来就够自然。",
                "Watch the demo, draw 3–5 swipes in the box, save. Optional — the default path is already natural."
            ),
            actionLabel = if (embedded) null else tr("关闭", "Close"),
            onAction = if (embedded) null else onDone
        )

        CardGap(16)
        DemoStrip()

        CardGap(14)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFFF6F8FF), Color(0xFFEFF2FE)))
                )
                .border(1.dp, Color(0xFFE1E5F7), RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { off -> live = listOf(norm(off.x, off.y)) },
                        onDragEnd = {
                            if (live.size >= 2) {
                                paths = (paths + listOf(PathCodec.simplify(live, 40))).take(5)
                            }
                            live = emptyList()
                        },
                        onDragCancel = { live = emptyList() }
                    ) { change, _ ->
                        val p = norm(change.position.x, change.position.y)
                        val last = live.lastOrNull()
                        if (last == null || kotlin.math.abs(last.first - p.first) + kotlin.math.abs(last.second - p.second) > 0.004f) {
                            live = live + p
                        }
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // 已录的几条，颜色由浅到深
                paths.forEachIndexed { i, path ->
                    val a = 0.18f + 0.10f * i
                    drawPolyline(path, Color(0xFF3B5BDB).copy(alpha = a.coerceAtMost(0.6f)), size.width, size.height, 2f)
                }
                // 正在画的这一条
                if (live.size >= 2) {
                    drawPolyline(live, BrandBlue, size.width, size.height, 3.5f)
                }
                if (live.isEmpty() && paths.isEmpty()) {
                    // 空状态提示只画十字准星，文字交给下面的说明
                    drawLine(
                        Color(0xFFB9C4E6), Offset(size.width / 2, size.height * 0.42f),
                        Offset(size.width / 2, size.height * 0.58f), strokeWidth = 2f
                    )
                    drawLine(
                        Color(0xFFC9D2EC), Offset(size.width * 0.42f, size.height / 2),
                        Offset(size.width * 0.58f, size.height / 2), strokeWidth = 2f
                    )
                }
            }
            Text(
                if (live.isEmpty()) tr("在这里划一下", "Swipe here") else tr("松手就存一条", "Release to save"),
                fontSize = 11.5.sp,
                color = Color(0xFF6B7799),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            )
        }

        CardGap(10)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("已录 " + paths.size + " / 5 条", "Recorded " + paths.size + " / 5"),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (paths.isNotEmpty()) {
                GhostButton(tr("清空", "Clear"), onClick = {
                    paths = emptyList()
                    useRec = false
                })
            }
        }

        CardGap(12)
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("按录制的轨迹滑", "Use recorded paths"), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    CardGap(3)
                    CardHint(
                        tr(
                            "关掉就用默认轨迹；开着时每次从录的几条里随机挑一条，位置和缩放仍会小幅变化。",
                            "Off = default path. On = pick one of your paths at random, with slight offset and scaling."
                        )
                    )
                }
                Switch(
                    checked = useRec && paths.isNotEmpty(),
                    enabled = paths.isNotEmpty(),
                    onCheckedChange = { useRec = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue)
                )
            }
        }

        CardGap(18)
        PillButton(
            tr("保存", "Save"),
            enabled = paths.size >= 1,
            onClick = {
                AppPrefs.updateRecordedPaths(PathCodec.encode(paths))
                AppPrefs.updateUseRecorded(useRec)
                onDone()
            }
        )
        if (paths.isEmpty()) {
            CardGap(8)
            CardHint(tr("至少录一条才能保存；不录直接关掉也能正常用。", "Record at least one to save — closing without recording is fine."))
        }
}

private fun norm(x: Float, y: Float): Pair<Float, Float> =
    x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)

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

/** 示范动画：一个圆点沿上滑轨迹匀速走，循环播放，让人一眼看懂要画什么 */
@Composable
private fun DemoStrip() {
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "demoT"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF7FB2FB))))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val x0 = size.width * 0.18f
            val x1 = size.width * 0.82f
            val y0 = size.height * 0.78f
            val y1 = size.height * 0.22f
            val path = Path().apply {
                moveTo(x0, y0)
                cubicTo(x0 + 24f, y0 - (y0 - y1) * 0.35f, x1 - 24f, y1 + (y0 - y1) * 0.35f, x1, y1)
            }
            drawPath(path, Color.White.copy(alpha = 0.35f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
            val u = 1f - t
            val px = u * u * u * x0 + 3 * u * u * t * (x0 + 24f) + 3 * u * t * t * (x1 - 24f) + t * t * t * x1
            val py = u * u * u * y0 + 3 * u * u * t * (y0 - (y0 - y1) * 0.35f) + 3 * u * t * t * (y1 + (y0 - y1) * 0.35f) + t * t * t * y1
            drawCircle(Color.White.copy(alpha = 0.28f), radius = 16f, center = Offset(px, py))
            drawCircle(Color.White, radius = 7f, center = Offset(px, py))
        }
        Text(
            tr("示范：一条自然的上滑", "Demo: one natural swipe"),
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp)
        )
    }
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
