package cn.lazzyy.qingke.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.ExamItem
import cn.lazzyy.qingke.data.FreeRoom
import cn.lazzyy.qingke.data.NoticeItem
import cn.lazzyy.qingke.data.NoticePart
import cn.lazzyy.qingke.data.MajorPeriods
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.examSortKey
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.BadgeTone
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.lazyListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import kotlinx.datetime.LocalTime
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeLoadingIndicator
import cn.lazzyy.qingke.ui.adaptive.QingkeRadioPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.QingkeCard
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
private fun HubColumn(contentPadding: PaddingValues, content: LazyListScope.() -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "top") { Spacer(Modifier.height(Space.s)) }
        content()
        item(key = "bottom") { Spacer(Modifier.height(Space.xl)) }
    }
}

/** 页首一句说明：和卡片左缘对齐，最多两行；壁纸模式下自动提升可读性。 */
@Composable
private fun PageLead(text: String) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val leadShadow = if (customBg) {
        Shadow(
            color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.72f),
            offset = Offset(0f, 1f),
            blurRadius = 5f,
        )
    } else null
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        style = MiuixTheme.textStyles.body2.copy(shadow = leadShadow),
        color = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.80f) else Tone.muted(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 加载中：和 [EmptyState] 同样的卡片尺寸，只是把结论换成转圈 + 一句话，
 * 这样「加载中 → 有结果 / 空 / 失败」切换时页面不跳。
 */
@Composable
private fun LoadingState(text: String, modifier: Modifier = Modifier.padding(horizontal = Inset.page)) {
    QingkeCard(modifier = modifier.fillMaxWidth(), insideMargin = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QingkeLoadingIndicator()
            Spacer(Modifier.width(Space.s))
            Text(text, style = MiuixTheme.textStyles.body2, color = Tone.muted())
        }
    }
}

@Composable
fun EmptyRoomScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    busy: Boolean,
    rooms: List<FreeRoom>,
    error: String?,
    onQuery: (weekday: String, start: String, end: String) -> Unit,
    /** 未登录时空状态卡点了去登录；不传就只显示提示。 */
    onLogin: (() -> Unit)? = null,
) {
    val school = rememberResolvedSchool(snapshot)
    if (!school.supportsFreeRooms) {
        HubColumn(contentPadding) {
            item {
                EmptyState(
                    title = "暂不支持空教室查询",
                    detail = "${school.jwxtName}未开启空教室接口，可切换至支持空教室的学校或在自定义教务中开启。",
                )
            }
        }
        return
    }
    val now = nowDateTime()
    val todayIndex = (weekdayIndex(now.date) - 1).coerceIn(0, 6)
    val queryBlocks = remember(school.periodBlocks) {
        school.periodBlocks.filter { block ->
            parsePeriodSpan(block.label)?.let { it.start in 1..16 && it.end <= 16 } == true
        }.ifEmpty { MajorPeriods }
    }
    var dayIndex by remember { mutableIntStateOf(todayIndex) }
    var periodIndex by remember(queryBlocks) {
        val idx = queryBlocks.indexOfFirst { block ->
            runCatching { LocalTime.parse(block.end) }.getOrNull()?.let { now.time < it } == true
        }.takeIf { it >= 0 } ?: 0
        mutableIntStateOf(idx)
    }
    val period = queryBlocks[periodIndex.coerceIn(0, queryBlocks.lastIndex)]
    var queried by remember(dayIndex, periodIndex) { mutableStateOf(false) }
    // 同楼栋的排在一起、房号按自然顺序，找起来比教务原顺序快。
    val displayedRooms = remember(queried, rooms, busy, error, snapshot.session.loggedIn) {
        if (!queried || busy || !error.isNullOrBlank() || !snapshot.session.loggedIn) emptyList() else rooms.sortedWith(compareBy<FreeRoom>({ it.building }, { it.name.length }, { it.name }))
    }
    val queryError = if (queried) error else null
    val loggedIn = snapshot.session.loggedIn
    val runQuery = {
        val span = parsePeriodSpan(period.label)
        val start = (span?.start ?: 1).toString()
        val end = (span?.end ?: span?.start ?: 2).toString()
        queried = true
        onQuery((dayIndex + 1).toString(), start, end)
    }
    HubColumn(contentPadding) {
        item(key = "room-filters") {
            QingkeSegmentedRow(
                tabs = WeekdayNames,
                selectedIndex = dayIndex,
                onSelect = { if (!busy) dayIndex = it },
                backdrop = LocalQingkeSurfaceBackdrop.current ?: rememberQingkeBackdrop(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            )
            QingkeSectionTitle(text = "大节")
            QingkeSettingsCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            ) {
                queryBlocks.forEachIndexed { index, item ->
                    val selected = index == periodIndex
                    // 查今天时，已经下课的大节淡一点，但仍可选（比如想看刚才那节）。
                    val over = dayIndex == todayIndex &&
                        runCatching { LocalTime.parse(item.end) }.getOrNull()?.let { now.time >= it } == true
                    val clockText = if (item.start.isNotBlank() && item.end.isNotBlank()) "${item.start}-${item.end}" else null
                    QingkeRadioPreference(
                        title = periodText(item.label),
                        summary = listOfNotNull(clockText, item.band.takeIf { it.isNotBlank() }).joinToString(" · "),
                        selected = selected,
                        enabled = !busy,
                        endActions = if (over) {
                            {
                                StatusTag("已下课", color = Tone.muted(), modifier = Modifier.padding(end = Space.s))
                            }
                        } else null,
                        onClick = { periodIndex = index },
                    )
                }
            }
            Spacer(Modifier.height(Space.l))
            QingkeButton(
                onClick = runQuery,
                enabled = !busy && loggedIn,
                primary = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                minHeight = 50.dp,
            ) {
                if (busy) {
                    QingkeLoadingIndicator(color = LocalContentColor.current)
                    Spacer(Modifier.width(Space.s))
                }
                Text(
                    when {
                        !loggedIn -> "登录后查询"
                        busy -> "查询中"
                        else -> "查询 周${WeekdayNames[dayIndex]} ${periodText(period.label)}"
                    },
                    color = LocalContentColor.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (displayedRooms.isEmpty()) {
            item(key = "room-status") {
                QingkeSectionTitle(text = "结果")
                when {
                    !loggedIn -> EmptyState(
                        title = "还没登录",
                        detail = "登录${school.jwxtName}后才能查空教室。",
                        actionText = "去登录",
                        onAction = onLogin,
                    )
                    queried && busy -> LoadingState("正在查询周${WeekdayNames[dayIndex]} ${periodText(period.label)}的空教室")
                    queried && !queryError.isNullOrBlank() -> EmptyState(
                        title = "查询失败",
                        detail = queryError.orEmpty(),
                        actionText = "重试",
                        onAction = runQuery,
                    )
                    queried -> EmptyState(
                        title = "这个时段没有空教室",
                        detail = "换个大节或星期再试试。",
                    )
                    else -> EmptyState(
                        title = "还没查询",
                        detail = "选好星期和大节后点上方的查询。",
                    )
                }
            }
        } else {
            lazyListGroup("rooms", "找到 ${displayedRooms.size} 间", displayedRooms) { room ->
                ListRow(
                    title = room.name.ifBlank { "未命名教室" },
                    summary = listOf(room.building, room.campus, room.type)
                        .filter { it.isNotBlank() }.distinct().joinToString(" · "),
                    badge = room.capacity.takeIf { it.isNotBlank() }?.let { "${it}座" }.orEmpty(),
                    tone = BadgeTone.Muted,
                )
            }
        }
    }
}

/** 通知日期 → 可比较的天数；认不出返回 null。 */
private val NoticeDate = Regex("""(\d{4})[-年./](\d{1,2})[-月./](\d{1,2})""")

private fun noticeDateKey(date: String): Int? {
    val m = NoticeDate.find(date) ?: return null
    val y = m.groupValues[1].toIntOrNull() ?: return null
    val mo = m.groupValues[2].toIntOrNull() ?: return null
    val d = m.groupValues[3].toIntOrNull() ?: return null
    return y * 10000 + mo * 100 + d
}

/**
 * 置顶在前，其余按日期新到旧。日期认不出的不参与重排：
 * 全部认不出时保持教务原顺序（sortedWith 是稳定排序）。
 */
private fun sortNotices(notices: List<NoticeItem>): List<NoticeItem> {
    val dates = notices.associate { it.date to noticeDateKey(it.date) }
    return notices.sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { dates[it.date] })
}

@Composable
fun NoticesScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    bodyLoading: Set<String> = emptySet(),
    onOpen: (String) -> Unit,
    /** 未登录时空状态卡点了去登录；不传就只显示提示。 */
    onLogin: (() -> Unit)? = null,
) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(expandedId) {
        val id = expandedId ?: return@LaunchedEffect
        onOpen(id)
    }
    val notices = remember(snapshot.notices) { sortNotices(snapshot.notices) }
    val fresh = remember(notices) { notices.count { it.isNew } }
    HubColumn(contentPadding) {
        if (notices.isEmpty()) {
            item {
                if (snapshot.session.loggedIn) {
                    EmptyState(
                        title = "暂时没有通知",
                        detail = "返回「服务」页下拉同步，或稍后再来看看。",
                    )
                } else {
                    EmptyState(
                        title = "还没登录",
                        detail = "登录后同步教务通知。",
                        actionText = "去登录",
                        onAction = onLogin,
                    )
                }
            }
            return@HubColumn
        }
        item(key = "notice-header") {
            PageLead(listOfNotNull("共 ${notices.size} 条", if (fresh > 0) "$fresh 条新通知" else null, "点开看正文").joinToString(" · "))
            Spacer(Modifier.height(Space.m))
        }
        itemsIndexed(notices, key = { index, notice -> "notice-$index-${notice.id}" }, contentType = { _, _ -> "notice" }) { index, notice ->
            if (index > 0) Spacer(Modifier.height(Space.s))
            NoticeCard(
                notice = notice,
                open = expandedId == notice.id,
                loading = notice.id in bodyLoading,
                onToggle = { expandedId = if (expandedId == notice.id) null else notice.id },
                onRetry = { onOpen(notice.id) },
            )
        }
    }
}

@Composable
private fun NoticeCard(
    notice: NoticeItem,
    open: Boolean,
    loading: Boolean,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
) {
    val titleOnly = notice.id.startsWith("msg:")
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onToggle,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                notice.title.ifBlank { "（无标题）" },
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = if (open) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground,
                // 收起时最多两行，长标题不再把列表撑得很长；展开后给全。
                maxLines = if (open) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (notice.pinned || notice.isNew) {
                Row(
                    modifier = Modifier.padding(start = Space.s, top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    if (notice.pinned) StatusTag("置顶")
                    if (notice.isNew) StatusTag("新", color = Tone.danger())
                }
            }
        }
        val meta = listOf(
            notice.date,
            notice.category.ifBlank { "通知" },
            notice.publisher,
        ).filter { it.isNotBlank() }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                meta,
                style = MiuixTheme.textStyles.footnote1,
                color = Tone.muted(),
                maxLines = if (open) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ExpandPanel(visible = open) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(Space.m))
                val parts = notice.bodyParts()
                if (parts.isEmpty()) {
                    NoticeBodyStatus(loading = loading, titleOnly = titleOnly, onRetry = onRetry)
                } else {
                    parts.forEachIndexed { index, part ->
                        if (index > 0) Spacer(Modifier.height(Space.m))
                        when (part) {
                            is NoticePart.Text -> Text(
                                part.text,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            is NoticePart.Table -> NoticeTableView(part)
                        }
                    }
                }
            }
        }
    }
}

/** 正文还没到时的三种状态：加载中 / 只有标题 / 拿不到可重试。 */
@Composable
private fun NoticeBodyStatus(loading: Boolean, titleOnly: Boolean, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            loading -> {
                QingkeLoadingIndicator()
                Spacer(Modifier.width(Space.s))
                Text("正在加载正文", style = MiuixTheme.textStyles.body2, color = Tone.muted())
            }
            titleOnly -> Text("这条消息只有标题，没有正文。", style = MiuixTheme.textStyles.body2, color = Tone.muted())
            else -> {
                Text(
                    "没有拿到正文",
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.body2,
                    color = Tone.muted(),
                )
                // 没拿到正文时直接点这里重试，不用先收起再点开。
                QingkeTextButton(
                    text = "重试",
                    onClick = onRetry,
                    tonalAccent = true,
                    minHeight = 32.dp,
                    insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                )
            }
        }
    }
}

@Composable
private fun NoticeTableView(table: NoticePart.Table) {
    val columns = maxOf(table.headers.size, table.rows.maxOfOrNull { it.size } ?: 0, 1)
    val header = if (table.headers.isNotEmpty()) table.headers else null
    val line = Tone.divider()
    val tableShape = if (QingkeAdaptiveTheme.mode == QingkeUiMode.Fluent) RoundedCornerShape(4.dp) else Radius.small
    val cellWidth = if (columns <= 3) null else 104.dp
    // 外框圆角裁切放在横向滚动之外，滚动时边框不跟着跑；≥4 列统一固定等宽列，确保表头与各行竖线对齐。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(tableShape)
            .border(0.5.dp, line, tableShape)
            .then(if (cellWidth != null) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
    ) {
        Column(
            modifier = if (cellWidth != null) Modifier.width(cellWidth * columns) else Modifier.fillMaxWidth(),
        ) {
            if (header != null) {
                NoticeTableRow(header, columns, cellWidth, header = true, line = line)
            }
            table.rows.forEach { row ->
                NoticeTableRow(row, columns, cellWidth, header = false, line = line)
            }
        }
    }
}

@Composable
private fun NoticeTableRow(
    cells: List<String>,
    columns: Int,
    cellWidth: Dp?,
    header: Boolean,
    line: Color,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .then(if (header) Modifier.background(line.copy(alpha = 0.18f)) else Modifier),
    ) {
        repeat(columns) { index ->
            Box(
                modifier = Modifier
                    .then(if (cellWidth != null) Modifier.width(cellWidth) else Modifier.weight(1f))
                    .fillMaxHeight()
                    .border(0.5.dp, line)
                    .padding(Space.s),
            ) {
                Text(
                    text = cells.getOrElse(index) { "" },
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = if (header) FontWeight.Medium else FontWeight.Normal,
                    color = MiuixTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

/** 一场考试和距今天数；日期解析不出来时 days 为 null。 */
private data class ExamEntry(val exam: ExamItem, val days: Int?)

private fun examRow(entry: ExamEntry): ListRow {
    val exam = entry.exam
    val days = entry.days
    val seat = exam.seat.trim().let { if (it.isNotBlank() && it.all(Char::isDigit)) "${it}号座" else it }
    // 列表行副标题最多两行：第一行时间，第二行考场 · 座位（· 状态），三段不会被截掉一段。
    val where = listOf(
        exam.room.ifBlank { "考场待定" },
        seat,
        // 日期认不出时状态（未安排 / 已安排）是唯一线索，留着。
        if (days == null) exam.status.trim() else "",
    ).filter { it.isNotBlank() }.joinToString(" · ")
    return ListRow(
        title = exam.courseName.ifBlank { "未命名考试" },
        summary = listOf(exam.time.ifBlank { "时间待定" }, where).filter { it.isNotBlank() }.joinToString("\n"),
        badge = when {
            days == null -> "待定"
            days < 0 -> "已结束"
            days == 0 -> "今天"
            days == 1 -> "明天"
            else -> "$days 天后"
        },
        tone = when {
            days == null || days < 0 -> BadgeTone.Muted
            days <= 3 -> BadgeTone.Warn
            else -> BadgeTone.Accent
        },
    )
}

@Composable
fun ExamsScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    /** 未登录时空状态卡点了去登录；不传就只显示提示。 */
    onLogin: (() -> Unit)? = null,
) {
    val today = nowDateTime().date
    // 分三组：待考（近的在前）/ 时间待定 / 已结束（刚考完的在前）。
    // 以前全部按日期正序，学期末一打开先看到一屏考完的。
    val groups = remember(snapshot.exams, today) {
        val todayKey = today.toEpochDays().toLong()
        val entries = snapshot.exams.map { exam ->
            val key = examSortKey(exam.time)
            ExamEntry(exam, if (key == Long.MAX_VALUE) null else (key - todayKey).toInt())
        }
        Triple(
            entries.filter { it.days != null && it.days >= 0 }.sortedBy { it.days },
            entries.filter { it.days == null },
            entries.filter { it.days != null && it.days < 0 }.sortedByDescending { it.days },
        )
    }
    val (upcoming, undated, past) = groups
    HubColumn(contentPadding) {
        if (snapshot.exams.isEmpty()) {
            item {
                if (snapshot.session.loggedIn) {
                    EmptyState(
                        title = "暂无考试安排",
                        detail = "教务排考后会同步到这里。",
                    )
                } else {
                    EmptyState(
                        title = "还没登录",
                        detail = "登录后同步考试安排。",
                        actionText = "去登录",
                        onAction = onLogin,
                    )
                }
            }
            return@HubColumn
        }
        item(key = "exam-header") {
            PageLead(
                when {
                    upcoming.isNotEmpty() -> {
                        val next = upcoming.first()
                        val gap = when (next.days) {
                            0 -> "今天就考"
                            1 -> "明天考"
                            else -> "${next.days} 天后"
                        }
                        "还有 ${upcoming.size} 场待考，最近一场「${next.exam.courseName.ifBlank { "未命名考试" }}」$gap。"
                    }
                    undated.isNotEmpty() -> "有 ${undated.size} 场考试时间还没定。"
                    else -> "本学期的考试都考完了。"
                },
            )
        }
        lazyListGroup("upcoming", "待考 · ${upcoming.size} 场", upcoming, ::examRow)
        lazyListGroup("undated", "时间待定 · ${undated.size} 场", undated, ::examRow)
        lazyListGroup("past", "已结束 · ${past.size} 场", past, ::examRow)
    }
}
