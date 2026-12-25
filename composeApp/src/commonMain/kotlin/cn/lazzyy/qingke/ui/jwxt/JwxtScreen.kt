package cn.lazzyy.qingke.ui.jwxt

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import cn.lazzyy.qingke.LocalPanelRadius
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.coursePickBrief
import cn.lazzyy.qingke.data.isLow
import cn.lazzyy.qingke.data.leaveSummary
import cn.lazzyy.qingke.data.showsGzusHall
import cn.lazzyy.qingke.data.uniqueCourses
import cn.lazzyy.qingke.data.utilityBrief
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.ListGroup
import cn.lazzyy.qingke.ui.components.lazyListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.SettingsIconBadge
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.tabPagePadding
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Power
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun JwxtScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
) {
    val courses = remember(snapshot.slots, snapshot.settings.customSlots) { uniqueCourses(snapshot.allSlots()) }
    val school = rememberResolvedSchool(snapshot)
    val jwxt = school.jwxtName
    val enrolledRows = remember(courses, snapshot.practices, nav) {
        courses.map { course ->
            ListRow(
                title = course.courseName,
                summary = listOf(course.teacher, course.assess).filter { it.isNotBlank() }.joinToString(" · "),
                badge = course.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" }.orEmpty(),
                tone = BadgeTone.Muted,
                onClick = { nav.open(Route.Course(course.courseId.ifBlank { course.courseName })) },
            )
        } + snapshot.practices.map { item ->
            ListRow(
                title = item.name,
                summary = listOf(item.weeks, item.teacher).filter { it.isNotBlank() }.joinToString(" · "),
                badge = "实践",
                tone = BadgeTone.Muted,
            )
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = tabPagePadding(contentPadding),
    ) {
        item(key = "header", contentType = "header") {
            Spacer(Modifier.height(Space.l))
            ScreenHeader(
                "",
                "服务",
                if (snapshot.session.loggedIn) "" else "多数功能要先登录",
            )
            if (!snapshot.session.loggedIn && !snapshot.hasTimetable) {
                Spacer(Modifier.height(Space.m))
                EmptyState(
                    title = "还没有服务数据",
                    detail = "登录${jwxt}后，考试、通知和选课会同步到这里。",
                    actionText = "去登录",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
        }
        if (snapshot.showsGzusHall()) {
            item(key = "gzus-common", contentType = "list-group") {
                QingkeSectionTitle(text = "常用")
                ListGroup(
                    listOf(
                        ListRow(
                            title = "请假",
                            summary = when {
                                snapshot.hall.leaves.isNotEmpty() || snapshot.session.loggedIn -> snapshot.hall.leaveSummary()
                                else -> "门户登录后同步"
                            },
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Document, Color(0xFF3482FF)) },
                            onClick = { nav.open(Route.Leave) },
                        ),
                        ListRow(
                            title = "宿舍水电",
                            summary = snapshot.utilityBrief(),
                            badge = if (snapshot.utility.isLow()) "该充值了" else "",
                            tone = if (snapshot.utility.isLow()) BadgeTone.Warn else BadgeTone.Neutral,
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Power, Color(0xFF1CA672)) },
                            onClick = { nav.open(Route.Utility) },
                        ),
                        ListRow(
                            title = "办事大厅",
                            summary = when {
                                snapshot.hall.todos.isNotEmpty() -> "广软事务中心"
                                snapshot.hall.ready -> "消息、办事、日程"
                                snapshot.hall.error.isNotBlank() -> snapshot.hall.error
                                snapshot.session.loggedIn -> "要用统一身份认证登录才能同步"
                                else -> "门户登录后同步"
                            },
                            badge = if (snapshot.hall.todos.isNotEmpty()) "${snapshot.hall.todos.size} 条待办" else "",
                            tone = BadgeTone.Accent,
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Tasks, Color(0xFF8255F0)) },
                            onClick = { nav.open(Route.Hall) },
                        ),
                    ),
                )
            }
        }
        item(key = "jwxt-tools", contentType = "list-group") {
            QingkeSectionTitle(text = "教务")
            AcademicTools(
                buildList {
                    add(
                        ListRow(
                            title = "考试",
                            summary = when {
                                snapshot.syncWarnings.any { it.startsWith("考试未更新") } -> "同步失败 · 显示上次缓存"
                                snapshot.exams.isEmpty() -> "暂无安排"
                                else -> "考场、时间与座位"
                            },
                            badge = if (snapshot.exams.isEmpty()) "" else "${snapshot.exams.size} 场",
                            tone = BadgeTone.Accent,
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Alarm, Color(0xFFE84C63)) },
                            onClick = { nav.open(Route.Exams) },
                        ),
                    )
                    add(
                        ListRow(
                            title = "通知",
                            summary = when {
                                snapshot.notices.isNotEmpty() -> snapshot.notices.first().title
                                snapshot.session.loggedIn -> "暂无通知"
                                else -> "登录后同步"
                            },
                            badge = if (snapshot.notices.isEmpty()) "" else "${snapshot.notices.size} 条",
                            tone = BadgeTone.Accent,
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Messages, Color(0xFFEB7B18)) },
                            onClick = { nav.open(Route.Notices) },
                        ),
                    )
                    add(
                        ListRow(
                            title = "空教室",
                            summary = when {
                                !school.supportsFreeRooms -> "${jwxt}暂不支持"
                                snapshot.session.loggedIn -> "按星期与节次查询"
                                else -> "登录后查询"
                            },
                            leading = { SettingsIconBadge(MiuixIcons.Symbol.Location, Color(0xFF17A2BA)) },
                            onClick = { nav.open(Route.EmptyRoom) },
                        ),
                    )
                    if (school.supportsCoursePick) {
                        add(
                            ListRow(
                                title = "选课",
                                summary = snapshot.coursePickBrief(),
                                leading = { SettingsIconBadge(MiuixIcons.Symbol.BookCourseSchedule, Color(0xFF5568F0)) },
                                onClick = { nav.open(Route.CoursePick) },
                            ),
                        )
                    }
                },
            )
        }
        lazyListGroup("enrolled-courses", "已选课程 · ${enrolledRows.size} 门", enrolledRows)
        item(key = "bottom-space", contentType = "spacer") {
            Spacer(Modifier.height(Space.l))
        }
    }
}

/** 入口宫格按四种 UI 风格自适应容器几何；大字号切回列表，保证说明和状态有足够空间。 */
@Composable
private fun AcademicTools(rows: List<ListRow>) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Inset.page)) {
        if (maxWidth / LocalDensity.current.fontScale < 300.dp) {
            ListGroup(rows, modifier = Modifier)
            return@BoxWithConstraints
        }
        val uiMode = QingkeAdaptiveTheme.mode
        val palette = QingkeAdaptiveTheme.palette
        val tileBody: @Composable (ListRow) -> Unit = { row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.leading?.invoke()
                Text(
                    row.title,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.badge.isNotBlank()) {
                    Text(
                        row.badge,
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(Space.s))
            Text(
                row.summary,
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when (uiMode) {
            QingkeUiMode.Fluent -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                ) {
                    rows.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                        ) {
                            pair.forEach { row ->
                                QingkeCard(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    cornerRadius = palette.innerRadius,
                                    insideMargin = Inset.card,
                                    onClick = row.onClick,
                                ) { tileBody(row) }
                            }
                        }
                    }
                }
            }
            QingkeUiMode.Material -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(palette.cardRadius)),
                    verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                ) {
                    rows.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                        ) {
                            pair.forEach { row ->
                                QingkeCard(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    cornerRadius = 6.dp,
                                    insideMargin = Inset.card,
                                    onClick = row.onClick,
                                ) { tileBody(row) }
                            }
                        }
                    }
                }
            }
            else -> {
                val dividerColor = if (uiMode == QingkeUiMode.Glasmio) palette.separator else Tone.divider()
                QingkeCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = if (uiMode == QingkeUiMode.Glasmio) palette.cardRadius else LocalPanelRadius.current,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    rows.chunked(2).forEachIndexed { line, pair ->
                        if (line > 0) HairlineDivider(Modifier.padding(horizontal = Space.l), color = dividerColor)
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                            pair.forEachIndexed { index, row ->
                                if (index > 0) {
                                    Spacer(Modifier.fillMaxHeight().padding(vertical = Space.m).width(1.dp).background(dividerColor))
                                }
                                Column(
                                    Modifier.weight(1f).fillMaxHeight()
                                        .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
                                        .padding(Inset.card),
                                ) { tileBody(row) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 服务二级页的「正在加载」卡：转圈 + 一句在等什么。
 * 以前用一张固定高度的空提示卡，看不出是在加载还是没数据。
 */
@Composable
internal fun JwxtLoadingCard(text: String, modifier: Modifier = Modifier.padding(horizontal = Inset.page)) {
    QingkeCard(modifier = modifier.fillMaxWidth(), insideMargin = Inset.card) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            QingkeLoadingIndicator()
            Text(
                text,
                style = MiuixTheme.textStyles.body2,
                color = Tone.muted(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
