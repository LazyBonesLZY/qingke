package cn.lazzyy.qingke.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.util.Log
import cn.lazzyy.qingke.QingkeApp
import kotlinx.serialization.json.Json

private const val QUIET_PREFS = "qingke_course_quiet"
private const val QUIET_STATE_KEY = "saved_state"
private const val QUIET_TAG = "QingkeQuiet"
private val quietLock = Any()
private val quietJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

actual fun hasDndPolicyAccess(): Boolean {
    if (!QingkeApp.ready()) return false
    val nm = QingkeApp.app.getSystemService(NotificationManager::class.java) ?: return false
    return runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
}

actual fun openDndPolicySettings() {
    if (!QingkeApp.ready()) return
    val ctx = QingkeApp.app
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
        .onFailure { Log.w(QUIET_TAG, "Open DND policy settings failed", it) }
}

internal fun isDndCurrentlyActive(context: Context): Boolean {
    val nm = context.getSystemService(NotificationManager::class.java) ?: return false
    if (!runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)) return false
    val filter = runCatching { nm.currentInterruptionFilter }.getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)
    return filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
        filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
}

/** 通知快捷按钮：切换系统勿扰（遵循完全/优先勿扰设置），仅在已授勿扰权限时生效。 */
internal fun toggleQuickDnd(context: Context): Boolean {
    val nm = context.getSystemService(NotificationManager::class.java) ?: return false
    if (!runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)) return false
    val totalDnd = readSnapshotStore()?.settings?.classQuietTotalDnd == true
    val target = if (isDndCurrentlyActive(context)) {
        NotificationManager.INTERRUPTION_FILTER_ALL
    } else if (totalDnd) {
        NotificationManager.INTERRUPTION_FILTER_NONE
    } else {
        NotificationManager.INTERRUPTION_FILTER_PRIORITY
    }
    return runCatching {
        nm.setInterruptionFilter(target)
        true
    }.onFailure {
        Log.w(QUIET_TAG, "Toggle DND failed", it)
    }.getOrDefault(false)
}

actual fun syncCourseQuiet(
    activeSessionKey: String?,
    enabled: Boolean,
    mode: String,
    dnd: Boolean,
    muteMedia: Boolean,
    totalDnd: Boolean,
) {
    if (!QingkeApp.ready()) return
    val ctx = QingkeApp.app
    synchronized(quietLock) {
        runCatching {
            val audio = ctx.getSystemService(AudioManager::class.java) ?: return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            val prefs = ctx.getSharedPreferences(QUIET_PREFS, Context.MODE_PRIVATE)
            val saved = prefs.getString(QUIET_STATE_KEY, null)?.let { raw ->
                runCatching { quietJson.decodeFromString(QuietSavedState.serializer(), raw) }.getOrNull()
            } ?: QuietSavedState()

            val hasDnd = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
            val device = DeviceAudioState(
                ringerMode = audio.ringerMode,
                dndFilter = if (hasDnd) {
                    runCatching { nm.currentInterruptionFilter }.getOrDefault(DND_FILTER_ALL)
                } else DND_FILTER_ALL,
                mediaVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC),
                hasDndAccess = hasDnd,
            )
            val action = reconcileCourseQuiet(
                policy = QuietPolicy(
                    enabled = enabled,
                    mode = mode,
                    dnd = dnd,
                    muteMedia = muteMedia,
                    totalDnd = totalDnd,
                ),
                inClassSessionKey = activeSessionKey,
                device = device,
                saved = saved,
            )
            // 先落盘恢复基线，再动系统音量/勿扰：哪怕中间被杀也能在课后恢复。
            var persistedState = action.nextState
            if (persistedState != saved) {
                prefs.edit()
                    .putString(QUIET_STATE_KEY, quietJson.encodeToString(QuietSavedState.serializer(), persistedState))
                    .apply()
            }
            // 先调勿扰再调响铃模式，防止部分 ROM 切勿扰时联动重置 ringerMode；
            // 完全勿扰（DND_FILTER_NONE）进入阶段不会同时下发 setRingerMode，避免与系统互相覆盖。
            var dndFailed = false
            action.setDndFilter?.let { filter ->
                if (hasDnd) {
                    runCatching { nm.setInterruptionFilter(filter) }
                        .onFailure {
                            dndFailed = true
                            Log.w(QUIET_TAG, "Apply DND filter $filter failed", it)
                        }
                }
            }
            var ringerFailed = false
            action.setRingerMode?.let { ringer ->
                // 避免在完全勿扰生效期间再次覆写 ringerMode 破坏 INTERRUPTION_FILTER_NONE
                val skipForTotalDnd = persistedState.active && action.setDndFilter == DND_FILTER_NONE && !dndFailed
                if (!skipForTotalDnd) {
                    runCatching { audio.ringerMode = ringer }
                        .onFailure {
                            ringerFailed = true
                            Log.w(QUIET_TAG, "Apply ringer mode $ringer failed", it)
                        }
                }
            }
            var mediaFailed = false
            action.setMediaVolume?.let { vol ->
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, vol.coerceIn(0, max), 0) }
                    .onFailure {
                        mediaFailed = true
                        Log.w(QUIET_TAG, "Apply media volume $vol failed", it)
                    }
            }
            if (persistedState.active && (dndFailed || ringerFailed || mediaFailed)) {
                val adjusted = persistedState.copy(
                    savedDndFilter = if (dndFailed) null else persistedState.savedDndFilter,
                    appliedDndFilter = if (dndFailed) null else persistedState.appliedDndFilter,
                    savedRingerMode = if (ringerFailed || (dndFailed && action.setRingerMode == null)) null else persistedState.savedRingerMode,
                    appliedRingerMode = if (ringerFailed || (dndFailed && action.setRingerMode == null)) null else persistedState.appliedRingerMode,
                    savedMediaVolume = if (mediaFailed) null else persistedState.savedMediaVolume,
                    appliedMediaVolume = if (mediaFailed) null else persistedState.appliedMediaVolume,
                )
                if (adjusted != persistedState) {
                    persistedState = adjusted
                    prefs.edit()
                        .putString(QUIET_STATE_KEY, quietJson.encodeToString(QuietSavedState.serializer(), adjusted))
                        .apply()
                }
            }
        }.onFailure { Log.w(QUIET_TAG, "Sync course quiet failed", it) }
    }
}
