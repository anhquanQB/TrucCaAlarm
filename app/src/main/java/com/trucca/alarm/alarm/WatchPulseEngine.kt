package com.trucca.alarm.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.trucca.alarm.data.ScheduleRepository

/**
 * Ngõ ra điều phối báo thức thống nhất (WatchPulseEngine):
 * - Mọi loại báo thức (theo ca, nhập giờ, đếm ngược, nút thử) đi qua WatchPulseEngine.fire(...)
 *   -> startForegroundService(AlarmService, ACTION_START).
 * - Đánh thức com.huawei.health để tránh MIUI đưa ứng dụng đồng hồ vào ngủ.
 */
object WatchPulseEngine {

    const val PRE_TRIGGER_LEAD_MS = 2_000L
    const val SNOOZE_PAUSE_MS = 60_000L
    const val WATCH_PULSE_INTERVAL_MS = 2_200L
    const val POPUP_REASSERT_DELAY_MS = 900L
    const val HUAWEI_HEALTH_PACKAGE = "com.huawei.health"

    fun fire(context: Context, title: String, text: String) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START
            putExtra(AlarmService.EXTRA_TITLE, title.ifBlank { "Báo thức" })
            putExtra(AlarmService.EXTRA_DETAIL, text.ifBlank { "Đến giờ trực" })
        }
        startServiceSafely(context, intent)
    }

    fun triggerFreshAlarm(context: Context, title: String, detail: String) {
        fire(context, title, detail)
    }

    fun wakeHuaweiHealth(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            pm.getPackageInfo(HUAWEI_HEALTH_PACKAGE, 0)
            val li = pm.getLaunchIntentForPackage(HUAWEI_HEALTH_PACKAGE) ?: return false
            li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(li)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun startCountdown(context: Context, totalSeconds: Long, durationLabel: String) {
        val safeSec = totalSeconds.coerceIn(1L, 24L * 3600L)
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START_NAP_TIMER
            putExtra(AlarmService.EXTRA_NAP_SECONDS, safeSec)
            putExtra(AlarmService.EXTRA_NAP_LABEL, durationLabel)
        }
        startServiceSafely(context, intent)
    }

    fun pauseCountdown(context: Context, remainingSeconds: Long) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_PAUSE_NAP_TIMER
            putExtra(AlarmService.EXTRA_NAP_SECONDS, remainingSeconds.coerceAtLeast(0L))
        }
        startServiceSafely(context, intent)
    }

    fun resumeCountdown(context: Context) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_RESUME_NAP_TIMER
        }
        startServiceSafely(context, intent)
    }

    fun stopCountdown(context: Context) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_STOP_NAP_TIMER
        }
        startServiceSafely(context, intent)
    }

    fun snoozeOneMinuteWithLead(context: Context) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_SNOOZE_1MIN
        }
        startServiceSafely(context, intent)
    }

    fun cancelAlarmSession(context: Context, extraNotifId: Int = -1) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_CANCEL_1H
            if (extraNotifId > 0) {
                putExtra(AlarmService.EXTRA_NOTIF_ID, extraNotifId)
            }
        }
        startServiceSafely(context, intent)
    }

    fun resetAllNotificationsAndState(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancelAll()
        } catch (_: Exception) {
        }
        try {
            val repo = ScheduleRepository(context)
            val current = repo.getSettings()
            if (current.napCountdownEndEpochMs != 0L) {
                repo.saveSettings(current.copy(napCountdownEndEpochMs = 0L))
            }
        } catch (_: Exception) {
        }
    }

    fun warmUpWatch(context: Context) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_WARMUP_WATCH
        }
        startServiceSafely(context, intent)
    }

    fun createCancelPendingIntent(context: Context, requestCode: Int, extraNotifId: Int = -1): PendingIntent {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_CANCEL_1H
            if (extraNotifId > 0) {
                putExtra(AlarmService.EXTRA_NOTIF_ID, extraNotifId)
            }
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startServiceSafely(context: Context, intent: Intent) {
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
