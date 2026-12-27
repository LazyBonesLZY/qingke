package cn.lazzyy.qingke.ui.today

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import cn.lazzyy.qingke.LocalQingkeBlurEnabled
import cn.lazzyy.qingke.LocalQingkeCardStyle
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.data.COURSE_STYLE_FROSTED
import cn.lazzyy.qingke.data.COURSE_STYLE_SOFT_GLASS
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.parsePeriodSpan
import cn.lazzyy.qingke.ui.adaptive.MiuixVisualVariant
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import cn.lazzyy.qingke.ui.components.HairlineDivider
import cn.lazzyy.qingke.ui.components.Inset
import cn.lazzyy.qingke.ui.components.LocalQingkeTabActive
import cn.lazzyy.qingke.ui.components.ProgressTrack
import cn.lazzyy.qingke.ui.components.QingkeCard
import cn.lazzyy.qingke.ui.components.Radius
import cn.lazzyy.qingke.ui.components.RowChevron
import cn.lazzyy.qingke.ui.components.Space
import cn.lazzyy.qingke.ui.components.StatusTag
import cn.lazzyy.qingke.ui.components.Tone
import cn.lazzyy.qingke.ui.components.Type
import cn.lazzyy.qingke.ui.components.featureTint
import cn.lazzyy.qingke.ui.components.resolveCourseAccent
import cn.lazzyy.qingke.LocalPanelRadius
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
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
@Immutable
internal data class HeroModel(
    val title: String,
    /** 左上角状态：上课中 / 下一节 / 今天第一节。 */
    val status: String,
    /** 右上角：节次 · 起止时间。 */
    val periodLine: String,
    val room: String,
    val teacher: String,
    /** 倒数的数字段，例如 [2 小时, 15 分]；空表示不显示倒数（学校没作息）。 */
    val countdown: List<Pair<String, String>>,
    /** 倒数后缀：后上课 / 后下课。 */
    val countdownSuffix: String,
    val progress: Float?,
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
    val fontScale = LocalDensity.current.fontScale
    val ink = MiuixTheme.colorScheme.onBackground
    val muted = Tone.muted()
    val countdownSize = when {
        fontScale > 1.35f && model.countdown.size > 1 -> MiuixTheme.textStyles.title2.fontSize
        fontScale > 1.15f -> Type.largeTitle
        else -> Type.display
    }
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Column(Modifier.fillMaxWidth().featureTint().padding(Inset.card)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(text = model.status, live = model.inClass, color = primary)
                if (model.periodLine.isNotBlank()) {
                    Text(
                        if (fontScale > 1.2f) model.periodLine.replace(" · ", "\n") else model.periodLine,
                        modifier = Modifier.weight(1f).padding(start = Space.s),
                        style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.End,
                        color = muted,
                    )
                }
            }
            Spacer(Modifier.height(Space.m))
            Text(
                model.title,
                style = MiuixTheme.textStyles.title2,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (model.room.isNotBlank() || model.teacher.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (model.room.isNotBlank()) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Location),
                            contentDescription = "地点",
                            modifier = Modifier.size(16.dp),
                            tint = muted,
                        )
                        Spacer(Modifier.width(Space.xs))
                    }
                    Text(
                        listOf(model.room, model.teacher).filter { it.isNotBlank() }.joinToString("  ·  "),
                        style = MiuixTheme.textStyles.body2,
                        color = muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (model.countdown.isNotEmpty()) {
                Spacer(Modifier.height(Space.l))
                val countdown = buildAnnotatedString {
                    model.countdown.forEachIndexed { index, (value, unit) ->
                        if (index > 0) append(" ")
                        withStyle(
                            SpanStyle(
                                color = primary,
                                fontSize = countdownSize,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                        ) { append(value) }
                        append(" $unit")
                    }
                    append(model.countdownSuffix)
                }
                Text(countdown, style = MiuixTheme.textStyles.body2, color = ink, lineHeight = countdownSize * 1.12f)
            }
            if (model.progress != null) {
                Spacer(Modifier.height(Space.m))
                ProgressTrack(
                    progress = model.progress,
                    modifier = Modifier.fillMaxWidth(),
                    color = primary,
                    trackColor = primary.copy(alpha = 0.14f),
                    height = ProgressBar,
                )
            }
        }
    }
}

/** 大卡左上角的状态胶囊：几何形状与底色跟随当前 UI 风格及壁纸模式，多一个「上课中」的实心圆点。 */
@Composable
private fun StatusPill(text: String, live: Boolean, color: Color) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val shape = remember(uiMode, palette.badgeRadius) {
        if (palette.badgeRadius >= 100.dp) Radius.pill else RoundedCornerShape(palette.badgeRadius)
    }
    val pillBg = when {
        customBg -> if (dark) Color(0xFF0E1118).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.76f)
        uiMode == QingkeUiMode.Material -> palette.selectionContainer
        uiMode == QingkeUiMode.Fluent -> color.copy(alpha = if (dark) 0.18f else 0.12f)
        else -> color.copy(alpha = 0.16f)
    }
    val pillInk = if (!customBg && uiMode == QingkeUiMode.Material) palette.onSelectionContainer else color
    val borderMod = if (uiMode == QingkeUiMode.Fluent) {
        Modifier.border(0.8.dp, color.copy(alpha = 0.32f), shape)
    } else {
        Modifier
    }
    Row(
        Modifier
            .clip(shape)
            .background(pillBg)
            .then(borderMod)
            .padding(horizontal = Space.s, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (live) {
            val animatePulse = LocalQingkeTabActive.current
            val pulse = if (animatePulse) {
                val pulseTransition = rememberInfiniteTransition(label = "live-dot")
                pulseTransition.animateFloat(
                    initialValue = 0.45f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 950),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "live-dot-alpha",
                )
            } else {
                null
            }
            Box(
                Modifier
                    .size(Dot)
                    .graphicsLayer {
                        val intensity = pulse?.value ?: 1f
                        alpha = intensity
                        val s = 0.85f + 0.25f * intensity
                        scaleX = s
                        scaleY = s
                    }
                    .clip(Radius.pill)
                    .background(pillInk),
            )
            Spacer(Modifier.width(Space.xs))
        }
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = pillInk,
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
private val StandardBands = setOf("上午", "中午", "下午", "晚上")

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
    // 手动调整作息后，预设时段和实际时钟可能不再一致。
    if (startMinutes != null) {
        return when {
            matchedBand.isNotEmpty() && matchedBand !in StandardBands -> matchedBand
            matchedBand == "中午" && startMinutes in 11 * 60..14 * 60 -> "中午"
            matchedBand == "晚上" && startMinutes >= 17 * 60 -> "晚上"
            startMinutes < 8 * 60 && matchedBand != "上午" -> "早读"
            startMinutes < 12 * 60 + 30 -> "上午"
            startMinutes < 18 * 60 + 30 -> "下午"
            else -> "晚上"
        }
    }
    if (matchedBand.isNotBlank()) return matchedBand
    val first = span?.start ?: return ""
    return when {
        first == 0 -> "早读"
        first <= 4 -> "上午"
        first <= 12 -> "下午"
        else -> "晚上"
    }
}

@Immutable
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
    val showBands = remember(rows) { rows.map { it.band }.filter { it.isNotBlank() }.distinct().size >= 2 }
    val singleFullBleed = rows.size == 1 && !showBands
    if (singleFullBleed) {
        val row = rows.first()
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            insideMargin = PaddingValues(0.dp),
        ) {
            TimelineItem(
                row = row,
                accent = lessonAccent(row.accentKey, dark, customTintHex, courseColors),
                fullBleed = true,
            )
        }
        return
    }
    val innerInset = 6.dp
    val rowPadH = Inset.page - innerInset
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(innerInset),
    ) {
        var lastBand = ""
        rows.forEachIndexed { index, row ->
            val prevNow = index > 0 && rows[index - 1].state == LessonState.Now
            val currNow = row.state == LessonState.Now
            val bandChanged = showBands && row.band.isNotBlank() && row.band != lastBand
            if (bandChanged) {
                if (index > 0) {
                    if (prevNow) {
                        Spacer(Modifier.height(Space.xs))
                    } else {
                        HairlineDivider(modifier = Modifier.padding(horizontal = rowPadH))
                    }
                }
                Text(
                    row.band,
                    modifier = Modifier.padding(
                        start = rowPadH,
                        end = rowPadH,
                        top = if (index == 0) Space.xs else Space.s,
                        bottom = Space.xs,
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = Tone.muted(),
                )
                lastBand = row.band
            } else if (index > 0) {
                if (prevNow || currNow) {
                    Spacer(Modifier.height(Space.xs))
                } else {
                    // 分隔线从课名那一列起：行内边距 + 时间列 + 色条两侧间距 + 色条。
                    HairlineDivider(
                        modifier = Modifier.padding(end = rowPadH),
                        startIndent = rowPadH + TimeCol + Space.m * 2 + AccentBar,
                    )
                }
            }
            TimelineItem(
                row = row,
                accent = lessonAccent(row.accentKey, dark, customTintHex, courseColors),
                fullBleed = false,
                innerInset = innerInset,
            )
        }
    }
}

@Composable
private fun TimelineItem(
    row: TimelineRow,
    accent: Color,
    fullBleed: Boolean = false,
    innerInset: Dp = 6.dp,
) {
    val dark = LocalQingkeDark.current
    val uiMode = QingkeAdaptiveTheme.mode
    val miuixVariant = QingkeAdaptiveTheme.miuixVariant
    val palette = QingkeAdaptiveTheme.palette
    val cardStyle = LocalQingkeCardStyle.current
    val blurEnabled = LocalQingkeBlurEnabled.current
    val muted = Tone.muted()
    val past = row.state == LessonState.Past
    val isNow = row.state == LessonState.Now
    val highlight = isNow || row.state == LessonState.Next
    val radius = LocalPanelRadius.current
    val itemCorner = when {
        uiMode == QingkeUiMode.Fluent -> if (fullBleed) palette.cardRadius else palette.innerRadius
        uiMode == QingkeUiMode.Glasmio -> if (fullBleed) palette.cardRadius else (palette.cardRadius - innerInset).coerceAtLeast(14.dp)
        uiMode == QingkeUiMode.Material -> if (fullBleed) palette.cardRadius else (palette.cardRadius - innerInset).coerceAtLeast(12.dp)
        fullBleed -> radius
        else -> (radius - innerInset).coerceAtLeast(6.dp)
    }
    val itemShape = remember(itemCorner) { Radius.squircle(itemCorner) }
    val darkGlass = dark && cardStyle == COURSE_STYLE_SOFT_GLASS && !LocalQingkeCustomBackground.current
    val nowWash = when {
        !isNow -> Color.Transparent
        uiMode == QingkeUiMode.Fluent -> accent.copy(alpha = if (dark) 0.16f else 0.10f)
        uiMode == QingkeUiMode.Material && darkGlass -> accent.copy(alpha = 0.20f)
        uiMode == QingkeUiMode.Material -> lerp(palette.cardSurface, accent, if (dark) 0.24f else 0.14f)
        uiMode == QingkeUiMode.Glasmio -> accent.copy(
            alpha = when (cardStyle) {
                COURSE_STYLE_SOFT_GLASS -> if (dark) 0.20f else 0.13f
                COURSE_STYLE_FROSTED -> if (dark) 0.16f else 0.11f
                else -> if (dark) 0.15f else 0.10f
            },
        )
        uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3 -> accent.copy(alpha = if (dark) 0.15f else 0.10f)
        cardStyle == COURSE_STYLE_SOFT_GLASS -> accent.copy(alpha = if (dark) 0.18f else 0.11f)
        cardStyle == COURSE_STYLE_FROSTED -> accent.copy(alpha = if (dark) 0.14f else 0.09f)
        else -> accent.copy(alpha = if (dark) 0.13f else 0.08f)
    }
    // 严格按四套 UI 风格区分「上课中」高亮材质：
    // - Glasmio：iOS 26/27 彩色液态玻璃顶部微光与镜面边，绝不泄漏 MIUIX EdgeStrokes；
    // - Fluent：Win11 4dp 描边高亮；
    // - Material：纯正 M3 Tonal 色彩容器，无边光无硬框；
    // - MIUIX OS4：原生双光源 GlassEdgeStrokes / EdgeStrokes；OS3：清爽平面高亮，零边光。
    val nowSurfaceMod = if (isNow && !fullBleed) {
        val rimMod = when {
            // 暗底已有外卡的斜向柔光，内层只收一条课程色细边，避免再次给文字叠白光。
            uiMode == QingkeUiMode.Glasmio && darkGlass -> Modifier.border(0.5.dp, accent.copy(alpha = 0.22f), itemShape)
            uiMode == QingkeUiMode.Glasmio -> {
                val glasmioRim = remember(dark, accent, cardStyle) {
                    val topA = if (cardStyle == COURSE_STYLE_SOFT_GLASS) (if (dark) 0.34f else 0.88f) else (if (dark) 0.22f else 0.72f)
                    val botA = if (cardStyle == COURSE_STYLE_SOFT_GLASS) (if (dark) 0.32f else 0.26f) else (if (dark) 0.22f else 0.18f)
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = topA),
                            accent.copy(alpha = botA),
                        ),
                    )
                }
                val glasmioSheen = remember(dark, cardStyle) {
                    val sheenA = if (cardStyle == COURSE_STYLE_SOFT_GLASS) (if (dark) 0.10f else 0.32f) else (if (dark) 0.05f else 0.16f)
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = sheenA),
                        0.45f to Color.Transparent,
                    )
                }
                Modifier
                    .drawWithContent {
                        drawContent()
                        drawRect(glasmioSheen)
                    }
                    .border(0.75.dp, glasmioRim, itemShape)
            }
            uiMode == QingkeUiMode.Fluent -> Modifier.border(
                width = 1.dp,
                color = accent.copy(alpha = if (dark) 0.42f else 0.30f),
                shape = itemShape,
            )
            uiMode == QingkeUiMode.Material -> Modifier
            uiMode == QingkeUiMode.Miuix && miuixVariant == MiuixVisualVariant.Os3 -> Modifier
            cardStyle == COURSE_STYLE_SOFT_GLASS && blurEnabled && isRuntimeShaderSupported() -> Modifier.edgeStroke(
                shape = itemShape,
                stroke = GlassEdgeStrokes.forTheme(dark, GlassEdgeStrokes.SmallLight, GlassEdgeStrokes.SmallDark),
                alpha = if (dark) 0.64f else 0.54f,
            )
            cardStyle == COURSE_STYLE_SOFT_GLASS -> Modifier.border(
                width = 0.75.dp,
                color = accent.copy(alpha = if (dark) 0.34f else 0.22f),
                shape = itemShape,
            )
            cardStyle == COURSE_STYLE_FROSTED && blurEnabled && isRuntimeShaderSupported() -> Modifier.edgeStroke(
                shape = itemShape,
                stroke = if (dark) EdgeStrokes.SmallDark else EdgeStrokes.SmallLight,
                alpha = if (dark) 0.48f else 0.38f,
            )
            else -> Modifier
        }
        Modifier
            .clip(itemShape)
            .background(nowWash)
            .then(rimMod)
    } else if (fullBleed) {
        Modifier.background(nowWash)
    } else {
        Modifier.clip(itemShape)
    }
    val padH = if (fullBleed) Inset.page else Inset.page - innerInset
    val padV = if (fullBleed) RowPadV + Space.xs else RowPadV
    Row(
        Modifier
            .fillMaxWidth()
            .then(nowSurfaceMod)
            .clickable(onClick = row.onClick)
            .heightIn(min = Inset.rowMin)
            .padding(horizontal = padH, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fontScale = LocalDensity.current.fontScale
        val largeText = fontScale > 1.15f
        Column(Modifier.width(TimeCol * fontScale.coerceIn(1f, 1.5f))) {
            Text(
                row.startClock,
                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = when {
                    highlight -> MiuixTheme.colorScheme.primary
                    past -> muted
                    else -> MiuixTheme.colorScheme.onBackground
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.endClock.isNotBlank()) {
                Text(
                    row.endClock,
                    style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                    fontSize = Type.tiny,
                    color = muted,
                    maxLines = 1,
                )
            }
        }
        val accentBarShape = remember(uiMode) {
            if (uiMode == QingkeUiMode.Fluent) RoundedCornerShape(1.5.dp) else Radius.pill
        }
        val accentBarWidth = if (uiMode == QingkeUiMode.Fluent) 3.dp else AccentBar
        Box(
            Modifier
                .padding(horizontal = if (largeText) Space.s else Space.m)
                .width(accentBarWidth)
                .height(34.dp)
                .clip(accentBarShape)
                .background(if (past) muted.copy(alpha = 0.35f) else accent),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                row.title,
                style = MiuixTheme.textStyles.main,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                color = if (past) muted else MiuixTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.detail.isNotBlank()) {
                Spacer(Modifier.height(Space.xs / 2))
                Text(row.detail, style = MiuixTheme.textStyles.footnote1, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (largeText && row.state != LessonState.Later) {
                Spacer(Modifier.height(Space.xs))
                LessonTag(row.state)
            }
        }
        if (!largeText) LessonTag(row.state, Modifier.padding(start = Space.s))
    }
}

@Composable
private fun LessonTag(state: LessonState, modifier: Modifier = Modifier) {
    when (state) {
        LessonState.Now -> StatusTag("上课中", filled = true, modifier = modifier)
        LessonState.Next -> StatusTag("下一节", modifier = modifier)
        LessonState.Past -> StatusTag("已结束", color = Tone.muted(), modifier = modifier)
        LessonState.Later -> Unit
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
@Immutable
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
 * 同类条目分组展示（与 ListGroup 一致地自动适配四种 UI 风格）：
 * - MIUIX / Glasmio：单张连续圆角卡片 + 缩进细分割线；
 * - Fluent：每条独立 4dp 描边卡片（间距 4dp）；
 * - Material：Expressive 分段卡片（外层 22dp、内项 6dp、间距 2dp）。
 */
@Composable
internal fun BriefGroup(rows: List<BriefRow>, footer: String = "", onFooter: (() -> Unit)? = null) {
    if (rows.isEmpty()) return
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val hasFooter = footer.isNotBlank() && onFooter != null
    val singleFullBleed = rows.size == 1 && !hasFooter
    if (singleFullBleed) {
        QingkeCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
            cornerRadius = if (uiMode == QingkeUiMode.Glasmio) palette.cardRadius else LocalPanelRadius.current,
            insideMargin = PaddingValues(0.dp),
        ) {
            BriefItem(rows.first(), verticalPad = RowPadV + Space.xs)
        }
        return
    }
    val footerRow: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = { onFooter?.invoke() })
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
    when (uiMode) {
        QingkeUiMode.Fluent -> {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
            ) {
                rows.forEach { row ->
                    QingkeCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = palette.innerRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BriefItem(row)
                    }
                }
                if (hasFooter) {
                    QingkeCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = palette.innerRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        footerRow()
                    }
                }
            }
        }
        QingkeUiMode.Material -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Inset.page)
                    .clip(RoundedCornerShape(palette.cardRadius)),
                verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
            ) {
                rows.forEach { row ->
                    QingkeCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 6.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BriefItem(row)
                    }
                }
                if (hasFooter) {
                    QingkeCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 6.dp,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        footerRow()
                    }
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            QingkeCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
                cornerRadius = palette.cardRadius,
                insideMargin = PaddingValues(vertical = 2.dp),
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) HairlineDivider(startIndent = Inset.page, color = palette.separator)
                    BriefItem(row)
                }
                if (hasFooter) {
                    HairlineDivider(startIndent = Inset.page, color = palette.separator)
                    footerRow()
                }
            }
        }
        QingkeUiMode.Miuix -> {
            GroupCard {
                rows.forEachIndexed { index, row ->
                    if (index > 0) RowDivider(start = Inset.page)
                    BriefItem(row)
                }
                if (hasFooter) {
                    RowDivider(start = Inset.page)
                    footerRow()
                }
            }
        }
    }
}

@Composable
private fun BriefItem(row: BriefRow, verticalPad: Dp = RowPadV) {
    val muted = Tone.muted()
    val tabActive = LocalQingkeTabActive.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
            .heightIn(min = Inset.rowMin)
            .padding(horizontal = Inset.page, vertical = verticalPad)
            .alpha(if (row.dimmed) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val useBriefMarquee = tabActive && row.title.length > 8
            Text(
                row.title,
                modifier = if (useBriefMarquee) {
                    Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 2400,
                        velocity = 24.dp,
                    )
                } else {
                    Modifier
                },
                style = MiuixTheme.textStyles.main,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = if (useBriefMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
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
