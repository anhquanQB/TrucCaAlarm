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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.trucca.alarm.R
import com.trucca.alarm.data.ScheduleRepository

class AlarmService : Service() {

    companion object {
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

        private const val CHANNEL_ID = "trucca_huawei_watch_msg_v4"
        private const val FG_CHANNEL_ID = "trucca_alarm_fg_v2"
        private const val FG_ID = 7701
        private const val PULSE_ID = 8801

        private const val WINDOW_MS = 60L * 60L * 1000L
        private const val PHONE_VIB_INTERVAL_MS = 1_100L
        private const val POPUP_REASSERT_DELAY_MS = 900L
        private val VIB_PATTERN = longArrayOf(0, 750, 150, 750)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null

    private var shiftTitle = "Báo thức"
    private var shiftDetail = "Đến giờ trực"
    private var endTimeMs = 0L
    private var sessionActive = false
    private var vibActive = false
    private var phoneSeq = 0
    private var watchSeq = 0

    private var countdownTargetEpochMs = 0L
    private var countdownRemainingMs = 0L
    private var countdownConfiguredLabel = ""
    private var countdownPaused = false

    private val reassertPopupTask = Runnable {
        if (sessionActive && vibActive) {
            openPopup()
        }
    }

    private val preWakeWatchTask = Runnable {
        if (!sessionActive && countdownTargetEpochMs <= 0L) return@Runnable
        if (sessionActive && System.currentTimeMillis() >= endTimeMs) return@Runnable
        WatchPulseEngine.primeHuaweiEarlyWake(this)
    }

    // Nhánh 1 (Điện thoại): rung thiết bị và duy trì pop-up
    private val phoneBranchTask = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            if (System.currentTimeMillis() >= endTimeMs) {
                stopAll()
                return
            }
            if (!vibActive) return

            phoneSeq++
            if (phoneSeq % 15 == 0) {
                openPopup()
            }
            vibratePhoneBranch()
            handler.postDelayed(this, PHONE_VIB_INTERVAL_MS)
        }
    }

    // Nhánh 2 (Đồng hồ): đánh thức ứng dụng đồng hồ và đẩy thông báo nhịp 2,2 giây
    private val watchBranchTask = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            if (System.currentTimeMillis() >= endTimeMs) {
                stopAll()
                return
            }
            if (!vibActive) return

            watchSeq++
            if (watchSeq % 8 == 0) {
                wakeWatchAndReassertPopup()
            }
            pushWatchBranchPulse(watchSeq)
            handler.postDelayed(this, WatchPulseEngine.WATCH_PULSE_INTERVAL_MS)
        }
    }

    private val resumeTask = Runnable {
        if (!sessionActive) return@Runnable
        if (System.currentTimeMillis() >= endTimeMs) {
            stopAll()
            return@Runnable
        }
        startSession()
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

    private val expireTask = Runnable { stopAll() }

    private fun completeCountdownSession() {
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        handler.removeCallbacks(preWakeWatchTask)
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
            ACTION_START_1H -> {
                shiftTitle = intent.getStringExtra(EXTRA_TITLE)?.ifBlank { "Báo thức" } ?: "Báo thức"
                shiftDetail = intent.getStringExtra(EXTRA_DETAIL)?.ifBlank { "Đến giờ trực" } ?: "Đến giờ trực"
                ensureForegroundImmediately("Đang rung")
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
                handler.removeCallbacks(preWakeWatchTask)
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
                handler.removeCallbacks(preWakeWatchTask)
                val repo = ScheduleRepository(this)
                repo.saveSettings(repo.getSettings().copy(napCountdownEndEpochMs = 0L))
                if (!sessionActive) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_WARMUP_WATCH -> {
                ensureForegroundImmediately("Đồng bộ đồng hồ")
                handler.postDelayed({
                    WatchPulseEngine.primeHuaweiEarlyWake(this)
                    if (!sessionActive && countdownRemainingMs <= 0L) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }, 250L)
            }
            ACTION_SNOOZE_1MIN -> {
                if (!sessionActive) ensureForegroundImmediately("Tạm ngừng 58 giây")
                snoozeWithLead()
            }
            ACTION_CANCEL_1H -> {
                ensureForegroundImmediately("Đang hủy báo thức")
                stopAll()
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
        handler.removeCallbacks(preWakeWatchTask)
        val leadDelayMs = (totalMs - WatchPulseEngine.PRE_TRIGGER_LEAD_MS).coerceAtLeast(0L)
        val earlyWakeDelayMs = (totalMs - WatchPulseEngine.HUAWEI_EARLY_WAKE_LEAD_MS).coerceAtLeast(0L)
        handler.postDelayed(preWakeWatchTask, earlyWakeDelayMs)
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
        acquireWakeLocks()
        updateFgNotif("Đếm ngược $label")
        handler.postDelayed({ WatchPulseEngine.primeHuaweiEarlyWake(this) }, 300L)
        scheduleCountdownTimers(delayMs)
    }

    private fun startSession() {
        clearTimers()
        releaseWakeLocks()
        val now = System.currentTimeMillis()
        endTimeMs = now + WINDOW_MS
        sessionActive = true
        vibActive = true
        phoneSeq = 1
        watchSeq = 1

        acquireWakeLocks()
        ensureForegroundImmediately("Đang rung")
        handler.postDelayed(expireTask, WINDOW_MS)

        // Nhánh điện thoại
        vibratePhoneBranch()
        openPopup()
        handler.postDelayed(phoneBranchTask, PHONE_VIB_INTERVAL_MS)

        // Nhánh đồng hồ (nhịp 2,2 giây)
        wakeWatchAndReassertPopup()
        pushWatchBranchPulse(watchSeq)
        handler.postDelayed(watchBranchTask, WatchPulseEngine.WATCH_PULSE_INTERVAL_MS)
    }

    private fun snoozeWithLead() {
        if (!sessionActive) {
            sessionActive = true
            endTimeMs = System.currentTimeMillis() + WINDOW_MS
        }
        clearTimers()
        vibActive = false
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLocks()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))

        val rem = endTimeMs - System.currentTimeMillis()
        if (rem <= 0L) {
            stopAll()
            return
        }

        val snoozeDelayMs = minOf(WatchPulseEngine.SNOOZE_PAUSE_MS, rem)
        val preWakeDelayMs = (snoozeDelayMs - WatchPulseEngine.HUAWEI_EARLY_WAKE_LEAD_MS).coerceAtLeast(0L)

        updateFgNotif("Tạm ngừng 58 giây")
        handler.postDelayed(expireTask, rem)
        handler.postDelayed(preWakeWatchTask, preWakeDelayMs)
        handler.postDelayed(resumeTask, snoozeDelayMs)
    }

    private fun resetSessionVariables() {
        sessionActive = false
        vibActive = false
        phoneSeq = 0
        watchSeq = 0
        endTimeMs = 0L
        shiftTitle = "Báo thức"
        shiftDetail = ""
        countdownPaused = false
        countdownTargetEpochMs = 0L
        countdownRemainingMs = 0L
        countdownConfiguredLabel = ""
    }

    private fun stopAll() {
        clearTimers()
        vibrator?.cancel()
        resetSessionVariables()
        WatchPulseEngine.resetAllNotificationsAndState(this)
        releaseWakeLocks()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun wakeWatchAndReassertPopup() {
        val launched = WatchPulseEngine.primeHuaweiEarlyWake(this)
        if (launched) {
            handler.removeCallbacks(reassertPopupTask)
            handler.postDelayed(reassertPopupTask, POPUP_REASSERT_DELAY_MS)
        }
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

    private fun openPopup() {
        try {
            startActivity(buildPopupIntent())
        } catch (_: Exception) {
        }
    }

    private fun vibratePhoneBranch() {
        val v = vibrator ?: return
        val effect = VibrationEffect.createWaveform(VIB_PATTERN, -1)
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

    private fun pushWatchBranchPulse(n: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(PULSE_ID)

        val openPopupPi = createOpenPopupPendingIntent(7000 + (n % 100))
        val cancelPi = WatchPulseEngine.createCancelPendingIntent(this, 9000 + (n % 100))

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(WatchNotifier.loadAppAvatarBitmap(this))
            .setContentTitle(shiftTitle)
            .setContentText(shiftDetail)
            .setContentIntent(openPopupPi)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(VIB_PATTERN)
            .setWhen(System.currentTimeMillis())
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .addAction(0, "HỦY BÁO THỨC", cancelPi)
            .build()

        nm.notify(PULSE_ID, notif)
    }

    private fun cancelPulseNotif() {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(PULSE_ID)
    }

    private fun buildFgNotif(text: String) = run {
        val openPopupPi = createOpenPopupPendingIntent(7700)
        val cancelPi = WatchPulseEngine.createCancelPendingIntent(this, 999)
        NotificationCompat.Builder(this, FG_CHANNEL_ID)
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

    @Suppress("DEPRECATION")
    private fun acquireWakeLocks() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (cpuWakeLock?.isHeld != true) {
            cpuWakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "TrucCaAlarm::AlarmCpuLock"
            ).apply {
                setReferenceCounted(false)
                acquire(WINDOW_MS + 60_000L)
            }
        }
        if (screenWakeLock?.isHeld != true) {
            screenWakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "TrucCaAlarm::WakePopupLock"
            ).apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }
    }

    private fun releaseWakeLocks() {
        try {
            if (cpuWakeLock?.isHeld == true) cpuWakeLock?.release()
        } catch (_: Exception) {
        }
        try {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
        } catch (_: Exception) {
        }
        cpuWakeLock = null
        screenWakeLock = null
    }

    private fun clearTimers() {
        handler.removeCallbacks(phoneBranchTask)
        handler.removeCallbacks(watchBranchTask)
        handler.removeCallbacks(resumeTask)
        handler.removeCallbacks(expireTask)
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        handler.removeCallbacks(reassertPopupTask)
        handler.removeCallbacks(preWakeWatchTask)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val watchCh = NotificationChannel(
                CHANNEL_ID,
                "Báo thức • Đồng hồ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Đẩy nhịp rung 2,2 giây sang đồng hồ thông minh"
                enableVibration(true)
                vibrationPattern = VIB_PATTERN
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val fgCh = NotificationChannel(
                FG_CHANNEL_ID,
                "Báo thức đang chạy",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Hiện pop-up báo thức trên màn hình khóa"
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannels(listOf(watchCh, fgCh))
        }
    }

    override fun onDestroy() {
        clearTimers()
        vibrator?.cancel()
        resetSessionVariables()
        cancelPulseNotif()
        releaseWakeLocks()
        super.onDestroy()
    }
}
