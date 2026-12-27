package cn.lazzyy.qingke.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.formatMonthDay
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.timetable.TimetableWeek
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 一周七天均可预览（含调休、补课周末）。点数提示忙闲，读屏直接报准确节数。 */
@Composable
internal fun WeekAgendaStrip(week: TimetableWeek, today: Int, selectedDay: Int, onSelect: (Int) -> Unit) {
    val palette = QingkeAdaptiveTheme.palette
    val shape = when (palette.mode) {
        QingkeUiMode.Glasmio -> CircleShape
        QingkeUiMode.Fluent -> RoundedCornerShape(4.dp)
        QingkeUiMode.Material -> RoundedCornerShape(16.dp)
        QingkeUiMode.Miuix -> RoundedCornerShape(12.dp)
    }
    val tonal = palette.mode == QingkeUiMode.Material || palette.mode == QingkeUiMode.Fluent
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = if (maxWidth >= 300.dp) Space.xs else 2.dp
            // 只在两个数字宽于日格时限制日期字号，周几与整行高度仍可随系统字体增大。
            val numberSize = with(LocalDensity.current) {
                minOf(17.sp.toDp(), ((maxWidth - gap * 6) / 7 / 1.45f).coerceAtLeast(1.dp)).toSp()
            }
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                week.days.forEachIndexed { i, lessons ->
                    val day = i + 1
                    val selected = day == selectedDay
                    val date = week.monday.plus(DatePeriod(days = i))
                    val fill by animateColorAsState(
                        when {
                            !selected -> (if (tonal) palette.selectionContainer else palette.accent).copy(alpha = 0f)
                            tonal -> palette.selectionContainer
                            else -> palette.accent
                        },
                        animationSpec = QingkeMotion.colorSpring(),
                        label = "agenda-day",
                    )
                    val ink = when {
                        selected && tonal -> palette.onSelectionContainer
                        selected -> palette.onAccent
                        day == today -> palette.accent
                        else -> palette.primaryInk
                    }
                    Column(
                        Modifier.weight(1f).clip(shape).background(fill)
                            .semantics { contentDescription = "${formatMonthDay(date)} 周${WeekdayNames[i]}，${lessons.size} 节课" }
                            .selectable(selected, role = Role.Tab) { onSelect(day) }
                            .heightIn(min = 56.dp).padding(vertical = Space.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (day == today) "今" else WeekdayNames[i],
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (selected || day == today) ink else palette.secondaryInk,
                        )
                        Text(
                            date.dayOfMonth.toString(),
                            style = MiuixTheme.textStyles.main.copy(fontFeatureSettings = Type.TabularNumerals),
                            fontSize = numberSize,
                            lineHeight = numberSize * 1.3f,
                            fontWeight = if (selected || day == today) FontWeight.Bold else FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(Modifier.height(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(lessons.size.coerceAtMost(3)) {
                                Box(Modifier.size(4.dp).background(if (selected) ink else palette.accent, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}
