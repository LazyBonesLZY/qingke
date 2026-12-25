package cn.lazzyy.qingke.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.CloudScheduleAdjust
import cn.lazzyy.qingke.data.CourseDetail
import cn.lazzyy.qingke.data.GradeItem
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.clockRangeIn
import cn.lazzyy.qingke.data.courseColorFor
import cn.lazzyy.qingke.data.courseNoteFor
import cn.lazzyy.qingke.data.formatGpa
import cn.lazzyy.qingke.data.numericScore
import cn.lazzyy.qingke.data.periodSortKey
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolvedGpa
import cn.lazzyy.qingke.data.shiftNoteFor
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.FactGrid
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.lazyListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import kotlinx.datetime.LocalDate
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

@Composable
fun CourseDetailScreen(
    detail: CourseDetail?,
    contentPadding: PaddingValues,
    hasClock: Boolean = false,
    settings: AppSettings = AppSettings(),
    blocks: List<PeriodBlock> = emptyList(),
    today: LocalDate? = null,
    adjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    /** 这门课最好的那次成绩；从成绩页点进来时也要能看到分数。 */
    grade: GradeItem? = null,
    /** 找不到课程时空状态上的「返回」；不传就不给按钮。 */
    onBack: (() -> Unit)? = null,
    onSaveColor: ((courseKey: String, hex: String) -> Unit)? = null,
    onSaveNote: ((courseKey: String, note: String) -> Unit)? = null,
    onCopyText: ((label: String, text: String) -> Unit)? = null,
    onEditCustomCourse: (() -> Unit)? = null,
    onAdjustCourse: (() -> Unit)? = null,
) {
    if (detail == null) {
        Column(Modifier.fillMaxSize().padding(contentPadding)) {
            Spacer(Modifier.height(Space.l))
            EmptyState(
                title = "没有这门课",
                detail = "课表和成绩里都找不到这个课程号，重新同步后再试",
                actionText = "返回",
                onAction = onBack,
            )
        }
        return
    }
    val courseKey = detail.courseId.ifBlank { detail.courseName }
    // 课表里所有时段的老师 / 校区去重后拼起来，详情头和下面每行都要用。
    val teachers = detail.teacher.ifBlank {
        detail.slots.map { it.teacher }.filter { it.isNotBlank() }.distinct().joinToString("、")
    }
    val campuses = detail.campus.ifBlank {
        detail.slots.map { it.campus }.filter { it.isNotBlank() }.distinct().joinToString("、")
    }
    val distinctRooms = detail.slots.map { it.room.trim() }.filter { it.isNotBlank() }.distinct()
    // 按星期、节次排好：教务给的顺序常常是乱的。调课说明先算出来，头部要标「有调课」。
    val slots = remember(detail, hasClock, blocks, today, adjust, settings.schoolId, settings.currentWeek,
        settings.termStart, settings.scheduleShifts, settings.courseAdjustments, settings.autoPullScheduleAdjust) {
        detail.slots.sortedWith(compareBy<LessonSlot>({ it.weekday }, { periodSortKey(it.period) }))
            .map { slot -> slot.toLine(teachers, campuses, hasClock, blocks, today?.let { settings.shiftNoteFor(slot, it, adjust) }.orEmpty()) }
    }
    val shifts = remember(slots) { slots.filter { it.note.isNotBlank() }.distinctBy { it.title to it.note } }

    // 让未保存的草稿独立于列表项生命周期，滚出屏幕后仍可继续编辑。
    val savedNote = settings.courseNoteFor(detail.courseId, detail.courseName)
    val noteState = remember(courseKey, savedNote) { TextFieldState(savedNote) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "overview") {
            Spacer(Modifier.height(Space.m))
            CourseHeader(
                name = detail.courseName.ifBlank { detail.courseId.ifBlank { "未命名课程" } },
                courseId = detail.courseId,
                teachers = teachers,
                kind = detail.required.ifBlank { detail.category },
                hasShift = shifts.isNotEmpty(),
                grade = grade,
            )
            val isCustomCourse = detail.courseId.startsWith("custom:") ||
                detail.courseId.startsWith("ai-") ||
                settings.customSlots.any { it.courseId == detail.courseId }
            if (onCopyText != null || onAdjustCourse != null || (isCustomCourse && onEditCustomCourse != null)) {
                val actions = buildList<Pair<String, () -> Unit>> {
                    if (onAdjustCourse != null && detail.slots.isNotEmpty()) {
                        add("临时调课/停课" to onAdjustCourse)
                    }
                    if (isCustomCourse && onEditCustomCourse != null) {
                        add("编辑自定义课程" to onEditCustomCourse)
                    }
                    if (onCopyText != null) {
                        if (distinctRooms.isNotEmpty()) {
                            add("复制教室" to { onCopyText("教室", distinctRooms.joinToString(" / ")) })
                        }
                        if (teachers.isNotBlank()) {
                            add("复制教师" to { onCopyText("教师", teachers) })
                        }
                        if (detail.courseId.isNotBlank() && !isCustomCourse) {
                            add("复制课程号" to { onCopyText("课程号", detail.courseId) })
                        }
                    }
                }
                if (actions.isNotEmpty()) {
                    Spacer(Modifier.height(Space.m))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Inset.page),
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        actions.forEach { (label, action) ->
                            QuickActionChip(label = label, onClick = action)
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.l))
            // 课程名、课程号、教师、属性、成绩已在头部，这里只放需要查的事实，空值不占格子。
            FactGrid(
                fields = listOf(
                    "学分" to detail.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" }.orEmpty(),
                    "考核" to detail.assess,
                    "学时" to detail.hours,
                    "校区" to campuses,
                    "教学班" to detail.className,
                ),
                modifier = Modifier.padding(horizontal = Inset.page),
            )
        }
        if (slots.isEmpty()) {
            item(key = "empty") {
                QingkeSectionTitle(text = "上课安排")
                // 只从成绩里来的课：分数已在头部，这里只说明为什么没有时段。
                val fromGrades = grade != null || detail.highlight.startsWith("成绩") || detail.highlight.startsWith("绩点")
                EmptyState(
                    title = if (fromGrades) "不在本学期课表" else "没有上课安排",
                    detail = if (fromGrades) {
                        listOfNotNull(
                            grade?.term?.takeIf { it.isNotBlank() }?.let { "成绩来自 $it" },
                            "这门课只同步到了成绩，没有上课时段",
                        ).joinToString("，")
                    } else {
                        "课表里找不到这门课的时段，可以回课表页重新同步"
                    },
                )
            }
        } else {
            lazyListGroup("schedule", "上课安排 · ${slots.size} 个时段", slots) { line ->
                ListRow(
                    title = line.title,
                    summary = line.summary,
                    badge = if (line.note.isNotBlank()) "调课" else "",
                    tone = BadgeTone.Warn,
                )
            }
            lazyListGroup("shifts", "调课 · ${shifts.size} 处", shifts) { ListRow(title = it.title, summary = it.note) }
        }
        if (onSaveColor != null && courseKey.isNotBlank()) {
            item(key = "color") {
                val savedColor = settings.courseColorFor(detail.courseId, detail.courseName)
                QingkeSectionTitle(text = "课程配色")
                CourseColorPickerCard(
                    selectedHex = savedColor,
                    globalOverrideActive = settings.courseTintHex.isNotBlank(),
                    onPick = { hex ->
                        if (hex.isBlank()) {
                            clearKeysFor(courseKey, detail.courseName, settings.courseColors)
                                .forEach { key -> onSaveColor(key, "") }
                        } else {
                            onSaveColor(courseKey, hex)
                        }
                    },
                )
            }
        }
        if (onSaveNote != null && courseKey.isNotBlank()) {
            item(key = "note") {
                QingkeSectionTitle(text = "课程备注")
                CourseNoteCard(noteState, savedNote) { next ->
                    if (next.isBlank()) {
                        clearKeysFor(courseKey, detail.courseName, settings.courseNotes)
                            .forEach { key -> onSaveNote(key, "") }
                    } else {
                        onSaveNote(courseKey, next)
                    }
                }
            }
        }
        item(key = "end") { Spacer(Modifier.height(Space.xl)) }
    }
}

@Composable
private fun QuickActionChip(label: String, onClick: () -> Unit) {
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val chipShape = when (uiMode) {
        QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
        QingkeUiMode.Material -> RoundedCornerShape(8.dp)
        else -> Radius.pill
    }
    val bg = when {
        customBg -> if (dark) Color(0xFF0E1118).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.80f)
        uiMode == QingkeUiMode.Material -> palette.selectionContainer
        else -> MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
    }
    val ink = if (!customBg && uiMode == QingkeUiMode.Material) {
        palette.onSelectionContainer
    } else {
        MiuixTheme.colorScheme.primary
    }
    Text(
        label,
        modifier = Modifier
            .clip(chipShape)
            .background(bg)
            .then(
                when (uiMode) {
                    QingkeUiMode.Fluent -> Modifier.border(0.8.dp, palette.accent.copy(alpha = 0.30f), chipShape)
                    QingkeUiMode.Glasmio -> Modifier.border(0.6.dp, palette.cardBorder, chipShape)
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Space.m, vertical = 6.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontSize = Type.tiny,
        fontWeight = FontWeight.Medium,
        color = ink,
        maxLines = 1,
    )
}

private data class CourseSwatch(val hex: String, val label: String, val color: Color?)

private val CourseColorSwatches = listOf(
    CourseSwatch("", "自动", null),
    CourseSwatch("#DCE9FF", "晴空", Color(0xFF4DA6FF)),
    CourseSwatch("#FFD9D6", "樱粉", Color(0xFFF678A8)),
    CourseSwatch("#D8F3E4", "薄荷", Color(0xFF34C796)),
    CourseSwatch("#EADBFF", "薰衣", Color(0xFF9678FF)),
    CourseSwatch("#FFE6CC", "蜜桃", Color(0xFFFF8E63)),
    CourseSwatch("#D4F1F6", "冰青", Color(0xFF32C5DC)),
    CourseSwatch("#FFF1C7", "暖阳", Color(0xFFFFB447)),
    CourseSwatch("#DDE1FF", "星河", Color(0xFF6B84FF)),
    CourseSwatch("#FFDCEA", "丁香", Color(0xFFDC78E8)),
    CourseSwatch("#D8F0D4", "春绿", Color(0xFF5EC978)),
)

@Composable
private fun CourseColorPickerCard(
    selectedHex: String,
    globalOverrideActive: Boolean,
    onPick: (String) -> Unit,
) {
    val normalized = selectedHex.trim().removePrefix("#").uppercase()
    val primary = MiuixTheme.colorScheme.primary
    val palette = QingkeAdaptiveTheme.palette
    val outline = palette.separator
    val swatchTileShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            // 窄屏均匀换行，不将当前色或最后几个选项藏在横向滚动区。
            val minWidth = maxOf(48.dp, 36.dp * LocalDensity.current.fontScale)
            val capacity = (maxWidth / minWidth).toInt().coerceAtLeast(1)
            val rowCount = (CourseColorSwatches.size + capacity - 1) / capacity
            val columns = (CourseColorSwatches.size + rowCount - 1) / rowCount
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                CourseColorSwatches.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { item ->
                            val isSelected = normalized == item.hex.removePrefix("#").uppercase()
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected) 1.08f else 1f,
                                animationSpec = QingkeMotion.floatSpring(),
                                label = "swatch-scale",
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (isSelected) primary else outline,
                                animationSpec = QingkeMotion.colorSpring(),
                                label = "swatch-border",
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(swatchTileShape)
                                    .selectable(selected = isSelected, role = Role.RadioButton) { onPick(item.hex) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(CircleShape)
                                        .background(item.color ?: palette.insetSurface)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = borderColor,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (item.color == null) {
                                        Text(
                                            "自",
                                            fontSize = Type.tiny,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isSelected) primary else Tone.muted(),
                                        )
                                    } else if (isSelected) {
                                        Box(
                                            Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .border(1.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    item.label,
                                    fontSize = Type.tiny,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) primary else Tone.muted(),
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (globalOverrideActive) {
            Spacer(Modifier.height(Space.s))
            Text(
                "已开启全局统一底色，单课配色暂不生效",
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.warning(),
            )
        }
    }
}

@Composable
private fun CourseNoteCard(
    noteState: TextFieldState,
    savedNote: String,
    onSave: (String) -> Unit,
) {
    val draft = noteState.text.toString().trim()
    val dirty = draft != savedNote.trim()
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
    ) {
        QingkeTextField(
            state = noteState,
            label = "添加课程备注…",
            inputTransformation = InputTransformation.maxLengthTrim(240),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            if (savedNote.isNotBlank() || draft.isNotBlank()) {
                QingkeTextButton(
                    text = "清空",
                    onClick = {
                        noteState.setTextAndPlaceCursorAtEnd("")
                        if (savedNote.isNotBlank()) onSave("")
                    },
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                )
            }
            QingkeButton(
                onClick = { onSave(draft) },
                enabled = dirty,
                primary = true,
                modifier = Modifier.weight(1f),
                minHeight = 44.dp,
            ) {
                Text(if (dirty) "保存备注" else "已保存", color = LocalContentColor.current)
            }
        }
    }
}

/** 一个上课时段排好版后的文字；调课说明为空表示这周没变动。 */
private class SlotLine(val title: String, val summary: String, val note: String)

private fun LessonSlot.toLine(
    teachers: String,
    campuses: String,
    hasClock: Boolean,
    blocks: List<PeriodBlock>,
    note: String,
): SlotLine {
    val weekday = weekdayName.ifBlank { "周${WeekdayNames.getOrElse(this.weekday - 1) { "?" }}" }
    val clock = if (hasClock) clockRangeIn(period, blocks) else ""
    // 教室名里常已带楼栋（「教学楼A101」），带了就不再重复拼。
    val place = when {
        room.isBlank() -> building
        building.isBlank() || building in room -> room
        else -> "$building $room"
    }.ifBlank { "教室待定" }
    val line1 = listOf(clock, place).filter { it.isNotBlank() }.joinToString(" · ")
    val line2 = listOf(
        weeks.takeIf { it.isNotBlank() }?.let { if ("周" in it) it else "${it}周" }.orEmpty(),
        teacher.takeIf { it.isNotBlank() && it != teachers }.orEmpty(),
        campus.takeIf { it.isNotBlank() && it != campuses }.orEmpty(),
    ).filter { it.isNotBlank() }.joinToString(" · ")
    return SlotLine(
        title = "$weekday ${periodText(period, periodLabel)}",
        summary = listOf(line1, line2).filter { it.isNotBlank() }.joinToString("\n"),
        note = note,
    )
}

/**
 * 课程标题优先占整行，长课程名完整显示；成绩在下一行而不是挤压标题。
 * 颜色、字号仍沿用 Miuix 现有层级。
 */
@Composable
private fun CourseHeader(
    name: String,
    courseId: String,
    teachers: String,
    kind: String,
    hasShift: Boolean,
    grade: GradeItem?,
) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val textShadow = if (customBg) {
        Shadow(
            color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
            offset = Offset(0f, 1f),
            blurRadius = 6f,
        )
    } else null
    val muted = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.80f) else Tone.muted()
    val score = grade?.score?.takeIf { it.isNotBlank() }
    val gpa = grade?.resolvedGpa()?.let { "绩点 ${formatGpa(it)}" }
    Column(Modifier.fillMaxWidth().padding(horizontal = Inset.page)) {
        Text(
            name,
            style = MiuixTheme.textStyles.title2.copy(shadow = textShadow),
            color = MiuixTheme.colorScheme.onBackground,
        )
        if (courseId.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text("课程号 · $courseId", style = MiuixTheme.textStyles.body2.copy(shadow = textShadow), color = muted)
        }
        if (teachers.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text("教师 · $teachers", style = MiuixTheme.textStyles.body2.copy(shadow = textShadow), color = muted)
        }
        if (score != null || gpa != null) {
            Spacer(Modifier.height(Space.m))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    score ?: gpa.orEmpty(),
                    style = MiuixTheme.textStyles.title2.copy(shadow = textShadow, fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scoreColor(grade),
                )
                if (score != null && gpa != null) {
                    Spacer(Modifier.width(Space.m))
                    Text(gpa, style = MiuixTheme.textStyles.footnote1.copy(shadow = textShadow, fontFeatureSettings = "tnum"), color = muted)
                }
            }
        }
        if (kind.isNotBlank() || hasShift) {
            Spacer(Modifier.height(Space.s))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                if (kind.isNotBlank()) StatusTag(kind, color = muted)
                if (hasShift) StatusTag("有调课", color = Tone.warning())
            }
        }
    }
}

/** 清除课程备注/配色时同时清理新键（courseKey）与历史按 courseName 存的旧键。 */
private fun clearKeysFor(
    courseKey: String,
    courseName: String,
    stored: Map<String, String>,
): List<String> = buildList {
    if (courseKey.isNotBlank() && courseKey in stored) add(courseKey)
    if (courseName.isNotBlank() && courseName != courseKey && courseName in stored) add(courseName)
}.ifEmpty { listOfNotNull(courseKey.takeIf { it.isNotBlank() }) }

/** 分数着色和成绩页一致：90 以上 / 优秀标绿，不及格标红，其余正常色。 */
@Composable
private fun scoreColor(grade: GradeItem): Color {
    val score = grade.numericScore() ?: return MiuixTheme.colorScheme.onBackground
    return when {
        grade.resolvedGpa() == 0.0 || score < 60.0 -> Tone.danger()
        score >= 90.0 -> Tone.success()
        else -> MiuixTheme.colorScheme.onBackground
    }
}
