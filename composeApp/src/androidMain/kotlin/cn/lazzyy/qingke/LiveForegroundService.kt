package cn.lazzyy.qingke

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.data.LIVE_ID
import cn.lazzyy.qingke.data.LIVE_STEP_MILLIS
import cn.lazzyy.qingke.data.cancelAllLiveNotifications
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.endOppoFluidCloud
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.data.liveKeepaliveWakeAt
import cn.lazzyy.qingke.data.livePostFailureWake
import cn.lazzyy.qingke.data.liveRefreshDelayMillis
import cn.lazzyy.qingke.data.liveTiming
import cn.lazzyy.qingke.data.nextLiveWake
import cn.lazzyy.qingke.data.notifyLiveClass
import cn.lazzyy.qingke.data.readSnapshotStore
import cn.lazzyy.qingke.data.refreshHomeWidgets
import cn.lazzyy.qingke.data.resetLiveSlotState
import cn.lazzyy.qingke.data.scheduleLiveWake
import cn.lazzyy.qingke.shared.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 课程实时通知后台保活与零漂移刷新服务。
 *
 * 刷新可靠性设计：
 * 1. 前台服务单独挂低优先保活通知，真实课程实况通知带 `setTimeoutAfter` 独立投递，
 *    避免厂商冻结前台服务后遗留负数倒计时。
 * 2. 亮屏期间同时监听 `ACTION_TIME_TICK`、`ACTION_SCREEN_ON`、`ACTION_USER_PRESENT`，
 *    系统每分钟或亮屏解锁瞬间立刻校准通知文案与进度，杜绝息屏休眠导致的倒计时慢拍。
 * 3. 灭屏/Doze 下配合 `liveKeepaliveWakeAt`（每 9 分钟兜底校时 + 上下课精确边界闹钟）
 *    自动自愈，即便前台服务被厂商回收也能在关键节点重新拉起。
 */
class LiveForegroundService : Service() {
    // Service callbacks and loop cleanup share Main: an old loop cannot remove a newer notification.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var generation = 0L
    private var lastStartId = 0
    private var loopJob: Job? = null
    private var lastPhaseSignature = ""
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "$packageName:live",
        )?.apply { setReferenceCounted(false) }
    }

    // 亮屏、解锁、以及亮屏期间的系统整分广播，都会立刻校准通知，彻底消除 uptime delay 漂移。
    private val liveClockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (isRunning && lastStartId > 0) {
                restartLoop(lastStartId, skipFirstPost = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_TIME_TICK)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                liveClockReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.w(TAG, "Register live clock receiver failed", it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val fgsType = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        if (runCatching {
                ServiceCompat.startForeground(this, KEEPALIVE_ID, keepaliveNotification(), fgsType)
            }.onFailure { Log.w(TAG, "Start foreground failed", it) }.isFailure
        ) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val incomingPhase = intent?.getStringExtra(EXTRA_PHASE_KEY).orEmpty()
        val alreadyPosted = intent?.getBooleanExtra(EXTRA_ALREADY_POSTED, false) == true &&
            (incomingPhase.isBlank() || incomingPhase == activePhaseKey)
        if (incomingPhase.isNotBlank()) activePhaseKey = incomingPhase
        restartLoop(startId, skipFirstPost = alreadyPosted)
        return START_NOT_STICKY
    }

    private fun restartLoop(startId: Int, skipFirstPost: Boolean) {
        val runGeneration = ++generation
        loopJob?.cancel()
        loopJob = scope.launch { refreshLoop(runGeneration, startId, skipFirstPost = skipFirstPost) }
    }

    private fun postCurrent(nowMs: Long, params: LiveParams): Boolean =
        notifyLiveClass(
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

    /** 最低重要性：不进状态栏、折叠在静默区，仅用于维持前台刷新生命周期。 */
    private fun keepaliveNotification(): Notification {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(KEEPALIVE_CHANNEL, "上课提醒后台刷新", NotificationManager.IMPORTANCE_MIN).apply {
                description = "上课期间实时刷新倒计时与进度，关闭此渠道显示不影响课程通知"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        return NotificationCompat.Builder(this, KEEPALIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle("上课实况正在同步")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private suspend fun refreshLoop(runGeneration: Long, startId: Int, skipFirstPost: Boolean = false) {
        var failureWake: Long? = null
        var skipPost = skipFirstPost
        try {
            while (scope.isActive && generation == runGeneration) {
                val nowMs = System.currentTimeMillis()
                syncQuietFromStore(nowMs)
                val params = currentLiveParams(nowMs) ?: return
                val timing = liveTiming(nowMs, params.startMillis, params.endMillis) ?: return
                val phaseSignature = "${params.title}|${params.startMillis}|${timing.inClass}"
                activePhaseKey = phaseSignature
                if (lastPhaseSignature.isNotEmpty() && lastPhaseSignature != phaseSignature) {
                    ignoreRequestFailure { refreshHomeWidgets() }
                }
                lastPhaseSignature = phaseSignature

                if (skipPost) {
                    skipPost = false
                } else if (!postCurrent(nowMs, params)) {
                    failureWake = livePostFailureWake(params.title, params.startMillis, params.endMillis)
                    return
                }
                // 安排精确边界 + 9 分钟保活校时闹钟，防止厂商冻结 FGS 导致长时间停滞。
                scheduleLiveWake(liveKeepaliveWakeAt(nowMs, timing.deadlineMillis))
                // 临近上下课边界 2 分钟内短暂持锁，保证阶段切换准时无负倒数。
                if (timing.remainingMillis - timing.refreshDelayMillis < EDGE_HOLD_MILLIS) {
                    wakeLock?.acquire(timing.remainingMillis + 10_000L)
                } else {
                    releaseWakeLock()
                }
                val refreshAt = nowMs + timing.refreshDelayMillis
                delay(liveRefreshDelayMillis(System.currentTimeMillis(), refreshAt))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Live refresh failed", error)
        } finally {
            if (generation == runGeneration) finishLive(startId, failureWake)
        }
    }

    private fun finishLive(startId: Int, failureWake: Long? = null) {
        val nowMs = System.currentTimeMillis()
        ignoreRequestFailure { syncQuietFromStore(nowMs) }
        val params = runCatching { currentLiveParams(nowMs) }.getOrNull()
        val nextWake = if (failureWake != null) {
            failureWake
        } else if (params != null) {
            // A dismissed/blocked course stays silent until its end; do not spin every minute.
            params.endMillis
        } else {
            runCatching { readSnapshotStore()?.nextLiveWake(dateTimeAt(nowMs), nowMs) }.getOrNull()
        }
        try {
            if (params == null) {
                resetLiveSlotState(this)
                endOppoFluidCloud(this)
                cancelAllLiveNotifications(getSystemService(NotificationManager::class.java))
                if (lastPhaseSignature.isNotEmpty()) {
                    lastPhaseSignature = ""
                    ignoreRequestFailure { refreshHomeWidgets() }
                }
            }
            scheduleLiveWake(nextWake)
        } finally {
            activePhaseKey = ""
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    override fun onDestroy() {
        isRunning = false
        activePhaseKey = ""
        ignoreRequestFailure { unregisterReceiver(liveClockReceiver) }
        ++generation
        loopJob?.cancel()
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "QingkeLive"
        private const val EDGE_HOLD_MILLIS = 2 * LIVE_STEP_MILLIS
        private const val KEEPALIVE_ID = LIVE_ID + 1
        private const val KEEPALIVE_CHANNEL = "qingke_live_keepalive"
        private const val EXTRA_ALREADY_POSTED = "already_posted"
        private const val EXTRA_PHASE_KEY = "phase_key"
        @Volatile
        private var isRunning = false
        @Volatile
        private var activePhaseKey = ""

        fun sync(context: Context, active: Boolean, alreadyPosted: Boolean = true, phaseKey: String = "") {
            // 仅当服务已在运行、当帧刚发过、且阶段身份未变时跳过重启；切换阶段或样式后立即校准循环。
            if (active && isRunning && alreadyPosted && (phaseKey.isBlank() || phaseKey == activePhaseKey)) return
            if (!active && !isRunning) return
            val intent = Intent(context, LiveForegroundService::class.java)
                .putExtra(EXTRA_ALREADY_POSTED, alreadyPosted)
                .putExtra(EXTRA_PHASE_KEY, phaseKey)
            runCatching {
                if (active) ContextCompat.startForegroundService(context, intent)
                else context.stopService(intent)
            }.onFailure { Log.w(TAG, "Sync foreground service failed", it) }
        }
    }
}
