package com.trucca.alarm.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.trucca.alarm.model.ActiveShiftInfo
import com.trucca.alarm.model.AppSettings
import com.trucca.alarm.model.DaySchedule
import com.trucca.alarm.model.LearnedSwapPattern
import com.trucca.alarm.model.RolePersonnelEntry
import com.trucca.alarm.model.ShiftType
import com.trucca.alarm.model.UpcomingShiftInfo
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

data class MonthBackupSnapshot(
    val schedules: List<DaySchedule> = emptyList(),
    val kipMembers: Map<String, String> = emptyMap(),
    val otherRoles: Map<String, List<RolePersonnelEntry>> = emptyMap()
)

class ScheduleRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getSettings(): AppSettings {
        cachedSettings?.let { return it }
        val raw = prefs.getString(KEY_SETTINGS, null)
        val loaded = if (raw.isNullOrBlank()) {
            AppSettings(watchSyncEnabled = true, alarmEnabled = true)
        } else {
            try {
                (gson.fromJson(raw, AppSettings::class.java) ?: AppSettings()).copy(
                    watchSyncEnabled = true,
                    alarmEnabled = true
                )
            } catch (_: Exception) {
                AppSettings(watchSyncEnabled = true, alarmEnabled = true)
            }
        }
        cachedSettings = loaded
        return loaded
    }

    fun saveSettings(settings: AppSettings) {
        val currentMonthKey = settings.monthKey(YearMonth.now())
        val syncedMonthlyKips = settings.monthlyKipMap.toMutableMap().apply {
            if (!containsKey(currentMonthKey)) {
                put(currentMonthKey, settings.selectedKip)
            }
        }
        val normalized = settings.copy(
            selectedKip = syncedMonthlyKips[currentMonthKey] ?: settings.selectedKip,
            monthlyKipMap = syncedMonthlyKips,
            watchSyncEnabled = true,
            alarmEnabled = true
        )
        cachedSettings = normalized
        prefs.edit().putString(KEY_SETTINGS, gson.toJson(normalized)).apply()
    }

    fun backupMonthBeforeImport(yearMonth: YearMonth) {
        val settings = getSettings()
        val key = settings.monthKey(yearMonth)
        val prefix = "%04d-%02d-".format(yearMonth.year, yearMonth.monthValue)
        val monthSchedules = getAllSchedules().values.filter { it.date.startsWith(prefix) }.sortedBy { it.date }
        val monthMembers = settings.monthlyKipMembers[key].orEmpty()
        val monthOtherRoles = settings.monthlyOtherRolesByKip[key].orEmpty()
        if (monthSchedules.isEmpty() && monthMembers.isEmpty() && monthOtherRoles.isEmpty()) return

        val backups = loadMonthBackups().toMutableMap()
        backups[key] = MonthBackupSnapshot(
            schedules = monthSchedules,
            kipMembers = monthMembers,
            otherRoles = monthOtherRoles
        )
        prefs.edit().putString(KEY_MONTH_BACKUPS, gson.toJson(backups)).apply()
    }

    fun hasMonthBackup(yearMonth: YearMonth): Boolean {
        val key = getSettings().monthKey(yearMonth)
        return loadMonthBackups().containsKey(key)
    }

    fun restoreMonthBackup(yearMonth: YearMonth): Boolean {
        val settings = getSettings()
        val key = settings.monthKey(yearMonth)
        val backups = loadMonthBackups()
        val snapshot = backups[key] ?: return false

        val prefix = "%04d-%02d-".format(yearMonth.year, yearMonth.monthValue)
        val nextSchedules = getAllSchedules().filterKeys { !it.startsWith(prefix) }.toMutableMap()
        snapshot.schedules.forEach { nextSchedules[it.date] = it }
        saveSchedulesMap(nextSchedules)

        val nextMembers = settings.monthlyKipMembers.toMutableMap().apply {
            if (snapshot.kipMembers.isEmpty()) remove(key) else put(key, snapshot.kipMembers)
        }
        val nextOtherRoles = settings.monthlyOtherRolesByKip.toMutableMap().apply {
            if (snapshot.otherRoles.isEmpty()) remove(key) else put(key, snapshot.otherRoles)
        }
        saveSettings(
            settings.copy(
                monthlyKipMembers = nextMembers,
                monthlyOtherRolesByKip = nextOtherRoles
            )
        )
        return true
    }

private fun loadMonthBackups(): Map<String, MonthBackupSnapshot> {
        val raw = prefs.getString(KEY_MONTH_BACKUPS, null) ?: return emptyMap()
        return try {
            val mapType = TypeToken.getParameterized(
                Map::class.java,
                String::class.java,
                MonthBackupSnapshot::class.java
            ).type
            @Suppress("UNCHECKED_CAST")
            gson.fromJson(raw, mapType) as? Map<String, MonthBackupSnapshot> ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }
   
    fun upsertMonthlyKipMembers(yearMonth: YearMonth, importedMembers: Map<String, String>) {
        if (importedMembers.isEmpty()) return
        val current = getSettings()
        val key = current.monthKey(yearMonth)
        val existingMonthMap = current.monthlyKipMembers[key].orEmpty().toMutableMap()
        val globalMembersMap = current.kipMembers.toMutableMap()

        importedMembers.forEach { (rawKip, members) ->
            val kip = rawKip.trim().uppercase()
            val cleaned = members.trim()
            if (kip.isNotBlank() && cleaned.isNotBlank()) {
                existingMonthMap[kip] = cleaned
                if (yearMonth == YearMonth.now()) {
                    globalMembersMap[kip] = cleaned
                }
            }
        }

        val updatedMonthlyMembers = current.monthlyKipMembers.toMutableMap().apply {
            put(key, existingMonthMap)
        }
        saveSettings(
            current.copy(
                kipMembers = globalMembersMap,
                monthlyKipMembers = updatedMonthlyMembers
            )
        )
    }

    fun upsertMonthlyOtherRoles(
        yearMonth: YearMonth,
        importedOtherRoles: Map<String, List<RolePersonnelEntry>>
    ) {
        if (importedOtherRoles.isEmpty()) return
        val current = getSettings()
        val key = current.monthKey(yearMonth)
        val existingForMonth = current.monthlyOtherRolesByKip[key].orEmpty().toMutableMap()
        importedOtherRoles.forEach { (rawKip, roles) ->
            val kip = rawKip.trim().uppercase()
            if (kip.isNotBlank()) {
                val cleanedRoles = roles.filter {
                    it.roleTitle.isNotBlank() || it.membersText.isNotBlank()
                }
                if (cleanedRoles.isNotEmpty()) {
                    existingForMonth[kip] = cleanedRoles
                }
            }
        }
        val updatedAll = current.monthlyOtherRolesByKip.toMutableMap().apply {
            put(key, existingForMonth)
        }
        saveSettings(current.copy(monthlyOtherRolesByKip = updatedAll))
    }

    fun saveMonthOtherRolesForKip(
        yearMonth: YearMonth,
        kip: String,
        roles: List<RolePersonnelEntry>
    ) {
        val normalizedKip = kip.trim().uppercase()
        if (normalizedKip.isBlank()) return
        val current = getSettings()
        val key = current.monthKey(yearMonth)
        val monthMap = current.monthlyOtherRolesByKip[key].orEmpty().toMutableMap()
        val cleanedList = roles.filter { it.roleTitle.isNotBlank() || it.membersText.isNotBlank() }
        if (cleanedList.isEmpty()) {
            monthMap.remove(normalizedKip)
        } else {
            monthMap[normalizedKip] = cleanedList
        }
        val nextAll = current.monthlyOtherRolesByKip.toMutableMap().apply {
            if (monthMap.isEmpty()) remove(key) else put(key, monthMap)
        }
        saveSettings(current.copy(monthlyOtherRolesByKip = nextAll))
    }

    fun getAllSchedules(): Map<String, DaySchedule> {
        cachedSchedules?.let { return it }
        val raw = prefs.getString(KEY_SCHEDULES, null)
        val loaded: Map<String, DaySchedule> = if (raw.isNullOrBlank()) {
            emptyMap()
        } else {
            try {
                val type = object : TypeToken<List<DaySchedule>>() {}.type
                val list: List<DaySchedule> = gson.fromJson(raw, type) ?: emptyList()
                list.associateBy { it.date }
            } catch (_: Exception) {
                emptyMap()
            }
        }
        cachedSchedules = loaded
        return loaded
    }

    fun saveSchedulesMap(map: Map<String, DaySchedule>) {
        val sortedMap = map.toSortedMap()
        cachedSchedules = sortedMap
        prefs.edit().putString(KEY_SCHEDULES, gson.toJson(sortedMap.values.toList())).apply()
    }

    private fun mergeDaySchedule(existing: DaySchedule?, incoming: DaySchedule): DaySchedule {
        return if (existing != null) {
            incoming.copy(
                morningMembers = incoming.morningMembers.ifBlank { existing.morningMembers },
                afternoonMembers = incoming.afternoonMembers.ifBlank { existing.afternoonMembers },
                nightMembers = incoming.nightMembers.ifBlank { existing.nightMembers }
            )
        } else {
            incoming
        }
    }

    fun upsertSchedules(items: List<DaySchedule>) {
        val current = getAllSchedules().toMutableMap()
        items.forEach { incoming ->
            current[incoming.date] = mergeDaySchedule(current[incoming.date], incoming)
        }
        saveSchedulesMap(current)

        val orig = loadSchedulesByKey(KEY_ORIGINAL_SCHEDULES)?.toMutableMap() ?: current.toMutableMap()
        items.forEach { incoming ->
            orig[incoming.date] = mergeDaySchedule(orig[incoming.date], incoming)
        }
        saveSchedulesByKey(KEY_ORIGINAL_SCHEDULES, orig)
    }

    fun applySwapSchedules(updatedDays: List<DaySchedule>) {
        val current = getAllSchedules()
        if (prefs.getString(KEY_ORIGINAL_SCHEDULES, null).isNullOrBlank() && current.isNotEmpty()) {
            saveSchedulesByKey(KEY_ORIGINAL_SCHEDULES, current)
        }

        val undoStack = loadHistoryStack(KEY_UNDO_STACK).toMutableList()
        undoStack.add(current.values.sortedBy { it.date })
        saveHistoryStack(KEY_UNDO_STACK, undoStack.takeLast(20))

        prefs.edit().remove(KEY_REDO_STACK).apply()

        val next = current.toMutableMap()
        updatedDays.forEach { incoming ->
            next[incoming.date] = mergeDaySchedule(next[incoming.date], incoming)
        }
        saveSchedulesMap(next)
    }

    fun canUndoSwap(): Boolean = loadHistoryStack(KEY_UNDO_STACK).isNotEmpty()

    fun canRedoSwap(): Boolean = loadHistoryStack(KEY_REDO_STACK).isNotEmpty()

    fun undoLastSwap(): Boolean {
        val undoStack = loadHistoryStack(KEY_UNDO_STACK).toMutableList()
        if (undoStack.isEmpty()) return false
        val previousSnapshot = undoStack.removeAt(undoStack.lastIndex).associateBy { it.date }

        val currentList = getAllSchedules().values.sortedBy { it.date }
        val redoStack = loadHistoryStack(KEY_REDO_STACK).toMutableList()
        redoStack.add(currentList)
        saveHistoryStack(KEY_REDO_STACK, redoStack.takeLast(20))

        saveHistoryStack(KEY_UNDO_STACK, undoStack)
        saveSchedulesMap(previousSnapshot)
        return true
    }

    fun redoLastSwap(): Boolean {
        val redoStack = loadHistoryStack(KEY_REDO_STACK).toMutableList()
        if (redoStack.isEmpty()) return false
        val nextSnapshot = redoStack.removeAt(redoStack.lastIndex).associateBy { it.date }

        val currentList = getAllSchedules().values.sortedBy { it.date }
        val undoStack = loadHistoryStack(KEY_UNDO_STACK).toMutableList()
        undoStack.add(currentList)
        saveHistoryStack(KEY_UNDO_STACK, undoStack.takeLast(20))

        saveHistoryStack(KEY_REDO_STACK, redoStack)
        saveSchedulesMap(nextSnapshot)
        return true
    }

    fun restoreOriginalSchedule(): Boolean {
        val original = loadSchedulesByKey(KEY_ORIGINAL_SCHEDULES)
        if (original.isNullOrEmpty()) return false
        val currentList = getAllSchedules().values.sortedBy { it.date }
        val undoStack = loadHistoryStack(KEY_UNDO_STACK).toMutableList()
        undoStack.add(currentList)
        saveHistoryStack(KEY_UNDO_STACK, undoStack.takeLast(20))
        prefs.edit().remove(KEY_REDO_STACK).apply()
        saveSchedulesMap(original)
        return true
    }

    fun deleteMonthSchedule(yearMonth: YearMonth): Boolean {
        val prefix = "%04d-%02d-".format(yearMonth.year, yearMonth.monthValue)
        val current = getAllSchedules()
        val filtered = current.filterKeys { !it.startsWith(prefix) }
        if (filtered.size == current.size) return false
        saveSchedulesMap(filtered)

        val orig = loadSchedulesByKey(KEY_ORIGINAL_SCHEDULES)?.filterKeys { !it.startsWith(prefix) }
        if (orig != null) saveSchedulesByKey(KEY_ORIGINAL_SCHEDULES, orig)

        val settings = getSettings()
        val key = settings.monthKey(yearMonth)
        if (key in settings.monthlyKipMap || key in settings.monthlyKipMembers || key in settings.monthlyOtherRolesByKip) {
            saveSettings(
                settings.copy(
                    monthlyKipMap = settings.monthlyKipMap - key,
                    monthlyKipMembers = settings.monthlyKipMembers - key,
                    monthlyOtherRolesByKip = settings.monthlyOtherRolesByKip - key
                )
            )
        }
        return true
    }

    fun keepRecentMonthsOnly(keepCount: Int = 2): Int {
        val safeKeep = keepCount.coerceIn(1, 3)
        val current = getAllSchedules()
        if (current.isEmpty()) return 0

        val monthsPresent = current.keys
            .mapNotNull { dateStr ->
                if (dateStr.length >= 7) {
                    try { YearMonth.parse(dateStr.substring(0, 7)) } catch (_: Exception) { null }
                } else null
            }
            .distinct()
            .sorted()

        if (monthsPresent.size <= safeKeep) return 0
        val keptMonths = monthsPresent.takeLast(safeKeep).toSet()
        val keptPrefixes = keptMonths.map { "%04d-%02d-".format(it.year, it.monthValue) }

        val filtered = current.filterKeys { dateStr -> keptPrefixes.any { dateStr.startsWith(it) } }
        val removedCount = current.size - filtered.size
        if (removedCount > 0) {
            saveSchedulesMap(filtered)
            val orig = loadSchedulesByKey(KEY_ORIGINAL_SCHEDULES)?.filterKeys { dateStr ->
                keptPrefixes.any { dateStr.startsWith(it) }
            }
            if (orig != null) saveSchedulesByKey(KEY_ORIGINAL_SCHEDULES, orig)
        }
        return removedCount
    }

    private fun loadHistoryStack(key: String): List<List<DaySchedule>> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<List<DaySchedule>>>() {}.type
            gson.fromJson<List<List<DaySchedule>>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveHistoryStack(key: String, stack: List<List<DaySchedule>>) {
        prefs.edit().putString(key, gson.toJson(stack)).apply()
    }

    private fun loadSchedulesByKey(key: String): Map<String, DaySchedule>? {
        val raw = prefs.getString(key, null)
        if (raw.isNullOrBlank()) return null
        return try {
            val type = object : TypeToken<List<DaySchedule>>() {}.type
            val list: List<DaySchedule> = gson.fromJson(raw, type) ?: emptyList()
            if (list.isEmpty()) null else list.associateBy { it.date }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveSchedulesByKey(key: String, map: Map<String, DaySchedule>) {
        val sortedMap = map.toSortedMap()
        prefs.edit().putString(key, gson.toJson(sortedMap.values.toList())).apply()
    }

    fun saveDayExact(day: DaySchedule) {
        val current = getAllSchedules().toMutableMap()
        current[day.date] = day
        saveSchedulesMap(current)
    }

    fun getSchedulesForMonth(yearMonth: YearMonth): List<DaySchedule> {
        val all = getAllSchedules()
        val prefix = "%04d-%02d-".format(yearMonth.year, yearMonth.monthValue)
        return all.values.filter { it.date.startsWith(prefix) }.sortedBy { it.date }
    }

    fun computeShiftWindow(date: LocalDate, type: ShiftType, settings: AppSettings): Pair<LocalDateTime, LocalDateTime> {
        val cfg = settings.shiftTimeConfig
        val (sh, sm) = cfg.startHourMinute(type)
        val (eh, em) = cfg.endHourMinute(type)
        val start = LocalDateTime.of(date, LocalTime.of(sh, sm))
        var end = LocalDateTime.of(date, LocalTime.of(eh, em))
        if (!end.isAfter(start)) {
            end = end.plusDays(1)
        }
        return start to end
    }

    fun getCurrentActiveShift(now: LocalDateTime = LocalDateTime.now()): ActiveShiftInfo? {
        val settings = getSettings()
        val schedules = getAllSchedules()
        val candidateDates = listOf(now.toLocalDate().minusDays(1), now.toLocalDate())

        for (d in candidateDates) {
            val daySchedule = schedules[d.toString()] ?: continue
            val monthMembers = settings.effectiveKipMembersForMonth(YearMonth.from(d))
            for (type in ShiftType.entries) {
                val (start, end) = computeShiftWindow(d, type, settings)
                if (!now.isBefore(start) && now.isBefore(end)) {
                    val kip = daySchedule.kipFor(type)
                    val remaining = Duration.between(now, end).seconds.coerceAtLeast(0)
                    val total = Duration.between(start, end).seconds.coerceAtLeast(1)
                    val members = daySchedule.customMembersFor(type)
                        .ifBlank { monthMembers[kip].orEmpty() }
                    return ActiveShiftInfo(
                        shiftDate = d,
                        shiftType = type,
                        kip = kip,
                        startDateTime = start,
                        endDateTime = end,
                        remainingSeconds = remaining,
                        totalSeconds = total,
                        membersText = members
                    )
                }
            }
        }
        return null
    }

    fun getUpcomingShiftsForKip(
        kip: String,
        from: LocalDateTime = LocalDateTime.now(),
        limit: Int = 15
    ): List<UpcomingShiftInfo> {
        val settings = getSettings()
        val schedules = getAllSchedules()
        val result = mutableListOf<UpcomingShiftInfo>()

        val minDateStr = from.toLocalDate().minusDays(1).toString()
        for ((dateStr, daySchedule) in schedules) {
            if (dateStr < minDateStr) continue
            val d = try { LocalDate.parse(dateStr) } catch (_: Exception) { continue }
            val monthKip = settings.effectiveKipForMonth(YearMonth.from(d))
            val targetKip = if (monthKip.isNotBlank()) monthKip else kip
            for (type in ShiftType.entries) {
                if (daySchedule.kipFor(type).equals(targetKip, ignoreCase = true)) {
                    val (start, end) = computeShiftWindow(d, type, settings)
                    if (start.isAfter(from)) {
                        val leadMin = settings.alarmLeadMinutes(type).toLong()
                        val alarmTime = start.minusMinutes(leadMin)
                        val secondsUntil = Duration.between(from, start).seconds.coerceAtLeast(0)
                        result.add(
                            UpcomingShiftInfo(
                                shiftDate = d,
                                shiftType = type,
                                kip = targetKip,
                                startDateTime = start,
                                endDateTime = end,
                                secondsUntilStart = secondsUntil,
                                alarmDateTime = alarmTime
                            )
                        )
                        if (result.size >= limit) return result
                    }
                }
            }
        }
        return result
    }

    fun getLearnedSwapPatterns(): List<LearnedSwapPattern> {
        cachedLearnedPatterns?.let { return it }
        val raw = prefs.getString(KEY_LEARNED_SWAPS, null)
        val loaded: List<LearnedSwapPattern> = if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            try {
                val type = object : TypeToken<List<LearnedSwapPattern>>() {}.type
                gson.fromJson(raw, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        cachedLearnedPatterns = loaded
        return loaded
    }

    fun saveLearnedSwapPattern(pattern: LearnedSwapPattern) {
        val updated = (getLearnedSwapPatterns() + pattern).takeLast(30)
        cachedLearnedPatterns = updated
        prefs.edit().putString(KEY_LEARNED_SWAPS, gson.toJson(updated)).apply()
    }

    companion object {
        private const val PREFS_NAME = "truc_ca_prefs"
        private const val KEY_SETTINGS = "app_settings"
        private const val KEY_SCHEDULES = "day_schedules"
        private const val KEY_ORIGINAL_SCHEDULES = "original_day_schedules"
        private const val KEY_MONTH_BACKUPS = "month_import_backups"
        private const val KEY_UNDO_STACK = "swap_undo_stack"
        private const val KEY_REDO_STACK = "swap_redo_stack"
        private const val KEY_LEARNED_SWAPS = "learned_swap_patterns"

        @Volatile
        private var cachedLearnedPatterns: List<LearnedSwapPattern>? = null

        @Volatile
        private var cachedSettings: AppSettings? = null

        @Volatile
        private var cachedSchedules: Map<String, DaySchedule>? = null

        fun formatCountdown(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val days = safe / 86400
            val hours = (safe % 86400) / 3600
            val minutes = (safe % 3600) / 60
            return when {
                days > 0 -> "${days} ngày ${hours} giờ ${minutes} phút"
                hours > 0 -> "${hours} giờ ${minutes} phút"
                else -> "${minutes} phút"
            }
        }
    }
}
