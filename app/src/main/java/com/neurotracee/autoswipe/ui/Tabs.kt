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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val idleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            Tab.entries.forEach { t ->
                val on = t == current
                val iconColor = if (on) BrandBlue else idleColor
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(t) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(Modifier.size(23.dp)) {
                        drawTabIcon(t, iconColor)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr(t.labelZh, t.labelEn),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.3.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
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

    fun saveLimits() {
        val factor = if (secUnit == "h") 3600 else 60
        AppPrefs.updateLimits(
            sec = if (secOn) ((secValue.toIntOrNull() ?: 0) * factor).coerceIn(60, AppPrefs.MAX_LIMIT_SEC) else 0,
            swipes = if (swOn) (swValue.toIntOrNull() ?: 0).coerceIn(0, AppPrefs.MAX_LIMIT_SWIPES) else 0
        )
    }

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
            tr("方向、节奏、跑多久、滑多少页，都在这一页", "Direction, pace, how long and how many — all here"),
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
                            selected = dir == key,
                            modifier = Modifier.weight(1f)
                        ) {
                            dir = key
                            AppPrefs.updateDirection(key)
                        }
                    }
                }
                CardGap(8)
            }
            CardHint(
                tr(
                    "短视频和信息流选向上最自然；四个方向都保留随机抖动与三段速度。",
                    "Up is the natural choice for short video; all four keep the jitter and three-stage speed."
                )
            )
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

/** 「轨迹」页：直接把录制面板铺满整页 */
@Composable
fun PathTab() {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 26.dp)
        ) {
            RecordPanel(embedded = true, onDone = {})
        }
    }
}
