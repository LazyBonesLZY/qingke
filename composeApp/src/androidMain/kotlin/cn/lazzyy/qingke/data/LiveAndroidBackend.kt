package cn.lazzyy.qingke.data

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 统一路由四类实况通知通道：
 * 1. ColorOS 流体云（Android 16 Promoted Ongoing / Live Updates + 可选 T/TAF 283-2025 意图共享）
 * 2. 荣耀 MagicOS YOYO 建议 / 灵动胶囊（Android 16 实况 + MagicOS 常驻胶囊优化）
 * 3. 小米澎湃 OS 超级岛 / 焦点通知（官方文档协议 miui.focus.param + 白名单业务校验）
 * 4. Android 16 原生 Live Updates / 标准常驻通知
 *
 * 所有厂商私有能力均遵循官方权限与白名单门控；不可用或被拒时自动回退至标准通知。
 */
internal object LiveAndroidBackend {
    private const val META_APPROVED_BUSINESS = "cn.lazzyy.qingke.HYPER_ISLAND_APPROVED_BUSINESS"
    private const val FOCUS_URI = "content://miui.statusbar.notification.public"
    private const val FOCUS_KEY = "notification_focus_protocol"
    private const val CACHE_MS = 120_000L
    @Volatile private var cachedFocus: Pair<Long, Boolean>? = null
    private val focusChecking = AtomicBoolean(false)
    private val focusExecutor by lazy {
        Executors.newSingleThreadExecutor { task ->
            Thread(task, "QingkeFocusCheck").apply { isDaemon = true }
        }
    }

    internal fun rom(): LiveRom {
        val maker = Build.MANUFACTURER.lowercase(Locale.ROOT)
        val brand = Build.BRAND.lowercase(Locale.ROOT)
        return when {
            maker in setOf("xiaomi", "redmi", "poco") || brand in setOf("xiaomi", "redmi", "poco") ||
                systemProperty("ro.mi.os.version.name").isNotBlank() -> LiveRom.HYPEROS
            maker in setOf("oppo", "oneplus", "realme") || brand in setOf("oppo", "oneplus", "realme") ||
                systemProperty("ro.build.version.oplusrom").isNotBlank() ||
                systemProperty("ro.build.version.opporom").isNotBlank() -> LiveRom.COLOROS
            maker.contains("honor") || brand.contains("honor") ||
                systemProperty("ro.build.version.magic").isNotBlank() -> LiveRom.HONOR
            else -> LiveRom.AOSP
        }
    }

    internal fun romDisplayName(rom: LiveRom = rom()): String = when (rom) {
        LiveRom.COLOROS -> "ColorOS"
        LiveRom.HONOR -> "MagicOS"
        LiveRom.HYPEROS -> "HyperOS"
        LiveRom.AOSP -> "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"
    }

    private fun isMagicOs(): Boolean =
        systemProperty("ro.build.version.magic").isNotBlank() ||
            Build.DISPLAY.orEmpty().contains("MagicOS", ignoreCase = true) ||
            Build.MANUFACTURER.contains("honor", ignoreCase = true) ||
            Build.BRAND.contains("honor", ignoreCase = true)

    private fun approvedBusiness(ctx: Context): String? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= 33) {
            ContextFlags.applicationMetadata(ctx)
        } else {
            @Suppress("DEPRECATION")
            ctx.packageManager.getApplicationInfo(ctx.packageName, android.content.pm.PackageManager.GET_META_DATA)
        }
        flags.metaData?.getString(META_APPROVED_BUSINESS)?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    // Official Xiaomi docs call this a time-consuming provider query. Never block
    // the UI/service main thread; until a fresh result is available, fail closed.
    private fun hasFocusPermission(ctx: Context): Boolean {
        val now = SystemClock.elapsedRealtime()
        cachedFocus?.let { (then, granted) ->
            if (now >= then && now - then < CACHE_MS) return granted
        }
        if (focusChecking.compareAndSet(false, true)) {
            runCatching {
                focusExecutor.execute {
                    try {
                        val granted = runCatching {
                            val extras = Bundle().apply { putString("package", ctx.packageName) }
                            ctx.contentResolver.call(Uri.parse(FOCUS_URI), "canShowFocus", null, extras)
                                ?.getBoolean("canShowFocus", false) == true
                        }.getOrDefault(false)
                        cachedFocus = SystemClock.elapsedRealtime() to granted
                    } finally {
                        focusChecking.set(false)
                    }
                }
            }.onFailure { focusChecking.set(false) }
        }
        return false
    }

    fun detect(
        ctx: Context,
        nm: NotificationManager,
        preferredStyle: String = readSnapshotStore()?.settings?.resolvedLiveStyleMode() ?: LIVE_STYLE_AUTO,
    ): Pair<LivePresentation, String?> {
        val rom = rom()
        val business = if (rom == LiveRom.HYPEROS) approvedBusiness(ctx) else null
        val protocol = if (rom == LiveRom.HYPEROS) {
            runCatching { Settings.System.getInt(ctx.contentResolver, FOCUS_KEY, 0) }.getOrDefault(0)
        } else 0
        // Do not call Xiaomi's slow provider unless the approved business is present.
        val focus = protocol > 0 && business != null && hasFocusPermission(ctx)
        val promoted = Build.VERSION.SDK_INT >= 36 &&
            runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
        val mode = chooseLivePresentation(
            LiveSignals(
                rom = rom,
                sdk = Build.VERSION.SDK_INT,
                canPromote = promoted,
                islandProtocol = protocol,
                focusGranted = focus,
                islandApproved = business != null,
                islandSupported = protocol >= 3 && systemPropertyBoolean("persist.sys.feature.island", false),
                magicOs = rom == LiveRom.HONOR && isMagicOs(),
                preferredStyle = preferredStyle,
            ),
        )
        return mode to business
    }

    fun channelLabel(mode: LivePresentation): String = when (mode) {
        LivePresentation.COLOROS_FLUID -> "ColorOS 流体云"
        LivePresentation.HONOR_YOYO -> "荣耀 YOYO / 灵动胶囊"
        LivePresentation.HYPEROS_ISLAND -> "小米超级岛"
        LivePresentation.HYPEROS_FOCUS -> "澎湃焦点通知"
        LivePresentation.AOSP_PROMOTED -> "Android 原生实况"
        LivePresentation.STANDARD -> "标准常驻通知"
    }

    fun status(ctx: Context, nm: NotificationManager): String {
        val preferredStyle = readSnapshotStore()?.settings?.resolvedLiveStyleMode() ?: LIVE_STYLE_AUTO
        val (mode, _) = detect(ctx, nm, preferredStyle)
        if (preferredStyle == LIVE_STYLE_STANDARD) {
            return "已切换为标准常驻通知"
        }
        return when (mode) {
            LivePresentation.HYPEROS_ISLAND -> "小米超级岛协议与授权已就绪，支持状态栏实时倒计时"
            LivePresentation.HYPEROS_FOCUS -> "澎湃焦点通知已就绪，支持卡片进度与快捷勿扰"
            LivePresentation.COLOROS_FLUID -> "ColorOS 流体云（实况更新）已就绪，支持双槽无缝切换"
            LivePresentation.HONOR_YOYO -> if (Build.VERSION.SDK_INT >= 36) {
                "荣耀 MagicOS 实况与灵动胶囊已就绪"
            } else {
                "荣耀 MagicOS 常驻胶囊模式已就绪（含原生倒计时）"
            }
            LivePresentation.AOSP_PROMOTED -> "Android 16 原生实时更新已就绪"
            LivePresentation.STANDARD -> {
                val nativeOff = Build.VERSION.SDK_INT >= 36 &&
                    !runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
                val prefix = if (nativeOff) "实时更新开关还没开；" else ""
                prefix + when (rom()) {
                    LiveRom.HYPEROS -> "当前使用标准通知（超级岛需正式业务白名单）"
                    LiveRom.COLOROS -> "当前使用标准通知（可在系统设置开启实况/流体云）"
                    LiveRom.HONOR -> "当前使用标准通知（可在系统设置开启通知与实况）"
                    LiveRom.AOSP -> "当前使用标准通知（Android 16+ 支持原生实况胶囊）"
                }
            }
        }
    }
}

/** Encapsulate API 33 package-info overload to avoid a deprecation in newer SDKs. */
private object ContextFlags {
    fun applicationMetadata(ctx: Context): android.content.pm.ApplicationInfo =
        ctx.packageManager.getApplicationInfo(
            ctx.packageName,
            android.content.pm.PackageManager.ApplicationInfoFlags.of(
                android.content.pm.PackageManager.GET_META_DATA.toLong(),
            ),
        )
}
