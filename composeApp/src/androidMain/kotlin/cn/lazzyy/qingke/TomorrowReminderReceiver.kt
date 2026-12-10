package cn.lazzyy.qingke

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import cn.lazzyy.qingke.data.*
import cn.lazzyy.qingke.shared.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun restoreTomorrowReminder() = rescheduleTomorrowReminder()

class TomorrowReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TOMORROW_CANCEL_ACTION) {
            context.getSystemService(NotificationManager::class.java)?.cancel(TOMORROW_ID)
            return
        }
        if (intent.action != TOMORROW_ACTION) return
        val wakeLock = acquireShortWakeLock(context, "tomorrow_reminder")
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                synchronized(tomorrowReminderLock) {
                    postReminder(context.applicationContext, intent.getStringExtra(TOMORROW_DATE))
                }
            } catch (error: Exception) {
                Log.w("QingkeTomorrow", "Post evening reminder failed", error)
            } finally {
                try {
                    scheduleTomorrowReminder(runCatching { tomorrowReminderEnabled() }.getOrDefault(false))
                } finally {
                    releaseShortWakeLock(wakeLock)
                    pending.finish()
                }
            }
        }
    }

    private fun postReminder(context: Context, requestedDate: String?) {
        if (!tomorrowReminderEnabled()) return
        val nowMs = System.currentTimeMillis()
        val snapshot = readSnapshotStore() ?: return
        val prefs = context.getSharedPreferences("tomorrow_reminder", Context.MODE_PRIVATE)
        val hint = tomorrowNotificationHint(snapshot, nowMs, requestedDate, prefs.getString("last_date", null)) ?: return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = "tomorrow_courses"
        manager.createNotificationChannel(NotificationChannel(channel, "明日课程提醒", NotificationManager.IMPORTANCE_DEFAULT))
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val open = PendingIntent.getActivity(context, TOMORROW_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cancelAction = PendingIntent.getBroadcast(context, TOMORROW_ID + 1,
            Intent(context, TomorrowReminderReceiver::class.java).setAction(TOMORROW_CANCEL_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarmSpec = tomorrowFirstClassAlarmSpec(snapshot, nowMs)
        val alarmAction = alarmSpec?.let { spec ->
            val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, spec.hour)
                putExtra(AlarmClock.EXTRA_MINUTES, spec.minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, spec.label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            spec to PendingIntent.getActivity(
                context,
                TOMORROW_ID + 2,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val courseCount = tomorrowCourseCount(snapshot, nowMs)
        val notification = buildTomorrowNotification(context, manager, channel, hint, courseCount, open, cancelAction, alarmAction)
        val posted = postNotificationWhileEnabled(
            enabled = {
                tomorrowReminderEnabled() && readSnapshotStore()?.let {
                    tomorrowNotificationHint(it, System.currentTimeMillis(), requestedDate, prefs.getString("last_date", null)) != null
                } == true
            },
            post = { manager.notify(TOMORROW_ID, notification) },
            cancel = { manager.cancel(TOMORROW_ID) },
        )
        // A failed/disabled post must not consume today's receipt.
        if (posted && !prefs.edit().putString("last_date", requestedDate).commit()) {
            Log.w("QingkeTomorrow", "Evening reminder accepted but receipt could not be saved")
        }
    }

    private fun buildTomorrowNotification(
        context: Context,
        manager: NotificationManager,
        channel: String,
        hint: DailyCareHint,
        courseCount: Int,
        open: PendingIntent,
        cancelAction: PendingIntent,
        alarmAction: Pair<TomorrowAlarmSpec, PendingIntent>?,
    ): Notification {
        if (Build.VERSION.SDK_INT >= 36 &&
            runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
        ) {
            val chip = tomorrowFluidChipText(courseCount)
            val promoted = runCatching {
                val builder = Notification.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_stat_live)
                    .setContentTitle("青课 · ${hint.title}")
                    .setContentText(hint.detail)
                    .setStyle(Notification.BigTextStyle().bigText(hint.detail))
                    .setCategory(Notification.CATEGORY_EVENT)
                    .setColor(Notification.COLOR_DEFAULT)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setTimeoutAfter(TOMORROW_PROMOTED_TTL_MILLIS)
                    .setContentIntent(open)
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(chip)
                    .addExtras(Bundle().apply {
                        putBoolean("android.requestPromotedOngoing", true)
                        putCharSequence("android.shortCriticalText", chip)
                    })
                if (alarmAction != null) {
                    builder.addAction(
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_stat_live),
                            alarmAction.first.actionTitle,
                            alarmAction.second,
                        ).build(),
                    )
                }
                builder
                    .addAction(
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_action_dismiss),
                            "取消提醒",
                            cancelAction,
                        ).build(),
                    )
                    .build()
            }.getOrNull()
            if (promoted != null && runCatching { promoted.hasPromotableCharacteristics() }.getOrDefault(false)) {
                return promoted
            }
        }
        val compat = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_live)
            .setContentTitle("青课 · ${hint.title}")
            .setContentText(hint.detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(hint.detail))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(open)
        if (alarmAction != null) {
            compat.addAction(R.drawable.ic_stat_live, alarmAction.first.actionTitle, alarmAction.second)
        }
        return compat.build()
    }

    companion object {
        // 晚间 20:30 挂起后 4 小时自动撤下，避免持续到次日清晨。
        private const val TOMORROW_PROMOTED_TTL_MILLIS = 4 * 3_600_000L
    }
}
