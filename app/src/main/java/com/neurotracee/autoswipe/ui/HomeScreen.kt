package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.neurotracee.autoswipe.AppState
import com.neurotracee.autoswipe.AppVersion
import com.neurotracee.autoswipe.AppPrefs
import com.neurotracee.autoswipe.PathCodec

/**
 * 首页：一张渐变主卡说明「现在在不在翻」，下面两行权限，最后一行三枚小标签。
 * 图形用 Canvas 现画，不塞文字。
 */
@Composable
fun HomeScreen(
    accessibilityOn: Boolean,
    overlayOn: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onToggleBall: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSite: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenGitee: () -> Unit,
    onOpenPace: () -> Unit = {},
    onOpenDirection: () -> Unit = {},
    onOpenLimits: () -> Unit = {},
    onOpenRecord: () -> Unit = {},
    crashNotice: Boolean = false,
    crashTitle: String = "",
    onOpenLogs: () -> Unit = {},
    onDismissCrash: () -> Unit = {}
) {
    // 点「开始翻页」但缺权限时：对应的权限框闪红两轮，并给一句提示
    var pulseToken by remember { mutableStateOf(0) }
    var promptPerms by remember { mutableStateOf(false) }
    val pulse = remember { Animatable(0f) }
    val missAcc = !accessibilityOn
    val missOv = !overlayOn

    LaunchedEffect(pulseToken) {
        if (pulseToken == 0) return@LaunchedEffect
        promptPerms = true
        repeat(2) { round ->
            repeat(3) {
                pulse.animateTo(1f, tween(130))
                pulse.animateTo(0f, tween(150))
            }
            if (round == 0) kotlinx.coroutines.delay(420)
        }
        promptPerms = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        if (crashNotice) {
            CrashNoticeRow(crashTitle, onOpenLogs, onDismissCrash)
            Spacer(Modifier.height(14.dp))
        }

        HeroCard(
            running = AppState.running,
            accessibilityOn = accessibilityOn,
            count = AppState.swipeCount,
            left = AppState.leftSeconds,
            ballVisible = AppState.ballVisible,
            onStart = onStart,
            onStop = onStop,
            onToggleBall = onToggleBall,
            onPrimary = {
                if (missAcc || missOv) {
                    pulseToken++
                } else if (AppState.running) {
                    onStop()
                } else {
                    onStart()
                }
            }
        )

        if (promptPerms) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (missAcc && missOv) {
                    tr(
                        "先把下面两个权限都打开（标红的框会闪），再点「开始翻页」",
                        "Turn on both permissions below (the flashing ones), then tap Start"
                    )
                } else if (missAcc) {
                    tr("先去把「无障碍服务」打开，再点「开始翻页」", "Turn on Accessibility first, then tap Start")
                } else {
                    tr("先去把「悬浮窗权限」打开，再点「开始翻页」", "Turn on Overlay first, then tap Start")
                },
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = WarnRed,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(30.dp))
        PermissionRow(
            glyph = Glyph.Swipe,
            title = tr("无障碍服务", "Accessibility"),
            hint = tr("代替手指上滑", "Swipes for your finger"),
            done = accessibilityOn,
            onOpen = onOpenAccessibility,
            flash = if (missAcc) pulse.value else 0f,
            prompt = promptPerms && missAcc
        )
        Spacer(Modifier.height(14.dp))
        PermissionRow(
            glyph = Glyph.Ball,
            title = tr("悬浮窗权限", "Overlay"),
            hint = tr("让小球浮在最上层", "Puts the ball on top"),
            done = overlayOn,
            onOpen = onOpenOverlay,
            flash = if (missOv) pulse.value else 0f,
            prompt = promptPerms && missOv
        )

        Spacer(Modifier.height(28.dp))
        Text(
            gapSummary() + tr(" · 拟人轨迹 · 全程离线", " · human-like · offline"),
            fontSize = 12.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(30.dp))
        Footer(onOpenSite = onOpenSite, onOpenRepo = onOpenRepo, onOpenGitee = onOpenGitee)
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun HeroCard(
    running: Boolean,
    accessibilityOn: Boolean,
    count: Int,
    left: Int,
    ballVisible: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleBall: () -> Unit,
    onPrimary: () -> Unit
) {
    val gradient = if (running) {
        Brush.linearGradient(
            listOf(Color(0xFF4338CA), Color(0xFF7C5CF5), Color(0xFFA07BF7)),
            start = Offset(0f, 0f),
            end = Offset(900f, 760f)
        )
    } else {
        Brush.linearGradient(
            listOf(Color(0xFF1D4ED8), Color(0xFF4C8DF6), Color(0xFF7FB2FB)),
            start = Offset(0f, 0f),
            end = Offset(900f, 760f)
        )
    }
    val title = when {
        running -> tr("正在翻页", "Swiping")
        accessibilityOn -> tr("已暂停", "Paused")
        else -> tr("还没开始", "Not running")
    }
    val sub = when {
        running -> tr("已翻 $count 页 · 下次约 $left 秒", "$count swipes · next ~$left s")
        accessibilityOn -> tr("点小球或下面的按钮开始", "Tap the ball or the button below")
        else -> tr("先把无障碍打开", "Turn accessibility on first")
    }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(gradient)
    ) {
        // 右上角的装饰：一条向上的轨迹 + 两只箭头 + 一圈柔光，纯装饰，不承载信息
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width * 0.92f, size.height * 0.02f)
            val r = size.width * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(0f to Color.White.copy(alpha = 0.22f), 1f to Color.Transparent),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )
            drawSwipeTrail(size.width * 0.82f, size.height * 0.34f, size.height * 0.92f)
        }

        Column(Modifier.padding(horizontal = 22.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("自动滑屏器", "AUTO SWIPE"),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 2.4.sp,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        if (running) tr("运行中", "Running") else tr("待机", "Idle"),
                        Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
            Text(
                title,
                fontSize = 34.sp,
                lineHeight = 46.sp,
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(14.dp))
            Text(
                sub,
                fontSize = 12.5.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.3.sp,
                color = Color.White.copy(alpha = 0.82f)
            )

            Spacer(Modifier.height(34.dp))
            // 缺权限时按钮仍可点：点下去会让下面缺的那几个框闪红并给提示
            val btnBg = if (accessibilityOn) Color.White else Color.White.copy(alpha = 0.55f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(btnBg)
                    .clickable { onPrimary() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (running) tr("暂停", "Pause") else tr("开始翻页", "Start"),
                    fontSize = 16.5.sp,
                    lineHeight = 22.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (accessibilityOn) Color(0xFF33406B) else Color.White.copy(alpha = 0.7f)
                )
            }
            Spacer(Modifier.height(10.dp))
            // 这行原来 12sp、75% 白，在渐变底上几乎看不清；提到 14sp、92% 白并加粗一档
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleBall() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (ballVisible) tr("隐藏小球", "Hide ball") else tr("显示小球", "Show ball"),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun CrashNoticeRow(crashTitle: String, onOpenLogs: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WarnAmber.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                tr("上次崩过一次", "The app crashed last time"),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF8A5A00)
            )
            if (crashTitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    crashTitle,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF8A5A00)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                tr(
                    "日志已经存下来了。去「设置 → 关于与开源信息 → 日志」能看到当时的堆栈，复制或存成 TXT 就能反馈。",
                    "The log was saved. Open Settings → About & open source → Logs to see the stack trace, then copy it or save a TXT."
                ),
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = Color(0xFF8A5A00).copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("查看日志 ›", "Open logs ›"), fontSize = 11.5.sp, color = BrandBlue, modifier = Modifier.clickable { onOpenLogs() })
                Spacer(Modifier.width(14.dp))
                Text(
                    tr("知道了", "Dismiss"),
                    fontSize = 11.5.sp,
                    color = Color(0xFF8A5A00).copy(alpha = 0.7f),
                    modifier = Modifier.clickable { onDismiss() }
                )
            }
        }
    }
}

/** 在画布右侧画一条向上弯的轨迹 + 箭头，纯装饰。 */
private fun DrawScope.drawSwipeTrail(x: Float, top: Float, bottom: Float) {
    val p0 = Offset(x, bottom)
    val p1 = Offset(x + 30f, top + (bottom - top) * 0.35f)
    val p2 = Offset(x - 30f, top + (bottom - top) * 0.72f)
    val p3 = Offset(x, top)

    val path = Path()
    path.moveTo(p0.x, p0.y)
    path.cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
    drawPath(
        path,
        color = Color.White.copy(alpha = 0.36f),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
    )

    // 轨迹上的几个点，暗示一次次上滑，点都落在曲线上
    for (i in 0..3) {
        val t = 0.22f + i * 0.22f
        drawCircle(Color.White.copy(alpha = 0.32f), radius = 3.6f, center = cubicAt(p0, p1, p2, p3, t))
    }

    // 顶部箭头
    val head = Path()
    head.moveTo(x - 12f, top + 16f)
    head.lineTo(x, top)
    head.lineTo(x + 12f, top + 16f)
    drawPath(head, Color.White.copy(alpha = 0.42f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
}

private fun cubicAt(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val x = u * u * u * p0.x + 3f * u * u * t * p1.x + 3f * u * t * t * p2.x + t * t * t * p3.x
    val y = u * u * u * p0.y + 3f * u * u * t * p1.y + 3f * u * t * t * p2.y + t * t * t * p3.y
    return Offset(x, y)
}

private enum class Glyph { Swipe, Ball }

@Composable
private fun PermissionRow(
    glyph: Glyph,
    title: String,
    hint: String,
    done: Boolean,
    onOpen: () -> Unit,
    flash: Float = 0f,
    prompt: Boolean = false
) {
    val hot = flash > 0.01f
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (hot) lerp(MaterialTheme.colorScheme.surface, WarnRed.copy(alpha = 0.16f), flash)
        else MaterialTheme.colorScheme.surface,
        border = if (hot) BorderStroke((1.2f + 1.6f * flash).dp, WarnRed.copy(alpha = 0.3f + 0.65f * flash))
        else BorderStroke(1.dp, Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 19.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (done) SuccessGreen.copy(alpha = 0.12f) else BrandBlue.copy(alpha = 0.10f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(20.dp)) {
                    val c = if (done) SuccessGreen else BrandBlue
                    when (glyph) {
                        Glyph.Swipe -> {
                            // 一条上滑轨迹 + 箭头
                            val p = Path()
                            p.moveTo(size.width * 0.5f, size.height * 0.95f)
                            p.cubicTo(
                                size.width * 0.8f, size.height * 0.7f,
                                size.width * 0.2f, size.height * 0.4f,
                                size.width * 0.5f, size.height * 0.05f
                            )
                            drawPath(p, c, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                            val h = Path()
                            h.moveTo(size.width * 0.3f, size.height * 0.24f)
                            h.lineTo(size.width * 0.5f, size.height * 0.05f)
                            h.lineTo(size.width * 0.7f, size.height * 0.24f)
                            drawPath(h, c, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                        }
                        Glyph.Ball -> {
                            drawCircle(c, radius = size.minDimension * 0.26f, center = center)
                            drawCircle(
                                c.copy(alpha = 0.35f),
                                radius = size.minDimension * 0.42f,
                                center = center,
                                style = Stroke(width = 1.6f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    letterSpacing = 0.3.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    hint,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp,
                    letterSpacing = 0.2.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = when {
                    done -> SuccessGreen.copy(alpha = 0.12f)
                    prompt -> WarnRed.copy(alpha = 0.14f)
                    else -> BrandBlue.copy(alpha = 0.10f)
                }
            ) {
                Text(
                    when {
                        done -> tr("已开", "On")
                        prompt -> tr("去打开 ›", "Turn on ›")
                        else -> tr("去开", "Turn on")
                    },
                    Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        done -> SuccessGreen
                        prompt -> WarnRed
                        else -> BrandBlue
                    }
                )
            }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Footer(onOpenSite: () -> Unit, onOpenRepo: () -> Unit, onOpenGitee: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tr("官网", "Site"),
            fontSize = 11.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { onOpenSite() }
        )
        Text("  ·  ", fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "v" + AppVersion.name,
            fontSize = 11.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("  ·  ", fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "★ GitHub",
            fontSize = 11.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { onOpenRepo() }
        )
        Text("  ·  ", fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "★ Gitee",
            fontSize = 11.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { onOpenGitee() }
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

