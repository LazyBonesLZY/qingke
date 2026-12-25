package cn.lazzyy.qingke.data

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentProviderClient
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.shared.R
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.Executors

/**
 * OEM 实况通知适配器：
 * - 小米 HyperOS 2/3：焦点通知与超级岛（miui.focus.param + miui.focus.pics + miui.focus.actions），
 *   使用原生 timerInfo 实现系统层秒级倒计时，并在未获白名单时严格保持不注入私有字段。
 * - OPPO / OnePlus / realme：T/TAF 283-2025 IntelligentIntent 客户端共享协议（配置凭证后启用）。
 *
 * 所有厂商通道均在子线程串行执行，任何异常或拒收均保留标准 Android 通知。
 */
private const val TAG = "QingkeLiveOEM"
private const val OEM_PREFS = "qingke_live_oem"
private const val HYPEROS_SEQUENCE = "hyperos_focus_sequence"
private const val OPPO_ACTIVE_INTENT = "oppo_active_intent"
private const val OPPO_SHARE_AUTHORITY_FALLBACK = "IntelligentIntent"
private const val MIUI_FOCUS_PARAM = "miui.focus.param"
private const val MIUI_FOCUS_PICS = "miui.focus.pics"
private const val MIUI_FOCUS_ACTIONS = "miui.focus.actions"
private const val MIUI_PIC_APP_ICON = "miui.focus.pic_app_icon"
private const val MIUI_PIC_APP_ICON_DARK = "miui.focus.pic_app_icon_dark"
private const val MIUI_PIC_SMALL = "miui.focus.pic_small"
private const val MIUI_PIC_SMALL_DARK = "miui.focus.pic_small_dark"
private const val MIUI_ACTION_DND = "miui.focus.action_dnd"

private val oemExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "qingke-live-oem").apply { isDaemon = true }
}
private val deliveryLock = Any()
private val lifecycle = LiveOemLifecycle()
@Volatile
private var activeOppoPrivateTicket: LiveOemLifecycle.Ticket? = null

/** 将小米 HyperOS 2/3 焦点通知与超级岛扩展参数附加到通知上（支持系统原生 timerInfo 倒计时与快捷勿扰）。 */
internal fun attachHyperOsFocusExtras(
    context: Context,
    notification: Notification,
    title: String,
    detail: String,
    statusText: String,
    progress: Float,
    startMillis: Long,
    endMillis: Long,
    nowMillis: Long,
    approvedBusiness: String,
    islandSupported: Boolean,
    countdownEnabled: Boolean,
    compactCourse: String = "",
    compactRoom: String = "",
    dndLabel: String = "开启勿扰",
    dndIntent: PendingIntent? = null,
) {
    require(approvedBusiness.isNotBlank())

    val prefs = context.getSharedPreferences(OEM_PREFS, Context.MODE_PRIVATE)
    val sequence = maxOf(prefs.getLong(HYPEROS_SEQUENCE, 0L), nowMillis) + 1L
    prefs.edit().putLong(HYPEROS_SEQUENCE, sequence).apply()

    val inClass = nowMillis >= startMillis
    val deadlineMillis = if (inClass) endMillis else startMillis
    val remainingMillis = deadlineMillis - nowMillis
    if (remainingMillis <= 0L) return
    val remainingMinutes = ((remainingMillis - 1L) / 60_000L + 1L).coerceAtLeast(1L)
    val percent = (progress * 100f).toInt().coerceIn(0, 100)
    val shortStatus = if (inClass) "上课中" else "即将上课"
    val targetLabel = if (inClass) "下课" else "上课"
    val countdown = statusText.ifBlank { "距$targetLabel${remainingMinutes}分" }
    val timeoutMinutes = ((remainingMillis + 59_999L) / 60_000L).toInt().coerceIn(1, 720)
    val courseLabel = compactCourse.ifBlank { title }.take(24)
    val roomLabel = compactRoom.takeIf { it.isNotBlank() && it != "教室待定" }.orEmpty().take(18)

    val timerJson = JSONObject().apply {
        put("timerType", if (countdownEnabled) -1 else 0)
        put("timerWhen", if (countdownEnabled) deadlineMillis else 0L)
        put("timerTotal", 0L)
        put("timerSystemCurrent", if (countdownEnabled) nowMillis else 0L)
    }

    val baseInfo = JSONObject()
        .put("type", 2)
        .put("title", title.take(36))
        .put("content", detail.take(96))
        .put("subTitle", "")
        .put("extraTitle", "")
        .put("specialTitle", "")
        .put("subContent", "")
        .put("picFunction", "")
        .put("showDivider", true)
        .put("showContentDivider", false)
        .put("colorTitle", "#111111")
        .put("colorTitleDark", "#FFFFFF")
        .put("colorContent", "#333333")
        .put("colorContentDark", "#CCCCCC")

    val hintInfo = JSONObject()
        .put("type", 2)
        .put("content", if (inClass) "距离下课" else "即将上课")
        .put("title", if (countdownEnabled) "" else countdown)
        .put("subContent", if (roomLabel.isNotBlank()) "教室" else "")
        .put("subTitle", roomLabel)
        .put("colorContent", "#666666")
        .put("colorContentDark", "#AAAAAA")
        .put("colorTitle", "#222222")
        .put("colorTitleDark", "#EEEEEE")
        .put("colorSubContent", "#666666")
        .put("colorSubContentDark", "#AAAAAA")
        .put("colorSubTitle", "#222222")
        .put("colorSubTitleDark", "#EEEEEE")
        .put("timerInfo", timerJson)

    if (dndIntent != null) {
        hintInfo.put(
            "actionInfo",
            JSONObject()
                .put("actionTitle", dndLabel)
                .put("action", MIUI_ACTION_DND),
        )
        notification.extras.putBundle(
            MIUI_FOCUS_ACTIONS,
            Bundle().apply {
                putParcelable(
                    MIUI_ACTION_DND,
                    Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_action_dnd),
                        dndLabel,
                        dndIntent,
                    ).build(),
                )
            },
        )
    }

    val paramV2 = JSONObject()
        .put("protocol", 1)
        .put("business", approvedBusiness)
        .put("enableFloat", !inClass)
        .put("islandFirstFloat", inClass)
        .put("updatable", true)
        .put("timeout", timeoutMinutes)
        .put("outEffectSrc", "outer_glow")
        .put("reopen", "reopen")
        // filterWhenNoPermission=false：焦点权限未开时保留常规通知兜底。
        .put("filterWhenNoPermission", false)
        .put("orderId", "qingke-$startMillis")
        .put("sequence", sequence)
        .put("ticker", "$shortStatus · $courseLabel".take(32))
        .put("aodTitle", courseLabel)
        .put("baseInfo", baseInfo)
        .put("picInfo", JSONObject().put("type", 1).put("pic", ""))
        .put("extraInfo", JSONObject().put("courseProgress", percent))
        .put("hintInfo", hintInfo)

    if (islandSupported) {
        val leftArea = JSONObject()
            .put("type", 1)
            .put(
                "textInfo",
                JSONObject()
                    .put("title", courseLabel)
                    .put("content", "")
                    .put("showHighlightColor", false)
                    .put("narrowFont", false),
            )
        val bigIsland = JSONObject()
            .put("templateNo", if (countdownEnabled) 6 else 2)
            .put("imageTextInfoLeft", leftArea)
            .put(
                "textInfo",
                JSONObject()
                    .put("frontTitle", "")
                    .put("title", if (countdownEnabled) "" else roomLabel.ifBlank { shortStatus })
                    .put("content", "")
                    .put("showHighlightColor", false)
                    .put("narrowFont", false),
            )
        if (countdownEnabled) {
            bigIsland.put(
                "sameWidthDigitInfo",
                JSONObject()
                    .put("content", "后$targetLabel")
                    .put("showHighlightColor", false)
                    .put("timerInfo", timerJson),
            )
        }
        val island = JSONObject()
            .put("islandProperty", 1)
            .put("islandTimeout", ((remainingMillis + 999L) / 1_000L).toInt().coerceIn(60, 43_200))
            .put("bigIslandArea", bigIsland)
            .put(
                "smallIslandArea",
                JSONObject().put(
                    "picInfo",
                    JSONObject()
                        .put("type", 1)
                        .put("pic", MIUI_PIC_SMALL)
                        .put("picDark", MIUI_PIC_SMALL_DARK),
                ),
            )
        paramV2.put("param_island", island)
    }

    notification.extras.putString(MIUI_FOCUS_PARAM, JSONObject().put("param_v2", paramV2).toString())
    val icon = Icon.createWithResource(context, R.drawable.ic_stat_live)
    notification.extras.putBundle(
        MIUI_FOCUS_PICS,
        Bundle().apply {
            putParcelable(MIUI_PIC_APP_ICON, icon)
            putParcelable(MIUI_PIC_APP_ICON_DARK, icon)
            putParcelable(MIUI_PIC_SMALL, icon)
            putParcelable(MIUI_PIC_SMALL_DARK, icon)
        },
    )
}

internal fun oppoConfiguredLiveStatus(context: Context): String? {
    if (!isColorOsFamily()) return null
    return if (readOppoConfig(context) != null) {
        "已配置 ColorOS 本地流体云；授权与展示由系统决定，失败保留上课通知"
    } else null
}

internal fun systemProperty(name: String): String = runCatching {
    val type = Class.forName("android.os.SystemProperties")
    val get = type.getDeclaredMethod("get", String::class.java)
    (get.invoke(null, name) as? String).orEmpty()
}.getOrDefault("")

internal fun systemPropertyBoolean(name: String, default: Boolean): Boolean = runCatching {
    val type = Class.forName("android.os.SystemProperties")
    val getBoolean = type.getDeclaredMethod("getBoolean", String::class.java, Boolean::class.javaPrimitiveType!!)
    getBoolean.invoke(null, name, default) as? Boolean ?: default
}.getOrDefault(default)

/** Invalidate older frames BEFORE the accepted Android fallback is posted. */
internal fun beginOppoLive(context: Context, title: String, startMillis: Long, deadlineMillis: Long): LiveOemLifecycle.Ticket? {
    if (!isColorOsFamily()) return null
    return synchronized(deliveryLock) {
        activeOppoPrivateTicket = null
        lifecycle.begin("$title:$startMillis", deadlineMillis)
    }
}

internal fun isOppoPrivateLiveActive(key: String, nowMillis: Long): Boolean = synchronized(deliveryLock) {
    val ticket = activeOppoPrivateTicket ?: return@synchronized false
    ticket.key == key && lifecycle.isCurrent(ticket, nowMillis)
}

private fun canShowLive(context: Context, key: String): Boolean {
    if (!liveMasterEnabled()) return false
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
    if (context.getSharedPreferences(cn.lazzyy.qingke.LIVE_PREFS, Context.MODE_PRIVATE)
            .getString(cn.lazzyy.qingke.LIVE_DISMISSED_KEY, "") == key) return false
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(LIVE_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

/**
 * Optional private replacement AFTER a real Android notification has been accepted.
 * Queue acceptance never reports notification success, and this worker never republishes a fallback.
 */
internal fun publishOppoLive(
    context: Context,
    ticket: LiveOemLifecycle.Ticket?,
    title: String,
    detail: String,
    startMillis: Long,
    endMillis: Long,
    countdownEnabled: Boolean,
) {
    if (ticket == null) return
    val ctx = context.applicationContext
    val config = readOppoConfig(ctx)
    if (config == null) { endOppoFluidCloud(ctx); return }
    runCatching {
        oemExecutor.execute {
            runCatching {
                fun current(): Boolean {
                    val stillValid = synchronized(deliveryLock) {
                        lifecycle.isCurrent(ticket, System.currentTimeMillis())
                    }
                    return stillValid && canShowLive(ctx, ticket.key)
                }
                if (!current()) return@execute
                val prefs = ctx.getSharedPreferences(OEM_PREFS, Context.MODE_PRIVATE)
                val previous = prefs.getString(OPPO_ACTIVE_INTENT, null)?.let {
                    runCatching { JSONObject(it) }.getOrNull()
                }
                val entityId = UUID.nameUUIDFromBytes(ticket.key.toByteArray(StandardCharsets.UTF_8)).toString()
                val previousId = previous?.optJSONObject("intentEntity")?.optString("entityId")
                if (previous != null && previousId != entityId) {
                    if (!endOppoIntent(ctx, previous)) return@execute
                    prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
                }
                if (!hasOppoIntentPermission(ctx, config) || !current()) {
                    if (previous != null && previousId == entityId && endOppoIntent(ctx, previous)) {
                        prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
                    }
                    return@execute
                }
                val now = System.currentTimeMillis()
                if (!current()) return@execute
                val payload = JSONObject(buildOppoLiveIntent(config, ctx.packageName, entityId, entityId,
                    title, detail, startMillis, endMillis, now,
                    if (previousId == entityId) 1 else 0, countdownEnabled))
                if (!shareOppoIntent(ctx, payload)) {
                    if (previous != null && previousId == entityId && endOppoIntent(ctx, previous)) {
                        prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
                    }
                    return@execute
                }
                prefs.edit().putString(OPPO_ACTIVE_INTENT, payload.toString()).apply()
                val canShowNow = canShowLive(ctx, ticket.key)
                val accepted = synchronized(deliveryLock) {
                    if (canShowNow && lifecycle.isCurrent(ticket, System.currentTimeMillis())) {
                        activeOppoPrivateTicket = ticket
                        true
                    } else false
                }
                if (accepted) {
                    // 先解除 LiveForegroundService 对标准通知的前台绑定（STOP_FOREGROUND_REMOVE），再取消通知槽位，
                    // 彻底根除 ColorOS 私有流体云与标准常驻通知双份并存的问题。
                    cn.lazzyy.qingke.LiveForegroundService.detachForExternalChannel(ctx) {
                        synchronized(deliveryLock) {
                            activeOppoPrivateTicket == ticket && lifecycle.isCurrent(ticket, System.currentTimeMillis())
                        } && canShowLive(ctx, ticket.key)
                    }
                } else if (endOppoIntent(ctx, payload)) {
                    prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
                }
            }.onFailure { Log.w(TAG, "ColorOS private update failed; accepted Android notice retained", it) }
        }
    }.onFailure { Log.w(TAG, "Queue ColorOS private update failed; Android notice retained", it) }
}

internal fun endOppoFluidCloud(context: Context) {
    if (!isColorOsFamily()) return
    synchronized(deliveryLock) {
        activeOppoPrivateTicket = null
        lifecycle.cancel()
    }
    val ctx = context.applicationContext
    runCatching {
        oemExecutor.execute {
            runCatching {
                val prefs = ctx.getSharedPreferences(OEM_PREFS, Context.MODE_PRIVATE)
                val raw = prefs.getString(OPPO_ACTIVE_INTENT, null) ?: return@execute
                val active = runCatching { JSONObject(raw) }.getOrNull() ?: run {
                    prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
                    return@execute
                }
                if (endOppoIntent(ctx, active)) prefs.edit().remove(OPPO_ACTIVE_INTENT).apply()
            }.onFailure { Log.w(TAG, "End ColorOS private update failed; recovery record retained", it) }
        }
    }.onFailure { Log.w(TAG, "Queue ColorOS end failed; recovery record retained", it) }
}

private fun readOppoConfig(context: Context): OppoFluidCloudConfig? = runCatching {
    val info = if (Build.VERSION.SDK_INT >= 33) {
        context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
    }
    val metadata = info.metaData ?: return null
    val intentName = metadata.getString("cn.lazzyy.qingke.OPPO_FLUID_CLOUD_INTENT_NAME").orEmpty().trim()
    val intentVersion = metadata.getString("cn.lazzyy.qingke.OPPO_FLUID_CLOUD_INTENT_VERSION").orEmpty().trim()
    val serviceIds = metadata.getString("cn.lazzyy.qingke.OPPO_FLUID_CLOUD_SERVICE_IDS")
        .orEmpty().split(',', ';').map { it.trim() }.filter { it.isNotBlank() }
    fun readInt(name: String): Int {
        if (!metadata.containsKey(name)) return -1
        val intVal = metadata.getInt(name, Int.MIN_VALUE)
        if (intVal != Int.MIN_VALUE) return intVal
        return metadata.getString(name)?.trim()?.toIntOrNull() ?: -1
    }
    val upcoming = readInt("cn.lazzyy.qingke.OPPO_MILESTONE_UPCOMING")
    val ongoing = readInt("cn.lazzyy.qingke.OPPO_MILESTONE_ONGOING")
    val ended = readInt("cn.lazzyy.qingke.OPPO_MILESTONE_ENDED")
    OppoFluidCloudConfig(intentName, intentVersion, serviceIds, upcoming, ongoing, ended).takeIf { it.complete }
}.onFailure { Log.w(TAG, "Read OPPO Fluid Cloud config failed", it) }.getOrNull()

private fun hasOppoIntentPermission(context: Context, config: OppoFluidCloudConfig): Boolean {
    if (runCatching {
            Settings.Global.getInt(context.contentResolver, "support_intelligent_intent", 0) <= 0
        }.getOrDefault(true)
    ) return false

    val authority = Settings.Global.getString(context.contentResolver, "intelligent_intent_authorities")
        ?.takeIf { it.isNotBlank() } ?: OPPO_SHARE_AUTHORITY_FALLBACK
    return withOppoProvider(context, authority) { client ->
        val featureArgs = JSONObject()
            .put("enableIntelligentIntent", JSONArray())
            .put("userAcceptShareIntent", JSONArray().put(config.intentName))
            .put("querySupportIntent", JSONArray().put(config.intentName))
        val result = client.call(
            "queryFeature",
            "enableIntelligentIntent,userAcceptShareIntent,querySupportIntent",
            Bundle().apply { putString("featureArgs", featureArgs.toString()) },
        ) ?: return@withOppoProvider false
        oppoFeaturesAllowShare(result.getString("result"), config)
    } ?: false
}

private fun shareOppoIntent(context: Context, payload: JSONObject): Boolean {
    val authority = Settings.Global.getString(context.contentResolver, "intelligent_intent_authorities")
        ?.takeIf { it.isNotBlank() } ?: OPPO_SHARE_AUTHORITY_FALLBACK
    return withOppoProvider(context, authority) { client ->
        val result = client.call("shareIntent", null, Bundle().apply {
            putString("intentData", payload.toString())
        }) ?: return@withOppoProvider false
        val response = result.getString("result")?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?: return@withOppoProvider false
        response.optInt("code", -1) == 0
    } ?: false
}

private fun endOppoIntent(context: Context, active: JSONObject): Boolean {
    val ending = runCatching {
        JSONObject(active.toString()).apply {
            put("timestamp", System.currentTimeMillis())
            optJSONObject("intentAction")?.put("actionStatus", 2)
            val endedCode = optJSONObject("extra")?.optInt("milestoneEndedCode", -1) ?: -1
            optJSONObject("intentEntity")?.optJSONObject("milestone")?.apply {
                put("text", "completed")
                if (endedCode >= 0) put("code", endedCode)
            }
        }
    }.getOrNull() ?: return false
    return runCatching { shareOppoIntent(context, ending) }
        .onFailure { Log.w(TAG, "End OPPO Fluid Cloud failed", it) }
        .getOrDefault(false)
}

private inline fun <T> withOppoProvider(
    context: Context,
    authority: String,
    block: (ContentProviderClient) -> T,
): T? {
    val client = runCatching { context.contentResolver.acquireUnstableContentProviderClient(authority) }
        .onFailure { Log.w(TAG, "Acquire IntelligentIntent provider failed", it) }
        .getOrNull() ?: return null
    return try {
        block(client)
    } catch (error: Exception) {
        Log.w(TAG, "IntelligentIntent provider call failed", error)
        null
    } finally {
        ignoreRequestFailure { client.close() }
    }
}

private fun isColorOsFamily(): Boolean {
    val brand = Build.BRAND.orEmpty()
    val manufacturer = Build.MANUFACTURER.orEmpty()
    val knownBrand = listOf("oppo", "oneplus", "realme").any {
        brand.contains(it, ignoreCase = true) || manufacturer.contains(it, ignoreCase = true)
    }
    return knownBrand || systemProperty("ro.build.version.opporom").isNotBlank() ||
        systemProperty("ro.build.version.oplusrom").isNotBlank()
}
