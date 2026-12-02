package com.trucca.alarm.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
        private const val FG_ID = 7701
        private const val PULSE_ID = 8801

        private const val WINDOW_MS = 60L * 60L * 1000L
        private const val SNOOZE_MS = 60L * 1000L
        private const val PULSE_INTERVAL_MS = 3_400L
        private const val WATCH_WARMUP_DELAY_MS = 2_600L

        private val COMPANION_WATCH_PACKAGES = listOf(
            "com.huawei.health",
            "com.garmin.android.apps.connectmobile",
            "com.mi.health",
            "com.huami.watch.hmwatchmanager",
            "com.samsung.android.app.watchmanager"
        )

        fun warmUpWatchApp(context: Context) {
            val pm = context.packageManager
            for (pkg in COMPANION_WATCH_PACKAGES) {
                try {
                    pm.getPackageInfo(pkg, 0)
                    val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                    }
                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                        break
                    }
                } catch (_: PackageManager.NameNotFoundException) {
                } catch (_: Exception) {
                }
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var shiftTitle = "Báo thức"
    private var shiftDetail = "Đến giờ trực"
    private var endTimeMs = 0L
    private var sessionActive = false
    private var vibActive = false
    private var seq = 0

    private var countdownRemainingMs = 0L
    private var countdownConfiguredLabel = ""
    private var countdownPaused = false

    private val pulseTask = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            if (System.currentTimeMillis() >= endTimeMs) {
                stopAll()
                return
            }
            if (!vibActive) return

            seq++
            if (seq == 1 || seq % 5 == 0) {
                handler.post { wakeCompanionWatchApps() }
            }
            vibrateNow()
            pushWatchPulse(seq)
            handler.postDelayed(this, PULSE_INTERVAL_MS)
        }
    }

    private val resumeTask = Runnable {
        if (!sessionActive) return@Runnable
        if (System.currentTimeMillis() >= endTimeMs) {
            stopAll()
            return@Runnable
        }
        startVibCycle()
    }

    private val napTickTask = object : Runnable {
        override fun run() {
            if (countdownPaused || countdownRemainingMs <= 0L) return
            val nextRemaining = (countdownRemainingMs - 1_000L).coerceAtLeast(0L)
            countdownRemainingMs = nextRemaining
            if (nextRemaining == 0L) {
                completeCountdownSession()
            } else {
                handler.postDelayed(this, 1_000L)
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
        createChannel()
        ensureForegroundImmediately("Đang khởi động")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val action = intent?.action
        when (action) {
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
                if (passedSec >= 0L) {
                    countdownRemainingMs = passedSec * 1_000L
                }
                countdownPaused = true
                handler.removeCallbacks(napTickTask)
                handler.removeCallbacks(napFinishTask)
                updateFgNotif("Tạm dừng đếm ngược")
            }
            ACTION_RESUME_NAP_TIMER -> {
                if (countdownRemainingMs > 0L) {
                    countdownPaused = false
                    val repo = ScheduleRepository(this)
                    val targetEpoch = System.currentTimeMillis() + countdownRemainingMs
                    repo.saveSettings(repo.getSettings().copy(napCountdownEndEpochMs = targetEpoch))
                    updateFgNotif("Đang đếm ngược")
                    handler.removeCallbacks(napTickTask)
                    handler.removeCallbacks(napFinishTask)
                    handler.postDelayed(napTickTask, 1_000L)
                    handler.postDelayed(napFinishTask, countdownRemainingMs)
                }
            }
            ACTION_STOP_NAP_TIMER -> {
                countdownPaused = false
                countdownRemainingMs = 0L
                handler.removeCallbacks(napTickTask)
                handler.removeCallbacks(napFinishTask)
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
                    wakeCompanionWatchApps()
                    if (!sessionActive && countdownRemainingMs <= 0L) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }, 250L)
            }
            ACTION_SNOOZE_1MIN -> {
                if (!sessionActive) ensureForegroundImmediately("Tạm ngừng 1 phút")
                snooze1Min()
            }
            ACTION_CANCEL_1H -> {
                ensureForegroundImmediately("Đang hủy báo thức")
                val extraNotifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
                if (extraNotifId > 0) {
                    (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(extraNotifId)
                }
                stopAll()
            }
            else -> {
                ensureForegroundImmediately("Đang chạy")
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureForegroundImmediately(statusText: String) {
        try {
            startForeground(FG_ID, buildFgNotif(statusText))
        } catch (_: Exception) {
        }
    }

    private fun startNapCountdownSeconds(totalSeconds: Long, label: String) {
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        val delayMs = totalSeconds * 1_000L
        val targetEpoch = System.currentTimeMillis() + delayMs
        val mins = ((totalSeconds + 59L) / 60L).toInt().coerceIn(1, 180)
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
        acquireWakeLock()
        updateFgNotif("Đếm ngược $label")
        handler.postDelayed({ wakeCompanionWatchApps() }, 300L)
        handler.postDelayed(napTickTask, 1_000L)
        handler.postDelayed(napFinishTask, delayMs)
    }

    private fun startSession() {
        clearTimers()
        val now = System.currentTimeMillis()
        endTimeMs = now + WINDOW_MS
        sessionActive = true
        vibActive = true
        seq = 1

        acquireWakeLock()
        updateFgNotif("Đang rung")
        handler.postDelayed(expireTask, WINDOW_MS)
        vibrateNow()
        openPopup()
        wakeCompanionWatchApps()
        pushWatchPulse(seq)
        handler.postDelayed(pulseTask, PULSE_INTERVAL_MS)
    }

    private fun startVibCycle() {
        if (!sessionActive) return
        handler.removeCallbacks(pulseTask)
        vibActive = true
        seq++
        acquireWakeLock()
        updateFgNotif("Đang rung")
        vibrateNow()
        openPopup()
        wakeCompanionWatchApps()
        pushWatchPulse(seq)
        handler.postDelayed(pulseTask, PULSE_INTERVAL_MS)
    }

    private fun snooze1Min() {
        if (!sessionActive) {
            sessionActive = true
            endTimeMs = System.currentTimeMillis() + WINDOW_MS
        }
        clearTimers()
        vibActive = false
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLock()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))

        val rem = endTimeMs - System.currentTimeMillis()
        if (rem <= 0L) {
            stopAll()
            return
        }

        updateFgNotif("Tạm ngừng 1 phút")
        handler.postDelayed(expireTask, rem)
        handler.postDelayed(resumeTask, minOf(SNOOZE_MS, rem))
    }

    private fun stopAll() {
        sessionActive = false
        vibActive = false
        countdownPaused = false
        countdownRemainingMs = 0L
        clearTimers()
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLock()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun wakeCompanionWatchApps() {
        warmUpWatchApp(this)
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

    private fun vibrateNow() {
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 800, 150, 800),
                        intArrayOf(0, 255, 0, 255),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(1600)
            }
        } catch (_: Exception) {
        }
    }

    private fun pushWatchPulse(n: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(PULSE_ID)

        val openPopupPi = createOpenPopupPendingIntent(7000 + (n % 100))
        val cancelPi = PendingIntent.getService(
            this,
            9000 + n,
            Intent(this, AlarmService::class.java).apply { action = ACTION_CANCEL_1H },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(WatchNotifier.loadAppAvatarBitmap(this))
            .setContentTitle(shiftTitle)
            .setContentText("$shiftDetail • #$n")
            .setContentIntent(openPopupPi)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .addAction(0, "Hủy báo thức", cancelPi)
            .build()

        nm.notify(PULSE_ID, notif)
    }

    private fun cancelPulseNotif() {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(PULSE_ID)
    }

    private fun buildFgNotif(text: String) = run {
        val openPopupPi = createOpenPopupPendingIntent(7700)
        val cancelPi = PendingIntent.getService(
            this,
            999,
            Intent(this, AlarmService::class.java).apply { action = ACTION_CANCEL_1H },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setLargeIcon(WatchNotifier.loadAppAvatarBitmap(this))
            .setContentTitle(shiftTitle)
            .setContentText(text)
            .setContentIntent(openPopupPi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Hủy báo thức", cancelPi)
            .build()
    }

    private fun updateFgNotif(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(FG_ID, buildFgNotif(text))
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "TrucCaAlarm::WakePopupLock"
        ).apply {
            acquire(2 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun clearTimers() {
        handler.removeCallbacks(pulseTask)
        handler.removeCallbacks(resumeTask)
        handler.removeCallbacks(expireTask)
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Rung đồng hồ", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 200, 800)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        sessionActive = false
        vibActive = false
        countdownPaused = false
        countdownRemainingMs = 0L
        clearTimers()
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLock()
        super.onDestroy()
    }
}
