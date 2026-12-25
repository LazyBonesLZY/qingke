package cn.lazzyy.qingke.ui.mine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.compactRoomName
import cn.lazzyy.qingke.data.uniqueRooms
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.adaptive.LocalInQingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsBlock
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RoomAliasesScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    onSaveAlias: (room: String, alias: String) -> Unit,
) {
    val rooms = remember(snapshot.slots, snapshot.settings.customSlots) { uniqueRooms(snapshot.allSlots()) }
    val aliases = snapshot.settings.roomAliases
    var editing by remember { mutableStateOf<String?>(null) }
    // 刚保存 / 恢复过的那一行，右侧给一个成功回执，不然编辑区一收起像什么都没发生。
    var receiptRoom by remember { mutableStateOf<String?>(null) }
    var receiptText by remember { mutableStateOf("") }
    val layoutDirection = LocalLayoutDirection.current
    val outerPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        top = contentPadding.calculateTopPadding(),
        end = contentPadding.calculateEndPadding(layoutDirection),
    )
    val listBottomPadding = contentPadding.calculateBottomPadding() + Space.l
    Column(Modifier.fillMaxSize().padding(outerPadding)) {
        if (rooms.isEmpty()) {
            Spacer(Modifier.height(Space.l))
            EmptyState(
                title = "暂无教室",
                detail = "同步或添加课程后可设置教室缩写",
            )
            return
        }
        QingkeSectionTitle(text = "教室 · ${rooms.size} 间")
        val uiMode = QingkeAdaptiveTheme.mode
        val palette = QingkeAdaptiveTheme.palette
        CompositionLocalProvider(LocalInQingkeSettingsCard provides true) {
            val listContent: @Composable () -> Unit = {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = listBottomPadding),
                    verticalArrangement = if (uiMode == QingkeUiMode.Fluent || uiMode == QingkeUiMode.Material) {
                        Arrangement.spacedBy(palette.segmentedItemGap)
                    } else {
                        Arrangement.Top
                    },
                ) {
                    itemsIndexed(rooms, key = { _, it -> it }) { index, room ->
                        val shown = compactRoomName(room, aliases)
                        val custom = !aliases[room].isNullOrBlank()
                        Column(Modifier.fillMaxWidth()) {
                            if (index > 0 && uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeArrowPreference(
                                title = room,
                                summary = if (shown == room && !custom) "原样显示" else "显示：$shown",
                                endActions = {
                                    when {
                                        receiptRoom == room -> StatusTag(receiptText, color = Tone.success())
                                        custom -> StatusTag("已自定义")
                                    }
                                },
                                onClick = { editing = if (editing == room) null else room },
                            )
                            ExpandPanel(visible = editing == room) {
                                Column(Modifier.fillMaxWidth()) {
                                    if (palette.segmentedItemGap > 0.dp) {
                                        Spacer(Modifier.height(palette.segmentedItemGap))
                                    }
                                    QingkeSettingsBlock {
                                        RoomAliasEditor(
                                            room = room,
                                            aliases = aliases,
                                            onSave = { value ->
                                                onSaveAlias(room, value)
                                                receiptRoom = room
                                                receiptText = if (value.isBlank()) "已恢复默认" else "已保存"
                                                editing = null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            when (uiMode) {
                QingkeUiMode.Fluent -> Column(Modifier.fillMaxWidth().padding(horizontal = Inset.page)) { listContent() }
                QingkeUiMode.Material -> Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Inset.page)
                        .clip(RoundedCornerShape(palette.cardRadius)),
                ) { listContent() }
                else -> QingkeCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                    cornerRadius = palette.cardRadius,
                    insideMargin = PaddingValues(0.dp),
                ) { listContent() }
            }
        }
    }
}

@Composable
private fun RoomAliasEditor(
    room: String,
    aliases: Map<String, String>,
    onSave: (String) -> Unit,
) {
    val fallback = compactRoomName(room)
    val saved = aliases[room]?.trim().orEmpty()
    val draftState = remember(room, saved) { TextFieldState(saved.ifBlank { fallback }) }
    val trimmed = draftState.text.toString().trim()
    Column(Modifier.fillMaxWidth().padding(horizontal = Inset.page).padding(top = Space.xs, bottom = Space.l)) {
        QingkeTextField(
            state = draftState,
            label = "教室简称",
            inputTransformation = InputTransformation.maxLengthTrim(8),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.xs))
        // 校验错误紧贴输入框，用危险色；没问题时给规则提示。
        if (trimmed.isBlank()) {
            Text("缩写不能为空；想用默认就点「恢复默认」", style = MiuixTheme.textStyles.footnote1, color = Tone.danger())
        } else {
            Text("默认是 $fallback · ${trimmed.length}/8 字", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
        }
        Spacer(Modifier.height(Space.m))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            QingkeButton(
                onClick = { onSave("") },
                // 没自定义过时「恢复默认」什么也不会改，置灰。
                enabled = saved.isNotBlank(),
                modifier = Modifier.weight(1f),
                minHeight = 44.dp,
            ) { Text("恢复默认", color = top.yukonga.miuix.kmp.theme.LocalContentColor.current) }
            QingkeButton(
                onClick = { onSave(trimmed) },
                // 和当前生效的一样就没必要再存一遍。
                enabled = trimmed.isNotBlank() && trimmed != saved.ifBlank { fallback },
                primary = true,
                modifier = Modifier.weight(1f),
                minHeight = 44.dp,
            ) { Text("保存", color = top.yukonga.miuix.kmp.theme.LocalContentColor.current) }
        }
    }
}
