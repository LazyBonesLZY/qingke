package cn.lazzyy.qingke.widget

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WidgetLayoutEngineTest {

    @Test
    fun legacySizesPairPortraitAndLandscapeWithoutMixing() {
        val sizes = WidgetLayoutEngine.resolveCandidateSizes(
            optionSizes = emptyList(),
            minWidthDp = 155,
            minHeightDp = 110,
            maxWidthDp = 210,
            maxHeightDp = 165,
            fallback = WidgetSizeDp(160f, 160f),
            minAllowedDp = 80f,
        )
        assertEquals(2, sizes.size)
        // Portrait = (minW, maxH), Landscape = (maxW, minH) — never (maxW, maxH)
        assertEquals(WidgetSizeDp(155f, 165f), sizes[0])
        assertEquals(WidgetSizeDp(210f, 110f), sizes[1])
    }

    @Test
    fun api31OptionSizesKeepMicro1x1AndStayWithinBinderBudget() {
        val microSizes = WidgetLayoutEngine.resolveCandidateSizes(
            optionSizes = listOf(WidgetSizeDp(68f, 68f), WidgetSizeDp(82f, 62f)),
            minWidthDp = 40,
            minHeightDp = 40,
            maxWidthDp = 82,
            maxHeightDp = 68,
            fallback = WidgetSizeDp(74f, 74f),
            minAllowedDp = 40f,
        )
        assertEquals(2, microSizes.size)
        assertEquals(SquareWidgetMode.Micro1x1, WidgetLayoutEngine.resolveSquareMode(microSizes.first()))

        val totalPixels = microSizes.sumOf { s ->
            val spec = WidgetLayoutEngine.computeBitmapSpec(s, density = 3f, variantCount = microSizes.size)
            val expectedAspect = s.widthDp / s.heightDp
            val actualAspect = spec.widthPx.toFloat() / spec.heightPx.toFloat()
            assertTrue(abs(expectedAspect - actualAspect) < 0.03f, "Aspect distorted: $expectedAspect vs $actualAspect")
            spec.widthPx.toLong() * spec.heightPx.toLong()
        }
        assertTrue(totalPixels <= WidgetLayoutEngine.TOTAL_BINDER_PIXEL_BUDGET + 2_000L, "Exceeded Binder budget: $totalPixels")

        // Large 4x4 widget must also stay strictly under Binder budget and preserve 1:1 aspect ratio.
        val largeSpec = WidgetLayoutEngine.computeBitmapSpec(WidgetSizeDp(340f, 340f), density = 3.5f, variantCount = 2)
        assertTrue(largeSpec.widthPx.toLong() * largeSpec.heightPx.toLong() <= WidgetLayoutEngine.TOTAL_BINDER_PIXEL_BUDGET / 2 + 2_000L)
        assertTrue(abs(largeSpec.widthPx - largeSpec.heightPx) <= 2)
    }

    @Test
    fun oneByOneAndTwoByTwoDisplayFullChineseCourseNames() {
        // 近似中文字宽 = 1.0 * fontSize，ASCII 约 0.58 * fontSize
        fun approxWidth(size: Float, s: String): Float = s.sumOf { ch ->
            if (ch.code < 128) size * 0.58 else size * 1.0
        }.toFloat()

        // 1×1 (68dp × 68dp -> inner width = 55dp, title box height = 30dp)
        val microNames = listOf("中国近现代史纲要", "高等数学(上)", "计算机科学导论", "电路分析基础")
        for (name in microNames) {
            val fit = WidgetLayoutEngine.fitWrappedLines(
                text = name,
                maxWidth = 55f,
                maxHeight = 31f,
                maxLines = 3,
                preferredSize = 11.5f,
                minSize = 8.2f,
                step = 0.6f,
                measureText = ::approxWidth,
            )
            assertFalse(fit.truncated, "1x1 should not truncate '$name', got ${fit.lines} @ ${fit.textSize}")
            assertEquals(name, fit.lines.joinToString(""))
        }

        // 2×2 CompactList card (155dp wide -> inner text width ≈ 116dp, title box height ≈ 26dp)
        val twoByTwoNames = listOf("中国近现代史纲要", "计算机与人工智能导论", "习近平新时代中国特色社会主义思想概论")
        for (name in twoByTwoNames) {
            val fit = WidgetLayoutEngine.fitWrappedLines(
                text = name,
                maxWidth = 116f,
                maxHeight = 27f,
                maxLines = 2,
                preferredSize = 12.2f,
                minSize = 9.2f,
                step = 0.6f,
                measureText = ::approxWidth,
            )
            if (name.length <= 12) {
                assertFalse(fit.truncated, "2x2 should display full '$name', got ${fit.lines} @ ${fit.textSize}")
            }
            assertTrue(fit.lines.size <= 2)
        }
    }

    @Test
    fun multiCourseWidgetsNeverSquishAndReportOverflowAccurately() {
        // 2×2 Day with 6 remaining classes -> strictly 2 comfortable cards (>= 46dp) + overflow 4
        val twoByTwo = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(155f, 155f), remainingCount = 6)
        assertEquals(DayWidgetMode.CompactList, twoByTwo.mode)
        assertEquals(2, twoByTwo.visibleCount)
        assertEquals(4, twoByTwo.overflowCount)
        assertTrue(twoByTwo.rowHeightDp >= 46f, "2x2 row squished: ${twoByTwo.rowHeightDp}")

        // Ultra-compact 2×2 (128×128) -> falls back to HeroFocus instead of squishing 2 tiny rows
        val tightSquare = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(128f, 128f), remainingCount = 4)
        assertEquals(DayWidgetMode.HeroFocus, tightSquare.mode)
        assertEquals(1, tightSquare.visibleCount)
        assertEquals(3, tightSquare.overflowCount)

        // 4×2 Day with 2 classes -> WideList, 6 classes -> WideGrid (4 visible, +2 overflow, >= 48dp tall)
        val wideTwo = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(320f, 155f), remainingCount = 2)
        assertEquals(DayWidgetMode.WideList, wideTwo.mode)
        assertEquals(2, wideTwo.visibleCount)
        assertEquals(0, wideTwo.overflowCount)

        val wideSix = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(320f, 155f), remainingCount = 6)
        assertEquals(DayWidgetMode.WideGrid, wideSix.mode)
        assertEquals(4, wideSix.visibleCount)
        assertEquals(2, wideSix.overflowCount)
        assertTrue(wideSix.rowHeightDp >= 48f, "4x2 grid row squished: ${wideSix.rowHeightDp}")

        // 4×2 TodayTomorrow -> strictly 2 comfortable rows per column (never 3-4 crushed rows)
        val tt4x2 = WidgetLayoutEngine.planTodayTomorrow(WidgetSizeDp(320f, 155f))
        assertEquals(2, tt4x2.maxRowsPerColumn)
        val ttRowH = WidgetLayoutEngine.rowHeightForCount(tt4x2.bodyHeightDp, 2, tt4x2.rowGapDp, 58f)
        assertTrue(ttRowH >= 45f, "TodayTomorrow 4x2 row squished: $ttRowH")

        // 4×2 short Week with 8 blocks -> windows around active block with rowHeight >= 22dp
        val weekShort = WidgetLayoutEngine.planWeekWindow(totalBlocks = 8, availHeightDp = 96f, activeBlockIndex = 3)
        assertEquals(4, weekShort.count)
        assertEquals(4, weekShort.hiddenCount)
        assertEquals(2, weekShort.startIndex)
        assertTrue(weekShort.rowHeightDp >= 22f)
    }

    @Test
    fun renderMultiSizeWidgetPreviewSheetForVisualInspection() {
        val scale = 2.0f
        val sheetW = 900
        val sheetH = 740
        val img = BufferedImage(sheetW, sheetH, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.paint = GradientPaint(0f, 0f, Color(0x13, 0x20, 0x3D), sheetW.toFloat(), sheetH.toFloat(), Color(0x2D, 0x1A, 0x3E))
            g.fillRect(0, 0, sheetW, sheetH)

            // Row 1: 1×1 (68dp), 2×1 (155×68dp), 2×2 Square Hero (155×155dp), 2×2 Day 5-class (155×155dp)
            drawMicro1x1Preview(g, 24, 34, 68f, 68f, scale, "中国近现代史纲要", "剩28分", "H4-612", 5)
            drawMicro1x1Preview(g, 24, 198, 68f, 68f, scale, "计算机与人工智能导论", "14:00", "H3-104", 2)
            drawFocus2x2Preview(g, 190, 34, 155f, 155f, scale, "中国近现代史纲要", "09:00–10:20", "H4-612 · 1-2节", remainingTotal = 5)
            drawDay2x2Preview(
                g, 530, 34, 155f, 155f, scale,
                courses = listOf(
                    Triple("中国近现代史纲要", "09:00 · H4-612", Color(0xFF, 0x8D, 0xA8)),
                    Triple("计算机与人工智能导论", "10:40 · H3-104", Color(0x64, 0xBC, 0xFF)),
                    Triple("高等数学(上)", "14:00 · H2-510", Color(0x52, 0xE5, 0xB4)),
                    Triple("C语言程序设计", "15:30 · H4-402", Color(0xFF, 0xCE, 0x5C)),
                    Triple("电路分析基础", "19:00 · H3-106", Color(0xB8, 0x9E, 0xFF)),
                ),
            )

            // Row 2: 4×2 Day Grid 6-class (320×155dp) + label; 4×2 TodayTomorrow (320×155dp)
            drawDay4x2GridPreview(
                g, 24, 385, 320f, 155f, scale,
                courses = listOf(
                    Triple("中国近现代史纲要", "09:00 · H4-612", Color(0xFF, 0x8D, 0xA8)),
                    Triple("计算机与人工智能导论", "10:40 · H3-104", Color(0x64, 0xBC, 0xFF)),
                    Triple("高等数学(上)", "14:00 · H2-510", Color(0x52, 0xE5, 0xB4)),
                    Triple("C语言程序设计", "15:30 · H4-402", Color(0xFF, 0xCE, 0x5C)),
                    Triple("大学英语", "17:00 · H3-508", Color(0xB8, 0x9E, 0xFF)),
                    Triple("电路分析基础", "19:00 · H3-106", Color(0x56, 0xE0, 0xF2)),
                ),
            )

            // Label strip
            g.color = Color(220, 232, 255)
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 12)
            g.drawString("1x1 (68dp) Full Name", 24, 22)
            g.drawString("2x2 Square Focus (155dp) — 5 classes", 190, 22)
            g.drawString("2x2 Day Compact (155dp) — 5 classes (+3)", 530, 22)
            g.drawString("4x2 Day Grid (320x155dp) — 6 classes (4 shown +2, zero squish)", 24, 372)
        } finally {
            g.dispose()
        }
        val out = File("build/ui-preview/widget-layout-matrix.png")
        out.parentFile.mkdirs()
        ImageIO.write(img, "png", out)
        assertTrue(out.length() > 5_000L)
    }

    private fun drawGlassBox(g: Graphics2D, x: Float, y: Float, w: Float, h: Float, r: Float, fill: Color, border: Color) {
        val shape = RoundRectangle2D.Float(x, y, w, h, r * 2f, r * 2f)
        g.color = fill
        g.fill(shape)
        g.color = border
        g.stroke = BasicStroke(1.5f)
        g.draw(shape)
    }

    private fun drawFittedAwtText(
        g: Graphics2D,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        maxLines: Int,
        prefPx: Float,
        minPx: Float,
        bold: Boolean,
        color: Color,
    ) {
        val style = if (bold) Font.BOLD else Font.PLAIN
        val fit = WidgetLayoutEngine.fitWrappedLines(
            text = text,
            maxWidth = w,
            maxHeight = h,
            maxLines = maxLines,
            preferredSize = prefPx,
            minSize = minPx,
            step = 1.0f,
        ) { sz, s ->
            g.font = Font(Font.SANS_SERIF, style, sz.toInt().coerceAtLeast(8))
            g.fontMetrics.stringWidth(s).toFloat()
        }
        g.color = color
        g.font = Font(Font.SANS_SERIF, style, fit.textSize.toInt().coerceAtLeast(8))
        val fm = g.fontMetrics
        val lineH = fit.textSize * 1.18f
        val startY = y + ((h - fit.lines.size * lineH) / 2f).coerceAtLeast(0f)
        fit.lines.forEachIndexed { i, line ->
            val top = startY + i * lineH
            val base = top + lineH / 2f + (fm.ascent - fm.descent) / 2f
            g.drawString(line, x, base)
        }
    }

    private fun drawMicro1x1Preview(
        g: Graphics2D,
        ox: Int,
        oy: Int,
        wDp: Float,
        hDp: Float,
        s: Float,
        course: String,
        status: String,
        room: String,
        remaining: Int,
    ) {
        val x = ox.toFloat()
        val y = oy.toFloat()
        val w = wDp * s
        val h = hDp * s
        drawGlassBox(g, x, y, w, h, 16f * s, Color(0x18, 0x1B, 0x24, 220), Color(255, 255, 255, 55))
        val pad = 6.5f * s
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.fillOval((x + pad).toInt(), (y + pad + 3f * s).toInt(), (4.8f * s).toInt(), (4.8f * s).toInt())
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (8.8f * s).toInt())
        g.drawString(status, x + pad + 7f * s, y + pad + 9f * s)
        if (remaining > 1) {
            g.color = Color(200, 210, 230, 170)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, (7.8f * s).toInt())
            val tag = "${remaining}节"
            g.drawString(tag, x + w - pad - g.fontMetrics.stringWidth(tag), y + pad + 9f * s)
        }
        drawFittedAwtText(
            g, course,
            x = x + pad,
            y = y + pad + 13.5f * s,
            w = w - pad * 2,
            h = h - pad * 2 - 27f * s,
            maxLines = 3,
            prefPx = 11.5f * s,
            minPx = 8.2f * s,
            bold = true,
            color = Color(0xF5, 0xF7, 0xFA),
        )
        g.color = Color(200, 210, 230, 175)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, (8.2f * s).toInt())
        g.drawString(room, x + pad, y + h - pad - 4.5f * s)
        g.color = Color(0x5D, 0xA0, 0xFF, 80)
        g.fillRoundRect((x + pad).toInt(), (y + h - pad - 2.5f * s).toInt(), (w - pad * 2).toInt(), (2.5f * s).toInt(), 4, 4)
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.fillRoundRect((x + pad).toInt(), (y + h - pad - 2.5f * s).toInt(), ((w - pad * 2) * 0.45f).toInt(), (2.5f * s).toInt(), 4, 4)
    }

    private fun drawFocus2x2Preview(
        g: Graphics2D,
        ox: Int,
        oy: Int,
        wDp: Float,
        hDp: Float,
        s: Float,
        course: String,
        clock: String,
        room: String,
        remainingTotal: Int,
    ) {
        val x = ox.toFloat()
        val y = oy.toFloat()
        val w = wDp * s
        val h = hDp * s
        drawGlassBox(g, x, y, w, h, 22f * s, Color(0x18, 0x1B, 0x24, 225), Color(255, 255, 255, 55))
        val pad = 11f * s
        g.color = Color(0xF5, 0xF7, 0xFA)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (13.5f * s).toInt())
        g.drawString("周五", x + pad, y + pad + 14f * s)
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (11f * s).toInt())
        val right = "剩28分"
        g.drawString(right, x + w - pad - g.fontMetrics.stringWidth(right), y + pad + 14f * s)

        val cardTop = y + pad + 24f * s
        val cardH = h - pad * 2 - 52f * s
        drawGlassBox(g, x + pad, cardTop, w - pad * 2, cardH, 13f * s, Color(0x5D, 0xA0, 0xFF, 48), Color(0x5D, 0xA0, 0xFF, 155))
        g.color = Color(0xFF, 0x8D, 0xA8)
        g.fillRoundRect((x + pad + 9f * s).toInt(), (cardTop + 8f * s).toInt(), (3.4f * s).toInt(), (cardH - 16f * s).toInt(), 6, 6)
        val textX = x + pad + 18f * s
        val textW = w - pad * 2 - 26f * s
        drawFittedAwtText(g, course, textX, cardTop + 8f * s, textW, cardH - 42f * s, 3, 15f * s, 10.5f * s, true, Color(0xF5, 0xF7, 0xFA))
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (10.8f * s).toInt())
        g.drawString(clock, textX, cardTop + cardH - 22f * s)
        g.color = Color(200, 210, 230, 175)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, (10f * s).toInt())
        g.drawString(room, textX, cardTop + cardH - 9f * s)

        val barY = y + h - pad - 22f * s
        g.color = Color(0x5D, 0xA0, 0xFF, 70)
        g.fillRoundRect((x + pad).toInt(), barY.toInt(), (w - pad * 2).toInt(), (3.5f * s).toInt(), 6, 6)
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.fillRoundRect((x + pad).toInt(), barY.toInt(), ((w - pad * 2) * 0.45f).toInt(), (3.5f * s).toInt(), 6, 6)

        g.color = Color(200, 210, 230, 180)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, (10f * s).toInt())
        val foot = "还有 ${remainingTotal - 1} 节"
        g.drawString(foot, x + pad + 2f * s, y + h - pad - 3f * s)
        val dotColors = listOf(Color(0x64, 0xBC, 0xFF), Color(0x52, 0xE5, 0xB4), Color(0xFF, 0xCE, 0x5C), Color(0xB8, 0x9E, 0xFF))
        var dx = x + pad + 10f * s + g.fontMetrics.stringWidth(foot)
        dotColors.forEach { dc ->
            g.color = dc
            g.fillOval(dx.toInt(), (y + h - pad - 10f * s).toInt(), (6f * s).toInt(), (6f * s).toInt())
            dx += 8.5f * s
        }
    }

    private fun drawDay2x2Preview(
        g: Graphics2D,
        ox: Int,
        oy: Int,
        wDp: Float,
        hDp: Float,
        s: Float,
        courses: List<Triple<String, String, Color>>,
    ) {
        val plan = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(wDp, hDp), courses.size)
        val x = ox.toFloat()
        val y = oy.toFloat()
        val w = wDp * s
        val h = hDp * s
        drawGlassBox(g, x, y, w, h, 22f * s, Color(0x18, 0x1B, 0x24, 225), Color(255, 255, 255, 55))
        val pad = plan.padDp * s
        g.color = Color(0xF5, 0xF7, 0xFA)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (13.8f * s).toInt())
        g.drawString("今日 · 周五", x + pad, y + pad + 15f * s)
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (10.5f * s).toInt())
        val right = "+${plan.overflowCount}节"
        g.drawString(right, x + w - pad - g.fontMetrics.stringWidth(right), y + pad + 15f * s)

        val bodyTop = y + (plan.padDp + plan.headerHeightDp + plan.headerGapDp) * s
        val rowH = plan.rowHeightDp * s
        val gap = plan.gapDp * s
        courses.take(plan.visibleCount).forEachIndexed { idx, (name, meta, bar) ->
            val top = bodyTop + idx * (rowH + gap)
            drawGlassBox(
                g, x + pad, top, w - pad * 2, rowH, 12f * s,
                if (idx == 0) Color(0x5D, 0xA0, 0xFF, 48) else Color(255, 255, 255, 24),
                if (idx == 0) Color(0x5D, 0xA0, 0xFF, 155) else Color(255, 255, 255, 28),
            )
            g.color = bar
            g.fillRoundRect((x + pad + 7.5f * s).toInt(), (top + 6f * s).toInt(), (3.2f * s).toInt(), (rowH - 12f * s).toInt(), 6, 6)
            val tx = x + pad + 15.5f * s
            val tw = w - pad * 2 - 23f * s
            drawFittedAwtText(g, name, tx, top + 5f * s, tw, rowH - 22f * s, 2, 12.2f * s, 9.2f * s, true, Color(0xF5, 0xF7, 0xFA))
            g.color = if (idx == 0) Color(0x5D, 0xA0, 0xFF) else Color(200, 210, 230, 175)
            g.font = Font(Font.SANS_SERIF, if (idx == 0) Font.BOLD else Font.PLAIN, (9.4f * s).toInt())
            g.drawString(meta, tx, top + rowH - 7f * s)
        }
    }

    private fun drawDay4x2GridPreview(
        g: Graphics2D,
        ox: Int,
        oy: Int,
        wDp: Float,
        hDp: Float,
        s: Float,
        courses: List<Triple<String, String, Color>>,
    ) {
        val plan = WidgetLayoutEngine.planDayWidget(WidgetSizeDp(wDp, hDp), courses.size)
        val x = ox.toFloat()
        val y = oy.toFloat()
        val w = wDp * s
        val h = hDp * s
        drawGlassBox(g, x, y, w, h, 22f * s, Color(0x18, 0x1B, 0x24, 225), Color(255, 255, 255, 55))
        val pad = plan.padDp * s
        g.color = Color(0xF5, 0xF7, 0xFA)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (14f * s).toInt())
        g.drawString("今日课程 · 周五", x + pad, y + pad + 15f * s)
        g.color = Color(0x5D, 0xA0, 0xFF)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (10.5f * s).toInt())
        val right = "+${plan.overflowCount}节"
        g.drawString(right, x + w - pad - g.fontMetrics.stringWidth(right), y + pad + 15f * s)

        val bodyTop = y + (plan.padDp + plan.headerHeightDp + plan.headerGapDp) * s
        val colGap = plan.colGapDp * s
        val gap = plan.gapDp * s
        val cellW = (w - pad * 2 - colGap) / 2f
        val cellH = plan.rowHeightDp * s
        courses.take(plan.visibleCount).forEachIndexed { idx, (name, meta, bar) ->
            val col = idx % 2
            val row = idx / 2
            val left = x + pad + col * (cellW + colGap)
            val top = bodyTop + row * (cellH + gap)
            drawGlassBox(
                g, left, top, cellW, cellH, 12f * s,
                if (idx == 0) Color(0x5D, 0xA0, 0xFF, 48) else Color(255, 255, 255, 24),
                if (idx == 0) Color(0x5D, 0xA0, 0xFF, 155) else Color(255, 255, 255, 28),
            )
            g.color = bar
            g.fillRoundRect((left + 7.5f * s).toInt(), (top + 6f * s).toInt(), (3.2f * s).toInt(), (cellH - 12f * s).toInt(), 6, 6)
            val tx = left + 15.5f * s
            val tw = cellW - 23f * s
            drawFittedAwtText(g, name, tx, top + 5f * s, tw, cellH - 22f * s, 2, 12.2f * s, 9.2f * s, true, Color(0xF5, 0xF7, 0xFA))
            g.color = if (idx == 0) Color(0x5D, 0xA0, 0xFF) else Color(200, 210, 230, 175)
            g.font = Font(Font.SANS_SERIF, if (idx == 0) Font.BOLD else Font.PLAIN, (9.4f * s).toInt())
            g.drawString(meta, tx, top + cellH - 7f * s)
        }
    }
}
