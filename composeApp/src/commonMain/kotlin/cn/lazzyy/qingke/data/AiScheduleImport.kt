package cn.lazzyy.qingke.data

/**
 * AI 识别课表文本导入。
 * 让未内置教务系统的高校同学，把教务截图/网页文字发给任意 AI（DeepSeek、豆包、Kimi 等），
 * 按简洁格式整理后一键导入青课自定义课表，不绑定任何第三方私有文件格式。
 */

const val AI_SCHEDULE_IMPORT_PROMPT: String = """请帮我把课表整理成下面这种纯文本格式，每行一节课，使用竖线 | 分隔 7 列，不要输出多余解释、表头或 Markdown 代码块：
课程名称|教室|教师|星期几|开始节次|结束节次|周次

规则：
1. 星期几填 1-7 的数字（1=周一 … 7=周日）。
2. 开始节次、结束节次填数字，0 表示早读（可填 0|0），常规课程填 1|2、3|4 等，不限制最大节数。
3. 周次支持 1-16、1-15(单)、2-16(双)、1-4,8-12 这样的格式。
4. 教室或教师不清楚时留空即可，保持 6 个竖线。
5. 如果课表里有明确的节次作息时间，可在最后另起行写：作息|0|07:30-08:15 或 作息|1-2|08:30-10:05

示例：
高等数学|教A-201|张老师|1|1|2|1-16
大学英语|外语楼305|李老师|3|3|4|1-15(单)
作息|1-2|08:30-10:05"""

data class AiScheduleImportResult(
    val slots: List<LessonSlot>,
    val periodTimes: Map<String, String> = emptyMap(),
    val warnings: List<String> = emptyList(),
)

private val AiWeekdayPrefix = Regex("""^(?:星期|周)""")
private val AiRangeClock = Regex("""(\d{1,2}[:：]\d{2})\s*[-~–—到至]\s*(\d{1,2}[:：]\d{2})""")

fun parseAiScheduleText(raw: String): AiScheduleImportResult {
    val lines = raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .filterNot { it.startsWith("```") || it.startsWith("#") || it.startsWith("//") }
        .toList()
    if (lines.isEmpty()) return AiScheduleImportResult(emptyList())

    val slots = mutableListOf<LessonSlot>()
    val periodTimes = linkedMapOf<String, String>()
    val warnings = mutableListOf<String>()

    lines.forEachIndexed { idx, originalLine ->
        val lineNo = idx + 1
        val line = originalLine
            .replace('｜', '|')
            .replace('\t', '|')
            .trim()
        if (!line.contains('|')) return@forEachIndexed
        val parts = line.split('|').map { it.trim() }
        if (parts.isEmpty()) return@forEachIndexed

        // 跳过表头行
        val head = parts[0]
        if (head == "课程名称" || head == "课程" || head.equals("course", ignoreCase = true)) {
            return@forEachIndexed
        }

        // 作息时间行：作息|1-2|08:30-10:05
        if (head == "作息" || head == "节次时间" || head.equals("time", ignoreCase = true)) {
            if (parts.size >= 3) {
                val blockLabel = normalizePeriodBlockLabel(parts[1])
                val range = normalizeClockRange(parts[2])
                if (blockLabel != null && range != null) {
                    periodTimes[blockLabel] = range
                } else {
                    warnings += "第 $lineNo 行作息格式未能识别：$originalLine"
                }
            }
            return@forEachIndexed
        }

        if (parts.size < 6) {
            warnings += "第 $lineNo 行列数不足（需 7 列）：$originalLine"
            return@forEachIndexed
        }
        val name = parts[0]
        if (name.isBlank()) {
            warnings += "第 $lineNo 行缺少课程名称"
            return@forEachIndexed
        }
        val room = parts.getOrElse(1) { "" }
        val teacher = parts.getOrElse(2) { "" }
        val weekday = parseAiWeekday(parts.getOrElse(3) { "" })
        if (weekday !in 1..7) {
            warnings += "第 $lineNo 行「$name」星期几无效：${parts.getOrElse(3) { "" }}"
            return@forEachIndexed
        }
        val startSection: Int?
        val endSection: Int?
        val rawWeeks: String
        if (parts.size == 6 && parseSectionNumber(parts[4]) == null) {
            // 兼容 AI 合并起止节次输出的 6 列格式：课程|教室|教师|星期|3-4|5-12(双)
            val mergedSpan = parsePeriodSpan(parts[4])
            if (mergedSpan == null) {
                warnings += "第 $lineNo 行「$name」节次无效：${parts[4]}"
                return@forEachIndexed
            }
            startSection = mergedSpan.start
            endSection = mergedSpan.end
            rawWeeks = parts[5].trim()
            if (rawWeeks.isBlank()) {
                warnings += "第 $lineNo 行「$name」缺少周次"
                return@forEachIndexed
            }
        } else {
            startSection = parseSectionNumber(parts.getOrElse(4) { "" })
            val rawEnd = parts.getOrElse(5) { "" }.trim()
            endSection = if (rawEnd.isEmpty()) startSection else parseSectionNumber(rawEnd)
            if (startSection == null || endSection == null || startSection !in 0..99 || endSection !in startSection..99) {
                warnings += "第 $lineNo 行「$name」节次无效：${parts.getOrElse(4) { "" }}-${parts.getOrElse(5) { "" }}"
                return@forEachIndexed
            }
            rawWeeks = parts.getOrElse(6) { "1-16" }.ifBlank { "1-16" }
        }
        val parsedWeeks = parseWeekSet(rawWeeks)
        if (parsedWeeks.isEmpty()) {
            warnings += "第 $lineNo 行「$name」周次未能识别：$rawWeeks"
            return@forEachIndexed
        }
        val normalizedWeeks = formatWeeksLabel(rawWeeks)
        val period = if (startSection == endSection) "$startSection" else "$startSection-$endSection"
        val idHash = name.trim().hashCode().toUInt().toString(16)
        slots += LessonSlot(
            courseId = "ai-$idHash",
            courseName = name,
            credit = "",
            teacher = teacher,
            room = room,
            weekday = weekday,
            weekdayName = "星期${WeekdayNames.getOrElse(weekday - 1) { "一" }}",
            period = period,
            periodLabel = periodText(period),
            weeks = normalizedWeeks,
        )
    }

    val deduped = slots.distinctBy {
        "${it.courseName.trim()}|${it.weekday}|${it.period}|${parseWeekSet(it.weeks).sorted()}|${it.room.trim()}"
    }
    return AiScheduleImportResult(
        slots = deduped,
        periodTimes = periodTimes,
        warnings = warnings,
    )
}

/** 合并导入的课程到现有自定义课表；overwrite=true 时覆盖旧自定义课程，false 时按课名+星期+节次+周次去重追加。 */
fun mergeImportedSlots(
    existing: List<LessonSlot>,
    incoming: List<LessonSlot>,
    overwrite: Boolean,
): List<LessonSlot> {
    if (overwrite) return incoming
    val keys = existing.mapTo(HashSet()) { slotMergeKey(it) }
    val out = existing.toMutableList()
    incoming.forEach { slot ->
        if (keys.add(slotMergeKey(slot))) {
            out += slot
        }
    }
    return out
}

private fun slotMergeKey(slot: LessonSlot): String =
    "${slot.courseName.trim()}|${slot.weekday}|${slot.period.trim()}|${parseWeekSet(slot.weeks).sorted()}|${slot.room.trim()}"

private fun parseAiWeekday(raw: String): Int {
    val clean = raw.trim().replace(AiWeekdayPrefix, "")
    clean.toIntOrNull()?.takeIf { it in 1..7 }?.let { return it }
    return when (clean) {
        "一", "Mon", "MON", "Monday" -> 1
        "二", "Tue", "TUE", "Tuesday" -> 2
        "三", "Wed", "WED", "Wednesday" -> 3
        "四", "Thu", "THU", "Thursday" -> 4
        "五", "Fri", "FRI", "Friday" -> 5
        "六", "Sat", "SAT", "Saturday" -> 6
        "日", "天", "Sun", "SUN", "Sunday" -> 7
        else -> 0
    }
}

private val AiSingleSection = Regex("""^(?:第\s*)?(\d{1,2})(?:\s*节)?$""")

private fun parseSectionNumber(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed == "早读" || trimmed == "早自习" || trimmed == "晨读") return 0
    val match = AiSingleSection.matchEntire(trimmed) ?: return null
    return match.groupValues[1].toIntOrNull()?.takeIf { it in 0..99 }
}

private fun normalizePeriodBlockLabel(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed == "中午") return "中午"
    val span = parsePeriodSpan(trimmed) ?: return null
    return canonicalPeriodLabel(if (span.start == span.end) "${span.start}" else "${span.start}-${span.end}")
}

private fun normalizeClockRange(raw: String): String? {
    val match = AiRangeClock.find(raw.trim()) ?: return null
    val start = normalizeClock(match.groupValues[1]) ?: return null
    val end = normalizeClock(match.groupValues[2]) ?: return null
    return if (end > start) "$start-$end" else null
}

private fun formatWeeksLabel(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.contains("周")) trimmed else "${trimmed}周"
}
