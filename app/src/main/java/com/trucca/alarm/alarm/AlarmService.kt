package com.trucca.alarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.trucca.alarm.R
import com.trucca.alarm.data.ScheduleRepository

class AlarmService : Service() {

    companion object {
        const val ACTION_START = "com.trucca.alarm.START"
        const val ACTION_START_1H = "com.trucca.alarm.START_1H"
        const val ACTION_SNOOZE_1MIN = "com.trucca.alarm.SNOOZE_1MIN"
        const val ACTION_CANCEL_1H = "com.trucca.alarm.CANCEL_1H"
        const val ACTION_START_NAP_TIMER = "com.trucca.alarm.START_NAP_TIMER"
        const val ACTION_PAUSE_NAP_TIMER = "com.trucca.alarm.PAUSE_NAP_TIMER"
        const val ACTION_RESUME_NAP_TIMER = "com.trucca.alarm.RESUME_NAP_TIMER"
        const val ACTION_STOP_NAP_TIMER = "com.trucca.alarm.STOP_NAP_TIMER"
        const val ACTION_WARMUP_WATCH = "com.trucca.alarm.WARMUP_WATCH"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_NAP_MINUTES = "extra_nap_minutes"
        const val EXTRA_NAP_SECONDS = "extra_nap_seconds"
        const val EXTRA_NAP_LABEL = "extra_nap_label"

        private const val WATCH_CHANNEL_ID = "trucca_huawei_watch_msg_v4"
        private const val FG_CHANNEL_ID = "trucca_alarm_fg_v2"
        private const val FG_ID = 7701
        private const val NOTIF_PULSE = 8801

        private const val SESSION_WINDOW_MS = 60L * 60L * 1000L
        private const val PULSE_INTERVAL_MS = 2_200L
        private const val SNOOZE_DURATION_MS = 60_000L
        private const val POPUP_REASSERT_DELAY_MS = 900L
        private val WATCH_VIB_PATTERN = longArrayOf(0, 800, 200, 800)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null

    private var shiftTitle = "Báo thức"
    private var shiftDetail = "Đến giờ trực"
    private var running = false
    private var sessionEndAt = 0L
    private var pausedUntil = 0L
    private var resumeFromSnooze = false
    private var pulseSeq = 0

    private var countdownTargetEpochMs = 0L
    private var countdownRemainingMs = 0L
    private var countdownConfiguredLabel = ""
    private var countdownPaused = false

    private val reassertPopupTask = Runnable {
        if (running && SystemClock.elapsedRealtime() < sessionEndAt) {
            launchPopup()
        }
    }

    private val pulse = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (!running || now >= sessionEndAt) {
                stopSession()
                return
            }
            if (now < pausedUntil) {
                handler.postDelayed(this, (pausedUntil - now).coerceAtLeast(50L))
                return
            }
            if (resumeFromSnooze) {
                resumeFromSnooze = false
                pausedUntil = 0L
                startSound()
                launchPopup()
                wakeHuaweiHealth()
            }

            pulseSeq++
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_PULSE)
            nm.notify(NOTIF_PULSE, buildPulseNotification(pulseSeq))
            vibratePhone()
            handler.postDelayed(this, PULSE_INTERVAL_MS)
        }
    }

    private val napTickTask = object : Runnable {
        override fun run() {
            if (countdownPaused || countdownTargetEpochMs <= 0L) return
            val remainingMs = (countdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
            countdownRemainingMs = remainingMs
            if (remainingMs <= WatchPulseEngine.PRE_TRIGGER_LEAD_MS) {
                completeCountdownSession()
            } else {
                val nextDelay = minOf(1_000L, remainingMs - WatchPulseEngine.PRE_TRIGGER_LEAD_MS).coerceAtLeast(100L)
                handler.postDelayed(this, nextDelay)
            }
        }
    }

    private val napFinishTask = Runnable {
        completeCountdownSession()
    }

    private fun completeCountdownSession() {
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        countdownTargetEpochMs = 0L
        countdownRemainingMs = 0L
        countdownPaused = false
        val repo = ScheduleRepository(this)
        val current = repo.getSettings()
        if (current.napCountdownEndEpochMs > 0L) {
            repo.saveSettings(current.copy(napCountdownEndEpochMs = 0L))
        }
        val durationText = countdownConfiguredLabel.ifBlank {
            ShiftAlarmScheduler.formatHms(current.napCountdownMinutes.coerceIn(1, 180) * 60L)
        }
        shiftTitle = "Đếm ngược"
        shiftDetail = "HẾT GIỜ RỒI !!! ($durationText)"
        startSession()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        createChannels()
        ensureForegroundImmediately("Đang khởi động")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        when (intent?.action) {
            ACTION_START, ACTION_START_1H -> {
                shiftTitle = intent.getStringExtra(EXTRA_TITLE)?.ifBlank { "Báo thức" } ?: "Báo thức"
                shiftDetail = intent.getStringExtra(EXTRA_DETAIL)?.ifBlank { "Đến giờ trực" } ?: "Đến giờ trực"
                ensureForegroundImmediately("Đang báo thức")
                startSession()
            }
            ACTION_START_NAP_TIMER -> {
                val extraSeconds = intent.getLongExtra(EXTRA_NAP_SECONDS, 0L)
                val totalSeconds = if (extraSeconds > 0L) {
                    extraSeconds.coerceIn(1L, 24L * 3600L)
                } else {
                    intent.getIntExtra(EXTRA_NAP_MINUTES, 15).coerceIn(1, 180) * 60L
                }
                val label = intent.getStringExtra(EXTRA_NAP_LABEL)?.ifBlank {
                    ShiftAlarmScheduler.formatHms(totalSeconds)
                } ?: ShiftAlarmScheduler.formatHms(totalSeconds)
                ensureForegroundImmediately("Đếm ngược $label")
                startNapCountdownSeconds(totalSeconds, label)
            }
            ACTION_PAUSE_NAP_TIMER -> {
                val passedSec = intent.getLongExtra(EXTRA_NAP_SECONDS, -1L)
                countdownRemainingMs = when {
                    passedSec >= 0L -> passedSec * 1_000L
                    countdownTargetEpochMs > 0L -> (countdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    else -> countdownRemainingMs
                }
                countdownTargetEpochMs = 0L
                countdownPaused = true
                handler.removeCallbacks(napTickTask)
                handler.removeCallbacks(napFinishTask)
                updateFgNotif("Tạm dừng đếm ngược")
            }
            ACTION_RESUME_NAP_TIMER -> {
                if (countdownRemainingMs > 0L) {
                    countdownPaused = false
                    val targetEpoch = System.currentTimeMillis() + countdownRemainingMs
                    countdownTargetEpochMs = targetEpoch
                    val repo = ScheduleRepository(this)
                    repo.saveSettings(repo.getSettings().copy(napCountdownEndEpochMs = targetEpoch))
                    updateFgNotif("Đang đếm ngược")
                    scheduleCountdownTimers(countdownRemainingMs)
                }
            }
            ACTION_STOP_NAP_TIMER -> {
                countdownPaused = false
                countdownTargetEpochMs = 0L
                countdownRemainingMs = 0L
                countdownConfiguredLabel = ""
                handler.removeCallbacks(napTickTask)
                handler.removeCallbacks(napFinishTask)
                val repo = ScheduleRepository(this)
                repo.saveSettings(repo.getSettings().copy(napCountdownEndEpochMs = 0L))
                if (!running) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_WARMUP_WATCH -> {
                ensureForegroundImmediately("Đồng bộ đồng hồ")
                handler.postDelayed({
                    wakeHuaweiHealth()
                    if (!running && countdownRemainingMs <= 0L) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }, 250L)
            }
            ACTION_SNOOZE_1MIN -> {
                if (!running) {
                    running = true
                    sessionEndAt = SystemClock.elapsedRealtime() + SESSION_WINDOW_MS
                    ensureForegroundImmediately("Tạm ngừng 60 giây")
                }
                snoozeOneMinute()
            }
            ACTION_CANCEL_1H -> {
                ensureForegroundImmediately("Đang hủy báo thức")
                stopSession()
            }
            else -> {
                ensureForegroundImmediately("Đang chạy")
            }
        }
        return START_NOT_STICKY
    }

    private fun scheduleCountdownTimers(totalMs: Long) {
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        val leadDelayMs = (totalMs - WatchPulseEngine.PRE_TRIGGER_LEAD_MS).coerceAtLeast(0L)
        handler.postDelayed(napTickTask, minOf(1_000L, leadDelayMs).coerceAtLeast(100L))
        handler.postDelayed(napFinishTask, leadDelayMs)
    }

    private fun ensureForegroundImmediately(statusText: String) {
        try {
            val notif = buildFgNotif(statusText)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(FG_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(FG_ID, notif)
            }
        } catch (_: Exception) {
        }
    }

    private fun startNapCountdownSeconds(totalSeconds: Long, label: String) {
        val delayMs = totalSeconds * 1_000L
        val targetEpoch = System.currentTimeMillis() + delayMs
        val mins = ((totalSeconds + 59L) / 60L).toInt().coerceIn(1, 180)
        countdownTargetEpochMs = targetEpoch
        countdownRemainingMs = delayMs
        countdownConfiguredLabel = label
        countdownPaused = false

        val repo = ScheduleRepository(this)
        val settings = repo.getSettings()
        repo.saveSettings(
            settings.copy(
                napCountdownMinutes = mins,
                napCountdownEndEpochMs = targetEpoch
            )
        )
        acquirePartialWakeLock()
        updateFgNotif("Đếm ngược $label")
        scheduleCountdownTimers(delayMs)
    }

    private fun startSession() {
        handler.removeCallbacks(pulse)
        handler.removeCallbacks(reassertPopupTask)
        val now = SystemClock.elapsedRealtime()
        sessionEndAt = now + SESSION_WINDOW_MS
        pausedUntil = 0L
        resumeFromSnooze = false
        running = true
        pulseSeq = 0

        acquirePartialWakeLock()
        ensureForegroundImmediately("Đang báo thức")
        startSound()
        launchPopup()
        wakeHuaweiHealth()
        handler.post(pulse)
    }

    private fun snoozeOneMinute() {
        val now = SystemClock.elapsedRealtime()
        if (now >= sessionEndAt) {
            stopSession()
            return
        }
        handler.removeCallbacks(pulse)
        handler.removeCallbacks(reassertPopupTask)
        stopSound()
        vibrator?.cancel()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_PULSE)
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))

        val snoozeDelayMs = minOf(SNOOZE_DURATION_MS, sessionEndAt - now)
        pausedUntil = now + snoozeDelayMs
        resumeFromSnooze = true
        updateFgNotif("Tạm ngừng 60 giây")
        handler.postDelayed(pulse, snoozeDelayMs)
    }

    private fun stopSession() {
        handler.removeCallbacks(pulse)
        handler.removeCallbacks(reassertPopupTask)
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        stopSound()
        vibrator?.cancel()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_PULSE)
        WatchPulseEngine.resetAllNotificationsAndState(this)

        running = false
        sessionEndAt = 0L
        pausedUntil = 0L
        resumeFromSnooze = false
        pulseSeq = 0
        countdownPaused = false
        countdownTargetEpochMs = 0L
        countdownRemainingMs = 0L
        countdownConfiguredLabel = ""

        releasePartialWakeLock()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun wakeHuaweiHealth() {
        if (WatchPulseEngine.wakeHuaweiHealth(this)) {
            handler.removeCallbacks(reassertPopupTask)
            handler.postDelayed(reassertPopupTask, POPUP_REASSERT_DELAY_MS)
        }
    }

    private fun startSound() {
        // Không bật âm thanh kênh đồng hồ; giữ nguyên trạng thái chuông nếu cấu hình thiết bị có dùng
    }

    private fun stopSound() {
        // Dừng chuông (nếu có) khi tạm ngưng hoặc hủy
    }

    private fun buildPopupIntent(): Intent = Intent(this, WakePopupActivity::class.java).apply {
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        putExtra(EXTRA_TITLE, shiftTitle)
        putExtra(EXTRA_DETAIL, shiftDetail)
    }

    private fun createOpenPopupPendingIntent(requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            this,
            requestCode,
            buildPopupIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun launchPopup() {
        try {
            startActivity(buildPopupIntent())
        } catch (_: Exception) {
        }
    }

    private fun vibratePhone() {
        val v = vibrator ?: return
        val effect = VibrationEffect.createWaveform(WATCH_VIB_PATTERN, -1)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        try {
            v.vibrate(effect, attrs)
        } catch (_: Exception) {
            try {
                v.vibrate(effect)
            } catch (_: Exception) {
            }
        }
    }

    private fun buildPulseNotification(n: Int): Notification {
        val openPopupPi = createOpenPopupPendingIntent(7000 + (n % 100))
        val cancelPi = WatchPulseEngine.createCancelPendingIntent(this, 9000 + (n % 100))
        return NotificationCompat.Builder(this, WATCH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(WatchNotifier.loadAppAvatarBitmap(this))
            .setContentTitle(shiftTitle)
            .setContentText(shiftDetail)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(WATCH_VIB_PATTERN)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openPopupPi)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .addAction(0, "HỦY BÁO THỨC", cancelPi)
            .build()
    }

    private fun buildFgNotif(text: String): Notification {
        val openPopupPi = createOpenPopupPendingIntent(7700)
        val cancelPi = WatchPulseEngine.createCancelPendingIntent(this, 999)
        return NotificationCompat.Builder(this, FG_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(WatchNotifier.loadAppAvatarBitmap(this))
            .setContentTitle(shiftTitle)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPopupPi)
            .setFullScreenIntent(openPopupPi, true)
            .setAutoCancel(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "HỦY BÁO THỨC", cancelPi)
            .build()
    }

    private fun updateFgNotif(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(FG_ID, buildFgNotif(text))
    }

    private fun acquirePartialWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (cpuWakeLock?.isHeld != true) {
            cpuWakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "TrucCaAlarm::WatchPulseCpuLock"
            ).apply {
                setReferenceCounted(false)
                acquire(SESSION_WINDOW_MS + 60_000L)
            }
        }
    }

    private fun releasePartialWakeLock() {
        try {
            if (cpuWakeLock?.isHeld == true) cpuWakeLock?.release()
        } catch (_: Exception) {
        }
        cpuWakeLock = null
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val watch = NotificationChannel(
                WATCH_CHANNEL_ID,
                "Báo thức - Đồng hồ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                vibrationPattern = WATCH_VIB_PATTERN
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val fgCh = NotificationChannel(
                FG_CHANNEL_ID,
                "Báo thức đang chạy",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannels(listOf(watch, fgCh))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        vibrator?.cancel()
        releasePartialWakeLock()
        super.onDestroy()
    }
}
