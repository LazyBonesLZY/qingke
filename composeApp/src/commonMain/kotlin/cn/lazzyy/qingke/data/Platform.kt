package cn.lazzyy.qingke.data

import androidx.compose.ui.graphics.ImageBitmap
import io.ktor.client.HttpClient

expect fun createHttpClient(): HttpClient

expect fun createBareHttpClient(): HttpClient

expect fun rsaEncrypt(password: String, modulusB64: String, exponentB64: String): String

expect fun lyuapEncrypt(password: String, modulusHex: String, exponentHex: String): String

expect fun md5Hex(text: String): String

expect fun decodeImageBytes(bytes: ByteArray): ImageBitmap

internal expect fun decodePngGray(bytes: ByteArray): GrayPng?

internal expect fun saveReloginSecret(studentId: String, password: String)

internal expect fun loadReloginSecret(): Pair<String, String>?

internal expect fun clearReloginSecret()

expect fun readStore(name: String): String?

expect fun writeStore(name: String, value: String)

expect fun notifyLiveClass(
    title: String,
    detail: String,
    progress: Float,
    etaMinutes: Int,
    startMillis: Long,
    endMillis: Long,
    countdownEnabled: Boolean,
    nowMillis: Long,
    chipMode: String = LIVE_CHIP_COUNTDOWN,
    compactCourse: String = "",
    compactRoom: String = "",
): Boolean

/** Bounded retry shared by app, alarm and service; denied/dismissed notices wait until class end. */
internal expect fun livePostFailureWake(title: String, startMillis: Long, endMillis: Long): Long

expect fun refreshHomeWidgets()

enum class HomeWidgetKind(val title: String, val summary: String) {
    Day("今日课程小组件", "展示当天课表、上课中与下一节提醒"),
    TodayTomorrow("今明双栏小组件", "左侧今天、右侧明天，一次看清两天安排"),
    Week("一周课表小组件", "桌面直观查看整周网格与节假日标记"),
    Square("方形课程卡片", "小尺寸桌面卡片，一眼看当前或下一节课"),
    Month("月历课表小组件", "整月日历与每日课程色点一览"),
}

/** 当前系统/桌面启动器是否支持应用内一键固定小组件（Android 8+ 支持）。 */
expect fun canPinHomeWidgets(): Boolean

/** 请求系统桌面固定指定类型小组件；返回是否成功发起请求。 */
expect fun requestPinHomeWidget(kind: HomeWidgetKind): Boolean

expect fun cancelLiveClass()

/** 排下一次后台更新上课通知的时刻；null 就撤掉。 */
expect fun scheduleLiveWake(atMillis: Long?)

expect fun scheduleTomorrowReminder(enabled: Boolean)

/** Run the same foreground refresh service on every Android vendor while Live is active. */
expect fun setLiveForeground(active: Boolean)

expect fun resetLiveDismiss()

/** 实时通知与保活权限诊断快照，用于在设置页直观展示并一键跳转。 */
data class LiveDiagnostics(
    val romLabel: String = "桌面端",
    val channelLabel: String = "桌面预览",
    val notificationGranted: Boolean = false,
    val promotedSupported: Boolean = false,
    val promotedGranted: Boolean = false,
    val exactAlarmGranted: Boolean = true,
    val batteryWhitelisted: Boolean = true,
    /** 系统明确限制了后台活动（ActivityManager.isBackgroundRestricted）。 */
    val backgroundRestricted: Boolean = false,
    /** ColorOS / HyperOS / MagicOS 私有「完全允许后台行为 / 自启动」无法由标准 Android API 读取，不能误报绿勾。 */
    val oemBackgroundUnverifiable: Boolean = false,
    val isColorOs: Boolean = false,
    val dndGranted: Boolean = false,
)

expect fun liveUpdateStatus(leadMinutes: Int = DefaultRemindLeadMinutes): String

expect fun liveDiagnostics(): LiveDiagnostics

expect fun openLiveUpdateSettings()

expect fun openExactAlarmSettings()

expect fun openBatteryWhitelistSettings()

/** 跳转厂商自启动管理页（ColorOS / HyperOS / MagicOS），不支持时回退至应用详情页。 */
expect fun openAutoStartSettings()

expect fun openUrl(url: String)

expect fun copyToClipboard(text: String)

expect fun clearCookieStore()

expect fun currentCookies(): List<Pair<String, String>>

expect fun requestLiveUpdatePermission(fromUser: Boolean = false)

/** 后台保活状态文案：电池白名单 + 精确闹钟。 */
expect fun liveKeepaliveStatus(): String

expect fun openKeepaliveSettings()

/** 系统勿扰权限是否已授予（上课自动静音/勿扰用）。 */
expect fun hasDndPolicyAccess(): Boolean

/** 跳转系统勿扰权限设置页。 */
expect fun openDndPolicySettings()

/** 根据当前是否正在上课，执行或恢复上课自动静音/勿扰状态。 */
expect fun syncCourseQuiet(
    activeSessionKey: String?,
    enabled: Boolean,
    mode: String,
    dnd: Boolean,
    muteMedia: Boolean,
    totalDnd: Boolean = false,
)

/** 跨 JVM/Android 平台的轻量互斥锁，避免非挂起清理路径自旋等待协程 Mutex。 */
internal expect fun <T> platformSynchronized(lock: Any, block: () -> T): T

/** 按 GB18030 解码字节（用于 UTF-8 解码失败时的强智老系统回退）。 */
internal expect fun decodeGb18030(bytes: ByteArray): String
