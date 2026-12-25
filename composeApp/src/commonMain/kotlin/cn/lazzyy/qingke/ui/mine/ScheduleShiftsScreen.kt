package cn.lazzyy.qingke.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.lazzyy.qingke.QingkeBackHandler
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.CloudScheduleAdjust
import cn.lazzyy.qingke.data.CourseAdjustment
import cn.lazzyy.qingke.data.CourseDetail
import cn.lazzyy.qingke.data.HolidayCalendar
import cn.lazzyy.qingke.data.HolidayDay
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.applicableAdjust
import cn.lazzyy.qingke.data.canonicalPeriodLabel
import cn.lazzyy.qingke.data.chip
import cn.lazzyy.qingke.data.forDate
import cn.lazzyy.qingke.data.formatLongDate
import cn.lazzyy.qingke.data.formatMonthDay
import cn.lazzyy.qingke.data.formatShift
import cn.lazzyy.qingke.data.formatYearMonth
import cn.lazzyy.qingke.data.holidayShiftHints
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.parseIsoDate
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.data.periodText
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.resolvedScheduleShifts
import cn.lazzyy.qingke.data.shiftConflict
import cn.lazzyy.qingke.data.uniqueCourses
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.ui.components.ConfirmDialog
import cn.lazzyy.qingke.ui.components.DirectionalSymbolIcon
import cn.lazzyy.qingke.ui.components.EmptyState
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeGlassBackdrop
import cn.lazzyy.qingke.ui.components.LocalQingkeSurfaceBackdrop
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.rememberQingkeBackdrop
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeArrowPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeBasicRow
import cn.lazzyy.qingke.ui.adaptive.QingkeButton
import cn.lazzyy.qingke.ui.adaptive.QingkeDropdownPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeIconButton
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSegmentedRow
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsBlock
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeSwitchPreference
import cn.lazzyy.qingke.ui.adaptive.QingkeTextField
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ScheduleShiftsScreen(
    snapshot: AppSnapshot,
    contentPadding: PaddingValues,
    initialCourseId: String? = null,
    onAdd: (LocalDate, LocalDate) -> String?,
    onRemove: (String) -> Unit,
    onAddCourseAdjustment: (CourseAdjustment) -> String? = { null },
    onRemoveCourseAdjustment: (String) -> Unit = {},
    onToggleHolidaySkip: (Boolean) -> Unit = {},
) {
    val today = nowDateTime().date
    val school = remember(snapshot) { snapshot.resolved() }
    val allSlots = remember(snapshot.slots, snapshot.settings.customSlots) { snapshot.allSlots() }
    val courses = remember(allSlots) { uniqueCourses(allSlots).sortedBy { it.courseName } }
    val surfaceBackdrop = LocalQingkeSurfaceBackdrop.current ?: rememberQingkeBackdrop()
    val glassBackdrop = LocalQingkeGlassBackdrop.current

    var tab by remember(initialCourseId) { mutableIntStateOf(if (initialCourseId.isNullOrBlank()) 0 else 1) }

    // —— 整天调休状态 ——
    val shifts = snapshot.settings.scheduleShifts.sortedBy { it.fromDate }
    val cloud = applicableAdjust(snapshot.settings, snapshot.scheduleAdjust)
    val cloudShifts = resolvedScheduleShifts(snapshot.settings, snapshot.scheduleAdjust, today)
        .filter { shift -> shifts.none { it.id == shift.id } }
    val (offDays, makeupDays) = remember(
        snapshot.holidays,
        snapshot.settings.termStart,
        snapshot.settings.weekCount,
        snapshot.settings.currentWeek,
        allSlots,
        today,
    ) {
        holidayShiftHints(snapshot.holidays, snapshot.settings, allSlots, today)
    }
    var from by remember { mutableStateOf<LocalDate?>(null) }
    var to by remember { mutableStateOf<LocalDate?>(null) }
    var picking by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<String?>(null) }
    var justAdded by remember { mutableStateOf<String?>(null) }
    var addedText by remember { mutableStateOf("") }

    // —— 单课调课与停课状态 ——
    val adjustments = snapshot.settings.courseAdjustments.sortedBy { it.fromDate }
    val initialIdx = remember(courses, initialCourseId) {
        if (initialCourseId.isNullOrBlank()) 0
        else courses.indexOfFirst { it.courseId == initialCourseId || it.courseName == initialCourseId }.coerceAtLeast(0)
    }
    var selectedCourseIdx by remember(courses.size, initialIdx) { mutableIntStateOf(initialIdx) }
    val pickedCourse = courses.getOrNull(selectedCourseIdx)
    val coursePeriodOptions = remember(pickedCourse) {
        val uniquePeriods = pickedCourse?.slots?.map { it.period }?.distinct().orEmpty()
        listOf("" to "当天该课全部节次") + uniquePeriods.map { it to periodText(it) }
    }
    var fromPeriodIdx by remember(pickedCourse?.courseId) { mutableIntStateOf(0) }
    val selectedFromPeriod = coursePeriodOptions.getOrNull(fromPeriodIdx)?.first.orEmpty()
    val nearestCourseDate = remember(
        pickedCourse?.courseId,
        pickedCourse?.courseName,
        allSlots,
        snapshot.settings.termStart,
        snapshot.settings.currentWeek,
        snapshot.settings.weekCount,
        snapshot.settings.scheduleShifts,
        snapshot.settings.holidaySkipClasses,
        snapshot.scheduleAdjust,
        snapshot.holidays,
        today,
    ) {
        val course = pickedCourse ?: return@remember null
        findNearestCourseDate(
            allSlots = allSlots,
            settings = snapshot.settings,
            adjust = snapshot.scheduleAdjust,
            holidays = snapshot.holidays,
            today = today,
            course = course,
        )
    }
    var singleFromDate by remember(pickedCourse?.courseId, pickedCourse?.courseName, nearestCourseDate) {
        mutableStateOf<LocalDate?>(nearestCourseDate)
    }
    val singleFromHasClass = remember(
        singleFromDate,
        pickedCourse?.courseId,
        pickedCourse?.courseName,
        selectedFromPeriod,
        allSlots,
        snapshot.settings.termStart,
        snapshot.settings.currentWeek,
        snapshot.settings.weekCount,
        snapshot.settings.scheduleShifts,
        snapshot.settings.holidaySkipClasses,
        snapshot.scheduleAdjust,
        snapshot.holidays,
        today,
    ) {
        val course = pickedCourse ?: return@remember false
        val date = singleFromDate ?: return@remember false
        hasCourseScheduledOn(
            allSlots = allSlots,
            settings = snapshot.settings,
            adjust = snapshot.scheduleAdjust,
            holidays = snapshot.holidays,
            today = today,
            courseId = course.courseId,
            courseName = course.courseName,
            date = date,
            fromPeriod = selectedFromPeriod,
        )
    }
    var singleCancelled by remember { mutableStateOf(false) }
    var singleToDate by remember { mutableStateOf<LocalDate?>(null) }
    val targetPeriodOptions = remember(school.periodBlocks) {
        val base = school.periodBlocks.map { it.label }
            .ifEmpty { listOf("1-2", "3-4", "5-6", "7-8", "9-10", "11-12", "13-14", "15-16") }
        (listOf("0") + base).distinct()
    }
    val defaultTargetPeriodIdx = remember(targetPeriodOptions, pickedCourse) {
        val preferred = pickedCourse?.slots?.firstOrNull()?.period
            ?.let { p -> targetPeriodOptions.indexOfFirst { it == p } }
            ?.takeIf { it >= 0 }
        preferred ?: targetPeriodOptions.indexOfFirst { it != "0" }.coerceAtLeast(0)
    }
    var targetPeriodIdx by remember(targetPeriodOptions, pickedCourse?.courseId) {
        mutableIntStateOf(defaultTargetPeriodIdx)
    }
    val roomState = remember { TextFieldState() }
    var singlePicking by remember { mutableStateOf<String?>(null) }
    var singleError by remember { mutableStateOf<String?>(null) }
    var singleSuccess by remember { mutableStateOf("") }
    var removingSingle by remember { mutableStateOf<String?>(null) }

    val hasOpenPicker = (tab == 0 && picking != null) || (tab == 1 && singlePicking != null)
    QingkeBackHandler(enabled = hasOpenPicker) {
        if (tab == 0) picking = null else singlePicking = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(bottom = Space.xl),
    ) {
        Spacer(Modifier.height(Space.s))
        QingkeSettingsCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        ) {
            QingkeSwitchPreference(
                title = "法定节假日自动停课",
                summary = "放假日自动跳过常规课程，已设定的整天调休与单课调课依然生效",
                checked = snapshot.settings.holidaySkipClasses,
                onCheckedChange = onToggleHolidaySkip,
            )
        }

        Spacer(Modifier.height(Space.m))
        QingkeSegmentedRow(
            tabs = listOf("整天调休", "单课调课与停课"),
            selectedIndex = tab,
            onSelect = {
                tab = it
                picking = null
                singlePicking = null
            },
            backdrop = surfaceBackdrop,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Inset.page),
        )

        if (tab == 0) {
            if (cloud.offs.isNotEmpty() || cloudShifts.isNotEmpty()) {
                QingkeSectionTitle(text = cloud.title.ifBlank { "云端调休" })
                QingkeSettingsCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                ) {
                    cloud.offs.groupBy { it.name.ifBlank { "放假" } }.forEach { (name, days) ->
                        val dates = days.mapNotNull { parseIsoDate(it.date) }.sorted()
                        val span = when {
                            dates.isEmpty() -> ""
                            dates.size == 1 -> formatMonthDay(dates.first())
                            else -> "${formatMonthDay(dates.first())}–${formatMonthDay(dates.last())}"
                        }
                        QingkeBasicRow(title = name, summary = if (span.isBlank()) "放假没课" else "$span · 放假没课")
                    }
                    cloudShifts.forEach { shift ->
                        val rule = cloud.shifts.firstOrNull { it.id == shift.id }
                        QingkeBasicRow(
                            title = formatShift(shift),
                            summary = rule?.name?.ifBlank { "云端补课" } ?: "云端补课",
                        )
                    }
                }
            }
            QingkeSectionTitle(text = if (shifts.isEmpty()) "已有整天调休" else "已有整天调休 · ${shifts.size} 条")
            if (shifts.isEmpty()) {
                EmptyState(
                    title = "暂无整天调休",
                    detail = "在下方选择原上课日与补课日期添加，适用于法定节假日整天对调",
                )
            } else {
                QingkeSettingsCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                ) {
                    shifts.forEach { shift ->
                        QingkeArrowPreference(
                            title = formatShift(shift),
                            summary = "点按删除",
                            endActions = {
                                if (justAdded == "${shift.fromDate}>${shift.toDate}") StatusTag("刚添加", color = Tone.success())
                            },
                            onClick = { removing = shift.id },
                        )
                    }
                }
            }
            if (offDays.isNotEmpty() || makeupDays.isNotEmpty()) {
                QingkeSectionTitle(text = "节假日参考")
                if (offDays.isNotEmpty()) {
                    HolidayHintCard("放假的工作日，常当作原上课日", offDays) { date ->
                        from = date
                        picking = null
                        error = null
                    }
                }
                if (makeupDays.isNotEmpty()) {
                    if (offDays.isNotEmpty()) Spacer(Modifier.height(Space.s))
                    HolidayHintCard("补班日，常当作调到哪天", makeupDays) { date ->
                        to = date
                        picking = null
                        error = null
                    }
                }
            }
            QingkeSectionTitle(text = "添加整天调休")
            QingkeSettingsCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            ) {
                QingkeArrowPreference(
                    title = "原上课日",
                    summary = from?.let { formatLongDate(it) } ?: "选择日期",
                    onClick = { picking = if (picking == "from") null else "from" },
                )
                ExpandPanel(visible = picking == "from") {
                    QingkeSettingsBlock {
                        ShiftDayPicker(
                            initial = from ?: today,
                            onPick = { date ->
                                from = date
                                picking = null
                                error = null
                            },
                            embedded = true,
                        )
                    }
                }
                QingkeArrowPreference(
                    title = "调到哪天",
                    summary = to?.let { formatLongDate(it) } ?: "选择日期",
                    onClick = { picking = if (picking == "to") null else "to" },
                )
                ExpandPanel(visible = picking == "to") {
                    QingkeSettingsBlock {
                        ShiftDayPicker(
                            initial = to ?: today,
                            onPick = { date ->
                                to = date
                                picking = null
                                error = null
                            },
                            embedded = true,
                        )
                    }
                }
            }
            val status = error
            if (!status.isNullOrBlank()) {
                Spacer(Modifier.height(Space.s))
                Text(
                    status,
                    modifier = Modifier.padding(horizontal = Inset.page),
                    color = Tone.danger(),
                    style = MiuixTheme.textStyles.footnote1,
                )
            } else if (addedText.isNotBlank() && from == null && to == null) {
                Spacer(Modifier.height(Space.s))
                Text(
                    addedText,
                    modifier = Modifier.padding(horizontal = Inset.page),
                    color = Tone.success(),
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            Spacer(Modifier.height(Space.m))
            QingkeButton(
                onClick = {
                    val src = from
                    val dest = to
                    if (src == null || dest == null) {
                        error = "原上课日和调到哪天都要选"
                        return@QingkeButton
                    }
                    val conflict = snapshot.settings.shiftConflict(src, dest, snapshot.scheduleAdjust, today)
                    if (conflict != null) {
                        error = conflict
                        return@QingkeButton
                    }
                    error = onAdd(src, dest)
                    if (error == null) {
                        justAdded = "$src>$dest"
                        addedText = "已添加：${formatLongDate(src)} 的课调到 ${formatLongDate(dest)}"
                        from = null
                        to = null
                        picking = null
                    } else {
                        addedText = ""
                    }
                },
                enabled = from != null && to != null,
                primary = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                minHeight = 44.dp,
            ) { Text("保存整天调休", color = LocalContentColor.current) }
        } else {
            // —— 单课调课与停课 ——
            QingkeSectionTitle(text = if (adjustments.isEmpty()) "已有单课调整" else "已有单课调整 · ${adjustments.size} 条")
            if (adjustments.isEmpty()) {
                EmptyState(
                    title = "暂无单课调课或停课",
                    detail = "老师临时通知某节课停课、改期或换教室时，可在这里精准微调单节课",
                )
            } else {
                QingkeSettingsCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                ) {
                    adjustments.forEach { item ->
                        QingkeArrowPreference(
                            title = item.courseName.ifBlank { item.courseId.ifBlank { "课程调整" } },
                            summary = formatCourseAdjustment(item),
                            endActions = {
                                StatusTag(
                                    text = if (item.cancelled) "停课" else "调课",
                                    color = if (item.cancelled) Tone.danger() else Tone.warning(),
                                )
                            },
                            onClick = { removingSingle = item.id },
                        )
                    }
                }
            }

            QingkeSectionTitle(text = "新增单课调课 / 停课")
            if (courses.isEmpty()) {
                EmptyState(
                    title = "当前还没有课程",
                    detail = "同步课表或添加自定义课程后，即可对单门课设置临时停课或改期",
                )
            } else {
                QingkeSettingsCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                ) {
                    QingkeDropdownPreference(
                        title = "选择课程",
                        items = courses.map { it.courseName.ifBlank { it.courseId } },
                        selectedIndex = selectedCourseIdx.coerceIn(0, courses.lastIndex),
                        backdrop = glassBackdrop,
                        onSelectedIndexChange = {
                            selectedCourseIdx = it
                            fromPeriodIdx = 0
                            singleError = null
                        },
                    )
                    QingkeArrowPreference(
                        title = "原上课日期",
                        summary = when (val d = singleFromDate) {
                            null -> "选择日期"
                            else -> if (pickedCourse != null && !singleFromHasClass) {
                                "${formatLongDate(d)}（当天无该课）"
                            } else {
                                formatLongDate(d)
                            }
                        },
                        onClick = { singlePicking = if (singlePicking == "from") null else "from" },
                    )
                    ExpandPanel(visible = singlePicking == "from") {
                        QingkeSettingsBlock {
                            ShiftDayPicker(
                                initial = singleFromDate ?: today,
                                onPick = { date ->
                                    singleFromDate = date
                                    singlePicking = null
                                    singleError = null
                                },
                                embedded = true,
                            )
                        }
                    }
                    if (coursePeriodOptions.size > 1) {
                        QingkeDropdownPreference(
                            title = "原节次范围",
                            items = coursePeriodOptions.map { it.second },
                            selectedIndex = fromPeriodIdx.coerceIn(0, coursePeriodOptions.lastIndex),
                            backdrop = glassBackdrop,
                            onSelectedIndexChange = {
                                fromPeriodIdx = it
                                singleError = null
                            },
                        )
                    }
                    QingkeSwitchPreference(
                        title = "该节临时停课",
                        summary = if (singleCancelled) "仅跳过原日期该门课，不另行补课" else "关闭后可指定改期日期、目标节次与新教室",
                        checked = singleCancelled,
                        onCheckedChange = {
                            singleCancelled = it
                            singleError = null
                        },
                    )
                    ExpandPanel(visible = !singleCancelled) {
                        val uiMode = QingkeAdaptiveTheme.mode
                        val palette = QingkeAdaptiveTheme.palette
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
                        ) {
                            QingkeArrowPreference(
                                title = "改到哪一天",
                                summary = singleToDate?.let { formatLongDate(it) } ?: "选择目标日期",
                                onClick = { singlePicking = if (singlePicking == "to") null else "to" },
                            )
                            ExpandPanel(visible = singlePicking == "to") {
                                QingkeSettingsBlock {
                                    ShiftDayPicker(
                                        initial = singleToDate ?: singleFromDate ?: today,
                                        onPick = { date ->
                                            singleToDate = date
                                            singlePicking = null
                                            singleError = null
                                        },
                                        embedded = true,
                                    )
                                }
                            }
                            if (uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeDropdownPreference(
                                title = "目标节次",
                                items = targetPeriodOptions.map { periodText(it) },
                                selectedIndex = targetPeriodIdx.coerceIn(0, targetPeriodOptions.lastIndex),
                                backdrop = glassBackdrop,
                                onSelectedIndexChange = { targetPeriodIdx = it },
                            )
                            if (uiMode == QingkeUiMode.Glasmio) {
                                HairlineDivider(startIndent = Inset.page, color = palette.separator)
                            }
                            QingkeSettingsBlock(insideMargin = PaddingValues(horizontal = Inset.page, vertical = Space.s)) {
                                QingkeTextField(
                                    state = roomState,
                                    label = "新教室（留空则沿用原教室）",
                                    inputTransformation = InputTransformation.maxLengthTrim(40),
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                if (!singleError.isNullOrBlank()) {
                    Spacer(Modifier.height(Space.s))
                    Text(
                        singleError.orEmpty(),
                        modifier = Modifier.padding(horizontal = Inset.page),
                        color = Tone.danger(),
                        style = MiuixTheme.textStyles.footnote1,
                    )
                } else if (pickedCourse != null && singleFromDate == null) {
                    Spacer(Modifier.height(Space.s))
                    Text(
                        "近期未找到「${pickedCourse.courseName}」的排课，请手动选择原上课日期",
                        modifier = Modifier.padding(horizontal = Inset.page),
                        color = Tone.muted(),
                        style = MiuixTheme.textStyles.footnote1,
                    )
                } else if (pickedCourse != null && singleFromDate != null && !singleFromHasClass) {
                    Spacer(Modifier.height(Space.s))
                    val suggest = nearestCourseDate?.let { "，最近有课日为 ${formatLongDate(it)}" }.orEmpty()
                    Text(
                        "所选原日期没有「${pickedCourse.courseName}」${selectedFromPeriod.takeIf { it.isNotBlank() }?.let { " ${periodText(it)}" }.orEmpty()}的课$suggest",
                        modifier = Modifier.padding(horizontal = Inset.page),
                        color = Tone.warning(),
                        style = MiuixTheme.textStyles.footnote1,
                    )
                } else if (singleSuccess.isNotBlank()) {
                    Spacer(Modifier.height(Space.s))
                    Text(
                        singleSuccess,
                        modifier = Modifier.padding(horizontal = Inset.page),
                        color = Tone.success(),
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }

                Spacer(Modifier.height(Space.m))
                QingkeButton(
                    onClick = {
                        val course = pickedCourse ?: return@QingkeButton
                        val srcDate = singleFromDate
                        if (srcDate == null) {
                            singleError = "请选择原上课日期"
                            return@QingkeButton
                        }
                        val destDate = singleToDate
                        if (!singleCancelled && destDate == null) {
                            singleError = "请选择改期后的目标日期，或勾选「该节临时停课」"
                            return@QingkeButton
                        }
                        val fromPeriod = selectedFromPeriod
                        if (!singleFromHasClass) {
                            singleError = if (fromPeriod.isBlank()) {
                                "${formatMonthDay(srcDate)} 没有「${course.courseName}」的课，请重新选择原上课日期"
                            } else {
                                "${formatMonthDay(srcDate)} 没有「${course.courseName}」${periodText(fromPeriod)}的课，请核对原上课日期或节次"
                            }
                            return@QingkeButton
                        }
                        val conflict = courseAdjustmentConflict(
                            existing = snapshot.settings.courseAdjustments,
                            courseId = course.courseId,
                            courseName = course.courseName,
                            fromDate = srcDate,
                            fromPeriod = fromPeriod,
                        )
                        if (conflict != null) {
                            singleError = conflict
                            return@QingkeButton
                        }
                        val toPeriod = if (singleCancelled) "" else targetPeriodOptions.getOrElse(targetPeriodIdx) { "1-2" }
                        val toRoom = if (singleCancelled) "" else roomState.text.toString().trim()
                        if (!singleCancelled &&
                            destDate == srcDate &&
                            toRoom.isBlank() &&
                            fromPeriod.isNotBlank() &&
                            canonicalPeriodLabel(toPeriod) == canonicalPeriodLabel(fromPeriod)
                        ) {
                            singleError = "目标日期、节次和教室与原课一致，无需调课"
                            return@QingkeButton
                        }
                        val id = "adj-${course.courseId.ifBlank { course.courseName }}-$srcDate-${fromPeriod.ifBlank { "all" }}-${if (singleCancelled) "off" else "${destDate}_$toPeriod"}"
                        val err = onAddCourseAdjustment(
                            CourseAdjustment(
                                id = id,
                                courseId = course.courseId,
                                courseName = course.courseName,
                                fromDate = srcDate.toString(),
                                fromPeriod = fromPeriod,
                                cancelled = singleCancelled,
                                toDate = if (singleCancelled) "" else destDate.toString(),
                                toPeriod = toPeriod,
                                toRoom = toRoom,
                            ),
                        )
                        if (err != null) {
                            singleError = err
                            singleSuccess = ""
                        } else {
                            singleError = null
                            singleSuccess = if (singleCancelled) {
                                "已记录：${course.courseName} 在 ${formatMonthDay(srcDate)} 停课"
                            } else {
                                "已记录：${course.courseName} 调至 ${formatMonthDay(destDate!!)} ${periodText(toPeriod)}"
                            }
                            singleToDate = null
                            roomState.setTextAndPlaceCursorAtEnd("")
                        }
                    },
                    enabled = singleFromDate != null && (singleCancelled || singleToDate != null),
                    primary = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                    minHeight = 44.dp,
                ) { Text(if (singleCancelled) "保存停课记录" else "保存单课调课", color = LocalContentColor.current) }
            }
        }
    }

    val target = shifts.firstOrNull { it.id == removing }
    if (target != null) {
        ConfirmDialog(
            title = "删除这条整天调休？",
            message = "${formatShift(target)}\n删除后课表不再按这条调休排。",
            confirmText = "删除",
            onConfirm = {
                if (justAdded == "${target.fromDate}>${target.toDate}") justAdded = null
                onRemove(target.id)
            },
            onDismiss = { removing = null },
            destructive = true,
        )
    }

    val singleTarget = adjustments.firstOrNull { it.id == removingSingle }
    if (singleTarget != null) {
        ConfirmDialog(
            title = "删除这条单课调整？",
            message = "${singleTarget.courseName}\n${formatCourseAdjustment(singleTarget)}",
            confirmText = "删除",
            onConfirm = { onRemoveCourseAdjustment(singleTarget.id) },
            onDismiss = { removingSingle = null },
            destructive = true,
        )
    }
}

private fun matchesCourseTarget(
    slot: LessonSlot,
    courseId: String,
    courseName: String,
    fromPeriod: String,
): Boolean {
    val sameCourse = (courseId.isNotBlank() && slot.courseId == courseId) ||
        (courseName.isNotBlank() && slot.courseName == courseName)
    if (!sameCourse) return false
    val targetPeriod = fromPeriod.trim()
    return targetPeriod.isEmpty() ||
        slot.period == targetPeriod ||
        canonicalPeriodLabel(slot.period) == canonicalPeriodLabel(targetPeriod)
}

private fun hasCourseScheduledOn(
    allSlots: List<LessonSlot>,
    settings: AppSettings,
    adjust: CloudScheduleAdjust,
    holidays: HolidayCalendar,
    today: LocalDate,
    courseId: String,
    courseName: String,
    date: LocalDate,
    fromPeriod: String,
): Boolean {
    val baseSettings = settings.copy(courseAdjustments = emptyList())
    return allSlots.forDate(date, baseSettings, today, adjust, holidays)
        .any { matchesCourseTarget(it, courseId, courseName, fromPeriod) }
}

private fun findNearestCourseDate(
    allSlots: List<LessonSlot>,
    settings: AppSettings,
    adjust: CloudScheduleAdjust,
    holidays: HolidayCalendar,
    today: LocalDate,
    course: CourseDetail,
): LocalDate? {
    val baseSettings = settings.copy(courseAdjustments = emptyList())
    fun hasOn(date: LocalDate): Boolean =
        allSlots.forDate(date, baseSettings, today, adjust, holidays)
            .any { matchesCourseTarget(it, course.courseId, course.courseName, "") }
    if (hasOn(today)) return today
    for (offset in 1..140) {
        val next = today.plus(DatePeriod(days = offset))
        if (hasOn(next)) return next
    }
    for (offset in 1..140) {
        val prev = today.minus(DatePeriod(days = offset))
        if (hasOn(prev)) return prev
    }
    return null
}

internal fun courseAdjustmentConflict(
    existing: List<CourseAdjustment>,
    courseId: String,
    courseName: String,
    fromDate: LocalDate,
    fromPeriod: String,
): String? {
    val srcIso = fromDate.toString()
    val newCanon = fromPeriod.trim().takeIf { it.isNotBlank() }?.let(::canonicalPeriodLabel).orEmpty()
    val newSpan = newCanon.takeIf { it.isNotBlank() }?.let(::parsePeriodSpan)
    val hit = existing.firstOrNull { item ->
        val sameCourse = (courseId.isNotBlank() && item.courseId == courseId) ||
            (courseName.isNotBlank() && item.courseName == courseName)
        if (!sameCourse || item.fromDate != srcIso) return@firstOrNull false
        val oldCanon = item.fromPeriod.trim().takeIf { it.isNotBlank() }?.let(::canonicalPeriodLabel).orEmpty()
        if (oldCanon.isEmpty() || newCanon.isEmpty() || oldCanon == newCanon) return@firstOrNull true
        val oldSpan = parsePeriodSpan(oldCanon)
        oldSpan != null && newSpan != null && maxOf(oldSpan.start, newSpan.start) <= minOf(oldSpan.end, newSpan.end)
    } ?: return null
    val action = if (hit.cancelled) "停课" else "调课"
    return "${formatMonthDay(fromDate)} 该门课已有${action}记录，请先删除旧记录再重新设置"
}

private fun formatCourseAdjustment(item: CourseAdjustment): String {
    val from = parseIsoDate(item.fromDate)?.let { formatMonthDay(it) } ?: item.fromDate
    val fromP = item.fromPeriod.trim().takeIf { it.isNotBlank() }?.let { " ${periodText(it)}" }.orEmpty()
    if (item.cancelled) return "$from$fromP · 临时停课"
    val to = parseIsoDate(item.toDate)?.let { formatMonthDay(it) } ?: item.toDate
    val toP = item.toPeriod.trim().takeIf { it.isNotBlank() }?.let { " ${periodText(it)}" }.orEmpty()
    val room = item.toRoom.trim().takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    return "$from$fromP → $to$toP$room"
}

@Composable
private fun HolidayHintCard(
    title: String,
    days: List<HolidayDay>,
    onPick: (LocalDate) -> Unit,
) {
    QingkeSettingsCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
    ) {
        days.forEach { day ->
            val date = parseIsoDate(day.date) ?: return@forEach
            QingkeArrowPreference(
                title = "${formatMonthDay(date)} 周${WeekdayNames.getOrElse(weekdayIndex(date) - 1) { "?" }} · ${day.chip()}",
                summary = title,
                onClick = { onPick(date) },
            )
        }
    }
}

@Composable
private fun ShiftDayPicker(
    initial: LocalDate,
    onPick: (LocalDate) -> Unit,
    embedded: Boolean = false,
) {
    var month by remember(initial) { mutableStateOf(LocalDate(initial.year, initial.monthNumber, 1)) }
    var selected by remember(initial) { mutableStateOf(initial) }
    val today = nowDateTime().date
    val first = LocalDate(month.year, month.monthNumber, 1)
    val lead = weekdayIndex(first) - 1
    val daysInMonth = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
    val total = ((lead + daysInMonth + 6) / 7) * 7
    val gridStart = first.minus(DatePeriod(days = lead))
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val muted = Tone.muted()
            QingkeIconButton(onClick = { month = month.minus(DatePeriod(months = 1)) }) {
                DirectionalSymbolIcon(
                    symbol = MiuixIcons.Symbol.ChevronBackward,
                    contentDescription = "上一月",
                    tint = muted,
                )
            }
            Text(
                formatYearMonth(month),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onBackground,
            )
            QingkeIconButton(onClick = { month = month.plus(DatePeriod(months = 1)) }) {
                DirectionalSymbolIcon(
                    symbol = MiuixIcons.Symbol.ChevronForward,
                    contentDescription = "下一月",
                    tint = muted,
                )
            }
        }
        Spacer(Modifier.height(Space.s))
        Row(Modifier.fillMaxWidth()) {
            WeekdayNames.forEach { name ->
                Text(
                    name,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Tone.muted(),
                )
            }
        }
        Spacer(Modifier.height(Space.xs))
        for (row in 0 until total / 7) {
            Row(Modifier.fillMaxWidth().height(44.dp)) {
                for (col in 0..6) {
                    val date = gridStart.plus(DatePeriod(days = row * 7 + col))
                    val inMonth = date.monthNumber == month.monthNumber
                    val isSelected = date == selected
                    val isToday = date == today
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { selected = date },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> MiuixTheme.colorScheme.primary
                                        isToday -> MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    isSelected -> MiuixTheme.colorScheme.onPrimary
                                    isToday -> MiuixTheme.colorScheme.primary
                                    !inMonth -> Tone.muted().copy(alpha = 0.4f)
                                    else -> MiuixTheme.colorScheme.onBackground
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.m))
        QingkeButton(
            onClick = { onPick(selected) },
            primary = true,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 44.dp,
        ) { Text("用 ${formatLongDate(selected)}", color = LocalContentColor.current) }
    }
    if (embedded) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.m, vertical = Space.m)) {
            body()
        }
    } else {
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.m),
        ) {
            body()
        }
    }
}
