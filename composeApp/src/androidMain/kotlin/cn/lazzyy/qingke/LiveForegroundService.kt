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
import cn.lazzyy.qingke.data.livePostFailureWake
import cn.lazzyy.qingke.data.liveRefreshDelayMillis
import cn.lazzyy.qingke.data.liveTiming
import cn.lazzyy.qingke.data.nextLiveWake
import cn.lazzyy.qingke.data.notifyLiveClass
import cn.lazzyy.qingke.data.readSnapshotStore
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

/** Keeps the Live notification fresh during class; the Live card itself is a plain notification with a timeout. */
class LiveForegroundService : Service() {
    // Service callbacks and loop cleanup share Main: an old loop cannot remove a newer notification.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var generation = 0L
    private var lastStartId = 0
    private var loopJob: Job? = null
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "$packageName:live",
        )?.apply { setReferenceCounted(false) }
    }

    // 灭屏后 CPU 会睡，主线程 delay 按 uptime 计也跟着停。亮屏直接唤醒内部刷新循环，
    // 不再重复调用 startForegroundService，胶囊和卡片上的分钟数不会慢一拍。
    private val screenOn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (isRunning && lastStartId > 0) {
                restartLoop(lastStartId, skipFirstPost = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOn,
                IntentFilter(Intent.ACTION_SCREEN_ON),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.w(TAG, "Register screen-on receiver failed", it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        // 前台服务挂自己那条静默保活通知，上课通知单独发：系统不会按 setTimeoutAfter
        // 撤下前台服务的通知，进程一旦被厂商冻结（ColorOS 的 Hans 会冻结前台服务），
        // 过了上下课点通知就一直挂着、倒数走成负数。普通通知到点由系统自己撤，不依赖进程活着。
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
        // 调用方刚发过当帧通知时跳过首帧重发，只接管后续分钟刷新，避免同帧双发。
        val alreadyPosted = intent?.getBooleanExtra(EXTRA_ALREADY_POSTED, false) == true
        restartLoop(startId, skipFirstPost = alreadyPosted)
        return START_NOT_STICKY
    }

    private fun restartLoop(startId: Int, skipFirstPost: Boolean) {
        val runGeneration = ++generation
        loopJob?.cancel()
        loopJob = scope.launch { refreshLoop(runGeneration, startId, skipFirstPost = skipFirstPost) }
    }

    /** Publish the parameters and timing captured for this loop frame. */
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

    /** 最低重要性：不进状态栏、折叠在静默区，只为满足前台服务必须挂一条通知。 */
    private fun keepaliveNotification(): Notification {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(KEEPALIVE_CHANNEL, "上课提醒后台刷新", NotificationManager.IMPORTANCE_MIN).apply {
                description = "上课期间刷新倒计时用，可以在这里关掉显示，不影响上课提醒"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        return NotificationCompat.Builder(this, KEEPALIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle("上课提醒正在刷新")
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
                // 判课、通知和下一次刷新共用同一帧。先发布再睡，跨过边界时不会
                // 「还显示上一节，却按新一节的边界再等一分钟」。
                if (skipPost) {
                    skipPost = false
                } else if (!postCurrent(nowMs, params)) {
                    failureWake = livePostFailureWake(params.title, params.startMillis, params.endMillis)
                    return
                }
                // 系统闹钟只在上课/下课那一刻叫醒（灭屏睡着、服务被杀时的兜底）。
                // 平时的分钟文案由这个循环推，不再每分钟闹钟唤醒耗电。
                scheduleLiveWake(timing.deadlineMillis)
                // 只在离上下课不到两分钟时拿 CPU：保证正好在边沿换阶段，倒数不会走成负数。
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
            // 上课通知不再随前台服务一起撤：没课可挂了就显式撤掉（被划掉的那条本来就没了）。
            if (params == null) {
                resetLiveSlotState(this)
                endOppoFluidCloud(this)
                cancelAllLiveNotifications(getSystemService(NotificationManager::class.java))
            }
            scheduleLiveWake(nextWake)
        } finally {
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
        ignoreRequestFailure { unregisterReceiver(screenOn) }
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
        @Volatile
        private var isRunning = false

        fun sync(context: Context, active: Boolean, alreadyPosted: Boolean = true) {
            // 服务已在运行且当帧刚由前台发过时，不重复调 startForegroundService。
            if (active && isRunning && alreadyPosted) return
            if (!active && !isRunning) return
            val intent = Intent(context, LiveForegroundService::class.java)
                .putExtra(EXTRA_ALREADY_POSTED, alreadyPosted)
            runCatching {
                if (active) ContextCompat.startForegroundService(context, intent)
                else context.stopService(intent)
            }.onFailure { Log.w(TAG, "Sync foreground service failed", it) }
        }
    }
}
