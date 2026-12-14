package cn.lazzyy.qingke.data

data class CourseSearchHit(
    val detail: CourseDetail,
    val alias: String,
    val note: String,
    val matchHint: String,
)

/** 每份课表构建一次。连续输入只匹配字段，复用已分组、排序的课程详情。 */
internal class CourseSearchIndex(snapshot: AppSnapshot) {
    private class Entry(detail: CourseDetail, settings: AppSettings) {
        val hit = CourseSearchHit(
            detail = detail,
            alias = settings.courseAliases[detail.courseId].orEmpty()
                .ifBlank { settings.courseAliases[detail.courseName].orEmpty() },
            note = settings.courseNoteFor(detail.courseId, detail.courseName),
            matchHint = "",
        )
        val roomAliases = detail.slots.mapNotNull { settings.roomAliases[it.room.trim()]?.trim() }
            .filter { it.isNotEmpty() }.distinct()
        val teachers = detail.slots.map { it.teacher.trim() }.filter { it.isNotEmpty() }.distinct()
        val times = detail.slots.mapNotNull { slot ->
            val day = WeekdayNames.getOrNull(slot.weekday - 1) ?: return@mapNotNull null
            "周$day ${periodText(slot.period, slot.periodLabel)}"
        }.distinct()

        fun match(query: String, timeQuery: String): CourseSearchHit? {
            val detail = hit.detail
            fun String.matchesQuery() = contains(query, ignoreCase = true)
            if (detail.courseName.matchesQuery()) return hit
            if (hit.alias.matchesQuery()) return hit.copy(matchHint = "缩写：${hit.alias}")
            if (detail.rooms.matchesQuery()) return hit.copy(matchHint = "教室匹配")
            roomAliases.firstOrNull { it.matchesQuery() }?.let { return hit.copy(matchHint = "教室缩写：$it") }
            teachers.firstOrNull { it.matchesQuery() }?.let { return hit.copy(matchHint = "教师：$it") }
            if (hit.note.matchesQuery()) return hit.copy(matchHint = "备注：${hit.note}")
            if (detail.courseId.matchesQuery()) return hit.copy(matchHint = "课程号：${detail.courseId}")
            times.firstOrNull { it.contains(timeQuery, ignoreCase = true) }?.let { return hit.copy(matchHint = it) }
            if (detail.times.matchesQuery() || detail.weeks.matchesQuery()) return hit.copy(matchHint = "时间匹配")
            return null
        }
    }

    private val entries = uniqueCourses(snapshot.allSlots())
        .sortedBy { it.courseName.ifBlank { it.courseId } }
        .map { Entry(it, snapshot.settings) }
    private val all = entries.map { it.hit }

    fun search(rawQuery: String): List<CourseSearchHit> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return all
        val timeQuery = query.replace("星期", "周").replace("周天", "周日")
        return entries.mapNotNull { it.match(query, timeQuery) }
    }
}

fun searchCourses(snapshot: AppSnapshot, rawQuery: String): List<CourseSearchHit> =
    CourseSearchIndex(snapshot).search(rawQuery)
