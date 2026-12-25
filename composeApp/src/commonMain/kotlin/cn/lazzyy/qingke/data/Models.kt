package cn.lazzyy.qingke.data

import androidx.compose.runtime.Immutable
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class StudentProfile(
    val name: String = "",
    val studentId: String = "",
    val studentKey: String = "",
    val className: String = "",
    val major: String = "",
    val campus: String = "",
    val yearName: String = "",
    val termCode: String = "3",
    val yearCode: String = "2026",
    val termLabel: String = "",
    /**
     * 同步时从教务课表页抄下来的节次时间：键是节次块标签（如 "1-2"），值是 "HH:mm-HH:mm"。
     * 优先级低于用户在「节次时间」里的手动覆盖。
     */
    val periodTimes: Map<String, String> = emptyMap(),
)

@Immutable
@Serializable
data class LessonSlot(
    val courseId: String,
    val courseName: String,
    val credit: String,
    val teacher: String,
    val room: String,
    val building: String = "",
    val campus: String = "",
    val weekday: Int,
    val weekdayName: String,
    val period: String,
    val periodLabel: String,
    val weeks: String,
    val className: String = "",
    val classId: String = "",
    val category: String = "",
    val required: String = "",
    val assess: String = "",
    val teachMode: String = "",
    val hours: String = "",
)

@Immutable
@Serializable
data class PracticeCourse(
    val name: String,
    val weeks: String,
    val teacher: String,
    val note: String = "",
)

@Immutable
@Serializable
data class GradeItem(
    val courseId: String,
    val courseName: String,
    val credit: String,
    val score: String = "",
    val gpa: String = "",
    val term: String = "",
    val assess: String = "",
)

@Immutable
@Serializable
data class ExamItem(
    val courseName: String,
    val time: String,
    val room: String,
    val seat: String = "",
    val status: String = "未安排",
)

@Immutable
@Serializable
sealed class NoticePart {
    @Serializable
    @kotlinx.serialization.SerialName("text")
    data class Text(val text: String = "") : NoticePart()

    @Serializable
    @kotlinx.serialization.SerialName("table")
    data class Table(
        val headers: List<String> = emptyList(),
        val rows: List<List<String>> = emptyList(),
    ) : NoticePart()
}

@Immutable
@Serializable
data class NoticeItem(
    val id: String,
    val title: String,
    val date: String = "",
    val category: String = "",
    val pinned: Boolean = false,
    val isNew: Boolean = false,
    val publisher: String = "",
    val content: String = "",
    val parts: List<NoticePart> = emptyList(),
) {
    fun bodyParts(): List<NoticePart> =
        parts.ifEmpty { if (content.isBlank()) emptyList() else listOf(NoticePart.Text(content)) }
}

@Immutable
@Serializable
data class FreeRoom(
    val name: String,
    val building: String,
    val campus: String,
    val capacity: String = "",
    val type: String = "",
)

@Immutable
@Serializable
data class TermCalendar(
    val yearCode: String = "",
    val termCode: String = "",
    val currentWeek: Int = 0,
    val termStart: String = "",
    val weekCount: Int = 0,
)

val RemindLeadMinutes = listOf(5, 10, 15, 20, 30, 45, 60)
const val DefaultRemindLeadMinutes = 20
const val LIVE_CHIP_COUNTDOWN = "countdown"
const val LIVE_CHIP_COURSE = "course"
const val LIVE_CHIP_ROOM = "room"
const val LIVE_STYLE_AUTO = "auto"
const val LIVE_STYLE_FLUID = "fluid"
const val LIVE_STYLE_YOYO = "yoyo"
const val LIVE_STYLE_ISLAND = "island"
const val LIVE_STYLE_NATIVE = "native"
const val LIVE_STYLE_STANDARD = "standard"
const val CARE_TONE_FUN = "fun"
const val CARE_TONE_MESUGAKI = "mesugaki"
const val CARE_TONE_CALM = "calm"
const val QUIET_MODE_SILENT = "silent"
const val QUIET_MODE_VIBRATE = "vibrate"
const val GZUS_LOGIN_JWXT = "jwxt"
const val GZUS_LOGIN_CAS = "cas"
const val THEME_SYSTEM = "system"
const val THEME_LIGHT = "light"
const val THEME_DARK = "dark"
const val BACKGROUND_SYSTEM = "system"
const val BACKGROUND_WALLPAPER = "wallpaper"
const val BACKGROUND_CUSTOM = "custom"
const val COURSE_STYLE_SOFT_GLASS = "soft_glass"
const val COURSE_STYLE_FROSTED = "frosted"
const val COURSE_STYLE_SOLID = "solid"
const val UI_MODE_GLASMIO = "glasmio"
const val UI_MODE_FLUENT = "fluent"
const val UI_MODE_MATERIAL = "material"
const val UI_MODE_MIUIX = "miuix"
const val MIUIX_STYLE_OS3 = "os3"
const val MIUIX_STYLE_OS4 = "os4"
const val JIANGMEN_WATER_PRICE = 1.7
const val JIANGMEN_ELECTRIC_PRICE = 0.629
const val GZUS_AREA_GUANGZHOU = "81"
const val UTILITY_LOW_POWER = 10.0
const val UTILITY_LOW_WATER = 1.0

/** 正方学年代码：8 月到次年 1 月是上学期（xqm=3），2 月到 7 月是下学期（xqm=12）。 */
fun defaultZfYearCode(today: LocalDate = nowDateTime().date): String =
    (if (today.monthNumber >= 8) today.year else today.year - 1).toString()

fun defaultZfTermCode(today: LocalDate = nowDateTime().date): String =
    if (today.monthNumber >= 8 || today.monthNumber <= 1) "3" else "12"

/**
 * 将学期序号（1/2/3）转换为当前教务系统对应的学期代码：
 * 正方 3/12/16；强智 1/2/16（第 3 学期统一存无歧义码 "16" 避免与正方第 1 学期 "3" 冲突，
 * 发强智网络请求时再由 [zhkuTermId] 转为 "-3"）。
 */
fun normalizeTermCodeForSchool(termIndex: Int, kingosoft: Boolean): String = when {
    kingosoft -> when (termIndex) {
        2 -> "2"
        3 -> "16"
        else -> "1"
    }
    else -> when (termIndex) {
        2 -> "12"
        3 -> "16"
        else -> "3"
    }
}

/** 识别正方（3/12/16）或强智（1/2/3）学期代码对应的学期序号（1/2/3），空或非法返回 null。 */
fun parseTermIndexOrNull(termCode: String, kingosoft: Boolean = false): Int? = when (termCode.trim()) {
    "1" -> 1
    "2", "12" -> 2
    "3" -> if (kingosoft) 3 else 1
    "16" -> 3
    else -> null
}

/** 格式化展示学年学期（如 2026 + 3 → "2026-2027 第1学期"；强智 3 → "第3学期"）。 */
fun formatSyncTermLabel(yearCode: String, termCode: String, kingosoft: Boolean = false): String {
    val start = yearCode.trim().toIntOrNull() ?: return ""
    val idx = parseTermIndexOrNull(termCode, kingosoft = kingosoft) ?: return "$start-${start + 1}"
    return "$start-${start + 1} 第${idx}学期"
}

/** 生成可供用户手动选择的学年起始年份列表（按年份倒序，覆盖过去 4 年到下 1 年）。 */
fun selectableAcademicYears(
    today: LocalDate = nowDateTime().date,
    currentYearCode: String = "",
): List<Int> {
    val base = defaultZfYearCode(today).toIntOrNull() ?: today.year
    val years = ((base - 4)..(base + 1)).toMutableSet()
    currentYearCode.trim().toIntOrNull()?.takeIf { it in 2015..2040 }?.let { years += it }
    return years.sortedDescending()
}

/** 判断本地保存的开学周一日期是否落在目标学年学期的合理月份窗口内，防止错位学期的开学日误报「学期未开始」。 */
fun termStartMatchesTerm(
    termStart: String,
    yearCode: String,
    termCode: String,
    kingosoft: Boolean = false,
): Boolean {
    val date = runCatching { LocalDate.parse(termStart.trim()) }.getOrNull() ?: return true
    val startYear = yearCode.trim().toIntOrNull() ?: return true
    val idx = parseTermIndexOrNull(termCode, kingosoft = kingosoft) ?: return true
    return when (idx) {
        1 -> date.year == startYear && date.monthNumber in 7..11
        2 -> date.year == startYear + 1 && date.monthNumber in 1..5
        3 -> date.year == startYear + 1 && date.monthNumber in 5..8
        else -> true
    }
}

/** 判断教务周历返回的学年学期是否与目标同步学年学期一致。 */
fun calendarMatchesTerm(
    calendar: TermCalendar?,
    yearCode: String,
    termCode: String,
    kingosoft: Boolean = false,
): Boolean {
    if (calendar == null) return false
    val calY = calendar.yearCode.trim()
    val targetY = yearCode.trim()
    if (calY.isBlank() || targetY.isBlank()) return true
    if (calY != targetY) return false
    val calIdx = parseTermIndexOrNull(calendar.termCode, kingosoft = kingosoft)
    val targetIdx = parseTermIndexOrNull(termCode, kingosoft = kingosoft)
    if (calIdx == null || targetIdx == null) return true
    return calIdx == targetIdx
}

/**
 * 自动模式下当教务默认学期返回空课表（常见于正方提前切到尚未开课的第 2 学期）时，
 * 按优先级生成回退尝试列表：先试按当前日期推算的真实学期，再试紧邻的上一学期。
 */
fun fallbackSyncTerms(
    requestedYear: String,
    requestedTerm: String,
    kingosoft: Boolean,
    today: LocalDate = nowDateTime().date,
): List<Pair<String, String>> {
    val reqYear = requestedYear.trim().toIntOrNull()
    val reqIdx = parseTermIndexOrNull(requestedTerm, kingosoft = kingosoft)
    val candidates = mutableListOf<Pair<String, String>>()

    fun addCandidate(year: Int, termIndex: Int) {
        val y = year.toString()
        val t = normalizeTermCodeForSchool(termIndex, kingosoft)
        if (reqYear == year && reqIdx == termIndex) return
        if (candidates.none { it.first == y && parseTermIndexOrNull(it.second, kingosoft = kingosoft) == termIndex }) {
            candidates += y to t
        }
    }

    // 1. 优先尝试当前自然日期对应的真实在读学期（如 12 月默认第 1 学期，而非提前切换的第 2 学期）
    val todayYear = defaultZfYearCode(today).toIntOrNull() ?: today.year
    val todayIdx = parseTermIndexOrNull(defaultZfTermCode(today), kingosoft = false) ?: 1
    addCandidate(todayYear, todayIdx)

    // 2. 再尝试紧邻的上一学期
    if (reqYear != null && reqIdx != null) {
        when (reqIdx) {
            3 -> {
                addCandidate(reqYear, 2)
                addCandidate(reqYear, 1)
            }
            2 -> addCandidate(reqYear, 1)
            else -> addCandidate(reqYear - 1, 2)
        }
    }
    return candidates.take(2)
}

@Immutable
@Serializable
data class AppSettings(
    val remindBeforeClass: Boolean = true,
    /** 上课实时通知总开关：关闭后不显示胶囊/课程通知，并停止后台刷新。 */
    val liveCountdownEnabled: Boolean = true,
    /** 一次性迁移标记，见 AppRepository.load()。落盘后就不再强制改用户的手动选择。 */
    val liveCountdownMigrated: Boolean = false,
    /** 流体云/实况胶囊课前展示文案：countdown 倒计时、course 课程名、room 教室名。 */
    val liveChipMode: String = LIVE_CHIP_COUNTDOWN,
    /** 实况通知呈现模式：auto 自动适配、fluid 流体云、yoyo 荣耀 YOYO、island 小米超级岛、native 原生实况、standard 标准通知。 */
    val liveStyleMode: String = LIVE_STYLE_AUTO,
    /** 上课中继续保留流体云/实况进度卡片；关闭后仅课前提醒，上课后自动收起。 */
    val liveDuringClass: Boolean = true,
    /** 课中进度显示时机：0 表示全程显示；>0 表示距下课前 N 分钟才浮现提醒。 */
    val liveDuringClassLeadMinutes: Int = 0,
    /** 上课期间自动静音或仅振动，下课后自动恢复课前系统状态。 */
    val classQuietEnabled: Boolean = false,
    /** 上课自动静音模式：silent 静音、vibrate 仅振动。 */
    val classQuietMode: String = QUIET_MODE_SILENT,
    /** 已授勿扰权限时，上课期间同步切到勿扰并在下课后自动恢复。 */
    val classQuietDnd: Boolean = false,
    /** 勿扰档位：false 优先勿扰（放行闹钟/星标联系人），true 完全勿扰。 */
    val classQuietTotalDnd: Boolean = false,
    /** 上课期间将媒体音量调至 0，下课后按课前音量恢复（不覆盖用户手动调节）。 */
    val classQuietMuteMedia: Boolean = false,
    val darkModeFollowSystem: Boolean = false,
    /** 外观模式：system 跟随系统、light 浅色、dark 深色。 */
    val themeMode: String = THEME_SYSTEM,
    /** 全局 UI 设计语言：glasmio / fluent / material / miuix（参考 Duck-Detector 四套界面风格）。 */
    val uiMode: String = UI_MODE_MIUIX,
    /** MIUIX 子风格：os4 (HyperOS 4 液态玻璃) / os3 (HyperOS 3 经典磨砂)。 */
    val miuixStyle: String = MIUIX_STYLE_OS4,
    /** 是否启用系统莫奈动态取色（Android 12+ 生效）。 */
    val useMonet: Boolean = false,
    val backgroundMode: String = BACKGROUND_SYSTEM,
    val backgroundImageUri: String = "",
    /** 壁纸/自定义图片高斯模糊半径（dp，0~24）。 */
    val wallpaperBlur: Float = 0f,
    /** 壁纸/自定义图片遮罩浓度（0~0.6），越高文字越清晰。 */
    val wallpaperDim: Float = 0.20f,
    val blurEnabled: Boolean = true,
    val floatingBottomBar: Boolean = true,
    /** 底栏/侧栏展示的标签顺序（存 TabDest.name）；空列表表示默认全部 6 项。 */
    val visibleTabs: List<String> = emptyList(),
    /** 启动时默认落地的标签页（TabDest.name）。 */
    val defaultTab: String = "Today",
    /** 底栏/侧栏是否显示图标下方的文字标签。 */
    val bottomBarShowLabels: Boolean = true,
    val compactTimetable: Boolean = true,
    /** 课表网格是否显示课程缩写；默认关闭，直接显示完整课程名称。 */
    val useCourseAbbreviations: Boolean = false,
    /** 周课表默认只显示周一到周五；用户可以随时展开周末，此选项会持久化。 */
    val showWeekend: Boolean = false,
    /** 智能显示周末：默认开启，当前周有周末课时自动展开周六日，无课时保持清爽 5 列。 */
    val smartWeekend: Boolean = true,
    /** 课表网格里以淡色显示非本周课程，方便预览其他周次安排。 */
    val showNonCurrentWeekCourses: Boolean = false,
    /** 课表空节次显示淡色参考网格线。 */
    val showTimetableGridLines: Boolean = false,
    /** 课表网格在上午/下午/晚上之间显示轻柔时段分界线。 */
    val showPeriodDividers: Boolean = true,
    /** 课程色块圆角半径（dp，4~14）。 */
    val courseCornerRadius: Float = 8f,
    /** 课程色块材质：frosted 轻透磨砂（默认）、soft_glass 柔光玻璃、solid 经典纯色。 */
    val courseCardStyle: String = COURSE_STYLE_FROSTED,
    /** 单门课程自定义底色（#RRGGBB），键为 courseId（缺则 courseName）。 */
    val courseColors: Map<String, String> = emptyMap(),
    /** 单门课程个人备注（作业/考试/要求等），键为 courseId（缺则 courseName）。 */
    val courseNotes: Map<String, String> = emptyMap(),
    /** 用户手动添加的自定义课程，独立于教务同步课表，不会在同步时被覆盖。 */
    val customSlots: List<LessonSlot> = emptyList(),
    /** 首页轻提示：换教室、临近考试、课程较满、深夜/周末等场景提醒；不产生额外网络请求。 */
    val dailyCareEnabled: Boolean = true,
    /** 智能贴士文案风格：fun 趣味整活、mesugaki 毒舌吐槽、calm 简洁正经。 */
    val careToneMode: String = CARE_TONE_FUN,
    /** 独立于 Live 课程通知，每晚智能避开晚课后提醒明日课程。 */
    val tomorrowReminderEnabled: Boolean = false,
    /** 界面整体缩放，0.7~1.4，越界由 QingkeTheme 夹紧。 */
    val uiScale: Float = 1f,
    /** 课程色块自定义底色，空串表示跟随系统配色。 */
    val courseTintHex: String = "",
    /** 课程色块自定义底色的透明度，1f 为不透明。 */
    val courseTintAlpha: Float = 1f,
    /** 课程色块文字取色模式：auto 按底色自动、light 黑字、dark 白字、custom 用 courseInkHex。 */
    val courseInkMode: String = "auto",
    /** courseInkMode = custom 时生效的自定义文字色。 */
    val courseInkHex: String = "",
    /**
     * 左侧节次时间的自定义覆盖：键是节次块标签（如 "1-2"），值是 "HH:mm-HH:mm"。
     * 没覆盖的块继续用学校预设。
     */
    val periodTimeOverrides: Map<String, String> = emptyMap(),
    val yearCode: String = defaultZfYearCode(),
    val termCode: String = defaultZfTermCode(),
    /** 是否由用户手动锁定同步学年与学期；关闭时跟随教务默认并在空课表时自动回退当前有效学期。 */
    val manualTermSync: Boolean = false,
    val currentWeek: Int = 1,
    val termStart: String = "",
    val weekCount: Int = 0,
    val courseAliases: Map<String, String> = emptyMap(),
    val roomAliases: Map<String, String> = emptyMap(),
    val schoolId: String = School.Default.id,
    val gzusLoginChannel: String = GZUS_LOGIN_CAS,
    val remindLeadMinutes: Int = DefaultRemindLeadMinutes,
    val customJwxt: CustomJwxt = CustomJwxt(),
    val utilityUseCustomPrice: Boolean = false,
    val utilityWaterPrice: Double = JIANGMEN_WATER_PRICE,
    val utilityElectricPrice: Double = JIANGMEN_ELECTRIC_PRICE,
    val utilityBuilding: String = "",
    val utilityRoom: String = "",
    val utilityBind: UtilityBind = UtilityBind(),
    val scheduleShifts: List<ScheduleShift> = emptyList(),
    /** 单课临时调课与停课记录（独立于整天调休，作用于课表、今日、提醒与桌面小组件）。 */
    val courseAdjustments: List<CourseAdjustment> = emptyList(),
    /** 法定节假日自动停课：开启后法定放假日自动跳过当天常规课（调休补课与单课改期不受影响）。 */
    val holidaySkipClasses: Boolean = false,
    val autoPullScheduleAdjust: Boolean = true,
    val autoCheckUpdate: Boolean = true,
    val autoSyncOnStart: Boolean = false,
    /** 下拉手势同步开关：默认关闭，避免浏览列表时误触刷新。 */
    val pullToRefreshEnabled: Boolean = false,
    /** 「我的」页自定义头像路径（Android 存应用私有裁剪图路径，桌面端存文件路径）。 */
    val avatarUri: String = "",
    val coursePickQueue: List<CoursePickTask> = emptyList(),
    /** 将定时选课与学校/登录通道/学号/学期绑定，绝不跨账号提交。 */
    val coursePickOwner: String = "",
)

@Immutable
@Serializable
data class CourseAdjustment(
    val id: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val fromDate: String = "",
    val fromPeriod: String = "",
    val cancelled: Boolean = false,
    val toDate: String = "",
    val toPeriod: String = "",
    val toRoom: String = "",
    val note: String = "",
)

@Immutable
@Serializable
data class CustomJwxt(
    val name: String = "自定义教务",
    val kind: String = "zhengfang",
    val origin: String = "",
    val loginUrl: String = "",
    val changePasswordUrl: String = "",
    val casOrigin: String = "",
    val casService: String = "",
    val supportsFreeRooms: Boolean = false,
    val hasPeriodClock: Boolean = false,
    val showsCaptcha: Boolean = false,
    val requiresCaptcha: Boolean = false,
    val captchaHint: String = "",
    val pathsText: String = "",
)

fun CustomJwxt.normalizedKind(): String = when (kind.trim().lowercase()) {
    "kingosoft", "zhku", "强智" -> "kingosoft"
    "lyuap", "cas", "联奕" -> "lyuap"
    else -> "zhengfang"
}

fun CustomJwxt.pathMap(): Map<String, String> =
    pathsText.lineSequence().mapNotNull { line ->
        val text = line.trim()
        if (text.isEmpty() || text.startsWith("#")) return@mapNotNull null
        val idx = text.indexOf('=')
        if (idx <= 0) return@mapNotNull null
        val key = text.take(idx).trim()
        val value = text.substring(idx + 1).trim()
        if (key.isBlank() || value.isBlank()) null else key to value
    }.toMap()

private val NonHttpSchemePrefix = Regex("""^[A-Za-z][A-Za-z0-9+.-]*:""")
private val HostWithPortPrefix = Regex("""^[^/\s]+:\d+(?:/|$)""")

fun CustomJwxt.originClean(): String {
    var raw = origin.trim()
        .substringBefore("?")
        .substringBefore("#")
        .trim()
    if (raw.isBlank()) return ""
    if ("://" in raw) {
        val scheme = raw.substringBefore("://").lowercase()
        if (scheme != "http" && scheme != "https") return ""
    } else {
        if (NonHttpSchemePrefix.containsMatchIn(raw) && !HostWithPortPrefix.containsMatchIn(raw)) {
            return ""
        }
        raw = "https://$raw"
    }
    val scheme = raw.substringBefore("://").lowercase()
    val afterScheme = raw.substringAfter("://")
    val hostPart = afterScheme.substringBefore("/").trim()
    if (hostPart.isBlank() || hostPart.startsWith(":") || hostPart.any { it.isWhitespace() }) return ""
    val pathPart = afterScheme.substringAfter("/", "")
    val cleanedPath = if (pathPart.isEmpty()) {
        ""
    } else {
        val withSlash = "/$pathPart"
        val cutIdx = listOf("/jwglxt", "/jsxsd", "/sso/", "/logon.do", "/login_slogin")
            .mapNotNull { marker ->
                val idx = withSlash.indexOf(marker, ignoreCase = true)
                if (idx >= 0) idx else null
            }
            .minOrNull()
        val trimmed = (if (cutIdx != null) withSlash.substring(0, cutIdx) else withSlash).trimEnd('/')
        if (trimmed.equals("/sso", ignoreCase = true)) "" else trimmed
    }
    return "$scheme://$hostPart$cleanedPath"
}

/**
 * 换学校时保留所有个人偏好，只清掉跟原学校教务绑在一起的东西：
 * 学年学期、周历、选课队列。课表缩写和调课留着，换回去还能用。
 */
fun AppSettings.usesKingosoftTermCodes(): Boolean {
    val s = school()
    return s == School.Zhku || s == School.Gdsty || s == School.Zsc ||
        (s == School.Custom && customJwxt.normalizedKind() == "kingosoft")
}

fun AppSettings.forSchool(school: School): AppSettings {
    val kingosoft = school == School.Zhku || school == School.Gdsty || school == School.Zsc ||
        (school == School.Custom && customJwxt.normalizedKind() == "kingosoft")
    return copy(
        schoolId = school.id,
        yearCode = if (kingosoft) "" else defaultZfYearCode(),
        termCode = if (kingosoft) "" else defaultZfTermCode(),
        manualTermSync = false,
        currentWeek = 1,
        termStart = "",
        weekCount = 0,
        coursePickQueue = emptyList(),
        coursePickOwner = "",
    )
}

internal fun AppSnapshot.withLiveCountdownMigration(): AppSnapshot =
    if (settings.liveCountdownMigrated) {
        this
    } else {
        copy(
            settings = settings.copy(
                liveCountdownEnabled = true,
                liveCountdownMigrated = true,
            ),
        )
    }

fun AppSettings.resolvedRemindLead(): Int =
    if (remindLeadMinutes in RemindLeadMinutes) remindLeadMinutes else DefaultRemindLeadMinutes

fun AppSettings.resolvedLiveChipMode(): String = when (liveChipMode) {
    LIVE_CHIP_COURSE, LIVE_CHIP_ROOM -> liveChipMode
    else -> LIVE_CHIP_COUNTDOWN
}

fun AppSettings.resolvedLiveStyleMode(): String = when (liveStyleMode) {
    LIVE_STYLE_FLUID, LIVE_STYLE_YOYO, LIVE_STYLE_ISLAND, LIVE_STYLE_NATIVE, LIVE_STYLE_STANDARD -> liveStyleMode
    else -> LIVE_STYLE_AUTO
}

fun AppSettings.resolvedCareToneMode(): String = when (careToneMode) {
    CARE_TONE_CALM -> CARE_TONE_CALM
    CARE_TONE_MESUGAKI -> CARE_TONE_MESUGAKI
    else -> CARE_TONE_FUN
}

fun AppSettings.resolvedClassQuietMode(): String =
    if (classQuietMode == QUIET_MODE_VIBRATE) QUIET_MODE_VIBRATE else QUIET_MODE_SILENT

fun AppSettings.resolvedUiMode(): String = when (uiMode.trim().lowercase()) {
    UI_MODE_GLASMIO -> UI_MODE_GLASMIO
    UI_MODE_FLUENT -> UI_MODE_FLUENT
    UI_MODE_MATERIAL -> UI_MODE_MATERIAL
    else -> UI_MODE_MIUIX
}

fun AppSettings.resolvedMiuixStyle(): String = when (miuixStyle.trim().lowercase()) {
    MIUIX_STYLE_OS3 -> MIUIX_STYLE_OS3
    else -> MIUIX_STYLE_OS4
}

fun AppSettings.resolvedThemeMode(): String = when (themeMode) {
    THEME_LIGHT, THEME_DARK -> themeMode
    else -> THEME_SYSTEM
}

fun AppSettings.resolvedCourseCornerRadius(): Float = courseCornerRadius.coerceIn(4f, 14f)

fun AppSettings.resolvedCourseCardStyle(): String = when (courseCardStyle) {
    COURSE_STYLE_SOFT_GLASS, COURSE_STYLE_SOLID -> courseCardStyle
    else -> COURSE_STYLE_FROSTED
}

fun AppSettings.resolvedWallpaperBlur(): Float = wallpaperBlur.coerceIn(0f, 24f)

fun AppSettings.resolvedWallpaperDim(): Float = wallpaperDim.coerceIn(0f, 0.6f)

fun AppSettings.courseColorFor(courseId: String, courseName: String = ""): String =
    courseColors[courseId]?.trim().orEmpty()
        .ifBlank { courseColors[courseName]?.trim().orEmpty() }

fun AppSettings.courseNoteFor(courseId: String, courseName: String = ""): String =
    courseNotes[courseId]?.trim().orEmpty()
        .ifBlank { courseNotes[courseName]?.trim().orEmpty() }

@Immutable
@Serializable
data class ScheduleShift(
    val id: String,
    val fromDate: String,
    val toDate: String,
)

@Immutable
@Serializable
data class CloudOffDay(
    val date: String = "",
    val name: String = "",
)

@Immutable
@Serializable
data class CloudShiftRule(
    val id: String = "",
    val week: Int = 0,
    val weekday: Int = 0,
    val toDate: String = "",
    val name: String = "",
)

@Immutable
@Serializable
data class CloudScheduleAdjust(
    val version: Int = 0,
    val schoolId: String = "",
    val title: String = "",
    val updated: String = "",
    val offs: List<CloudOffDay> = emptyList(),
    val shifts: List<CloudShiftRule> = emptyList(),
    val fetchedAt: Long = 0L,
)

@Immutable
@Serializable
data class HolidayDay(
    val date: String,
    val name: String,
    val off: Boolean,
)

@Immutable
@Serializable
data class HolidayCalendar(
    val days: List<HolidayDay> = emptyList(),
    val years: List<Int> = emptyList(),
    val fetchedAt: Long = 0L,
)

@Immutable
@Serializable
data class SessionState(
    val loggedIn: Boolean = false,
    val cookies: Map<String, String> = emptyMap(),
    val lastSyncAt: Long = 0L,
    val studentId: String = "",
)

@Immutable
@Serializable
data class AppSnapshot(
    val profile: StudentProfile = StudentProfile(),
    val slots: List<LessonSlot> = emptyList(),
    val practices: List<PracticeCourse> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val exams: List<ExamItem> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val hall: HallSnapshot = HallSnapshot(),
    val utility: UtilitySnapshot = UtilitySnapshot(),
    val rooms: List<FreeRoom> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val holidays: HolidayCalendar = HolidayCalendar(),
    val scheduleAdjust: CloudScheduleAdjust = CloudScheduleAdjust(),
    val session: SessionState = SessionState(),
    /** Non-fatal data-source failures on the latest sync (timetable can still be current). */
    val syncWarnings: List<String> = emptyList(),
    val seeded: Boolean = false,
) {
    /** 教务课表 + 手动添加的自定义课程合并视图；同步教务不会覆盖自定义课程。 */
    fun allSlots(): List<LessonSlot> =
        if (settings.customSlots.isEmpty()) slots else slots + settings.customSlots

    val hasTimetable: Boolean
        get() = slots.isNotEmpty() || settings.customSlots.isNotEmpty() || practices.isNotEmpty()
}

@Serializable
data class HallTodo(
    val id: String,
    val title: String,
    val time: String = "",
    val status: String = "",
    val url: String = "",
)

@Serializable
data class HallMessage(
    val id: String,
    val title: String,
    val time: String = "",
    val content: String = "",
)

@Serializable
data class HallAffair(
    val id: String,
    val name: String,
    val type: String = "",
    val url: String = "",
    val kind: String = "",
)

fun HallAffair.isLeave(): Boolean =
    kind == "leave" || name.contains("请假") || name.contains("销假") || type.contains("请假")

fun HallTodo.isLeave(): Boolean =
    title.contains("请假") || title.contains("销假") || status.contains("请假")

fun HallSnapshot.leaveAffairs(): List<HallAffair> = affairs.filter { it.isLeave() }

fun HallSnapshot.leaveSummary(): String {
    if (leaves.isNotEmpty()) {
        val latest = leaves.first()
        val line = listOf(latest.status, latest.title).filter { it.isNotBlank() }.joinToString(" · ")
        return if (leaves.size > 1) "$line · 共 ${leaves.size} 条" else line
    }
    if (leaveAffairs().isNotEmpty()) return "发起请假、看申请进度"
    if (error.isNotBlank() && !ready) return error
    return "办事大厅请假接口"
}

@Serializable
data class LeaveApplication(
    val id: String,
    val title: String,
    val status: String = "",
    val time: String = "",
    val start: String = "",
    val end: String = "",
    val reason: String = "",
    val node: String = "",
    /** 大厅流程实例号（orunid/docUnid），查审批进度要用。 */
    val instanceId: String = "",
) {
    fun traceId(): String = instanceId.ifBlank { id }
}

/** 审批流程里的一步。 */
@Serializable
data class LeaveStep(
    val name: String = "",
    val handler: String = "",
    val status: String = "",
    val time: String = "",
    val comment: String = "",
) {
    fun brief(): String =
        listOf(handler, status, time, comment).filter { it.isNotBlank() }.joinToString(" · ")
}

@Serializable
data class LeaveField(
    val key: String,
    val label: String,
    val type: String = "text",
    val required: Boolean = false,
    val value: String = "",
    val options: List<String> = emptyList(),
)

@Serializable
data class LeaveForm(
    val affairId: String = "",
    val affairName: String = "",
    val processId: String = "",
    val taskId: String = "",
    val cardId: String = "",
    val fields: List<LeaveField> = emptyList(),
)

fun defaultLeaveFields(): List<LeaveField> = listOf(
    LeaveField("QJLX", "请假类型", type = "choice", required = true, value = "事假", options = listOf("事假", "病假", "公假", "其他")),
    LeaveField("KSSJ", "开始时间", type = "datetime", required = true),
    LeaveField("JSSJ", "结束时间", type = "datetime", required = true),
    LeaveField("QJLY", "请假事由", type = "textarea", required = true),
)

@Serializable
data class UtilityBind(
    val areaId: String = "",
    val areaName: String = "",
    val buildingId: String = "",
    val buildingName: String = "",
    val floorId: String = "",
    val floorName: String = "",
    val roomId: String = "",
    val roomName: String = "",
) {
    val label: String
        get() = listOf(areaName, buildingName, floorName, roomName).filter { it.isNotBlank() }.joinToString(" · ")
}

@Serializable
data class UtilityOption(
    val id: String,
    val name: String,
    val areaId: String = "",
    val areaName: String = "",
    val buildingId: String = "",
    val buildingName: String = "",
    val roomId: String = "",
    val roomName: String = "",
)

fun AppSettings.resolvedUtilityBind(): UtilityBind {
    if (utilityBind.roomId.isNotBlank() || utilityBind.roomName.isNotBlank() || utilityBind.buildingName.isNotBlank()) {
        return utilityBind
    }
    return UtilityBind(buildingName = utilityBuilding, roomName = utilityRoom)
}

fun AppSettings.hasUtilityBind(): Boolean {
    val bind = resolvedUtilityBind()
    return bind.roomId.isNotBlank() || bind.roomName.isNotBlank()
}

fun AppSnapshot.utilityBrief(): String {
    if (!settings.hasUtilityBind()) return "未绑定宿舍"
    if (!utility.ready) return utility.error.ifBlank { "查询失败" }
    val bind = utility.bind.takeIf { it.hasRoom() } ?: settings.resolvedUtilityBind()
    val waterPrice = settings.resolvedWaterPrice(bind)
    val electricPrice = settings.resolvedElectricPrice(bind)
    return buildList {
        utilityLine("电", utility.power, "度", electricPrice)?.let(::add)
        utilityLine("冷水", utility.coldWater, "吨", waterPrice)?.let(::add)
        utilityLine("热水", utility.hotWater, "吨", waterPrice)?.let(::add)
        if (utility.lowPower()) add("电量不到 ${UTILITY_LOW_POWER.toInt()} 度，记得充值")
        else if (utility.lowWater()) add("水量不到 ${UTILITY_LOW_WATER.toInt()} 吨，记得充值")
    }.joinToString("\n").ifBlank { "查询失败" }
}

fun UtilitySnapshot.lowPower(): Boolean = parseAmount(power)?.let { it < UTILITY_LOW_POWER } == true

fun UtilitySnapshot.lowWater(): Boolean {
    val cold = parseAmount(coldWater) ?: return false
    return cold < UTILITY_LOW_WATER
}

fun UtilitySnapshot.isLow(): Boolean = ready && (lowPower() || lowWater())

/** 一卡通里 81 是广州校区，82 是江门校区。只有江门公布了单价。 */
fun UtilityBind.isGuangzhou(): Boolean =
    areaId.trim() == GZUS_AREA_GUANGZHOU || areaName.contains("广州")

private fun utilityLine(name: String, amount: String, unit: String, price: Double?): String? {
    if (amount.isBlank()) return null
    val yuan = if (price == null) null else parseAmount(amount)?.times(price)
    return buildString {
        append(name)
        append(' ')
        append(amount)
        append(' ')
        append(unit)
        if (yuan != null) {
            append(" · ")
            append(formatMoney(yuan))
            append(" 元")
        }
    }
}

@Immutable
@Serializable
data class UtilitySnapshot(
    val ready: Boolean = false,
    val building: String = "",
    val room: String = "",
    val power: String = "",
    val coldWater: String = "",
    val hotWater: String = "",
    val error: String = "",
    val bind: UtilityBind = UtilityBind(),
)

fun UtilityBind.hasRoom(): Boolean = roomId.isNotBlank() || roomName.isNotBlank()

/** 只有江门校区有公布的默认单价；广州校区没自定义就不折算成钱。 */
fun AppSettings.resolvedWaterPrice(bind: UtilityBind): Double? = when {
    utilityUseCustomPrice && utilityWaterPrice.isFinite() && utilityWaterPrice > 0 -> utilityWaterPrice
    bind.isGuangzhou() -> null
    else -> JIANGMEN_WATER_PRICE
}

fun AppSettings.resolvedElectricPrice(bind: UtilityBind): Double? = when {
    utilityUseCustomPrice && utilityElectricPrice.isFinite() && utilityElectricPrice > 0 -> utilityElectricPrice
    bind.isGuangzhou() -> null
    else -> JIANGMEN_ELECTRIC_PRICE
}

fun AppSettings.utilityPriceLabel(bind: UtilityBind): String = when {
    utilityUseCustomPrice -> "按下面填的算"
    bind.isGuangzhou() -> "广州校区没有公布单价，只显示度数和吨数；要算钱就自定义"
    else -> "江门校区 · 水 $JIANGMEN_WATER_PRICE 元/吨 · 电 $JIANGMEN_ELECTRIC_PRICE 元/度"
}

fun formatMoney(value: Double): String {
    val cents = kotlin.math.round(value * 100.0).toLong()
    val neg = cents < 0
    val abs = if (neg) -cents else cents
    val text = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    return if (neg) "-$text" else text
}

fun parseAmount(text: String): Double? {
    val compact = text.trim().replace(",", "")
    val match = Regex("""-?\d+(?:\.\d+)?""").find(compact) ?: return null
    return match.value.toDoubleOrNull()
}

@Serializable
data class HallEvent(
    val id: String,
    val title: String,
    val time: String = "",
    val place: String = "",
)

@Immutable
@Serializable
data class HallSnapshot(
    val ready: Boolean = false,
    val userName: String = "",
    val todos: List<HallTodo> = emptyList(),
    val messages: List<HallMessage> = emptyList(),
    val affairs: List<HallAffair> = emptyList(),
    val events: List<HallEvent> = emptyList(),
    val leaves: List<LeaveApplication> = emptyList(),
    val error: String = "",
)

@Serializable
data class CoursePickScope(
    val id: String = "",
    val name: String = "",
    val params: Map<String, String> = emptyMap(),
)

@Serializable
data class CoursePickOffer(
    val courseId: String = "",
    val name: String = "",
    val credit: String = "",
    val teacher: String = "",
    val className: String = "",
    val classId: String = "",
    val time: String = "",
    val place: String = "",
    val capacity: String = "",
    val taken: String = "",
    val selected: Boolean = false,
    val scopeId: String = "",
    val params: Map<String, String> = emptyMap(),
)

@Serializable
data class CoursePickSection(
    val classId: String = "",
    val doJxbId: String = "",
    val name: String = "",
    val teacher: String = "",
    val time: String = "",
    val place: String = "",
    val credit: String = "",
    val capacity: String = "",
    val taken: String = "",
    val params: Map<String, String> = emptyMap(),
)

@Immutable
@Serializable
data class CoursePickTask(
    val id: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val className: String = "",
    val teacher: String = "",
    val doJxbId: String = "",
    val classId: String = "",
    val scopeId: String = "",
    val params: Map<String, String> = emptyMap(),
    val fireAt: Long = 0L,
    val status: String = "queued",
    val message: String = "",
    val lastAttemptAt: Long = 0L,
)

fun CoursePickOffer.brief(): String = listOf(
    teacher,
    credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
    time,
    place,
    seatsLabel(taken, capacity),
    if (selected) "已选" else "",
).filter { !it.isNullOrBlank() }.joinToString(" · ")

fun CoursePickSection.brief(): String = listOf(
    teacher,
    time,
    place,
    credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
    seatsLabel(taken, capacity),
).filter { !it.isNullOrBlank() }.joinToString(" · ")

fun CoursePickTask.brief(): String = listOf(
    className.ifBlank { teacher },
    coursePickStatusLabel(status),
    if (fireAt > 0 && status == "waiting") formatCoursePickWhen(fireAt) else "",
    message,
).filter { it.isNotBlank() }.joinToString(" · ")

fun coursePickStatusLabel(status: String): String = when (status) {
    "waiting" -> "到点自动选"
    "running" -> "正在提交"
    "ok" -> "已选上"
    "fail" -> "未选上"
    else -> "队列中"
}

fun AppSnapshot.coursePickBrief(): String {
    val school = settings.resolved()
    if (!school.supportsCoursePick) return "${school.jwxtName}没有自主选课"
    if (!session.loggedIn) return "登录后选课"
    val queue = settings.coursePickQueue
    val waiting = queue.count { it.status == "waiting" }
    val ok = queue.count { it.status == "ok" }
    return when {
        waiting > 0 -> "$waiting 门到点自动选"
        ok > 0 -> "队列 ${queue.size} 门 · 已选上 $ok"
        queue.isNotEmpty() -> "队列 ${queue.size} 门"
        else -> "搜索、选课与预约"
    }
}

fun seatsLabel(taken: String, capacity: String): String {
    if (taken.isBlank() && capacity.isBlank()) return ""
    if (capacity.isBlank()) return "已选 $taken"
    if (taken.isBlank()) return "容量 $capacity"
    return "$taken / $capacity"
}

fun formatCoursePickWhen(millis: Long): String {
    if (millis <= 0L) return ""
    val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(APP_TIME_ZONE)
    val h = dt.hour.toString().padStart(2, '0')
    val m = dt.minute.toString().padStart(2, '0')
    val s = dt.second.toString().padStart(2, '0')
    return "${dt.date} $h:$m:$s"
}

/** 解析手填的开选时间。填错返回 0，由调用方提示，别在点击回调里抛异常。 */
fun parseCoursePickWhen(date: String, time: String): Long {
    val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull() ?: return 0L
    val parts = time.trim().replace('：', ':').split(':')
    if (parts.size !in 2..3 || parts.any { it.isBlank() || it.length > 2 || !it.all(Char::isDigit) }) return 0L
    val numbers = parts.map { it.toIntOrNull() ?: return 0L }
    val hour = numbers[0]
    val minute = numbers[1]
    val second = numbers.getOrElse(2) { 0 }
    if (hour !in 0..23 || minute !in 0..59 || second !in 0..59) return 0L
    val clock = LocalTime(hour, minute, second)
    return runCatching {
        LocalDateTime(day, clock).toInstant(APP_TIME_ZONE).toEpochMilliseconds()
    }.getOrDefault(0L)
}

/** 最近一场还没过去的考试和距今天数；解析不出日期的排最后。 */
fun nextExam(exams: List<ExamItem>, today: LocalDate): Pair<ExamItem, Int>? {
    val todayKey = today.toEpochDays().toLong()
    return exams
        .mapNotNull { exam ->
            val key = examSortKey(exam.time)
            if (key == Long.MAX_VALUE || key < todayKey) null else exam to (key - todayKey).toInt()
        }
        .minByOrNull { it.second }
}

data class CourseDetail(
    val courseId: String,
    val courseName: String,
    val credit: String,
    val teacher: String,
    val category: String,
    val required: String,
    val assess: String,
    val className: String,
    val rooms: String,
    val times: String,
    val weeks: String,
    val campus: String,
    val hours: String,
    val slots: List<LessonSlot>,
    val highlight: String,
)

@Immutable
data class PeriodBlock(
    val index: Int,
    val label: String,
    val start: String,
    val end: String,
    val band: String,
)

val MajorPeriods = listOf(
    PeriodBlock(1, "1-2", "09:00", "10:20", "上午"),
    PeriodBlock(2, "3-4", "10:40", "12:00", "上午"),
    PeriodBlock(3, "5-6", "12:30", "13:50", "中午"),
    PeriodBlock(4, "7-8", "14:00", "15:20", "下午"),
    PeriodBlock(5, "9-10", "15:30", "16:50", "下午"),
    PeriodBlock(6, "11-12", "17:00", "18:20", "下午"),
    PeriodBlock(7, "13-14", "19:00", "20:20", "晚上"),
    PeriodBlock(8, "15-16", "20:30", "21:50", "晚上"),
)

val WeekdayNames = listOf("一", "二", "三", "四", "五", "六", "日")
val WeekdayFull = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
