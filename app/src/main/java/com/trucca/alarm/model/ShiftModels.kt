package com.trucca.alarm.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

enum class ShiftType(val displayName: String, val shortName: String) {
    MORNING("Ca Sáng", "Sáng"),
    AFTERNOON("Ca Chiều", "Chiều"),
    NIGHT("Ca Khuya", "Khuya")
}

enum class GlassThemeId(val label: String) {
    OCEAN("Ánh Xanh Dương"),
    EMERALD("Ánh Xanh Ngọc"),
    VIOLET("Ánh Tím"),
    AMBER("Ánh Vàng"),
    CRIMSON("Ánh Hồng Đỏ"),
    TITANIUM("Pha Lê Trắng")
}

data class RolePersonnelEntry(
    val roleTitle: String,
    val membersText: String
)

data class CustomAlarmItem(
    val id: String,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val targetDate: String? = null,
    val repeatDaily: Boolean = false,
    val enabled: Boolean = true
)

data class DaySchedule(
    val date: String, // YYYY-MM-DD
    val morningKip: String,
    val afternoonKip: String,
    val nightKip: String,
    val morningMembers: String = "",
    val afternoonMembers: String = "",
    val nightMembers: String = ""
) {
    fun kipFor(shiftType: ShiftType): String = when (shiftType) {
        ShiftType.MORNING -> morningKip
        ShiftType.AFTERNOON -> afternoonKip
        ShiftType.NIGHT -> nightKip
    }

    fun customMembersFor(shiftType: ShiftType): String = when (shiftType) {
        ShiftType.MORNING -> morningMembers
        ShiftType.AFTERNOON -> afternoonMembers
        ShiftType.NIGHT -> nightMembers
    }

    fun hasCustomMembers(): Boolean {
        return morningMembers.isNotBlank() || afternoonMembers.isNotBlank() || nightMembers.isNotBlank()
    }
}

data class ShiftTimeConfig(
    val morningStartHour: Int = 7,
    val morningStartMinute: Int = 0,
    val afternoonStartHour: Int = 15,
    val afternoonStartMinute: Int = 0,
    val nightStartHour: Int = 23,
    val nightStartMinute: Int = 0
) {
    fun startHourMinute(type: ShiftType): Pair<Int, Int> = when (type) {
        ShiftType.MORNING -> morningStartHour to morningStartMinute
        ShiftType.AFTERNOON -> afternoonStartHour to afternoonStartMinute
        ShiftType.NIGHT -> nightStartHour to nightStartMinute
    }

    fun endHourMinute(type: ShiftType): Pair<Int, Int> = when (type) {
        ShiftType.MORNING -> afternoonStartHour to afternoonStartMinute
        ShiftType.AFTERNOON -> nightStartHour to nightStartMinute
        ShiftType.NIGHT -> morningStartHour to morningStartMinute
    }

    fun formattedRange(type: ShiftType): String {
        val (sh, sm) = startHourMinute(type)
        val (eh, em) = endHourMinute(type)
        return "%02d:%02d – %02d:%02d".format(sh, sm, eh, em)
    }
}

data class AppSettings(
    val selectedKip: String = "A",
    val monthlyKipMap: Map<String, String> = emptyMap(),
    val monthlyKipMembers: Map<String, Map<String, String>> = emptyMap(),
    val monthlyOtherRolesByKip: Map<String, Map<String, List<RolePersonnelEntry>>> = emptyMap(),
    val themeId: String = GlassThemeId.OCEAN.name,
    val autoRandomThemeEnabled: Boolean = false,
    val alarmEnabled: Boolean = true,
    val morningAlarmBeforeMin: Int = 60,
    val afternoonAlarmBeforeMin: Int = 60,
    val nightAlarmBeforeMin: Int = 60,
    val napCountdownMinutes: Int = 15,
    val napCountdownEndEpochMs: Long = 0L,
    val customAlarms: List<CustomAlarmItem> = emptyList(),
    val watchSyncEnabled: Boolean = true,
    val watchAutoCallEnabled: Boolean = true,
    val watchCallNumber: String = "0974844351",
    val watchRepeatCount: Int = 6,
    val shiftTimeConfig: ShiftTimeConfig = ShiftTimeConfig(),
    val kipMembers: Map<String, String> = mapOf(
        "A" to "Nguyễn Anh Quân, Trần Xuân An, Nguyễn Văn Tuấn",
        "B" to "Phạm Đình Tuấn, Trần Xuân Lộc, Hoàng Đức Kỳ",
        "C" to "Chu Tiến Đạt, Trần Đình Hợi, Nguyễn Văn Dũng(DP)",
        "D" to "Đặng Đình Dương, Trần Quốc An, Hoàng Minh Dương",
        "E" to "Hoàng Thanh Hòa, Phạm Thành Vinh, Phạm Thị Thủy"
    )
) {
    fun monthKey(ym: YearMonth): String = "%04d-%02d".format(ym.year, ym.monthValue)

    fun effectiveKipForMonth(ym: YearMonth): String {
        val configured = monthlyKipMap[monthKey(ym)]?.trim()?.uppercase()
        return if (!configured.isNullOrBlank()) configured else selectedKip
    }

    fun effectiveKipMembersForMonth(ym: YearMonth): Map<String, String> {
        val monthOverride = monthlyKipMembers[monthKey(ym)].orEmpty()
        if (monthOverride.isEmpty()) return kipMembers
        val merged = kipMembers.toMutableMap()
        monthOverride.forEach { (kip, members) ->
            if (members.isNotBlank()) merged[kip.uppercase()] = members
        }
        return merged
    }

    fun effectiveOtherRolesForMonthAndKip(ym: YearMonth, kip: String): List<RolePersonnelEntry> {
        val normalizedKip = kip.trim().uppercase()
        return monthlyOtherRolesByKip[monthKey(ym)]?.get(normalizedKip).orEmpty()
    }

    fun withKipForMonth(ym: YearMonth, kip: String): AppSettings {
        val normalizedKip = kip.trim().uppercase()
        val updatedMap = monthlyKipMap.toMutableMap().apply {
            put(monthKey(ym), normalizedKip)
        }
        val isCurrentMonth = ym == YearMonth.now()
        return copy(
            selectedKip = if (isCurrentMonth) normalizedKip else selectedKip,
            monthlyKipMap = updatedMap
        )
    }

    fun alarmLeadMinutes(type: ShiftType): Int = when (type) {
        ShiftType.MORNING -> morningAlarmBeforeMin
        ShiftType.AFTERNOON -> afternoonAlarmBeforeMin
        ShiftType.NIGHT -> nightAlarmBeforeMin
    }

    fun resolvedTheme(): GlassThemeId {
        return GlassThemeId.entries.firstOrNull { it.name == themeId } ?: GlassThemeId.OCEAN
    }
}

data class ActiveShiftInfo(
    val shiftDate: LocalDate,
    val shiftType: ShiftType,
    val kip: String,
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val remainingSeconds: Long,
    val totalSeconds: Long,
    val membersText: String
)

data class UpcomingShiftInfo(
    val shiftDate: LocalDate,
    val shiftType: ShiftType,
    val kip: String,
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val secondsUntilStart: Long,
    val alarmDateTime: LocalDateTime
)

object DefaultScheduleData {
    val ALL_KIPS = listOf("A", "B", "C", "D", "E")

    fun initialSchedules(): List<DaySchedule> = emptyList()
}
