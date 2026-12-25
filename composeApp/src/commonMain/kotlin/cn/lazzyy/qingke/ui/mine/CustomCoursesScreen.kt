package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.WeekdayFull
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.canonicalPeriodLabel
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.parseWeekSet
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CustomGroupModifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page)

/** 精确标识自定义课程列表中的某一条记录（索引 + 原记录快照），防止同 courseId 多条记录误删误改。 */
private data class CustomSlotTarget(
    val index: Int,
    val slot: LessonSlot,
)

private fun findCustomSlotIndex(slots: List<LessonSlot>, target: CustomSlotTarget): Int {
    if (target.index in slots.indices && slots[target.index] == target.slot) return target.index
    return slots.indexOfFirst { it == target.slot }
}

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
    val cleanPeriod = canonicalPeriodLabel(periodLabel).ifBlank { "1-2" }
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
        periodLabel = periodText(cleanPeriod),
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
    val school = rememberResolvedSchool(snapshot)
    val blocks = school.periodBlocks
    val defaultPeriod = blocks.firstOrNull { parsePeriodSpan(it.label)?.start != 0 }?.label
        ?: blocks.firstOrNull()?.label
        ?: "1-2"
    val defaultSpan = parsePeriodSpan(defaultPeriod)
    val customSlots = snapshot.settings.customSlots

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var editingTarget by remember { mutableStateOf<CustomSlotTarget?>(null) }
    val nameState = remember { TextFieldState("") }
    val roomState = remember { TextFieldState("") }
    val teacherState = remember { TextFieldState("") }
    val weeksState = remember { TextFieldState("1-16") }
    val startPeriodState = remember { TextFieldState((defaultSpan?.start ?: 1).toString()) }
    val endPeriodState = remember { TextFieldState((defaultSpan?.end ?: 2).toString()) }
    var weekday by remember { mutableIntStateOf(1) }
    var period by remember { mutableStateOf(defaultPeriod) }
    var deletingTarget by remember { mutableStateOf<CustomSlotTarget?>(null) }

    fun selectPeriod(rawLabel: String) {
        val canonical = canonicalPeriodLabel(rawLabel).ifBlank { defaultPeriod }
        period = canonical
        val span = parsePeriodSpan(canonical)
        if (span != null) {
            startPeriodState.setTextAndPlaceCursorAtEnd(span.start.toString())
            endPeriodState.setTextAndPlaceCursorAtEnd(span.end.toString())
        } else {
            startPeriodState.setTextAndPlaceCursorAtEnd("")
            endPeriodState.setTextAndPlaceCursorAtEnd("")
        }
    }

    fun resetForm() {
        editingTarget = null
        nameState.setTextAndPlaceCursorAtEnd("")
        roomState.setTextAndPlaceCursorAtEnd("")
        teacherState.setTextAndPlaceCursorAtEnd("")
        weeksState.setTextAndPlaceCursorAtEnd("1-16")
        weekday = 1
        selectPeriod(defaultPeriod)
    }

    fun startEdit(index: Int, slot: LessonSlot, scrollToTop: Boolean = true) {
        editingTarget = CustomSlotTarget(index = index, slot = slot)
        nameState.setTextAndPlaceCursorAtEnd(slot.courseName)
        roomState.setTextAndPlaceCursorAtEnd(slot.room)
        teacherState.setTextAndPlaceCursorAtEnd(slot.teacher)
        weeksState.setTextAndPlaceCursorAtEnd(slot.weeks)
        weekday = slot.weekday.coerceIn(1, 7)
        selectPeriod(slot.period.ifBlank { defaultPeriod })
        if (scrollToTop) {
            coroutineScope.launch { scrollState.animateScrollTo(0) }
        }
    }

    QingkeBackHandler(enabled = editingTarget != null) {
        resetForm()
    }

    LaunchedEffect(customSlots) {
        val current = editingTarget ?: return@LaunchedEffect
        val idx = findCustomSlotIndex(customSlots, current)
        if (idx < 0) {
            resetForm()
        } else if (idx != current.index) {
            editingTarget = current.copy(index = idx)
        }
    }

    LaunchedEffect(initialEditCourseId) {
        val targetId = initialEditCourseId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val idx = customSlots.indexOfFirst { it.courseId == targetId }
        if (idx >= 0) startEdit(idx, customSlots[idx], scrollToTop = false)
    }

    val startInput = startPeriodState.text.toString().trim()
    val endInput = endPeriodState.text.toString().trim()
    val hasNumericInput = startInput.isNotEmpty() || endInput.isNotEmpty()
    val customStart = startInput.toIntOrNull()?.takeIf { it in 0..99 }
    val customEnd = (if (endInput.isBlank()) customStart else endInput.toIntOrNull())?.takeIf { it in 0..99 }
    val namedPeriodSelected = !hasNumericInput && parsePeriodSpan(period) == null && period.isNotBlank()
    val periodValid = namedPeriodSelected || (customStart != null && customEnd != null && customEnd >= customStart)
    val effectivePeriod = when {
        namedPeriodSelected -> period.trim()
        customStart != null && customEnd != null && customEnd >= customStart ->
            if (customStart == customEnd) "$customStart" else "$customStart-$customEnd"
        else -> ""
    }

    val name = nameState.text.toString().trim()
    val weeksText = weeksState.text.toString().trim()
    val parsedWeeks = remember(weeksText) { parseWeekSet(weeksText) }
    val canSubmit = name.isNotBlank() && parsedWeeks.isNotEmpty() && periodValid && effectivePeriod.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.s))
        QingkeSectionTitle(text = if (editingTarget == null) "添加课程" else "编辑课程")
        QingkeCard(
            modifier = CustomGroupModifier,
            insideMargin = Inset.card,
        ) {
            QingkeTextField(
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
                QingkeTextField(
                    state = roomState,
                    label = "教室",
                    inputTransformation = InputTransformation.maxLengthTrim(24),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.weight(1f),
                )
                QingkeTextField(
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
            Text("节次（支持第 0 节早读及任意起止节次）", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
            Spacer(Modifier.height(Space.xs))
            val periodOptions = remember(blocks) {
                val base = blocks.map { canonicalPeriodLabel(it.label) }
                    .ifEmpty { listOf("1-2", "3-4", "5-6", "7-8", "9-10", "11-12", "13-14", "15-16") }
                (listOf("0") + base).distinct()
            }
            periodOptions.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    row.forEach { label ->
                        SelectChip(
                            label = periodText(label),
                            selected = effectivePeriod == label,
                            modifier = Modifier.weight(1f),
                            onClick = { selectPeriod(label) },
                        )
                    }
                    repeat((4 - row.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(Space.s))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QingkeTextField(
                    state = startPeriodState,
                    label = "开始节",
                    inputTransformation = InputTransformation.maxLengthTrim(2),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Text("—", style = MiuixTheme.textStyles.body2, color = Tone.muted())
                QingkeTextField(
                    state = endPeriodState,
                    label = "结束节",
                    inputTransformation = InputTransformation.maxLengthTrim(2),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            // 用户手动键入起止数字后，清除非数字命名块锁定，实时以输入框为准（跳过首次进页编辑命名块时的旧状态）。
            var lastSyncedInputs by remember { mutableStateOf(startInput to endInput) }
            LaunchedEffect(startInput, endInput) {
                val pair = startInput to endInput
                if (pair == lastSyncedInputs) return@LaunchedEffect
                lastSyncedInputs = pair
                if (startInput.isEmpty() && endInput.isEmpty()) return@LaunchedEffect
                val s = startInput.toIntOrNull()
                val e = (if (endInput.isBlank()) s else endInput.toIntOrNull())
                if (s != null && e != null && s in 0..99 && e in s..99) {
                    val typed = if (s == e) "$s" else "$s-$e"
                    if (period != typed) period = typed
                } else if (parsePeriodSpan(period) == null) {
                    period = ""
                }
            }
            Spacer(Modifier.height(Space.xs))
            val presetMax = remember(blocks) {
                blocks.mapNotNull { parsePeriodSpan(it.label)?.end }.maxOrNull() ?: 16
            }
            val periodHint = when {
                !periodValid -> "请输入合法节次（0=早读，结束 ≥ 开始，如 0、1-2、17-18）"
                effectivePeriod == "0" -> "当前：早读（第 0 节），可在「节次时间」中自定义早读作息"
                customEnd != null && customEnd > presetMax ->
                    "当前：${periodText(effectivePeriod)}（超出当前第 $presetMax 节，课表将自动扩展行）"
                else -> "当前：${periodText(effectivePeriod)} · 填 0 表示早读，可自由输入任意节次"
            }
            Text(
                periodHint,
                style = MiuixTheme.textStyles.footnote1,
                color = if (periodValid) Tone.muted() else Tone.danger(),
            )
            Spacer(Modifier.height(Space.m))
            QingkeTextField(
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
                if (editingTarget != null) {
                    QingkeTextButton(
                        text = "取消编辑",
                        onClick = { resetForm() },
                        modifier = Modifier.weight(1f),
                        minHeight = 44.dp,
                    )
                }
                QingkeButton(
                    onClick = {
                        if (!canSubmit) return@QingkeButton
                        val currentEdit = editingTarget
                        val targetId = currentEdit?.slot?.courseId?.ifBlank { null }
                            ?: "custom:${Clock.System.now().toEpochMilliseconds()}"
                        val slot = createCustomLessonSlot(
                            id = targetId,
                            courseName = name,
                            room = roomState.text.toString(),
                            teacher = teacherState.text.toString(),
                            weekday = weekday,
                            periodLabel = effectivePeriod,
                            weeks = weeksText,
                        )
                        val wasEdit = currentEdit != null
                        onUpdate { s ->
                            val updated = s.customSlots.toMutableList()
                            if (currentEdit != null) {
                                val idx = findCustomSlotIndex(updated, currentEdit)
                                if (idx >= 0) updated[idx] = slot else updated.add(slot)
                            } else {
                                updated.add(slot)
                            }
                            s.copy(customSlots = updated)
                        }
                        resetForm()
                        onSaved(if (wasEdit) "已更新自定义课程" else "已添加自定义课程")
                    },
                    enabled = canSubmit,
                    primary = true,
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                ) {
                    Text(if (editingTarget == null) "添加到课表" else "保存修改", color = LocalContentColor.current)
                }
            }
        }

        if (customSlots.isNotEmpty()) {
            QingkeSectionTitle(text = "已添加 · ${customSlots.size} 节")
            val uiMode = QingkeAdaptiveTheme.mode
            val palette = QingkeAdaptiveTheme.palette
            val deleteShape = if (uiMode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
            val rowItem: @Composable (Int, LessonSlot) -> Unit = { index, slot ->
                val isEditing = editingTarget?.let { it.index == index && it.slot == slot } == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { startEdit(index, slot) }
                        .padding(horizontal = Inset.page, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                slot.courseName,
                                modifier = Modifier.weight(1f, fill = false),
                                style = MiuixTheme.textStyles.main,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isEditing) {
                                Spacer(Modifier.width(Space.xs))
                                StatusTag("编辑中")
                            }
                        }
                        Spacer(Modifier.height(Space.xs / 2))
                        val weeksLabel = slot.weeks.trim().let { w ->
                            when {
                                w.isBlank() -> ""
                                w.endsWith("周") -> w
                                else -> "${w}周"
                            }
                        }
                        val meta = listOf(
                            "周${WeekdayNames.getOrElse(slot.weekday - 1) { "?" }} ${periodText(slot.period, slot.periodLabel)}",
                            weeksLabel,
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
                            .clip(deleteShape)
                            .clickable { deletingTarget = CustomSlotTarget(index = index, slot = slot) }
                            .padding(horizontal = Space.s, vertical = Space.xs),
                        style = MiuixTheme.textStyles.body2,
                        color = Tone.danger(),
                    )
                }
            }
            when (uiMode) {
                QingkeUiMode.Fluent -> Column(
                    modifier = CustomGroupModifier,
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                ) {
                    customSlots.forEachIndexed { index, slot ->
                        QingkeCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = palette.innerRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) { rowItem(index, slot) }
                    }
                }
                QingkeUiMode.Material -> Column(
                    modifier = CustomGroupModifier.clip(RoundedCornerShape(palette.cardRadius)),
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                ) {
                    customSlots.forEachIndexed { index, slot ->
                        QingkeCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 6.dp,
                            insideMargin = PaddingValues(0.dp),
                        ) { rowItem(index, slot) }
                    }
                }
                QingkeUiMode.Glasmio -> QingkeCard(
                    modifier = CustomGroupModifier,
                    cornerRadius = palette.cardRadius,
                    insideMargin = PaddingValues(vertical = 2.dp),
                ) {
                    customSlots.forEachIndexed { index, slot ->
                        if (index > 0) HairlineDivider(startIndent = Inset.page, color = palette.separator)
                        rowItem(index, slot)
                    }
                }
                QingkeUiMode.Miuix -> QingkeCard(
                    modifier = CustomGroupModifier,
                    insideMargin = PaddingValues(vertical = Space.xs),
                ) {
                    customSlots.forEachIndexed { index, slot ->
                        if (index > 0) HairlineDivider(startIndent = Inset.page)
                        rowItem(index, slot)
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
    }

    deletingTarget?.let { target ->
        ConfirmDialog(
            title = "删除「${target.slot.courseName}」？",
            message = "仅删除这条自定义课程，不影响教务课表。",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                val currentEdit = editingTarget
                when {
                    currentEdit != null && currentEdit.index == target.index && currentEdit.slot == target.slot -> resetForm()
                    currentEdit != null && currentEdit.index > target.index ->
                        editingTarget = currentEdit.copy(index = currentEdit.index - 1)
                }
                onUpdate { s ->
                    val updated = s.customSlots.toMutableList()
                    val idx = findCustomSlotIndex(updated, target)
                    if (idx >= 0) updated.removeAt(idx)
                    s.copy(customSlots = updated)
                }
                onSaved("已删除自定义课程")
            },
            onDismiss = { deletingTarget = null },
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
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val primary = MiuixTheme.colorScheme.primary
    val chipShape = if (uiMode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
    val bg by animateColorAsState(
        targetValue = when {
            selected && uiMode == QingkeUiMode.Material -> palette.selectionContainer
            selected -> primary.copy(alpha = 0.14f)
            uiMode == QingkeUiMode.Fluent -> palette.cardElevatedSurface
            else -> Tone.muted().copy(alpha = 0.08f)
        },
        animationSpec = QingkeMotion.colorSpring(),
        label = "chip-bg",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected && uiMode == QingkeUiMode.Material -> palette.onSelectionContainer
            selected -> primary
            else -> MiuixTheme.colorScheme.onBackground
        },
        animationSpec = QingkeMotion.colorSpring(),
        label = "chip-text",
    )
    val borderMod = if (uiMode == QingkeUiMode.Fluent) {
        Modifier.border(
            width = 1.dp,
            color = if (selected) palette.accent.copy(alpha = 0.45f) else palette.cardBorder,
            shape = chipShape,
        )
    } else Modifier
    Text(
        label,
        modifier = modifier
            .clip(chipShape)
            .background(bg)
            .then(borderMod)
            .clickable(onClick = onClick)
            .padding(vertical = Space.s),
        textAlign = TextAlign.Center,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = textColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}
