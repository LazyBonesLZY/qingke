package cn.lazzyy.qingke.ui.today

import cn.lazzyy.qingke.data.MajorPeriods
import kotlin.test.Test
import kotlin.test.assertEquals

class LessonTimeBandTest {
    @Test fun adjustsGroupingWhenTheStartTimeMovesAcrossBands() {
        assertEquals("下午", lessonTimeBand(15 * 60, "1-2", MajorPeriods))
        assertEquals("晚上", lessonTimeBand(19 * 60, "5-6", MajorPeriods))
        assertEquals("早读", lessonTimeBand(7 * 60, "0", MajorPeriods))
        assertEquals("中午", lessonTimeBand(12 * 60 + 30, "5-6", MajorPeriods))
        assertEquals("上午", lessonTimeBand(null, "1-2", MajorPeriods))
    }
}
