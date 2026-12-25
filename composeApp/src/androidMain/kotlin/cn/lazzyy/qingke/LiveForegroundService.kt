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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.data.LIVE_KEEPALIVE_ID
import cn.lazzyy.qingke.data.LIVE_STEP_MILLIS
import cn.lazzyy.qingke.data.LIVE_STYLE_AUTO
import cn.lazzyy.qingke.data.cancelAllLiveNotifications
import cn.lazzyy.qingke.data.consumeRecentLiveAttachment
import cn.lazzyy.qingke.data.dateTimeAt
import cn.lazzyy.qingke.data.endOppoFluidCloud
import cn.lazzyy.qingke.data.ignoreRequestFailure
import cn.lazzyy.qingke.data.isAggressiveLiveOem
import cn.lazzyy.qingke.data.isOppoPrivateLiveActive
import cn.lazzyy.qingke.data.liveActiveWakeAt
import cn.lazzyy.qingke.data.liveForegroundPhaseKey
import cn.lazzyy.qingke.data.livePostFailureWake
import cn.lazzyy.qingke.data.liveRefreshDelayMillis
import cn.lazzyy.qingke.data.liveTiming
import cn.lazzyy.qingke.data.nextLiveWake
import cn.lazzyy.qingke.data.postLiveClassNotification
import cn.lazzyy.qingke.data.readSnapshotStore
import cn.lazzyy.qingke.data.refreshHomeWidgets
import cn.lazzyy.qingke.data.resetLiveSlotState
import cn.lazzyy.qingke.data.resolvedLiveStyleMode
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
import kotlinx.coroutines.withContext

/**
 * 课程实时通知前台刷新与零漂移保活服务。
 *
 * ColorOS / 多厂商后台刷新可靠性设计（对齐 SleepDown 实测方案）：
 * 1. 非小米超级岛通道直接把真实的流体云/实况通知本身绑定为前台服务通知（`startForeground(slotId, liveNotification)`），
 *    避免挂隐藏 `IMPORTANCE_MIN` 占位通知被 ColorOS 墓碑机制立刻冻结，同时消除通知栏多余的第二条静默通知。
 * 2. 返回 `START_STICKY`：若进程在课中被厂商内存回收，系统拉起后立刻读取本地课表快照恢复流体云或在下课后自动清理。
 * 3. 亮屏期间监听 `ACTION_TIME_TICK`、`ACTION_SCREEN_ON`、`ACTION_USER_PRESENT` 即时校时；
 *    在 ColorOS / HyperOS / MagicOS 等激进冻结机型上，活动提醒窗口内额外用 `liveActiveWakeAt` 挂下一分钟
 *    精确边界闹钟，即使未手动开启「完全允许后台行为」，亮屏使用手机时流体云胶囊仍能每分钟准时跳动。
 */
class LiveForegroundService : Service() {
    // Service callbacks and loop cleanup share Main: an old loop cannot remove a newer notification.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile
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

    private fun fgsType(): Int =
        if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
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
        val nowMs = System.currentTimeMillis()
        val alreadyPosted = intent?.getBooleanExtra(EXTRA_ALREADY_POSTED, false) == true
        val incomingPhase = intent?.getStringExtra(EXTRA_PHASE_KEY).orEmpty()
        val incomingStyle = intent?.getStringExtra(EXTRA_STYLE_MODE).orEmpty()

        // 优先复用刚刚由 notifyLiveClass 发布成功的当帧通知直接绑定 FGS，避免在主线程重复同步执行 postCurrent。
        val recent = if (alreadyPosted) consumeRecentLiveAttachment(incomingPhase, nowMs) else null
        if (recent != null) {
            if (isOppoPrivateLiveActive(recent.dismissKey, nowMs) || !recent.attachable) {
                if (ensureTransientForeground()) {
                    val activeParams = currentLiveParams(nowMs)
                    val timing = activeParams?.let { liveTiming(nowMs, it.startMillis, it.endMillis) }
                    if (timing != null) {
                        scheduleLiveWake(liveActiveWakeAt(nowMs, timing, isAggressiveLiveOem()))
                    }
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                }
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
            val attached = runCatching {
                ServiceCompat.startForeground(this, recent.id, recent.notification, fgsType())
            }.onFailure { Log.w(TAG, "Attach recent live notification to foreground failed", it) }.isSuccess
            if (attached) {
                activePhaseKey = recent.phaseKey
                lastPhaseSignature = recent.phaseKey
                activeStyleMode = recent.styleMode
                restartLoop(startId, skipFirstPost = true)
                return START_STICKY
            }
        }

        val params = currentLiveParams(nowMs)
        var foregroundStarted = false

        if (params != null) {
            val timingNow = liveTiming(nowMs, params.startMillis, params.endMillis)
            val dismissKey = "${params.title}:${params.startMillis}"
            if (isOppoPrivateLiveActive(dismissKey, nowMs)) {
                if (ensureTransientForeground()) {
                    if (timingNow != null) {
                        scheduleLiveWake(liveActiveWakeAt(nowMs, timingNow, isAggressiveLiveOem()))
                    }
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                }
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
            var attached = false
            val posted = postCurrent(nowMs, params) { id, notification ->
                if (runCatching {
                        ServiceCompat.startForeground(this, id, notification, fgsType())
                    }.onFailure { Log.w(TAG, "Attach live notification to foreground failed", it) }.isSuccess
                ) {
                    attached = true
                    foregroundStarted = true
                }
            }
            if (!posted) {
                if (ensureTransientForeground()) {
                    finishLive(startId, livePostFailureWake(params.title, params.startMillis, params.endMillis))
                } else {
                    stopSelfResult(startId)
                }
                return START_NOT_STICKY
            }
            if (!attached) {
                // 小米超级岛 / 焦点通知不走 ongoing FGS，立即以独立 KEEPALIVE_ID（1002）完成 FGS 契约并退出。
                if (ensureTransientForeground()) {
                    if (timingNow != null) {
                        scheduleLiveWake(liveActiveWakeAt(nowMs, timingNow, isAggressiveLiveOem()))
                    }
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                }
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
            val canonicalPhase = liveForegroundPhaseKey(params.title, params.startMillis, timingNow?.inClass == true)
            activePhaseKey = canonicalPhase
            lastPhaseSignature = canonicalPhase
            activeStyleMode = incomingStyle.ifBlank {
                readSnapshotStore()?.settings?.resolvedLiveStyleMode() ?: LIVE_STYLE_AUTO
            }
            // 首帧已在 onStartCommand 中实时绑定到前台服务，循环从下一拍开始等待。
            restartLoop(startId, skipFirstPost = true)
            return START_STICKY
        }

        // 无活动课程（如 START_STICKY 进程重建时已下课）：先满足 FGS 契约再干净退出。
        if (!foregroundStarted && ensureTransientForeground()) {
            finishLive(startId)
        } else {
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    private fun ensureTransientForeground(): Boolean =
        runCatching {
            ServiceCompat.startForeground(this, KEEPALIVE_ID, transientFallbackNotification(), fgsType())
        }.onFailure { Log.w(TAG, "Start transient foreground failed", it) }.isSuccess

    private fun restartLoop(startId: Int, skipFirstPost: Boolean) {
        val runGeneration = ++generation
        loopJob?.cancel()
        loopJob = scope.launch { refreshLoop(runGeneration, startId, skipFirstPost = skipFirstPost) }
    }

    private fun postCurrent(
        nowMs: Long,
        params: LiveParams,
        attachForeground: ((Int, Notification) -> Unit)? = null,
    ): Boolean = postLiveClassNotification(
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
        attachForeground = attachForeground,
    )

    /** 仅在无活动课程需立刻退出、或小米超级岛退出前满足 Android startForeground 5 秒契约的短暂占位。 */
    private fun transientFallbackNotification(): Notification {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(KEEPALIVE_CHANNEL, "上课提醒状态同步", NotificationManager.IMPORTANCE_MIN).apply {
                description = "仅在状态切换瞬间用于同步课程提醒"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        return NotificationCompat.Builder(this, KEEPALIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle("正在同步上课提醒")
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
                val params = withContext(Dispatchers.Default) {
                    syncQuietFromStore(nowMs)
                    currentLiveParams(nowMs)
                } ?: return
                val timing = liveTiming(nowMs, params.startMillis, params.endMillis) ?: return
                val phaseSignature = liveForegroundPhaseKey(params.title, params.startMillis, timing.inClass)
                activePhaseKey = phaseSignature
                activeStyleMode = readSnapshotStore()?.settings?.resolvedLiveStyleMode() ?: LIVE_STYLE_AUTO
                if (lastPhaseSignature.isNotEmpty() && lastPhaseSignature != phaseSignature) {
                    ignoreRequestFailure { refreshHomeWidgets() }
                }
                lastPhaseSignature = phaseSignature

                if (skipPost) {
                    skipPost = false
                } else {
                    val posted = withContext(Dispatchers.Default) {
                        postCurrent(nowMs, params) { id, notification ->
                            if (generation != runGeneration) return@postCurrent
                            try {
                                ServiceCompat.startForeground(this@LiveForegroundService, id, notification, fgsType())
                            } catch (error: Exception) {
                                Log.w(TAG, "Refresh foreground live notification failed", error)
                            }
                        }
                    }
                    if (!posted) {
                        failureWake = livePostFailureWake(params.title, params.startMillis, params.endMillis)
                        return
                    }
                }
                // 激进后台冻结机型（ColorOS/HyperOS/MagicOS）按下一分钟文案边界挂单次闹钟兜底，
                // 即使未开启「完全允许后台行为」，亮屏使用期间流体云依然每分钟准时刷新。
                scheduleLiveWake(liveActiveWakeAt(nowMs, timing, isAggressiveLiveOem()))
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
            activeStyleMode = ""
            releaseWakeLock()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
        }
    }

    /**
     * ColorOS 私有通道发布成功后调用：先解除 FGS 对标准通知槽位的锁定并移除 FGS 通知，
     * 再保留下一次活跃唤醒闹钟并安静停止自身，彻底根除流体云与标准常驻通知并存的双通知问题。
     */
    private fun detachForegroundForExternalChannel() {
        ++generation
        loopJob?.cancel()
        loopJob = null
        activePhaseKey = ""
        activeStyleMode = ""
        releaseWakeLock()
        ignoreRequestFailure {
            val nowMs = System.currentTimeMillis()
            val params = currentLiveParams(nowMs)
            val timing = params?.let { liveTiming(nowMs, it.startMillis, it.endMillis) }
            if (timing != null) {
                scheduleLiveWake(liveActiveWakeAt(nowMs, timing, isAggressiveLiveOem()))
            }
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (lastStartId > 0) {
            stopSelfResult(lastStartId)
        } else {
            stopSelf()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        isRunning = false
        activePhaseKey = ""
        activeStyleMode = ""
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
        // 严格与 LIVE_ID（1001）及 LIVE_ID_ALT（1003）分离，避免短暂 FGS 占位误删双槽实况/超级岛通知。
        private const val KEEPALIVE_ID = LIVE_KEEPALIVE_ID
        private const val KEEPALIVE_CHANNEL = "qingke_live_keepalive"
        private const val EXTRA_ALREADY_POSTED = "already_posted"
        private const val EXTRA_PHASE_KEY = "phase_key"
        private const val EXTRA_STYLE_MODE = "style_mode"
        @Volatile
        private var activeInstance: LiveForegroundService? = null
        @Volatile
        private var isRunning = false
        @Volatile
        private var activePhaseKey = ""
        @Volatile
        private var activeStyleMode = ""

        fun sync(
            context: Context,
            active: Boolean,
            alreadyPosted: Boolean = true,
            phaseKey: String = "",
            styleMode: String = "",
        ) {
            // 仅当服务已在运行、当帧刚发过、且阶段身份与样式未变时跳过重启；切换阶段或样式后立即校准循环。
            val effectiveStyle = styleMode.ifBlank { activeStyleMode }
            if (active && isRunning && alreadyPosted &&
                (phaseKey.isBlank() || phaseKey == activePhaseKey) &&
                (effectiveStyle.isBlank() || effectiveStyle == activeStyleMode)
            ) return
            if (!active && !isRunning) return
            val intent = Intent(context, LiveForegroundService::class.java)
                .putExtra(EXTRA_ALREADY_POSTED, alreadyPosted)
                .putExtra(EXTRA_PHASE_KEY, phaseKey)
                .putExtra(EXTRA_STYLE_MODE, styleMode)
            runCatching {
                if (active) ContextCompat.startForegroundService(context, intent)
                else context.stopService(intent)
            }.onFailure { Log.w(TAG, "Sync foreground service failed", it) }
        }

        fun detachForExternalChannel(context: Context, stillValid: () -> Boolean) {
            val appCtx = context.applicationContext
            val runDetach = {
                if (stillValid()) {
                    activeInstance?.detachForegroundForExternalChannel()
                    cancelAllLiveNotifications(appCtx.getSystemService(NotificationManager::class.java))
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runDetach()
            } else {
                Handler(Looper.getMainLooper()).post(runDetach)
            }
        }
    }
}
