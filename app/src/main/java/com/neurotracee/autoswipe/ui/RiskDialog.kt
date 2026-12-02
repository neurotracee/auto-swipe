package com.neurotracee.autoswipe.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 风险告知：只在第一次装完打开时出现一次，之后无论升级、重启都不再弹。
 *
 * 文案原则：四条、每条一句话，读完不超过二十秒。写得再全没人看，反而把「我知道了」
 * 挤到屏幕外——按钮固定在最底部，正常手机上不滚动就能点到。
 */
@Composable
fun RiskDialog(onAccept: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = SheetShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, cardStroke()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.88f).dp)
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                SheetHeader(
                    title = tr("用之前先看这一段", "Read this first"),
                    subtitle = tr("二十秒读完，能省掉后面的麻烦。", "Twenty seconds, and you avoid a lot of trouble later."),
                    eyebrow = tr("风险告知", "RISK NOTICE"),
                    accent = WarnAmber
                )

                Spacer(Modifier.height(14.dp))

                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    SoftCard {
                        RiskLine(
                            index = "1",
                            title = tr("只滑动，不碰账号", "It only swipes, never touches your account"),
                            body = tr(
                                "没有点赞、关注、评论、点广告，也不读屏。",
                                "No likes, follows, comments or ad taps, and it never reads the screen."
                            )
                        )
                        CardGap(12)
                        RiskLine(
                            index = "2",
                            title = tr("别拿它刷金币、刷时长返利", "Don't use it for reward or watch-time farming"),
                            body = tr(
                                "平台判定自动化后会限流、清零收益甚至封号，损失自负。",
                                "Platforms flag steady automation: throttling, voided rewards, even bans — at your own risk."
                            )
                        )
                        CardGap(12)
                        RiskLine(
                            index = "3",
                            title = tr("正常刷视频风险低，但不是零", "Normal scrolling is low risk, not zero"),
                            body = tr(
                                "用不用、在哪个应用用、用多久，自己判断。",
                                "Where and how long you use it is your call."
                            )
                        )
                        CardGap(12)
                        RiskLine(
                            index = "4",
                            title = tr("离线不等于隐身", "Offline is not invisible"),
                            body = tr(
                                "不上传任何内容，但改变不了平台看到的行为。",
                                "Nothing is uploaded, but it cannot change what a platform sees."
                            )
                        )
                    }

                    CardGap(8)

                    CardHint(
                        tr(
                            "只提示这一次，以后升级不再弹。",
                            "Shown once, never again — not on future updates."
                        )
                    )
                }

                Spacer(Modifier.height(14.dp))

                PillButton(
                    text = tr("我知道了，继续使用", "I understand — continue"),
                    onClick = onAccept
                )
            }
        }
    }
}

@Composable
private fun RiskLine(index: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .size(20.dp)
                .background(WarnAmber.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                index,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = WarnAmber
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                body,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
