package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neurotracee.autoswipe.AppPrefs

/**
 * 当前节奏的一句话摘要，首页、顶栏、设置页、开始提示共用，保证几处说法一致。
 * 不是 @Composable：Toast 之类的普通函数里也要能直接拿到这句话。
 */
fun gapSummary(): String = if (AppPrefs.gapMode == "fixed") {
    tr("每 ${AppPrefs.gapFixedSec} 秒一次", "every ${AppPrefs.gapFixedSec} s")
} else {
    tr(
        "每 ${AppPrefs.gapMinSec}–${AppPrefs.gapMaxSec} 秒随机",
        "every ${AppPrefs.gapMinSec}–${AppPrefs.gapMaxSec} s at random"
    )
}

/** 输入框里的秒数：只留数字，最多四位（上限 3600），空串交给校验去拦 */
private fun digitsOnly(raw: String): String =
    raw.filter { it.isDigit() }.take(4)

/**
 * 滑动节奏：首次启动问一遍，之后从设置里也能随时改。
 *
 * 两个选项，二选一：
 * - 随机区间：每次在「最小–最大」之间重新抽一个秒数，最像人；
 * - 固定秒数：每次都一样，节奏可预测。
 *
 * 秒数范围 1–3600（1 秒到 1 小时）。校验不过时「保存」是灰的，并直接说明哪里不对，
 * 不会悄悄改成一个用户没输入的值。
 *
 * @param firstRun true 表示首次启动的引导：按钮写「就这么用」，并多一句随时可改的说明。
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
            tr("固定秒数要在 1–3600 之间", "The fixed interval must be 1–3600 s")
        mode == "random" && minV == null -> tr("请先填最小秒数", "Enter the minimum")
        mode == "random" && maxV == null -> tr("请先填最大秒数", "Enter the maximum")
        mode == "random" && (minV!! < AppPrefs.MIN_GAP_SEC || minV > AppPrefs.MAX_GAP_SEC) ->
            tr("最小秒数要在 1–3600 之间", "The minimum must be 1–3600 s")
        mode == "random" && (maxV!! < AppPrefs.MIN_GAP_SEC || maxV > AppPrefs.MAX_GAP_SEC) ->
            tr("最大秒数要在 1–3600 之间", "The maximum must be 1–3600 s")
        mode == "random" && maxV!! < minV!! -> tr("最大秒数不能小于最小秒数", "The maximum cannot be below the minimum")
        else -> ""
    }
    val ok = error.isBlank()

    Dialog(
        onDismissRequest = { if (!firstRun) onDone() },
        properties = DialogProperties(
            dismissOnBackPress = !firstRun,
            dismissOnClickOutside = false
        )
    ) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.86f).dp)
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (firstRun) tr("先定一下节奏", "Set the pace") else tr("滑动节奏", "Swipe pace"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (!firstRun) {
                        TextButton(onClick = onDone) {
                            Text(tr("取消", "Cancel"), fontSize = 12.5.sp)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        "App 隔多久帮你滑一次，由你说了算。两种都只在本地生效，随时能改。",
                        "You decide how often the app swipes for you. Both modes run locally and can be changed anytime."
                    ),
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))
                OptionCard(
                    title = tr("随机区间", "Random range"),
                    desc = tr(
                        "每次在区间里重新抽一个秒数，节奏更像人，也不容易被平台看出规律。",
                        "A fresh interval is drawn each time — more human, and harder to spot as a pattern."
                    ),
                    selected = mode == "random",
                    onClick = { mode = "random" }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SecondField(
                            label = tr("最少", "Min"),
                            value = minText,
                            onValue = { minText = digitsOnly(it) },
                            enabled = mode == "random"
                        )
                        Text(
                            "—",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        SecondField(
                            label = tr("最多", "Max"),
                            value = maxText,
                            onValue = { maxText = digitsOnly(it) },
                            enabled = mode == "random"
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            tr("秒", "s"),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OptionCard(
                    title = tr("固定秒数", "Fixed interval"),
                    desc = tr(
                        "每次间隔完全一样，节奏可预测，适合需要稳定速度的场景。",
                        "Same gap every time — predictable, good when you want a steady pace."
                    ),
                    selected = mode == "fixed",
                    onClick = { mode = "fixed" }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SecondField(
                            label = tr("间隔", "Interval"),
                            value = fixedText,
                            onValue = { fixedText = digitsOnly(it) },
                            enabled = mode == "fixed"
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("秒", "s"),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BrandBlue.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            tr("现在的效果", "What you get"),
                            fontSize = 11.sp,
                            color = BrandBlue
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            when {
                                !ok -> error
                                mode == "fixed" -> tr(
                                    "每 ${fixedV} 秒滑一次，节奏固定。",
                                    "One swipe every ${fixedV} s, always the same."
                                )
                                else -> tr(
                                    "每次在 ${minV}–${maxV} 秒之间随机，平均约 ${(minV!! + maxV!!) / 2} 秒一次。",
                                    "A swipe every ${minV}–${maxV} s at random, about ${(minV!! + maxV!!) / 2} s on average."
                                )
                            },
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (ok) MaterialTheme.colorScheme.onSurface else DangerRed
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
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
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                    ) {
                        Text(if (firstRun) tr("就这么用", "Start using it") else tr("保存", "Save"), fontSize = 13.5.sp)
                    }
                }

                if (firstRun) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "之后想改：设置 → 滑动节奏。默认是 2–30 秒随机，不改也能直接用。",
                            "To change it later: Settings → Swipe pace. The default is 2–30 s at random."
                        ),
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 一张可选卡片：左侧圆点 + 标题/说明，内容在选中时才亮起来 */
@Composable
private fun OptionCard(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                if (selected) BrandBlue.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) BrandBlue else Color.Transparent,
                shape = shape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(18.dp)
                    .border(1.5.dp, if (selected) BrandBlue else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(Modifier.size(8.dp).background(BrandBlue, CircleShape))
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) BrandBlue else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            desc,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp)
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.padding(start = 28.dp)) { content() }
    }
}

/** 一个秒数输入框：数字键盘、右对齐、窄一些，旁边配单位 */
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
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.width(104.dp)
    )
}
