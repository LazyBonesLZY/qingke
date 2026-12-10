package cn.lazzyy.qingke.data

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus

enum class CareMood { Info, Exam, Room, Night, Weekend, Cheer, Busy }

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
    if (!school.hasPeriodClock || lessons.any { !school.clockKnown(it.period) }) {
        return Triple(null, null, lessons.firstOrNull())
    }
    val ordered = lessons.mapNotNull { slot ->
        val clock = normalizeClock(school.periodStartOf(slot.period)) ?: return@mapNotNull null
        val mins = careClockMinutes(clock) ?: return@mapNotNull null
        Triple(clock, mins, slot)
    }
    if (ordered.size != lessons.size) return Triple(null, null, lessons.firstOrNull())
    return ordered.minByOrNull { it.second } ?: Triple(null, null, lessons.firstOrNull())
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
 * 默认保持简洁风格以兼容既有调用与单测，传入 `tone = CARE_TONE_FUN` 启用整活趣味文案。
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
    fun lessons(date: LocalDate) = merged.forDate(date, snapshot.settings, today, snapshot.scheduleAdjust)
    val next = lessons(tomorrow)
    val funTone = tone == CARE_TONE_FUN
    val seed = today.toEpochDays()

    if (next.isEmpty()) {
        if (snapshot.practices.any { it.activeIn(teachingWeekOn(tomorrow, snapshot.settings, today)) }) return null
        val freeWeekend = weekdayIndex(today) == 5 &&
            lessons(today.plus(DatePeriod(days = 2))).isEmpty()
        return if (freeWeekend) {
            if (funTone) {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("周末到了，耍起！", "本周课程已清零，周六周日都没课，今晚狠狠放松～", CareMood.Weekend),
                        DailyCareHint("周末双休已就绪！", "明后两天全空，睡到自然醒还是出去逛街都安排上！", CareMood.Weekend),
                    ),
                )
            } else {
                DailyCareHint("明天没课，享受周末吧～", "周六和周日都没有课程安排。", CareMood.Weekend)
            }
        } else {
            if (funTone) {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("明天没课，直接开摆！", "明天课表空空如也，想睡懒觉就睡个够吧～", CareMood.Weekend),
                        DailyCareHint("明天喜提无课日", "不用定早八闹钟的感觉真爽，好好给自己放个假！", CareMood.Weekend),
                    ),
                )
            } else {
                DailyCareHint("明天没有课", "好好休息，也可以提前安排自己的时间。", CareMood.Weekend)
            }
        }
    }
    val school = snapshot.resolved()
    val (firstClock, firstMins, firstSlot) = firstLessonInfo(next, school)
    val firstName = firstSlot?.courseName?.take(16).orEmpty()
    val earlyMorning = firstMins != null && firstMins <= 9 * 60 + 10
    if (funTone) {
        return when {
            firstClock == null -> DailyCareHint(
                "明日剧透 · ${next.size} 节课",
                "部分节次时间还没设全，点进课表确认一下别跑空～",
                CareMood.Info,
            )
            earlyMorning -> pickVariant(
                seed,
                listOf(
                    DailyCareHint(
                        "明日早课警告 · ${next.size} 节",
                        "明早 $firstClock「$firstName」开场，多定两个闹钟别睡过头！",
                        CareMood.Busy,
                    ),
                    DailyCareHint(
                        "明天有早课 · 共 ${next.size} 节",
                        "$firstClock 就要见「$firstName」，今晚别修仙太晚呀～",
                        CareMood.Busy,
                    ),
                ),
            )
            else -> pickVariant(
                seed,
                listOf(
                    DailyCareHint(
                        "明日剧透 · ${next.size} 节课",
                        "明天 $firstClock 从「$firstName」开始，装备提前装包里～",
                        CareMood.Info,
                    ),
                    DailyCareHint(
                        "明日课表已送达 · ${next.size} 节",
                        "睡到自然醒！第一节 $firstClock 上「$firstName」，从容出发。",
                        CareMood.Info,
                    ),
                ),
            )
        }
    }
    return DailyCareHint(
        "明日课程 · ${next.size} 个上课时段",
        if (firstClock != null) "第一节 $firstClock 开始，记得提前准备。" else "课程时间未完整设置，请查看课表。",
        CareMood.Info,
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
    val eveningReady = nowMinutes >= maxOf(19 * 60, lastEnd ?: 0)
    if (eveningReady && tomorrow != null) return tomorrow
    if (upcoming != null && upcoming.room.isNotBlank()) {
        val nextStart = careClockMinutes(school.periodStartOf(upcoming.period))
        if (nextStart != null && nextStart - nowMinutes in 0..35) {
            val lastRoom = today.asSequence()
                .filter { it != upcoming && it.room.isNotBlank() && it.room.trim() != upcoming.room.trim() }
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
 * 周末无课、早八生存、满课强度、换教室、考试倒计时等全维度动态给出贴心或整活提醒。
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
    val funTone = tone == CARE_TONE_FUN
    val nowMinutes = now.hour * 60 + now.minute
    val weekday = weekdayIndex(now.date)
    val seed = now.date.toEpochDays() * 7 + (now.hour / 3)
    val lastEnd = lastClassEndMinutes(todaySlots, school)
    val allFinished = todaySlots.isNotEmpty() && !inClass && (hero == null || (lastEnd != null && nowMinutes >= lastEnd))

    // 1. 临近考试（0~3天）最高优先级
    val examName = soonestExam?.first?.courseName?.trim()?.take(20).orEmpty()
    val examDays = soonestExam?.second
    if (examDays != null && examDays in 0..3 && examName.isNotBlank()) {
        return when (examDays) {
            0 -> if (funTone) {
                DailyCareHint("今天上考场，逢考必过！", "「$examName」就是今天！带齐学生证、准考证和笔，别忘涂答题卡～", CareMood.Exam)
            } else {
                DailyCareHint("今天有考试", "$examName · 出发前确认考场、时间和证件。", CareMood.Exam)
            }
            1 -> if (funTone) {
                DailyCareHint("明天考「$examName」，稳住！", "临时抱佛脚也比不抱强，今晚过一遍重点早点睡，明天稳过！", CareMood.Exam)
            } else {
                DailyCareHint("明天有考试", "$examName · 提前确认考场和座位信息。", CareMood.Exam)
            }
            else -> if (funTone) {
                DailyCareHint("考试倒计时 $examDays 天", "「$examName」近在眼前，PPT 和重点该翻出来救命啦！", CareMood.Exam)
            } else {
                DailyCareHint("$examDays 天后有考试", "$examName · 可提前规划复习节奏。", CareMood.Exam)
            }
        }
    }

    // 2. 连堂换教室（仅课间/课前 35 分钟内触发）
    if (!inClass && hero != null && hero.room.isNotBlank()) {
        val nextStart = careClockMinutes(school.periodStartOf(hero.period))
        if (nextStart != null && nextStart - nowMinutes in 0..35) {
            val prevDifferentRoom = todaySlots.asSequence()
                .filter { it != hero && it.room.isNotBlank() && it.room.trim() != hero.room.trim() }
                .mapNotNull { lesson ->
                    val end = careClockMinutes(school.periodEndOf(lesson.period)) ?: return@mapNotNull null
                    if (end <= nextStart && nextStart - end in 0..25) end to lesson.room else null
                }
                .maxByOrNull { it.first }
            if (prevDifferentRoom != null) {
                val room = snapshot.settings.roomAliases[hero.room.trim()]?.trim()?.takeIf { it.isNotBlank() }
                    ?: hero.room.take(24)
                return if (funTone) {
                    DailyCareHint("下节换教室，速冲！", "下一节跑去 $room，收拾好东西出发，别走错教学楼啦～", CareMood.Room)
                } else {
                    DailyCareHint("下一节要换教室", "下一节在 $room，课间预留路上时间。", CareMood.Room)
                }
            }
        }
    }

    // 3. 深夜修仙提醒（23:20 ~ 04:59）：结合次日/当日早课给出精准调侃
    if (nowMinutes >= 23 * 60 + 20 || nowMinutes < 5 * 60) {
        val nextDate = if (nowMinutes < 5 * 60) now.date else now.date.plus(DatePeriod(days = 1))
        val nextDaySlots = snapshot.allSlots().forDate(nextDate, snapshot.settings, now.date, snapshot.scheduleAdjust)
        val (firstClock, firstMins, firstSlot) = firstLessonInfo(nextDaySlots, school)
        val hasEarly = firstMins != null && firstMins <= 9 * 60 + 10
        val firstName = firstSlot?.courseName?.take(14).orEmpty()
        val dayWord = if (nowMinutes < 5 * 60) "待会儿" else "明天"
        return if (funTone) {
            if (hasEarly && firstClock != null) {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint(
                            "zako 这么晚了还不睡来看课表？",
                            "$dayWord $firstClock 就要上「$firstName」，再刷手机早八直接灵魂出窍！",
                            CareMood.Night,
                        ),
                        DailyCareHint(
                            "杂鱼作息突击检查！",
                            "别算还能睡几小时了，$dayWord $firstClock 的「$firstName」已经在招手，速睡！",
                            CareMood.Night,
                        ),
                        DailyCareHint(
                            "熬夜冠军还在盘课表？",
                            "$dayWord $firstClock 早课预警，现在放下手机还能抢救一下精神状态～",
                            CareMood.Night,
                        ),
                    ),
                )
            } else {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint(
                            "zako 这么晚了还不睡来看课表？",
                            "虽然${dayWord}不用赶早八，但发际线和黑眼圈经不起这么造，早点睡吧～",
                            CareMood.Night,
                        ),
                        DailyCareHint(
                            "深夜还在刷课表？",
                            "课表不会半夜长出新课的，快给手机充电、也给自己充个电吧！",
                            CareMood.Night,
                        ),
                    ),
                )
            }
        } else {
            if (hasEarly && firstClock != null) {
                DailyCareHint("夜深了，早点休息", "$dayWord $firstClock 有「$firstName」，注意保证睡眠。", CareMood.Night)
            } else {
                DailyCareHint("夜深了，注意休息", "已经很晚了，早点休息养足精神。", CareMood.Night)
            }
        }
    }

    // 4. 正在上课期间：绝不弹出晚间明日预告！只在今天最后一节课临近下课时送上鼓励
    if (inClass) {
        val isLastClass = hero != null && todaySlots.lastOrNull() == hero
        if (isLastClass && remainingMinutes != null && remainingMinutes in 1..25) {
            return if (funTone) {
                DailyCareHint("再撑一下就解放啦！", "这是今天最后一门课，坚持 $remainingMinutes 分钟就能干饭回寝室！", CareMood.Cheer)
            } else {
                DailyCareHint("本节即将结束", "今天最后一节课还有 $remainingMinutes 分钟下课。", CareMood.Cheer)
            }
        }
        return null
    }

    // 5. 周末无课快乐（周六/周日白天无课，或周五下课后且周末全空）
    if (weekday >= 6 && todaySlots.isEmpty()) {
        val hasPractice = snapshot.practices.any { it.activeIn(teachingWeekOn(now.date, snapshot.settings, now.date)) }
        if (!hasPractice) {
            // 周日晚上 19:00 后切到明日周一课程预告，以免错过周一早八
            val sundayEvening = weekday == 7 && nowMinutes >= 19 * 60
            if (!sundayEvening) {
                return if (funTone) {
                    pickVariant(
                        seed,
                        listOf(
                            DailyCareHint("周末到了，耍起！", "今天无课一身轻，睡到自然醒、干饭、打游戏统统安排上～", CareMood.Weekend),
                            DailyCareHint("周末双休模式启动", "今天没有课程安排，合法摆烂时间，怎么开心怎么来！", CareMood.Weekend),
                        ),
                    )
                } else {
                    DailyCareHint("周末愉快", "今天没有安排课程，好好休息。", CareMood.Weekend)
                }
            }
        }
    }

    // 6. 晚间明日剧透：必须在 19:00 之后 且 今日所有课程（含晚课）都已结束后才展示！
    val afterAllTodayClasses = todaySlots.isEmpty() || allFinished || (lastEnd != null && nowMinutes >= lastEnd)
    if (nowMinutes >= 19 * 60 && afterAllTodayClasses) {
        return tomorrowCareHint(snapshot, now.date, tone = tone)
    }

    // 7. 今日课程已全部通关（白天/傍晚 < 19:00）
    if (allFinished && nowMinutes < 19 * 60) {
        if (weekday == 5) {
            val tomorrowHint = tomorrowCareHint(snapshot, now.date, tone = tone)
            if (tomorrowHint != null && tomorrowHint.mood == CareMood.Weekend) return tomorrowHint
        }
        return if (funTone) {
            pickVariant(
                seed,
                listOf(
                    DailyCareHint("今日课程已清零！", "今天的 ${todaySlots.size} 节课全部通关，接下来的自由时间归你～", CareMood.Cheer),
                    DailyCareHint("下课解放！", "${todaySlots.size} 节课圆满收工，奖励自己一顿好吃的吧！", CareMood.Cheer),
                ),
            )
        } else {
            DailyCareHint("今日课程已结束", "今天的 ${todaySlots.size} 节课已全部完成。", CareMood.Cheer)
        }
    }

    // 8. 早八/早课生存（06:00 ~ 09:15，且今天第一节 <= 09:10）
    if (nowMinutes in 6 * 60..9 * 60 + 15 && todaySlots.isNotEmpty()) {
        val (firstClock, firstMins, firstSlot) = firstLessonInfo(todaySlots, school)
        if (firstClock != null && firstMins != null && firstMins <= 9 * 60 + 10) {
            val firstName = firstSlot?.courseName?.take(14).orEmpty()
            return if (funTone) {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("早八人，早八魂！", "今天第一节 $firstClock「$firstName」，记得吃早餐，活着走出教室！", CareMood.Cheer),
                        DailyCareHint("早课冲锋号已吹响", "$firstClock 的「$firstName」等你签收，带杯热饮提提神～", CareMood.Cheer),
                    ),
                )
            } else {
                DailyCareHint("早课提醒", "今天第一节 $firstClock 上「$firstName」，注意别迟到。", CareMood.Info)
            }
        }
    }

    // 9. 满课强度预警（>= 4 节大课）
    if (todaySlots.size >= 4 && nowMinutes in 7 * 60..17 * 60 + 30) {
        return if (funTone) {
            DailyCareHint(
                "今日满课地狱 · ${todaySlots.size} 节",
                "今天连轴转 ${todaySlots.size} 节课，水杯和续命咖啡备好，课间记得回血！",
                CareMood.Busy,
            )
        } else {
            DailyCareHint("今天安排较满", "今天有 ${todaySlots.size} 节课，有空档时记得适当休息。", CareMood.Busy)
        }
    }

    // 10. 工作日无课惊喜
    if (todaySlots.isEmpty() && weekday <= 5 && nowMinutes in 7 * 60..18 * 60 + 30) {
        val hasPractice = snapshot.practices.any { it.activeIn(teachingWeekOn(now.date, snapshot.settings, now.date)) }
        if (!hasPractice) {
            return if (funTone) {
                pickVariant(
                    seed,
                    listOf(
                        DailyCareHint("今天没课，合法摆烂！", "工作日喜提无课日，补觉、自习还是出去逛逛全凭心情～", CareMood.Weekend),
                        DailyCareHint("今日零课程达成", "整天时间都属于自己，想卷想躺都随你！", CareMood.Weekend),
                    ),
                )
            } else {
                DailyCareHint("今天没有课", "可以自由安排今天的学习和休息时间。", CareMood.Info)
            }
        }
    }

    return null
}
