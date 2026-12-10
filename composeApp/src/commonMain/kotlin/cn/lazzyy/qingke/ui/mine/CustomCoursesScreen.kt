package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.WeekdayFull
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.parseWeekSet
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import kotlinx.datetime.Clock
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CustomGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

/** 构造一条标准自定义课程记录；合法性由调用方先按 [parseWeekSet] 校验。 */
internal fun createCustomLessonSlot(
    id: String,
    courseName: String,
    room: String,
    teacher: String,
    weekday: Int,
    periodLabel: String,
    weeks: String,
): LessonSlot {
    val cleanDay = weekday.coerceIn(1, 7)
    val cleanPeriod = periodLabel.trim().ifBlank { "1-2" }
    val cleanWeeks = weeks.trim().ifBlank { "1-16" }
    return LessonSlot(
        courseId = id,
        courseName = courseName.trim(),
        credit = "",
        teacher = teacher.trim(),
        room = room.trim(),
        weekday = cleanDay,
        weekdayName = WeekdayFull[cleanDay - 1],
        period = cleanPeriod,
        periodLabel = cleanPeriod,
        weeks = cleanWeeks,
        category = "自定义课程",
    )
}

@Composable
fun CustomCoursesScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    initialEditCourseId: String? = null,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onSaved: (String) -> Unit,
) {
    val school = snapshot.resolved()
    val blocks = school.periodBlocks
    val defaultPeriod = blocks.firstOrNull()?.label ?: "1-2"
    val customSlots = snapshot.settings.customSlots

    var editingId by remember { mutableStateOf<String?>(null) }
    val nameState = remember { TextFieldState("") }
    val roomState = remember { TextFieldState("") }
    val teacherState = remember { TextFieldState("") }
    val weeksState = remember { TextFieldState("1-16") }
    var weekday by remember { mutableIntStateOf(1) }
    var period by remember { mutableStateOf(defaultPeriod) }
    var deletingSlot by remember { mutableStateOf<LessonSlot?>(null) }

    fun resetForm() {
        editingId = null
        nameState.setTextAndPlaceCursorAtEnd("")
        roomState.setTextAndPlaceCursorAtEnd("")
        teacherState.setTextAndPlaceCursorAtEnd("")
        weeksState.setTextAndPlaceCursorAtEnd("1-16")
        weekday = 1
        period = defaultPeriod
    }

    fun startEdit(slot: LessonSlot) {
        editingId = slot.courseId
        nameState.setTextAndPlaceCursorAtEnd(slot.courseName)
        roomState.setTextAndPlaceCursorAtEnd(slot.room)
        teacherState.setTextAndPlaceCursorAtEnd(slot.teacher)
        weeksState.setTextAndPlaceCursorAtEnd(slot.weeks)
        weekday = slot.weekday.coerceIn(1, 7)
        period = slot.period.ifBlank { defaultPeriod }
    }

    LaunchedEffect(initialEditCourseId) {
        val targetId = initialEditCourseId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        customSlots.firstOrNull { it.courseId == targetId }?.let(::startEdit)
    }

    val name = nameState.text.toString().trim()
    val weeksText = weeksState.text.toString().trim()
    val parsedWeeks = remember(weeksText) { parseWeekSet(weeksText) }
    val canSubmit = name.isNotBlank() && parsedWeeks.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.s))
        SmallTitle(text = if (editingId == null) "添加课程" else "编辑课程")
        QingkeCard(
            modifier = CustomGroupModifier.animateContentSize(QingkeMotion.sizeSpring()),
            insideMargin = Inset.card,
        ) {
            GlassTextField(
                state = nameState,
                label = "课程名称",
                inputTransformation = InputTransformation.maxLengthTrim(32),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.s))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                GlassTextField(
                    state = roomState,
                    label = "教室",
                    inputTransformation = InputTransformation.maxLengthTrim(24),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.weight(1f),
                )
                GlassTextField(
                    state = teacherState,
                    label = "教师",
                    inputTransformation = InputTransformation.maxLengthTrim(16),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(Space.m))
            Text("星期", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
            Spacer(Modifier.height(Space.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                WeekdayNames.forEachIndexed { index, label ->
                    val day = index + 1
                    val selected = day == weekday
                    SelectChip(
                        label = label,
                        selected = selected,
                        modifier = Modifier.weight(1f),
                        onClick = { weekday = day },
                    )
                }
            }
            Spacer(Modifier.height(Space.m))
            Text("节次", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
            Spacer(Modifier.height(Space.xs))
            val periodOptions = remember(blocks) {
                blocks.map { it.label }.ifEmpty { listOf("1-2", "3-4", "5-6", "7-8", "9-10", "11-12", "13-14", "15-16") }
            }
            periodOptions.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    row.forEach { label ->
                        SelectChip(
                            label = periodText(label),
                            selected = period == label,
                            modifier = Modifier.weight(1f),
                            onClick = { period = label },
                        )
                    }
                    repeat((4 - row.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(Space.m))
            GlassTextField(
                state = weeksState,
                label = "周次（如 1-16、1-15单）",
                inputTransformation = InputTransformation.maxLengthTrim(32),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                if (parsedWeeks.isEmpty()) "周次格式无效，如 1-16 或 1-15单" else "共 ${parsedWeeks.size} 周（第 ${parsedWeeks.min()}–${parsedWeeks.max()} 周）",
                style = MiuixTheme.textStyles.footnote1,
                color = if (parsedWeeks.isEmpty()) Tone.danger() else Tone.muted(),
            )
            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (editingId != null) {
                    TextButton(
                        text = "取消编辑",
                        onClick = { resetForm() },
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = {
                        if (!canSubmit) return@Button
                        val targetId = editingId ?: "custom:${Clock.System.now().toEpochMilliseconds()}"
                        val slot = createCustomLessonSlot(
                            id = targetId,
                            courseName = name,
                            room = roomState.text.toString(),
                            teacher = teacherState.text.toString(),
                            weekday = weekday,
                            periodLabel = period,
                            weeks = weeksText,
                        )
                        val wasEdit = editingId != null
                        onUpdate { s ->
                            val updated = s.customSlots.filterNot { it.courseId == targetId } + slot
                            s.copy(customSlots = updated)
                        }
                        resetForm()
                        onSaved(if (wasEdit) "已更新自定义课程" else "已添加自定义课程")
                    },
                    enabled = canSubmit,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(if (editingId == null) "添加到课表" else "保存修改")
                }
            }
        }

        if (customSlots.isNotEmpty()) {
            SmallTitle(text = "已添加 · ${customSlots.size} 节")
            QingkeCard(
                modifier = CustomGroupModifier.animateContentSize(QingkeMotion.sizeSpring()),
                insideMargin = PaddingValues(vertical = Space.xs),
            ) {
                customSlots.forEachIndexed { index, slot ->
                    if (index > 0) HairlineDivider(startIndent = Inset.page)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { startEdit(slot) }
                            .padding(horizontal = Inset.page, vertical = Space.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    slot.courseName,
                                    style = MiuixTheme.textStyles.main,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (editingId == slot.courseId) {
                                    Spacer(Modifier.padding(start = Space.xs))
                                    StatusTag("编辑中")
                                }
                            }
                            Spacer(Modifier.height(Space.xs / 2))
                            val meta = listOf(
                                "周${WeekdayNames.getOrElse(slot.weekday - 1) { "?" }} ${periodText(slot.period, slot.periodLabel)}",
                                "${slot.weeks}周",
                                slot.room,
                                slot.teacher,
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                            Text(
                                meta,
                                style = MiuixTheme.textStyles.footnote1,
                                color = Tone.muted(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            "删除",
                            modifier = Modifier
                                .padding(start = Space.s)
                                .clip(Radius.small)
                                .clickable { deletingSlot = slot }
                                .padding(horizontal = Space.s, vertical = Space.xs),
                            style = MiuixTheme.textStyles.body2,
                            color = Tone.danger(),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }

    deletingSlot?.let { target ->
        ConfirmDialog(
            title = "删除「${target.courseName}」？",
            message = "仅删除这条自定义课程，不影响教务课表。",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                if (editingId == target.courseId) resetForm()
                onUpdate { s -> s.copy(customSlots = s.customSlots.filterNot { it.courseId == target.courseId }) }
                onSaved("已删除自定义课程")
            },
            onDismiss = { deletingSlot = null },
        )
    }
}

@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val bg by animateColorAsState(
        targetValue = if (selected) primary.copy(alpha = 0.14f) else Tone.muted().copy(alpha = 0.08f),
        animationSpec = QingkeMotion.colorSpring(),
        label = "chip-bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) primary else MiuixTheme.colorScheme.onBackground,
        animationSpec = QingkeMotion.colorSpring(),
        label = "chip-text",
    )
    Text(
        label,
        modifier = modifier
            .clip(Radius.small)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = Space.s),
        textAlign = TextAlign.Center,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = textColor,
        maxLines = 1,
    )
}
