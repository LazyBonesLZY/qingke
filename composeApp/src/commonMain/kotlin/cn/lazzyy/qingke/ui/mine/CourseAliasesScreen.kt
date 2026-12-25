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
import cn.lazzyy.qingke.data.compactCourseName
import cn.lazzyy.qingke.data.courseKey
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
fun CourseAliasesScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    onSaveAlias: (courseId: String, courseName: String, alias: String) -> Unit,
) {
    val courses = remember(snapshot.slots, snapshot.settings.customSlots) {
        snapshot.allSlots().distinctBy { it.courseKey() }
    }
    val aliases = snapshot.settings.courseAliases
    var editingId by remember { mutableStateOf<String?>(null) }
    // 刚保存 / 恢复过的那一行，右侧给一个成功回执，不然编辑区一收起像什么都没发生。
    var receiptKey by remember { mutableStateOf<String?>(null) }
    var receiptText by remember { mutableStateOf("") }
    val layoutDirection = LocalLayoutDirection.current
    val outerPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        top = contentPadding.calculateTopPadding(),
        end = contentPadding.calculateEndPadding(layoutDirection),
    )
    val listBottomPadding = contentPadding.calculateBottomPadding() + Space.l
    Column(Modifier.fillMaxSize().padding(outerPadding)) {
        if (courses.isEmpty()) {
            Spacer(Modifier.height(Space.l))
            EmptyState(
                title = "暂无课程",
                detail = "同步或添加课程后可设置简称",
            )
            return
        }
        QingkeSectionTitle(text = "课程 · ${courses.size} 门")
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
                    itemsIndexed(courses, key = { _, it -> it.courseKey() }) { index, course ->
                        val key = course.courseKey()
                        val shown = compactCourseName(course.courseName, aliases, course.courseId)
                        val custom = !aliases[key].isNullOrBlank() || !aliases[course.courseName].isNullOrBlank()
                        Column(Modifier.fillMaxWidth()) {
                            if (index > 0 && uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeArrowPreference(
                                title = course.courseName,
                                summary = "显示：$shown",
                                endActions = {
                                    when {
                                        receiptKey == key -> StatusTag(receiptText, color = Tone.success())
                                        custom -> StatusTag("已自定义")
                                    }
                                },
                                onClick = { editingId = if (editingId == key) null else key },
                            )
                            ExpandPanel(visible = editingId == key) {
                                Column(Modifier.fillMaxWidth()) {
                                    if (palette.segmentedItemGap > 0.dp) {
                                        Spacer(Modifier.height(palette.segmentedItemGap))
                                    }
                                    QingkeSettingsBlock {
                                        AliasEditor(
                                            courseId = key,
                                            courseName = course.courseName,
                                            aliases = aliases,
                                            onSave = { id, name, alias ->
                                                onSaveAlias(id, name, alias)
                                                receiptKey = key
                                                receiptText = if (alias.isBlank()) "已恢复默认" else "已保存"
                                                editingId = null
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
private fun AliasEditor(
    courseId: String,
    courseName: String,
    aliases: Map<String, String>,
    onSave: (courseId: String, courseName: String, alias: String) -> Unit,
) {
    val key = courseId.ifBlank { courseName }
    val fallback = compactCourseName(courseName)
    val saved = aliases[key] ?: aliases[courseName]
    val draftState = remember(key, saved) { TextFieldState(saved ?: fallback) }
    val trimmed = draftState.text.toString().trim()
    Column(Modifier.fillMaxWidth().padding(horizontal = Inset.page).padding(top = Space.xs, bottom = Space.l)) {
        QingkeTextField(
            state = draftState,
            label = "课表简称",
            inputTransformation = InputTransformation.maxLengthTrim(4),
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.xs))
        // 校验错误紧贴输入框，用危险色；没问题时给规则提示。
        if (trimmed.isBlank()) {
            Text("缩写不能为空；想用默认就点「恢复默认」", style = MiuixTheme.textStyles.footnote1, color = Tone.danger())
        } else {
            Text("默认是 $fallback · ${trimmed.length}/4 字", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
        }
        Spacer(Modifier.height(Space.m))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            QingkeButton(
                onClick = { onSave(courseId, courseName, "") },
                // 没自定义过时「恢复默认」什么也不会改，置灰。
                enabled = !saved.isNullOrBlank(),
                modifier = Modifier.weight(1f),
                minHeight = 44.dp,
            ) { Text("恢复默认", color = top.yukonga.miuix.kmp.theme.LocalContentColor.current) }
            QingkeButton(
                onClick = { onSave(courseId, courseName, trimmed) },
                // 和当前生效的一样就没必要再存一遍。
                enabled = trimmed.isNotBlank() && trimmed != (saved ?: fallback),
                primary = true,
                modifier = Modifier.weight(1f),
                minHeight = 44.dp,
            ) { Text("保存", color = top.yukonga.miuix.kmp.theme.LocalContentColor.current) }
        }
    }
}
