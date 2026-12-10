package cn.edu.gzus.qingke

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import cn.edu.gzus.qingke.data.LIVE_CHIP_COUNTDOWN
import cn.edu.gzus.qingke.data.activeClassSessionKey
import cn.edu.gzus.qingke.data.cancelLiveClass
import cn.edu.gzus.qingke.data.clearLivePostedFrameCache
import cn.edu.gzus.qingke.data.dateTimeAt
import cn.edu.gzus.qingke.data.isLiveStageTimeout
import cn.edu.gzus.qingke.data.liveMasterEnabled
import cn.edu.gzus.qingke.data.liveNotice
import cn.edu.gzus.qingke.data.livePostFailureWake
import cn.edu.gzus.qingke.data.liveTiming
import cn.edu.gzus.qingke.data.nextLiveWake
import cn.edu.gzus.qingke.data.notifyLiveClass
import cn.edu.gzus.qingke.data.readLiveTestWindow
import cn.edu.gzus.qingke.data.readSnapshotStore
import cn.edu.gzus.qingke.data.resolvedClassQuietMode
import cn.edu.gzus.qingke.data.resolvedLiveChipMode
import cn.edu.gzus.qingke.data.scheduleLiveWake
import cn.edu.gzus.qingke.data.setLiveForeground
import cn.edu.gzus.qingke.data.syncCourseQuiet
import cn.edu.gzus.qingke.data.toggleQuickDnd
import cn.edu.gzus.qingke.data.writeLiveTestWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal const val LIVE_PREFS = "qingke_live"
internal const val LIVE_DISMISSED_KEY = "dismissed"
internal const val EXTRA_LIVE_DISMISS = "dismiss_key"
internal const val EXTRA_LIVE_DEADLINE = "dismiss_deadline"

internal const val ACTION_LIVE_TICK = "cn.edu.gzus.qingke.LIVE_TICK"
internal const val ACTION_LIVE_DISMISS_SLOT_0 = "cn.edu.gzus.qingke.LIVE_DISMISS_0"
internal const val ACTION_LIVE_DISMISS_SLOT_1 = "cn.edu.gzus.qingke.LIVE_DISMISS_1"
internal const val ACTION_LIVE_CANCEL = "cn.edu.gzus.qingke.LIVE_CANCEL"
internal const val ACTION_LIVE_TOGGLE_DND = "cn.edu.gzus.qingke.LIVE_TOGGLE_DND"

class LiveDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        val action = intent.action
        val key = intent.getStringExtra(EXTRA_LIVE_DISMISS)
        val deadline = intent.getLongExtra(EXTRA_LIVE_DEADLINE, 0L)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    when (action) {
                        ACTION_LIVE_TOGGLE_DND -> {
                            toggleQuickDnd(appCtx)
                            clearLivePostedFrameCache()
                            runLiveTick()
                        }
                        ACTION_LIVE_CANCEL -> {
                            if (key != null) {
                                clearLivePostedFrameCache()
                                appCtx.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
                                    .edit()
                                    .putString(LIVE_DISMISSED_KEY, key)
                                    .apply()
                            }
                            runLiveTick()
                        }
                        else -> {
                            if (key == null) return@withTimeoutOrNull
                            // setTimeoutAfter 到点撤通知时系统也会发 deleteIntent。那是上课/下课的阶段切换，
                            // 不是用户划掉；当成划掉记下来，会把同一节课的「上课中」整节吞掉。
                            val timedOut = isLiveStageTimeout(System.currentTimeMillis(), deadline)
                            if (!timedOut) {
                                clearLivePostedFrameCache()
                                appCtx.getSharedPreferences(LIVE_PREFS, Context.MODE_PRIVATE)
                                    .edit()
                                    .putString(LIVE_DISMISSED_KEY, key)
                                    .apply()
                            }
                            runLiveTick()
                        }
                    }
                }
            } catch (error: Exception) {
                Log.w("QingkeLive", "Live action $action failed", error)
            } finally {
                pending.finish()
            }
        }
    }
}

/** 应用被划掉后，到点由系统叫醒这里更新或收起上课通知，再排下一次。 */
class LiveTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) { runCatching { runLiveTick() } }
            } finally {
                pending.finish()
            }
        }
    }
}

/** 当前该挂的通知参数；null = 不该挂。 */
internal data class LiveParams(
    val title: String,
    val detail: String,
    val progress: Float,
    val etaMinutes: Int,
    val startMillis: Long,
    val endMillis: Long,
    val countdownEnabled: Boolean,
    val chipMode: String = LIVE_CHIP_COUNTDOWN,
    val compactCourse: String = "",
    val compactRoom: String = "",
)

internal fun syncQuietFromStore(nowMs: Long) {
    val snap = readSnapshotStore() ?: return
    val settings = snap.settings
    val activeKey = snap.activeClassSessionKey(dateTimeAt(nowMs), nowMs)
    syncCourseQuiet(
        activeSessionKey = activeKey,
        enabled = settings.classQuietEnabled,
        mode = settings.resolvedClassQuietMode(),
        dnd = settings.classQuietDnd,
        muteMedia = settings.classQuietMuteMedia,
    )
}

/**
 * 现在该挂什么通知。测试窗口优先（它和真实课次走同一条通知路，只是窗口落盘
 * 在本地），其次真实课表，都没有就 null。前台服务与后台 tick 共用这一份判断，
 * 保证两条路算出的内容完全一致。
 */
internal fun currentLiveParams(nowMs: Long): LiveParams? {
    val snapshot = readSnapshotStore()
    if (snapshot?.settings?.liveCountdownEnabled == false) {
        writeLiveTestWindow(0L, 0L)
        return null
    }
    if (!liveMasterEnabled()) {
        writeLiveTestWindow(0L, 0L)
        return null
    }
    val chipMode = snapshot?.settings?.resolvedLiveChipMode() ?: LIVE_CHIP_COUNTDOWN
    val test = readLiveTestWindow()
    if (test != null && test.second > nowMs) {
        val (start, end) = test
        val timing = liveTiming(nowMs, start, end) ?: return null
        return LiveParams(
            title = "课程提醒（测试）",
            detail = "3-4节 · 测试教室",
            progress = ((nowMs - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f),
            etaMinutes = timing.remainingMinutes.toInt(),
            startMillis = start,
            endMillis = end,
            // 读不到存档时按默认值 true 处理，和 AppSettings 的默认值保持一致。
            countdownEnabled = snapshot?.settings?.liveCountdownEnabled != false,
            chipMode = chipMode,
            compactCourse = "流体云测试",
            compactRoom = "测试教室",
        )
    }
    if (test != null) {
        // 后台跑完的测试：清掉落盘窗口，别留永久陈旧文件。
        writeLiveTestWindow(0L, 0L)
    }
    val snap = snapshot ?: return null
    val notice = snap.liveNotice(dateTimeAt(nowMs), nowMs) ?: return null
    return LiveParams(
        title = notice.title,
        detail = notice.detail,
        progress = notice.progress,
        etaMinutes = notice.etaMinutes,
        startMillis = notice.startMillis,
        endMillis = notice.endMillis,
        countdownEnabled = snap.settings.liveCountdownEnabled,
        chipMode = chipMode,
        compactCourse = notice.compactCourse,
        compactRoom = notice.compactRoom,
    )
}

internal fun runLiveTick() {
    val nowMs = System.currentTimeMillis()
    syncQuietFromStore(nowMs)
    val params = currentLiveParams(nowMs)
    if (params != null) {
        val posted = notifyLiveClass(
            title = params.title,
            detail = params.detail,
            progress = params.progress,
            etaMinutes = params.etaMinutes,
            startMillis = params.startMillis,
            endMillis = params.endMillis,
            countdownEnabled = params.countdownEnabled,
            nowMillis = nowMs,
            chipMode = params.chipMode,
            compactCourse = params.compactCourse,
            compactRoom = params.compactRoom,
        )
        if (posted) {
            // 冷启动、开机恢复和应用更新广播也要进入同一条前台服务链路。
            setLiveForeground(true)
        }
        if (!posted) {
            // 通知权限/渠道关闭或用户已划掉当前课程时，不再每分钟空唤醒；
            // 到本节结束后再恢复下一节的调度。
            setLiveForeground(false)
            scheduleLiveWake(livePostFailureWake(params.title, params.startMillis, params.endMillis))
        } else {
            val timing = liveTiming(nowMs, params.startMillis, params.endMillis)
            scheduleLiveWake(timing?.deadlineMillis)
        }
        return
    }
    cancelLiveClass()
    scheduleLiveWake(readSnapshotStore()?.nextLiveWake(dateTimeAt(nowMs), nowMs))
}
