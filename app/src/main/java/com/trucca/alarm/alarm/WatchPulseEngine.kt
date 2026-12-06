package com.trucca.alarm.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.trucca.alarm.data.ScheduleRepository

/**
 * Module báo thức dùng chung (WatchPulseEngine):
 * - Gom cơ chế kích hoạt sớm ứng dụng đồng hồ (6 giây trước khi báo thức tác động),
 *   mồi đồng hồ, reset thông báo sạch và điều phối hai nhánh điện thoại (1,1s) / đồng hồ (2,2s).
 * - Hỗ trợ mốc đệm 2 giây trước giờ nổ / trước khi hết 60 giây tạm ngưng (tạm ngưng 58 giây + 2 giây xử lý).
 */
object WatchPulseEngine {

    const val PRE_TRIGGER_LEAD_MS = 2_000L
    const val SNOOZE_PAUSE_MS = 58_000L
    const val SNOOZE_LEAD_TO_60S_MS = 2_000L
    const val HUAWEI_EARLY_WAKE_LEAD_MS = 6_000L
    const val WATCH_PULSE_INTERVAL_MS = 2_200L

    private val WATCH_COMPANION_PACKAGES = listOf(
        "com.huawei.health",
        "com.garmin.android.apps.connectmobile",
        "com.mi.health",
        "com.huami.watch.hmwatchmanager",
        "com.samsung.android.app.watchmanager"
    )

    fun wakeWatchCompanion(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in WATCH_COMPANION_PACKAGES) {
            try {
                pm.getPackageInfo(pkg, 0)
                val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                    return true
                }
            } catch (_: PackageManager.NameNotFoundException) {
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun primeHuaweiEarlyWake(context: Context): Boolean {
        return wakeWatchCompanion(context)
    }

    fun triggerFreshAlarm(context: Context, title: String, detail: String) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START_1H
            putExtra(AlarmService.EXTRA_TITLE, title)
            putExtra(AlarmService.EXTRA_DETAIL, detail)
        }
        startServiceSafely(context, intent)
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
