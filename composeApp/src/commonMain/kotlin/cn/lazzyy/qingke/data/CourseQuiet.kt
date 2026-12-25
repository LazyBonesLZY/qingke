package cn.lazzyy.qingke.data

import kotlinx.serialization.Serializable

/** 与 Android AudioManager / NotificationManager 常量对齐，保持 commonMain 零平台依赖。 */
internal const val AUDIO_RINGER_SILENT = 0
internal const val AUDIO_RINGER_VIBRATE = 1
internal const val AUDIO_RINGER_NORMAL = 2

internal const val DND_FILTER_ALL = 1
internal const val DND_FILTER_PRIORITY = 2
internal const val DND_FILTER_NONE = 3

internal data class QuietPolicy(
    val enabled: Boolean,
    val mode: String,
    val dnd: Boolean,
    val muteMedia: Boolean,
    val totalDnd: Boolean = false,
)

internal data class DeviceAudioState(
    val ringerMode: Int,
    val dndFilter: Int,
    val mediaVolume: Int,
    val hasDndAccess: Boolean,
)

@Serializable
internal data class QuietSavedState(
    val active: Boolean = false,
    val sessionKey: String = "",
    val savedRingerMode: Int? = null,
    val appliedRingerMode: Int? = null,
    val savedDndFilter: Int? = null,
    val appliedDndFilter: Int? = null,
    val savedMediaVolume: Int? = null,
    val appliedMediaVolume: Int? = null,
)

internal data class QuietAction(
    val setRingerMode: Int? = null,
    val setDndFilter: Int? = null,
    val setMediaVolume: Int? = null,
    val nextState: QuietSavedState,
) {
    val hasDeviceMutation: Boolean
        get() = setRingerMode != null || setDndFilter != null || setMediaVolume != null
}

/**
 * 上课自动静音 / 勿扰状态机：
 * - 上课进入窗口前先保存原始状态，再执行最小变更；
 * - 无勿扰权限时若选择静音模式，安全降级为仅振动，不抛 SecurityException；
 * - 课中若用户手动改过铃声、勿扰或媒体音量，放弃该项恢复权，尊重用户操作；
 * - 下课或关闭开关时，仅恢复仍由青课持有的项，并清空会话记录。
 */
internal fun reconcileCourseQuiet(
    policy: QuietPolicy,
    inClassSessionKey: String?,
    device: DeviceAudioState,
    saved: QuietSavedState,
): QuietAction {
    if (!policy.enabled || inClassSessionKey.isNullOrBlank()) {
        if (!saved.active) return QuietAction(nextState = QuietSavedState())
        val totalDndCoupled = saved.appliedDndFilter == DND_FILTER_NONE &&
            device.hasDndAccess &&
            device.dndFilter == DND_FILTER_NONE
        val restoreDnd = if (
            saved.savedDndFilter != null &&
            saved.appliedDndFilter != null &&
            device.hasDndAccess &&
            device.dndFilter == saved.appliedDndFilter
        ) saved.savedDndFilter else null
        val ringerStillOwned = saved.appliedRingerMode != null && (
            device.ringerMode == saved.appliedRingerMode ||
                (totalDndCoupled && (device.ringerMode == AUDIO_RINGER_SILENT || device.ringerMode == saved.savedRingerMode))
            )
        val restoreRinger = if (
            saved.savedRingerMode != null &&
            ringerStillOwned &&
            device.ringerMode != saved.savedRingerMode &&
            (saved.appliedRingerMode != AUDIO_RINGER_SILENT || device.hasDndAccess)
        ) saved.savedRingerMode else null
        val restoreMedia = if (
            saved.savedMediaVolume != null &&
            saved.appliedMediaVolume != null &&
            device.mediaVolume == saved.appliedMediaVolume
        ) saved.savedMediaVolume else null
        return QuietAction(
            setRingerMode = restoreRinger,
            setDndFilter = restoreDnd,
            setMediaVolume = restoreMedia,
            nextState = QuietSavedState(),
        )
    }

    if (saved.active) {
        // 课中或连堂期间检查用户是否手动改过系统状态；改过就不再在课后覆写。
        // 完全勿扰（INTERRUPTION_FILTER_NONE）在 Android 上与 ringerMode=SILENT 强耦合，
        // 只要勿扰仍由青课持有，系统联动的 SILENT（或未改动的原 ringerMode）不视为用户手动修改。
        val totalDndCoupled = saved.appliedDndFilter == DND_FILTER_NONE &&
            device.hasDndAccess &&
            device.dndFilter == DND_FILTER_NONE
        val keepRinger = saved.appliedRingerMode != null && (
            device.ringerMode == saved.appliedRingerMode ||
                (totalDndCoupled && (device.ringerMode == AUDIO_RINGER_SILENT || device.ringerMode == saved.savedRingerMode))
            )
        val keepDnd = saved.appliedDndFilter != null &&
            device.hasDndAccess &&
            device.dndFilter == saved.appliedDndFilter
        val keepMedia = saved.appliedMediaVolume != null && device.mediaVolume == saved.appliedMediaVolume
        return QuietAction(
            nextState = saved.copy(
                sessionKey = inClassSessionKey,
                savedRingerMode = if (keepRinger) saved.savedRingerMode else null,
                appliedRingerMode = if (keepRinger) saved.appliedRingerMode else null,
                savedDndFilter = if (keepDnd) saved.savedDndFilter else null,
                appliedDndFilter = if (keepDnd) saved.appliedDndFilter else null,
                savedMediaVolume = if (keepMedia) saved.savedMediaVolume else null,
                appliedMediaVolume = if (keepMedia) saved.appliedMediaVolume else null,
            ),
        )
    }

    val changeDnd = policy.dnd && device.hasDndAccess && device.dndFilter == DND_FILTER_ALL
    val targetDnd = if (policy.totalDnd) DND_FILTER_NONE else DND_FILTER_PRIORITY
    val setDnd = if (changeDnd) targetDnd else null
    // 完全勿扰会由系统强制静音，此时不再额外写入 ringerMode=VIBRATE 避免与 INTERRUPTION_FILTER_NONE 互相覆盖；
    // 同时保存课前响铃模式基线，下课退出完全勿扰后可靠恢复。
    val totalDndActive = setDnd == DND_FILTER_NONE ||
        (policy.dnd && policy.totalDnd && device.hasDndAccess && device.dndFilter == DND_FILTER_NONE)

    val desiredRinger = when {
        totalDndActive -> AUDIO_RINGER_SILENT
        policy.mode == QUIET_MODE_VIBRATE -> AUDIO_RINGER_VIBRATE
        device.hasDndAccess -> AUDIO_RINGER_SILENT
        else -> AUDIO_RINGER_VIBRATE
    }
    val changeRinger = device.ringerMode != desiredRinger &&
        !(desiredRinger == AUDIO_RINGER_VIBRATE && device.ringerMode == AUDIO_RINGER_SILENT)
    val setRinger = if (totalDndActive) null else if (changeRinger) desiredRinger else null
    val trackRingerForRestore = if (totalDndActive) {
        device.ringerMode != AUDIO_RINGER_SILENT
    } else {
        setRinger != null
    }
    val appliedRingerForState = if (trackRingerForRestore) desiredRinger else null

    val changeMedia = policy.muteMedia && device.mediaVolume > 0
    val setMedia = if (changeMedia) 0 else null

    return QuietAction(
        setRingerMode = setRinger,
        setDndFilter = setDnd,
        setMediaVolume = setMedia,
        nextState = QuietSavedState(
            active = true,
            sessionKey = inClassSessionKey,
            savedRingerMode = if (trackRingerForRestore) device.ringerMode else null,
            appliedRingerMode = appliedRingerForState,
            savedDndFilter = if (setDnd != null) device.dndFilter else null,
            appliedDndFilter = setDnd,
            savedMediaVolume = if (setMedia != null) device.mediaVolume else null,
            appliedMediaVolume = setMedia,
        ),
    )
}
