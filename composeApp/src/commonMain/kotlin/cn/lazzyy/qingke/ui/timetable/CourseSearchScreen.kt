package cn.lazzyy.qingke.ui.timetable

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CourseSearchHit
import cn.lazzyy.qingke.data.CourseSearchIndex
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.courseKey
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.resolveCourseAccent
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun CourseSearchScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
) {
    val queryState = rememberSaveable(saver = TextFieldState.Saver) { TextFieldState() }
    val query = queryState.text.toString().trim()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var lastQuery by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query != lastQuery) {
            lastQuery = query
            listState.scrollToItem(0)
        }
    }
    val settings = snapshot.settings
    val index = remember(snapshot.slots, settings.customSlots, settings.courseAliases, settings.roomAliases, settings.courseNotes) {
        CourseSearchIndex(snapshot)
    }
    val customKeys = remember(settings.customSlots) { settings.customSlots.mapTo(HashSet()) { it.courseKey() } }
    val hits = remember(index, query) { index.search(query) }

    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QingkeTextField(
                state = queryState,
                label = "课名、教师、教室或星期",
                inputTransformation = InputTransformation.maxLengthTrim(40),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            if (queryState.text.isNotEmpty()) {
                val clearShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
                Text(
                    "清空",
                    modifier = Modifier
                        .padding(start = Space.s)
                        .clip(clearShape)
                        .clickable { queryState.setTextAndPlaceCursorAtEnd("") }
                        .padding(horizontal = Space.s, vertical = Space.m),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }
        if (hits.isEmpty()) {
            Spacer(Modifier.height(Space.l))
            EmptyState(
                title = if (query.isEmpty()) "还没有课程" else "没有匹配的课程",
                detail = if (query.isEmpty()) "同步或手动添加课程后即可搜索" else "试试课程缩写、教室号或「周一」",
            )
        } else {
            QingkeSectionTitle(text = if (query.isEmpty()) "全部课程 · ${hits.size} 门" else "匹配结果 · ${hits.size} 门")
            // 换关键词从首项开始，打开详情返回时由 SaveableStateHolder 恢复原来的滚动位置。
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = Inset.page, end = Inset.page, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                items(hits, key = { it.detail.courseId }) { hit ->
                    val id = hit.detail.courseId
                    CourseResult(
                        hit = hit,
                        isCustom = id in customKeys || id.startsWith("custom:") || id.startsWith("ai-"),
                        customTintHex = settings.courseTintHex,
                        courseColors = settings.courseColors,
                        onClick = { nav.open(Route.Course(id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseResult(
    hit: CourseSearchHit,
    isCustom: Boolean,
    customTintHex: String = "",
    courseColors: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
) {
    val detail = hit.detail
    val accent = resolveCourseAccent(
        key = detail.courseId,
        dark = LocalQingkeDark.current,
        customTintHex = customTintHex,
        courseColors = courseColors,
    )
    val schedule = remember(detail) {
        detail.slots.map { slot ->
            val day = WeekdayNames.getOrNull(slot.weekday - 1)?.let { "周$it" } ?: slot.weekdayName
            listOf(day, periodText(slot.period, slot.periodLabel), slot.room).filter { it.isNotBlank() }.joinToString(" ")
        }.distinct().joinToString("\n")
    }
    val info = remember(detail) {
        val teachers = detail.slots.map { it.teacher }.filter { it.isNotBlank() }.distinct().joinToString("、")
        val weeks = detail.weeks.let { if (it.isBlank() || '周' in it) it else "${it}周" }
        listOf(teachers, weeks).filter { it.isNotBlank() }.joinToString(" · ")
    }
    QingkeCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = Inset.page, vertical = Space.m),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Spacer(Modifier.width(4.dp).height(18.dp).background(accent, Radius.pill))
            Text(
                detail.courseName.ifBlank { detail.courseId },
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onBackground,
            )
            val badge = hit.alias.ifBlank { if (isCustom) "自定义" else "" }
            if (badge.isNotBlank()) StatusTag(badge, modifier = Modifier.widthIn(max = 88.dp))
            RowChevron()
        }
        Column(Modifier.padding(start = 4.dp + Space.s, top = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            if (info.isNotBlank()) Text(info, style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
            if (schedule.isNotBlank()) Text(schedule, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onBackground)
            if (hit.matchHint.isNotBlank()) {
                Text(hit.matchHint, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
            } else if (hit.note.isNotBlank()) {
                Text("备注：${hit.note}", style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
            }
        }
    }
}
