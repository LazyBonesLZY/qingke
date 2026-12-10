package cn.lazzyy.qingke.ui.timetable

import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.searchCourses
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.ListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun CourseSearchScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
) {
    val queryState = remember { TextFieldState("") }
    val query = queryState.text.toString().trim()
    val hits = remember(snapshot.slots, snapshot.settings.customSlots, snapshot.settings.courseAliases, snapshot.settings.roomAliases, snapshot.settings.courseNotes, query) {
        searchCourses(snapshot, query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Spacer(Modifier.height(Space.m))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassTextField(
                state = queryState,
                label = "搜索课程、教师、教室或备注…",
                inputTransformation = InputTransformation.maxLengthTrim(40),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            if (query.isNotEmpty()) {
                Text(
                    "清空",
                    modifier = Modifier
                        .padding(start = Space.s)
                        .clip(Radius.small)
                        .clickable { queryState.setTextAndPlaceCursorAtEnd("") }
                        .padding(horizontal = Space.s, vertical = Space.xs),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }

        if (hits.isEmpty()) {
            Spacer(Modifier.height(Space.l))
            EmptyState(
                title = if (query.isBlank()) "还没有课程" else "没有匹配的课程",
                detail = if (query.isBlank()) "同步或手动添加课程后即可搜索" else "换个关键词（课名、教室、老师或课程备注）试试",
            )
        } else {
            SmallTitle(text = if (query.isBlank()) "全部课程 · ${hits.size} 门" else "匹配结果 · ${hits.size} 门")
            ListGroup(
                rows = hits.map { hit ->
                    val detail = hit.detail
                    val key = detail.courseId.ifBlank { detail.courseName }
                    val summaryLines = buildList {
                        val line1 = listOf(detail.teacher, detail.rooms, detail.weeks.takeIf { it.isNotBlank() }?.let { if ("周" in it) it else "${it}周" })
                            .filter { !it.isNullOrBlank() }
                            .joinToString(" · ")
                        if (line1.isNotBlank()) add(line1)
                        if (hit.matchHint.isNotBlank()) {
                            add(hit.matchHint)
                        } else if (hit.note.isNotBlank()) {
                            add("备注：${hit.note}")
                        }
                    }
                    val isCustom = detail.courseId.startsWith("custom:") ||
                        detail.courseId.startsWith("ai-") ||
                        snapshot.settings.customSlots.any { it.courseId == detail.courseId }
                    ListRow(
                        title = detail.courseName.ifBlank { key },
                        summary = summaryLines.joinToString("\n"),
                        badge = hit.alias.ifBlank { if (isCustom) "自定义" else "" },
                        tone = if (isCustom) BadgeTone.Accent else BadgeTone.Muted,
                        onClick = { nav.open(Route.Course(key)) },
                    )
                },
            )
        }
        Spacer(Modifier.height(Space.xl))
    }
}
