package cn.lazzyy.qingke.data

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus

enum class CareMood { Info, Exam, Room, Night, Weekend, Cheer, Busy }

@Immutable
data class DailyCareHint(
    val title: String,
    val detail: String,
    val mood: CareMood = CareMood.Info,
)

private fun careClockMinutes(text: String): Int? {
    val parts = text.split(':')
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

private fun <T> pickVariant(seed: Int, items: List<T>): T {
    val idx = ((seed % items.size) + items.size) % items.size
    return items[idx]
}

private fun firstLessonInfo(
    lessons: List<LessonSlot>,
    school: ResolvedSchool,
): Triple<String?, Int?, LessonSlot?> {
    if (lessons.isEmpty()) return Triple(null, null, null)
    val earliestByOrder = lessons.minByOrNull { periodSortKey(it.period) } ?: lessons.first()
    if (!school.hasPeriodClock) return Triple(null, null, earliestByOrder)
    // 如果按节次顺序排在最前的课（如未设作息的早读）没有作息时间，不能越过它拿后面的 1-2 节冒充“第一节课”；
    // 若仅是晚间 17-18 没时间，而最早的 1-2 节有确切时间，则依然正常预报早课时间。
    if (!school.clockKnown(earliestByOrder.period)) {
        return Triple(null, null, earliestByOrder)
    }
    val ordered = lessons.mapNotNull { slot ->
        if (!school.clockKnown(slot.period)) return@mapNotNull null
        val clock = normalizeClock(school.periodStartOf(slot.period)) ?: return@mapNotNull null
        val mins = careClockMinutes(clock) ?: return@mapNotNull null
        Triple(clock, mins, slot)
    }
    return ordered.minByOrNull { it.second } ?: Triple(null, null, earliestByOrder)
}

private fun displayCourseForCare(slot: LessonSlot?, settings: AppSettings): String {
    if (slot == null) return "课程"
    val alias = settings.courseAliases[slot.courseId]?.trim()?.takeIf { it.isNotBlank() }
        ?: settings.courseAliases[slot.courseName]?.trim()?.takeIf { it.isNotBlank() }
    return (alias ?: slot.courseName.trim()).take(16).ifBlank { "课程" }
}

private fun displayRoomForCare(slot: LessonSlot?, settings: AppSettings): String {
    if (slot == null) return "教室"
    return compactRoomName(slot.room, settings.roomAliases).ifBlank {
        slot.building.trim().ifBlank { "教室" }
    }
}

/** 向前搜索未来几天内最近一节有排课的课（用于周末预告关联下周第一节课）。 */
private fun findNextScheduledLesson(
    snapshot: AppSnapshot,
    afterDate: LocalDate,
    referenceToday: LocalDate,
    maxDays: Int = 7,
): Triple<String, String, String>? {
    val merged = snapshot.allSlots()
    if (merged.isEmpty() || !snapshot.settings.hasTermStart()) return null
    val school = snapshot.resolved()
    for (offset in 1..maxDays) {
        val date = afterDate.plus(DatePeriod(days = offset))
        val daySlots = merged.forDate(date, snapshot.settings, referenceToday, snapshot.scheduleAdjust, snapshot.holidays)
        if (daySlots.isEmpty()) continue
        val (clock, _, slot) = firstLessonInfo(daySlots, school)
        val weekdayPrefix = "周${WeekdayNames[weekdayIndex(date) - 1]}"
        val timeLabel = if (clock != null) "$weekdayPrefix $clock" else weekdayPrefix
        return Triple(
            timeLabel,
            displayRoomForCare(slot, snapshot.settings),
            displayCourseForCare(slot, snapshot.settings),
        )
    }
    return null
}

/** 计算当天最后一节课的下课时间（分钟）；没有已知作息的课时返回 null。 */
internal fun lastClassEndMinutes(today: List<LessonSlot>, school: ResolvedSchool): Int? {
    if (!school.hasPeriodClock || today.isEmpty()) return null
    return today.mapNotNull { slot ->
        if (!school.clockKnown(slot.period)) return@mapNotNull null
        careClockMinutes(school.periodEndOf(slot.period))
    }.maxOrNull()
}

/**
 * 返回次日课程预告；无明确开学日期或无课表时返回 null。
 * 默认保持简洁正经风格（[CARE_TONE_CALM]）以兼容既有调用与单测，
 * 传入 [CARE_TONE_FUN] / [CARE_TONE_MESUGAKI] 启用对应 notice.json 丰富文案池。
 */
fun tomorrowCareHint(
    snapshot: AppSnapshot,
    today: LocalDate,
    tone: String = CARE_TONE_CALM,
): DailyCareHint? {
    // 实践课缺少可推算到具体日期的信息，不能据此断言明天没课。
    val merged = snapshot.allSlots()
    if (merged.isEmpty() || !snapshot.settings.hasTermStart()) return null
    val tomorrow = today.plus(DatePeriod(days = 1))
    fun lessons(date: LocalDate) = merged.forDate(date, snapshot.settings, today, snapshot.scheduleAdjust, snapshot.holidays)
    val next = lessons(tomorrow)
    val seed = today.toEpochDays() * 13 + next.size

    if (next.isEmpty()) {
        if (snapshot.practices.any { it.activeIn(teachingWeekOn(tomorrow, snapshot.settings, today)) }) return null
        val freeWeekend = weekdayIndex(today) == 5 &&
            lessons(today.plus(DatePeriod(days = 2))).isEmpty()
        return if (freeWeekend) {
            val nextWeekFirst = findNextScheduledLesson(snapshot, today.plus(DatePeriod(days = 2)), today)
            val detail = if (nextWeekFirst != null) {
                pickNoticeCopy(
                    scenario = NoticeScenario.Weekend,
                    tone = tone,
                    seed = seed,
                    time = nextWeekFirst.first,
                    room = nextWeekFirst.second,
                    course = nextWeekFirst.third,
                )
            } else {
                when (tone) {
                    CARE_TONE_MESUGAKI -> "周末到啦，明后两天全空，大杂鱼可别睡到下午两点哦~♡"
                    CARE_TONE_FUN -> "本周课程已清零，周六周日都没课，大耍起时代正式开启！"
                    else -> "周六和周日都没有课程安排。"
                }
            }
            val title = when (tone) {
                CARE_TONE_MESUGAKI -> "周末到啦，杂鱼~♡"
                CARE_TONE_FUN -> "周末到了，耍起！"
                else -> "明天没课，享受周末吧～"
            }
            DailyCareHint(title, detail, CareMood.Weekend)
        } else {
            when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint(
                    "明天没课，放你一天假~♡",
                    "明天课表空空如也，杂鱼可以合法睡懒觉啦，别忘了起来吃饭哦~",
                    CareMood.Weekend,
                )
                CARE_TONE_FUN -> pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("明天没课，直接开摆！", "明天课表空空如也，想睡懒觉就睡个够吧～", CareMood.Weekend),
                        DailyCareHint("明天喜提无课日", "不用定早八闹钟的感觉真爽，好好给自己放个假！", CareMood.Weekend),
                    ),
                )
                else -> DailyCareHint("明天没有课", "好好休息，也可以提前安排自己的时间。", CareMood.Weekend)
            }
        }
    }

    val school = snapshot.resolved()
    val (firstClock, firstMins, firstSlot) = firstLessonInfo(next, school)
    val firstName = displayCourseForCare(firstSlot, snapshot.settings)
    val firstRoom = displayRoomForCare(firstSlot, snapshot.settings)
    val earlyMorning = firstMins != null && firstMins <= 9 * 60 + 10

    if (firstClock == null) {
        return when (tone) {
            CARE_TONE_MESUGAKI -> DailyCareHint(
                "明日剧透 · ${next.size} 节课",
                "杂鱼连节次时间都没设全？快点进课表确认一下别跑空哦~♡",
                CareMood.Info,
            )
            CARE_TONE_FUN -> DailyCareHint(
                "明日剧透 · ${next.size} 节课",
                "部分节次时间还没设全，点进课表确认一下别跑空～",
                CareMood.Info,
            )
            else -> DailyCareHint(
                "明日课程 · ${next.size} 个上课时段",
                "课程时间未完整设置，请查看课表。",
                CareMood.Info,
            )
        }
    }

    val detail = pickNoticeCopy(
        scenario = NoticeScenario.Tomorrow,
        tone = tone,
        seed = seed,
        time = firstClock,
        room = firstRoom,
        course = firstName,
    )
    val title = when (tone) {
        CARE_TONE_CALM -> "明日课程 · ${next.size} 个上课时段"
        CARE_TONE_MESUGAKI -> if (earlyMorning) "杂鱼早课警告 · ${next.size} 节" else "明日剧透 · ${next.size} 节"
        else -> if (earlyMorning) "明日早课警告 · ${next.size} 节" else "明日剧透 · ${next.size} 节"
    }
    return DailyCareHint(
        title = title,
        detail = detail,
        mood = if (earlyMorning && tone != CARE_TONE_CALM) CareMood.Busy else CareMood.Info,
    )
}

/** 基础贴士判定（保留签名与温和默认行为，兼容单测与底层调用）。 */
fun dailyCareHint(
    today: List<LessonSlot>,
    upcoming: LessonSlot?,
    school: ResolvedSchool,
    nowMinutes: Int,
    upcomingExamName: String? = null,
    daysUntilExam: Int? = null,
    tomorrow: DailyCareHint? = null,
): DailyCareHint? {
    if (daysUntilExam != null && daysUntilExam in 0..1 && !upcomingExamName.isNullOrBlank()) {
        return DailyCareHint(
            if (daysUntilExam == 0) "今天有考试" else "明天有考试",
            "${upcomingExamName.take(24)} · 出发前确认考试时间、地点和证件。",
            CareMood.Exam,
        )
    }
    val lastEnd = lastClassEndMinutes(today, school)
    val hasUnclockedToday = school.hasPeriodClock && today.any { !school.clockKnown(it.period) }
    val eveningReady = !hasUnclockedToday && nowMinutes >= maxOf(19 * 60, lastEnd ?: 0)
    if (eveningReady && tomorrow != null) return tomorrow
    if (school.hasPeriodClock && upcoming != null && upcoming.room.isNotBlank() && school.clockKnown(upcoming.period)) {
        val nextStart = careClockMinutes(school.periodStartOf(upcoming.period))
        if (nextStart != null && nextStart - nowMinutes in 0..35) {
            val lastRoom = today.asSequence()
                .filter { it != upcoming && it.room.isNotBlank() && it.room.trim() != upcoming.room.trim() && school.clockKnown(it.period) }
                .mapNotNull { lesson ->
                    val end = careClockMinutes(school.periodEndOf(lesson.period)) ?: return@mapNotNull null
                    if (end <= nextStart && nextStart - end in 0..25) end to lesson.room else null
                }
                .maxByOrNull { it.first }
            if (lastRoom != null) {
                return DailyCareHint(
                    "下一节要换教室",
                    "下一节在 ${upcoming.room.take(30)}，课间记得预留路上的时间。",
                    CareMood.Room,
                )
            }
        }
    }
    if (today.size >= 5 && nowMinutes in 7 * 60..18 * 60) {
        return DailyCareHint(
            "今天安排较满",
            "今天有 ${today.size} 节课，有空档时也给自己留一点休息时间。",
            CareMood.Busy,
        )
    }
    return null
}

/**
 * 首页智能情境贴士：结合当前时间、是否正在上课、今天晚课是否已结束、深夜熬夜、
 * 课前 60 分钟催课、周末无课、早八生存、满课强度、换教室、考试倒计时等全维度动态推送。
 *
 * 铁律：正在上晚课或晚课尚未结束前，绝不弹出明日课程剧透。
 */
fun smartDailyCareHint(
    snapshot: AppSnapshot,
    todaySlots: List<LessonSlot>,
    hero: LessonSlot?,
    inClass: Boolean,
    now: LocalDateTime,
    soonestExam: Pair<ExamItem, Int>? = null,
    remainingMinutes: Int? = null,
): DailyCareHint? {
    if (!snapshot.settings.dailyCareEnabled || !snapshot.hasTimetable || !snapshot.settings.hasTermStart()) return null
    val school = snapshot.resolved()
    val tone = snapshot.settings.resolvedCareToneMode()
    val nowMinutes = now.hour * 60 + now.minute
    val weekday = weekdayIndex(now.date)
    val seed = now.date.toEpochDays() * 17 + (now.hour / 2) + todaySlots.size
    val lastEnd = lastClassEndMinutes(todaySlots, school)
    val hasUnclockedToday = school.hasPeriodClock && todaySlots.any { !school.clockKnown(it.period) }
    val allFinished = todaySlots.isNotEmpty() && !inClass && !hasUnclockedToday &&
        (hero == null || (lastEnd != null && nowMinutes >= lastEnd))

    // 1. 临近考试（0~3天）最高优先级
    val examName = soonestExam?.first?.courseName?.trim()?.take(20).orEmpty()
    val examDays = soonestExam?.second
    if (examDays != null && examDays in 0..3 && examName.isNotBlank()) {
        return when (examDays) {
            0 -> when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint("今天考「$examName」，杂鱼稳住~♡", "别紧张到手抖啦！学生证、准考证和笔带齐，要是忘涂答题卡我可会笑你一学期♡", CareMood.Exam)
                CARE_TONE_FUN -> DailyCareHint("今天上考场，逢考必过！", "「$examName」就是今天！带齐学生证、准考证和笔，别忘涂答题卡～", CareMood.Exam)
                else -> DailyCareHint("今天有考试", "$examName · 出发前确认考场、时间和证件。", CareMood.Exam)
            }
            1 -> when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint("明天考「$examName」哦，杂鱼~", "平时摸鱼现在知道急了吧？今晚赶紧过一遍重点早点睡，明天别交白卷♡", CareMood.Exam)
                CARE_TONE_FUN -> DailyCareHint("明天考「$examName」，稳住！", "临时抱佛脚也比不抱强，今晚过一遍重点早点睡，明天稳过！", CareMood.Exam)
                else -> DailyCareHint("明天有考试", "$examName · 提前确认考场和座位信息。", CareMood.Exam)
            }
            else -> when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint("离考试只剩 $examDays 天咯~", "「$examName」马上就来验牌了，大杂鱼还不赶紧把 PPT 翻出来救命♡", CareMood.Exam)
                CARE_TONE_FUN -> DailyCareHint("考试倒计时 $examDays 天", "「$examName」近在眼前，PPT 和重点该翻出来救命啦！", CareMood.Exam)
                else -> DailyCareHint("$examDays 天后有考试", "$examName · 可提前规划复习节奏。", CareMood.Exam)
            }
        }
    }

    // 2. 连堂换教室（仅课间/课前 35 分钟内触发）
    if (!inClass && school.hasPeriodClock && hero != null && hero.room.isNotBlank() && school.clockKnown(hero.period)) {
        val nextStart = careClockMinutes(school.periodStartOf(hero.period))
        if (nextStart != null && nextStart - nowMinutes in 0..35) {
            val prevDifferentRoom = todaySlots.asSequence()
                .filter { it != hero && it.room.isNotBlank() && it.room.trim() != hero.room.trim() && school.clockKnown(it.period) }
                .mapNotNull { lesson ->
                    val end = careClockMinutes(school.periodEndOf(lesson.period)) ?: return@mapNotNull null
                    if (end <= nextStart && nextStart - end in 0..25) end to lesson.room else null
                }
                .maxByOrNull { it.first }
            if (prevDifferentRoom != null) {
                val room = displayRoomForCare(hero, snapshot.settings)
                return when (tone) {
                    CARE_TONE_MESUGAKI -> DailyCareHint("下节换教室，杂鱼快跑~♡", "下一节在 $room 哦，再磨蹭就要连滚带爬卡点进门啦~", CareMood.Room)
                    CARE_TONE_FUN -> DailyCareHint("下节换教室，速冲！", "下一节跑去 $room，收拾好东西出发，别走错教学楼啦～", CareMood.Room)
                    else -> DailyCareHint("下一节要换教室", "下一节在 $room，课间预留路上时间。", CareMood.Room)
                }
            }
        }
    }

    // 3. 深夜修仙提醒（23:20 ~ 04:59）：结合次日/当日早课给出精准提醒
    if (nowMinutes >= 23 * 60 + 20 || nowMinutes < 5 * 60) {
        val nextDate = if (nowMinutes < 5 * 60) now.date else now.date.plus(DatePeriod(days = 1))
        val nextDaySlots = snapshot.allSlots().forDate(nextDate, snapshot.settings, now.date, snapshot.scheduleAdjust, snapshot.holidays)
        val (firstClock, firstMins, firstSlot) = firstLessonInfo(nextDaySlots, school)
        val hasEarly = firstMins != null && firstMins <= 9 * 60 + 10
        val firstName = displayCourseForCare(firstSlot, snapshot.settings)
        val firstRoom = displayRoomForCare(firstSlot, snapshot.settings)
        val dayWord = if (nowMinutes < 5 * 60) "待会儿" else "明天"
        return when (tone) {
            CARE_TONE_MESUGAKI -> if (hasEarly && firstClock != null) {
                DailyCareHint(
                    "杂鱼~♡ 这么晚还不睡来看课表？",
                    pickNoticeCopy(NoticeScenario.Tomorrow, CARE_TONE_MESUGAKI, seed, firstClock, firstRoom, firstName),
                    CareMood.Night,
                )
            } else {
                DailyCareHint(
                    "杂鱼~♡ 这么晚还不睡？",
                    "虽然${dayWord}不用赶早八，但大杂鱼的黑眼圈又要加重啦，快放下手机睡觉♡",
                    CareMood.Night,
                )
            }
            CARE_TONE_FUN -> if (hasEarly && firstClock != null) {
                DailyCareHint(
                    pickVariant(seed, listOf("熬夜冠军还在盘课表？", "zako 这么晚了还不睡来看课表？", "深夜作息突击检查！")),
                    pickNoticeCopy(NoticeScenario.Tomorrow, CARE_TONE_FUN, seed, firstClock, firstRoom, firstName),
                    CareMood.Night,
                )
            } else {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("这么晚了还不睡来看课表？", "虽然${dayWord}不用赶早八，但发际线和黑眼圈经不起这么造，早点睡吧～", CareMood.Night),
                        DailyCareHint("深夜还在刷课表？", "课表不会半夜长出新课的，快给手机充电、也给自己充个电吧！", CareMood.Night),
                    ),
                )
            }
            else -> if (hasEarly && firstClock != null) {
                DailyCareHint("夜深了，早点休息", "$dayWord $firstClock 在 $firstRoom 有「$firstName」，注意保证睡眠。", CareMood.Night)
            } else {
                DailyCareHint("夜深了，注意休息", "已经很晚了，早点休息养足精神。", CareMood.Night)
            }
        }
    }

    // 4. 正在上课期间：绝不弹出晚间明日预告！只在今天最后一节课临近下课时送上鼓励
    if (inClass) {
        val isLastClass = hero != null && todaySlots.lastOrNull() == hero
        if (isLastClass && remainingMinutes != null && remainingMinutes in 1..25) {
            return when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint("再撑 $remainingMinutes 分钟就解放咯~", "这是今天最后一门课啦，杂鱼忍住别打瞌睡，下课再去耍♡", CareMood.Cheer)
                CARE_TONE_FUN -> DailyCareHint("再撑一下就解放啦！", "这是今天最后一门课，坚持 $remainingMinutes 分钟就能干饭回寝室！", CareMood.Cheer)
                else -> DailyCareHint("本节即将结束", "今天最后一节课还有 $remainingMinutes 分钟下课。", CareMood.Cheer)
            }
        }
        return null
    }

    // 5. 即将上课提醒（课前 60 分钟内）：接入 notice.json upcoming 完整文案池
    if (hero != null && school.hasPeriodClock && school.clockKnown(hero.period)) {
        val startClock = normalizeClock(school.periodStartOf(hero.period))
        val startMinutes = startClock?.let(::careClockMinutes)
        if (startClock != null && startMinutes != null) {
            val minsToStart = startMinutes - nowMinutes
            if (minsToStart in 1..60) {
                val courseName = displayCourseForCare(hero, snapshot.settings)
                val room = displayRoomForCare(hero, snapshot.settings)
                val detail = pickNoticeCopy(
                    scenario = NoticeScenario.Upcoming,
                    tone = tone,
                    seed = seed + hero.period.hashCode(),
                    time = startClock,
                    room = room,
                    course = courseName,
                    minutesToStart = minsToStart,
                )
                val title = when (tone) {
                    CARE_TONE_MESUGAKI -> "杂鱼快出门 · 还有 ${minsToStart} 分钟"
                    CARE_TONE_FUN -> if (minsToStart <= 15) "冲刺提醒 · 还有 ${minsToStart} 分钟" else "即将上课 · ${minsToStart} 分钟后"
                    else -> "即将上课 · ${minsToStart} 分钟后"
                }
                return DailyCareHint(
                    title = title,
                    detail = detail,
                    mood = if (minsToStart <= 15) CareMood.Busy else CareMood.Info,
                )
            }
        }
    }

    // 6. 周末无课快乐（周六/周日白天无课；周日 19:00 后切到明日周一课程预告）
    if (weekday >= 6 && todaySlots.isEmpty()) {
        val hasPractice = snapshot.practices.any { it.activeIn(teachingWeekOn(now.date, snapshot.settings, now.date)) }
        if (!hasPractice) {
            val sundayEvening = weekday == 7 && nowMinutes >= 19 * 60
            if (!sundayEvening) {
                val nextWeekFirst = findNextScheduledLesson(snapshot, now.date, now.date)
                val detail = if (nextWeekFirst != null) {
                    pickNoticeCopy(
                        scenario = NoticeScenario.Weekend,
                        tone = tone,
                        seed = seed,
                        time = nextWeekFirst.first,
                        room = nextWeekFirst.second,
                        course = nextWeekFirst.third,
                    )
                } else {
                    when (tone) {
                        CARE_TONE_MESUGAKI -> "今天没课哦，大杂鱼可别缩在宿舍发霉呀~♡"
                        CARE_TONE_FUN -> "今天无课一身轻，睡到自然醒、干饭、打游戏统统安排上～"
                        else -> "今天没有安排课程，好好休息。"
                    }
                }
                val title = when (tone) {
                    CARE_TONE_MESUGAKI -> "周末快乐，大杂鱼~♡"
                    CARE_TONE_FUN -> "周末到了，耍起！"
                    else -> "周末愉快"
                }
                return DailyCareHint(title, detail, CareMood.Weekend)
            }
        }
    }

    // 7. 晚间明日剧透：必须在 19:00 之后 且 今日所有课程（含晚课）都已结束后才展示！
    //    有作息学校存在未设时钟课程时严格尊重 !hasUnclockedToday；无作息学校 19:00 后直接允许次日预告。
    val afterAllTodayClasses = todaySlots.isEmpty() || allFinished || !school.hasPeriodClock
    if (nowMinutes >= 19 * 60 && afterAllTodayClasses) {
        return tomorrowCareHint(snapshot, now.date, tone = tone)
    }

    // 8. 今日课程已全部通关（白天/傍晚 < 19:00）
    if (allFinished && nowMinutes < 19 * 60) {
        if (weekday == 5) {
            val tomorrowHint = tomorrowCareHint(snapshot, now.date, tone = tone)
            if (tomorrowHint != null && tomorrowHint.mood == CareMood.Weekend) return tomorrowHint
        }
        return when (tone) {
            CARE_TONE_MESUGAKI -> DailyCareHint("下课解放咯，杂鱼~♡", "今天的 ${todaySlots.size} 节课总算熬完啦，勉强夸你一句今天没翘课♡", CareMood.Cheer)
            CARE_TONE_FUN -> pickVariant(
                seed,
                listOf(
                    DailyCareHint("今日课程已清零！", "今天的 ${todaySlots.size} 节课全部通关，接下来的自由时间归你～", CareMood.Cheer),
                    DailyCareHint("下课解放！", "${todaySlots.size} 节课圆满收工，奖励自己一顿好吃的吧！", CareMood.Cheer),
                ),
            )
            else -> DailyCareHint("今日课程已结束", "今天的 ${todaySlots.size} 节课已全部完成。", CareMood.Cheer)
        }
    }

    // 9. 早八/早课生存（06:00 ~ 09:15，且距离开课超过 60 分钟时兜底提示）
    if (nowMinutes in 6 * 60..9 * 60 + 15 && todaySlots.isNotEmpty()) {
        val (firstClock, firstMins, firstSlot) = firstLessonInfo(todaySlots, school)
        if (firstClock != null && firstMins != null && firstMins <= 9 * 60 + 10) {
            val firstName = displayCourseForCare(firstSlot, snapshot.settings)
            val firstRoom = displayRoomForCare(firstSlot, snapshot.settings)
            val minsAway = (firstMins - nowMinutes).coerceAtLeast(1)
            return DailyCareHint(
                title = when (tone) {
                    CARE_TONE_MESUGAKI -> "早八突击检查，杂鱼~♡"
                    CARE_TONE_FUN -> "早八人，早八魂！"
                    else -> "早课提醒"
                },
                detail = pickNoticeCopy(NoticeScenario.Upcoming, tone, seed, firstClock, firstRoom, firstName, minsAway),
                mood = if (tone == CARE_TONE_CALM) CareMood.Info else CareMood.Cheer,
            )
        }
    }

    // 10. 满课强度预警（>= 4 节大课）
    if (todaySlots.size >= 4 && nowMinutes in 7 * 60..17 * 60 + 30) {
        return when (tone) {
            CARE_TONE_MESUGAKI -> DailyCareHint("今天满课 ${todaySlots.size} 节，惨咯~♡", "连轴转 ${todaySlots.size} 节课，大杂鱼记得带好续命水和充电宝，别半路电量归零哦~", CareMood.Busy)
            CARE_TONE_FUN -> DailyCareHint("今日满课地狱 · ${todaySlots.size} 节", "今天连轴转 ${todaySlots.size} 节课，水杯和续命咖啡备好，课间记得回血！", CareMood.Busy)
            else -> DailyCareHint("今天安排较满", "今天有 ${todaySlots.size} 节课，有空档时记得适当休息。", CareMood.Busy)
        }
    }

    // 11. 工作日无课惊喜
    if (todaySlots.isEmpty() && weekday <= 5 && nowMinutes in 7 * 60..18 * 60 + 30) {
        val hasPractice = snapshot.practices.any { it.activeIn(teachingWeekOn(now.date, snapshot.settings, now.date)) }
        if (!hasPractice) {
            return when (tone) {
                CARE_TONE_MESUGAKI -> DailyCareHint("今天居然没课？便宜你了~♡", "工作日喜提无课日，杂鱼想睡懒觉还是去图书馆假装努力都随你咯~", CareMood.Weekend)
                CARE_TONE_FUN -> pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("今天没课，合法摆烂！", "工作日喜提无课日，补觉、自习还是出去逛逛全凭心情～", CareMood.Weekend),
                        DailyCareHint("今日零课程达成", "整天时间都属于自己，想卷想躺都随你！", CareMood.Weekend),
                    ),
                )
                else -> DailyCareHint("今天没有课", "可以自由安排今天的学习和休息时间。", CareMood.Info)
            }
        }
    }

    return null
}
