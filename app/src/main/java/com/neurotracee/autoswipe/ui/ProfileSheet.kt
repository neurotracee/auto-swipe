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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neurotracee.autoswipe.Profile
import com.neurotracee.autoswipe.Profiles

/**
 * 场景管理：列出现有每一套，点「用这套」立刻切过去；也能新建、改名、复制、删除。
 *
 * 为什么单独开一个面板而不是塞进设置页：一套场景要看四五个参数，
 * 挤在设置页一行只会变成「滑动节奏 · 向上 · 我录的…」这种读不懂的摘要。
 */
@Composable
fun ProfileSheet(onClose: () -> Unit) {
    // items 是 SnapshotStateList，改动会自动重组；这里额外记一个计数触发空态文案切换
    val list = Profiles.items.toList()
    val activeId = Profiles.activeId
    var editingId by remember { mutableStateOf("") }
    var editText by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf("") }

    SheetDialog(onDismiss = onClose) {
        SheetHeader(
            eyebrow = tr("场景", "Profiles"),
            title = tr("场景配置", "Scenes"),
            subtitle = tr(
                "每个场景记住一整套：方向、节奏、速度、用哪条轨迹。换 App 之前点一下就行，不用再进设置改。",
                "Each scene remembers direction, pace, speed and which path to replay. Switch with one tap instead of editing settings every time."
            ),
            actionLabel = tr("完成", "Done"),
            onAction = onClose
        )

        CardGap(18)

        list.forEachIndexed { index, p ->
            if (index > 0) CardGap(10)
            ProfileCard(
                profile = p,
                active = p.id == activeId,
                editing = editingId == p.id,
                editText = editText,
                onEditText = { editText = it },
                onStartEdit = {
                    editingId = p.id
                    editText = p.name
                    creating = false
                },
                onCancelEdit = { editingId = "" },
                onCommitEdit = {
                    Profiles.rename(p.id, editText)
                    editingId = ""
                },
                onUse = { Profiles.apply(p.id) },
                onDuplicate = { Profiles.duplicate(p.id) },
                onDelete = { confirmDelete = p.id },
                canDelete = list.size > 1
            )
            if (confirmDelete == p.id) {
                CardGap(8)
                DeleteConfirm(
                    name = p.name,
                    onCancel = { confirmDelete = "" },
                    onConfirm = {
                        Profiles.delete(p.id)
                        confirmDelete = ""
                    }
                )
            }
        }

        CardGap(16)
        ThinLine()
        CardGap(14)

        if (creating) {
            SoftCard {
                CardEyebrow(tr("新场景", "New scene"))
                Spacer(Modifier.height(10.dp))
                NameBox(
                    value = newName,
                    placeholder = tr("给这套起个名字，比如「刷短视频」", "Name it, e.g. Short videos"),
                    onValue = { newName = it }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr("保存", "Save"), primary = true) {
                        Profiles.captureCurrent(newName.ifBlank { tr("场景", "Scene") })
                        creating = false
                        newName = ""
                    }
                    Chip(tr("取消", "Cancel")) {
                        creating = false
                        newName = ""
                    }
                }
                Spacer(Modifier.height(8.dp))
                CardHint(
                    tr(
                        "会照着「现在这一套参数」存一份，之后再改这边不影响它。",
                        "Saves a copy of the settings you have right now; later edits don't touch it."
                    )
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(
                    tr("把当前设置存成新场景", "Save current as a new scene"),
                    primary = true
                ) {
                    creating = true
                    editingId = ""
                    newName = ""
                }
            }
            CardGap(8)
            CardHint(
                if (list.size >= Profiles.MAX) {
                    tr(
                        "最多 ${Profiles.MAX} 套。想再加，先删掉一套不用的。",
                        "Up to ${Profiles.MAX} scenes — delete one you don't need to add another."
                    )
                } else {
                    tr(
                        "先从现有的一套调好参数（方向、节奏、轨迹），再回来存成新场景，最省事。",
                        "Tune direction, pace and path first, then come back and save it as a new scene — easiest route."
                    )
                }
            )
        }

        // 预设：一句话把参数调好的那几套，点一下就开始用，之后照样能改
        if (list.size < Profiles.MAX) {
            CardGap(14)
            CardEyebrow(tr("常用预设", "Presets"))
            CardGap(8)
            Profiles.presets.chunked(2).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) CardGap(8)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { preset ->
                        Chip("＋ " + preset.displayName()) {
                            Profiles.addPreset(preset)
                        }
                    }
                }
            }
            CardGap(8)
            CardHint(
                tr(
                    "加进来就是一套完整参数，想改力度再自己调。",
                    "Adds a full set of parameters — tune it afterwards if you like."
                )
            )
        }

        CardGap(10)
        Box(Modifier.fillMaxWidth()) {
            CardHint(
                tr(
                    "开着小球时，长按小球会把这几套绕成一圈，把球往哪边转就切到哪套，松手生效。",
                    "With the ball on, press and hold: the scenes fan out in a ring — aim at one, release to switch."
                )
            )
        }
    }
}

@Composable
private fun ProfileCard(
    profile: Profile,
    active: Boolean,
    editing: Boolean,
    editText: String,
    onEditText: (String) -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUse: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean
) {
    SoftCard(
        tint = if (active) BrandBlue.copy(alpha = 0.06f) else cardTint(),
        stroke = if (active) BrandBlue.copy(alpha = 0.45f) else cardStroke()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                profile.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (active) TagPill(tr("正在用", "In use"))
        }
        Spacer(Modifier.height(6.dp))

        if (editing) {
            NameBox(value = editText, placeholder = profile.name, onValue = onEditText)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(tr("保存", "Save"), primary = true) { onCommitEdit() }
                Chip(tr("取消", "Cancel")) { onCancelEdit() }
            }
        } else {
            Text(
                Profiles.sceneSummary(profile.scene),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(11.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!active) {
                    Chip(tr("用这套", "Use this"), primary = true) { onUse() }
                }
                Chip(tr("改名", "Rename")) { onStartEdit() }
                Chip(tr("复制", "Copy")) { onDuplicate() }
                if (canDelete) Chip(tr("删除", "Delete"), danger = true) { onDelete() }
            }
        }
    }
}

@Composable
private fun DeleteConfirm(name: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    SoftCard(
        tint = DangerRed.copy(alpha = 0.05f),
        stroke = DangerRed.copy(alpha = 0.35f)
    ) {
        Text(
            tr("删除「$name」？", "Delete “$name”?"),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        CardHint(
            tr(
                "只是从场景列表里删掉，正在用的设置不会变。",
                "It only leaves the list; your current settings stay as they are."
            )
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(tr("删除", "Delete"), primary = true, danger = true) { onConfirm() }
            Chip(tr("算了", "Keep")) { onCancel() }
        }
    }
}

/** 圆角输入框，用来起名 / 改名 */
@Composable
private fun NameBox(value: String, placeholder: String, onValue: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp))
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { onValue(it.replace("\n", "").take(12)) },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(BrandBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 小胶囊按钮：primary = 蓝底，danger = 红字 */
@Composable
private fun Chip(
    text: String,
    primary: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (danger) DangerRed else BrandBlue
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                when {
                    primary && danger -> DangerRed.copy(alpha = 0.12f)
                    primary -> BrandBlue.copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }
            )
            .border(
                1.dp,
                if (primary) accent.copy(alpha = 0.5f) else cardStroke(),
                RoundedCornerShape(999.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            fontSize = 12.5.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = if (danger) DangerRed
            else if (primary) BrandBlue
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}