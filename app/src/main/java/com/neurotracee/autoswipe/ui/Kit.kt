package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 全局的卡片语言。首页是这套样子，设置页、关于页、更新弹窗、节奏弹窗、时间选择
 * 全部照这套走，别再出现「首页精致、弹窗像工程版」的割裂。
 *
 * 三条规矩：
 * - 一张卡片只放一件事：标题、内容、一句小字说明，用留白分开，不画分割线；
 * - 圆角统一 18dp（弹窗外壳 24dp），描边只用 1dp 的 6% 灰，不加重色边框；
 * - 重点用颜色和字号分层，不用密集的加粗矩阵。
 */
val CardShape = RoundedCornerShape(18.dp)
val SheetShape = RoundedCornerShape(24.dp)
val PillShape = RoundedCornerShape(999.dp)

/** 卡片底色：亮色是纯白，暗色自动变成比背景稍亮的一层 */
@Composable
fun cardTint(): Color = MaterialTheme.colorScheme.surface

/** 卡片描边：极淡，只用来把卡片和背景分开 */
@Composable
fun cardStroke(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

/**
 * 弹窗外壳：圆角 24dp 的白卡 + 极淡描边，内容自己滚。
 * 里面默认上下留 20dp、左右 18dp 的内边距，卡片之间自己排间距。
 */
@Composable
fun SheetDialog(
    onDismiss: () -> Unit,
    dismissOutside: Boolean = false,
    maxHeightRatio: Float = 0.88f,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOutside
        )
    ) {
        Surface(
            shape = SheetShape,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, cardStroke()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * maxHeightRatio).dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                content = content
            )
        }
    }
}

/** 弹窗标题区：小字标签 + 大标题 + 一句说明，右侧留一个不抢戏的动作 */
@Composable
fun SheetHeader(
    title: String,
    subtitle: String? = null,
    eyebrow: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    accent: Color = BrandBlue
) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            if (!eyebrow.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(accent, CircleShape)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        eyebrow,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 1.4.sp,
                        color = accent
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(
                title,
                fontSize = 21.sp,
                lineHeight = 29.sp,
                letterSpacing = 0.3.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
                modifier = Modifier
                    .clip(PillShape)
                    .clickable { onAction() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/** 一张卡：白底、18dp 圆角、淡描边，内容按需填 */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    tint: Color = cardTint(),
    stroke: Color = cardStroke(),
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = CardShape,
        color = tint,
        border = androidx.compose.foundation.BorderStroke(1.dp, stroke),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** 卡片里的小标题：全大写感的短标签，配一枚色点 */
@Composable
fun CardEyebrow(text: String, accent: Color = BrandBlue) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).background(accent, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.6.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 卡片里的一句说明，字号小、颜色浅，永远跟在内容后面 */
@Composable
fun CardHint(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        fontSize = 10.5.sp,
        lineHeight = 16.sp,
        color = color.copy(alpha = 0.9f)
    )
}

/** 渐变头图：只用在弹窗顶部那一块，和首页 Hero 同一套色 */
@Composable
fun HeroStrip(
    label: String,
    title: String,
    subtitle: String,
    gradient: Brush? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                gradient ?: Brush.linearGradient(
                    listOf(Color(0xFF1D4ED8), Color(0xFF4C8DF6), Color(0xFF7FB2FB))
                )
            )
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                label,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 2.sp,
                color = Color.White.copy(alpha = 0.72f)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                title,
                fontSize = 26.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = Color.White.copy(alpha = 0.84f)
            )
            content()
        }
    }
}

/** 主按钮：整宽、52dp、16dp 圆角，和首页「开始翻页」同一手感 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = BrandBlue,
    contentColor: Color = Color.White,
    enabled: Boolean = true
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) container else container.copy(alpha = 0.35f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 15.5.sp,
            lineHeight = 21.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.7f)
        )
    }
}

/** 次按钮：只有字和极淡底色，不跟主按钮抢 */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true
) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) color else color.copy(alpha = 0.45f)
        )
    }
}

/** 胶囊：状态、标签、页码这类小信息 */
@Composable
fun TagPill(text: String, color: Color = BrandBlue) {
    Surface(shape = PillShape, color = color.copy(alpha = 0.12f)) {
        Text(
            text,
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.4.sp,
            color = color
        )
    }
}

/** 可点的一行：标题 + 说明 + 右侧箭头，整行是热区 */
@Composable
fun CardRow(
    title: String,
    subtitle: String? = null,
    trailing: String = "›",
    trailingColor: Color = BrandBlue,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                CardHint(subtitle)
            }
        }
        Text(trailing, fontSize = 16.sp, color = trailingColor, modifier = Modifier.padding(start = 10.dp))
    }
}

/** 段落之间的统一间距 */
@Composable
fun CardGap(h: Int = 10) {
    Spacer(Modifier.height(h.dp))
}

/** 两段内容之间的细分隔（只在同一个卡片内部偶尔用） */
@Composable
fun ThinLine() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}

/** 横向排一排按钮，间距统一 */
@Composable
fun ButtonRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}
