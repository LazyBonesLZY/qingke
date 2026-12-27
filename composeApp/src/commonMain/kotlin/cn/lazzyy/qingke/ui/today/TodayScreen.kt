package cn.lazzyy.qingke.ui.today

import kotlinx.coroutines.delay
import cn.lazzyy.qingke.data.periodText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.data.periodStartOf
import cn.lazzyy.qingke.data.periodEndOf
import cn.lazzyy.qingke.data.clockKnown
import cn.lazzyy.qingke.data.clockRangeOf
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.QingkeOnResume
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.WeekdayFull
import cn.lazzyy.qingke.data.activeIn
import cn.lazzyy.qingke.data.combineMillis
import cn.lazzyy.qingke.data.examSortKey
import cn.lazzyy.qingke.data.formatMonthDay
import cn.lazzyy.qingke.data.formatSyncTermLabel
import cn.lazzyy.qingke.data.liveTiming
import cn.lazzyy.qingke.data.liveRefreshDelayMillis
import cn.lazzyy.qingke.data.greeting
import cn.lazzyy.qingke.data.smartDailyCareHint
import cn.lazzyy.qingke.data.hasTermStart
import cn.lazzyy.qingke.data.isLow
import cn.lazzyy.qingke.data.isSingleAdjusted
import cn.lazzyy.qingke.data.lowPower
import cn.lazzyy.qingke.data.nextHolidayCountdown
import cn.lazzyy.qingke.data.termStartMonday
import cn.lazzyy.qingke.data.nextExam
import cn.lazzyy.qingke.data.liveLessonFrom
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.todayRefreshDelayMillis
import cn.lazzyy.qingke.data.resolvedCurrentWeek
import cn.lazzyy.qingke.data.isLeave
import cn.lazzyy.qingke.data.showsGzusHall
import cn.lazzyy.qingke.data.utilityBrief
import cn.lazzyy.qingke.data.resolvedWeekCount
import cn.lazzyy.qingke.data.teachingWeeks
import cn.lazzyy.qingke.data.uniqueCourseCount
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.nav.QingkeNavigator
import cn.lazzyy.qingke.nav.Route
import cn.lazzyy.qingke.nav.TabDest
import cn.lazzyy.qingke.ui.components.rememberResolvedSchool
import cn.lazzyy.qingke.ui.components.SchedulePlaceholder
import cn.lazzyy.qingke.ui.components.ListGroup
import cn.lazzyy.qingke.ui.components.ListRow
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.ScreenHeader
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatRow
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.tabPagePadding
import kotlinx.datetime.Clock
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeTextButton
import cn.lazzyy.qingke.ui.timetable.TimetableWeeks
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus

@Composable
fun TodayScreen(
    snapshot: AppSnapshot,
    nav: QingkeNavigator,
    contentPadding: PaddingValues,
    onSync: () -> Unit,
) {
    // 判课和倒数共享同一次采样，避免连堂边界上「上一节课 + 下一节时间」混在一帧。
    var nowMs by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    QingkeOnResume { nowMs = Clock.System.now().toEpochMilliseconds() }
    val now = remember(nowMs) { dateTimeAt(nowMs) }
    val week = resolvedCurrentWeek(snapshot.settings, now.date)
    val allSlots = remember(snapshot.slots, snapshot.settings.customSlots) { snapshot.allSlots() }
    val termWeeks = remember(allSlots) { teachingWeeks(allSlots) }
    val weekCount = snapshot.settings.resolvedWeekCount(termWeeks)
    val weekday = weekdayIndex(now.date)
    // 这几个只跟「哪一天/哪份数据」有关，跟秒无关，按天缓存，免得每秒重算。
    val school = rememberResolvedSchool(snapshot)
    val agenda = remember(allSlots, now.date, snapshot.settings, snapshot.scheduleAdjust, snapshot.holidays) {
        TimetableWeeks(allSlots, snapshot.settings, now.date, snapshot.scheduleAdjust, snapshot.holidays)[week]
    }
    val agendaDays = remember(agenda, school) {
        agenda.days.map { day ->
            // 只有全部节次都有准确作息才按时钟排序，否则保留早读/中午等原始节次顺序。
            if (school.hasPeriodClock && day.all { school.clockKnown(it.period) }) {
                day.sortedBy { clockToMinutes(school.periodStartOf(it.period)) ?: Int.MAX_VALUE }
            } else day
        }
    }
    val todaySlots = agendaDays[weekday - 1]
    val showAgenda = snapshot.hasTimetable && week in 1..weekCount
    var selectedDay by remember(now.date, showAgenda, snapshot.settings.schoolId, snapshot.session.studentId, week) {
        mutableIntStateOf(weekday)
    }
    val preview = selectedDay != weekday
    if (preview) {
        LaunchedEffect(nav.tab) {
            if (nav.tab != TabDest.Today) selectedDay = weekday
        }
    }
    val selectedDate = agenda.monday.plus(DatePeriod(days = selectedDay - 1))
    val selectedSlots = agendaDays[selectedDay - 1]
    val holidayCountdown = remember(now.date, snapshot.holidays) {
        nextHolidayCountdown(now.date, snapshot.holidays)
    }
    val weekPractices = remember(snapshot.practices, week) {
        if (week >= 1) snapshot.practices.filter { it.activeIn(week) } else emptyList()
    }
    val hasClock = school.hasPeriodClock
    // 倒计时与时间轴使用同一份调课结果，10 秒进度刷新无需重新筛课、解析作息。
    val next = remember(todaySlots, school, now.hour, now.minute) {
        if (hasClock) liveLessonFrom(todaySlots, now.time, school.periodBlocks) else null
    }
    // 学校只有部分节次带时间时，没时间的课算不出「下一节」，但也不能因此说今天的课上完了。
    val hero = remember(next?.slot, todaySlots, school) {
        next?.slot ?: todaySlots.firstOrNull { !hasClock || !school.clockKnown(it.period) }
    }
    val remain = next?.let { if (it.inClass) 0 else it.minutesToStart }
    val heroHasClock = remember(school, hero) { hasClock && hero != null && school.clockKnown(hero.period) }
    val startMillis = remember(school, hero, now.date) {
        if (heroHasClock && hero != null) combineMillis(now.date, school.periodStartOf(hero.period)) else 0L
    }
    val endMillis = remember(school, hero, now.date) {
        if (heroHasClock && hero != null) combineMillis(now.date, school.periodEndOf(hero.period)) else 0L
    }
    val timing = if (heroHasClock) liveTiming(nowMs, startMillis, endMillis) else null
    val inClass = timing?.inClass == true
    val tabActive = LocalQingkeTabActive.current
    QingkeBackHandler(enabled = tabActive && preview) { selectedDay = weekday }
    // 每次换课、改作息或切回首页都重新排下一跳；隐藏到后台 Tab 时暂停刷新，消除后台空转。
    LaunchedEffect(tabActive, nowMs, timing?.deadlineMillis, snapshot.settings.termStart, snapshot.slots, snapshot.settings.customSlots) {
        if (!tabActive) return@LaunchedEffect
        val liveNow = Clock.System.now().toEpochMilliseconds()
        if (kotlin.math.abs(liveNow - nowMs) >= 15_000L) {
            nowMs = liveNow
            return@LaunchedEffect
        }
        val nextRefresh = nowMs + todayRefreshDelayMillis(nowMs, timing)
        delay(liveRefreshDelayMillis(liveNow, nextRefresh))
        nowMs = Clock.System.now().toEpochMilliseconds()
    }
    val progress = when {
        !inClass || endMillis <= startMillis -> 0f
        nowMs <= startMillis -> 0f
        nowMs >= endMillis -> 1f
        else -> ((nowMs - startMillis).toFloat() / (endMillis - startMillis).toFloat()).coerceIn(0f, 1f)
    }
    val weekdayLabel = WeekdayFull.getOrElse(selectedDay - 1) { "" }.replace("星期", "周")
    val courseCount = remember(allSlots) { uniqueCourseCount(allSlots) }
    val soonestExam = remember(snapshot.exams, now.date) { nextExam(snapshot.exams, now.date) }
    // 首页只露 5 场：没考的按日期在前，日期待定的随后，已考的最近的排前面放最后。
    // 以前纯按日期升序，学期末已考的会把真正要准备的挤出前 5 条。
    val sortedExams = remember(snapshot.exams, now.date) {
        val todayKey = now.date.toEpochDays().toLong()
        val (past, coming) = snapshot.exams.partition { examSortKey(it.time) < todayKey }
        coming.sortedBy { examSortKey(it.time) } + past.sortedByDescending { examSortKey(it.time) }
    }
    // 来源只在「有课表但没登录」时值得说：已登录同步是常态，再挂「已同步」只是噪音。
    val source = if (!snapshot.session.loggedIn && snapshot.hasTimetable) "本地课表" else ""
    val subtitle = buildList {
        val term = formatSyncTermLabel(snapshot.settings.yearCode, snapshot.settings.termCode).ifBlank {
            listOf(snapshot.profile.yearName, snapshot.profile.termLabel).filter { it.isNotBlank() }.joinToString(" ")
        }
        if (term.isNotBlank()) add(term)
        if (snapshot.profile.campus.isNotBlank()) add(snapshot.profile.campus)
    }.joinToString(" · ")

    val remainingForHint = timing?.remainingMinutes?.toInt() ?: remain
    val smartHint = remember(snapshot, todaySlots, hero, inClass, now.date, now.hour, now.minute, soonestExam, remainingForHint) {
        smartDailyCareHint(
            snapshot = snapshot,
            todaySlots = todaySlots,
            hero = hero,
            inClass = inClass,
            now = now,
            soonestExam = soonestExam,
            remainingMinutes = remainingForHint,
        )
    }
    val stats = remember(selectedSlots.size, preview, courseCount, weekCount, snapshot.exams.size, soonestExam) {
        buildList {
            add(selectedSlots.size.toString() to if (preview) "当日课程" else "今天课程")
            add(courseCount.toString() to "学期课程")
            add(weekCount.toString() to "教学周")
            if (snapshot.exams.isNotEmpty()) {
                val days = soonestExam?.second
                add(
                    when {
                        days == null -> snapshot.exams.size.toString() to "考试"
                        days == 0 -> "今天" to "最近考试"
                        else -> days.toString() to "天后考试"
                    },
                )
            }
        }
    }
    val nowMinutes = now.hour * 60 + now.minute
    val timelineRows = remember(selectedSlots, preview, hasClock, school, hero, remain, inClass, nowMinutes, snapshot.settings.roomAliases, nav) {
        val heroKey = hero?.let { it.courseId.ifBlank { it.courseName } }
        selectedSlots.map { slot ->
            val range = if (hasClock) school.clockRangeOf(slot.period) else ""
            val startMinutes = range.substringBefore("-", "").let(::clockToMinutes)
            val endMinutes = range.substringAfter("-", "").let(::clockToMinutes)
            val slotKey = slot.courseId.ifBlank { slot.courseName }
            val isHero = hero != null && slotKey == heroKey && slot.period == hero.period
            val room = snapshot.settings.roomAliases[slot.room.trim()]?.trim()?.takeIf { it.isNotBlank() } ?: slot.room
            val band = lessonTimeBand(startMinutes, slot.period, school.periodBlocks)
            TimelineRow(
                title = slot.courseName,
                detail = listOf(
                    if (slot.isSingleAdjusted()) "临时调课" else "",
                    room,
                    if (range.isNotBlank()) periodText(slot.period, slot.periodLabel) else "",
                    slot.teacher,
                ).filter { it.isNotBlank() }.joinToString(" · "),
                startClock = range.substringBefore("-", "").ifBlank { periodText(slot.period, slot.periodLabel) },
                endClock = range.substringAfter("-", ""),
                state = when {
                    preview -> LessonState.Later
                    isHero && remain != null && inClass -> LessonState.Now
                    isHero && remain != null -> LessonState.Next
                    endMinutes != null && endMinutes <= nowMinutes -> LessonState.Past
                    else -> LessonState.Later
                },
                accentKey = slotKey,
                band = band,
                onClick = { nav.open(Route.Course(slotKey)) },
            )
        }
    }
    val examRows = remember(sortedExams, now.date, nav) {
        val todayKey = now.date.toEpochDays().toLong()
        sortedExams.take(5).map { exam ->
            val key = examSortKey(exam.time)
            val days = if (key == Long.MAX_VALUE) null else (key - todayKey).toInt()
            BriefRow(
                title = exam.courseName,
                lines = listOf(
                    listOf(exam.time, exam.room, exam.seat)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                        .ifBlank { exam.status },
                ),
                tag = when {
                    days == null -> exam.status.takeIf { it != "未安排" }.orEmpty()
                    days < 0 -> "已考"
                    days == 0 -> "今天"
                    days == 1 -> "明天"
                    else -> "$days 天"
                },
                tagTone = when {
                    days == null || days < 0 -> TagTone.Muted
                    days == 0 -> TagTone.Danger
                    days <= 3 -> TagTone.Warning
                    else -> TagTone.Accent
                },
                dimmed = days != null && days < 0,
                onClick = { nav.open(Route.Exams) },
            )
        }
    }
    val practiceRows = remember(weekPractices) {
        weekPractices.map { item ->
            ListRow(
                title = item.name,
                summary = listOf(
                    item.weeks.takeIf { it.isNotBlank() }?.let { if (it.endsWith("周")) it else "${it}周" },
                    item.teacher,
                    item.note,
                ).filter { !it.isNullOrBlank() }.joinToString(" · "),
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = tabPagePadding(contentPadding),
    ) {
        item(key = "header-hero", contentType = "hero") {
            Spacer(Modifier.height(Space.l))
            BoxWithConstraints {
                val room = maxWidth / LocalDensity.current.fontScale
                val date = formatMonthDay(selectedDate)
                val weekTag = if (snapshot.hasTimetable && week >= 1) "第${week}周" else ""
                val holiday = if (preview) "" else holidayCountdown?.chipText.orEmpty()
                val shortTitle = room < 324.dp
                val showWeek = !preview && weekTag.isNotEmpty() && room >= 214.dp
                val showHoliday = holiday.isNotEmpty() && room >= 410.dp
                ScreenHeader(
                    eyebrow = "",
                    title = if (shortTitle) date else "$date $weekdayLabel",
                    subtitle = listOf(
                        if (shortTitle) weekdayLabel else if (preview) "课程预览" else greeting(now.hour),
                        if (showWeek) "" else weekTag,
                        if (showHoliday) "" else holiday,
                        source, subtitle,
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    trailing = if (preview) {
                        {
                            QingkeTextButton(
                                text = "回今天", onClick = { selectedDay = weekday }, tonalAccent = true,
                                minWidth = 64.dp, minHeight = 34.dp,
                                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                            )
                        }
                    } else if (showWeek || showHoliday) {
                        {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                            ) {
                                if (showHoliday) StatusTag(holiday, color = Tone.success())
                                if (showWeek) StatusTag(weekTag)
                            }
                        }
                    } else null,
                )
            }
            Spacer(Modifier.height(Space.m))
            if (showAgenda) {
                WeekAgendaStrip(agenda, weekday, selectedDay) { selectedDay = it }
                if (!preview || selectedSlots.isEmpty() || !snapshot.settings.hasTermStart()) Spacer(Modifier.height(Space.m))
            }
            // 没选第1周周一时下面的「今天的课」可能整个对错了天，这张提示要放在最前面。
            if (snapshot.hasTimetable && !snapshot.settings.hasTermStart()) {
                NoticeCard(
                    title = "还没设置开学日期",
                    detail = "选好第1周的周一，今天的课和周次才对得上。",
                    actionText = "去设置",
                    onClick = { nav.openTermStart() },
                )
                Spacer(Modifier.height(Space.s))
            }
            when {
                preview -> if (selectedSlots.isEmpty()) {
                    SchedulePlaceholder(
                        title = "这天没有课",
                        detail = "${formatMonthDay(selectedDate)} $weekdayLabel 没有安排理论课。",
                        actionText = "查看本周课表",
                        onAction = { nav.goTab(TabDest.Timetable) },
                    )
                }
                hero != null -> {
                    val clockRange = if (hasClock) school.clockRangeOf(hero.period) else ""
                    val minutes = timing?.remainingMinutes?.toInt() ?: remain
                    val heroRoom = snapshot.settings.roomAliases[hero.room.trim()]?.trim()?.takeIf { it.isNotBlank() } ?: hero.room
                    NextLessonHero(
                        model = HeroModel(
                            title = hero.courseName,
                            status = when {
                                remain == null -> if (todaySlots.size > 1) "今天 ${todaySlots.size} 节" else "今天的课"
                                inClass -> "上课中"
                                else -> "下一节"
                            },
                            periodLine = listOf(periodText(hero.period, hero.periodLabel), clockRange.replace("-", "–"))
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            room = heroRoom,
                            teacher = hero.teacher,
                            countdown = if (remain == null || minutes == null) emptyList() else countdownParts(minutes),
                            countdownSuffix = if (inClass) "后下课" else "后上课",
                            progress = if (inClass) progress else null,
                            inClass = inClass,
                        ),
                        onClick = { nav.open(Route.Course(hero.courseId.ifBlank { hero.courseName })) },
                    )
                }
                todaySlots.isNotEmpty() -> SchedulePlaceholder(
                    title = "今天的课都上完了",
                    completed = true,
                    detail = "今天共 ${todaySlots.size} 节，已全部结束。",
                    actionText = "查看课表",
                    onAction = { nav.goTab(TabDest.Timetable) },
                )
                snapshot.hasTimetable && week < 1 -> {
                    val daysToStart = snapshot.settings.termStartMonday()
                        ?.let { it.toEpochDays() - now.date.toEpochDays() }
                        ?.takeIf { it > 0 }
                    SchedulePlaceholder(
                        title = "学期还没开始",
                        detail = if (daysToStart != null) {
                            "还有 $daysToStart 天开学，可以先在课表里看第1周的安排。"
                        } else {
                            "还没到第1周，可以先在课表里看后面几周的安排。"
                        },
                        actionText = "查看课表",
                        onAction = { nav.goTab(TabDest.Timetable) },
                    )
                }
                snapshot.hasTimetable && weekCount > 0 && week > weekCount -> SchedulePlaceholder(
                    title = "这学期的课已结束",
                    completed = true,
                    detail = "${school.jwxtName}这学期共 $weekCount 周，新学期课表出来后同步一下即可。",
                    actionText = "查看课表",
                    onAction = { nav.goTab(TabDest.Timetable) },
                )
                snapshot.hasTimetable -> SchedulePlaceholder(
                    title = "今天没有课",
                    completed = true,
                    detail = buildString {
                        append("今天没有安排理论课")
                        append(if (weekPractices.isNotEmpty()) "，本周有 ${weekPractices.size} 项实践。" else "。")
                    },
                    actionText = "查看本周课表",
                    onAction = { nav.goTab(TabDest.Timetable) },
                )
                // 已登录却没课：多半是教务提前切到下学期还没排课，给「重新同步」+ 一键切换同步学年学期。
                snapshot.session.loggedIn -> {
                    val syncedTerm = formatSyncTermLabel(snapshot.settings.yearCode, snapshot.settings.termCode)
                    SchedulePlaceholder(
                        title = "还没有课表",
                        detail = if (syncedTerm.isNotBlank()) {
                            "当前同步：$syncedTerm，${school.jwxtName}暂无课程。若同步错学期，可在下方切换学年学期。"
                        } else {
                            "这学期暂时没拿到课程，可能是${school.jwxtName}还没排课。"
                        },
                        actionText = "重新同步",
                        onAction = onSync,
                    )
                    Spacer(Modifier.height(Space.s))
                    NoticeCard(
                        title = "切换同步学年学期",
                        detail = if (syncedTerm.isNotBlank()) "当前：$syncedTerm，支持手动指定任意学年与学期" else "手动选择要同步的学年与学期",
                        actionText = "去切换",
                        onClick = { nav.openSyncTerm() },
                    )
                }
                else -> SchedulePlaceholder(
                    title = "还没有课表",
                    detail = "登录${school.jwxtName}后自动同步课表、考试和成绩。",
                    actionText = "去登录",
                    onAction = { nav.goTab(TabDest.Mine) },
                )
            }
        }
        if (!preview && smartHint != null) {
            item(key = "smart-hint", contentType = "care") {
                Spacer(Modifier.height(Space.m))
                TodayCareCard(smartHint)
            }
        }
        // 今天没课时上面的空状态已经说清楚了，这里不再重复一张空卡。
        if (timelineRows.isNotEmpty()) {
            item(key = "today-timeline", contentType = "timeline") {
                val label = if (preview) "${formatMonthDay(selectedDate)} $weekdayLabel" else "今天的课"
                QingkeSectionTitle(text = "$label · ${timelineRows.size} 节")
                TodayTimeline(
                    customTintHex = snapshot.settings.courseTintHex,
                    courseColors = snapshot.settings.courseColors,
                    rows = timelineRows,
                )
            }
        }
        if (snapshot.hasTimetable) {
            item(key = "stats", contentType = "stats") {
                Spacer(Modifier.height(Space.m))
                StatRow(
                    items = stats,
                    onClicks = listOf(
                        { nav.goTab(TabDest.Timetable) },
                        null,
                        null,
                        if (snapshot.exams.isEmpty()) null else ({ nav.open(Route.Exams) }),
                    ),
                )
            }
        }
        if (snapshot.showsGzusHall()) {
            item(key = "gzus-hall", contentType = "brief-group") {
                val hallTodo = snapshot.hall.todos.firstOrNull()
                QingkeSectionTitle(text = if (hallTodo != null) "宿舍与待办" else "宿舍")
                val utility = snapshot.utility
                BriefGroup(
                    rows = buildList {
                        add(
                            BriefRow(
                                title = "宿舍水电",
                                // 「记得充值」那句由右侧标签表达，正文只列余量，避免一行说两遍。
                                lines = snapshot.utilityBrief().split('\n')
                                    .filter { it.isNotBlank() && !(utility.isLow() && it.endsWith("记得充值")) },
                                tag = when {
                                    !utility.isLow() -> ""
                                    utility.lowPower() -> "电量不足"
                                    else -> "水量不足"
                                },
                                tagTone = TagTone.Warning,
                                onClick = { nav.open(Route.Utility) },
                            ),
                        )
                        if (hallTodo != null) {
                            add(
                                BriefRow(
                                    title = hallTodo.title,
                                    lines = listOf(
                                        listOf(hallTodo.status.ifBlank { "办事大厅" }, hallTodo.time)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                    ),
                                    tag = if (snapshot.hall.todos.size > 1) "${snapshot.hall.todos.size} 条待办" else "",
                                    onClick = { if (hallTodo.isLeave()) nav.open(Route.Leave) else nav.open(Route.Hall) },
                                ),
                            )
                        }
                    },
                )
            }
        }
        if (snapshot.exams.isNotEmpty()) {
            item(key = "exams", contentType = "brief-group") {
                QingkeSectionTitle(text = "考试 · ${snapshot.exams.size} 场")
                val more = (sortedExams.size - 5).coerceAtLeast(0)
                BriefGroup(
                    rows = examRows,
                    footer = if (more > 0) "查看全部考试 · 还有 $more 场" else "",
                    onFooter = { nav.open(Route.Exams) },
                )
            }
        }
        if (practiceRows.isNotEmpty()) {
            item(key = "practices", contentType = "list-group") {
                QingkeSectionTitle(text = "本周实践 · ${practiceRows.size} 项")
                ListGroup(rows = practiceRows)
            }
        }
        item(key = "bottom-space", contentType = "spacer") {
            Spacer(Modifier.height(Space.l))
        }
    }
}
