package com.trucca.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.trucca.alarm.MainActivity
import com.trucca.alarm.data.ScheduleRepository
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

    fun warmUpWatchService(context: Context) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_WARMUP_WATCH
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }

    fun startNapCountdown(context: Context, minutes: Int) {
        val safeMin = minutes.coerceIn(1, 180)
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START_NAP_TIMER
            putExtra(AlarmService.EXTRA_NAP_MINUTES, safeMin)
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
            context.startService(intent)
        }
    }

    fun cancelNapCountdown(context: Context) {
        val repo = ScheduleRepository(context)
        val current = repo.getSettings()
        repo.saveSettings(current.copy(napCountdownEndEpochMs = 0L))
    }

    fun rescheduleAll(context: Context): Int {
        cancelAll(context)
        val repo = ScheduleRepository(context)
        val settings = repo.getSettings()
        if (!settings.alarmEnabled) return 0

        val now = LocalDateTime.now()
        val activeKip = settings.effectiveKipForMonth(YearMonth.from(now))
        val upcoming = repo.getUpcomingShiftsForKip(activeKip, now, MAX_SCHEDULED_ALARMS - 6)
        var scheduledCount = 0

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM")
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

        upcoming.forEach { shift ->
            if (scheduledCount < MAX_SCHEDULED_ALARMS && shift.alarmDateTime.isAfter(now)) {
                val triggerMillis = shift.alarmDateTime
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()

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

        // Lên lịch cho các báo thức tự do đang bật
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
                    .toEpochMilli()
                val labelPart = if (item.label.isNotBlank()) item.label else "Báo thức"
                val detail = "$labelPart • ${candidateDt.format(timeFmt)} • ${candidateDt.toLocalDate().format(dateFmt)}"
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
        val repo = ScheduleRepository(context)
        val settings = repo.getSettings()
        val now = LocalDateTime.now()
        val activeKip = settings.effectiveKipForMonth(YearMonth.from(now))
        val nextShift = repo.getUpcomingShiftsForKip(activeKip, now, 1).firstOrNull()
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM")

        val detail = if (nextShift != null) {
            val range = settings.shiftTimeConfig.formattedRange(nextShift.shiftType)
            val lunarTag = LunarCalendarUtil.fromSolar(nextShift.shiftDate).compactTag()
            "${nextShift.shiftType.displayName} • $range • ${nextShift.shiftDate.format(dateFmt)}$lunarTag"
        } else {
            "07:00 – 15:00"
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = System.currentTimeMillis() + delaySeconds * 1000L
        scheduleExact(
            context = context,
            alarmManager = alarmManager,
            requestCode = TEST_REQUEST_CODE,
            triggerAtMillis = triggerAtMillis,
            title = "Báo thức",
            detail = detail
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
