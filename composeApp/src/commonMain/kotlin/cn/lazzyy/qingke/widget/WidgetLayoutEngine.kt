package cn.lazzyy.qingke.widget

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 小组件逻辑尺寸（单位 dp）。 */
data class WidgetSizeDp(val widthDp: Float, val heightDp: Float)

/** 按真实尺寸等比换算后的位图像素规格，保证任意密度与像素预算下都不拉伸变形。 */
data class WidgetBitmapSpec(
    val widthDp: Float,
    val heightDp: Float,
    val widthPx: Int,
    val heightPx: Int,
    val pxPerDp: Float,
)

enum class SquareWidgetMode { Micro1x1, Strip2x1, Focus2x2 }

enum class DayWidgetMode { HeroFocus, CompactList, WideList, WideGrid }

data class DayWidgetLayoutPlan(
    val mode: DayWidgetMode,
    val padDp: Float,
    val headerHeightDp: Float,
    val headerGapDp: Float,
    val gapDp: Float,
    val colGapDp: Float,
    val bodyHeightDp: Float,
    val rowCapacity: Int,
    val maxVisible: Int,
    val visibleCount: Int,
    val overflowCount: Int,
    val usedRows: Int,
    val rowHeightDp: Float,
)

data class TodayTomorrowLayoutPlan(
    val padDp: Float,
    val headerHeightDp: Float,
    val headerGapDp: Float,
    val colGapDp: Float,
    val rowGapDp: Float,
    val bodyHeightDp: Float,
    val maxRowsPerColumn: Int,
)

data class WeekWindowPlan(
    val startIndex: Int,
    val count: Int,
    val hiddenCount: Int,
    val rowHeightDp: Float,
)

data class FittedTextBlock(
    val textSize: Float,
    val lines: List<String>,
    val truncated: Boolean,
)

/**
 * 桌面小组件纯几何与自适应排版引擎（参考 SleepDown 与 NexioSchedule 响应式尺寸策略）：
 * - API 31+ 按桌面下发的真实候选尺寸独立渲染，旧系统严格按竖屏 (minW, maxH) / 横屏 (maxW, minH) 配对，杜绝拉伸变形；
 * - 统一以 pxPerDp 比例绘制，并对系统大字体做温和补偿，避免字号失控挤爆卡片；
 * - 1×1 / 2×2 / 4×2 / 4×3 / 4×4 全尺寸自适应：课程名支持自动换多行 + 渐进缩字以尽量完整显示，
 *   多节课时严格遵守最小舒适行高并通过 +N / 余量圆点提示，绝不硬塞挤压。
 */
object WidgetLayoutEngine {
    /** 单次 Binder IPC 传输的全部位图总像素预算（ARGB_8888 约 880KB，稳妥低于 1MB 上限）。 */
    const val TOTAL_BINDER_PIXEL_BUDGET = 220_000L

    fun resolveCandidateSizes(
        optionSizes: List<WidgetSizeDp>,
        minWidthDp: Int,
        minHeightDp: Int,
        maxWidthDp: Int,
        maxHeightDp: Int,
        fallback: WidgetSizeDp,
        minAllowedDp: Float = 40f,
    ): List<WidgetSizeDp> {
        val fromOptions = optionSizes
            .filter { it.widthDp >= minAllowedDp && it.heightDp >= minAllowedDp }
            .map { WidgetSizeDp(it.widthDp.roundToInt().toFloat(), it.heightDp.roundToInt().toFloat()) }
            .distinct()
        if (fromOptions.isNotEmpty()) {
            return if (fromOptions.size <= 2) {
                fromOptions
            } else {
                // 超过 2 组候选尺寸时保留最具代表性的竖屏态与横屏态，确保单张位图保持高清晰度且不爆 Binder 预算。
                val portrait = fromOptions.minBy { it.widthDp / it.heightDp }
                val landscape = fromOptions.maxBy { it.widthDp / it.heightDp }
                listOf(portrait, landscape).distinct()
            }
        }
        val minW = minWidthDp.takeIf { it > 0 }?.toFloat() ?: fallback.widthDp
        val minH = minHeightDp.takeIf { it > 0 }?.toFloat() ?: fallback.heightDp
        val maxW = maxWidthDp.takeIf { it > 0 }?.toFloat()?.coerceAtLeast(minW) ?: minW
        val maxH = maxHeightDp.takeIf { it > 0 }?.toFloat()?.coerceAtLeast(minH) ?: minH
        val portrait = WidgetSizeDp(minW.coerceAtLeast(minAllowedDp), maxH.coerceAtLeast(minAllowedDp))
        val landscape = WidgetSizeDp(maxW.coerceAtLeast(minAllowedDp), minH.coerceAtLeast(minAllowedDp))
        return listOf(portrait, landscape).distinct()
    }

    fun computeBitmapSpec(
        size: WidgetSizeDp,
        density: Float,
        variantCount: Int = 1,
        totalPixelBudget: Long = TOTAL_BINDER_PIXEL_BUDGET,
    ): WidgetBitmapSpec {
        val safeW = size.widthDp.coerceAtLeast(40f)
        val safeH = size.heightDp.coerceAtLeast(40f)
        val safeDensity = density.coerceIn(1f, 4f)
        val perVariantBudget = (totalPixelBudget / variantCount.coerceAtLeast(1)).coerceIn(80_000L, totalPixelBudget)
        // 小尺寸 1×1 位图保证至少约 160px 边长，防止高密屏上字体锯齿。
        val minScale = maxOf(safeDensity, 160f / minOf(safeW, safeH))
        var widthPx = (safeW * minScale).roundToInt().coerceAtLeast(120)
        var heightPx = (safeH * minScale).roundToInt().coerceAtLeast(120)
        val pixels = widthPx.toLong() * heightPx.toLong()
        if (pixels > perVariantBudget) {
            val shrink = sqrt(perVariantBudget.toDouble() / pixels.toDouble())
            widthPx = (widthPx * shrink).roundToInt().coerceAtLeast(100)
            heightPx = (heightPx * shrink).roundToInt().coerceAtLeast(100)
        }
        val pxPerDp = minOf(widthPx / safeW, heightPx / safeH)
        return WidgetBitmapSpec(
            widthDp = safeW,
            heightDp = safeH,
            widthPx = widthPx,
            heightPx = heightPx,
            pxPerDp = pxPerDp,
        )
    }

    /** 温和补偿系统字体缩放：让大字号用户在小组件上略微放大，但不至于撑破固定 dp 边界。 */
    fun textScaleFor(fontScale: Float): Float {
        val extra = (fontScale - 1f).coerceIn(-0.15f, 0.35f)
        return (1f + extra * 0.25f).coerceIn(0.94f, 1.10f)
    }

    fun resolveSquareMode(size: WidgetSizeDp): SquareWidgetMode = when {
        size.widthDp >= 120f && size.heightDp < 108f -> SquareWidgetMode.Strip2x1
        minOf(size.widthDp, size.heightDp) < 108f -> SquareWidgetMode.Micro1x1
        else -> SquareWidgetMode.Focus2x2
    }

    fun planDayWidget(size: WidgetSizeDp, remainingCount: Int): DayWidgetLayoutPlan {
        val narrow = size.widthDp < 215f
        val short = size.heightDp < 175f
        val padDp = when {
            narrow && size.heightDp < 145f -> 10f
            narrow -> 11f
            short -> 12f
            else -> 14f
        }
        val headerHeightDp = if (narrow || short) 22f else 26f
        val headerGapDp = if (narrow || short) 6f else 8f
        val bodyHeightDp = (size.heightDp - padDp * 2f - headerHeightDp - headerGapDp).coerceAtLeast(40f)
        val safeCount = remainingCount.coerceAtLeast(0)

        if (narrow) {
            val gapDp = 5.5f
            val minRowDp = 46f
            val maxRowDp = 62f
            val canFitTwo = bodyHeightDp >= minRowDp * 2f + gapDp
            if (safeCount <= 1 || !canFitTwo) {
                val shown = safeCount.coerceAtMost(1)
                return DayWidgetLayoutPlan(
                    mode = DayWidgetMode.HeroFocus,
                    padDp = padDp,
                    headerHeightDp = headerHeightDp,
                    headerGapDp = headerGapDp,
                    gapDp = gapDp,
                    colGapDp = 0f,
                    bodyHeightDp = bodyHeightDp,
                    rowCapacity = 1,
                    maxVisible = 1,
                    visibleCount = shown,
                    overflowCount = (safeCount - shown).coerceAtLeast(0),
                    usedRows = 1,
                    rowHeightDp = bodyHeightDp,
                )
            }
            val rowCap = floor((bodyHeightDp + gapDp) / (minRowDp + gapDp)).toInt().coerceIn(2, 6)
            val shown = safeCount.coerceAtMost(rowCap)
            val rowH = ((bodyHeightDp - gapDp * (shown - 1)) / shown).coerceAtMost(maxRowDp)
            return DayWidgetLayoutPlan(
                mode = DayWidgetMode.CompactList,
                padDp = padDp,
                headerHeightDp = headerHeightDp,
                headerGapDp = headerGapDp,
                gapDp = gapDp,
                colGapDp = 0f,
                bodyHeightDp = bodyHeightDp,
                rowCapacity = rowCap,
                maxVisible = rowCap,
                visibleCount = shown,
                overflowCount = (safeCount - shown).coerceAtLeast(0),
                usedRows = shown,
                rowHeightDp = rowH,
            )
        }

        val gapDp = 6f
        val colGapDp = 7f
        val minRowDp = 48f
        val maxRowDp = 64f
        val singleColCap = floor((bodyHeightDp + gapDp) / (minRowDp + gapDp)).toInt().coerceIn(1, 6)
        val useGrid = safeCount > singleColCap && size.widthDp >= 250f
        val maxVisible = if (useGrid) singleColCap * 2 else singleColCap
        val shown = safeCount.coerceAtMost(maxVisible)
        val usedRows = if (useGrid) ceil(shown / 2f).toInt().coerceAtLeast(1) else shown.coerceAtLeast(1)
        val rowH = ((bodyHeightDp - gapDp * (usedRows - 1)) / usedRows).coerceAtMost(maxRowDp)
        return DayWidgetLayoutPlan(
            mode = if (useGrid) DayWidgetMode.WideGrid else DayWidgetMode.WideList,
            padDp = padDp,
            headerHeightDp = headerHeightDp,
            headerGapDp = headerGapDp,
            gapDp = gapDp,
            colGapDp = if (useGrid) colGapDp else 0f,
            bodyHeightDp = bodyHeightDp,
            rowCapacity = singleColCap,
            maxVisible = maxVisible,
            visibleCount = shown,
            overflowCount = (safeCount - shown).coerceAtLeast(0),
            usedRows = usedRows,
            rowHeightDp = rowH,
        )
    }

    fun planTodayTomorrow(size: WidgetSizeDp): TodayTomorrowLayoutPlan {
        val compact = size.widthDp < 260f || size.heightDp < 150f
        val padDp = if (compact) 10f else 12f
        val headerHeightDp = if (compact) 20f else 22f
        val headerGapDp = 5f
        val colGapDp = if (size.widthDp < 260f) 9f else 12f
        val rowGapDp = 5f
        val minRowDp = 45f
        val bodyHeightDp = (size.heightDp - padDp * 2f - headerHeightDp - headerGapDp).coerceAtLeast(36f)
        val maxRows = floor((bodyHeightDp + rowGapDp) / (minRowDp + rowGapDp)).toInt().coerceIn(1, 5)
        return TodayTomorrowLayoutPlan(
            padDp = padDp,
            headerHeightDp = headerHeightDp,
            headerGapDp = headerGapDp,
            colGapDp = colGapDp,
            rowGapDp = rowGapDp,
            bodyHeightDp = bodyHeightDp,
            maxRowsPerColumn = maxRows,
        )
    }

    fun rowHeightForCount(bodyHeightDp: Float, count: Int, gapDp: Float, maxRowHeightDp: Float): Float {
        val safe = count.coerceAtLeast(1)
        return ((bodyHeightDp - gapDp * (safe - 1)) / safe).coerceAtMost(maxRowHeightDp).coerceAtLeast(24f)
    }

    fun planWeekWindow(
        totalBlocks: Int,
        availHeightDp: Float,
        activeBlockIndex: Int?,
        minRowHeightDp: Float = 22f,
    ): WeekWindowPlan {
        val safeTotal = totalBlocks.coerceAtLeast(1)
        val safeAvail = availHeightDp.coerceAtLeast(minRowHeightDp)
        val maxRows = floor(safeAvail / minRowHeightDp).toInt().coerceAtLeast(2)
        if (safeTotal <= maxRows) {
            return WeekWindowPlan(
                startIndex = 0,
                count = safeTotal,
                hiddenCount = 0,
                rowHeightDp = safeAvail / safeTotal,
            )
        }
        val anchor = (activeBlockIndex ?: 0).coerceIn(0, safeTotal - 1)
        val start = (anchor - 1).coerceIn(0, (safeTotal - maxRows).coerceAtLeast(0))
        return WeekWindowPlan(
            startIndex = start,
            count = maxRows,
            hiddenCount = safeTotal - maxRows,
            rowHeightDp = safeAvail / maxRows,
        )
    }

    /**
     * 自适应多行文本排版：优先按 [preferredSize] 排布，若超出可用行/高则按 [step] 逐步缩字到 [minSize]，
     * 力求在 1×1、2×2 与双列窄卡中完整呈现课程名称；极端超长时才在末行优雅省略。
     */
    fun fitWrappedLines(
        text: String,
        maxWidth: Float,
        maxHeight: Float,
        maxLines: Int,
        preferredSize: Float,
        minSize: Float,
        step: Float = 0.75f,
        lineHeightRatio: Float = 1.18f,
        measureText: (size: Float, s: String) -> Float,
    ): FittedTextBlock {
        val clean = text.trim()
        if (clean.isEmpty() || maxWidth <= 1f || maxLines <= 0) {
            return FittedTextBlock(preferredSize, emptyList(), truncated = false)
        }
        val floorSize = minSize.coerceAtMost(preferredSize).coerceAtLeast(1f)
        val safeStep = step.coerceAtLeast(0.25f)
        var size = preferredSize
        while (true) {
            val lineH = size * lineHeightRatio
            val allowedLines = minOf(maxLines, floor(maxHeight / lineH).toInt().coerceAtLeast(1))
            val attempt = wrapGreedy(clean, maxWidth, allowedLines) { measureText(size, it) }
            if (!attempt.second) {
                val balanced = balanceOrphanTwoLines(clean, attempt.first, maxWidth) { measureText(size, it) }
                return FittedTextBlock(textSize = size, lines = balanced, truncated = false)
            }
            if (size <= floorSize + 0.01f) {
                return FittedTextBlock(textSize = floorSize, lines = attempt.first, truncated = true)
            }
            size = (size - safeStep).coerceAtLeast(floorSize)
        }
    }

    /** 避免两行课程名在末行孤零零挂着单个汉字（如「…史纲 / 要」），均匀分成更协调的两行。 */
    private fun balanceOrphanTwoLines(
        text: String,
        lines: List<String>,
        maxWidth: Float,
        measure: (String) -> Float,
    ): List<String> {
        if (lines.size != 2 || lines[1].length != 1 || lines[0].length < 4) return lines
        val targetCut = ceil(text.length * 0.56f).toInt().coerceIn(2, text.length - 2)
        val first = text.substring(0, targetCut).trimEnd()
        val second = text.substring(targetCut).trimStart()
        return if (first.isNotEmpty() && second.length >= 2 && measure(first) <= maxWidth && measure(second) <= maxWidth) {
            listOf(first, second)
        } else {
            lines
        }
    }

    private fun wrapGreedy(
        text: String,
        maxWidth: Float,
        maxLines: Int,
        measure: (String) -> Float,
    ): Pair<List<String>, Boolean> {
        if (measure(text) <= maxWidth) return listOf(text) to false
        val lines = mutableListOf<String>()
        var index = 0
        while (index < text.length && lines.size < maxLines) {
            while (index < text.length && text[index] == ' ') index++
            if (index >= text.length) break
            val remaining = text.substring(index)
            val isLastLine = lines.size == maxLines - 1
            if (measure(remaining) <= maxWidth) {
                lines += remaining
                return lines to false
            }
            if (isLastLine) {
                lines += ellipsize(remaining, maxWidth, measure)
                return lines to true
            }
            var end = fitPrefixLength(remaining, maxWidth, measure)
            // 优先在空格或标点边界断行，避免英文单词或括号被硬劈开。
            if (end < remaining.length && end > 2) {
                val softBreak = findSoftBreak(remaining, end)
                if (softBreak != null) end = softBreak
            }
            lines += remaining.substring(0, end).trimEnd()
            index += end
        }
        return lines to (index < text.length)
    }

    private fun findSoftBreak(text: String, hardEnd: Int): Int? {
        val minKeep = (hardEnd * 0.58f).toInt().coerceAtLeast(2)
        for (i in hardEnd downTo minKeep) {
            val prev = text[i - 1]
            val curr = text.getOrNull(i)
            if (prev == ' ' || prev == '·' || prev == '-' || prev == '/' || prev == '、') return i
            if (curr == '(' || curr == '（') return i
        }
        return null
    }

    private fun fitPrefixLength(text: String, maxWidth: Float, measure: (String) -> Float): Int {
        var lo = 1
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (measure(text.substring(0, mid)) <= maxWidth) lo = mid else hi = mid - 1
        }
        return lo.coerceAtLeast(1)
    }

    fun ellipsize(text: String, maxWidth: Float, measure: (String) -> Float): String {
        if (text.isEmpty() || maxWidth <= 0f || measure(text) <= maxWidth) return text
        val ellipsis = "…"
        val extra = measure(ellipsis)
        if (maxWidth <= extra) return ellipsis
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (measure(text.substring(0, mid)) + extra <= maxWidth) lo = mid else hi = mid - 1
        }
        return if (lo <= 0) ellipsis else text.substring(0, lo).trimEnd() + ellipsis
    }
}
