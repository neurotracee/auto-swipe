package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neurotracee.autoswipe.AppPrefs

/** 当前节奏的一句话摘要，首页、顶栏、设置页、开始提示共用，保证几处说法一致 */
fun gapSummary(): String = if (AppPrefs.gapMode == "fixed") {
    tr("每 " + fmtSec(AppPrefs.gapFixedSec) + "一次", "every " + fmtSec(AppPrefs.gapFixedSec))
} else {
    tr(
        "每 " + fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec) + "随机",
        "every " + fmtSec(AppPrefs.gapMinSec) + "–" + fmtSec(AppPrefs.gapMaxSec) + " at random"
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

private fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }.take(5)

/**
 * 滑动节奏：首次启动问一遍，之后从设置里也能随时改。
 *
 * 版式跟首页同一套：一张张白卡、18dp 圆角、说明压成小字；
 * 选中的卡淡蓝底加蓝描边，没选中的只有一层极淡描边，不抢视线。
 */
@Composable
fun GapDialog(firstRun: Boolean, onDone: () -> Unit) {
    var mode by remember { mutableStateOf(AppPrefs.gapMode) }
    var minText by remember { mutableStateOf(AppPrefs.gapMinSec.toString()) }
    var maxText by remember { mutableStateOf(AppPrefs.gapMaxSec.toString()) }
    var fixedText by remember { mutableStateOf(AppPrefs.gapFixedSec.toString()) }

    val minV = minText.toIntOrNull()
    val maxV = maxText.toIntOrNull()
    val fixedV = fixedText.toIntOrNull()

    val error = when {
        mode == "fixed" && fixedV == null -> tr("请先填固定秒数", "Enter the fixed interval")
        mode == "fixed" && (fixedV!! < AppPrefs.MIN_GAP_SEC || fixedV > AppPrefs.MAX_GAP_SEC) ->
            tr("固定秒数要在 1-86400 之间（最长 1 天）", "The fixed interval must be 1-86400 s")
        mode == "random" && minV == null -> tr("请先填最小秒数", "Enter the minimum")
        mode == "random" && maxV == null -> tr("请先填最大秒数", "Enter the maximum")
        mode == "random" && (minV!! < AppPrefs.MIN_GAP_SEC || minV > AppPrefs.MAX_GAP_SEC) ->
            tr("最小秒数要在 1-86400 之间（最长 1 天）", "The minimum must be 1-86400 s")
        mode == "random" && (maxV!! < AppPrefs.MIN_GAP_SEC || maxV > AppPrefs.MAX_GAP_SEC) ->
            tr("最大秒数要在 1-86400 之间（最长 1 天）", "The maximum must be 1-86400 s")
        mode == "random" && maxV!! < minV!! -> tr("最大秒数不能小于最小秒数", "The maximum cannot be below the minimum")
        else -> ""
    }
    val ok = error.isBlank()

    SheetDialog(onDismiss = { if (!firstRun) onDone() }) {
        SheetHeader(
            eyebrow = if (firstRun) tr("第一次设置", "First run") else tr("设置", "Settings"),
            title = if (firstRun) tr("先定一下节奏", "Set the pace") else tr("滑动节奏", "Swipe pace"),
            subtitle = tr(
                "隔多久滑一次，由你说了算；两种任选，随时能改。",
                "How often the app swipes is your call; pick one, change it any time."
            ),
            actionLabel = if (firstRun) null else tr("取消", "Cancel"),
            onAction = if (firstRun) null else onDone
        )

        CardGap(18)
        PaceOptionCard(
            selected = mode == "random",
            title = tr("随机区间", "Random range"),
            desc = tr("每次在区间里重新抽一个秒数，节奏更像人。", "A fresh interval is drawn each time, so the rhythm looks human."),
            onClick = { mode = "random" }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SecondField(
                    label = tr("最少", "Min"),
                    value = minText,
                    onValue = { minText = digitsOnly(it) },
                    enabled = mode == "random"
                )
                Box(
                    Modifier
                        .padding(horizontal = 10.dp)
                        .width(14.dp)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                SecondField(
                    label = tr("最多", "Max"),
                    value = maxText,
                    onValue = { maxText = digitsOnly(it) },
                    enabled = mode == "random"
                )
                Spacer(Modifier.width(10.dp))
                Text(tr("秒", "s"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        CardGap(10)
        PaceOptionCard(
            selected = mode == "fixed",
            title = tr("固定秒数", "Fixed interval"),
            desc = tr("每次间隔完全一样，节奏可预测。", "Same gap every time, so the pace is predictable."),
            onClick = { mode = "fixed" }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SecondField(
                    label = tr("间隔", "Interval"),
                    value = fixedText,
                    onValue = { fixedText = digitsOnly(it) },
                    enabled = mode == "fixed"
                )
                Spacer(Modifier.width(10.dp))
                Text(tr("秒", "s"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        CardGap(12)
        Box(Modifier.fillMaxWidth()) {
            CardHint(
                tr(
                    "秒数能填 1-86400（最长 1 天）；填大数也能用，只是滑得更慢。",
                    "Seconds accept 1-86400 (up to 1 day); larger values work, they just swipe slower."
                )
            )
        }

        CardGap(14)
        SoftCard(tint = BrandBlue.copy(alpha = 0.06f), stroke = BrandBlue.copy(alpha = 0.18f)) {
            CardEyebrow(tr("现在的效果", "What you get"), accent = BrandBlue)
            Spacer(Modifier.height(7.dp))
            Text(
                when {
                    !ok -> error
                    mode == "fixed" -> tr(
                        "每 " + fmtSec(fixedV!!) + "滑一次，节奏固定。",
                        "One swipe every " + fmtSec(fixedV!!) + ", always the same."
                    )
                    else -> tr(
                        "每次在 " + fmtSec(minV!!) + "–" + fmtSec(maxV!!) + "之间随机，平均约 " + fmtSec((minV!! + maxV!!) / 2) + "一次。",
                        "A swipe every " + fmtSec(minV!!) + "–" + fmtSec(maxV!!) + " at random, about " + fmtSec((minV!! + maxV!!) / 2) + " on average."
                    )
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = if (ok) MaterialTheme.colorScheme.onSurface else DangerRed
            )
        }

        CardGap(18)
        PillButton(
            text = if (firstRun) tr("就这么用", "Start using it") else tr("保存", "Save"),
            enabled = ok,
            onClick = {
                AppPrefs.updateGap(
                    mode = mode,
                    minSec = minV ?: AppPrefs.gapMinSec,
                    maxSec = maxV ?: AppPrefs.gapMaxSec,
                    fixedSec = fixedV ?: AppPrefs.gapFixedSec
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

/** 一张可选的节奏卡：左圆点、右说明；选中时淡蓝底加蓝描边 */
@Composable
private fun PaceOptionCard(
    selected: Boolean,
    title: String,
    desc: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    SoftCard(
        tint = if (selected) BrandBlue.copy(alpha = 0.05f) else cardTint(),
        stroke = if (selected) BrandBlue.copy(alpha = 0.45f) else cardStroke(),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(19.dp)
                    .border(
                        1.6.dp,
                        if (selected) BrandBlue else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Box(Modifier.size(9.dp).background(BrandBlue, CircleShape))
            }
            Spacer(Modifier.width(11.dp))
            Text(
                title,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(7.dp))
        CardHint(desc)
        Spacer(Modifier.height(11.dp))
        content()
    }
}

/** 秒数输入框：数字键盘、12dp 圆角、窄一点，旁边配单位 */
@Composable
private fun SecondField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    enabled: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        enabled = enabled,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(98.dp)
    )
}