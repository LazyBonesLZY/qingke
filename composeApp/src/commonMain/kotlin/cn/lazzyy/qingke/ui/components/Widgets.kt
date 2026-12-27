package cn.lazzyy.qingke.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.lazzyy.qingke.LocalQingkeCustomBackground
import cn.lazzyy.qingke.LocalQingkeDark
import cn.lazzyy.qingke.ui.adaptive.QingkeAdaptiveTheme
import cn.lazzyy.qingke.ui.adaptive.QingkeSectionTitle
import cn.lazzyy.qingke.ui.adaptive.QingkeSettingsCard
import cn.lazzyy.qingke.ui.adaptive.QingkeUiMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

val CanvasStatHeight = 72.dp
val CanvasRowHeight = 88.dp
private val TileGap = Space.s

/** 列表行徽标的最大宽度：再长就省略，保证左侧标题至少有一大半宽度。 */
private val BadgeMaxWidth = 120.dp

@Composable
fun ScrollText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = MiuixTheme.textStyles.main,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    val tabActive = LocalQingkeTabActive.current
    val needsMarquee = tabActive && text.length > 8
    Text(
        text = text,
        modifier = if (needsMarquee) {
            modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 32.dp)
        } else {
            modifier
        },
        color = color,
        style = style,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        lineHeight = lineHeight,
        maxLines = 1,
        softWrap = false,
        overflow = if (needsMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

/**
 * 页面标题随设计语言调整字号与字重；空间不足时允许换行，保留右侧操作。
 * [trailing] 放在标题同一行右侧（例如一个小按钮），不传就没有。
 */
@Composable
fun ScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val customBg = LocalQingkeCustomBackground.current
    val dark = LocalQingkeDark.current
    val uiMode = QingkeAdaptiveTheme.mode
    val titleSize = when (uiMode) {
        QingkeUiMode.Glasmio -> 31.sp
        QingkeUiMode.Fluent -> 26.sp
        QingkeUiMode.Material -> 30.sp
        QingkeUiMode.Miuix -> Type.largeTitle
    }
    val textShadow = if (customBg) {
        Shadow(
            color = if (dark) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.70f),
            offset = Offset(0f, 1f),
            blurRadius = 6f,
        )
    } else {
        null
    }
    val muted = if (customBg) MiuixTheme.colorScheme.onBackground.copy(alpha = 0.78f) else Tone.muted()
    Column(modifier.fillMaxWidth().padding(horizontal = Inset.page)) {
        if (eyebrow.isNotBlank()) {
            Text(
                eyebrow,
                style = MiuixTheme.textStyles.footnote1.copy(shadow = textShadow),
                color = if (uiMode == QingkeUiMode.Material && !customBg) MiuixTheme.colorScheme.primary else muted,
                fontWeight = if (uiMode == QingkeUiMode.Material) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.xs))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MiuixTheme.textStyles.title2.copy(shadow = textShadow),
                fontSize = titleSize,
                lineHeight = titleSize * 1.22f,
                fontWeight = when (uiMode) {
                    QingkeUiMode.Glasmio -> FontWeight.Bold
                    QingkeUiMode.Material -> FontWeight.Medium
                    else -> FontWeight.SemiBold
                },
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailing != null) {
                Spacer(Modifier.width(Space.m))
                trailing()
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(
                subtitle,
                style = MiuixTheme.textStyles.body2.copy(shadow = textShadow),
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun InfoCard(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    height: Dp? = CanvasRowHeight,
    tintTitle: Boolean = false,
    dimmed: Boolean = false,
    center: Boolean = false,
    progress: Float? = null,
    progressLabel: String = "",
    onClick: (() -> Unit)? = null,
) {
    val wrap = height == null
    val align = if (center) TextAlign.Center else TextAlign.Start
    val titleColor = if (tintTitle) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground
    val muted = Tone.muted()
    val cardMod = modifier
        .fillMaxWidth()
        .then(if (height != null) Modifier.height(height) else Modifier.heightIn(min = CanvasRowHeight))
        .alpha(if (dimmed) 0.45f else 1f)
    val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Column(
            modifier = if (wrap) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
            verticalArrangement = if (progress != null && !wrap) Arrangement.SpaceBetween else Arrangement.Center,
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                if (wrap) {
                    Text(
                        title,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = align,
                        style = MiuixTheme.textStyles.main,
                        fontWeight = FontWeight.Medium,
                        color = titleColor,
                    )
                } else {
                    ScrollText(
                        title,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = align,
                        style = MiuixTheme.textStyles.main,
                        fontWeight = FontWeight.Medium,
                        color = titleColor,
                    )
                }
                summary.split('\n').filter { it.isNotBlank() }.forEach { line ->
                    Spacer(Modifier.height(Space.xs))
                    if (wrap) {
                        Text(
                            line,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = align,
                            style = MiuixTheme.textStyles.body2,
                            color = muted,
                        )
                    } else {
                        ScrollText(
                            line,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = align,
                            style = MiuixTheme.textStyles.body2,
                            color = muted,
                        )
                    }
                }
            }
            if (progress != null) {
                Spacer(Modifier.height(if (wrap) Space.m else Space.s))
                CardProgressRow(progress = progress, progressLabel = progressLabel)
            }
        }
    }
    QingkeCard(
        modifier = cardMod,
        insideMargin = Inset.card,
        pressFeedbackType = if (onClick != null) PressFeedbackType.Sink else PressFeedbackType.None,
        onClick = onClick,
        content = body,
    )
}

@Composable
private fun CardProgressRow(
    progress: Float,
    progressLabel: String,
    track: Color = MiuixTheme.colorScheme.primary.copy(alpha = 0.18f),
    fill: Color = MiuixTheme.colorScheme.primary,
    labelColor: Color = Tone.muted(),
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ProgressTrack(progress = progress, modifier = Modifier.weight(1f), color = fill, trackColor = track)
        if (progressLabel.isNotBlank()) {
            Spacer(Modifier.width(Space.s))
            Text(
                progressLabel,
                style = MiuixTheme.textStyles.footnote1,
                color = labelColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun StatRow(items: List<Pair<String, String>>, onClicks: List<(() -> Unit)?> = emptyList()) {
    if (items.isEmpty()) return
    QingkeCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Inset.page),
        insideMargin = PaddingValues(0.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth / LocalDensity.current.fontScale < 76.dp * items.size) 2 else items.size
            Column {
                items.chunked(columns).forEachIndexed { line, group ->
                    if (line > 0) HairlineDivider(Modifier.padding(horizontal = Space.l))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        group.forEachIndexed { index, (value, label) ->
                            val click = onClicks.getOrNull(line * columns + index)
                            if (index > 0) Spacer(Modifier.width(1.dp).height(Space.xl).background(Tone.divider()))
                            Column(
                                Modifier.weight(1f)
                                    .then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
                                    .heightIn(min = CanvasStatHeight)
                                    .padding(horizontal = Space.xs, vertical = Space.s),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    value,
                                    style = MiuixTheme.textStyles.title3.copy(fontFeatureSettings = Type.TabularNumerals),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (click != null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground,
                                )
                                Spacer(Modifier.height(Space.xs))
                                Text(label, style = MiuixTheme.textStyles.footnote1, color = Tone.muted(), textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FactGrid(
    fields: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val rows = responsiveFactRows(fields)
    val uiMode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    val tileRadius = when (uiMode) {
        QingkeUiMode.Fluent -> palette.cardRadius
        QingkeUiMode.Glasmio -> 18.dp
        QingkeUiMode.Material -> 16.dp
        QingkeUiMode.Miuix -> palette.innerRadius.coerceAtLeast(14.dp)
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TileGap)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                row.forEach { (label, value) ->
                    QingkeCard(
                        modifier = (if (row.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                            .fillMaxHeight(),
                        cornerRadius = tileRadius,
                        insideMargin = PaddingValues(Space.m),
                    ) {
                        Text(label, style = MiuixTheme.textStyles.footnote1, color = Tone.muted())
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            value,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }
}

/** 列表行右侧徽标的语气：成绩好坏、提醒、普通计数。 */
enum class BadgeTone { Neutral, Accent, Good, Warn, Muted }

@Immutable
data class ListRow(
    val title: String,
    val summary: String = "",
    /** 右侧醒目的值：成绩、条数、状态；空就画箭头（可点时）。 */
    val badge: String = "",
    val tone: BadgeTone = BadgeTone.Neutral,
    val leading: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
)

/** 长分组按小卡片懒加载，避免滑入一学期成绩时一次创建所有行。短列表保留单卡。 */
internal fun LazyListScope.lazyListGroup(key: String, title: String, rows: List<ListRow>) =
    lazyListGroup(key, title, rows) { it }

/** 大量结果仅为可见分组生成文字与回调，滚出屏幕后由 LazyColumn 回收。 */
internal fun <T> LazyListScope.lazyListGroup(key: String, title: String, rows: List<T>, row: (T) -> ListRow) {
    if (rows.isEmpty()) return
    val groupSize = 6
    val count = (rows.size + groupSize - 1) / groupSize
    items(
        count = count,
        key = { index -> if (index == 0) key else "$key-part-$index" },
        contentType = { index -> if (index == 0) "list-group" else "list-continuation" },
    ) { index ->
        if (index == 0) QingkeSectionTitle(text = title) else Spacer(Modifier.height(Space.s))
        val start = index * groupSize
        val visible = remember(rows, start, row) {
            rows.subList(start, minOf(start + groupSize, rows.size)).map(row)
        }
        ListGroup(visible)
    }
}

/**
 * 一组同类条目：
 * - MIUIX：单张 [QingkeCard] + 细分割线
 * - Glasmio：24dp 连续圆角卡片 + 缩进细分割线
 * - Fluent：独立 4dp 微圆角描边卡片（间距 4dp）
 * - Material：Expressive 分段卡片（首尾 22dp 外圆角、中间 6dp 内圆角、间距 2dp）
 */
@Composable
fun ListGroup(rows: List<ListRow>, modifier: Modifier = Modifier.padding(horizontal = Inset.page)) {
    if (rows.isEmpty()) return
    val mode = QingkeAdaptiveTheme.mode
    val palette = QingkeAdaptiveTheme.palette
    when (mode) {
        QingkeUiMode.Miuix -> {
            QingkeCard(modifier = modifier.fillMaxWidth(), insideMargin = PaddingValues(vertical = Space.xs)) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) {
                        HairlineDivider(startIndent = Inset.page + if (row.leading != null) 44.dp else 0.dp)
                    }
                    ListRowItem(row)
                }
            }
        }
        QingkeUiMode.Glasmio -> {
            QingkeCard(
                modifier = modifier.fillMaxWidth(),
                cornerRadius = palette.cardRadius,
                insideMargin = PaddingValues(vertical = 2.dp),
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) {
                        HairlineDivider(
                            startIndent = Inset.page + if (row.leading != null) 44.dp else 0.dp,
                            color = palette.separator,
                        )
                    }
                    ListRowItem(row)
                }
            }
        }
        QingkeUiMode.Fluent -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(palette.segmentedItemGap),
            ) {
                val itemShape = remember(palette.innerRadius) { RoundedCornerShape(palette.innerRadius) }
                rows.forEach { row ->
                    ListRowItem(
                        row = row,
                        itemModifier = Modifier.adaptiveGroupTileSurface(shape = itemShape, bordered = true),
                    )
                }
            }
        }
        QingkeUiMode.Material -> {
            QingkeSettingsCard(modifier = modifier.fillMaxWidth()) {
                val innerShape = remember { RoundedCornerShape(6.dp) }
                rows.forEach { row ->
                    ListRowItem(
                        row = row,
                        itemModifier = Modifier.adaptiveGroupTileSurface(shape = innerShape, bordered = false),
                    )
                }
            }
        }
    }
}

/** 纯数字类徽标（分数、绩点、百分比）才用大号字；「未出分」「3 条待办」这类文字走正文字号，不喧宾夺主。 */
private fun String.isNumericBadge(): Boolean =
    isNotEmpty() && length <= 6 && any { it.isDigit() } &&
        all { it.isDigit() || it == '.' || it == '+' || it == '-' || it == '%' || it == '/' }

@Composable
private fun ListRowItem(
    row: ListRow,
    itemModifier: Modifier = Modifier,
) {
    val muted = Tone.muted()
    Row(
        itemModifier
            .fillMaxWidth()
            .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
            .heightIn(min = if (row.summary.isBlank()) Inset.rowMinCompact else Inset.rowMin)
            .padding(horizontal = Inset.page, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.leading != null) {
            row.leading.invoke()
            Spacer(Modifier.width(Space.m))
        }
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                style = MiuixTheme.textStyles.main,
                color = MiuixTheme.colorScheme.onBackground,
            )
            if (row.summary.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(row.summary, style = MiuixTheme.textStyles.footnote1, color = muted)
            }
        }
        if (row.badge.isNotBlank()) {
            Spacer(Modifier.width(Space.m))
            val color = when (row.tone) {
                BadgeTone.Neutral -> MiuixTheme.colorScheme.onBackground
                BadgeTone.Accent -> MiuixTheme.colorScheme.primary
                BadgeTone.Good -> Tone.success()
                BadgeTone.Warn -> Tone.danger()
                BadgeTone.Muted -> muted
            }
            val big = row.tone != BadgeTone.Muted && row.badge.isNumericBadge()
            Text(
                row.badge,
                modifier = Modifier.widthIn(max = BadgeMaxWidth),
                style = when {
                    big -> MiuixTheme.textStyles.title3.copy(fontFeatureSettings = Type.TabularNumerals)
                    row.tone == BadgeTone.Muted -> MiuixTheme.textStyles.footnote1
                    else -> MiuixTheme.textStyles.body2.copy(fontFeatureSettings = Type.TabularNumerals)
                },
                fontWeight = when {
                    big -> FontWeight.SemiBold
                    row.tone == BadgeTone.Muted -> FontWeight.Normal
                    else -> FontWeight.Medium
                },
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.onClick != null) {
            Spacer(Modifier.width(Space.s))
            RowChevron()
        }
    }
}
