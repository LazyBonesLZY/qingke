package cn.lazzyy.qingke.data

enum class School(
    val id: String,
    val label: String,
    val jwxtName: String,
    val loginUrl: String,
    val changePasswordUrl: String,
    val supportsFreeRooms: Boolean,
    val hasPeriodClock: Boolean,
) {
    Gzus(
        id = "gzus",
        label = "广州软件学院",
        jwxtName = "正方",
        loginUrl = JWXT_LOGIN_URL,
        changePasswordUrl = JWXT_CHANGE_PASSWORD_URL,
        supportsFreeRooms = true,
        hasPeriodClock = true,
    ),
    Zhku(
        id = "zhku",
        label = "仲恺农业工程学院",
        jwxtName = "仲恺教务",
        loginUrl = ZHKU_LOGIN_URL,
        changePasswordUrl = ZHKU_CHANGE_PASSWORD_URL,
        supportsFreeRooms = false,
        hasPeriodClock = false,
    ),
    Gzist(
        id = "gzist",
        label = "广州理工学院",
        jwxtName = "理工教务",
        loginUrl = GZIST_CAS_LOGIN_URL,
        changePasswordUrl = GZIST_CHANGE_PASSWORD_URL,
        supportsFreeRooms = false,
        hasPeriodClock = false,
    ),
    Gdsty(
        id = "gdsty",
        label = "广东生态工程职业学院",
        jwxtName = "生态教务",
        loginUrl = GDTSY_AIC_LOGIN_URL,
        changePasswordUrl = GDTSY_CHANGE_PASSWORD_URL,
        supportsFreeRooms = false,
        hasPeriodClock = true,
    ),
    Zsc(
        id = "zsc",
        label = "电子科技大学中山学院",
        jwxtName = "中山学院教务",
        loginUrl = ZSC_LOGIN_URL,
        changePasswordUrl = ZSC_CHANGE_PASSWORD_URL,
        supportsFreeRooms = false,
        hasPeriodClock = true,
    ),
    Custom(
        id = "custom",
        label = "自定义教务",
        jwxtName = "自定义",
        loginUrl = "",
        changePasswordUrl = "",
        supportsFreeRooms = false,
        hasPeriodClock = false,
    );

    val periodBlocks: List<PeriodBlock>
        get() = when (this) {
            Gzus -> MajorPeriods
            Gzist, Custom -> MajorPeriodsUnclocked
            Zhku -> ZhkuPeriods
            Gdsty -> GdstyPeriods
            Zsc -> ZscPeriods
        }

    val showsCaptcha: Boolean
        get() = this == Gzist || this == Gzus || this == Gdsty

    val requiresCaptcha: Boolean
        get() = this == Gzist || this == Gdsty

    val captchaHint: String
        get() = when (this) {
            Gzist -> "门户算术验证码，填得数"
            Gzus -> "教务验证码，登录多了会要"
            Gdsty -> "综合系统验证码，4 位数字"
            Zhku, Zsc, Custom -> ""
        }

    companion object {
        val Default = Gzus

        fun of(id: String): School = entries.firstOrNull { it.id == id } ?: Default
    }
}

val MajorPeriodsUnclocked: List<PeriodBlock> =
    MajorPeriods.map { it.copy(start = "", end = "") }

val ZhkuPeriods = listOf(
    PeriodBlock(1, "1-2", "", "", "上午"),
    PeriodBlock(2, "3-4", "", "", "上午"),
    PeriodBlock(3, "5", "", "", "中午"),
    PeriodBlock(4, "6-7", "", "", "下午"),
    PeriodBlock(5, "8-9", "", "", "下午"),
    PeriodBlock(6, "10-12", "", "", "晚上"),
)

// 教务课表页每行节次都带着起止时间，照抄，不要自己编。
val GdstyPeriods = listOf(
    PeriodBlock(1, "1-2", "08:30", "09:50", "上午"),
    PeriodBlock(2, "3-4", "10:20", "11:50", "上午"),
    PeriodBlock(3, "中午", "12:20", "13:50", "中午"),
    PeriodBlock(4, "5-6", "14:10", "15:40", "下午"),
    PeriodBlock(5, "7-8", "16:00", "17:30", "下午"),
    PeriodBlock(6, "9-10", "18:30", "20:00", "晚上"),
    PeriodBlock(7, "11-12", "20:10", "21:40", "晚上"),
)

/**
 * 电子科技大学中山学院：作息来自校方公布的时间表（早读 07:20–08:00，晚修 19:30–21:10）。
 *
 * 一号楼和四号楼共用一套时间；课表按 1-2 / 3-4 / 5-6 / 7-8 / 9-10 / 11-12 这六个大节排，
 * 所以块按大节切，起止取该大节第一节开始到第二节下课。
 */
val ZscPeriods = listOf(
    PeriodBlock(1, "1-2", "08:00", "09:40", "上午"),
    PeriodBlock(2, "3-4", "10:00", "11:40", "上午"),
    PeriodBlock(3, "5-6", "14:30", "16:10", "下午"),
    PeriodBlock(4, "7-8", "16:20", "18:00", "下午"),
    PeriodBlock(5, "9-10", "18:40", "20:20", "晚上"),
    PeriodBlock(6, "11-12", "20:30", "22:10", "晚上"),
)

fun AppSettings.school(): School = School.of(schoolId)

fun AppSnapshot.school(): School = settings.school()

fun AppSettings.gzusUsesCas(): Boolean = school() == School.Gzus && gzusLoginChannel == GZUS_LOGIN_CAS

/**
 * 会话会自己过期的门户，前台要隔几分钟打一下并在回前台时即时续活。
 * 广软（统一身份认证 CAS 与正方教务直连）、广生态和中山学院均需保活。
 */
fun AppSettings.needsKeepAlive(): Boolean =
    school() == School.Gzus || school() == School.Gdsty || school() == School.Zsc

fun AppSnapshot.showsGzusHall(): Boolean = settings.school() == School.Gzus

data class ResolvedSchool(
    val id: String,
    val enum: School,
    val label: String,
    val jwxtName: String,
    val loginUrl: String,
    val changePasswordUrl: String,
    val supportsFreeRooms: Boolean,
    val hasPeriodClock: Boolean,
    val showsCaptcha: Boolean,
    val requiresCaptcha: Boolean,
    val captchaHint: String,
    val periodBlocks: List<PeriodBlock>,
    val kind: String,
    val origin: String,
    val loginName: String,
) {
    val supportsCoursePick: Boolean get() = kind == "zhengfang"
}

private fun AppSettings.resolvedBase(): ResolvedSchool {
    val item = school()
    if (item == School.Gzus && gzusUsesCas()) {
        return ResolvedSchool(
            id = item.id,
            enum = item,
            label = item.label,
            jwxtName = item.jwxtName,
            loginUrl = GZUS_CAS_LOGIN_URL,
            changePasswordUrl = GZUS_CAS_PASSWORD_URL,
            supportsFreeRooms = item.supportsFreeRooms,
            hasPeriodClock = item.hasPeriodClock,
            showsCaptcha = true,
            requiresCaptcha = true,
            captchaHint = "门户算术验证码，填得数",
            periodBlocks = item.periodBlocks,
            kind = "zhengfang",
            origin = JWXT_ORIGIN,
            loginName = "统一身份认证",
        )
    }
    if (item != School.Custom) {
        return ResolvedSchool(
            id = item.id,
            enum = item,
            label = item.label,
            jwxtName = item.jwxtName,
            loginUrl = item.loginUrl,
            changePasswordUrl = item.changePasswordUrl,
            supportsFreeRooms = item.supportsFreeRooms,
            hasPeriodClock = item.hasPeriodClock,
            showsCaptcha = item.showsCaptcha,
            requiresCaptcha = item.requiresCaptcha,
            captchaHint = item.captchaHint,
            periodBlocks = item.periodBlocks,
            kind = when (item) {
                School.Zhku -> "kingosoft"
                School.Gzist -> "lyuap"
                School.Gdsty -> "kingosoft"
                School.Zsc -> "kingosoft"
                else -> "zhengfang"
            },
            origin = when (item) {
                School.Gzus -> JWXT_ORIGIN
                School.Zhku -> "https://edu-admin.zhku.edu.cn"
                School.Gzist -> GZIST_JWXT_ORIGIN
                School.Gdsty -> GDTSY_JWXT_ORIGIN
                School.Zsc -> ZSC_ORIGIN
                School.Custom -> ""
            },
            loginName = item.jwxtName,
        )
    }
    val cfg = customJwxt
    val origin = cfg.originClean()
    val kind = cfg.normalizedKind()
    val login = cfg.loginUrl.trim().ifBlank {
        when (kind) {
            "kingosoft" -> if (origin.isBlank()) "" else "$origin/Logon.do?method=logon"
            "lyuap" -> cfg.casOrigin.trim().ifBlank { origin }
            else -> if (origin.isBlank()) "" else "$origin/jwglxt/xtgl/login_slogin.html"
        }
    }
    val change = cfg.changePasswordUrl.trim().ifBlank {
        when (kind) {
            "kingosoft" -> if (origin.isBlank()) "" else "$origin/jsxsd/grsz/grsz_xgmm"
            "lyuap" -> cfg.casOrigin.trim()
            else -> if (origin.isBlank()) "" else "$origin/jwglxt/xtgl/mmgl_xgMm.html"
        }
    }
    return ResolvedSchool(
        id = item.id,
        enum = item,
        label = cfg.name.trim().ifBlank { item.label },
        jwxtName = cfg.name.trim().ifBlank { "自定义教务" },
        loginUrl = login,
        changePasswordUrl = change,
        supportsFreeRooms = cfg.supportsFreeRooms && kind == "zhengfang",
        hasPeriodClock = cfg.hasPeriodClock,
        showsCaptcha = cfg.showsCaptcha || kind == "lyuap" || (kind == "zhengfang" && cfg.requiresCaptcha),
        requiresCaptcha = cfg.requiresCaptcha || kind == "lyuap",
        captchaHint = cfg.captchaHint.trim().ifBlank {
            when (kind) {
                "lyuap" -> "门户验证码"
                "zhengfang" -> "教务验证码"
                else -> ""
            }
        },
        periodBlocks = when {
            kind == "kingosoft" -> ZhkuPeriods
            cfg.hasPeriodClock -> MajorPeriods
            else -> MajorPeriodsUnclocked
        },
        kind = kind,
        origin = origin,
        loginName = cfg.name.trim().ifBlank { "自定义教务" },
    )
}

private fun inferBandForPeriod(label: String, startClock: String): String {
    val span = parsePeriodSpan(label)
    if (span != null && span.start == 0 && span.end == 0) return "早读"
    val startMin = normalizeClock(startClock)?.let {
        it.substringBefore(":").toInt() * 60 + it.substringAfter(":").toInt()
    }
    if (startMin != null) {
        return when {
            startMin < 8 * 60 -> "早读"
            startMin < 12 * 60 -> "上午"
            startMin < 14 * 60 -> "中午"
            startMin < 18 * 60 -> "下午"
            else -> "晚上"
        }
    }
    val start = span?.start ?: return if (label.contains("中午")) "中午" else "上午"
    return when {
        start == 0 -> "早读"
        start <= 4 -> "上午"
        start <= 12 -> "下午"
        else -> "晚上"
    }
}

private fun parseClockPair(raw: String?): Pair<String, String>? {
    val parts = raw?.trim().orEmpty().split("-", limit = 2)
    if (parts.size != 2) return null
    val start = normalizeClock(parts[0]) ?: return null
    val end = normalizeClock(parts[1]) ?: return null
    return if (end > start) start to end else null
}

private fun PeriodBlock.splitExcluding(exclude: PeriodSpan): List<PeriodBlock> {
    val bSpan = parsePeriodSpan(label) ?: return listOf(this)
    if (exclude.end < bSpan.start || exclude.start > bSpan.end) return listOf(this)
    val hasClock = start.isNotBlank() && end.isNotBlank()
    val out = mutableListOf<PeriodBlock>()
    fun addSlice(rStart: Int, rEnd: Int) {
        val sliceLabel = if (rStart == rEnd) "$rStart" else "$rStart-$rEnd"
        val sliceStart: String
        val sliceEnd: String
        if (hasClock) {
            val s = if (rStart == bSpan.start) start else sectionTime(rStart)?.first.orEmpty()
            val e = if (rEnd == bSpan.end) end else sectionTime(rEnd)?.second.orEmpty()
            if (s.isNotBlank() && e.isNotBlank() && e > s) {
                sliceStart = s
                sliceEnd = e
            } else {
                sliceStart = ""
                sliceEnd = ""
            }
        } else {
            sliceStart = ""
            sliceEnd = ""
        }
        out += PeriodBlock(
            index = 0,
            label = sliceLabel,
            start = sliceStart,
            end = sliceEnd,
            band = inferBandForPeriod(sliceLabel, sliceStart),
        )
    }
    if (bSpan.start < exclude.start) addSlice(bSpan.start, minOf(bSpan.end, exclude.start - 1))
    if (bSpan.end > exclude.end) addSlice(maxOf(bSpan.start, exclude.end + 1), bSpan.end)
    return out
}

/**
 * 动态扩展节次块：
 * 1. 先按 [times] 显式作息键更新、拆分或新增节次块（支持单节、3 节、跨边界、自定义强智大节及「中午」等命名块）；
 * 2. 再按 [extraPeriods]（实际课程或调课目标）补齐第 0 节（早读）、稀疏空洞与任意超出上限的节次块。
 */
private fun ResolvedSchool.expandBlocks(
    times: Map<String, String> = emptyMap(),
    extraPeriods: Iterable<String> = emptyList(),
): Pair<ResolvedSchool, Boolean> {
    val merged = periodBlocks.toMutableList()
    var appliedClock = false
    var structureChanged = false

    fun coveredSections(): Set<Int> = merged.flatMap { b ->
        val span = parsePeriodSpan(b.label)
        if (span != null) (span.start..span.end).toList() else emptyList()
    }.toSet()

    // 1. 先按显式作息键更新/拆分/补块；仅吸纳带合法起止时间的作息项，避免无效字符串凭空造出幽灵空块。
    for ((rawKey, rawVal) in times) {
        val pair = parseClockPair(rawVal) ?: continue
        val canonical = canonicalPeriodLabel(rawKey)
        if (canonical.isBlank()) continue
        val exactIdx = merged.indexOfFirst { canonicalPeriodLabel(it.label) == canonical }
        if (exactIdx >= 0) {
            merged[exactIdx] = merged[exactIdx].copy(start = pair.first, end = pair.second)
            appliedClock = true
            continue
        }
        val span = parsePeriodSpan(canonical)
        if (span == null) {
            merged += PeriodBlock(
                index = 0,
                label = canonical,
                start = pair.first,
                end = pair.second,
                band = inferBandForPeriod(canonical, pair.first),
            )
            appliedClock = true
            structureChanged = true
            continue
        }
        val next = ArrayList<PeriodBlock>(merged.size + 2)
        for (block in merged) {
            next += block.splitExcluding(span)
        }
        next += PeriodBlock(
            index = 0,
            label = canonical,
            start = pair.first,
            end = pair.second,
            band = inferBandForPeriod(canonical, pair.first),
        )
        merged.clear()
        merged += next
        appliedClock = true
        structureChanged = true
    }

    // 2. 再按实际课程与调课目标补足缺口（含第 0 节早读、「中午」命名块、稀疏自定义作息空洞与任意超上限节次）
    if (extraPeriods.any { it.trim() == "中午" } && merged.none { it.label.trim() == "中午" }) {
        merged += PeriodBlock(index = 0, label = "中午", start = "", end = "", band = "中午")
        structureChanged = true
    }
    val neededSpans = extraPeriods.mapNotNull(::parsePeriodSpan)
    if (neededSpans.isNotEmpty()) {
        val covered = coveredSections().toMutableSet()
        if (neededSpans.any { it.start == 0 } && 0 !in covered) {
            merged += PeriodBlock(index = 0, label = "0", start = "", end = "", band = "早读")
            covered += 0
            structureChanged = true
        }
        val missingSections = neededSpans
            .flatMap { s -> (s.start..s.end).asSequence().filter { it > 0 && it !in covered }.toList() }
            .distinct()
            .sorted()
        var idx = 0
        while (idx < missingSections.size) {
            val cur = missingSections[idx]
            val canPair = idx + 1 < missingSections.size && missingSections[idx + 1] == cur + 1
            val nextEnd = if (canPair) cur + 1 else cur
            val label = if (cur == nextEnd) "$cur" else "$cur-$nextEnd"
            merged += PeriodBlock(
                index = 0,
                label = label,
                start = "",
                end = "",
                band = inferBandForPeriod(label, ""),
            )
            structureChanged = true
            idx += if (canPair) 2 else 1
        }
    }

    if (!appliedClock && !structureChanged) return this to false
    val sorted = merged
        .sortedBy { periodSortKey(it.label) }
        .mapIndexed { idx, b -> b.copy(index = idx + 1) }
    return copy(periodBlocks = sorted) to appliedClock
}

/**
 * 把 "HH:mm-HH:mm" 形式的节次时间套到节次块上（同时自动吸纳或按差集拆分重排节次块）。返回是否真的改到了东西。
 */
private fun ResolvedSchool.applyPeriodTimes(times: Map<String, String>): Pair<ResolvedSchool, Boolean> {
    if (times.isEmpty()) return this to false
    // 若学校原本不自带作息（如广科/未勾作息的自定义学校），先清空占位预设里的时钟，
    // 防止仅添加一个早读或单节时间时意外把其余 1-16 节泄露成默认时钟。
    val base = if (hasPeriodClock) {
        this
    } else {
        copy(periodBlocks = periodBlocks.map { it.copy(start = "", end = "") })
    }
    val (expanded, appliedClock) = base.expandBlocks(times = times)
    return if (appliedClock) expanded to true else this to false
}

/**
 * 套用同步时从教务抄下来的节次时间（优先级低于手动覆盖）。
 * 教务页里有时间就说明这所学校确实有作息，顺手把 hasPeriodClock 打开。
 */
fun ResolvedSchool.withFetchedPeriodTimes(times: Map<String, String>): ResolvedSchool {
    val (patched, appliedClock) = applyPeriodTimes(times)
    return if (appliedClock) patched.copy(hasPeriodClock = true) else patched
}

/**
 * 在学校预设之上套用用户自定义的节次时间（键为节次块标签，值为 "HH:mm-HH:mm"）。
 * 只要用户改过任意一节有效时间，就认为他要看时间，把 hasPeriodClock 打开。
 */
fun ResolvedSchool.withPeriodTimeOverrides(overrides: Map<String, String>): ResolvedSchool {
    val (patched, appliedClock) = applyPeriodTimes(overrides)
    return if (appliedClock) patched.copy(hasPeriodClock = true) else patched
}

/** 根据实际课程与调课目标补齐第 0 节（早读）及任意超出预设上限的节次块。 */
fun ResolvedSchool.withDynamicPeriods(
    slots: List<LessonSlot>,
    adjustments: List<CourseAdjustment> = emptyList(),
): ResolvedSchool {
    val extra = buildList {
        slots.forEach { if (it.period.isNotBlank()) add(it.period) }
        adjustments.forEach { if (it.toPeriod.isNotBlank()) add(it.toPeriod) }
    }
    return expandBlocks(extraPeriods = extra).first
}

/** 只看学校预设，不叠加任何覆盖。 */
fun AppSettings.resolved(): ResolvedSchool = resolvedBase()

/**
 * 完整解析：学校预设 → 教务自动获取 → 用户手动覆盖 → 按实际课程/调课弹性扩展节次。
 */
fun AppSnapshot.resolved(): ResolvedSchool = settings.resolvedBase()
    .withFetchedPeriodTimes(profile.periodTimes)
    .withPeriodTimeOverrides(settings.periodTimeOverrides)
    .withDynamicPeriods(allSlots(), settings.courseAdjustments)

interface SchoolPortal {
    val supportsFreeRooms: Boolean
    suspend fun fetchCaptcha(): LoginCaptcha? = null
    suspend fun login(
        studentId: String,
        password: String,
        captcha: String = "",
        captchaId: String = "",
    ): Result<Unit>
    suspend fun fetchTermCalendar(): TermCalendar
    /** 查询指定学年学期的周历（第 1 周周一与教学周数）；不支持按学期查询的教务返回 null。 */
    suspend fun fetchTermCalendar(year: String, term: String): TermCalendar? = null
    suspend fun fetchTimetable(year: String, term: String): Triple<StudentProfile, List<LessonSlot>, List<PracticeCourse>>
    suspend fun fetchGrades(): List<GradeItem>
    suspend fun fetchExams(year: String, term: String): List<ExamItem>
    suspend fun fetchFreeRooms(year: String, term: String, weekday: String, start: String, end: String): List<FreeRoom>
    suspend fun fetchNotices(): List<NoticeItem>
    suspend fun fetchNoticeDetail(id: String): NoticeItem
    suspend fun keepAlive(): Boolean = true
    /** 强智那套会话是页面上探的，别的门户不用管。 */
    suspend fun ensureSession() {}
    suspend fun fetchHall(): HallSnapshot? = null
    suspend fun fetchLeaveForm(affairId: String = ""): LeaveForm? = null
    suspend fun submitLeave(form: LeaveForm, values: Map<String, String>): String =
        error("这所学校没有请假接口")
    suspend fun fetchLeaveTrace(instanceId: String): List<LeaveStep> = emptyList()
    suspend fun fetchUtility(bind: UtilityBind = UtilityBind(), sno: String = ""): UtilitySnapshot? = null
    suspend fun fetchUtilityOptions(level: String, parentId: String = ""): List<UtilityOption> = emptyList()
    val supportsCoursePick: Boolean get() = false
    suspend fun fetchCoursePickScopes(): List<CoursePickScope> = emptyList()
    suspend fun fetchCoursePickOffers(
        scope: CoursePickScope,
        keyword: String = "",
        start: Int = 0,
        pageSize: Int = 50,
    ): List<CoursePickOffer> = emptyList()
    suspend fun fetchCoursePickSections(offer: CoursePickOffer): List<CoursePickSection> = emptyList()
    suspend fun selectCoursePick(offer: CoursePickOffer, section: CoursePickSection): String =
        error("这所学校没有正方自主选课")
    suspend fun fetchCoursePicked(scope: CoursePickScope): List<CoursePickOffer> = emptyList()
    suspend fun logout()
}

fun zhkuTermId(year: String, term: String): String {
    val compact = year.trim()
    val half = when (term.trim()) {
        "12", "2" -> "2"
        "16", "3" -> "3"
        else -> "1"
    }
    val parts = compact.split("-").filter { it.isNotBlank() }
    if (parts.size >= 3) return compact
    if (parts.size == 2) return "${parts[0]}-${parts[1]}-$half"
    val start = compact.toIntOrNull() ?: return ""
    return "$start-${start + 1}-$half"
}

fun parseZhkuTerm(xnxqid: String): Pair<String, String> {
    // 周历页没选中学期时拿到的是空串。以前这里也回 "1"，mergeCalendar 只对空串回落，
    // 下学期就被强行改成第 1 学期，课表、考试都按上学期去拉。
    // 强智第 3 学期（"3"）归一化为无歧义码 "16"，避免与正方第 1 学期（"3"）冲突。
    if (xnxqid.isBlank()) return "" to ""
    val parts = xnxqid.trim().split("-")
    if (parts.size < 3) return xnxqid.trim() to "1"
    val rawTerm = parts.last().trim()
    val normalizedTerm = if (rawTerm == "3") "16" else rawTerm
    return parts[0].trim() to normalizedTerm
}
