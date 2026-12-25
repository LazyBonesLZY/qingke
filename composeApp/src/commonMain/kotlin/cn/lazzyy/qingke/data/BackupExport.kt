package cn.lazzyy.qingke.data

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

const val BACKUP_FORMAT_VERSION = 1

private val backupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

/**
 * 青课本地备份格式 v1。
 * 严禁包含密码、Cookie、登录态、自动选课凭据或设备私有 URI，
 * 可安全跨设备、跨包名迁移课表与个人偏好。
 */
@Serializable
data class QingkeBackupV1(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val exportedAt: Long = 0L,
    val appVersion: String = APP_VERSION_NAME,
    val schoolId: String = School.Default.id,
    val profile: StudentProfile = StudentProfile(),
    val slots: List<LessonSlot> = emptyList(),
    val practices: List<PracticeCourse> = emptyList(),
    val settings: BackupSettings = BackupSettings(),
)

@Serializable
data class BackupSettings(
    val yearCode: String = defaultZfYearCode(),
    val termCode: String = defaultZfTermCode(),
    val manualTermSync: Boolean = false,
    val currentWeek: Int = 1,
    val termStart: String = "",
    val weekCount: Int = 0,
    val customSlots: List<LessonSlot> = emptyList(),
    val courseAliases: Map<String, String> = emptyMap(),
    val roomAliases: Map<String, String> = emptyMap(),
    val courseColors: Map<String, String> = emptyMap(),
    val courseNotes: Map<String, String> = emptyMap(),
    val periodTimeOverrides: Map<String, String> = emptyMap(),
    val scheduleShifts: List<ScheduleShift> = emptyList(),
    val courseAdjustments: List<CourseAdjustment> = emptyList(),
    val holidaySkipClasses: Boolean = false,
    val autoPullScheduleAdjust: Boolean = true,
    val themeMode: String = THEME_SYSTEM,
    val uiMode: String = UI_MODE_MIUIX,
    val miuixStyle: String = MIUIX_STYLE_OS4,
    val useMonet: Boolean = false,
    val blurEnabled: Boolean = true,
    val floatingBottomBar: Boolean = true,
    val visibleTabs: List<String> = emptyList(),
    val defaultTab: String = "Today",
    val bottomBarShowLabels: Boolean = true,
    val compactTimetable: Boolean = true,
    val useCourseAbbreviations: Boolean = false,
    val showWeekend: Boolean = false,
    val smartWeekend: Boolean = true,
    val showNonCurrentWeekCourses: Boolean = false,
    val showTimetableGridLines: Boolean = false,
    val showPeriodDividers: Boolean = true,
    val courseTintHex: String = "",
    val courseTintAlpha: Float = 1f,
    val courseInkMode: String = "auto",
    val courseInkHex: String = "",
    val courseCornerRadius: Float = 8f,
    val courseCardStyle: String = COURSE_STYLE_FROSTED,
    val wallpaperBlur: Float = 0f,
    val wallpaperDim: Float = 0.20f,
    val pullToRefreshEnabled: Boolean = false,
    val uiScale: Float = 1f,
    val remindBeforeClass: Boolean = true,
    val remindLeadMinutes: Int = DefaultRemindLeadMinutes,
    val liveCountdownEnabled: Boolean = true,
    val liveStyleMode: String = LIVE_STYLE_AUTO,
    val liveChipMode: String = LIVE_CHIP_COUNTDOWN,
    val liveDuringClass: Boolean = true,
    val liveDuringClassLeadMinutes: Int = 0,
    val classQuietEnabled: Boolean = false,
    val classQuietMode: String = QUIET_MODE_SILENT,
    val classQuietDnd: Boolean = false,
    val classQuietTotalDnd: Boolean = false,
    val classQuietMuteMedia: Boolean = false,
    val tomorrowReminderEnabled: Boolean = false,
    val dailyCareEnabled: Boolean = true,
    val careToneMode: String = CARE_TONE_FUN,
    val customJwxt: CustomJwxt = CustomJwxt(),
)

data class BackupPreview(
    val backup: QingkeBackupV1,
    val schoolLabel: String,
    val courseCount: Int,
    val slotCount: Int,
    val customSlotCount: Int,
    val practiceCount: Int,
    val shiftCount: Int,
    val exportedDateText: String,
)

data class IcsExportResult(
    val content: String,
    val eventCount: Int,
    val weekCount: Int,
)

fun AppSnapshot.toBackupV1(nowMillis: Long = Clock.System.now().toEpochMilliseconds()): QingkeBackupV1 =
    QingkeBackupV1(
        formatVersion = BACKUP_FORMAT_VERSION,
        exportedAt = nowMillis,
        appVersion = APP_VERSION_NAME,
        schoolId = settings.schoolId,
        // 不导出门户内部 studentKey，仅保留展示用学籍与节次作息。
        profile = profile.copy(studentKey = ""),
        slots = slots,
        practices = practices,
        settings = BackupSettings(
            yearCode = settings.yearCode,
            termCode = settings.termCode,
            manualTermSync = settings.manualTermSync,
            currentWeek = settings.currentWeek,
            termStart = settings.termStart,
            weekCount = settings.weekCount,
            customSlots = settings.customSlots,
            courseAliases = settings.courseAliases,
            roomAliases = settings.roomAliases,
            courseColors = settings.courseColors,
            courseNotes = settings.courseNotes,
            periodTimeOverrides = settings.periodTimeOverrides,
            scheduleShifts = settings.scheduleShifts,
            courseAdjustments = settings.courseAdjustments,
            holidaySkipClasses = settings.holidaySkipClasses,
            autoPullScheduleAdjust = settings.autoPullScheduleAdjust,
            themeMode = settings.resolvedThemeMode(),
            uiMode = settings.resolvedUiMode(),
            miuixStyle = settings.resolvedMiuixStyle(),
            useMonet = settings.useMonet,
            blurEnabled = settings.blurEnabled,
            floatingBottomBar = settings.floatingBottomBar,
            visibleTabs = settings.visibleTabs,
            defaultTab = settings.defaultTab,
            bottomBarShowLabels = settings.bottomBarShowLabels,
            compactTimetable = settings.compactTimetable,
            useCourseAbbreviations = settings.useCourseAbbreviations,
            showWeekend = settings.showWeekend,
            smartWeekend = settings.smartWeekend,
            showNonCurrentWeekCourses = settings.showNonCurrentWeekCourses,
            showTimetableGridLines = settings.showTimetableGridLines,
            showPeriodDividers = settings.showPeriodDividers,
            courseTintHex = settings.courseTintHex,
            courseTintAlpha = settings.courseTintAlpha.coerceIn(0.2f, 1f),
            courseInkMode = settings.courseInkMode,
            courseInkHex = settings.courseInkHex,
            courseCornerRadius = settings.resolvedCourseCornerRadius(),
            courseCardStyle = settings.resolvedCourseCardStyle(),
            wallpaperBlur = settings.wallpaperBlur.coerceIn(0f, 24f),
            wallpaperDim = settings.wallpaperDim.coerceIn(0f, 0.6f),
            pullToRefreshEnabled = settings.pullToRefreshEnabled,
            uiScale = settings.uiScale.coerceIn(0.7f, 1.4f),
            remindBeforeClass = settings.remindBeforeClass,
            remindLeadMinutes = settings.resolvedRemindLead(),
            liveCountdownEnabled = settings.liveCountdownEnabled,
            liveStyleMode = settings.resolvedLiveStyleMode(),
            liveChipMode = settings.resolvedLiveChipMode(),
            liveDuringClass = settings.liveDuringClass,
            liveDuringClassLeadMinutes = settings.liveDuringClassLeadMinutes.coerceAtLeast(0),
            classQuietEnabled = settings.classQuietEnabled,
            classQuietMode = settings.resolvedClassQuietMode(),
            classQuietDnd = settings.classQuietDnd,
            classQuietTotalDnd = settings.classQuietTotalDnd,
            classQuietMuteMedia = settings.classQuietMuteMedia,
            tomorrowReminderEnabled = settings.tomorrowReminderEnabled,
            dailyCareEnabled = settings.dailyCareEnabled,
            careToneMode = settings.resolvedCareToneMode(),
            customJwxt = settings.customJwxt,
        ),
    )

fun exportBackupJson(
    snapshot: AppSnapshot,
    nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
): String = backupJson.encodeToString(QingkeBackupV1.serializer(), snapshot.toBackupV1(nowMillis))

fun parseBackupJson(raw: String): Result<BackupPreview> = runCatching {
    val text = raw.trim()
    require(text.isNotEmpty()) { "备份文件为空" }
    val root = backupJson.parseToJsonElement(text) as? JsonObject ?: error("不是有效的青课备份文件")
    val backup = if ("formatVersion" in root) {
        val decoded = backupJson.decodeFromString(QingkeBackupV1.serializer(), text)
        require(decoded.formatVersion in 1..BACKUP_FORMAT_VERSION) {
            "不支持的备份版本（v${decoded.formatVersion}），请先更新青课"
        }
        decoded
    } else if ("settings" in root || "slots" in root) {
        // 兼容直接导入旧版 qingke-snapshot.json，转换时自动丢弃会话与敏感字段。
        val legacy = backupJson.decodeFromString(AppSnapshot.serializer(), text)
        legacy.toBackupV1(nowMillis = legacy.session.lastSyncAt)
    } else {
        error("不是有效的青课备份文件")
    }
    val school = School.entries.firstOrNull { it.id == backup.schoolId }
    val dateText = if (backup.exportedAt > 0L) {
        val dt = Instant.fromEpochMilliseconds(backup.exportedAt).toLocalDateTime(APP_TIME_ZONE)
        "${dt.date} ${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
    } else {
        ""
    }
    val label = if (school == School.Custom && backup.settings.customJwxt.name.isNotBlank()) {
        backup.settings.customJwxt.name.trim()
    } else {
        school?.label ?: backup.schoolId.ifBlank { School.Default.label }
    }
    BackupPreview(
        backup = backup,
        schoolLabel = label,
        courseCount = uniqueCourses(backup.slots).size,
        slotCount = backup.slots.size,
        customSlotCount = backup.settings.customSlots.size,
        practiceCount = backup.practices.size,
        shiftCount = backup.settings.scheduleShifts.size + backup.settings.courseAdjustments.size,
        exportedDateText = dateText,
    )
}

fun applyBackup(
    current: AppSnapshot,
    backup: QingkeBackupV1,
    resetSession: Boolean = false,
): AppSnapshot {
    val bs = backup.settings
    val validSchoolId = School.entries.firstOrNull { it.id == backup.schoolId }?.id ?: current.settings.schoolId
    val schoolChanged = validSchoolId != current.settings.schoolId
    val currentStudent = current.session.studentId.trim().ifBlank { current.profile.studentId.trim() }
    val backupStudent = backup.profile.studentId.trim()
    val accountChanged = currentStudent.isNotBlank() && backupStudent.isNotBlank() && currentStudent != backupStudent
    val customPortalChanged = validSchoolId == School.Custom.id &&
        bs.customJwxt != CustomJwxt() &&
        (bs.customJwxt.originClean() != current.settings.customJwxt.originClean() ||
            bs.customJwxt.normalizedKind() != current.settings.customJwxt.normalizedKind())
    val effectiveReset = resetSession || schoolChanged || accountChanged || customPortalChanged
    val mergedProfile = backup.profile.copy(
        studentKey = if (effectiveReset) "" else current.profile.studentKey,
    )
    val nextCustomJwxt = if (validSchoolId == School.Custom.id || bs.customJwxt != CustomJwxt()) {
        bs.customJwxt
    } else {
        current.settings.customJwxt
    }
    val nextSettings = current.settings.copy(
        schoolId = validSchoolId,
        customJwxt = nextCustomJwxt,
        yearCode = bs.yearCode,
        termCode = bs.termCode,
        manualTermSync = bs.manualTermSync,
        currentWeek = bs.currentWeek.coerceIn(1, 40),
        termStart = bs.termStart,
        weekCount = bs.weekCount.coerceIn(0, 40),
        customSlots = bs.customSlots,
        courseAliases = bs.courseAliases,
        roomAliases = bs.roomAliases,
        courseColors = bs.courseColors,
        courseNotes = bs.courseNotes,
        periodTimeOverrides = bs.periodTimeOverrides,
        scheduleShifts = bs.scheduleShifts,
        courseAdjustments = bs.courseAdjustments,
        holidaySkipClasses = bs.holidaySkipClasses,
        autoPullScheduleAdjust = bs.autoPullScheduleAdjust,
        themeMode = when (bs.themeMode) {
            THEME_LIGHT, THEME_DARK -> bs.themeMode
            else -> THEME_SYSTEM
        },
        uiMode = when (bs.uiMode.trim().lowercase()) {
            UI_MODE_GLASMIO -> UI_MODE_GLASMIO
            UI_MODE_FLUENT -> UI_MODE_FLUENT
            UI_MODE_MATERIAL -> UI_MODE_MATERIAL
            else -> UI_MODE_MIUIX
        },
        miuixStyle = when (bs.miuixStyle.trim().lowercase()) {
            MIUIX_STYLE_OS3 -> MIUIX_STYLE_OS3
            else -> MIUIX_STYLE_OS4
        },
        useMonet = bs.useMonet,
        blurEnabled = bs.blurEnabled,
        floatingBottomBar = bs.floatingBottomBar,
        visibleTabs = bs.visibleTabs,
        defaultTab = bs.defaultTab,
        bottomBarShowLabels = bs.bottomBarShowLabels,
        compactTimetable = bs.compactTimetable,
        useCourseAbbreviations = bs.useCourseAbbreviations,
        showWeekend = bs.showWeekend,
        smartWeekend = bs.smartWeekend,
        showNonCurrentWeekCourses = bs.showNonCurrentWeekCourses,
        showTimetableGridLines = bs.showTimetableGridLines,
        showPeriodDividers = bs.showPeriodDividers,
        courseTintHex = bs.courseTintHex,
        courseTintAlpha = bs.courseTintAlpha.coerceIn(0.2f, 1f),
        courseInkMode = bs.courseInkMode,
        courseInkHex = bs.courseInkHex,
        courseCornerRadius = bs.courseCornerRadius.coerceIn(4f, 14f),
        courseCardStyle = when (bs.courseCardStyle) {
            COURSE_STYLE_SOFT_GLASS, COURSE_STYLE_SOLID -> bs.courseCardStyle
            else -> COURSE_STYLE_FROSTED
        },
        wallpaperBlur = bs.wallpaperBlur.coerceIn(0f, 24f),
        wallpaperDim = bs.wallpaperDim.coerceIn(0f, 0.6f),
        pullToRefreshEnabled = bs.pullToRefreshEnabled,
        uiScale = bs.uiScale.coerceIn(0.7f, 1.4f),
        remindBeforeClass = bs.remindBeforeClass,
        remindLeadMinutes = if (bs.remindLeadMinutes in RemindLeadMinutes) bs.remindLeadMinutes else DefaultRemindLeadMinutes,
        liveCountdownEnabled = bs.liveCountdownEnabled,
        liveCountdownMigrated = true,
        liveStyleMode = when (bs.liveStyleMode) {
            LIVE_STYLE_FLUID, LIVE_STYLE_YOYO, LIVE_STYLE_ISLAND, LIVE_STYLE_NATIVE, LIVE_STYLE_STANDARD -> bs.liveStyleMode
            else -> LIVE_STYLE_AUTO
        },
        liveChipMode = when (bs.liveChipMode) {
            LIVE_CHIP_COURSE, LIVE_CHIP_ROOM -> bs.liveChipMode
            else -> LIVE_CHIP_COUNTDOWN
        },
        liveDuringClass = bs.liveDuringClass,
        liveDuringClassLeadMinutes = bs.liveDuringClassLeadMinutes.coerceAtLeast(0),
        classQuietEnabled = bs.classQuietEnabled,
        classQuietMode = if (bs.classQuietMode == QUIET_MODE_VIBRATE) QUIET_MODE_VIBRATE else QUIET_MODE_SILENT,
        classQuietDnd = bs.classQuietDnd,
        classQuietTotalDnd = bs.classQuietTotalDnd,
        classQuietMuteMedia = bs.classQuietMuteMedia,
        tomorrowReminderEnabled = bs.tomorrowReminderEnabled,
        dailyCareEnabled = bs.dailyCareEnabled,
        careToneMode = when (bs.careToneMode) {
            CARE_TONE_CALM, CARE_TONE_MESUGAKI -> bs.careToneMode
            else -> CARE_TONE_FUN
        },
        coursePickQueue = if (effectiveReset) emptyList() else current.settings.coursePickQueue,
        coursePickOwner = if (effectiveReset) "" else current.settings.coursePickOwner,
        utilityBind = if (effectiveReset) UtilityBind() else current.settings.utilityBind,
        utilityBuilding = if (effectiveReset) "" else current.settings.utilityBuilding,
        utilityRoom = if (effectiveReset) "" else current.settings.utilityRoom,
    )
    return current.copy(
        profile = mergedProfile,
        slots = backup.slots,
        practices = backup.practices,
        settings = nextSettings,
        session = if (effectiveReset) SessionState() else current.session,
        grades = if (effectiveReset) emptyList() else current.grades,
        exams = if (effectiveReset) emptyList() else current.exams,
        notices = if (effectiveReset) emptyList() else current.notices,
        hall = if (effectiveReset) HallSnapshot() else current.hall,
        utility = if (effectiveReset) UtilitySnapshot() else current.utility,
        rooms = if (effectiveReset) emptyList() else current.rooms,
        syncWarnings = emptyList(),
    )
}

/**
 * 导出标准 RFC 5545 (.ics) 日历文件。
 * 按学期每一天及窗外调课目标日经 [forDate] 展开，自动生效单双周、节假日放假、学校云调休及手动调课。
 */
fun exportScheduleIcs(
    snapshot: AppSnapshot,
    today: LocalDate = nowDateTime().date,
    nowMillis: Long = Clock.System.now().toEpochMilliseconds(),
): IcsExportResult {
    val allSlots = snapshot.allSlots()
    val settings = snapshot.settings
    val weekCount = settings.resolvedWeekCount(allSlots).coerceIn(1, 40)
    val startMonday = settings.termStartMonday()
        ?: termStartFromCurrentWeek(today, resolvedCurrentWeek(settings, today).coerceAtLeast(1))
    val school = snapshot.resolved()
    val dtStamp = formatIcsUtc(nowMillis)
    val lead = settings.resolvedRemindLead()
    val calName = listOf("青课课表", snapshot.profile.yearName, snapshot.profile.termLabel)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    val lines = mutableListOf(
        "BEGIN:VCALENDAR",
        "VERSION:2.0",
        "PRODID:-//Qingke//cn.lazzyy.qingke//$APP_VERSION_NAME//ZH",
        "CALSCALE:GREGORIAN",
        "METHOD:PUBLISH",
        "X-WR-CALNAME:${escapeIcsText(calName)}",
        "X-WR-TIMEZONE:Asia/Shanghai",
        "BEGIN:VTIMEZONE",
        "TZID:Asia/Shanghai",
        "X-LIC-LOCATION:Asia/Shanghai",
        "BEGIN:STANDARD",
        "TZOFFSETFROM:+0800",
        "TZOFFSETTO:+0800",
        "TZNAME:CST",
        "DTSTART:19700101T000000",
        "END:STANDARD",
        "END:VTIMEZONE",
    )

    val termDates = (0 until (weekCount * 7)).map { startMonday.plus(DatePeriod(days = it)) }
    val minExportDate = startMonday.minus(DatePeriod(days = 365))
    val maxExportDate = startMonday.plus(DatePeriod(days = weekCount * 7 + 365))
    val extraDates = buildList {
        resolvedScheduleShifts(settings, snapshot.scheduleAdjust, today).forEach { shift ->
            parseIsoDate(shift.toDate)?.let(::add)
        }
        settings.courseAdjustments.forEach { adj ->
            if (!adj.cancelled) parseIsoDate(adj.toDate)?.let(::add)
        }
    }.filter { it >= minExportDate && it <= maxExportDate }
    val exportDates = (termDates + extraDates).distinct().sorted()

    var eventCount = 0
    for (date in exportDates) {
        val daySlots = allSlots.forDate(date, settings, today, snapshot.scheduleAdjust, snapshot.holidays)
        if (daySlots.isEmpty()) continue
        daySlots.forEachIndexed { index, slot ->
            val (startClock, endClock) = resolveIcsClockRange(slot.period, school)
            val location = when {
                slot.room.isBlank() -> slot.building
                slot.building.isBlank() || slot.building in slot.room -> slot.room
                else -> "${slot.building} ${slot.room}"
            }.trim()
            val descParts = buildList {
                if (slot.teacher.isNotBlank()) add("教师：${slot.teacher}")
                val pText = periodText(slot.period, slot.periodLabel)
                if (pText.isNotBlank()) add("节次：$pText")
                if (slot.weeks.isNotBlank()) add("周次：${if ("周" in slot.weeks) slot.weeks else "${slot.weeks}周"}")
                if (slot.credit.isNotBlank()) add("学分：${slot.credit}")
                val note = settings.courseNoteFor(slot.courseId, slot.courseName)
                if (note.isNotBlank()) add("备注：$note")
            }
            val uidSeed = "${date}|${slot.period}|${slot.courseId}|${slot.courseName}|$index"
            val uidHash = uidSeed.hashCode().toUInt().toString(16)
            val uid = "qingke-${formatIcsDate(date)}-${index}-${uidHash}@qingke.lazzyy.cn"

            lines += "BEGIN:VEVENT"
            lines += "UID:$uid"
            lines += "DTSTAMP:$dtStamp"
            lines += "DTSTART;TZID=Asia/Shanghai:${formatIcsLocalDateTime(date, startClock)}"
            lines += "DTEND;TZID=Asia/Shanghai:${formatIcsLocalDateTime(date, endClock)}"
            lines += "SUMMARY:${escapeIcsText(slot.courseName.ifBlank { slot.courseId.ifBlank { "课程" } })}"
            if (location.isNotBlank()) {
                lines += "LOCATION:${escapeIcsText(location)}"
            }
            if (descParts.isNotEmpty()) {
                lines += "DESCRIPTION:${escapeIcsText(descParts.joinToString("\n"))}"
            }
            if (settings.remindBeforeClass && lead > 0) {
                lines += "BEGIN:VALARM"
                lines += "ACTION:DISPLAY"
                lines += "TRIGGER:-PT${lead}M"
                lines += "DESCRIPTION:${escapeIcsText("${slot.courseName} 即将上课")}"
                lines += "END:VALARM"
            }
            lines += "END:VEVENT"
            eventCount++
        }
    }
    lines += "END:VCALENDAR"

    val content = lines.joinToString("\r\n") { foldIcsLine(it) } + "\r\n"
    return IcsExportResult(content = content, eventCount = eventCount, weekCount = weekCount)
}

fun suggestedBackupFileName(date: LocalDate = nowDateTime().date): String =
    "qingke-backup-${formatIcsDate(date)}.json"

fun suggestedIcsFileName(date: LocalDate = nowDateTime().date): String =
    "qingke-schedule-${formatIcsDate(date)}.ics"

private fun icsClockMinutes(hm: String): Int? {
    val clean = normalizeClock(hm) ?: return null
    return clean.substringBefore(":").toInt() * 60 + clean.substringAfter(":").toInt()
}

private fun icsMinutesToClock(total: Int): String {
    val clamped = total.coerceIn(0, 23 * 60 + 59)
    return "${(clamped / 60).toString().padStart(2, '0')}:${(clamped % 60).toString().padStart(2, '0')}"
}

/**
 * 为 .ics 导出推算单门课的起止时钟：
 * 1. 优先使用学校完整已知作息 [ResolvedSchool.clockRangeOf]；
 * 2. 若仅部分小节已知（如广软 15-18 / 0-2），取已知端点并按节数顺推，不再错排到 09:00-10:20；
 * 3. 若超出该校预设末节（如中山学院/生态 13-14、广软 17-18），从该校最晚已知节次向后顺推；
 * 4. 其余未设时钟的 1..16 常规节次按内置节次表估算，并严格保证 DTEND > DTSTART。
 */
internal fun resolveIcsClockRange(period: String, school: ResolvedSchool): Pair<String, String> {
    val exact = school.clockRangeOf(period)
    if (exact.contains("-")) {
        val s = normalizeClock(exact.substringBefore("-"))
        val e = normalizeClock(exact.substringAfter("-"))
        if (s != null && e != null && e > s) return s to e
    }
    val span = parsePeriodSpan(period)
        ?: return if (period.contains("中午")) "12:30" to "13:50" else "09:00" to "10:20"

    val knownBlocks = if (school.hasPeriodClock) {
        school.periodBlocks.mapNotNull { block ->
            val bSpan = parsePeriodSpan(block.label) ?: return@mapNotNull null
            val bEnd = icsClockMinutes(block.end) ?: return@mapNotNull null
            bSpan to bEnd
        }
    } else {
        emptyList()
    }
    val prevBlock = knownBlocks
        .filter { (bSpan, _) -> bSpan.end >= 1 && bSpan.end < span.start }
        .maxByOrNull { (bSpan, _) -> bSpan.end }

    val builtinStartMin = icsClockMinutes(periodStart("${span.start}"))
    val knownStartMin = school.sectionTime(span.start)?.first?.let(::icsClockMinutes)
    val extrapolatedStartMin = prevBlock?.let { (bSpan, bEndMin) ->
        bEndMin + 10 + (span.start - bSpan.end - 1).coerceAtLeast(0) * 45
    }

    var startMin = when {
        knownStartMin != null -> knownStartMin
        span.start == 0 -> 7 * 60 + 30
        span.start >= 17 -> maxOf(extrapolatedStartMin ?: (22 * 60), 22 * 60)
        extrapolatedStartMin != null && (builtinStartMin == null || extrapolatedStartMin > builtinStartMin) ->
            extrapolatedStartMin
        builtinStartMin != null -> builtinStartMin
        else -> 9 * 60
    }

    val knownEndMin = school.sectionTime(span.end)?.second?.let(::icsClockMinutes)
    val builtinEndMin = icsClockMinutes(periodEnd("${span.end}"))
    val sectionCount = (span.end - span.start + 1).coerceAtLeast(1)
    val estimatedDur = if (span.start == 0 && span.end == 0) 45 else (sectionCount * 40).coerceIn(45, 240)
    var endMin = when {
        knownEndMin != null && knownEndMin > startMin -> knownEndMin
        extrapolatedStartMin != null && (builtinStartMin == null || extrapolatedStartMin > builtinStartMin) ->
            startMin + estimatedDur
        builtinEndMin != null && builtinEndMin > startMin && span.end <= 16 -> builtinEndMin
        else -> startMin + estimatedDur
    }

    // 严禁写出 DTEND <= DTSTART 或跨日超过 23:55 的非法 RFC 5545 事件
    if (startMin > 23 * 60 + 10) {
        startMin = 23 * 60 + 10
    }
    endMin = endMin.coerceAtMost(23 * 60 + 55)
    if (endMin <= startMin) {
        endMin = (startMin + 45).coerceAtMost(23 * 60 + 55)
    }
    return icsMinutesToClock(startMin) to icsMinutesToClock(endMin)
}

private fun formatIcsDate(date: LocalDate): String =
    "${date.year.toString().padStart(4, '0')}${date.monthNumber.toString().padStart(2, '0')}${date.dayOfMonth.toString().padStart(2, '0')}"

private fun formatIcsLocalDateTime(date: LocalDate, hm: String): String {
    val clean = normalizeClock(hm) ?: "09:00"
    val h = clean.substringBefore(":")
    val m = clean.substringAfter(":")
    return "${formatIcsDate(date)}T${h}${m}00"
}

private fun formatIcsUtc(millis: Long): String {
    val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC)
    val y = dt.year.toString().padStart(4, '0')
    val mo = dt.monthNumber.toString().padStart(2, '0')
    val d = dt.dayOfMonth.toString().padStart(2, '0')
    val h = dt.hour.toString().padStart(2, '0')
    val mi = dt.minute.toString().padStart(2, '0')
    val s = dt.second.toString().padStart(2, '0')
    return "${y}${mo}${d}T${h}${mi}${s}Z"
}

private fun escapeIcsText(text: String): String = buildString(text.length) {
    text.forEach { ch ->
        when (ch) {
            '\\' -> append("\\\\")
            ';' -> append("\\;")
            ',' -> append("\\,")
            '\n' -> append("\\n")
            '\r' -> Unit
            else -> append(ch)
        }
    }
}

/** RFC 5545 3.1：单行超过 75 字节（UTF-8）时用 CRLF + 空格折行，绝不从多字节字符中间截断。 */
private fun foldIcsLine(line: String): String {
    val bytes = line.encodeToByteArray()
    if (bytes.size <= 75) return line
    val out = StringBuilder(line.length + 16)
    var chunkBytes = 0
    var limit = 75
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        val step = if (ch.isHighSurrogate() && i + 1 < line.length && line[i + 1].isLowSurrogate()) 2 else 1
        val piece = line.substring(i, i + step)
        val pieceBytes = piece.encodeToByteArray().size
        if (chunkBytes + pieceBytes > limit && chunkBytes > 0) {
            out.append("\r\n ")
            chunkBytes = 0
            limit = 74 // 续行首空格已占 1 字节
        }
        out.append(piece)
        chunkBytes += pieceBytes
        i += step
    }
    return out.toString()
}
