package com.trucca.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.trucca.alarm.MainActivity
import com.trucca.alarm.data.ScheduleRepository
import com.trucca.alarm.model.CustomAlarmItem
import com.trucca.alarm.model.LunarCalendarUtil
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ShiftAlarmScheduler {

    private const val MAX_SCHEDULED_ALARMS = 20
    private const val BASE_REQUEST_CODE = 5000
    private const val TEST_REQUEST_CODE = 9999

    @Suppress("UNUSED_PARAMETER")
    fun warmUpWatchService(context: Context) {
        // Không đánh thức sớm khi mở app/lưu cài đặt; chỉ kích hoạt khi báo thức nổ
    }

    fun startNapCountdownSeconds(context: Context, totalSeconds: Long, durationLabel: String) {
        val safeSec = totalSeconds.coerceIn(1L, 24L * 3600L)
        val label = durationLabel.ifBlank { formatHms(safeSec) }
        WatchPulseEngine.startCountdown(context, safeSec, label)
    }

    fun startNapCountdown(context: Context, minutes: Int) {
        val safeMin = minutes.coerceIn(1, 180)
        val totalSec = safeMin * 60L
        startNapCountdownSeconds(context, totalSec, formatHms(totalSec))
    }

    fun startNapCountdownHms(context: Context, hours: Int, minutes: Int, seconds: Int) {
        val h = hours.coerceIn(0, 99)
        val m = minutes.coerceIn(0, 59)
        val s = seconds.coerceIn(0, 59)
        val totalSec = (h * 3600L + m * 60L + s).coerceAtLeast(1L)
        startNapCountdownSeconds(context, totalSec, formatHms(totalSec))
    }

    fun pauseNapCountdown(context: Context, remainingSeconds: Long) {
        WatchPulseEngine.pauseCountdown(context, remainingSeconds)
    }

    fun resumeNapCountdown(context: Context) {
        WatchPulseEngine.resumeCountdown(context)
    }

    fun stopNapCountdown(context: Context) {
        val repo = ScheduleRepository(context)
        val current = repo.getSettings()
        repo.saveSettings(current.copy(napCountdownEndEpochMs = 0L))
        WatchPulseEngine.stopCountdown(context)
    }

    fun cancelNapCountdown(context: Context) {
        stopNapCountdown(context)
    }

    fun formatHms(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun buildCustomAlarmDetail(item: CustomAlarmItem): String {
        val trimmed = item.label.trim()
        return if (trimmed.isNotEmpty()) {
            "ĐÃ ĐẾN GIỜ: $trimmed"
        } else {
            "ĐÃ ĐẾN GIỜ"
        }
    }

    fun rescheduleAll(context: Context): Int {
        cancelAll(context)
        val repo = ScheduleRepository(context)
        val settings = repo.getSettings()

        val now = LocalDateTime.now()
        val activeKip = settings.effectiveKipForMonth(YearMonth.from(now))
        val upcoming = repo.getUpcomingShiftsForKip(activeKip, now, MAX_SCHEDULED_ALARMS - 6)
        var scheduledCount = 0

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM")

        upcoming.forEach { shift ->
            if (scheduledCount < MAX_SCHEDULED_ALARMS && shift.alarmDateTime.isAfter(now)) {
                val triggerMillis = shift.alarmDateTime
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli() - WatchPulseEngine.PRE_TRIGGER_LEAD_MS

                val range = settings.shiftTimeConfig.formattedRange(shift.shiftType)
                val title = "Báo thức"
                val lunarTag = LunarCalendarUtil.fromSolar(shift.shiftDate).compactTag()
                val detail = "${shift.shiftType.displayName} • $range • ${shift.shiftDate.format(dateFmt)}$lunarTag"

                scheduleExact(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = BASE_REQUEST_CODE + scheduledCount,
                    triggerAtMillis = triggerMillis,
                    title = title,
                    detail = detail
                )
                scheduledCount++
            }
        }

        val today = now.toLocalDate()
        settings.customAlarms.filter { it.enabled }.forEach { item ->
            if (scheduledCount >= MAX_SCHEDULED_ALARMS) return@forEach
            val targetDate = item.targetDate?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { null }
            }
            val candidateDt: LocalDateTime? = if (targetDate != null) {
                val dt = LocalDateTime.of(targetDate, LocalTime.of(item.hour, item.minute))
                if (dt.isAfter(now)) dt else null
            } else {
                val dtToday = LocalDateTime.of(today, LocalTime.of(item.hour, item.minute))
                if (dtToday.isAfter(now)) dtToday else dtToday.plusDays(1)
            }

            if (candidateDt != null) {
                val triggerMillis = candidateDt
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli() - WatchPulseEngine.PRE_TRIGGER_LEAD_MS
                val detail = buildCustomAlarmDetail(item)
                scheduleExact(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = BASE_REQUEST_CODE + scheduledCount,
                    triggerAtMillis = triggerMillis,
                    title = "Báo thức",
                    detail = detail
                )
                scheduledCount++
            }
        }

        return scheduledCount
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Long = 5) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val effectiveDelayMs = (delaySeconds * 1_000L - WatchPulseEngine.PRE_TRIGGER_LEAD_MS).coerceAtLeast(0L)
        val triggerAtMillis = System.currentTimeMillis() + effectiveDelayMs
        scheduleExact(
            context = context,
            alarmManager = alarmManager,
            requestCode = TEST_REQUEST_CODE,
            triggerAtMillis = triggerAtMillis,
            title = "Thử chuông",
            detail = "THỬ CHUÔNG"
        )
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0 until MAX_SCHEDULED_ALARMS) {
            val pi = PendingIntent.getBroadcast(
                context,
                BASE_REQUEST_CODE + i,
                Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    private fun scheduleExact(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        detail: String
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmService.EXTRA_TITLE, title)
            putExtra(AlarmService.EXTRA_DETAIL, detail)
        }
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        if (canExact) {
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(info, operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        }
    }
}
