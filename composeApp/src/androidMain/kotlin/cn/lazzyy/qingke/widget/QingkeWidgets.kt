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
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.MainActivity
import cn.lazzyy.qingke.data.AppSettings
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.LessonSlot
import cn.lazzyy.qingke.data.LiveLesson
import cn.lazzyy.qingke.data.PeriodBlock
import cn.lazzyy.qingke.data.ResolvedSchool
import cn.lazzyy.qingke.data.THEME_DARK
import cn.lazzyy.qingke.data.THEME_LIGHT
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
import cn.lazzyy.qingke.data.resolvedThemeMode
import cn.lazzyy.qingke.data.shortCourseName
import cn.lazzyy.qingke.data.visibleTimetableDays
import cn.lazzyy.qingke.data.weekDateLabel
import cn.lazzyy.qingke.data.weekdayIndex
import cn.lazzyy.qingke.shared.R
import cn.lazzyy.qingke.ui.components.assignTimetableCourseSwatches
import java.util.Locale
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

/** 统一按逻辑 dp × pxPerDp 渲染，彻底消除缩图或系统大字体导致的拉伸与溢出。 */
private class RenderMetrics(
    val spec: WidgetBitmapSpec,
    val textScale: Float,
    val dark: Boolean,
    val style: WidgetStyle,
    val palette: WidgetPalette,
    val isXiaomi: Boolean,
) {
    val widthPx: Int get() = spec.widthPx
    val heightPx: Int get() = spec.heightPx
    val widthDp: Float get() = spec.widthDp
    val heightDp: Float get() = spec.heightDp
    val sizeDp: WidgetSizeDp get() = WidgetSizeDp(spec.widthDp, spec.heightDp)

    fun px(dp: Float): Float = dp * spec.pxPerDp
    fun textPx(dp: Float): Float = dp * spec.pxPerDp * textScale

    fun paint(
        color: Int,
        sizeDp: Float,
        bold: Boolean = false,
        shadow: Boolean = false,
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.color = color
        textSize = textPx(sizeDp)
        typeface = if (bold) {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        } else {
            Typeface.create("sans-serif", Typeface.NORMAL)
        }
        isFakeBoldText = false
        if (shadow) setShadowLayer(px(1.2f), 0f, px(0.5f), 0x44000000)
    }
}

/**
 * 青课桌面小组件渲染引擎（融合 SleepDown-Schedule 与 NexioSchedule 响应式布局实践）：
 * - API 31+ 按宿主下发的候选 `SizeF` 分别渲染并通过 `RemoteViews(Map<SizeF, RemoteViews>)` 精准匹配，杜绝拉伸变形；
 * - 1×1 / 2×1 / 2×2 一格课表：微格专注当前/下节课，课程名自动多行换排 + 渐进缩字以尽量完整展示，2×2 配底部余课彩色圆点；
 * - 今日课表（2×2 ~ 4×4）：窄尺寸防挤压（单课聚焦 / 舒适双卡，不塞挤占宽度的行内胶囊），宽尺寸自动单列 / 2 列网格并标注 +N 溢出；
 * - 今明双栏（4×2 ~ 4×4）：今日只显未结束课程，每列严守舒适行高并以卡片染色表示上课中，全宽完整展示课程名；
 * - 本周课表（4×2 ~ 4×4）：短高自动按当前节次窗口裁剪，杜绝行高压扁与字溢出。
 */
object QingkeWidgets {
    private const val PREFS = "qingke_widgets"

    private val isXiaomi: Boolean by lazy {
        val brands = setOf("xiaomi", "redmi", "poco")
        Build.BRAND.lowercase(Locale.ROOT) in brands || Build.MANUFACTURER.lowercase(Locale.ROOT) in brands
    }

    // 与应用内 CoursePalette 一致的 10 色感知色环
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

    fun hasAnyWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(
            DayWidgetReceiver::class.java,
            TodayTomorrowWidgetReceiver::class.java,
            WeekWidgetReceiver::class.java,
            MonthWidgetReceiver::class.java,
            SquareWidgetReceiver::class.java,
        ).any { cls -> manager.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty() }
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
        if (targets.isEmpty()) {
            cancelNextTick(context)
            return
        }
        val snap = snapshot(context)
        targets.forEach { (id, range) -> update(context, manager, id, range, snap) }
        scheduleNextTick(context, snap)
    }

    fun cancelNextTick(context: Context) {
        ignoreRequestFailure {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return@ignoreRequestFailure
            val intent = Intent(context, WidgetTickReceiver::class.java).setAction(ACTION_TICK)
            val pending = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return@ignoreRequestFailure
            alarms.cancel(pending)
            pending.cancel()
        }
    }

    fun scheduleNextTick(context: Context, snap: AppSnapshot = snapshot(context)) {
        ignoreRequestFailure {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return@ignoreRequestFailure
            val at = nextWidgetBoundaryMillis(snap, System.currentTimeMillis())
            if (at == null) {
                cancelNextTick(context)
                return@ignoreRequestFailure
            }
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
        val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull() ?: Bundle.EMPTY
        val sizes = candidateSizes(options, range)
        val style = styleOf(context, id)
        val density = context.resources.displayMetrics.density
        val built = sizes.map { size ->
            val spec = WidgetLayoutEngine.computeBitmapSpec(
                size = size,
                density = density,
                variantCount = sizes.size,
            )
            val bitmap = render(context, range, style, spec, snap)
            size to buildRemoteViews(context, id, bitmap)
        }
        val responsive = wrapResponsiveViews(built)
        manager.updateAppWidget(id, responsive)
    }

    /** 供配置页按真实 dp 尺寸实时预览小组件外观。 */
    internal fun renderPreviewDp(
        context: Context,
        range: WidgetRange,
        style: WidgetStyle,
        widthDp: Float,
        heightDp: Float,
        snap: AppSnapshot = snapshot(context),
        darkOverride: Boolean? = null,
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceIn(1f, 3f)
        val spec = WidgetLayoutEngine.computeBitmapSpec(
            size = WidgetSizeDp(widthDp, heightDp),
            density = density,
            variantCount = 1,
            totalPixelBudget = 480_000L,
        )
        return render(context, range, style, spec, snap, darkOverride)
    }

    private fun buildRemoteViews(context: Context, id: Int, bitmap: Bitmap): RemoteViews {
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
        return views
    }

    @Suppress("DEPRECATION")
    private fun wrapResponsiveViews(views: List<Pair<WidgetSizeDp, RemoteViews>>): RemoteViews = when {
        views.size <= 1 -> views.first().second
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(
            views.associate { (size, remote) -> SizeF(size.widthDp, size.heightDp) to remote },
        )
        else -> RemoteViews(views[1].second, views[0].second)
    }

    private fun candidateSizes(options: Bundle, range: WidgetRange): List<WidgetSizeDp> {
        val fallback = when (range) {
            WidgetRange.Square -> WidgetSizeDp(74f, 74f)
            WidgetRange.Day -> WidgetSizeDp(160f, 160f)
            WidgetRange.TodayTomorrow -> WidgetSizeDp(320f, 160f)
            WidgetRange.Week -> WidgetSizeDp(320f, 240f)
            WidgetRange.Month -> WidgetSizeDp(320f, 320f)
        }
        val minAllowed = if (range == WidgetRange.Square) 40f else 80f
        val optionSizes = widgetOptionSizes(options)
            ?.map { WidgetSizeDp(it.width, it.height) }
            .orEmpty()
        return WidgetLayoutEngine.resolveCandidateSizes(
            optionSizes = optionSizes,
            minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
            maxWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            maxHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            fallback = fallback,
            minAllowedDp = minAllowed,
        )
    }

    @Suppress("DEPRECATION")
    private fun widgetOptionSizes(options: Bundle): List<SizeF>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
    }

    internal fun snapshot(context: Context): AppSnapshot = readSnapshotStore() ?: AppSnapshot()

    internal fun resolveWidgetDark(context: Context, settings: AppSettings): Boolean {
        val systemDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        return when (settings.resolvedThemeMode()) {
            THEME_LIGHT -> false
            THEME_DARK -> true
            else -> systemDark
        }
    }

    private fun render(
        context: Context,
        range: WidgetRange,
        style: WidgetStyle,
        spec: WidgetBitmapSpec,
        snap: AppSnapshot,
        darkOverride: Boolean? = null,
    ): Bitmap {
        val dark = darkOverride ?: resolveWidgetDark(context, snap.settings)
        val palette = resolvePalette(context, dark, snap.settings.useMonet)
        val textScale = WidgetLayoutEngine.textScaleFor(context.resources.configuration.fontScale)
        val m = RenderMetrics(
            spec = spec,
            textScale = textScale,
            dark = dark,
            style = style,
            palette = palette,
            isXiaomi = isXiaomi,
        )
        val today = nowDateTime().date
        val week = resolvedCurrentWeek(snap.settings, today)
        val bitmap = Bitmap.createBitmap(m.widthPx, m.heightPx, Bitmap.Config.ARGB_8888)
        bitmap.setHasAlpha(true)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)

        val microTile = range == WidgetRange.Square &&
            WidgetLayoutEngine.resolveSquareMode(m.sizeDp) != SquareWidgetMode.Focus2x2
        val radiusDp = when {
            microTile -> minOf(m.widthDp, m.heightDp) * 0.24f
            m.isXiaomi -> 24f
            else -> 22f
        }.coerceIn(14f, 26f)
        drawChrome(canvas, m, m.px(radiusDp))

        val swatchMap = assignTimetableCourseSwatches(
            slots = snap.allSlots(),
            blocks = snap.resolved().periodBlocks,
            courseColors = snap.settings.courseColors,
        )

        when (range) {
            WidgetRange.Square -> drawSquare(canvas, m, snap, today, week, swatchMap)
            WidgetRange.Day -> drawDay(canvas, m, snap, today, week, swatchMap)
            WidgetRange.TodayTomorrow -> drawTodayTomorrow(canvas, m, snap, today, swatchMap)
            WidgetRange.Week -> drawWeek(canvas, m, snap, today, week, swatchMap)
            WidgetRange.Month -> drawMonth(canvas, m, snap, today, swatchMap)
        }
        return bitmap
    }

    private fun resolvePalette(context: Context, dark: Boolean, useMonet: Boolean): WidgetPalette {
        if (useMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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

    private fun drawChrome(canvas: Canvas, m: RenderMetrics, radius: Float) {
        val rect = RectF(0f, 0f, m.widthPx.toFloat(), m.heightPx.toFloat())
        val inset = m.px(0.75f)
        val strokeRect = RectF(inset, inset, m.widthPx - inset, m.heightPx - inset)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        when (m.style) {
            WidgetStyle.Solid -> {
                bg.color = m.palette.solidBg
                canvas.drawRoundRect(rect, radius, radius, bg)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = m.px(0.8f)
                    color = if (m.dark) 0x1AFFFFFF else 0x14000000
                }
                canvas.drawRoundRect(strokeRect, radius - inset, radius - inset, border)
            }
            WidgetStyle.Blur -> {
                bg.color = m.palette.blurBg
                canvas.drawRoundRect(rect, radius, radius, bg)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = m.px(0.9f)
                    color = if (m.dark) 0x28FFFFFF else 0xB8FFFFFF.toInt()
                }
                canvas.drawRoundRect(strokeRect, radius - inset, radius - inset, border)
            }
            WidgetStyle.Glass -> {
                bg.color = m.palette.glassBg
                canvas.drawRoundRect(rect, radius, radius, bg)
                drawGlassEdgeHighlight(canvas, m, strokeRect, radius - inset)
            }
        }
    }

    private fun drawGlassEdgeHighlight(canvas: Canvas, m: RenderMetrics, region: RectF, radius: Float) {
        val strokeWidth = m.px(1.0f)
        val baseAlpha = if (m.dark) 64 else 110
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

        drawEdgeBand(top = true, peakAlpha = if (m.dark) 148 else 210)
        drawEdgeBand(top = false, peakAlpha = if (m.dark) 86 else 130)
    }

    private fun drawSubCard(
        canvas: Canvas,
        m: RenderMetrics,
        rect: RectF,
        corner: Float,
        highlighted: Boolean = false,
        dimmed: Boolean = false,
        tintColor: Int? = null,
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = when {
            highlighted -> fade(m.palette.accent, if (m.dark) 0x30 else 0x1E)
            tintColor != null -> fade(
                tintColor,
                when {
                    dimmed -> if (m.dark) 0x14 else 0x10
                    m.style == WidgetStyle.Glass -> if (m.dark) 0x26 else 0x20
                    else -> if (m.dark) 0x1F else 0x16
                },
            )
            m.style == WidgetStyle.Glass -> when {
                dimmed -> if (m.dark) 0x14FFFFFF else 0x36FFFFFF
                else -> if (m.dark) 0x22FFFFFF else 0x62FFFFFF
            }
            m.style == WidgetStyle.Blur -> when {
                dimmed -> if (m.dark) 0x10FFFFFF else 0x48FFFFFF
                else -> if (m.dark) 0x1AFFFFFF else 0xA8FFFFFF.toInt()
            }
            else -> if (dimmed) m.palette.solidSubCardDim else m.palette.solidSubCard
        }
        canvas.drawRoundRect(rect, corner, corner, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = m.px(if (highlighted) 1.0f else 0.65f)
            color = when {
                highlighted -> fade(m.palette.accent, if (m.dark) 0xA6 else 0x70)
                tintColor != null -> fade(tintColor, if (m.dark) 0x38 else 0x2A)
                m.style == WidgetStyle.Glass -> if (m.dark) 0x2EFFFFFF else 0x80FFFFFF.toInt()
                else -> if (m.dark) 0x12FFFFFF else 0x0F000000
            }
        }
        canvas.drawRoundRect(rect, corner, corner, stroke)
    }

    private fun drawFloatingColorBar(
        canvas: Canvas,
        m: RenderMetrics,
        x: Float,
        top: Float,
        bottom: Float,
        color: Int,
        widthDp: Float = 3.4f,
    ) {
        val barW = m.px(widthDp)
        val rect = RectF(x, top, x + barW, bottom)
        if (rect.height() <= 2f) return
        canvas.drawRoundRect(rect, barW / 2f, barW / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawEmptyState(
        canvas: Canvas,
        m: RenderMetrics,
        box: RectF,
        title: String,
        subtitle: String,
        compact: Boolean = false,
    ) {
        val saved = canvas.save()
        canvas.clipRect(box)
        val mainSize = if (compact) 11f else 13f
        val subSize = if (compact) 8.8f else 10.5f
        val mainPaint = m.paint(ink(m.dark), mainSize, bold = true)
        val subPaint = m.paint(muted(m.dark), subSize, bold = false)
        if (subtitle.isBlank() || box.height() < m.px(34f)) {
            drawFittedBlock(
                canvas = canvas,
                m = m,
                text = title,
                color = ink(m.dark),
                bold = true,
                rect = box,
                maxLines = 2,
                preferredDp = mainSize,
                minDp = 8.5f,
                centeredH = true,
                centeredV = true,
            )
        } else {
            val titleTop = box.centerY() - m.px(if (compact) 12f else 15f)
            drawCentered(canvas, fitText(mainPaint, title, box.width()), box.centerX(), titleTop + m.px(6f), mainPaint)
            val subRect = RectF(box.left, titleTop + m.px(15f), box.right, box.bottom)
            drawFittedBlock(
                canvas = canvas,
                m = m,
                text = subtitle,
                color = muted(m.dark),
                bold = false,
                rect = subRect,
                maxLines = 2,
                preferredDp = subSize,
                minDp = 8.2f,
                centeredH = true,
                centeredV = false,
            )
        }
        canvas.restoreToCount(saved)
    }

    /**
     * 一格课表（支持 1×1、2×1、2×2）：
     * - 1×1 微格：超紧内边距 + 顶部状态点/时间 + 居中 2~3 行自适应完整课程名 + 底部教室与进度细条；
     * - 2×1 横条：色条 + 完整课程名 + 时间地点；
     * - 2×2 聚焦（参考 Nexio 2×2）：单课大卡片完整呈现课程名/时间/地点/进度条，底部列出剩余课程彩色圆点，多课零挤压。
     */
    private fun drawSquare(
        canvas: Canvas,
        m: RenderMetrics,
        snap: AppSnapshot,
        today: LocalDate,
        week: Int,
        swatchMap: Map<String, Int>,
    ) {
        val mode = WidgetLayoutEngine.resolveSquareMode(m.sizeDp)
        val pad = m.px(
            when (mode) {
                SquareWidgetMode.Micro1x1 -> 6.5f
                SquareWidgetMode.Strip2x1 -> 8.5f
                SquareWidgetMode.Focus2x2 -> 11f
            },
        )
        val box = RectF(pad, pad, m.widthPx - pad, m.heightPx - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, m, box, "无课表", if (mode == SquareWidgetMode.Micro1x1) "" else "打开青课同步", compact = mode == SquareWidgetMode.Micro1x1)
            return
        }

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
        val doneSet = finishedClockedSlots(slots, school, nowMinutes)
        val remaining = slots.filterNot { it in doneSet }
        val allDone = hasClock && slots.isNotEmpty() && remaining.isEmpty() && live == null

        if (slots.isEmpty() || allDone) {
            val tomorrowHint = tomorrowFirstPreview(snap, today)
            val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()
            val title = when {
                mode == SquareWidgetMode.Micro1x1 && slots.isEmpty() -> "今日无课"
                mode == SquareWidgetMode.Micro1x1 -> "今日已结"
                slots.isEmpty() -> "今天没有课"
                else -> "今日已结课"
            }
            val sub = if (mode == SquareWidgetMode.Micro1x1) {
                tomorrowFirstShort(snap, today).ifBlank { holidayHint }
            } else {
                tomorrowHint.ifBlank { holidayHint.ifBlank { "好好休息吧～" } }
            }
            drawEmptyState(canvas, m, box, title, sub, compact = mode == SquareWidgetMode.Micro1x1)
            return
        }

        val focus = live?.slot ?: remaining.first()
        val courseName = displayCourseName(focus, snap.settings.courseAliases)
        val accentColor = courseAccent(focus, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
        val startClock = if (hasClock && school.clockKnown(focus.period)) school.periodStartOf(focus.period).trim() else ""
        val clockRange = (if (hasClock && school.clockKnown(focus.period)) school.clockRangeOf(focus.period).replace("-", "–") else "")
            .ifBlank { periodText(focus) }
        val room = compactRoomName(focus.room, snap.settings.roomAliases)
        val progress = if (live?.inClass == true) classProgress(school, focus, nowMinutes) else null

        when (mode) {
            SquareWidgetMode.Micro1x1 -> {
                val topH = m.px(12f)
                val dotR = m.px(2.4f)
                val dotColor = if (live?.inClass == true) m.palette.accent else accentColor
                canvas.drawCircle(box.left + dotR, box.top + topH * 0.5f, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })

                val topStatus = when {
                    live?.inClass == true -> "剩${live.minutesToEnd.coerceAtLeast(1)}分"
                    live != null && live.minutesToStart <= 90 -> "${live.minutesToStart.coerceAtLeast(1)}分后"
                    startClock.isNotBlank() -> startClock
                    else -> periodText(focus)
                }
                val topPaint = m.paint(dotColor, 8.8f, bold = true)
                val countBadge = if (remaining.size > 1) "${remaining.size}节" else ""
                val countPaint = m.paint(muted(m.dark), 7.8f, bold = false)
                val countW = if (countBadge.isNotBlank()) countPaint.measureText(countBadge) + m.px(2f) else 0f
                val statusLeft = box.left + dotR * 2f + m.px(3.5f)
                val statusMaxW = (box.right - statusLeft - countW).coerceAtLeast(m.px(18f))
                val topBase = centeredBaseline(box.top, box.top + topH, topPaint)
                canvas.drawText(fitText(topPaint, topStatus, statusMaxW), statusLeft, topBase, topPaint)
                if (countBadge.isNotBlank() && box.width() >= m.px(50f)) {
                    canvas.drawText(countBadge, box.right - countPaint.measureText(countBadge), topBase, countPaint)
                }

                val barH = if (progress != null) m.px(2.5f) else 0f
                val showRoom = room.isNotBlank() && box.height() >= m.px(48f)
                val bottomH = (if (showRoom) m.px(11f) else 0f) + (if (progress != null) barH + m.px(2f) else 0f)
                val nameRect = RectF(
                    box.left,
                    box.top + topH + m.px(2f),
                    box.right,
                    (box.bottom - bottomH - m.px(1.5f)).coerceAtLeast(box.top + topH + m.px(14f)),
                )
                drawFittedBlock(
                    canvas = canvas,
                    m = m,
                    text = courseName,
                    color = ink(m.dark),
                    bold = true,
                    rect = nameRect,
                    maxLines = 3,
                    preferredDp = 11.5f,
                    minDp = 8.2f,
                    centeredH = false,
                    centeredV = true,
                )

                if (showRoom) {
                    val roomPaint = m.paint(muted(m.dark), 8.2f, bold = false)
                    val roomBottom = box.bottom - (if (progress != null) barH + m.px(2.5f) else 0f)
                    val roomBase = centeredBaseline(roomBottom - m.px(10.5f), roomBottom, roomPaint)
                    canvas.drawText(fitText(roomPaint, room, box.width()), box.left, roomBase, roomPaint)
                }
                if (progress != null) {
                    drawProgressHairline(canvas, m, RectF(box.left, box.bottom - barH, box.right, box.bottom), progress)
                }
            }

            SquareWidgetMode.Strip2x1 -> {
                val barInset = m.px(4f)
                drawFloatingColorBar(canvas, m, box.left, box.top + barInset, box.bottom - barInset, accentColor, 3.4f)
                val textLeft = box.left + m.px(9f)
                val showPill = m.widthDp >= 165f
                val statusText = when {
                    live?.inClass == true -> "剩${live.minutesToEnd.coerceAtLeast(1)}分"
                    live != null && live.minutesToStart <= 90 -> "${live.minutesToStart.coerceAtLeast(1)}分后"
                    remaining.size > 1 -> "剩${remaining.size}节"
                    else -> ""
                }
                val pillReserved = if (showPill && statusText.isNotBlank()) m.px(44f) else 0f
                val bottomH = m.px(13f)
                val titleRect = RectF(
                    textLeft,
                    box.top,
                    (box.right - pillReserved).coerceAtLeast(textLeft + m.px(40f)),
                    (box.bottom - bottomH - m.px(2f)).coerceAtLeast(box.top + m.px(16f)),
                )
                drawFittedBlock(
                    canvas = canvas,
                    m = m,
                    text = courseName,
                    color = ink(m.dark),
                    bold = true,
                    rect = titleRect,
                    maxLines = 2,
                    preferredDp = 12.8f,
                    minDp = 9.5f,
                    centeredH = false,
                    centeredV = true,
                )
                if (showPill && statusText.isNotBlank()) {
                    val tagPaint = m.paint(if (live?.inClass == true) m.palette.accent else accentColor, 9f, bold = true)
                    val pillW = (tagPaint.measureText(statusText) + m.px(10f)).coerceAtMost(m.px(48f))
                    val pillH = m.px(16f)
                    val pillRect = RectF(box.right - pillW, box.top + m.px(1f), box.right, box.top + m.px(1f) + pillH)
                    canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fade(tagPaint.color, if (m.dark) 0x2E else 0x1E)
                    })
                    drawCentered(canvas, fitText(tagPaint, statusText, pillW - m.px(6f)), pillRect.centerX(), pillRect.centerY(), tagPaint)
                }
                val metaLine = listOf(clockRange, room).filter { it.isNotBlank() }.joinToString(" · ")
                val metaPaint = m.paint(muted(m.dark), 9.5f, bold = false)
                val metaBase = centeredBaseline(box.bottom - bottomH, box.bottom, metaPaint)
                canvas.drawText(fitText(metaPaint, metaLine, box.right - textLeft), textLeft, metaBase, metaPaint)
            }

            SquareWidgetMode.Focus2x2 -> {
                drawHeroFocusBody(
                    canvas = canvas,
                    m = m,
                    box = box,
                    leftHeader = "周${WeekdayNames[weekdayIndex(today) - 1]}",
                    rightHeader = when {
                        live?.inClass == true -> "剩${live.minutesToEnd.coerceAtLeast(1)}分"
                        live != null && live.minutesToStart <= 90 -> "${live.minutesToStart.coerceAtLeast(1)}分后"
                        week >= 1 -> "第${week}周"
                        else -> "${today.monthNumber}/${today.dayOfMonth}"
                    },
                    emphasizeRight = live?.inClass == true || (live != null && live.minutesToStart <= 90),
                    focus = focus,
                    remaining = remaining,
                    live = live,
                    school = school,
                    snap = snap,
                    swatchMap = swatchMap,
                    nowMinutes = nowMinutes,
                )
            }
        }
    }

    /** 2×2 聚焦单课卡片（参考 Nexio 2×2 今日课程）：完整展示多行课名、起止时间、教室与底部剩余课程彩色圆点。 */
    private fun drawHeroFocusBody(
        canvas: Canvas,
        m: RenderMetrics,
        box: RectF,
        leftHeader: String?,
        rightHeader: String?,
        emphasizeRight: Boolean,
        focus: LessonSlot,
        remaining: List<LessonSlot>,
        live: LiveLesson?,
        school: ResolvedSchool,
        snap: AppSnapshot,
        swatchMap: Map<String, Int>,
        nowMinutes: Int,
    ) {
        val hasClock = school.hasPeriodClock
        val accentColor = courseAccent(focus, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
        val inClass = live?.inClass == true && sameLesson(live.slot, focus)
        val progress = if (inClass) classProgress(school, focus, nowMinutes) else null
        var contentTop = box.top

        if (!leftHeader.isNullOrBlank() || !rightHeader.isNullOrBlank()) {
            val headH = m.px(20f)
            val titlePaint = m.paint(ink(m.dark), 13.5f, bold = true, shadow = m.style == WidgetStyle.Glass)
            val metaColor = if (emphasizeRight) m.palette.accent else muted(m.dark)
            val metaPaint = m.paint(metaColor, 11f, bold = true, shadow = m.style == WidgetStyle.Glass)
            val baseY = centeredBaseline(box.top, box.top + headH, titlePaint)
            val rightText = rightHeader.orEmpty()
            val rightW = if (rightText.isNotBlank()) metaPaint.measureText(rightText) else 0f
            if (!leftHeader.isNullOrBlank()) {
                canvas.drawText(
                    fitText(titlePaint, leftHeader, (box.width() - rightW - m.px(6f)).coerceAtLeast(m.px(36f))),
                    box.left,
                    baseY,
                    titlePaint,
                )
            }
            if (rightText.isNotBlank()) {
                canvas.drawText(rightText, box.right - rightW, baseY, metaPaint)
            }
            contentTop = box.top + headH + m.px(6f)
        }

        // 底部留出剩余课程圆点行 + 可选进度条
        val footerH = m.px(16f)
        val barH = if (progress != null) m.px(3.5f) else 0f
        val footerTop = box.bottom - footerH
        val barTop = footerTop - (if (progress != null) barH + m.px(5f) else 0f)

        val heroCard = RectF(box.left, contentTop, box.right, (barTop - m.px(6f)).coerceAtLeast(contentTop + m.px(44f)))
        val corner = m.px(snap.settings.resolvedCourseCornerRadius().coerceIn(11f, 15f))
        drawSubCard(canvas, m, heroCard, corner, highlighted = inClass)

        val padH = m.px(9f)
        val padV = m.px(8f)
        drawFloatingColorBar(canvas, m, heroCard.left + padH, heroCard.top + padV, heroCard.bottom - padV, accentColor, 3.4f)
        val textLeft = heroCard.left + padH + m.px(9f)
        val textRight = heroCard.right - padH
        val textW = (textRight - textLeft).coerceAtLeast(m.px(36f))

        val clockRange = (if (hasClock && school.clockKnown(focus.period)) school.clockRangeOf(focus.period).replace("-", "–") else "")
            .ifBlank { periodText(focus) }
        val room = compactRoomName(focus.room, snap.settings.roomAliases)
        val roomLine = listOf(room, periodText(focus).takeIf { it != clockRange }.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" · ")

        val metaLines = listOf(clockRange, roomLine).filter { it.isNotBlank() }
        val metaLineH = m.px(13f)
        val metaBlockH = metaLines.size * metaLineH + (if (metaLines.isNotEmpty()) m.px(3f) else 0f)
        val titleRect = RectF(
            textLeft,
            heroCard.top + padV,
            textRight,
            (heroCard.bottom - padV - metaBlockH).coerceAtLeast(heroCard.top + padV + m.px(18f)),
        )
        drawFittedBlock(
            canvas = canvas,
            m = m,
            text = displayCourseName(focus, snap.settings.courseAliases),
            color = ink(m.dark),
            bold = true,
            rect = titleRect,
            maxLines = 3,
            preferredDp = 15f,
            minDp = 10.5f,
            centeredH = false,
            centeredV = true,
        )

        var metaY = heroCard.bottom - padV - metaLines.size * metaLineH
        metaLines.forEachIndexed { i, line ->
            val p = m.paint(
                color = if (i == 0 && inClass) m.palette.accent else muted(m.dark),
                sizeDp = if (i == 0) 10.8f else 10f,
                bold = i == 0 && inClass,
            )
            canvas.drawText(fitText(p, line, textW), textLeft, centeredBaseline(metaY, metaY + metaLineH, p), p)
            metaY += metaLineH
        }

        if (progress != null) {
            drawProgressHairline(canvas, m, RectF(box.left, barTop, box.right, barTop + barH), progress)
        }

        // 底部余课提示 + 彩色课程圆点（参考 Nexio 2×2）
        val others = remaining.drop(1)
        val footerText = when {
            others.isNotEmpty() -> "还有 ${others.size} 节"
            inClass -> "今日最后一节"
            else -> "今日共 1 节"
        }
        val footerPaint = m.paint(muted(m.dark), 10f, bold = false)
        val footerBase = centeredBaseline(footerTop, box.bottom, footerPaint)
        canvas.drawText(footerText, box.left + m.px(2f), footerBase, footerPaint)
        if (others.isNotEmpty()) {
            val dotColors = others.take(6).map {
                courseAccent(it, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
            }
            val dotR = m.px(3f)
            val step = m.px(8.5f)
            var dotX = box.left + m.px(2f) + footerPaint.measureText(footerText) + m.px(7f) + dotR
            val dotY = (footerTop + box.bottom) * 0.5f
            for (c in dotColors) {
                if (dotX + dotR > box.right) break
                canvas.drawCircle(dotX, dotY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c })
                dotX += step
            }
        }
    }

    /**
     * 今日课表（自适应 2×2 / 2×3 / 4×2 / 4×3 / 4×4）：
     * - 隐藏已结束课程，只优先呈现当前与后续课程；
     * - 窄尺寸（2×2）严守最小行高，单课/超短切聚焦卡，多课最多展示舒适行数的双卡且课程名占满全宽自动换 2 行；
     * - 宽尺寸（4×2+）自动按剩余节数在单列大卡与双列网格间切换，双列网格去掉抢宽度的行内胶囊，溢出统一在顶栏标注 +N 节。
     */
    private fun drawDay(
        canvas: Canvas,
        m: RenderMetrics,
        snap: AppSnapshot,
        today: LocalDate,
        week: Int,
        swatchMap: Map<String, Int>,
    ) {
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute
        val rawSlots = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val slots = sortDaySlotsForWidget(rawSlots, school)
        val live = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks, snap.holidays)
        } else {
            null
        }
        val doneSet = finishedClockedSlots(slots, school, nowMinutes)
        val remaining = slots.filterNot { it in doneSet }
        val plan = WidgetLayoutEngine.planDayWidget(m.sizeDp, remaining.size)
        val pad = m.px(plan.padDp)
        val headerH = m.px(plan.headerHeightDp)
        val headerGap = m.px(plan.headerGapDp)
        val narrow = m.widthDp < 215f
        val weekdayLabel = "周${WeekdayNames[weekdayIndex(today) - 1]}"
        val leftTitle = if (narrow) "今日 · $weekdayLabel" else "今日课程 · $weekdayLabel"
        val rightMeta = when {
            !snap.hasTimetable -> "未同步"
            remaining.isEmpty() -> if (week >= 1) "第${week}周" else "${today.monthNumber}/${today.dayOfMonth}"
            narrow && plan.overflowCount > 0 -> "+${plan.overflowCount}节"
            narrow && live?.inClass == true -> "上课中"
            live?.inClass == true && plan.overflowCount > 0 -> "上课中 · +${plan.overflowCount}节"
            live?.inClass == true && plan.mode == DayWidgetMode.WideGrid ->
                "上课中 · 剩${live.minutesToEnd.coerceAtLeast(1)}分"
            plan.overflowCount > 0 -> "第${week.coerceAtLeast(1)}周 · +${plan.overflowCount}节"
            week >= 1 -> "第${week}周"
            else -> "${today.monthNumber}/${today.dayOfMonth}"
        }
        val emphasizeMeta = (live?.inClass == true && (plan.mode == DayWidgetMode.CompactList || plan.mode == DayWidgetMode.WideGrid)) ||
            (narrow && plan.overflowCount > 0)
        drawWidgetHeader(canvas, m, pad, headerH, leftTitle, rightMeta, compact = narrow || m.heightDp < 175f, emphasizeMeta = emphasizeMeta)

        val body = RectF(pad, pad + headerH + headerGap, m.widthPx - pad, m.heightPx - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, m, body, "还没有课表", "打开青课登录并同步课表")
            return
        }
        val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()
        if (slots.isEmpty()) {
            val nextHint = tomorrowFirstPreview(snap, today)
            drawEmptyState(canvas, m, body, "今天没有课", nextHint.ifBlank { holidayHint.ifBlank { "自由安排时间，好好休息～" } })
            return
        }
        if (remaining.isEmpty()) {
            val nextHint = tomorrowFirstPreview(snap, today)
            drawEmptyState(canvas, m, body, "今日课程已全部结束", nextHint.ifBlank { holidayHint.ifBlank { "辛苦啦，好好放松～" } })
            return
        }

        val corner = m.px(snap.settings.resolvedCourseCornerRadius().coerceIn(10f, 15f))
        when (plan.mode) {
            DayWidgetMode.HeroFocus -> {
                drawHeroFocusBody(
                    canvas = canvas,
                    m = m,
                    box = body,
                    leftHeader = null,
                    rightHeader = null,
                    emphasizeRight = false,
                    focus = live?.slot ?: remaining.first(),
                    remaining = remaining,
                    live = live,
                    school = school,
                    snap = snap,
                    swatchMap = swatchMap,
                    nowMinutes = nowMinutes,
                )
            }

            DayWidgetMode.CompactList -> {
                val shown = remaining.take(plan.visibleCount)
                val gap = m.px(plan.gapDp)
                val rowH = m.px(plan.rowHeightDp)
                shown.forEachIndexed { idx, slot ->
                    val top = body.top + idx * (rowH + gap)
                    val cardRect = RectF(body.left, top, body.right, (top + rowH).coerceAtMost(body.bottom))
                    drawCompactCourseCard(canvas, m, cardRect, corner, slot, live, school, snap, swatchMap)
                }
            }

            DayWidgetMode.WideList -> {
                val shown = remaining.take(plan.visibleCount)
                val gap = m.px(plan.gapDp)
                val rowH = m.px(plan.rowHeightDp)
                val anyClocked = shown.any { hasClock && school.clockKnown(it.period) }
                shown.forEachIndexed { idx, slot ->
                    val top = body.top + idx * (rowH + gap)
                    val cardRect = RectF(body.left, top, body.right, (top + rowH).coerceAtMost(body.bottom))
                    drawWideListCourseCard(canvas, m, cardRect, corner, slot, live, school, anyClocked, snap, swatchMap)
                }
            }

            DayWidgetMode.WideGrid -> {
                val shown = remaining.take(plan.visibleCount)
                val gap = m.px(plan.gapDp)
                val colGap = m.px(plan.colGapDp)
                val cellW = (body.width() - colGap) / 2f
                val cellH = m.px(plan.rowHeightDp)
                shown.forEachIndexed { idx, slot ->
                    val col = idx % 2
                    val row = idx / 2
                    val left = body.left + col * (cellW + colGap)
                    val top = body.top + row * (cellH + gap)
                    val cardRect = RectF(left, top, left + cellW, (top + cellH).coerceAtMost(body.bottom))
                    drawCompactCourseCard(canvas, m, cardRect, corner, slot, live, school, snap, swatchMap)
                }
            }
        }
    }

    /** 2×2 / 4×2 双列网格 / 今明双栏共用的紧凑课程卡：去掉抢宽度的行内胶囊，课程名享全宽 2 行自适应展示。 */
    private fun drawCompactCourseCard(
        canvas: Canvas,
        m: RenderMetrics,
        cardRect: RectF,
        corner: Float,
        slot: LessonSlot,
        live: LiveLesson?,
        school: ResolvedSchool,
        snap: AppSnapshot,
        swatchMap: Map<String, Int>,
        showEndClock: Boolean = false,
    ) {
        if (cardRect.height() < m.px(28f)) return
        val nowClass = live?.inClass == true && sameLesson(live.slot, slot)
        val barColor = courseAccent(slot, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
        drawSubCard(canvas, m, cardRect, corner, highlighted = nowClass)

        val saved = canvas.save()
        canvas.clipRect(cardRect)
        val padH = m.px(7.5f)
        val padV = m.px(5f)
        drawFloatingColorBar(canvas, m, cardRect.left + padH, cardRect.top + padV + m.px(1f), cardRect.bottom - padV - m.px(1f), barColor, 3.2f)
        val textLeft = cardRect.left + padH + m.px(8f)
        val textRight = cardRect.right - padH
        val textW = (textRight - textLeft).coerceAtLeast(m.px(24f))

        val hasClock = school.hasPeriodClock && school.clockKnown(slot.period)
        val clockText = when {
            hasClock && showEndClock -> school.clockRangeOf(slot.period).replace("-", "–")
            hasClock -> school.periodStartOf(slot.period).trim()
            else -> periodText(slot)
        }
        val room = compactRoomName(slot.room, snap.settings.roomAliases)
        val adjPrefix = if (slot.isSingleAdjusted()) "调·" else ""
        val metaLine = adjPrefix + listOf(clockText, room).filter { it.isNotBlank() }.joinToString(" · ")

        val metaH = m.px(12f)
        val titleRect = RectF(
            textLeft,
            cardRect.top + padV,
            textRight,
            (cardRect.bottom - padV - metaH - m.px(1.5f)).coerceAtLeast(cardRect.top + padV + m.px(14f)),
        )
        val name = displayCourseName(slot, snap.settings.courseAliases)
        val preferredTitleDp = if (cardRect.height() >= m.px(52f)) 12.4f else 11.8f
        drawFittedBlock(
            canvas = canvas,
            m = m,
            text = name,
            color = ink(m.dark),
            bold = true,
            rect = titleRect,
            maxLines = 2,
            preferredDp = preferredTitleDp,
            minDp = 9.2f,
            centeredH = false,
            centeredV = true,
        )

        val metaPaint = m.paint(
            color = if (nowClass) m.palette.accent else muted(m.dark),
            sizeDp = 9.4f,
            bold = nowClass,
        )
        val metaBase = centeredBaseline(cardRect.bottom - padV - metaH, cardRect.bottom - padV, metaPaint)
        canvas.drawText(fitText(metaPaint, metaLine, textW), textLeft, metaBase, metaPaint)
        canvas.restoreToCount(saved)
    }

    /** 4×2+ 单列宽卡：左侧起止时间列 + 色条 + 自适应多行课名 + 右侧状态胶囊 + 底部节次/教室/教师。 */
    private fun drawWideListCourseCard(
        canvas: Canvas,
        m: RenderMetrics,
        cardRect: RectF,
        corner: Float,
        slot: LessonSlot,
        live: LiveLesson?,
        school: ResolvedSchool,
        anyClockedRow: Boolean,
        snap: AppSnapshot,
        swatchMap: Map<String, Int>,
    ) {
        if (cardRect.height() < m.px(30f)) return
        val hasClock = school.hasPeriodClock && school.clockKnown(slot.period)
        val nowClass = live?.inClass == true && sameLesson(live.slot, slot)
        val nextClass = live?.inClass == false && sameLesson(live.slot, slot)
        val barColor = courseAccent(slot, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
        drawSubCard(canvas, m, cardRect, corner, highlighted = nowClass)

        val saved = canvas.save()
        canvas.clipRect(cardRect)
        val padH = m.px(11f)
        val padV = m.px(6.5f)
        val startTime = if (hasClock) school.periodStartOf(slot.period).trim() else ""
        val endTime = if (hasClock) school.periodEndOf(slot.period).trim() else ""
        val showTimeCol = anyClockedRow && cardRect.width() >= m.px(210f)

        val barX: Float
        if (showTimeCol) {
            val timeColW = m.px(42f)
            val startPaint = m.paint(if (nowClass) m.palette.accent else ink(m.dark), if (startTime.isNotBlank()) 12f else 10.5f, bold = true)
            val endPaint = m.paint(muted(m.dark), 10f, bold = false)
            if (startTime.isNotBlank()) {
                val midY = cardRect.centerY()
                canvas.drawText(startTime, cardRect.left + padH, centeredBaseline(cardRect.top + padV, midY, startPaint), startPaint)
                if (endTime.isNotBlank()) {
                    canvas.drawText(endTime, cardRect.left + padH, centeredBaseline(midY, cardRect.bottom - padV, endPaint), endPaint)
                }
            } else {
                canvas.drawText(
                    fitText(startPaint, periodText(slot), timeColW),
                    cardRect.left + padH,
                    centeredBaseline(cardRect.top, cardRect.bottom, startPaint),
                    startPaint,
                )
            }
            barX = cardRect.left + padH + timeColW + m.px(6f)
        } else {
            barX = cardRect.left + padH
        }

        drawFloatingColorBar(canvas, m, barX, cardRect.top + padV + m.px(1f), cardRect.bottom - padV - m.px(1f), barColor, 3.5f)

        val textLeft = barX + m.px(10f)
        val textRight = cardRect.right - padH
        val nextMinutes = if (nextClass) live.minutesToStart else null
        val badge = when {
            nowClass -> "上课中"
            nextMinutes != null && nextMinutes <= 90 -> "${nextMinutes.coerceAtLeast(1)}分后"
            nextClass -> "下一节"
            slot.isSingleAdjusted() -> "调"
            else -> ""
        }
        val tagColor = if (badge == "调") warning(m.dark) else m.palette.accent
        val tagPaint = m.paint(tagColor, 9.5f, bold = true)
        val badgeReserved = if (badge.isNotBlank()) tagPaint.measureText(badge) + m.px(16f) else 0f

        val metaH = m.px(13f)
        val titleRect = RectF(
            textLeft,
            cardRect.top + padV,
            (textRight - badgeReserved).coerceAtLeast(textLeft + m.px(60f)),
            (cardRect.bottom - padV - metaH - m.px(2f)).coerceAtLeast(cardRect.top + padV + m.px(16f)),
        )
        drawFittedBlock(
            canvas = canvas,
            m = m,
            text = displayCourseName(slot, snap.settings.courseAliases),
            color = ink(m.dark),
            bold = true,
            rect = titleRect,
            maxLines = 2,
            preferredDp = 13.6f,
            minDp = 10.5f,
            centeredH = false,
            centeredV = true,
        )

        if (badge.isNotBlank()) {
            val pillW = tagPaint.measureText(badge) + m.px(10f)
            val pillH = m.px(17f)
            val pillTop = titleRect.centerY() - pillH / 2f
            val pillRect = RectF(textRight - pillW, pillTop, textRight, pillTop + pillH)
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fade(tagColor, if (m.dark) 0x33 else 0x1E)
            })
            drawCentered(canvas, badge, pillRect.centerX(), pillRect.centerY(), tagPaint)
        }

        val room = compactRoomName(slot.room, snap.settings.roomAliases)
        val periodLabel = periodText(slot)
        val detailParts = if (showTimeCol) {
            listOf(periodLabel, room, slot.teacher)
        } else {
            listOf(startTime.ifBlank { periodLabel }, room)
        }.filter { it.isNotBlank() }
        val metaPaint = m.paint(muted(m.dark), 10.5f, bold = false)
        val metaBase = centeredBaseline(cardRect.bottom - padV - metaH, cardRect.bottom - padV, metaPaint)
        canvas.drawText(fitText(metaPaint, detailParts.joinToString(" · "), textRight - textLeft), textLeft, metaBase, metaPaint)
        canvas.restoreToCount(saved)
    }

    /** 今明双栏小组件（4×2 ~ 4×4）：左栏仅显今日未结束课程，右栏显明日课程，严守最小舒适行高与溢出 +N 标记。 */
    private fun drawTodayTomorrow(
        canvas: Canvas,
        m: RenderMetrics,
        snap: AppSnapshot,
        today: LocalDate,
        swatchMap: Map<String, Int>,
    ) {
        val plan = WidgetLayoutEngine.planTodayTomorrow(m.sizeDp)
        val pad = m.px(plan.padDp)
        val box = RectF(pad, pad, m.widthPx - pad, m.heightPx - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, m, box, "还没有课表", "打开青课登录并同步课表")
            return
        }

        val tomorrow = today.plus(DatePeriod(days = 1))
        val school = snap.resolved()
        val hasClock = school.hasPeriodClock
        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute

        val dividerGap = m.px(plan.colGapDp)
        val colW = (box.width() - dividerGap) / 2f
        val leftCol = RectF(box.left, box.top, box.left + colW, box.bottom)
        val rightCol = RectF(box.right - colW, box.top, box.right, box.bottom)

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (m.dark) 0x22FFFFFF else 0x18101521
            strokeWidth = m.px(0.8f)
        }
        canvas.drawLine(box.centerX(), box.top + m.px(4f), box.centerX(), box.bottom - m.px(4f), dividerPaint)

        val todayRaw = snap.allSlots().forDate(today, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val todaySlots = sortDaySlotsForWidget(todayRaw, school)
        val liveToday = if (hasClock) {
            nextLiveLesson(snap.allSlots(), today, snap.settings, today, now.time, snap.scheduleAdjust, school.periodBlocks, snap.holidays)
        } else null
        val todayDone = finishedClockedSlots(todaySlots, school, nowMinutes)
        val todayRemaining = todaySlots.filterNot { it in todayDone }

        val tomorrowRaw = snap.allSlots().forDate(tomorrow, snap.settings, today, snap.scheduleAdjust, snap.holidays)
        val tomorrowSlots = sortDaySlotsForWidget(tomorrowRaw, school)
        val holidayHint = nextHolidayCountdown(today, snap.holidays)?.chipText.orEmpty()

        drawDualDayColumn(
            canvas = canvas,
            m = m,
            plan = plan,
            col = leftCol,
            title = "今天 · 周${WeekdayNames[weekdayIndex(today) - 1]}",
            emphasizeHeader = true,
            slots = todayRemaining,
            live = liveToday,
            emptyTitle = if (todaySlots.isEmpty()) "今天没课" else "今日已结课",
            emptySub = holidayHint.ifBlank { if (todaySlots.isEmpty()) "自由安排时间" else "辛苦啦～" },
            snap = snap,
            swatchMap = swatchMap,
        )

        drawDualDayColumn(
            canvas = canvas,
            m = m,
            plan = plan,
            col = rightCol,
            title = "明天 · 周${WeekdayNames[weekdayIndex(tomorrow) - 1]}",
            emphasizeHeader = false,
            slots = tomorrowSlots,
            live = null,
            emptyTitle = "明天没课",
            emptySub = holidayHint.ifBlank { "可以睡到自然醒" },
            snap = snap,
            swatchMap = swatchMap,
        )
    }

    private fun drawDualDayColumn(
        canvas: Canvas,
        m: RenderMetrics,
        plan: TodayTomorrowLayoutPlan,
        col: RectF,
        title: String,
        emphasizeHeader: Boolean,
        slots: List<LessonSlot>,
        live: LiveLesson?,
        emptyTitle: String,
        emptySub: String,
        snap: AppSnapshot,
        swatchMap: Map<String, Int>,
    ) {
        val school = snap.resolved()
        val headH = m.px(plan.headerHeightDp)
        val headGap = m.px(plan.headerGapDp)
        val shown = slots.take(plan.maxRowsPerColumn)
        val overflow = (slots.size - shown.size).coerceAtLeast(0)
        val countText = when {
            slots.isEmpty() -> "无课"
            overflow > 0 -> "+${overflow}节"
            else -> "${slots.size}节"
        }

        val titlePaint = m.paint(ink(m.dark), 13f, bold = true, shadow = m.style == WidgetStyle.Glass)
        val metaPaint = m.paint(if (emphasizeHeader || overflow > 0) m.palette.accent else muted(m.dark), 10.2f, bold = true)
        val metaW = metaPaint.measureText(countText)
        val headBase = centeredBaseline(col.top, col.top + headH, titlePaint)
        canvas.drawText(
            fitText(titlePaint, title, (col.width() - metaW - m.px(4f)).coerceAtLeast(m.px(36f))),
            col.left,
            headBase,
            titlePaint,
        )
        canvas.drawText(countText, col.right - metaW, headBase, metaPaint)

        val body = RectF(col.left, col.top + headH + headGap, col.right, col.bottom)
        if (shown.isEmpty()) {
            drawEmptyState(canvas, m, body, emptyTitle, emptySub, compact = true)
            return
        }

        val gap = m.px(plan.rowGapDp)
        val rowH = m.px(
            WidgetLayoutEngine.rowHeightForCount(
                bodyHeightDp = plan.bodyHeightDp,
                count = shown.size,
                gapDp = plan.rowGapDp,
                maxRowHeightDp = 58f,
            ),
        )
        val corner = m.px(snap.settings.resolvedCourseCornerRadius().coerceIn(9f, 14f))
        shown.forEachIndexed { idx, slot ->
            val top = body.top + idx * (rowH + gap)
            val cardRect = RectF(body.left, top, body.right, (top + rowH).coerceAtMost(body.bottom))
            drawCompactCourseCard(
                canvas = canvas,
                m = m,
                cardRect = cardRect,
                corner = corner,
                slot = slot,
                live = live,
                school = school,
                snap = snap,
                swatchMap = swatchMap,
                showEndClock = cardRect.width() >= m.px(132f),
            )
        }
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
                while (j + 1 < cells.size && keys[j + 1] == keys[i] && blocks[j + 1].index == blocks[j].index + 1) j++
            }
            if (cells[i].isNotEmpty()) {
                runs += WidgetDayRun(startRow = i, span = j - i + 1, slots = cells[i])
            }
            i = j + 1
        }
        return runs
    }

    /** 本周课表：行高不足时按当前/后续节次窗口展示并严格裁剪，避免多节次被压扁或字重叠。 */
    private fun drawWeek(
        canvas: Canvas,
        m: RenderMetrics,
        snap: AppSnapshot,
        today: LocalDate,
        week: Int,
        swatchMap: Map<String, Int>,
    ) {
        val short = m.heightDp < 180f
        val pad = m.px(if (short) 11f else 14f)
        val headerH = m.px(if (short) 22f else 26f)
        val headerGap = m.px(6f)
        val school = snap.resolved()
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
        val byDay = visibleDays.map { day ->
            snap.allSlots().forDate(
                monday.plus(DatePeriod(days = day - 1)),
                snap.settings,
                today,
                snap.scheduleAdjust,
                snap.holidays,
            )
        }
        val allBlocks = school.periodBlocks.filter { block ->
            byDay.any { day -> day.any { it.occupiesBlock(block) } }
        }.ifEmpty { school.periodBlocks.take(6) }

        val headHdp = 26f
        val availHdp = (m.heightDp - (if (short) 11f else 14f) * 2f - (if (short) 22f else 26f) - 6f - headHdp).coerceAtLeast(44f)
        val now = nowDateTime()
        val nowMinutes = now.hour * 60 + now.minute
        val activeIdx = if (school.hasPeriodClock) {
            allBlocks.indexOfFirst { isBlockActiveNow(it, nowMinutes) }.takeIf { it >= 0 }
                ?: allBlocks.indexOfFirst { (widgetClockMinutes(it.end) ?: Int.MAX_VALUE) > nowMinutes }.takeIf { it >= 0 }
        } else null
        val window = WidgetLayoutEngine.planWeekWindow(allBlocks.size, availHdp, activeIdx, minRowHeightDp = 22f)
        val blocks = allBlocks.subList(window.startIndex, (window.startIndex + window.count).coerceAtMost(allBlocks.size))

        val endDay = monday.plus(DatePeriod(days = visibleDays.last - 1))
        val leftTitle = if (week >= 1) "本周课表" else "第1周课表"
        val rangeText = "第${displayWeek}周 · ${monday.monthNumber}/${monday.dayOfMonth}–${endDay.monthNumber}/${endDay.dayOfMonth}"
        val rightMeta = when {
            !snap.hasTimetable -> "未同步"
            window.hiddenCount > 0 -> "$rangeText · +${window.hiddenCount}段"
            else -> rangeText
        }
        drawWidgetHeader(canvas, m, pad, headerH, leftTitle, rightMeta, compact = short)

        val box = RectF(pad, pad + headerH + headerGap, m.widthPx - pad, m.heightPx - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, m, box, "还没有课表", "打开青课登录并同步课表")
            return
        }

        val wideAxis = blocks.any { periodAxisLabel(it).length >= 4 || periodAxisLabel(it) == "早读" }
        val periodColW = m.px(if (wideAxis) 30f else 23f)
        val dayCount = visibleDays.count().coerceAtLeast(1)
        val cw = (box.width() - periodColW) / dayCount
        val headH = m.px(headHdp)
        val availH = (box.height() - headH).coerceAtLeast(m.px(24f))
        val rh = availH / blocks.size.coerceAtLeast(1)

        val headPaint = m.paint(muted(m.dark), 9.2f, bold = true)
        val dayPaint = m.paint(muted(m.dark), 8.8f, bold = false)
        val markPaint = m.paint(muted(m.dark), 7.2f, bold = true)
        val labelPaint = m.paint(muted(m.dark), 8.2f, bold = true)

        val todayOffset = visibleDays.indexOfFirst { monday.plus(DatePeriod(days = it - 1)) == today }
        if (todayOffset >= 0) {
            val x0 = box.left + periodColW + todayOffset * cw
            val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fade(m.palette.accent, if (m.dark) 0x16 else 0x0F) }
            canvas.drawRoundRect(RectF(x0, box.top + headH, x0 + cw, box.bottom), m.px(8f), m.px(8f), wash)
        }

        visibleDays.forEachIndexed { idx, weekday ->
            val date = monday.plus(DatePeriod(days = weekday - 1))
            val x0 = box.left + periodColW + idx * cw
            val cx = x0 + cw / 2f
            val isToday = date == today
            if (isToday) {
                val pill = RectF(x0 + m.px(2f), box.top, x0 + cw - m.px(2f), box.top + headH - m.px(2f))
                canvas.drawRoundRect(pill, m.px(8f), m.px(8f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.palette.accent })
            }
            headPaint.color = if (isToday) Color.WHITE else muted(m.dark)
            dayPaint.color = if (isToday) 0xE6FFFFFF.toInt() else ink(m.dark)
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
                markPaint.color = if (markChar == "休" || markChar == "假") m.palette.accent else warning(m.dark)
                canvas.drawText(markChar, x0 + cw - markPaint.measureText(markChar) - m.px(2f), box.top + m.px(8.5f), markPaint)
            }
        }

        blocks.forEachIndexed { row, block ->
            val y0 = box.top + headH + row * rh
            val cy = y0 + rh / 2f
            val activeNow = todayOffset >= 0 && school.hasPeriodClock && isBlockActiveNow(block, nowMinutes)
            if (activeNow) {
                val halfH = minOf(m.px(8.5f), (rh - m.px(1.5f)).coerceAtLeast(m.px(6f)) / 2f)
                val pill = RectF(box.left + m.px(1.5f), cy - halfH, box.left + periodColW - m.px(2.5f), cy + halfH)
                canvas.drawRoundRect(pill, m.px(6f), m.px(6f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.palette.accent })
            }
            val axisText = periodAxisLabel(block)
            labelPaint.textSize = m.textPx(if (axisText.length >= 5) 7.2f else 8.2f)
            labelPaint.color = if (activeNow) Color.WHITE else muted(m.dark)
            drawCentered(canvas, fitText(labelPaint, axisText, periodColW - m.px(3f)), box.left + periodColW / 2f, cy, labelPaint)
        }

        val inset = m.px(1.6f)
        val cellCorner = m.px(snap.settings.resolvedCourseCornerRadius().coerceIn(6f, 11f))
        val fiveDayMode = dayCount <= 5

        visibleDays.forEachIndexed { dayIdx, _ ->
            val x0 = box.left + periodColW + dayIdx * cw + inset
            for (run in widgetRunsForDay(byDay[dayIdx], blocks)) {
                val cell = run.slots.firstOrNull() ?: continue
                val y0 = box.top + headH + run.startRow * rh + inset
                val y1 = box.top + headH + (run.startRow + run.span) * rh - inset
                val cellRect = RectF(x0, y0, x0 + cw - inset * 2, y1)
                val barColor = courseAccent(cell, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap)
                drawSubCard(canvas, m, cellRect, cellCorner, tintColor = barColor)

                val saved = canvas.save()
                canvas.clipRect(cellRect)
                if (fiveDayMode) {
                    val bInset = m.px(4f)
                    drawFloatingColorBar(canvas, m, cellRect.left + m.px(3f), cellRect.top + bInset, cellRect.bottom - bInset, barColor, 2.2f)
                } else {
                    val topBarW = m.px(11f).coerceAtMost(cellRect.width() * 0.45f)
                    val topBar = RectF(cellRect.centerX() - topBarW / 2f, cellRect.top + m.px(2f), cellRect.centerX() + topBarW / 2f, cellRect.top + m.px(3.8f))
                    canvas.drawRoundRect(topBar, m.px(1f), m.px(1f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor })
                }

                val textLeft = cellRect.left + m.px(if (fiveDayMode) 7.5f else 2.5f)
                val textRight = cellRect.right - m.px(2.5f)
                val textTop = cellRect.top + m.px(if (fiveDayMode) 3f else 5f)
                val textBottom = cellRect.bottom - m.px(2.5f)
                val alias = if (snap.settings.useCourseAbbreviations) {
                    shortCourseName(cell.courseName, if (fiveDayMode) 7 else 5, snap.settings.courseAliases, cell.courseId)
                } else {
                    displayCourseName(cell, snap.settings.courseAliases)
                }
                val room = compactRoomName(cell.room, snap.settings.roomAliases)
                val more = run.slots.distinctBy { it.courseId.ifBlank { it.courseName } }.size - 1
                val footerText = when {
                    more > 0 && room.isNotBlank() -> "$room·+$more"
                    more > 0 -> "+${more}门"
                    cell.isSingleAdjusted() && room.isNotBlank() -> "调·$room"
                    cell.isSingleAdjusted() -> "调课"
                    else -> room
                }
                val showFooter = footerText.isNotBlank() && cellRect.height() >= m.px(32f)
                val footerH = if (showFooter) m.px(10f) else 0f
                val nameRect = RectF(textLeft, textTop, textRight, (textBottom - footerH).coerceAtLeast(textTop + m.px(10f)))
                drawFittedBlock(
                    canvas = canvas,
                    m = m,
                    text = alias,
                    color = ink(m.dark),
                    bold = true,
                    rect = nameRect,
                    maxLines = if (cellRect.height() >= m.px(44f)) 3 else 2,
                    preferredDp = if (fiveDayMode) 9.2f else 8.2f,
                    minDp = 6.8f,
                    centeredH = !fiveDayMode,
                    centeredV = !showFooter,
                )
                if (showFooter) {
                    val roomPaint = m.paint(barColor, if (fiveDayMode) 7.6f else 7f, bold = false)
                    val fy = centeredBaseline(textBottom - footerH, textBottom, roomPaint)
                    if (fiveDayMode) {
                        canvas.drawText(fitText(roomPaint, footerText, textRight - textLeft), textLeft, fy, roomPaint)
                    } else {
                        drawCentered(canvas, fitText(roomPaint, footerText, textRight - textLeft), cellRect.centerX(), textBottom - footerH / 2f, roomPaint)
                    }
                }
                canvas.restoreToCount(saved)
            }
        }
    }

    private fun drawMonth(
        canvas: Canvas,
        m: RenderMetrics,
        snap: AppSnapshot,
        today: LocalDate,
        swatchMap: Map<String, Int>,
    ) {
        val pad = m.px(14f)
        val headerH = m.px(26f)
        val headerGap = m.px(6f)
        val first = LocalDate(today.year, today.monthNumber, 1)
        val days = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).dayOfMonth
        val busyDays = if (snap.hasTimetable) {
            (0 until days).count { offset ->
                snap.allSlots().forDate(
                    first.plus(DatePeriod(days = offset)),
                    snap.settings,
                    today,
                    snap.scheduleAdjust,
                    snap.holidays,
                ).isNotEmpty()
            }
        } else 0
        val rightMeta = when {
            !snap.hasTimetable -> "未同步"
            busyDays > 0 -> "$busyDays 天有课"
            else -> "本月无课"
        }
        drawWidgetHeader(canvas, m, pad, headerH, "${today.year}年${today.monthNumber}月", rightMeta, compact = false)

        val box = RectF(pad, pad + headerH + headerGap, m.widthPx - pad, m.heightPx - pad)
        if (!snap.hasTimetable) {
            drawEmptyState(canvas, m, box, "还没有课表", "打开青课登录并同步课表")
            return
        }

        val lead = weekdayIndex(first) - 1
        val total = ((lead + days + 6) / 7) * 7
        val start = first.minus(DatePeriod(days = lead))
        val cols = 7
        val rows = 1 + total / 7
        val cw = box.width() / cols
        val rh = box.height() / rows
        val head = m.paint(muted(m.dark), 10f, bold = true)
        WeekdayNames.forEachIndexed { i, name ->
            drawCentered(canvas, name, box.left + i * cw + cw / 2f, box.top + rh * 0.48f, head)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (m.dark) 0x1FFFFFFF else 0x18000000
            strokeWidth = m.px(0.7f)
        }
        canvas.drawLine(box.left, box.top + rh - m.px(1f), box.right, box.top + rh - m.px(1f), line)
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
                val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.palette.accent }
                val r = (rh.coerceAtMost(cw) * 0.31f).coerceAtMost(m.px(12f))
                canvas.drawCircle(cx, y + rh * 0.36f, r, mark)
            }
            val dayPaint = m.paint(
                color = when {
                    isToday -> Color.WHITE
                    !inMonth -> fade(ink(m.dark), 0x45)
                    else -> ink(m.dark)
                },
                sizeDp = 10.8f,
                bold = isToday,
            )
            drawCentered(canvas, date.dayOfMonth.toString(), cx, y + rh * 0.36f, dayPaint)
            if (inMonth) {
                val dots = snap.allSlots().forDate(date, snap.settings, today, snap.scheduleAdjust, snap.holidays)
                    .map { courseAccent(it, m.dark, snap.settings.courseTintHex, snap.settings.courseColors, swatchMap) }
                    .distinct()
                    .take(3)
                val step = m.px(5.2f)
                val span = (dots.size - 1) * step
                dots.forEachIndexed { di, color ->
                    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
                    canvas.drawCircle(cx - span / 2f + di * step, y + rh * 0.76f, m.px(2.1f), dot)
                }
            }
        }
    }

    private fun drawWidgetHeader(
        canvas: Canvas,
        m: RenderMetrics,
        pad: Float,
        headerH: Float,
        leftTitle: String,
        rightMeta: String,
        compact: Boolean,
        emphasizeMeta: Boolean = false,
    ) {
        val titlePaint = m.paint(ink(m.dark), if (compact) 13.8f else 15.5f, bold = true, shadow = m.style == WidgetStyle.Glass)
        val metaColor = if (emphasizeMeta) m.palette.accent else muted(m.dark)
        val metaPaint = m.paint(metaColor, if (compact) 10.5f else 11.5f, bold = true, shadow = m.style == WidgetStyle.Glass)
        val metaW = metaPaint.measureText(rightMeta)
        val titleMaxW = (m.widthPx - pad * 2 - metaW - m.px(8f)).coerceAtLeast(m.px(48f))
        val baselineY = centeredBaseline(pad, pad + headerH, titlePaint)
        canvas.drawText(fitText(titlePaint, leftTitle, titleMaxW), pad, baselineY, titlePaint)
        canvas.drawText(rightMeta, m.widthPx - pad - metaW, baselineY, metaPaint)
    }

    private fun drawProgressHairline(canvas: Canvas, m: RenderMetrics, rect: RectF, frac: Float) {
        val r = rect.height() / 2f
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fade(m.palette.accent, if (m.dark) 0x33 else 0x22)
        })
        val fill = RectF(rect.left, rect.top, rect.left + rect.width() * frac.coerceIn(0.05f, 1f), rect.bottom)
        canvas.drawRoundRect(fill, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.palette.accent })
    }

    private fun drawFittedBlock(
        canvas: Canvas,
        m: RenderMetrics,
        text: String,
        color: Int,
        bold: Boolean,
        rect: RectF,
        maxLines: Int,
        preferredDp: Float,
        minDp: Float,
        centeredH: Boolean,
        centeredV: Boolean,
    ) {
        if (text.isBlank() || rect.width() <= 2f || rect.height() <= 2f) return
        val probe = m.paint(color, preferredDp, bold = bold)
        val fitted = WidgetLayoutEngine.fitWrappedLines(
            text = text,
            maxWidth = rect.width(),
            maxHeight = rect.height(),
            maxLines = maxLines,
            preferredSize = m.textPx(preferredDp),
            minSize = m.textPx(minDp),
            step = m.px(0.6f),
            lineHeightRatio = 1.18f,
        ) { sz, s ->
            probe.textSize = sz
            probe.measureText(s)
        }
        if (fitted.lines.isEmpty()) return
        probe.textSize = fitted.textSize
        val lineH = fitted.textSize * 1.18f
        val totalH = fitted.lines.size * lineH
        val startY = if (centeredV) {
            rect.top + ((rect.height() - totalH) / 2f).coerceAtLeast(0f)
        } else {
            rect.top
        }
        val saved = canvas.save()
        canvas.clipRect(rect)
        fitted.lines.forEachIndexed { idx, line ->
            val top = startY + idx * lineH
            val base = centeredBaseline(top, top + lineH, probe)
            if (centeredH) {
                canvas.drawText(line, rect.centerX() - probe.measureText(line) / 2f, base, probe)
            } else {
                canvas.drawText(line, rect.left, base, probe)
            }
        }
        canvas.restoreToCount(saved)
    }

    private fun classProgress(school: ResolvedSchool, slot: LessonSlot, nowMinutes: Int): Float? {
        if (!school.hasPeriodClock || !school.clockKnown(slot.period)) return null
        val startM = widgetClockMinutes(school.periodStartOf(slot.period)) ?: return null
        val endM = widgetClockMinutes(school.periodEndOf(slot.period)) ?: return null
        if (endM <= startM) return null
        return ((nowMinutes - startM).toFloat() / (endM - startM).toFloat()).coerceIn(0.05f, 1f)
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

    private fun tomorrowFirstShort(snap: AppSnapshot, today: LocalDate): String {
        val school = snap.resolved()
        val tomorrow = today.plus(DatePeriod(days = 1))
        val slots = sortDaySlotsForWidget(
            snap.allSlots().forDate(tomorrow, snap.settings, today, snap.scheduleAdjust, snap.holidays),
            school,
        )
        val first = slots.firstOrNull() ?: return ""
        val clock = (if (school.hasPeriodClock && school.clockKnown(first.period)) {
            school.periodStartOf(first.period).trim()
        } else "").ifBlank { periodText(first) }
        return "明 $clock"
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

    private fun centeredBaseline(top: Float, bottom: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return (top + bottom) * 0.5f - (fm.ascent + fm.descent) * 0.5f
    }

    private fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
        val fm = paint.fontMetrics
        canvas.drawText(text, cx - paint.measureText(text) / 2f, cy - (fm.ascent + fm.descent) / 2f, paint)
    }

    private fun fitText(paint: Paint, text: String, maxWidth: Float): String =
        WidgetLayoutEngine.ellipsize(text, maxWidth) { paint.measureText(it) }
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
        newOptions: Bundle?,
    ) {
        QingkeWidgets.update(context, manager, id, range)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        QingkeWidgets.clear(context, ids)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!QingkeWidgets.hasAnyWidget(context)) {
            QingkeWidgets.cancelNextTick(context)
        }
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
