package cn.lazzyy.qingke.widget

import kotlinx.coroutines.launch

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
import cn.lazzyy.qingke.MainActivity
import cn.lazzyy.qingke.data.adjustDayLabel
import cn.lazzyy.qingke.data.cellNeedsLightInk
import cn.lazzyy.qingke.data.readSnapshotStore
import cn.lazzyy.qingke.data.clockKnown
import cn.lazzyy.qingke.data.clockRangeOf
import cn.lazzyy.qingke.data.compactRoomName
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.WeekdayNames
import cn.lazzyy.qingke.data.resolved
import cn.lazzyy.qingke.data.forDate
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.data.occupiesBlock
import cn.lazzyy.qingke.data.lookup
import cn.lazzyy.qingke.data.mondayOfTeachingWeek
import cn.lazzyy.qingke.data.nextLiveLesson
import cn.lazzyy.qingke.data.nextWidgetBoundaryMillis
import cn.lazzyy.qingke.data.nowDateTime
import cn.lazzyy.qingke.data.periodStartOf
import cn.lazzyy.qingke.data.resolvedCourseCornerRadius
import cn.lazzyy.qingke.data.resolvedCurrentWeek
import cn.lazzyy.qingke.data.shortCourseName
import cn.lazzyy.qingke.data.visibleTimetableDays
import cn.lazzyy.qingke.data.weekDateLabel
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.shared.R
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class WidgetRange { Day, Week, Month, Square }

enum class WidgetStyle { Solid, Blur, Glass }

object QingkeWidgets {
    private const val PREFS = "qingke_widgets"
    private const val MAX_WIDGET_PIXELS = 1_600_000L

    /** 各尺寸小组件里「没有课 / 上完了 / 没有课表」这类空状态统一字号。 */
    private const val EMPTY_SP = 13f

    fun styleOf(context: Context, id: Int): WidgetStyle {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("style_$id", "solid")
        return when (raw) {
            "blur" -> WidgetStyle.Blur
            "glass" -> WidgetStyle.Glass
            else -> WidgetStyle.Solid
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
            WeekWidgetReceiver::class.java to WidgetRange.Week,
            MonthWidgetReceiver::class.java to WidgetRange.Month,
            SquareWidgetReceiver::class.java to WidgetRange.Square,
        ).flatMap { (cls, range) ->
            manager.getAppWidgetIds(ComponentName(context, cls)).map { id -> id to range }
        }
        if (targets.isEmpty()) return
        // 几个小组件读的是同一份存档，解析一次就够。以前每个小组件各解析一遍，
        // 排闹钟再解析一遍，而这条路每次 onResume、每次课表变动都在主线程走。
        val snap = snapshot(context)
        targets.forEach { (id, range) -> update(context, manager, id, range, snap) }
        scheduleNextTick(context, snap)
    }

    /**
     * 系统给小组件的自动刷新最快也就半小时一次，"上课中 / 下一节"会一直挂着过期的状态。
     * 所以自己在当天实际有课的上下课点再叫醒一次；当天无课则排到明天 00:05。用非精确闹钟，不要额外权限。
     */
    fun scheduleNextTick(context: Context, snap: AppSnapshot = snapshot(context)) {
        ignoreRequestFailure {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return@ignoreRequestFailure
            val at = nextWidgetBoundaryMillis(snap, System.currentTimeMillis()) ?: return@ignoreRequestFailure
            val intent = Intent(context, WidgetTickReceiver::class.java)
                .setAction(ACTION_TICK)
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

    private fun widgetBitmapSize(context: Context, options: android.os.Bundle): Pair<Int, Int> {
        val density = context.resources.displayMetrics.density
        val fromSizes = widgetOptionSizes(options)?.filter { it.width > 0f && it.height > 0f }
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val widthDp = fromSizes?.maxOfOrNull { it.width }
            ?: listOf(maxW, minW).firstOrNull { it > 0 }?.toFloat()
            ?: 180f
        val heightDp = fromSizes?.maxOfOrNull { it.height }
            ?: listOf(maxH, minH).firstOrNull { it > 0 }?.toFloat()
            ?: 180f
        val width = (widthDp * density).roundToSize()
        val height = (heightDp * density).roundToSize()
        // RemoteViews 传位图有大小限制，平板上拉满的组件能到十几 MB，缩到能过的范围。
        val pixels = width.toLong() * height
        if (pixels <= MAX_WIDGET_PIXELS) return width to height
        val shrink = kotlin.math.sqrt(MAX_WIDGET_PIXELS.toDouble() / pixels)
        return (width * shrink).toInt().coerceAtLeast(160) to
            (height * shrink).toInt().coerceAtLeast(160)
    }

    @Suppress("DEPRECATION")
    private fun widgetOptionSizes(options: android.os.Bundle): List<SizeF>? {
        if (Build.VERSION.SDK_INT < 31) return null
        val raw = if (Build.VERSION.SDK_INT >= 33) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
        return raw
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
        val today = nowDateTime().date
        val week = resolvedCurrentWeek(snap.settings, today)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setHasAlpha(true)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val square = range == WidgetRange.Square
        val short = !square && height < dp(context, 210f)
        val radius = dp(context, if (square) 22f else if (short) 20f else 24f)
        drawChrome(canvas, width, height, radius, style, dark)
        val pad = dp(context, if (square) 16f else if (short) 12f else 16f)
        val frosted = style != WidgetStyle.Solid
        val title = when (range) {
            WidgetRange.Day -> "${today.monthNumber}月${today.dayOfMonth}日"
            // 开学前 drawWeek 画的是第 1 周（week 被夹到 1），标题写「本周」就和下面的日期对不上。
            WidgetRange.Week -> if (week >= 1) "第${week}周" else "第1周"
            WidgetRange.Month -> "${today.year}年${today.monthNumber}月"
            WidgetRange.Square -> ""
        }
        // 副标题只写事实：星期 / 日期范围 / 本月有课天数。以前的「点一天看课」点了其实只是打开应用。
        val weekdayLabel = "周${WeekdayNames[weekdayIndex(today) - 1]}"
        val subtitle = when {
            !snap.hasTimetable -> "打开青课登录后同步"
            range == WidgetRange.Day -> if (week >= 1) "$weekdayLabel · 第${week}周" else weekdayLabel
            range == WidgetRange.Week -> {
                val monday = mondayOfTeachingWeek(week.coerceAtLeast(1), snap.settings, today)
                val visibleDays = visibleTimetableDays(snap.settings.showWeekend)
                val endDay = monday.plus(DatePeriod(days = visibleDays.last - 1))
                "${monday.monthNumber}/${monday.dayOfMonth} – ${endDay.monthNumber}/${endDay.dayOfMonth}"
            }
            range == WidgetRange.Month -> {
                val first = LocalDate(today.year, today.monthNumber, 1)
                val days = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
                val busyDays = (0 until days).count { offset ->
                    snap.allSlots().forDate(first.plus(DatePeriod(days = offset)), snap.settings, today, snap.scheduleAdjust).isNotEmpty()
                }
                if (busyDays > 0) "本月 $busyDays 天有课" else "本月没有课"
            }
            else -> ""
        }
        val maxText = width - pad * 2
        val headerH: Float
        val accentDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent(dark) }
        if (square) {
            headerH = pad
        } else if (short) {
            val line = if (range == WidgetRange.Day && snap.hasTimetable) "$title · $subtitle" else title
            val titlePaint = paint(context, ink(dark), 13f, true, frosted)
            canvas.drawCircle(pad + dp(context, 3f), pad + dp(context, 11f), dp(context, 3f), accentDot)
            canvas.drawText(fitText(titlePaint, line, maxText - dp(context, 12f)), pad + dp(context, 12f), pad + dp(context, 16f), titlePaint)
            headerH = pad + dp(context, 24f)
        } else {
            val titlePaint = paint(context, ink(dark), 16f, true, frosted)
            val subPaint = paint(context, muted(dark), 11f, false, frosted)
            canvas.drawCircle(pad + dp(context, 3.5f), pad + dp(context, 13f), dp(context, 3.5f), accentDot)
            canvas.drawText(fitText(titlePaint, title, maxText - dp(context, 14f)), pad + dp(context, 14f), pad + dp(context, 18f), titlePaint)
            canvas.drawText(fitText(subPaint, subtitle, maxText), pad, pad + dp(context, 36f), subPaint)
            headerH = dp(context, 50f)
        }
        val content = RectF(pad, headerH, width - pad, height - pad)
        if (!snap.hasTimetable) {
            drawCentered(
                canvas,
                "还没有课表",
                content.centerX(),
                content.centerY(),
                paint(context, muted(dark), EMPTY_SP, false),
            )
            return bitmap
        }
        when (range) {
            WidgetRange.Day -> drawDay(canvas, content, snap, today, dark, context)
            WidgetRange.Week -> drawWeek(canvas, content, snap, today, week, dark, context)
            WidgetRange.Month -> drawMonth(canvas, content, snap, today, dark, context)
            WidgetRange.Square -> drawSquare(canvas, content, snap, today, dark, context)
        }
        return bitmap
    }

    private fun drawChrome(
        canvas: Canvas,
        width: Int,
        height: Int,
        radius: Float,
        look: WidgetStyle,
        dark: Boolean,
    ) {
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        when (look) {
            WidgetStyle.Solid -> {
                bg.color = if (dark) 0xFF1C1C1E.toInt() else 0xFFF7F8FA.toInt()
                canvas.drawRoundRect(rect, radius, radius, bg)
                val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, height * 0.35f,
                        if (dark) 0x14FFFFFF.toInt() else 0x66FFFFFF.toInt(),
                        0x00FFFFFF,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRoundRect(rect, radius, radius, sheen)
            }
            WidgetStyle.Blur -> {
                bg.color = if (dark) 0x66222224.toInt() else 0xB8F4F5F7.toInt()
                canvas.drawRoundRect(rect, radius, radius, bg)
                val frost = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (dark) 0x14FFFFFF.toInt() else 0x33FFFFFF.toInt()
                }
                canvas.drawRoundRect(rect, radius, radius, frost)
            }
            WidgetStyle.Glass -> {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (dark) 0x4028282A.toInt() else 0x38FFFFFF.toInt()
                }
                canvas.drawRoundRect(rect, radius, radius, fill)
                bg.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    if (dark) 0x3DFFFFFF.toInt() else 0x77FFFFFF.toInt(),
                    if (dark) 0x10212121.toInt() else 0x14FFFFFF.toInt(),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRoundRect(rect, radius, radius, bg)
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
                stroke.style = Paint.Style.STROKE
                stroke.strokeWidth = 1.6f
                stroke.color = if (dark) 0x55FFFFFF.toInt() else 0xAAFFFFFF.toInt()
                canvas.drawRoundRect(RectF(1.2f, 1.2f, width - 1.2f, height - 1.2f), radius, radius, stroke)
            }
        }
    }

    private fun drawSquare(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        context: Context,
    ) {
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val rawSlots = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust)
        val slots = if (hasClock) {
            rawSlots.sortedBy { widgetClockMinutes(school.periodStartOf(it.period)) ?: Int.MAX_VALUE }
        } else {
            rawSlots
        }
        if (slots.isEmpty()) {
            drawCentered(canvas, "今天没有课", box.centerX(), box.centerY(), paint(context, muted(dark), EMPTY_SP, false))
            return
        }
        val now = nowDateTime()
        val live = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks)
        } else {
            null
        }
        // 有作息、算不出下一节、今天的课又都有时间：说明已经上完了，别再挂早上第一节。
        if (hasClock && live == null && slots.all { school.clockKnown(it.period) }) {
            drawCentered(canvas, "今天的课上完了", box.centerX(), box.centerY(), paint(context, muted(dark), EMPTY_SP, false))
            return
        }
        val focus = live?.slot ?: slots.first()
        val side = minOf(box.width(), box.height())
        val large = side >= dp(context, 140f)
        val eyebrow = when {
            live?.inClass == true -> "上课中 · ${live.minutesToEnd.coerceAtLeast(1)}分"
            live != null -> "下一节 · ${live.minutesToStart.coerceAtLeast(1)}分"
            slots.size > 1 -> "今天 ${slots.size} 节"
            else -> "今天的课"
        }
        val nameSize = when {
            large -> 22f
            side >= dp(context, 100f) -> 17f
            else -> 14f
        }
        var y = box.top + dp(context, if (large) 16f else 12f)
        val eye = paint(context, accent(dark), if (large) 12f else 10f, true)
        canvas.drawText(fitText(eye, eyebrow, box.width()), box.left, y, eye)
        y += dp(context, if (large) 30f else 22f)
        val namePaint = paint(context, ink(dark), nameSize, true)
        wrapLines(namePaint, focus.courseName, box.width(), if (large) 2 else 1).forEach { line ->
            canvas.drawText(line, box.left, y, namePaint)
            y += namePaint.textSize * 1.28f
        }
        y += dp(context, 4f)
        val meta = paint(context, muted(dark), if (large) 13f else 11f, false)
        val clock = if (hasClock) school.clockRangeOf(focus.period).replace("-", "–") else ""
        val room = compactRoomName(focus.room, snap.settings.roomAliases)
        val detail = listOf(periodText(focus), clock, room).filter { it.isNotBlank() }
        detail.take(if (large) 3 else 2).forEach { line ->
            if (y > box.bottom) return@forEach
            canvas.drawText(fitText(meta, line, box.width()), box.left, y, meta)
            y += dp(context, if (large) 18f else 15f)
        }
    }

    private fun wrapLines(paint: Paint, text: String, maxWidth: Float, maxLines: Int): List<String> {
        if (maxLines <= 1 || paint.measureText(text) <= maxWidth) return listOf(fitText(paint, text, maxWidth))
        var cut = text.length
        while (cut > 1 && paint.measureText(text.take(cut)) > maxWidth) cut--
        return listOf(text.take(cut), fitText(paint, text.drop(cut), maxWidth))
    }

    private fun drawDay(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        dark: Boolean,
        context: Context,
    ) {
        val now = nowDateTime()
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val rawSlots = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust)
        val slots = if (hasClock) {
            rawSlots.sortedBy { widgetClockMinutes(school.periodStartOf(it.period)) ?: Int.MAX_VALUE }
        } else {
            rawSlots
        }
        if (slots.isEmpty()) {
            drawCentered(
                canvas,
                "今天没有课",
                box.centerX(),
                box.centerY(),
                paint(context, muted(dark), EMPTY_SP, false),
            )
            return
        }
        val live = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks)
        } else {
            null
        }
        val threeLine = box.height() / slots.size.coerceAtLeast(1) >= dp(context, 56f)
        val twoLine = box.height() / slots.size.coerceAtLeast(1) >= dp(context, 36f)
        val maxRows = when {
            threeLine -> 5
            twoLine -> 6
            else -> 8
        }
        val overflow = slots.size > maxRows && maxRows >= 2
        val shown = if (overflow) slots.take(maxRows - 1) else slots.take(maxRows)
        val totalRows = shown.size + if (overflow) 1 else 0
        val rowH = box.height() / totalRows
        val gap = dp(context, 3f)
        // 已经上完的课压淡，视线自然落到「上课中 / 下一节」上。
        // 有作息才判：算不出下一节且每节都有时间 = 今天全上完了；否则排在下一节前面的都算上完。
        val liveIndex = live?.let { l -> slots.indexOfFirst { sameLesson(l.slot, it) } } ?: -1
        val allDone = hasClock && live == null && slots.all { school.clockKnown(it.period) }
        val dayCorner = dp(context, snap.settings.resolvedCourseCornerRadius().coerceIn(6f, 14f))
        shown.forEachIndexed { index, slot ->
            val done = allDone || (liveIndex > 0 && index < liveIndex)
            val row = RectF(box.left, box.top + index * rowH + gap, box.right, box.top + (index + 1) * rowH - gap)
            if (row.height() < 8f) return@forEachIndexed
            val tint = courseColor(
                key = slot.courseId.ifBlank { slot.courseName },
                dark = dark,
                customHex = snap.settings.courseTintHex,
                courseColors = snap.settings.courseColors,
            )
            val nowClass = live?.inClass == true && sameLesson(live.slot, slot)
            val nextClass = live?.inClass == false && sameLesson(live.slot, slot)
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    nowClass -> accentWash(dark)
                    done -> fade(tint, if (dark) 0x44 else 0x66)
                    else -> fade(tint, if (dark) 0xAA else 0xCC)
                }
            }
            canvas.drawRoundRect(row, dayCorner, dayCorner, card)
            if (nowClass || nextClass) {
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = dp(context, 1.2f)
                    color = if (nowClass) accent(dark) else fade(accent(dark), 0x66)
                }
                canvas.drawRoundRect(row, dayCorner, dayCorner, ring)
            }
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    nowClass -> accent(dark)
                    done -> fade(tint, 0x88)
                    else -> tint
                }
            }
            canvas.drawRoundRect(
                RectF(row.left, row.top, row.left + dp(context, 4f), row.bottom),
                dayCorner,
                dayCorner,
                bar,
            )
            val textLeft = row.left + dp(context, 12f)
            val textW = row.width() - dp(context, 18f)
            val period = periodText(slot)
            val clock = if (hasClock) school.clockRangeOf(slot.period).replace("-", "–") else ""
            val room = snap.settings.roomAliases[slot.room.trim()]?.trim()?.takeIf { it.isNotBlank() } ?: slot.room
            val lightCellInk = !done && !nowClass && cellNeedsLightInk(card.color, dark)
            val nameColor = when {
                done -> muted(dark)
                nowClass -> ink(dark)
                lightCellInk -> if (dark) ink(true) else 0xFFF6F6F6.toInt()
                else -> if (!dark) ink(false) else 0xFF1A1A1A.toInt()
            }
            val metaColor = when {
                done -> fade(muted(dark), 0x66)
                nowClass -> muted(dark)
                lightCellInk -> if (dark) muted(true) else 0xCCF6F6F6.toInt()
                else -> if (!dark) muted(false) else 0x99303030.toInt()
            }
            val name = paint(context, nameColor, if (threeLine) 13f else 12f, true)
            val meta = paint(context, metaColor, 10f, false)
            val badge = if (nowClass) "上课中" else if (nextClass) "下一节" else ""
            val lightBadgeBg = nextClass && lightCellInk && !dark
            if (threeLine) {
                drawDayTitle(canvas, slot.courseName, badge, textLeft, row.top + row.height() * 0.30f, textW, name, context, dark, lightBadgeBg)
                canvas.drawText(
                    fitText(meta, listOf(period, clock).filter { it.isNotBlank() }.joinToString("  "), textW),
                    textLeft,
                    row.top + row.height() * 0.58f,
                    meta,
                )
                canvas.drawText(
                    fitText(meta, listOf(room, slot.teacher).filter { it.isNotBlank() }.joinToString(" · "), textW),
                    textLeft,
                    row.top + row.height() * 0.82f,
                    meta,
                )
            } else if (twoLine) {
                drawDayTitle(canvas, slot.courseName, badge, textLeft, row.top + row.height() * 0.38f, textW, name, context, dark, lightBadgeBg)
                canvas.drawText(
                    fitText(meta, listOf(period, clock, room).filter { it.isNotBlank() }.joinToString(" · "), textW),
                    textLeft,
                    row.top + row.height() * 0.74f,
                    meta,
                )
            } else {
                canvas.drawText(
                    fitText(name, listOf(period, slot.courseName).filter { it.isNotBlank() }.joinToString("  "), textW),
                    textLeft,
                    row.top + row.height() * 0.68f,
                    name,
                )
            }
        }
        if (overflow) {
            val moreRow = RectF(box.left, box.top + shown.size * rowH + gap, box.right, box.bottom - gap)
            val morePaint = paint(context, muted(dark), 10f, true)
            drawCentered(canvas, "还有 ${slots.size - shown.size} 节课 · 点开查看全部", moreRow.centerX(), moreRow.centerY(), morePaint)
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
        lightBadgeBg: Boolean = false,
    ) {
        if (badge.isBlank()) {
            canvas.drawText(fitText(name, course, maxWidth), left, baseline, name)
            return
        }
        val tag = paint(context, accent(dark), 9f, true)
        val tagW = tag.measureText(badge) + dp(context, 10f)
        val nameW = (maxWidth - tagW - dp(context, 6f)).coerceAtLeast(dp(context, 40f))
        canvas.drawText(fitText(name, course, nameW), left, baseline, name)
        val tagLeft = left + name.measureText(fitText(name, course, nameW)) + dp(context, 6f)
        val fm = tag.fontMetrics
        val pill = RectF(
            tagLeft,
            baseline + fm.ascent - dp(context, 1f),
            tagLeft + tagW,
            baseline + fm.descent + dp(context, 1f),
        )
        canvas.drawRoundRect(
            pill,
            dp(context, 8f),
            dp(context, 8f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (lightBadgeBg) 0xE6FFFFFF.toInt() else accentWash(dark) },
        )
        canvas.drawText(badge, tagLeft + dp(context, 5f), baseline, tag)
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
                while (j + 1 < cells.size && keys[j + 1] == keys[i]) j++
            }
            if (cells[i].isNotEmpty()) {
                runs += WidgetDayRun(startRow = i, span = j - i + 1, slots = cells[i])
            }
            i = j + 1
        }
        return runs
    }

    private fun drawWeek(
        canvas: Canvas,
        box: RectF,
        snap: AppSnapshot,
        today: LocalDate,
        week: Int,
        dark: Boolean,
        context: Context,
    ) {
        val periodBlocks = snap.resolved().periodBlocks
        val monday = mondayOfTeachingWeek(week.coerceAtLeast(1), snap.settings, today)
        val visibleDays = visibleTimetableDays(snap.settings.showWeekend)
        val byDay = visibleDays.map { day ->
            snap.allSlots().forDate(
                monday.plus(DatePeriod(days = day - 1)),
                snap.settings,
                today,
                snap.scheduleAdjust,
            )
        }
        val blocks = periodBlocks.filter { block ->
            byDay.any { day -> day.any { it.occupiesBlock(block) } }
        }.ifEmpty { periodBlocks.take(6) }
        val cols = 1 + visibleDays.count()
        val rows = 1 + blocks.size
        val cw = box.width() / cols
        val rh = box.height() / rows
        val head = paint(context, muted(dark), 10f, true)
        val dayPaint = paint(context, muted(dark), 9f, false)
        val mark = paint(context, muted(dark), 8f, true)
        val label = paint(context, muted(dark), 9f, false)
        val todayIndex = visibleDays.firstOrNull { monday.plus(DatePeriod(days = it - 1)) == today }
        if (todayIndex != null) {
            val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentWash(dark) }
            val x0 = box.left + todayIndex * cw
            canvas.drawRoundRect(RectF(x0, box.top, x0 + cw, box.bottom), dp(context, 10f), dp(context, 10f), wash)
        }
        WeekdayNames.take(visibleDays.last).forEachIndexed { i, name ->
            val date = monday.plus(DatePeriod(days = i))
            val cx = box.left + (i + 1) * cw + cw / 2f
            val todayCol = date == today
            head.color = if (todayCol) accent(dark) else muted(dark)
            dayPaint.color = if (todayCol) accent(dark) else muted(dark)
            drawCentered(canvas, name, cx, box.top + rh * 0.28f, head)
            drawCentered(canvas, weekDateLabel(date, monday), cx, box.top + rh * 0.58f, dayPaint)
            val holiday = snap.holidays.lookup(date)
            val adjust = adjustDayLabel(date, snap.settings, snap.scheduleAdjust, today)
            if (holiday != null) {
                mark.color = if (holiday.off) accent(dark) else warning(dark)
                drawCentered(canvas, if (holiday.off) "休" else "班", cx, box.top + rh * 0.84f, mark)
            } else if (adjust.isNotBlank()) {
                val isOff = adjust == "放假"
                mark.color = if (isOff) accent(dark) else warning(dark)
                drawCentered(canvas, if (isOff) "假" else "调", cx, box.top + rh * 0.84f, mark)
            }
        }
        val twoLine = rh >= dp(context, 30f)
        blocks.forEachIndexed { row, block ->
            val y0 = box.top + (row + 1) * rh
            drawCentered(
                canvas,
                fitText(label, block.label, cw - 4f),
                box.left + cw / 2f,
                y0 + rh / 2f,
                label,
            )
        }
        val inset = dp(context, 1.5f)
        val cellCorner = dp(context, (snap.settings.resolvedCourseCornerRadius() - 1f).coerceIn(4f, 12f))
        for (day in visibleDays) {
            val x0 = box.left + day * cw + inset
            for (run in widgetRunsForDay(byDay[day - 1], blocks)) {
                val cell = run.slots.firstOrNull() ?: continue
                val y0 = box.top + (run.startRow + 1) * rh + inset
                val y1 = box.top + (run.startRow + run.span + 1) * rh - inset
                val cellRect = RectF(x0, y0, x0 + cw - inset * 2, y1)
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = courseColor(
                        key = cell.courseId.ifBlank { cell.courseName },
                        dark = dark,
                        customHex = snap.settings.courseTintHex,
                        courseColors = snap.settings.courseColors,
                    )
                }
                canvas.drawRoundRect(cellRect, cellCorner, cellCorner, fill)
                val lightInk = cellNeedsLightInk(fill.color, dark)
                val fg = paint(context, if (lightInk) 0xFFF6F6F6.toInt() else 0xFF1A1A1A.toInt(), if (twoLine) 9f else 8f, true)
                val alias = shortCourseName(cell.courseName, if (twoLine) 5 else 4, snap.settings.courseAliases, cell.courseId)
                val room = compactRoomName(cell.room, snap.settings.roomAliases)
                val showRoom = (twoLine || run.span > 1) && room.isNotBlank()
                if (showRoom) {
                    val roomPaint = paint(context, if (lightInk) 0xCCF6F6F6.toInt() else 0x991A1A1A.toInt(), 8f, false)
                    drawCentered(canvas, fitText(fg, alias, cellRect.width() - 6f), cellRect.centerX(), cellRect.centerY() - dp(context, 5f), fg)
                    drawCentered(canvas, fitText(roomPaint, room, cellRect.width() - 6f), cellRect.centerX(), cellRect.centerY() + dp(context, 7f), roomPaint)
                } else {
                    drawCentered(canvas, fitText(fg, alias, cellRect.width() - 6f), cellRect.centerX(), cellRect.centerY(), fg)
                }
                val more = run.slots.distinctBy { it.courseId.ifBlank { it.courseName } }.size - 1
                if (more > 0) {
                    val badgePaint = paint(context, fg.color, 7.5f, true)
                    val badgeText = "+$more"
                    val bw = badgePaint.measureText(badgeText) + dp(context, 5f)
                    val bh = dp(context, 11f)
                    val badgeRect = RectF(cellRect.right - bw - dp(context, 2f), cellRect.top + dp(context, 2f), cellRect.right - dp(context, 2f), cellRect.top + dp(context, 2f) + bh)
                    canvas.drawRoundRect(badgeRect, dp(context, 5f), dp(context, 5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fade(fg.color, 0x28) })
                    drawCentered(canvas, badgeText, badgeRect.centerX(), badgeRect.centerY(), badgePaint)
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
            color = fade(muted(dark), 0x33)
            strokeWidth = 1f
        }
        canvas.drawLine(box.left, box.top + rh - 2f, box.right, box.top + rh - 2f, line)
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
                // 今天用实心圆圈住日期数字，和系统日历一致；以前是一块竖长圆角矩形，中心偏离数字。
                val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent(dark) }
                val r = (rh.coerceAtMost(cw) * 0.30f).coerceAtMost(dp(context, 13f))
                canvas.drawCircle(cx, y + rh * 0.36f, r, mark)
            }
            val dayPaint = paint(
                context,
                when {
                    isToday -> 0xFFFFFFFF.toInt()
                    !inMonth -> fade(ink(dark), 0x4D)
                    else -> ink(dark)
                },
                11f,
                isToday,
            )
            drawCentered(canvas, date.dayOfMonth.toString(), cx, y + rh * 0.36f, dayPaint)
            if (inMonth) {
                val dots = snap.allSlots().forDate(date, snap.settings, today, snap.scheduleAdjust)
                    .map {
                        courseColor(
                            key = it.courseId.ifBlank { it.courseName },
                            dark = dark,
                            customHex = snap.settings.courseTintHex,
                            courseColors = snap.settings.courseColors,
                        )
                    }
                    .distinct()
                    .take(3)
                // 半径按 dp 算：以前写的是像素，高分屏上几乎看不见；浅色粉彩再压暗一点才分得清。
                val step = dp(context, 6f)
                val span = (dots.size - 1) * step
                dots.forEachIndexed { di, color ->
                    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = if (dark) color else darken(color) }
                    canvas.drawCircle(cx - span / 2f + di * step, y + rh * 0.74f, dp(context, 2.2f), dot)
                }
            }
        }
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

    private val lightHexToDarkInt = mapOf(
        "DCE9FF" to 0xFF2B4570.toInt(),
        "D8F3E4" to 0xFF2A5340.toInt(),
        "FFE6CC" to 0xFF6A4A28.toInt(),
        "EADBFF" to 0xFF4A3868.toInt(),
        "FFD9D6" to 0xFF6A3836.toInt(),
        "D4F1F6" to 0xFF2A5358.toInt(),
        "DDE1FF" to 0xFF3A4070.toInt(),
        "FFF1C7" to 0xFF6A5A28.toInt(),
        "FFDCEA" to 0xFF6A3A50.toInt(),
        "D8F0D4" to 0xFF3A5336.toInt(),
    )

    /** 与应用内 TimetableScreen 保持一致的 10 色调色板，并同步全局底色与单课自定义配色。 */
    private fun courseColor(
        key: String,
        dark: Boolean,
        customHex: String = "",
        courseColors: Map<String, String> = emptyMap(),
    ): Int {
        if (customHex.isNotBlank()) {
            parseHexColorInt(customHex)?.let { return it }
        }
        val perCourse = courseColors[key]?.trim().orEmpty()
        if (perCourse.isNotBlank()) {
            val norm = perCourse.removePrefix("#").uppercase()
            if (dark) {
                lightHexToDarkInt[norm]?.let { return it }
                parseHexColorInt(perCourse)?.let { return darken(it) }
            } else {
                parseHexColorInt(perCourse)?.let { return it }
            }
        }
        val light = intArrayOf(
            0xFFDCE9FF.toInt(), 0xFFD8F3E4.toInt(), 0xFFFFE6CC.toInt(), 0xFFEADBFF.toInt(), 0xFFFFD9D6.toInt(),
            0xFFD4F1F6.toInt(), 0xFFDDE1FF.toInt(), 0xFFFFF1C7.toInt(), 0xFFFFDCEA.toInt(), 0xFFD8F0D4.toInt(),
        )
        val night = intArrayOf(
            0xFF2B4570.toInt(), 0xFF2A5340.toInt(), 0xFF6A4A28.toInt(), 0xFF4A3868.toInt(), 0xFF6A3836.toInt(),
            0xFF2A5358.toInt(), 0xFF3A4070.toInt(), 0xFF6A5A28.toInt(), 0xFF6A3A50.toInt(), 0xFF3A5336.toInt(),
        )
        val hash = key.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
        return (if (dark) night else light)[hash % 10]
    }

    private fun sameLesson(left: LessonSlot, right: LessonSlot): Boolean =
        left.period == right.period &&
            (left.courseId.isNotBlank() && left.courseId == right.courseId || left.courseName == right.courseName)

    private fun periodText(slot: LessonSlot): String =
        cn.lazzyy.qingke.data.periodText(slot.period, slot.periodLabel)

    private fun ink(dark: Boolean): Int = if (dark) 0xFFF4F4F5.toInt() else 0xFF1A1A1A.toInt()

    private fun muted(dark: Boolean): Int = if (dark) 0x99F4F4F5.toInt() else 0x99303030.toInt()

    /** 与应用主题 primary 一致：浅色 #3482FF，深色提亮到 #5B9DFF。 */
    private fun accent(dark: Boolean): Int = if (dark) 0xFF5B9DFF.toInt() else 0xFF3482FF.toInt()

    /** 与 Design.kt 的 Tone.warning 同色（调休「班」）。 */
    private fun warning(dark: Boolean): Int = if (dark) 0xFFFFB454.toInt() else 0xFFD9822B.toInt()

    private fun accentWash(dark: Boolean): Int = if (dark) 0x335B9DFF else 0x1F3482FF

    /** 浅色粉彩压暗约 30%，做月历小圆点时才看得清。 */
    private fun darken(color: Int): Int {
        val r = ((color shr 16) and 0xFF) * 7 / 10
        val g = ((color shr 8) and 0xFF) * 7 / 10
        val b = (color and 0xFF) * 7 / 10
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun fade(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun paint(
        context: Context,
        color: Int,
        sp: Float,
        bold: Boolean,
        shadow: Boolean = false,
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics)
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.create("sans-serif", Typeface.NORMAL)
        isFakeBoldText = false
        if (shadow) setShadowLayer(2.4f, 0f, 0.8f, 0x4D000000)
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
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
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
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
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

class WeekWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Week
}

class MonthWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Month
}

class SquareWidgetReceiver : QingkeWidgetReceiver() {
    override val range = WidgetRange.Square
}
