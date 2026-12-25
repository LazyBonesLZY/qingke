package cn.lazzyy.qingke.data

fun GradeItem.resolvedGpa(): Double? {
    gpa.toDoubleOrNull()?.let { return it }
    return gpaFromScore(score)
}

fun gpaFromScore(raw: String): Double? {
    val text = raw.trim()
    if (text.isBlank()) return null
    // 等级按 numericScore 的折算分（95/85/75/65）走同一条「分数/10-5」公式，
    // 否则「优秀」的绩点比 95 分低 0.5，等级制课程会被系统性压低。
    when (text) {
        "优秀", "优" -> return 4.5
        "良好", "良" -> return 3.5
        "中等", "中" -> return 2.5
        "及格", "合格", "通过" -> return 1.5
        "不及格", "不合格", "不通过" -> return 0.0
    }
    val score = text.toDoubleOrNull() ?: return null
    if (score < 60.0) return 0.0
    return ((score / 10.0) - 5.0).coerceIn(1.0, 5.0)
}

fun GradeItem.numericScore(): Double? {
    val text = score.trim()
    if (text.isBlank()) return null
    return when (text) {
        "优秀", "优" -> 95.0
        "良好", "良" -> 85.0
        "中等", "中" -> 75.0
        "及格", "合格", "通过" -> 65.0
        "不及格", "不合格", "不通过" -> 0.0
        else -> text.toDoubleOrNull()
    }
}

data class GpaSummary(
    val weighted: Double?,
    val averageScore: Double?,
    val counted: Int,
    val credits: Double,
)

fun summarizeGpa(grades: List<GradeItem>): GpaSummary {
    var creditSum = 0.0
    var weightedSum = 0.0
    var scoreSum = 0.0
    var scoreCount = 0
    var counted = 0
    // 重修、补考会让同一门课出现好几行，只算最好的那次。
    val attempts = grades
        .groupBy { it.courseId.ifBlank { it.courseName } }
        .values
        .map { rows -> rows.maxBy { row -> row.resolvedGpa() ?: -1.0 } }
    attempts.forEach { item ->
        val credit = item.credit.toDoubleOrNull() ?: 0.0
        val gpa = item.resolvedGpa()
        val score = item.numericScore()
        if (gpa != null && credit > 0.0) {
            weightedSum += gpa * credit
            creditSum += credit
            counted += 1
        }
        if (score != null) {
            scoreSum += score
            scoreCount += 1
        }
    }
    return GpaSummary(
        weighted = if (creditSum > 0.0) weightedSum / creditSum else null,
        averageScore = if (scoreCount > 0) scoreSum / scoreCount else null,
        counted = counted,
        credits = creditSum,
    )
}

private val TermYear = Regex("""20\d{2}""")
private val TermLabel = Regex("""(?:第\s*)?([一二三1-3])\s*学期""")
private val TermSuffix = Regex("""[-－—\s]([1-3])\s*$""")

/**
 * 成绩所属学期 → (起始学年, 第几学期)。正方是「2026-2027 1」，仲恺是「2026-2027-1」；
 * 认不出来返回 null，调用方就不按学期筛它。
 */
fun gradeTermKey(term: String): Pair<Int, Int>? {
    // Keep unrecognised labels unfiltered instead of silently placing grades in the wrong term.
    val year = TermYear.find(term)?.value?.toIntOrNull() ?: return null
    val label = TermLabel.find(term)?.groupValues?.get(1)
    val semester = when (label) {
        "一", "1" -> 1
        "二", "2" -> 2
        "三", "3" -> 3
        else -> when {
            term.contains("上学期") -> 1
            term.contains("下学期") -> 2
            else -> TermSuffix.find(term)?.groupValues?.get(1)?.toIntOrNull()
        }
    } ?: return null
    return year to semester
}

/** 设置里当前学年学期（正方 3/12/16，强智 1/2/3）；未配置学年学期时返回 null。 */
fun AppSettings.currentTermKey(): Pair<Int, Int>? {
    val year = yearCode.toIntOrNull() ?: return null
    val index = parseTermIndexOrNull(termCode, kingosoft = usesKingosoftTermCodes()) ?: return null
    return year to index
}

/** 只留本学期的成绩：学期认得出、又和当前学期不同的才剔掉。 */
fun List<GradeItem>.inTerm(current: Pair<Int, Int>?): List<GradeItem> =
    if (current == null) this else filter { grade -> gradeTermKey(grade.term)?.let { it == current } ?: true }

/**
 * 判断一条成绩是否属于某门课：优先按 courseId 精确匹配；
 * 当强智系学校（生态、中山学院或仲恺目录未命中）课表的 courseId 是通知单号/课程名、
 * 而成绩表是课程编号时，回退按非空课程名匹配。
 */
fun GradeItem.matchesCourse(courseId: String, courseName: String): Boolean {
    if (courseId.isNotBlank() && this.courseId == courseId) return true
    return courseName.isNotBlank() && this.courseName == courseName
}

fun AppSnapshot.bestGradeForCourse(courseId: String): GradeItem? {
    val name = slots.firstOrNull { it.courseId == courseId }?.courseName
        ?: grades.firstOrNull { it.courseId == courseId }?.courseName
        ?: courseId
    return grades.filter { it.matchesCourse(courseId, name) }
        .maxByOrNull { it.resolvedGpa() ?: -1.0 }
}

fun formatGpa(value: Double): String {
    val scaled = kotlin.math.round(value * 100.0).toLong()
    val neg = scaled < 0
    val abs = if (neg) -scaled else scaled
    val text = "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    return if (neg) "-$text" else text
}

fun formatScore(value: Double): String {
    val scaled = kotlin.math.round(value * 10.0).toLong()
    val neg = scaled < 0
    val abs = if (neg) -scaled else scaled
    val text = if (abs % 10 == 0L) "${abs / 10}" else "${abs / 10}.${abs % 10}"
    return if (neg) "-$text" else text
}

data class ScoreDistribution(
    val excellent: Int = 0, // >= 90
    val good: Int = 0,      // 80..89.9
    val medium: Int = 0,    // 70..79.9
    val pass: Int = 0,      // 60..69.9
    val fail: Int = 0,      // < 60
) {
    val total: Int get() = excellent + good + medium + pass + fail
}

data class TermGpaPoint(
    val key: Pair<Int, Int>?,
    val label: String,
    val weightedGpa: Double?,
    val credits: Double,
    val count: Int,
)

fun formatGradeTermLabel(key: Pair<Int, Int>?, fallbackRaw: String = ""): String =
    if (key != null) "${key.first}-${key.first + 1} 第${key.second}学期" else fallbackRaw.ifBlank { "其他学期" }

fun summarizeScoreDistribution(grades: List<GradeItem>): ScoreDistribution {
    var exc = 0
    var good = 0
    var med = 0
    var pass = 0
    var fail = 0
    val best = grades
        .groupBy { it.courseId.ifBlank { it.courseName } }
        .values
        .map { rows ->
            rows.maxBy { row ->
                val g = row.resolvedGpa() ?: -1.0
                val s = row.numericScore() ?: -1.0
                g * 1000.0 + s
            }
        }
    best.forEach { item ->
        val score = item.numericScore() ?: return@forEach
        when {
            score < 60.0 -> fail++
            score >= 90.0 -> exc++
            score >= 80.0 -> good++
            score >= 70.0 -> med++
            else -> pass++
        }
    }
    return ScoreDistribution(exc, good, med, pass, fail)
}

/** 按原始学期标签复用解析结果。每组的绩点和趋势图共用一份统计。 */
internal fun groupScoredGrades(grades: List<GradeItem>): List<Pair<TermGpaPoint, List<GradeItem>>> {
    val keys = mutableMapOf<String, Pair<Int, Int>?>()
    return grades.groupBy { grade ->
        if (grade.term !in keys) keys[grade.term] = gradeTermKey(grade.term)
        keys[grade.term]
    }.entries.sortedBy { entry -> entry.key?.let { (y, t) -> y * 10 + t } ?: Int.MAX_VALUE }
        .map { (key, items) ->
            val summary = summarizeGpa(items)
            val fallback = items.first().term.takeIf { raw -> key == null && items.all { it.term == raw } }.orEmpty()
            TermGpaPoint(
                key = key,
                label = formatGradeTermLabel(key, fallback),
                weightedGpa = summary.weighted,
                credits = summary.credits,
                count = items.size,
            ) to items
        }
}

fun summarizeTermTrend(grades: List<GradeItem>): List<TermGpaPoint> =
    groupScoredGrades(grades.filter { it.score.isNotBlank() || it.gpa.isNotBlank() }).map { it.first }

fun filterGrades(
    grades: List<GradeItem>,
    selectedTermKey: Pair<Int, Int>?,
    unknownTermOnly: Boolean,
    query: String,
): List<GradeItem> {
    val q = query.trim()
    return grades.filter { item ->
        val termMatch = when {
            unknownTermOnly -> gradeTermKey(item.term) == null
            selectedTermKey != null -> gradeTermKey(item.term) == selectedTermKey
            else -> true
        }
        val queryMatch = q.isEmpty() ||
            item.courseName.contains(q, ignoreCase = true) ||
            item.courseId.contains(q, ignoreCase = true) ||
            item.score.contains(q, ignoreCase = true)
        termMatch && queryMatch
    }
}
