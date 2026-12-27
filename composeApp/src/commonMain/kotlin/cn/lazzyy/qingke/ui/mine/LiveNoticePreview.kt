package cn.lazzyy.qingke.ui.mine

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LIVE_STEP_MILLIS
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.LiveNotice
import cn.lazzyy.qingke.data.combineMillis
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.liveExpandedBodyText
import cn.lazzyy.qingke.data.liveFluidChipText
import cn.lazzyy.qingke.data.liveNotice
import cn.lazzyy.qingke.data.resolvedLiveChipMode
import cn.lazzyy.qingke.data.resolvedRemindLead
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.readableOn
import cn.lazzyy.qingke.ui.components.ExpandPanel
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.QingkeMotion
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.Type
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class PreviewFrame(
    val notice: LiveNotice,
    val clock: String,
    val chip: String,
    val countdown: String,
    val progress: Float,
)

// 固定周一的演示课只借用用户的文案和提前量，不继承真实课表、调休或投递开关。
// 即使未授权或暂停推送，也能在本地比较两种样式；不创建系统测试窗口。
private fun previewFrame(settings: AppSettings, inClass: Boolean): PreviewFrame? {
    val day = LocalDate(2026, 11, 16)
    val start = "09:00"
    val lead = settings.resolvedRemindLead()
    val lesson = LessonSlot(
        courseId = "cs101", courseName = "计算机科学导论", credit = "", teacher = "", room = "H3-104",
        weekday = 1, weekdayName = "周一", period = "1-2", periodLabel = "第1–2节", weeks = "1-16",
    )
    val sample = AppSnapshot(
        slots = listOf(lesson),
        settings = AppSettings(
            termStart = day.toString(),
            periodTimeOverrides = mapOf(lesson.period to "$start-10:20"),
            remindLeadMinutes = lead,
            courseAliases = settings.courseAliases,
            roomAliases = settings.roomAliases,
        ),
    )
    val reminderAt = combineMillis(day, start) - lead * LIVE_STEP_MILLIS
    val at = if (inClass) combineMillis(day, "09:32") else reminderAt + LIVE_STEP_MILLIS
    val now = dateTimeAt(at)
    val notice = sample.liveNotice(now, at) ?: return null
    val minutes = notice.etaMinutes.toLong()
    return PreviewFrame(
        notice = notice,
        clock = now.time.toString().take(5),
        chip = liveFluidChipText(
            notice.inClass, minutes, countdownEnabled = true, chipMode = settings.resolvedLiveChipMode(),
            courseName = notice.compactCourse.ifBlank { notice.title }, room = notice.compactRoom,
        ),
        // 详情已按课程、节次和地点排版，只取系统正文中的倒计时句。
        countdown = liveExpandedBodyText(notice.inClass, minutes, countdownEnabled = true, detail = ""),
        // 开课前走的是提醒窗口，不能把它当成已上课的时长。
        progress = if (notice.inClass) notice.progress else (at - reminderAt).toFloat() / (notice.startMillis - reminderAt),
    )
}

/** 在 QingkeTheme 下可独立使用。只保存预览交互，不写设置。 */
@Composable
internal fun LiveNoticePreview(settings: AppSettings, modifier: Modifier = Modifier) {
    var inClass by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    LiveNoticePreview(
        settings = settings, inClass = inClass, expanded = expanded,
        onInClassChange = { inClass = it }, onExpandedChange = { expanded = it }, modifier = modifier,
    )
}

/** 受控版本可直接从拍摄时间轴驱动，静止帧不依赖系统时钟、权限或后台服务。 */
@Composable
internal fun LiveNoticePreview(
    settings: AppSettings,
    inClass: Boolean,
    expanded: Boolean,
    onInClassChange: (Boolean) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = QingkeAdaptiveTheme.palette
    val frame = remember(
        inClass, settings.remindLeadMinutes, settings.liveChipMode, settings.courseAliases, settings.roomAliases,
    ) { previewFrame(settings, inClass) }
    if (frame == null) {
        Text("实况预览暂不可用", modifier = modifier, color = palette.secondaryInk)
        return
    }
    // 环形胶囊和展开卡共用同一条进度动画，只在绘制阶段采样。
    val amount by animateFloatAsState(frame.progress, QingkeMotion.smoothSpring(), label = "live-progress")
    val accent by animateColorAsState(
        if (inClass) palette.success else palette.accent, QingkeMotion.colorSpring(), label = "live-accent",
    )
    Column(modifier.fillMaxWidth().testTag("live-preview")) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Space.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.padding(end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Text("实况预览", style = MiuixTheme.textStyles.main, fontWeight = FontWeight.SemiBold, color = palette.primaryInk)
                Text("不会发送", Modifier.padding(start = Space.s), fontSize = 12.sp, color = palette.secondaryInk)
            }
            PhaseSelector(inClass, onInClassChange)
        }
        CapsuleStrip(frame, accent, expanded, progress = { amount }, onToggle = { onExpandedChange(!expanded) })
        ExpandPanel(visible = expanded) {
            NoticeCard(frame, accent, progress = { amount }, onCollapse = { onExpandedChange(false) })
        }
    }
}

@Composable
private fun PhaseSelector(inClass: Boolean, onInClassChange: (Boolean) -> Unit) {
    val palette = QingkeAdaptiveTheme.palette
    val shape = RoundedCornerShape(palette.buttonRadius)
    val thumb = if (palette.dark) lerp(palette.cardElevatedSurface, palette.accent, 0.19f) else palette.cardElevatedSurface
    val position by animateFloatAsState(if (inClass) 1f else 0f, QingkeMotion.barMorphSpring(), label = "live-phase")
    Row(
        Modifier.selectableGroup().background(palette.insetSurface, shape).padding(3.dp).drawBehind {
            val w = size.width / 2f
            val x = if (layoutDirection == LayoutDirection.Ltr) position else 1f - position
            val radius = minOf(palette.buttonRadius.toPx(), size.height / 2f)
            drawRoundRect(thumb, Offset(x * w, 0f), Size(w, size.height), CornerRadius(radius))
        },
    ) {
        for (during in listOf(false, true)) {
            val selected = during == inClass
            Box(
                modifier = Modifier
                    .testTag(if (during) "live-preview-during" else "live-preview-before")
                    .clip(shape)
                    .selectable(selected = selected, role = Role.Tab) { onInClassChange(during) }
                    .widthIn(min = 52.dp).heightIn(min = 32.dp)
                    .padding(horizontal = Space.m, vertical = Space.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (during) "课中" else "课前", fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) palette.accent.readableOn(thumb) else palette.secondaryInk,
                )
            }
        }
    }
}

@Composable
private fun CapsuleStrip(
    frame: PreviewFrame,
    accent: Color,
    expanded: Boolean,
    progress: () -> Float,
    onToggle: () -> Unit,
) {
    val palette = QingkeAdaptiveTheme.palette
    val action = if (expanded) "收起" else "展开"
    val rotation by animateFloatAsState(if (expanded) -90f else 90f, QingkeMotion.floatSpring(), label = "live-chevron")
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Inset.rowMinCompact)
            .testTag("live-preview-capsule")
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .clip(Radius.medium).clickable(role = Role.Button, onClickLabel = "${action}通知预览", onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            frame.clock, modifier = Modifier.testTag("live-preview-time"),
            style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = Type.TabularNumerals),
            fontWeight = FontWeight.SemiBold, color = palette.primaryInk,
        )
        Box(Modifier.weight(1f).padding(horizontal = Space.xs, vertical = Space.s), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.clip(Radius.pill).background(Color(0xFF10131A))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), Radius.pill)
                    .padding(start = Space.s, end = Space.m, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                val glow = lerp(accent, Color.White, 0.46f)
                Box(
                    Modifier.size(22.dp).drawBehind {
                        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                        val radius = (size.minDimension - stroke.width).coerceAtLeast(0f) / 2f
                        drawCircle(glow.copy(alpha = 0.28f), radius, style = stroke)
                        drawArc(
                            color = glow, startAngle = -90f, sweepAngle = 360f * progress(), useCenter = false,
                            topLeft = Offset(stroke.width / 2f, stroke.width / 2f),
                            size = Size(radius * 2f, radius * 2f), style = stroke,
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.BookCourseSchedule),
                        contentDescription = null, modifier = Modifier.size(13.dp), tint = glow,
                    )
                }
                AnimatedContent(frame.chip, label = "live-chip") { chip ->
                    Text(
                        chip, modifier = Modifier.testTag("live-preview-chip"),
                        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                        color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (LocalDensity.current.fontScale <= 1.3f) {
            Text(action, fontSize = 12.sp, color = palette.secondaryInk)
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward), contentDescription = null,
            modifier = Modifier.size(16.dp).rotate(rotation), tint = palette.secondaryInk,
        )
    }
}

@Composable
private fun NoticeCard(frame: PreviewFrame, accent: Color, progress: () -> Float, onCollapse: () -> Unit) {
    val palette = QingkeAdaptiveTheme.palette
    val shape = RoundedCornerShape(palette.innerRadius)
    val wash = lerp(palette.cardSurface, accent, if (palette.dark) 0.16f else 0.11f)
    val ink = accent.readableOn(wash)
    val secondary = palette.secondaryInk.readableOn(wash)
    val notice = frame.notice
    val progressLabel = if (notice.inClass) "课程进度" else "提醒进度"
    Column(
        Modifier.fillMaxWidth().testTag("live-preview-card").clip(shape)
            .background(Brush.linearGradient(listOf(wash, lerp(wash, palette.cardSurface, 0.56f))))
            .border(0.75.dp, accent.copy(alpha = 0.16f), shape)
            .clickable(role = Role.Button, onClickLabel = "收起通知预览", onClick = onCollapse)
            .padding(Space.m),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically, verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(
                notice.title, Modifier.padding(end = Space.s), style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.SemiBold, color = palette.primaryInk,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Location), contentDescription = null,
                    modifier = Modifier.size(15.dp), tint = ink,
                )
                Text(notice.slot.room, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold, color = ink)
            }
        }
        Text(
            notice.detail.removeSuffix(" · ${notice.slot.room}"), modifier = Modifier.padding(top = Space.xs),
            style = MiuixTheme.textStyles.footnote1, color = secondary,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = Space.s), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                frame.countdown, Modifier.padding(end = Space.s), style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold, color = ink,
            )
            Text(
                "$progressLabel ${(frame.progress * 100).roundToInt()}%", fontSize = 12.sp,
                color = secondary,
            )
        }
        Spacer(Modifier.height(Space.xs))
        Canvas(Modifier.fillMaxWidth().height(10.dp).testTag("live-preview-progress").progressSemantics(frame.progress)) {
            val r = size.height * 0.5f
            val start = Offset(r, r)
            val end = Offset(size.width - r, r)
            val head = Offset(r + (end.x - r) * progress(), r)
            drawLine(accent.copy(alpha = 0.19f), start, end, r, StrokeCap.Round)
            drawLine(accent, start, head, r, StrokeCap.Round)
            drawCircle(accent, r, head)
            drawCircle(palette.cardSurface, r * 0.46f, head)
        }
    }
}
