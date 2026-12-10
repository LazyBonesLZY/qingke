package cn.lazzyy.qingke.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.MainActivity
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.ResolvedSchool
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.adjustDayLabel
import cn.lazzyy.qingke.data.clockKnown
import cn.lazzyy.qingke.data.clockRangeOf
import cn.lazzyy.qingke.data.compactRoomName
import cn.lazzyy.qingke.data.forDate
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.data.isSingleAdjusted
import cn.lazzyy.qingke.data.lookup
import cn.lazzyy.qingke.data.mondayOfTeachingWeek
import cn.lazzyy.qingke.data.nextHolidayCountdown
import cn.lazzyy.qingke.data.nextLiveLesson
import cn.lazzyy.qingke.data.nextWidgetBoundaryMillis
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.occupiesBlock
import cn.lazzyy.qingke.data.periodAxisLabel
import cn.lazzyy.qingke.data.periodEndOf
import cn.lazzyy.qingke.data.periodStartOf
import cn.lazzyy.qingke.data.readSnapshotStore
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.resolvedCurrentWeek
import cn.lazzyy.qingke.data.shortCourseName
import cn.lazzyy.qingke.data.visibleTimetableDays
import cn.lazzyy.qingke.data.weekDateLabel
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.shared.R
import cn.lazzyy.qingke.ui.components.assignTimetableCourseSwatches
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class WidgetRange { Day, TodayTomorrow, Week, Month, Square }

enum class WidgetStyle { Solid, Blur, Glass }

private data class WidgetPalette(
    val accent: Int,
    val accentWash: Int,
    val solidBg: Int,
    val solidSubCard: Int,
    val solidSubCardDim: Int,
    val blurBg: Int,
    val glassBg: Int,
)

/**
 * 青课桌面小组件渲染引擎（参考 SleepDown 现代圆角分层卡片与柔光玻璃高光设计）：
 * - 今日课表：单行紧凑顶栏 + 悬浮圆角次级卡片（左侧起止时间列 + 居中圆角细色条 + 课程名/节次教室 + 实时状态胶囊），课程多时自动双列排布；
 * - 一格课表：2×2 双卡迷你列表或单课倒计时进度卡片，随时一眼掌握当前/下节进度；
 * - 本周课表：邻接感知 10 色清亮色环 + 轻透磨砂色块 + 当前节次蓝色胶囊高亮 + 非重叠冲突标识；
 * - 本月课表：极简月历网格 + 圆形今日标记 + 鲜明色环课次圆点。
 */
object QingkeWidgets {
    private const val PREFS = "qingke_widgets"
    private const val MAX_WIDGET_PIXELS = 1_600_000L
    private const val EMPTY_SP = 13f

    // 与应用内 CoursePalette 一致的 10 色感知色环（高辨识度清亮粉彩，彻底告别泥浊棕暗色）
    private val LightAccents = intArrayOf(
        0xFF2884F5.toInt(), // 0: 晴空蓝
        0xFF14A8BE.toInt(), // 1: 冰川青
        0xFF1CB380.toInt(), // 2: 翡翠薄荷
        0xFF46B350.toInt(), // 3: 青柠春绿
        0xFFE89E14.toInt(), // 4: 柑橘暖阳
        0xFFED6140.toInt(), // 5: 蜜桃珊瑚
        0xFFEB4B72.toInt(), // 6: 蔷薇莓红
        0xFFDB56B0.toInt(), // 7: 樱花粉雾
        0xFF815CF5.toInt(), // 8: 薰衣晶紫
        0xFF4567F0.toInt(), // 9: 星河钴蓝
    )
    private val DarkAccents = intArrayOf(
        0xFF64BCFF.toInt(), // 0
        0xFF56E0F2.toInt(), // 1
        0xFF52E5B4.toInt(), // 2
        0xFF84E68C.toInt(), // 3
        0xFFFFCE5C.toInt(), // 4
        0xFFFF8F75.toInt(), // 5
        0xFFFF8DA8.toInt(), // 6
        0xFFFF9CE0.toInt(), // 7
        0xFFB89EFF.toInt(), // 8
        0xFF829DFF.toInt(), // 9
    )
    private val LegacyHexToIndex = mapOf(
        "DCE9FF" to 0,
        "D4F1F6" to 1,
        "D8F3E4" to 2,
        "D8F0D4" to 3,
        "FFF1C7" to 4,
        "FFE6CC" to 5,
        "FFD9D6" to 6,
        "FFDCEA" to 7,
        "EADBFF" to 8,
        "DDE1FF" to 9,
    )

    fun styleOf(context: Context, id: Int): WidgetStyle {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("style_$id", "blur")
        return when (raw) {
            "solid" -> WidgetStyle.Solid
            "glass" -> WidgetStyle.Glass
            else -> WidgetStyle.Blur
        }
    }

    fun saveStyle(context: Context, id: Int, style: WidgetStyle) {
        val key = when (style) {
            WidgetStyle.Solid -> "solid"
            WidgetStyle.Blur -> "blur"
            WidgetStyle.Glass -> "glass"
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("style_$id", key).apply()
    }

    fun clear(context: Context, ids: IntArray) {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        ids.forEach { edit.remove("style_$it") }
        edit.apply()
    }

    fun rangeOf(context: Context, id: Int): WidgetRange {
        val manager = AppWidgetManager.getInstance(context)
        listOf(
            DayWidgetReceiver::class.java to WidgetRange.Day,
            TodayTomorrowWidgetReceiver::class.java to WidgetRange.TodayTomorrow,
            WeekWidgetReceiver::class.java to WidgetRange.Week,
            MonthWidgetReceiver::class.java to WidgetRange.Month,
            SquareWidgetReceiver::class.java to WidgetRange.Square,
        ).forEach { (cls, range) ->
            if (id in manager.getAppWidgetIds(ComponentName(context, cls))) return range
        }
        return WidgetRange.Day
    }

    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val targets = listOf(
            DayWidgetReceiver::class.java to WidgetRange.Day,
            TodayTomorrowWidgetReceiver::class.java to WidgetRange.TodayTomorrow,
            WeekWidgetReceiver::class.java to WidgetRange.Week,
            MonthWidgetReceiver::class.java to WidgetRange.Month,
            SquareWidgetReceiver::class.java to WidgetRange.Square,
        ).flatMap { (cls, range) ->
            manager.getAppWidgetIds(ComponentName(context, cls)).map { id -> id to range }
        }
        if (targets.isEmpty()) return
        val snap = snapshot(context)
        targets.forEach { (id, range) -> update(context, manager, id, range, snap) }
        scheduleNextTick(context, snap)
    }

    fun scheduleNextTick(context: Context, snap: AppSnapshot = snapshot(context)) {
        ignoreRequestFailure {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return@ignoreRequestFailure
            val at = nextWidgetBoundaryMillis(snap, System.currentTimeMillis()) ?: return@ignoreRequestFailure
            val intent = Intent(context, WidgetTickReceiver::class.java).setAction(ACTION_TICK)
            val pending = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarms.set(AlarmManager.RTC, at, pending)
        }
    }

    fun update(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        range: WidgetRange,
        snap: AppSnapshot = snapshot(context),
    ) {
        val options = manager.getAppWidgetOptions(id)
        val (width, height) = widgetBitmapSize(context, options)
        val bitmap = render(context, range, styleOf(context, id), width, height, snap)
        val views = RemoteViews(context.packageName, R.layout.qingke_widget)
        views.setInt(R.id.qingke_widget_root, "setBackgroundColor", Color.TRANSPARENT)
        views.setInt(R.id.qingke_widget_image, "setBackgroundColor", Color.TRANSPARENT)
        views.setViewPadding(R.id.qingke_widget_root, 0, 0, 0, 0)
        views.setViewPadding(R.id.qingke_widget_image, 0, 0, 0, 0)
        views.setImageViewBitmap(R.id.qingke_widget_image, bitmap)
        val launch = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.qingke_widget_root, launch)
        views.setOnClickPendingIntent(R.id.qingke_widget_image, launch)
        manager.updateAppWidget(id, views)
    }

    /** 供配置页实时预览小组件外观。 */
    internal fun renderPreview(
        context: Context,
        range: WidgetRange,
        style: WidgetStyle,
        widthPx: Int,
        heightPx: Int,
        snap: AppSnapshot = snapshot(context),
    ): Bitmap = render(context, range, style, widthPx.coerceIn(160, 1200), heightPx.coerceIn(160, 1200), snap)

    private fun widgetBitmapSize(context: Context, options: android.os.Bundle): Pair<Int, Int> {
        val density = context.resources.displayMetrics.density
        val fromSizes = widgetOptionSizes(options)?.filter { it.width > 0f && it.height > 0f }
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val widthDp = fromSizes?.maxOfOrNull { it.width }
            ?: listOf(maxW, minW).firstOrNull { it > 0 }?.toFloat()
            ?: 220f
        val heightDp = fromSizes?.maxOfOrNull { it.height }
            ?: listOf(maxH, minH).firstOrNull { it > 0 }?.toFloat()
            ?: 180f
        val width = (widthDp * density).roundToSize()
        val height = (heightDp * density).roundToSize()
        val pixels = width.toLong() * height
        if (pixels <= MAX_WIDGET_PIXELS) return width to height
        val shrink = sqrt(MAX_WIDGET_PIXELS.toDouble() / pixels)
        return (width * shrink).toInt().coerceAtLeast(160) to
            (height * shrink).toInt().coerceAtLeast(160)
    }

    @Suppress("DEPRECATION")
    private fun widgetOptionSizes(options: android.os.Bundle): List<SizeF>? {
        if (Build.VERSION.SDK_INT < 31) return null
        return if (Build.VERSION.SDK_INT >= 33) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
    }

    private fun Float.roundToSize(): Int = toInt().coerceIn(160, 1600)

    internal fun snapshot(context: Context): AppSnapshot = readSnapshotStore() ?: AppSnapshot()

    private fun render(
        context: Context,
        range: WidgetRange,
        style: WidgetStyle,
        width: Int,
        height: Int,
        snap: AppSnapshot,
    ): Bitmap {
        val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val palette = resolvePalette(context, dark, snap.settings.useMonet)
        val today = nowDateTime().date
        val week = resolvedCurrentWeek(snap.settings, today)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setHasAlpha(true)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val square = range == WidgetRange.Square
        val dualDay = range == WidgetRange.TodayTomorrow
        val short = !square && !dualDay && height < dp(context, 180f)
        val radius = dp(context, if (square) 22f else 24f)
        drawChrome(canvas, context, width, height, radius, style, dark, palette)

        val pad = dp(context, if (square || dualDay) 13f else if (short) 12f else 15f)
        val swatchMap = assignTimetableCourseSwatches(
            slots = snap.allSlots(),
            blocks = snap.resolved().periodBlocks,
            courseColors = snap.settings.courseColors,
        )

        if (square) {
            val content = RectF(pad, pad, width - pad, height - pad)
            if (!snap.hasTimetable) {
                drawEmptyState(canvas, context, content, "还没有课表", "打开青课登录后同步", dark)
            } else {
                drawSquare(canvas, content, snap, today, dark, style, palette, swatchMap, context)
            }
            return bitmap
        }

        if (dualDay) {
            val content = RectF(pad, pad, width - pad, height - pad)
            if (!snap.hasTimetable) {
                drawEmptyState(canvas, context, content, "还没有课表", "打开青课登录并同步课表", dark)
            } else {
                drawTodayTomorrow(canvas, content, snap, today, dark, style, palette, swatchMap, context)
            }
            return bitmap
        }

        // 单行高辨识度顶栏（参考 SleepDown：左侧粗体标题，右侧对齐周次/日期元信息，腾出更多课程空间）
        val weekdayLabel = "周${WeekdayNames[weekdayIndex(today) - 1]}"
        val leftTitle = when (range) {
            WidgetRange.Day -> "今日课程 · $weekdayLabel"
            WidgetRange.TodayTomorrow -> "今明课表"
            WidgetRange.Week -> if (week >= 1) "本周课表" else "第1周课表"
            WidgetRange.Month -> "${today.year}年${today.monthNumber}月"
            WidgetRange.Square -> ""
        }
        val rightMeta = when {
            !snap.hasTimetable -> "未同步"
            range == WidgetRange.Day -> if (week >= 1) "第${week}周" else "${today.monthNumber}/${today.dayOfMonth}"
            range == WidgetRange.Week -> {
                val displayWeek = week.coerceAtLeast(1)
                val monday = mondayOfTeachingWeek(displayWeek, snap.settings, today)
                val showWeekend = snap.settings.showWeekend || (
                    snap.settings.smartWeekend && (6..7).any { wd ->
                        snap.allSlots().forDate(
                            monday.plus(DatePeriod(days = wd - 1)),
                            snap.settings,
                            today,
                            snap.scheduleAdjust,
                            snap.holidays,
                        ).isNotEmpty()
                    }
                )
                val visibleDays = visibleTimetableDays(showWeekend)
                val endDay = monday.plus(DatePeriod(days = visibleDays.last - 1))
                "第${displayWeek}周 · ${monday.monthNumber}/${monday.dayOfMonth}–${endDay.monthNumber}/${endDay.dayOfMonth}"
            }
            range == WidgetRange.Month -> {
                val first = LocalDate(today.year, today.monthNumber, 1)
                val days = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
                val busyDays = (0 until days).count { offset ->
                    snap.allSlots().forDate(
                        first.plus(DatePeriod(days = offset)),
                        snap.settings,
                        today,
                        snap.scheduleAdjust,
                        snap.holidays,
                    ).isNotEmpty()
                }
                if (busyDays > 0) "$busyDays 天有课" else "本月无课"
            }
            else -> ""
        }

        val headerH = dp(context, if (short) 24f else 28f)
        val headerBottom = pad + headerH
        val titlePaint = paint(context, ink(dark), if (short) 14.5f else 16f, true, shadow = style == WidgetStyle.Glass)
        val metaPaint = paint(context, muted(dark), if (short) 11f else 12f, true, shadow = style == WidgetStyle.Glass)
        val metaW = metaPaint.measureText(rightMeta)
        val titleMaxW = (width - pad * 2 - metaW - dp(context, 10f)).coerceAtLeast(dp(context, 60f))
        val baselineY = pad + headerH * 0.56f - (titlePaint.fontMetrics.ascent + titlePaint.fontMetrics.descent) / 2f
        canvas.drawText(fitText(titlePaint, leftTitle, titleMaxW), pad, baselineY, titlePaint)
        canvas.drawText(rightMeta, width - pad - metaW, baselineY, metaPaint)

        val content = RectF(pad, headerBottom + dp(context, 6f), width - pad, height - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, context, content, "还没有课表", "打开青课登录并同步课表", dark)
            return bitmap
        }
        when (range) {
            WidgetRange.Day -> drawDay(canvas, content, snap, today, dark, style, palette, swatchMap, context)
            WidgetRange.TodayTomorrow -> drawTodayTomorrow(canvas, content, snap, today, dark, style, palette, swatchMap, context)
            WidgetRange.Week -> drawWeek(canvas, content, snap, today, week, dark, style, palette, swatchMap, context)
            WidgetRange.Month -> drawMonth(canvas, content, snap, today, dark, palette, swatchMap, context)
            WidgetRange.Square -> Unit
        }
        return bitmap
    }

    private fun resolvePalette(context: Context, dark: Boolean, useMonet: Boolean): WidgetPalette {
        if (useMonet && Build.VERSION.SDK_INT >= 31) {
            val monet = runCatching {
                val accent = ContextCompat.getColor(
                    context,
                    if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
                )
                val solidBg = ContextCompat.getColor(
                    context,
                    if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_10,
                )
                val solidSub = ContextCompat.getColor(
                    context,
                    if (dark) android.R.color.system_neutral1_800 else android.R.color.system_neutral1_50,
                )
                val solidDim = ContextCompat.getColor(
                    context,
                    if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_100,
                )
                WidgetPalette(
                    accent = accent,
                    accentWash = fade(accent, if (dark) 0x33 else 0x1E),
                    solidBg = solidBg,
                    solidSubCard = solidSub,
                    solidSubCardDim = solidDim,
                    blurBg = fade(solidBg, if (dark) 0xD6 else 0xE6),
                    glassBg = fade(solidBg, if (dark) 0x80 else 0x7A),
                )
            }.getOrNull()
            if (monet != null) return monet
        }
        val accent = if (dark) 0xFF5DA0FF.toInt() else 0xFF3482FF.toInt()
        return WidgetPalette(
            accent = accent,
            accentWash = if (dark) 0x335DA0FF else 0x1E3482FF,
            solidBg = if (dark) 0xFF18191D.toInt() else 0xFFFFFFFF.toInt(),
            solidSubCard = if (dark) 0xFF24262E.toInt() else 0xFFF2F4F8.toInt(),
            solidSubCardDim = if (dark) 0xFF1F2127.toInt() else 0xFFF5F7FA.toInt(),
            blurBg = if (dark) 0xD2171920.toInt() else 0xE2F8FAFD.toInt(),
            glassBg = if (dark) 0x7A12151E.toInt() else 0x76FFFFFF,
        )
    }

    private fun drawChrome(
        canvas: Canvas,
        context: Context,
        width: Int,
        height: Int,
        radius: Float,
        look: WidgetStyle,
        dark: Boolean,
        palette: WidgetPalette,
    ) {
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val inset = dp(context, 0.75f)
        val strokeRect = RectF(inset, inset, width - inset, height - inset)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        when (look) {
            WidgetStyle.Solid -> {
                bg.color = palette.solidBg
                canvas.drawRoundRect(rect, radius, radius, bg)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = dp(context, 0.8f)
                    color = if (dark) 0x1AFFFFFF else 0x14000000
                }
                canvas.drawRoundRect(strokeRect, radius - inset, radius - inset, border)
            }
            WidgetStyle.Blur -> {
                bg.color = palette.blurBg
                canvas.drawRoundRect(rect, radius, radius, bg)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = dp(context, 0.9f)
                    color = if (dark) 0x28FFFFFF else 0xB8FFFFFF.toInt()
                }
                canvas.drawRoundRect(strokeRect, radius - inset, radius - inset, border)
            }
            WidgetStyle.Glass -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.glassBg
                }
                canvas.drawRoundRect(rect, radius, radius, fill)
                drawGlassEdgeHighlight(canvas, context, strokeRect, radius - inset, dark)
            }
        }
    }

    /** 参考 SleepDown 玻璃边光几何：全周渐变细描边 + 顶部/底部居中柔光高光带。 */
    private fun drawGlassEdgeHighlight(
        canvas: Canvas,
        context: Context,
        region: RectF,
        radius: Float,
        dark: Boolean,
    ) {
        val strokeWidth = dp(context, 1.0f)
        val baseAlpha = if (dark) 64 else 110
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            shader = LinearGradient(
                region.centerX(), region.top, region.centerX(), region.bottom,
                intArrayOf(
                    Color.argb(baseAlpha, 255, 255, 255),
                    Color.argb(baseAlpha / 3, 255, 255, 255),
                    Color.argb(baseAlpha / 2, 255, 255, 255),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(region, radius, radius, outlinePaint)

        fun drawEdgeBand(top: Boolean, peakAlpha: Int) {
            val bandH = region.height() * 0.36f
            val saved = canvas.save()
            if (top) {
                canvas.clipRect(region.left, region.top - strokeWidth, region.right, region.top + bandH)
            } else {
                canvas.clipRect(region.left, region.bottom - bandH, region.right, region.bottom + strokeWidth)
            }
            val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth * 1.35f
                shader = LinearGradient(
                    region.left, region.centerY(), region.right, region.centerY(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(peakAlpha, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(region, radius, radius, edgePaint)
            canvas.restoreToCount(saved)
        }

        drawEdgeBand(top = true, peakAlpha = if (dark) 148 else 210)
        drawEdgeBand(top = false, peakAlpha = if (dark) 86 else 130)
    }

    /** 统一的小组件内部悬浮圆角子卡片底面（参考 SleepDown 现代圆角嵌套卡片）。 */
    private fun drawSubCard(
        canvas: Canvas,
        context: Context,
        rect: RectF,
        corner: Float,
        style: WidgetStyle,
        dark: Boolean,
        palette: WidgetPalette,
        highlighted: Boolean = false,
        dimmed: Boolean = false,
        tintColor: Int? = null,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = when {
            highlighted -> fade(palette.accent, if (dark) 0x2E else 0x1E)
            tintColor != null -> fade(tintColor, when {
                dimmed -> if (dark) 0x14 else 0x10
                style == WidgetStyle.Glass -> if (dark) 0x26 else 0x20
                else -> if (dark) 0x1F else 0x16
            })
            style == WidgetStyle.Glass -> when {
                dimmed -> if (dark) 0x14FFFFFF else 0x36FFFFFF
                else -> if (dark) 0x22FFFFFF else 0x62FFFFFF
            }
            style == WidgetStyle.Blur -> when {
                dimmed -> if (dark) 0x10FFFFFF else 0x48FFFFFF
                else -> if (dark) 0x1AFFFFFF else 0xA8FFFFFF.toInt()
            }
            else -> when {
                dimmed -> palette.solidSubCardDim
                else -> palette.solidSubCard
            }
        }
        canvas.drawRoundRect(rect, corner, corner, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = dp(context, if (highlighted) 1.0f else 0.65f)
            color = when {
                highlighted -> fade(palette.accent, if (dark) 0x99 else 0x66)
                tintColor != null -> fade(tintColor, if (dark) 0x38 else 0x2A)
                style == WidgetStyle.Glass -> if (dark) 0x2EFFFFFF else 0x80FFFFFF.toInt()
                else -> if (dark) 0x12FFFFFF else 0x0F000000
            }
        }
        canvas.drawRoundRect(rect, corner, corner, stroke)
    }

    private fun drawFloatingColorBar(
        canvas: Canvas,
        context: Context,
        x: Float,
        top: Float,
        bottom: Float,
        color: Int,
        widthDp: Float = 3.5f,
    ) {
        val barW = dp(context, widthDp)
        val rect = RectF(x, top, x + barW, bottom)
        if (rect.height() <= 2f) return
        canvas.drawRoundRect(rect, barW / 2f, barW / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawEmptyState(
        canvas: Canvas,
        context: Context,
        box: RectF,
        title: String,
        subtitle: String,
        dark: Boolean,
    ) {
        val mainPaint = paint(context, ink(dark), EMPTY_SP, true)
        val subPaint = paint(context, muted(dark), 11f, false)
        if (subtitle.isBlank()) {
            drawCentered(canvas, title, box.centerX(), box.centerY(), mainPaint)
        } else {
            drawCentered(canvas, fitText(mainPaint, title, box.width()), box.centerX(), box.centerY() - dp(context, 9f), mainPaint)
            drawCentered(canvas, fitText(subPaint, subtitle, box.width()), box.centerX(), box.centerY() + dp(context, 10f), subPaint)
        }
    }

    /** 2×2 一格课表：空间充裕且剩余 ≥2 节时呈双卡紧凑清单（对齐 SleepDown 方形小组件），单节/紧急时切聚焦倒计时卡片。 */
    private fun drawSquare(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        style: WidgetStyle,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val rawSlots = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val slots = sortDaySlotsForWidget(rawSlots, school)
        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute
        val live = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks, snap.holidays)
        } else {
            null
        }
        val allDone = hasClock && slots.isNotEmpty() && live == null && slots.all { school.clockKnown(it.period) }

        if (slots.isEmpty() || allDone) {
            val tomorrowHint = tomorrowFirstPreview(snap, today)
            val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()
            val title = if (slots.isEmpty()) "今天没有课" else "今日课程已结束"
            val sub = tomorrowHint.ifBlank { holidayHint.ifBlank { "好好休息吧～" } }
            drawEmptyState(canvas, context, box, title, sub, dark)
            return
        }

        val doneSet = finishedClockedSlots(slots, school, nowMinutes)
        val remaining = slots.filterNot { it in doneSet }.ifEmpty { slots }
        val canShowTwoCards = remaining.size >= 2 && box.height() >= dp(context, 118f)

        if (canShowTwoCards) {
            val headH = dp(context, 22f)
            val headerPaint = paint(context, ink(dark), 14.5f, true, shadow = style == WidgetStyle.Glass)
            val tagText = when {
                live?.inClass == true -> "上课中"
                live != null && live.minutesToStart <= 60 -> "${live.minutesToStart.coerceAtLeast(1)}分后"
                else -> "剩${remaining.size}节"
            }
            val tagPaint = paint(context, palette.accent, 11f, true)
            val tagW = tagPaint.measureText(tagText)
            val headerY = box.top + headH * 0.56f - (headerPaint.fontMetrics.ascent + headerPaint.fontMetrics.descent) / 2f
            canvas.drawText(fitText(headerPaint, "今日课程", box.width() - tagW - dp(context, 6f)), box.left, headerY, headerPaint)
            canvas.drawText(tagText, box.right - tagW, headerY, tagPaint)

            val listTop = box.top + headH + dp(context, 6f)
            val gap = dp(context, 6f)
            val cardH = ((box.bottom - listTop - gap) / 2f).coerceAtLeast(dp(context, 38f))
            val corner = dp(context, 13f)
            remaining.take(2).forEachIndexed { idx, slot ->
                val top = listTop + idx * (cardH + gap)
                val cardRect = RectF(box.left, top, box.right, (top + cardH).coerceAtMost(box.bottom))
                val isNow = idx == 0 && live?.inClass == true && sameLesson(live.slot, slot)
                val barColor = courseAccent(slot, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
                drawSubCard(canvas, context, cardRect, corner, style, dark, palette, highlighted = isNow)
                val barInset = dp(context, 8f)
                drawFloatingColorBar(canvas, context, cardRect.left + dp(context, 9f), cardRect.top + barInset, cardRect.bottom - barInset, barColor, 3.5f)
                val textLeft = cardRect.left + dp(context, 18f)
                val textW = (cardRect.right - textLeft - dp(context, 8f)).coerceAtLeast(24f)
                val namePaint = paint(context, ink(dark), 13f, true)
                val metaPaint = paint(context, muted(dark), 10.5f, false)
                val startClock = (if (hasClock) school.periodStartOf(slot.period).trim() else "").ifBlank { periodText(slot) }
                val room = compactRoomName(slot.room, snap.settings.roomAliases)
                val metaLine = listOf(startClock, room).filter { it.isNotBlank() }.joinToString(" · ")
                val name = displayCourseName(slot, snap.settings.courseAliases)
                canvas.drawText(fitText(namePaint, name, textW), textLeft, cardRect.top + cardRect.height() * 0.44f, namePaint)
                canvas.drawText(fitText(metaPaint, metaLine, textW), textLeft, cardRect.top + cardRect.height() * 0.78f, metaPaint)
            }
            return
        }

        // 单节聚焦倒计时卡片（参考 SleepDown 助手卡片层级）
        val focus = live?.slot ?: remaining.first()
        val accentColor = courseAccent(focus, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
        val statusLabel = when {
            live?.inClass == true -> "上课中 · 剩${live.minutesToEnd.coerceAtLeast(1)}分"
            live != null -> "下节课 · ${live.minutesToStart.coerceAtLeast(1)}分后"
            focus.isSingleAdjusted() -> "临时调课"
            else -> "今日课程"
        }
        val pillPaint = paint(context, if (live?.inClass == true) palette.accent else accentColor, 11f, true)
        val pillW = (pillPaint.measureText(statusLabel) + dp(context, 14f)).coerceAtMost(box.width())
        val pillH = dp(context, 21f)
        val pillRect = RectF(box.left, box.top, box.left + pillW, box.top + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fade(pillPaint.color, if (dark) 0x2E else 0x1E)
        })
        drawCentered(canvas, fitText(pillPaint, statusLabel, pillW - dp(context, 10f)), pillRect.centerX(), pillRect.centerY(), pillPaint)

        val large = minOf(box.width(), box.height()) >= dp(context, 130f)
        val namePaint = paint(context, ink(dark), if (large) 18f else 15f, true)
        val nameLines = wrapLines(namePaint, displayCourseName(focus, snap.settings.courseAliases), box.width(), 2)
        var y = pillRect.bottom + dp(context, if (large) 22f else 18f)
        nameLines.forEach { line ->
            canvas.drawText(line, box.left, y, namePaint)
            y += namePaint.textSize * 1.24f
        }

        val metaPaint = paint(context, muted(dark), if (large) 12f else 10.5f, false)
        val clock = (if (hasClock) school.clockRangeOf(focus.period).replace("-", "–") else "").ifBlank { periodText(focus) }
        val room = compactRoomName(focus.room, snap.settings.roomAliases)
        val metaLine = listOf(clock, room).filter { it.isNotBlank() }.joinToString(" · ")
        if (metaLine.isNotBlank() && y + dp(context, 4f) < box.bottom) {
            canvas.drawText(fitText(metaPaint, metaLine, box.width()), box.left, y + dp(context, 2f), metaPaint)
        }

        // 上课中底部显示实时课程进度条
        if (live?.inClass == true && box.height() >= dp(context, 96f)) {
            val startM = widgetClockMinutes(school.periodStartOf(focus.period))
            val endM = widgetClockMinutes(school.periodEndOf(focus.period))
            val nowM = now.hour * 60 + now.minute
            if (startM != null && endM != null && endM > startM) {
                val frac = ((nowM - startM).toFloat() / (endM - startM).toFloat()).coerceIn(0.04f, 1f)
                val barH = dp(context, 4f)
                val trackRect = RectF(box.left, box.bottom - barH, box.right, box.bottom)
                canvas.drawRoundRect(trackRect, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fade(palette.accent, if (dark) 0x33 else 0x22)
                })
                val fillRect = RectF(box.left, box.bottom - barH, box.left + box.width() * frac, box.bottom)
                canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.accent
                })
            }
        }
    }

    /** 4×2 今明双栏小组件：左栏显示今日课程（高亮进行中/即将上课），右栏显示明日课程，一览今明安排。 */
    private fun drawTodayTomorrow(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        style: WidgetStyle,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val tomorrow = today.plus(DatePeriod(days = 1))
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val now = nowDateTime()

        val dividerGap = dp(context, 12f)
        val colW = (box.width() - dividerGap) / 2f
        val leftCol = RectF(box.left, box.top, box.left + colW, box.bottom)
        val rightCol = RectF(box.right - colW, box.top, box.right, box.bottom)

        // 中间柔和竖线
        val dividerX = box.centerX()
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) 0x22FFFFFF else 0x18101521
            strokeWidth = dp(context, 0.8f)
        }
        canvas.drawLine(dividerX, box.top + dp(context, 4f), dividerX, box.bottom - dp(context, 4f), dividerPaint)

        val nowMinutes = now.hour * 60 + now.minute
        val todayRaw = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val todaySlots = sortDaySlotsForWidget(todayRaw, school)
        val liveToday = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks, snap.holidays)
        } else null
        val todayDone = finishedClockedSlots(todaySlots, school, nowMinutes)
        val todayOrdered = todaySlots.filterNot { it in todayDone } + todaySlots.filter { it in todayDone }

        val tomorrowRaw = snap.allSlots().forDate(tomorrow, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val tomorrowSlots = sortDaySlotsForWidget(tomorrowRaw, school)
        val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()

        drawDualDayColumn(
            canvas = canvas,
            col = leftCol,
            title = "今天 · 周${WeekdayNames[weekdayIndex(today) - 1]}",
            countText = if (todaySlots.isEmpty()) "无课" else "${todaySlots.size}节",
            emphasizeHeader = true,
            slots = todayOrdered,
            doneSet = todayDone,
            live = liveToday,
            emptyTitle = "今天没课",
            emptySub = holidayHint.ifBlank { "自由安排时间" },
            snap = snap,
            dark = dark,
            style = style,
            palette = palette,
            swatchMap = swatchMap,
            context = context,
        )

        drawDualDayColumn(
            canvas = canvas,
            col = rightCol,
            title = "明天 · 周${WeekdayNames[weekdayIndex(tomorrow) - 1]}",
            countText = if (tomorrowSlots.isEmpty()) "无课" else "${tomorrowSlots.size}节",
            emphasizeHeader = false,
            slots = tomorrowSlots,
            doneSet = emptySet(),
            live = null,
            emptyTitle = "明天没课",
            emptySub = holidayHint.ifBlank { "可以睡到自然醒" },
            snap = snap,
            dark = dark,
            style = style,
            palette = palette,
            swatchMap = swatchMap,
            context = context,
        )
    }

    private fun drawDualDayColumn(
        canvas: Canvas,
        col: RectF,
        title: String,
        countText: String,
        emphasizeHeader: Boolean,
        slots: List<LessonSlot>,
        doneSet: Set<LessonSlot>,
        live: cn.lazzyy.qingke.data.LiveLesson?,
        emptyTitle: String,
        emptySub: String,
        snap: AppSnapshot,
        dark: Boolean,
        style: WidgetStyle,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val headH = dp(context, 22f)
        val titlePaint = paint(context, ink(dark), 13.5f, true, shadow = style == WidgetStyle.Glass)
        val metaPaint = paint(context, if (emphasizeHeader) palette.accent else muted(dark), 10.5f, true)
        val metaW = metaPaint.measureText(countText)
        val headBaseline = col.top + headH * 0.56f - (titlePaint.fontMetrics.ascent + titlePaint.fontMetrics.descent) / 2f
        canvas.drawText(fitText(titlePaint, title, (col.width() - metaW - dp(context, 4f)).coerceAtLeast(36f)), col.left, headBaseline, titlePaint)
        canvas.drawText(countText, col.right - metaW, headBaseline, metaPaint)

        val body = RectF(col.left, col.top + headH + dp(context, 5f), col.right, col.bottom)
        if (slots.isEmpty()) {
            drawEmptyState(canvas, context, body, emptyTitle, emptySub, dark)
            return
        }

        val gap = dp(context, 5f)
        val minRowH = dp(context, 38f)
        val maxRows = ((body.height() + gap) / (minRowH + gap)).toInt().coerceIn(1, 4)
        val shown = slots.take(maxRows)
        val rowH = ((body.height() - gap * (shown.size - 1)) / shown.size).coerceAtMost(dp(context, 54f))
        val corner = dp(context, snap.settings.resolvedCourseCornerRadius().coerceIn(9f, 14f))

        shown.forEachIndexed { idx, slot ->
            val top = body.top + idx * (rowH + gap)
            val cardRect = RectF(body.left, top, body.right, (top + rowH).coerceAtMost(body.bottom))
            val done = slot in doneSet
            val nowClass = live?.inClass == true && sameLesson(live.slot, slot)
            val barColor = if (done) {
                fade(courseAccent(slot, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap), 0x66)
            } else {
                courseAccent(slot, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
            }
            drawSubCard(canvas, context, cardRect, corner, style, dark, palette, highlighted = nowClass, dimmed = done)
            val barInset = dp(context, 7f)
            drawFloatingColorBar(canvas, context, cardRect.left + dp(context, 7.5f), cardRect.top + barInset, cardRect.bottom - barInset, barColor, 3f)
            val textLeft = cardRect.left + dp(context, 15.5f)
            val textW = (cardRect.right - textLeft - dp(context, 6f)).coerceAtLeast(24f)
            val namePaint = paint(context, if (done) muted(dark) else ink(dark), 12f, true)
            val subPaint = paint(context, fade(muted(dark), if (done) 0x77 else 0xCC), 9.5f, false)
            val badge = when {
                nowClass -> "上课中"
                slot.isSingleAdjusted() -> "调"
                else -> ""
            }
            drawDayTitle(
                canvas = canvas,
                course = displayCourseName(slot, snap.settings.courseAliases),
                badge = badge,
                left = textLeft,
                baseline = cardRect.top + cardRect.height() * 0.44f,
                maxWidth = textW,
                name = namePaint,
                context = context,
                dark = dark,
                palette = palette,
            )
            val startClock = if (hasClock) school.periodStartOf(slot.period).trim() else periodText(slot)
            val room = compactRoomName(slot.room, snap.settings.roomAliases)
            val sub = listOf(startClock, room).filter { it.isNotBlank() }.joinToString(" · ")
            canvas.drawText(fitText(subPaint, sub, textW), textLeft, cardRect.top + cardRect.height() * 0.78f, subPaint)
        }
    }

    /** 今日课表（参考 SleepDown：悬浮嵌套卡片 + 左侧时间列 + 居中圆角色条 + 自动双列扩容）。 */
    private fun drawDay(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        style: WidgetStyle,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val rawSlots = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val slots = sortDaySlotsForWidget(rawSlots, school)
        val live = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks, snap.holidays)
        } else {
            null
        }
        val allDone = hasClock && slots.isNotEmpty() && live == null && slots.all { school.clockKnown(it.period) }
        val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()

        if (slots.isEmpty()) {
            val nextHint = tomorrowFirstPreview(snap, today)
            drawEmptyState(canvas, context, box, "今天没有课", nextHint.ifBlank { holidayHint.ifBlank { "自由安排时间，好好休息～" } }, dark)
            return
        }
        if (allDone) {
            val nextHint = tomorrowFirstPreview(snap, today)
            drawEmptyState(canvas, context, box, "今日课程已全部结束", nextHint.ifBlank { holidayHint.ifBlank { "辛苦啦，晚间好好放松～" } }, dark)
            return
        }

        val doneSet = finishedClockedSlots(slots, school, nowMinutes)
        // 优先展示未结束/未设时钟的课程，已结束课程排在后方淡化，避免早上已上完的课把晚课顶出视野。
        val ordered = slots.filterNot { it in doneSet } + slots.filter { it in doneSet }

        val gap = dp(context, 6f)
        val minRowH = dp(context, 46f)
        val singleColCap = ((box.height() + gap) / (minRowH + gap)).toInt().coerceIn(1, 5)
        val useGrid = ordered.size > singleColCap && box.width() >= dp(context, 240f)
        val maxItems = if (useGrid) singleColCap * 2 else singleColCap
        val shown = ordered.take(maxItems)
        val rows = if (useGrid) ceil(shown.size / 2f).toInt().coerceAtLeast(1) else shown.size.coerceAtLeast(1)
        val colGap = dp(context, 7f)
        val cellW = if (useGrid) (box.width() - colGap) / 2f else box.width()
        val cellH = ((box.height() - gap * (rows - 1)) / rows).coerceAtMost(dp(context, 64f))
        val corner = dp(context, snap.settings.resolvedCourseCornerRadius().coerceIn(10f, 16f))

        shown.forEachIndexed { idx, slot ->
            val col = if (useGrid) idx % 2 else 0
            val row = if (useGrid) idx / 2 else idx
            val left = box.left + col * (cellW + colGap)
            val top = box.top + row * (cellH + gap)
            val cardRect = RectF(left, top, left + cellW, top + cellH)
            if (cardRect.height() < dp(context, 26f)) return@forEachIndexed

            val done = slot in doneSet
            val nowClass = live?.inClass == true && sameLesson(live.slot, slot)
            val nextClass = live?.inClass == false && sameLesson(live.slot, slot)
            val barColor = if (done) {
                fade(courseAccent(slot, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap), 0x66)
            } else {
                courseAccent(slot, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
            }

            drawSubCard(canvas, context, cardRect, corner, style, dark, palette, highlighted = nowClass, dimmed = done)

            val padH = dp(context, if (useGrid) 9f else 12f)
            val barInset = dp(context, if (cellH >= dp(context, 48f)) 9f else 6f)
            val anyClockedRow = shown.any { hasClock && school.clockKnown(it.period) }
            val startTime = if (hasClock && school.clockKnown(slot.period)) school.periodStartOf(slot.period).trim() else ""
            val endTime = if (hasClock && school.clockKnown(slot.period)) school.periodEndOf(slot.period).trim() else ""
            val showTimeCol = !useGrid && anyClockedRow && cardRect.width() >= dp(context, 210f)

            val barX: Float
            if (showTimeCol) {
                val timeColW = dp(context, 42f)
                val startPaint = paint(context, if (done) muted(dark) else ink(dark), if (startTime.isNotBlank()) 12.5f else 11f, true)
                val endPaint = paint(context, fade(muted(dark), if (done) 0x66 else 0xB8), 10.5f, false)
                if (startTime.isNotBlank()) {
                    canvas.drawText(startTime, cardRect.left + padH, cardRect.top + cardRect.height() * 0.43f, startPaint)
                    if (endTime.isNotBlank()) {
                        canvas.drawText(endTime, cardRect.left + padH, cardRect.top + cardRect.height() * 0.77f, endPaint)
                    }
                } else {
                    canvas.drawText(
                        fitText(startPaint, periodText(slot), timeColW),
                        cardRect.left + padH,
                        cardRect.top + cardRect.height() * 0.58f,
                        startPaint,
                    )
                }
                barX = cardRect.left + padH + timeColW + dp(context, 6f)
            } else {
                barX = cardRect.left + padH
            }

            drawFloatingColorBar(
                canvas = canvas,
                context = context,
                x = barX,
                top = cardRect.top + barInset,
                bottom = cardRect.bottom - barInset,
                color = barColor,
                widthDp = 3.6f,
            )

            val textLeft = barX + dp(context, 10f)
            val textW = (cardRect.right - textLeft - padH).coerceAtLeast(dp(context, 36f))
            val namePaint = paint(context, if (done) muted(dark) else ink(dark), if (useGrid) 12.5f else 14f, true)
            val metaPaint = paint(context, fade(muted(dark), if (done) 0x77 else 0xCC), if (useGrid) 10f else 11f, false)

            val nextMinutes = if (nextClass) live.minutesToStart else null
            val badge = when {
                nowClass -> "上课中"
                nextMinutes != null && nextMinutes <= 90 -> "${nextMinutes.coerceAtLeast(1)}分后"
                nextClass -> "下一节"
                slot.isSingleAdjusted() -> "调"
                else -> ""
            }
            val titleY = cardRect.top + cardRect.height() * 0.43f
            drawDayTitle(
                canvas = canvas,
                course = displayCourseName(slot, snap.settings.courseAliases),
                badge = badge,
                left = textLeft,
                baseline = titleY,
                maxWidth = textW,
                name = namePaint,
                context = context,
                dark = dark,
                palette = palette,
            )

            val room = compactRoomName(slot.room, snap.settings.roomAliases)
            val periodLabel = periodText(slot)
            val detailParts = if (showTimeCol) {
                listOf(periodLabel, room, slot.teacher.takeIf { !useGrid && it.isNotBlank() }.orEmpty())
            } else {
                listOf(startTime.ifBlank { periodLabel }, room)
            }.filter { it.isNotBlank() }
            canvas.drawText(
                fitText(metaPaint, detailParts.joinToString(" · "), textW),
                textLeft,
                cardRect.top + cardRect.height() * 0.77f,
                metaPaint,
            )
        }
    }

    private fun drawDayTitle(
        canvas: Canvas,
        course: String,
        badge: String,
        left: Float,
        baseline: Float,
        maxWidth: Float,
        name: Paint,
        context: Context,
        dark: Boolean,
        palette: WidgetPalette,
    ) {
        if (badge.isBlank()) {
            canvas.drawText(fitText(name, course, maxWidth), left, baseline, name)
            return
        }
        val tagColor = if (badge == "调") warning(dark) else palette.accent
        val tag = paint(context, tagColor, 9.5f, true)
        val tagW = tag.measureText(badge) + dp(context, 10f)
        val nameW = (maxWidth - tagW - dp(context, 6f)).coerceAtLeast(dp(context, 36f))
        val fitted = fitText(name, course, nameW)
        canvas.drawText(fitted, left, baseline, name)
        val tagLeft = (left + maxWidth - tagW).coerceAtLeast(left + name.measureText(fitted) + dp(context, 6f))
        val fm = tag.fontMetrics
        val pill = RectF(
            tagLeft,
            baseline + fm.ascent - dp(context, 1.5f),
            tagLeft + tagW,
            baseline + fm.descent + dp(context, 1.5f),
        )
        canvas.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fade(tagColor, if (dark) 0x33 else 0x1E)
        })
        drawCentered(canvas, badge, pill.centerX(), pill.centerY(), tag)
    }

    private class WidgetDayRun(val startRow: Int, val span: Int, val slots: List<LessonSlot>)

    private fun widgetRunsForDay(daySlots: List<LessonSlot>, blocks: List<PeriodBlock>): List<WidgetDayRun> {
        val cells = blocks.map { block -> daySlots.filter { it.occupiesBlock(block) } }
        val keys = cells.map { cell -> cell.map { it.courseId.ifBlank { it.courseName } }.sorted() }
        val runs = mutableListOf<WidgetDayRun>()
        var i = 0
        while (i < cells.size) {
            var j = i
            if (keys[i].isNotEmpty() && keys[i].all { it.isNotBlank() }) {
                // 仅当两行在完整节次表中相邻（block.index 连续）时才合并，防止跳过空行后误合并非连堂课。
                while (j + 1 < cells.size && keys[j + 1] == keys[i] && blocks[j + 1].index == blocks[j].index + 1) j++
            }
            if (cells[i].isNotEmpty()) {
                runs += WidgetDayRun(startRow = i, span = j - i + 1, slots = cells[i])
            }
            i = j + 1
        }
        return runs
    }

    /** 本周课表：同步应用内轻透磨砂色块 + 邻接避撞色环 + 当前节次高亮胶囊。 */
    private fun drawWeek(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        week: Int,
        dark: Boolean,
        style: WidgetStyle,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val school = snap.resolved()
        val periodBlocks = school.periodBlocks
        val monday = mondayOfTeachingWeek(week.coerceAtLeast(1), snap.settings, today)
        val showWeekend = snap.settings.showWeekend || (
            snap.settings.smartWeekend && (6..7).any { wd ->
                snap.allSlots().forDate(
                    monday.plus(DatePeriod(days = wd - 1)),
                    snap.settings,
                    today,
                    snap.scheduleAdjust,
                    snap.holidays,
                ).isNotEmpty()
            }
        )
        val visibleDays = visibleTimetableDays(showWeekend)
        val byDay = visibleDays.map { day ->
            snap.allSlots().forDate(
                monday.plus(DatePeriod(days = day - 1)),
                snap.settings,
                today,
                snap.scheduleAdjust,
                snap.holidays,
            )
        }
        val blocks = periodBlocks.filter { block ->
            byDay.any { day -> day.any { it.occupiesBlock(block) } }
        }.ifEmpty { periodBlocks.take(6) }

        val wideAxis = blocks.any { periodAxisLabel(it).length >= 4 || periodAxisLabel(it) == "早读" }
        val periodColW = dp(context, if (wideAxis) 31f else 24f)
        val dayCount = visibleDays.count().coerceAtLeast(1)
        val cw = (box.width() - periodColW) / dayCount
        val headH = dp(context, 28f)
        val availH = (box.height() - headH).coerceAtLeast(dp(context, 24f))
        val rh = availH / blocks.size.coerceAtLeast(1)

        val headPaint = paint(context, muted(dark), 9.5f, true)
        val dayPaint = paint(context, muted(dark), 9f, false)
        val markPaint = paint(context, muted(dark), 7.5f, true)
        val labelPaint = paint(context, muted(dark), 8.5f, true)

        val todayOffset = visibleDays.indexOfFirst { monday.plus(DatePeriod(days = it - 1)) == today }
        if (todayOffset >= 0) {
            val x0 = box.left + periodColW + todayOffset * cw
            val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fade(palette.accent, if (dark) 0x16 else 0x0F) }
            canvas.drawRoundRect(RectF(x0, box.top + headH, x0 + cw, box.bottom), dp(context, 8f), dp(context, 8f), wash)
        }

        visibleDays.forEachIndexed { idx, weekday ->
            val date = monday.plus(DatePeriod(days = weekday - 1))
            val x0 = box.left + periodColW + idx * cw
            val cx = x0 + cw / 2f
            val isToday = date == today
            if (isToday) {
                val pill = RectF(x0 + dp(context, 2f), box.top, x0 + cw - dp(context, 2f), box.top + headH - dp(context, 2f))
                canvas.drawRoundRect(pill, dp(context, 8f), dp(context, 8f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent })
            }
            headPaint.color = if (isToday) Color.WHITE else muted(dark)
            dayPaint.color = if (isToday) 0xE6FFFFFF.toInt() else ink(dark)
            drawCentered(canvas, "周${WeekdayNames[weekday - 1]}", cx, box.top + headH * 0.30f, headPaint)
            drawCentered(canvas, weekDateLabel(date, monday), cx, box.top + headH * 0.70f, dayPaint)
            val holiday = snap.holidays.lookup(date)
            val adjust = adjustDayLabel(date, snap.settings, snap.scheduleAdjust, today)
            val markChar = when {
                holiday != null -> if (holiday.off) "休" else "班"
                adjust.isNotBlank() -> if (adjust == "放假") "假" else "调"
                else -> ""
            }
            if (markChar.isNotBlank() && !isToday) {
                markPaint.color = if (markChar == "休" || markChar == "假") palette.accent else warning(dark)
                canvas.drawText(markChar, x0 + cw - markPaint.measureText(markChar) - dp(context, 2f), box.top + dp(context, 9f), markPaint)
            }
        }

        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute
        blocks.forEachIndexed { row, block ->
            val y0 = box.top + headH + row * rh
            val cy = y0 + rh / 2f
            val activeNow = todayOffset >= 0 && school.hasPeriodClock && isBlockActiveNow(block, nowMinutes)
            if (activeNow) {
                val halfH = minOf(dp(context, 9f), (rh - dp(context, 1.5f)).coerceAtLeast(dp(context, 6f)) / 2f)
                val pill = RectF(box.left + dp(context, 2f), cy - halfH, box.left + periodColW - dp(context, 3f), cy + halfH)
                canvas.drawRoundRect(pill, dp(context, 6f), dp(context, 6f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent })
            }
            val axisText = periodAxisLabel(block)
            labelPaint.textSize = dp(context, if (axisText.length >= 5) 7.5f else 8.5f)
            labelPaint.color = if (activeNow) Color.WHITE else muted(dark)
            drawCentered(canvas, fitText(labelPaint, axisText, periodColW - dp(context, 3f)), box.left + periodColW / 2f, cy, labelPaint)
        }

        val inset = dp(context, 1.8f)
        val cellCorner = dp(context, snap.settings.resolvedCourseCornerRadius().coerceIn(6f, 12f))
        val fiveDayMode = dayCount <= 5

        visibleDays.forEachIndexed { dayIdx, _ ->
            val x0 = box.left + periodColW + dayIdx * cw + inset
            for (run in widgetRunsForDay(byDay[dayIdx], blocks)) {
                val cell = run.slots.firstOrNull() ?: continue
                val y0 = box.top + headH + run.startRow * rh + inset
                val y1 = box.top + headH + (run.startRow + run.span) * rh - inset
                val cellRect = RectF(x0, y0, x0 + cw - inset * 2, y1)
                val barColor = courseAccent(cell, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
                drawSubCard(canvas, context, cellRect, cellCorner, style, dark, palette, tintColor = barColor)
                // 轻透磨砂细色条
                if (fiveDayMode) {
                    val bInset = dp(context, 4.5f)
                    drawFloatingColorBar(canvas, context, cellRect.left + dp(context, 3.5f), cellRect.top + bInset, cellRect.bottom - bInset, barColor, 2.2f)
                } else {
                    val topBarW = dp(context, 12f).coerceAtMost(cellRect.width() * 0.45f)
                    val topBar = RectF(cellRect.centerX() - topBarW / 2f, cellRect.top + dp(context, 2.5f), cellRect.centerX() + topBarW / 2f, cellRect.top + dp(context, 4.5f))
                    canvas.drawRoundRect(topBar, dp(context, 1f), dp(context, 1f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor })
                }

                val textLeft = cellRect.left + dp(context, if (fiveDayMode) 8.5f else 3f)
                val textW = (cellRect.right - textLeft - dp(context, 3f)).coerceAtLeast(10f)
                val tallCell = cellRect.height() >= dp(context, 38f)
                val fg = paint(context, ink(dark), if (fiveDayMode) 9.5f else 8.5f, true)
                val roomPaint = paint(context, barColor, if (fiveDayMode) 8f else 7.5f, false)
                val alias = if (snap.settings.useCourseAbbreviations) {
                    shortCourseName(cell.courseName, if (fiveDayMode) 7 else 5, snap.settings.courseAliases, cell.courseId)
                } else {
                    displayCourseName(cell, snap.settings.courseAliases)
                }
                val room = compactRoomName(cell.room, snap.settings.roomAliases)
                val more = run.slots.distinctBy { it.courseId.ifBlank { it.courseName } }.size - 1
                val footerText = when {
                    more > 0 && room.isNotBlank() -> "$room·+${more}"
                    more > 0 -> "+${more}门"
                    cell.isSingleAdjusted() && room.isNotBlank() -> "调·$room"
                    cell.isSingleAdjusted() -> "调课"
                    else -> room
                }
                if (tallCell && footerText.isNotBlank()) {
                    val lines = wrapLines(fg, alias, textW, 2)
                    var ty = cellRect.top + dp(context, if (fiveDayMode) 12.5f else 14f)
                    lines.forEach { line ->
                        if (fiveDayMode) {
                            canvas.drawText(line, textLeft, ty, fg)
                        } else {
                            drawCentered(canvas, line, cellRect.centerX(), ty - dp(context, 2f), fg)
                        }
                        ty += fg.textSize * 1.15f
                    }
                    val fy = cellRect.bottom - dp(context, 4.5f)
                    if (fiveDayMode) {
                        canvas.drawText(fitText(roomPaint, footerText, textW), textLeft, fy, roomPaint)
                    } else {
                        drawCentered(canvas, fitText(roomPaint, footerText, textW), cellRect.centerX(), fy - dp(context, 2f), roomPaint)
                    }
                } else {
                    drawCentered(canvas, fitText(fg, alias, textW), cellRect.centerX(), cellRect.centerY(), fg)
                }
            }
        }
    }

    private fun drawMonth(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        palette: WidgetPalette,
        swatchMap: Map<String, Int>,
        context: Context,
    ) {
        val first = LocalDate(today.year, today.monthNumber, 1)
        val lead = weekdayIndex(first) - 1
        val days = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
        val total = ((lead + days + 6) / 7) * 7
        val start = first.minus(DatePeriod(days = lead))
        val cols = 7
        val rows = 1 + total / 7
        val cw = box.width() / cols
        val rh = box.height() / rows
        val head = paint(context, muted(dark), 10f, true)
        WeekdayNames.forEachIndexed { i, name ->
            drawCentered(canvas, name, box.left + i * cw + cw / 2f, box.top + rh * 0.48f, head)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (dark) 0x1FFFFFFF else 0x18000000
            strokeWidth = dp(context, 0.7f)
        }
        canvas.drawLine(box.left, box.top + rh - dp(context, 1f), box.right, box.top + rh - dp(context, 1f), line)
        for (i in 0 until total) {
            val date = start.plus(DatePeriod(days = i))
            val col = i % 7
            val row = 1 + i / 7
            val x = box.left + col * cw
            val y = box.top + row * rh
            val inMonth = date.monthNumber == today.monthNumber
            val isToday = date == today
            val cx = x + cw / 2f
            if (isToday) {
                val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent }
                val r = (rh.coerceAtMost(cw) * 0.31f).coerceAtMost(dp(context, 12.5f))
                canvas.drawCircle(cx, y + rh * 0.36f, r, mark)
            }
            val dayPaint = paint(
                context,
                when {
                    isToday -> Color.WHITE
                    !inMonth -> fade(ink(dark), 0x45)
                    else -> ink(dark)
                },
                11f,
                isToday,
            )
            drawCentered(canvas, date.dayOfMonth.toString(), cx, y + rh * 0.36f, dayPaint)
            if (inMonth) {
                val dots = snap.allSlots().forDate(date, snap.settings, today, snap.scheduleAdjust, snap.holidays)
                    .map { courseAccent(it, dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap) }
                    .distinct()
                    .take(3)
                val step = dp(context, 5.5f)
                val span = (dots.size - 1) * step
                dots.forEachIndexed { di, color ->
                    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
                    canvas.drawCircle(cx - span / 2f + di * step, y + rh * 0.76f, dp(context, 2.2f), dot)
                }
            }
        }
    }

    private fun sortDaySlotsForWidget(raw: List<LessonSlot>, school: ResolvedSchool): List<LessonSlot> =
        if (school.hasPeriodClock && raw.all { school.clockKnown(it.period) }) {
            raw.sortedBy { widgetClockMinutes(school.periodStartOf(it.period)) ?: Int.MAX_VALUE }
        } else {
            raw
        }

    private fun finishedClockedSlots(
        slots: List<LessonSlot>,
        school: ResolvedSchool,
        nowMinutes: Int,
    ): Set<LessonSlot> {
        if (!school.hasPeriodClock) return emptySet()
        return slots.filter { slot ->
            school.clockKnown(slot.period) &&
                (widgetClockMinutes(school.periodEndOf(slot.period))?.let { it <= nowMinutes } == true)
        }.toSet()
    }

    private fun tomorrowFirstPreview(snap: AppSnapshot, today: LocalDate): String {
        val school = snap.resolved()
        val tomorrow = today.plus(DatePeriod(days = 1))
        val slots = sortDaySlotsForWidget(
            snap.allSlots().forDate(tomorrow, snap.settings, today, snap.scheduleAdjust, snap.holidays),
            school,
        )
        val first = slots.firstOrNull() ?: return ""
        val clock = (if (school.hasPeriodClock && school.clockKnown(first.period)) {
            school.periodStartOf(first.period).trim()
        } else {
            ""
        }).ifBlank { periodText(first) }
        val name = displayCourseName(first, snap.settings.courseAliases)
        val room = compactRoomName(first.room, snap.settings.roomAliases)
        return "明日 ${listOf(clock, name, room).filter { it.isNotBlank() }.joinToString(" · ")}"
    }

    private fun isBlockActiveNow(block: PeriodBlock, nowMinutes: Int): Boolean {
        val start = widgetClockMinutes(block.start) ?: return false
        val end = widgetClockMinutes(block.end) ?: return false
        return nowMinutes in start until end
    }

    private fun displayCourseName(slot: LessonSlot, aliases: Map<String, String>): String =
        aliases[slot.courseId]?.trim()?.takeIf { it.isNotBlank() }
            ?: aliases[slot.courseName]?.trim()?.takeIf { it.isNotBlank() }
            ?: slot.courseName.trim()

    private fun courseAccent(
        slot: LessonSlot,
        dark: Boolean,
        customHex: String,
        courseColors: Map<String, String>,
        swatchMap: Map<String, Int>,
    ): Int {
        val key = slot.courseId.ifBlank { slot.courseName }
        if (customHex.isNotBlank()) {
            parseHexColorInt(customHex)?.let { return it }
        }
        val perCourse = courseColors[key]?.trim().orEmpty()
        if (perCourse.isNotBlank()) {
            val norm = perCourse.removePrefix("#").uppercase()
            LegacyHexToIndex[norm]?.let { idx -> return (if (dark) DarkAccents else LightAccents)[idx] }
            parseHexColorInt(perCourse)?.let { return it }
        }
        val palette = if (dark) DarkAccents else LightAccents
        val idx = swatchMap[key] ?: (key.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) } % palette.size)
        return palette[idx.mod(palette.size)]
    }

    private fun parseHexColorInt(hex: String): Int? {
        val raw = hex.trim().removePrefix("#").trim()
        if (raw.length != 6 && raw.length != 8) return null
        if (!raw.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }) return null
        val value = raw.toLongOrNull(16) ?: return null
        return if (raw.length == 6) (0xFF000000L or value).toInt() else value.toInt()
    }

    private fun widgetClockMinutes(clock: String): Int? {
        val h = clock.substringBefore(":").trim().toIntOrNull() ?: return null
        val m = clock.substringAfter(":", "").trim().toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun sameLesson(left: LessonSlot, right: LessonSlot): Boolean =
        left.period == right.period &&
            (left.courseId.isNotBlank() && left.courseId == right.courseId || left.courseName == right.courseName)

    private fun periodText(slot: LessonSlot): String =
        cn.lazzyy.qingke.data.periodText(slot.period, slot.periodLabel)

    private fun ink(dark: Boolean): Int = if (dark) 0xFFF5F7FA.toInt() else 0xFF101521.toInt()

    private fun muted(dark: Boolean): Int = if (dark) 0xA8E3E7F0.toInt() else 0x99364152.toInt()

    private fun warning(dark: Boolean): Int = if (dark) 0xFFFFB454.toInt() else 0xFFD9822B.toInt()

    private fun fade(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun wrapLines(paint: Paint, text: String, maxWidth: Float, maxLines: Int): List<String> {
        if (maxLines <= 1 || paint.measureText(text) <= maxWidth) return listOf(fitText(paint, text, maxWidth))
        var cut = text.length
        while (cut > 1 && paint.measureText(text.take(cut)) > maxWidth) cut--
        return listOf(text.take(cut), fitText(paint, text.drop(cut), maxWidth))
    }

    private fun paint(
        context: Context,
        color: Int,
        sp: Float,
        bold: Boolean,
        shadow: Boolean = false,
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.color = color
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics)
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.create("sans-serif", Typeface.NORMAL)
        isFakeBoldText = false
        if (shadow) setShadowLayer(2.2f, 0f, 0.8f, 0x44000000)
    }

    private fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
        val fm = paint.fontMetrics
        canvas.drawText(text, cx - paint.measureText(text) / 2f, cy - (fm.ascent + fm.descent) / 2f, paint)
    }

    private fun dp(context: Context, value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)

    private fun fitText(paint: Paint, text: String, maxWidth: Float): String {
        if (text.isEmpty() || maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val extra = paint.measureText(ellipsis)
        if (maxWidth <= extra) return ellipsis
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + extra > maxWidth) end--
        return if (end <= 0) ellipsis else text.take(end) + ellipsis
    }
}

internal const val ACTION_TICK = "cn.lazzyy.qingke.widget.TICK"

/** 到点叫醒：重画一次，顺便把下一次闹钟排上。 */
class WidgetTickReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ignoreRequestFailure { QingkeWidgets.refreshAll(context.applicationContext) }
            } finally {
                pending.finish()
            }
        }
    }
}

/** 重启、跨天、改时间、改时区、覆盖安装及精确闹钟授权变更后，立即自愈重排全部闹钟与小组件。 */
class WidgetClockReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> {
                val wakeLock = cn.lazzyy.qingke.acquireShortWakeLock(context, "clock_recover")
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        ignoreRequestFailure { QingkeWidgets.refreshAll(context.applicationContext) }
                        ignoreRequestFailure { cn.lazzyy.qingke.runLiveTick() }
                        ignoreRequestFailure { cn.lazzyy.qingke.restoreTomorrowReminder() }
                    } finally {
                        cn.lazzyy.qingke.releaseShortWakeLock(wakeLock)
                        pending.finish()
                    }
                }
            }
        }
    }
}

abstract class QingkeWidgetReceiver : AppWidgetProvider() {
    abstract val range: WidgetRange

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val snap = QingkeWidgets.snapshot(context)
        ids.forEach { QingkeWidgets.update(context, manager, it, range, snap) }
        QingkeWidgets.scheduleNextTick(context, snap)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: android.os.Bundle?,
    ) {
        QingkeWidgets.update(context, manager, id, range)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        QingkeWidgets.clear(context, ids)
    }
}

class DayWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Day
}

class TodayTomorrowWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.TodayTomorrow
}

class WeekWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Week
}

class MonthWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Month
}

class SquareWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Square
}
