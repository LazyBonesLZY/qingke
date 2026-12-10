package cn.lazzyy.qingke.ui.today

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.ProgressTrack
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.resolveCourseAccent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

// 本文件里仅有的几个「非刻度」尺寸：都是图形元素（色条、圆点），不是间距。
/** 时间线课程色条宽度。 */
private val AccentBar = 4.dp
/** 上课进度条高度。 */
private val ProgressBar = 6.dp
/** 「上课中」「待办」前的小圆点。 */
private val Dot = 6.dp

/** 首页大卡片要显示的东西；时间相关的都在调用方按同一时刻算好。 */
internal data class HeroModel(
    val title: String,
    /** 左上角状态：上课中 / 下一节 / 今天第一节。 */
    val status: String,
    /** 右上角：节次 · 起止时间。 */
    val periodLine: String,
    val facts: List<Pair<String, String>>,
    /** 倒数的数字段，例如 [2 小时, 15 分]；空表示不显示倒数（学校没作息）。 */
    val countdown: List<Pair<String, String>>,
    /** 倒数后缀：后上课 / 后下课。 */
    val countdownSuffix: String,
    val progress: Float?,
    val startClock: String,
    val endClock: String,
    val inClass: Boolean,
)

/** 分钟数拆成大数字 + 单位：38 → [38 分钟]，135 → [2 小时, 15 分]。 */
internal fun countdownParts(minutes: Int): List<Pair<String, String>> = when {
    minutes >= 60 && minutes % 60 == 0 -> listOf("${minutes / 60}" to "小时")
    minutes >= 60 -> listOf("${minutes / 60}" to "小时", "${minutes % 60}" to "分")
    else -> listOf("${minutes.coerceAtLeast(1)}" to "分钟")
}

@Composable
internal fun NextLessonHero(model: HeroModel, onClick: () -> Unit) {
    val primary = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val dark = LocalQingkeDark.current
    val customBg = LocalQingkeCustomBackground.current
    val cardStyle = LocalQingkeCardStyle.current
    val fontScale = LocalDensity.current.fontScale
    // 深色柔光玻璃（PlusDarker 宝石底）或深色高饱和主色使用清亮白字；
    // 深色莫奈粉彩主色（luminance 高）在轻透磨砂壁纸下不能用白字叠浅粉彩，按实际底色亮度自适应或压暗底色。
    val useDeepGlassTint = dark && cardStyle == COURSE_STYLE_SOFT_GLASS
    val heroTint = when {
        cardStyle == COURSE_STYLE_SOFT_GLASS -> primary.copy(
            alpha = if (dark) (if (customBg) 0.62f else 0.68f) else (if (customBg) 0.64f else 0.80f),
        )
        customBg && dark && primary.luminance() > 0.42f -> Color(
            red = primary.red * 0.42f,
            green = primary.green * 0.42f,
            blue = primary.blue * 0.42f,
            alpha = 0.82f,
        )
        customBg -> primary.copy(alpha = 0.82f)
        else -> primary
    }
    val heroInk = when {
        useDeepGlassTint -> Color(0xFFF6FAFF)
        customBg && dark -> Color(0xFFF6FAFF)
        else -> onPrimary
    }
    val countdownSize = if (fontScale > 1.15f) 32.sp else Type.display
    val countdownLine = if (fontScale > 1.15f) 36.sp else Type.displayLine
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
        color = heroTint,
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(text = model.status, live = model.inClass, color = heroInk)
                Spacer(Modifier.weight(1f))
                if (model.periodLine.isNotBlank()) {
                    Text(
                        model.periodLine,
                        modifier = Modifier.padding(start = Space.s),
                        style = MiuixTheme.textStyles.footnote1,
                        color = heroInk.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(Space.m))
            Text(
                model.title,
                style = MiuixTheme.textStyles.title2,
                fontWeight = FontWeight.SemiBold,
                color = heroInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val facts = model.facts.filter { it.second.isNotBlank() }
            if (facts.isNotEmpty()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    facts.joinToString(" · ") { it.second },
                    style = MiuixTheme.textStyles.body2,
                    color = heroInk.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (model.countdown.isNotEmpty()) {
                Spacer(Modifier.height(Space.m))
                // 大数字和单位按基线对齐，不再靠 padding(bottom) 硬凑。
                Row(Modifier.fillMaxWidth()) {
                    model.countdown.forEachIndexed { index, (value, unit) ->
                        if (index > 0) Spacer(Modifier.width(Space.s))
                        Text(
                            value,
                            modifier = Modifier.alignByBaseline(),
                            fontSize = countdownSize,
                            lineHeight = countdownLine,
                            fontWeight = FontWeight.SemiBold,
                            color = heroInk,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(Space.xs))
                        Text(
                            unit,
                            modifier = Modifier.alignByBaseline(),
                            style = MiuixTheme.textStyles.body2,
                            color = heroInk,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(Space.s))
                    Text(
                        model.countdownSuffix,
                        modifier = Modifier.alignByBaseline(),
                        style = MiuixTheme.textStyles.body2,
                        color = heroInk.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (model.progress != null) {
                Spacer(Modifier.height(Space.m))
                ProgressTrack(
                    progress = model.progress,
                    modifier = Modifier.fillMaxWidth(),
                    color = heroInk,
                    trackColor = heroInk.copy(alpha = 0.24f),
                    height = ProgressBar,
                )
                if (model.startClock.isNotBlank() || model.endClock.isNotBlank()) {
                    Spacer(Modifier.height(Space.xs))
                    Row(Modifier.fillMaxWidth()) {
                        Text(model.startClock, style = MiuixTheme.textStyles.footnote1, fontSize = Type.tiny, color = heroInk.copy(alpha = 0.76f))
                        Spacer(Modifier.weight(1f))
                        Text(model.endClock, style = MiuixTheme.textStyles.footnote1, fontSize = Type.tiny, color = heroInk.copy(alpha = 0.76f))
                    }
                }
            }
        }
    }
}

/** 大卡左上角的状态胶囊：尺寸与 StatusTag 一致，多一个「上课中」的实心圆点；底色跟随卡片前景色。 */
@Composable
private fun StatusPill(text: String, live: Boolean, color: Color) {
    Row(
        Modifier
            .clip(Radius.pill)
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = Space.s, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (live) {
            val pulseTransition = rememberInfiniteTransition(label = "live-dot")
            val pulse by pulseTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 950),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "live-dot-alpha",
            )
            Box(
                Modifier
                    .size(Dot)
                    .graphicsLayer {
                        alpha = pulse
                        val s = 0.85f + 0.25f * pulse
                        scaleX = s
                        scaleY = s
                    }
                    .clip(Radius.pill)
                    .background(color),
            )
            Spacer(Modifier.width(Space.xs))
        }
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}

/** 空状态之外的提醒卡：左侧警示点 + 一句结论 + 一句怎么办，右侧是动作。整卡可点。 */
@Composable
internal fun NoticeCard(title: String, detail: String, actionText: String, onClick: () -> Unit) {
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = Inset.card,
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Dot).clip(Radius.pill).background(Tone.warning()))
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MiuixTheme.textStyles.main,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank()) {
                    Spacer(Modifier.height(Space.xs))
                    Text(detail, style = MiuixTheme.textStyles.footnote1, color = Tone.muted(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (actionText.isNotBlank()) {
                Spacer(Modifier.width(Space.m))
                StatusTag(actionText)
            }
        }
    }
}

internal enum class LessonState { Past, Now, Next, Later }

/** "HH:mm" → 当天第几分钟；格式不对返回 null。 */
internal fun clockToMinutes(clock: String): Int? {
    val h = clock.substringBefore(":").trim().toIntOrNull() ?: return null
    val m = clock.substringAfter(":", "").trim().toIntOrNull() ?: return null
    return h * 60 + m
}

/** 时间线左侧时间列宽：没作息的学校这里显示「17-18节」或「早读」，56dp 保证不截断。 */
private val TimeCol = 56.dp

/** 按节次块时段、开始分钟或节次编号归类为「早读 / 上午 / 中午 / 下午 / 晚上」，供今日时间线轻分组使用。 */
internal fun lessonTimeBand(
    startMinutes: Int?,
    period: String,
    blocks: List<PeriodBlock> = emptyList(),
): String {
    val span = parsePeriodSpan(period)
    if (span != null && span.start == 0 && span.end == 0) return "早读"
    val matchedBand = blocks.firstOrNull { block ->
        val bs = parsePeriodSpan(block.label)
        if (span != null && bs != null) span.start <= bs.end && span.end >= bs.start
        else block.label.trim() == period.trim()
    }?.band?.trim().orEmpty()
    if (matchedBand.isNotBlank()) return matchedBand
    if (startMinutes != null) {
        return when {
            startMinutes < 8 * 60 -> "早读"
            startMinutes < 12 * 60 + 30 -> "上午"
            startMinutes < 18 * 60 + 30 -> "下午"
            else -> "晚上"
        }
    }
    val first = span?.start ?: return ""
    return when {
        first == 0 -> "早读"
        first <= 4 -> "上午"
        first <= 12 -> "下午"
        else -> "晚上"
    }
}

internal data class TimelineRow(
    val title: String,
    val detail: String,
    val startClock: String,
    val endClock: String,
    val state: LessonState,
    val accentKey: String,
    val band: String = "",
    val onClick: () -> Unit,
)

/** 今天的课：一张卡里按时间排成一列，跨多个时段时显示上午/下午/晚上轻分组标题。 */
@Composable
internal fun TodayTimeline(
    rows: List<TimelineRow>,
    customTintHex: String = "",
    courseColors: Map<String, String> = emptyMap(),
) {
    val dark = LocalQingkeDark.current
    val showBands = rows.map { it.band }.filter { it.isNotBlank() }.distinct().size >= 2
    GroupCard {
        var lastBand = ""
        rows.forEachIndexed { index, row ->
            val bandChanged = showBands && row.band.isNotBlank() && row.band != lastBand
            if (bandChanged) {
                if (index > 0) HairlineDivider(modifier = Modifier.padding(horizontal = Inset.page))
                Text(
                    row.band,
                    modifier = Modifier.padding(
                        start = Inset.page,
                        end = Inset.page,
                        top = if (index == 0) Space.s else Space.m,
                        bottom = Space.xs,
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = Tone.muted(),
                )
                lastBand = row.band
            } else if (index > 0) {
                // 分隔线从课名那一列起：行内边距 + 时间列 + 色条两侧间距 + 色条。
                RowDivider(start = Inset.page + TimeCol + Space.m * 2 + AccentBar)
            }
            TimelineItem(row, accent = lessonAccent(row.accentKey, dark, customTintHex, courseColors))
        }
    }
}

@Composable
private fun TimelineItem(row: TimelineRow, accent: Color) {
    val dark = LocalQingkeDark.current
    val muted = Tone.muted()
    val highlight = row.state == LessonState.Now || row.state == LessonState.Next
    val activeBg = if (row.state == LessonState.Now) {
        accent.copy(alpha = if (dark) 0.12f else 0.07f)
    } else {
        Color.Transparent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(activeBg)
            .clickable(onClick = row.onClick)
            .heightIn(min = Inset.rowMin)
            .padding(horizontal = Inset.page, vertical = RowPadV)
            .height(IntrinsicSize.Min)
            .alpha(if (row.state == LessonState.Past) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(TimeCol)) {
            Text(
                row.startClock,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = if (highlight) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.endClock.isNotBlank()) {
                Text(row.endClock, style = MiuixTheme.textStyles.footnote1, fontSize = Type.tiny, color = muted, maxLines = 1)
            }
        }
        Box(
            Modifier
                .padding(horizontal = Space.m)
                .width(AccentBar)
                .fillMaxHeight()
                .clip(Radius.pill)
                .background(accent),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                row.title,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 2400,
                    velocity = 24.dp,
                ),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            if (row.detail.isNotBlank()) {
                Spacer(Modifier.height(Space.xs / 2))
                Text(row.detail, style = MiuixTheme.textStyles.footnote1, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val tagModifier = Modifier.padding(start = Space.s)
        when (row.state) {
            LessonState.Now -> StatusTag("上课中", filled = true, modifier = tagModifier)
            LessonState.Next -> StatusTag("下一节", modifier = tagModifier)
            LessonState.Past -> StatusTag("已结束", color = muted, modifier = tagModifier)
            LessonState.Later -> Unit
        }
    }
}

/** 行内标签的语气，颜色统一从 [Tone] / 主题取，页面里不写色值。 */
internal enum class TagTone { Accent, Warning, Danger, Muted }

@Composable
private fun TagTone.color(): Color = when (this) {
    TagTone.Accent -> MiuixTheme.colorScheme.primary
    TagTone.Warning -> Tone.warning()
    TagTone.Danger -> Tone.danger()
    TagTone.Muted -> Tone.muted()
}

/** 首页分组卡里的一行：标题 + 若干行说明 + 右侧标签。尺寸与 ListGroup 的行一致。 */
internal data class BriefRow(
    val title: String,
    val lines: List<String> = emptyList(),
    val tag: String = "",
    val tagTone: TagTone = TagTone.Accent,
    /** 已经过去的条目（已考）整体淡化。 */
    val dimmed: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

/**
 * 同类条目放进一张卡，行间细分割线；可选的底部「查看全部」行。
 * 和 ListGroup 的区别：右侧是 StatusTag 而不是大号徽标，说明可以多行（宿舍水电要分行列电/水）。
 */
@Composable
internal fun BriefGroup(rows: List<BriefRow>, footer: String = "", onFooter: (() -> Unit)? = null) {
    if (rows.isEmpty()) return
    GroupCard {
        rows.forEachIndexed { index, row ->
            if (index > 0) RowDivider(start = Inset.page)
            BriefItem(row)
        }
        if (footer.isNotBlank() && onFooter != null) {
            RowDivider(start = Inset.page)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onFooter)
                    .heightIn(min = Inset.rowMin - Space.s)
                    .padding(horizontal = Inset.page, vertical = RowPadV),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    footer,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Chevron()
            }
        }
    }
}

@Composable
private fun BriefItem(row: BriefRow) {
    val muted = Tone.muted()
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
            .heightIn(min = Inset.rowMin)
            .padding(horizontal = Inset.page, vertical = RowPadV)
            .alpha(if (row.dimmed) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 2400,
                    velocity = 24.dp,
                ),
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            row.lines.filter { it.isNotBlank() }.forEach { line ->
                Spacer(Modifier.height(Space.xs / 2))
                Text(line, style = MiuixTheme.textStyles.footnote1, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (row.tag.isNotBlank()) {
            Spacer(Modifier.width(Space.m))
            StatusTag(row.tag, color = row.tagTone.color())
        } else if (row.onClick != null) {
            Spacer(Modifier.width(Space.s))
            Chevron()
        }
    }
}

/** 行的上下内边距：配合 [Inset.rowMin]，与 ListGroup 的行同高。 */
private val RowPadV = 10.dp

/** 分组卡：上下留 [Space.xs]，左右不留，行自己带 [Inset.page]，点按反馈才能铺满整行。 */
@Composable
private fun GroupCard(content: @Composable () -> Unit) {
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(vertical = Space.xs),
    ) {
        content()
    }
}

@Composable
private fun RowDivider(start: Dp) {
    HairlineDivider(modifier = Modifier.padding(end = Inset.page), startIndent = start)
}

@Composable
private fun Chevron() {
    RowChevron()
}

private fun lessonAccent(
    key: String,
    dark: Boolean,
    customHex: String = "",
    courseColors: Map<String, String> = emptyMap(),
): Color = resolveCourseAccent(
    key = key,
    dark = dark,
    customTintHex = customHex,
    courseColors = courseColors,
)
