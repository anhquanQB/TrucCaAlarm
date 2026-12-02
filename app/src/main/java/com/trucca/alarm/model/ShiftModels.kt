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
    val targetDate: String? = null, // YYYY-MM-DD; null = ap dung linh hoat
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
```[cite: 14]

---

### [FILE CŨ - DÁN ĐÈ] `app/src/main/java/com/trucca/alarm/parser/OfficeScheduleParser.kt`

```kotlin
package com.trucca.alarm.parser

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.trucca.alarm.model.DaySchedule
import com.trucca.alarm.model.DefaultScheduleData
import com.trucca.alarm.model.RolePersonnelEntry
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.time.LocalDate
import java.time.YearMonth
import java.util.zip.ZipInputStream

data class ParseResult(
    val schedules: List<DaySchedule>,
    val summary: String,
    val kipMembers: Map<String, String> = emptyMap(),
    val otherRolesByKip: Map<String, List<RolePersonnelEntry>> = emptyMap()
)

object OfficeScheduleParser {

    private val UPPER_VI = setOf(
        'A','Ă','Â','B','C','D','Đ','E','Ê','G','H','I','K','L','M','N','O','Ô','Ơ','P','Q','R','S','T','U','Ư','V','X','Y',
        'Á','À','Ả','Ã','Ạ','Ắ','Ằ','Ẳ','Ẵ','Ặ','Ấ','Ầ','Ẩ','Ẫ','Ậ',
        'É','È','Ẻ','Ẽ','Ẹ','Ế','Ề','Ể','Ễ','Ệ',
        'Í','Ì','Ỉ','Ĩ','Ị',
        'Ó','Ò','Ỏ','Õ','Ọ','Ố','Ồ','Ổ','Ỗ','Ộ','Ớ','Ờ','Ở','Ỡ','Ợ',
        'Ú','Ù','Ủ','Ũ','Ụ','Ứ','Ừ','Ử','Ữ','Ự',
        'Ý','Ỳ','Ỷ','Ỹ','Ị'
    )

    fun normalizeMemberNamesString(raw: String): String {
        if (raw.isBlank()) return ""
        val withNewlines = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(";", "\n")

        // Tach truong hop ten viet lien hoac dinh chu cai viet hoa tiep theo (vi du: Tran Xuan AnNguyen Van Tuan)
        val separated = buildString {
            for (i in withNewlines.indices) {
                val ch = withNewlines[i]
                if (i > 0) {
                    val prev = withNewlines[i - 1]
                    val next = withNewlines.getOrNull(i + 1)
                    // Tranh tach o giua chu viet tat nhu (DP) hoac C.I
                    val inParens = prev == '(' || ch == '(' || ch == ')'
                    val dotAbbrev = prev == '.' || ch == '.' || next == '.'
                    if (!inParens && !dotAbbrev && prev.isLowerCase() && ch in UPPER_VI) {
                        append('\n')
                    }
                }
                append(ch)
            }
        }

        val items = separated.split("\n", ",")
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() && it != "-" }

        val unique = mutableListOf<String>()
        for (item in items) {
            if (item !in unique) unique.add(item)
        }
        return unique.joinToString(", ")
    }

    private fun isPrimaryCiRole(roleLabel: String): Boolean {
        val lower = roleLabel.lowercase()
        return lower.contains("tc tđđk") ||
            lower.contains("trực chính tự động điền khiển") ||
            lower.contains("trực chính tự động điều khiển") ||
            lower.contains("tđđk") ||
            Regex("\\bc\\.?i\\b").containsMatchIn(lower)
    }

    fun parseDocumentUri(
        context: Context,
        uri: Uri,
        fileName: String,
        targetYear: Int,
        targetMonth: Int
    ): ParseResult {
        val lower = fileName.lowercase()
        val input = context.contentResolver.openInputStream(uri)
            ?: return ParseResult(emptyList(), "Không đọc được nội dung tệp.")

        return input.use { stream ->
            when {
                lower.endsWith(".xlsx") -> parseXlsx(stream, targetYear, targetMonth)
                lower.endsWith(".docx") -> parseDocx(stream, targetYear, targetMonth)
                lower.endsWith(".csv") || lower.endsWith(".txt") -> parseCsv(stream, targetYear, targetMonth)
                else -> {
                    val bytes = stream.readBytes()
                    if (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                        val xlsxTry = parseXlsx(ByteArrayInputStream(bytes), targetYear, targetMonth)
                        if (xlsxTry.schedules.isNotEmpty() || xlsxTry.kipMembers.isNotEmpty() || xlsxTry.otherRolesByKip.isNotEmpty()) {
                            xlsxTry
                        } else {
                            parseDocx(ByteArrayInputStream(bytes), targetYear, targetMonth)
                        }
                    } else {
                        parseCsv(ByteArrayInputStream(bytes), targetYear, targetMonth)
                    }
                }
            }
        }
    }

    fun parseRowsMatrix(
        rows: List<List<String>>,
        targetYear: Int,
        targetMonth: Int
    ): ParseResult {
        if (rows.isEmpty()) return ParseResult(emptyList(), "Không tìm thấy bảng dữ liệu.")

        val extractedBundle = extractPersonnelFromRows(rows)
        val extractedMembers = extractedBundle.primaryMembers
        val extractedOtherRoles = extractedBundle.otherRolesByKip

        var dayRow: List<String>? = null
        var morningRow: List<String>? = null
        var afternoonRow: List<String>? = null
        var nightRow: List<String>? = null

        for (row in rows) {
            val cleaned = row.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) continue
            val first = cleaned.firstOrNull()?.lowercase().orEmpty()

            when {
                first.contains("ngày") || first.contains("ngay") -> dayRow = cleaned
                first.contains("sáng") || first.contains("sang") -> morningRow = cleaned
                first.contains("chiều") || first.contains("chieu") -> afternoonRow = cleaned
                first.contains("đêm") || first.contains("dem") || first.contains("khuya") -> nightRow = cleaned
            }
        }

        val availableShiftRows = listOfNotNull(morningRow, afternoonRow, nightRow)
        if (availableShiftRows.isEmpty()) {
            val msg = if (extractedMembers.isNotEmpty() || extractedOtherRoles.isNotEmpty()) {
                "Đã đọc được danh sách nhân sự nhưng chưa tìm thấy hàng 'Sáng', 'Chiều', 'Đêm'."
            } else {
                "Chưa tìm thấy hàng 'Sáng', 'Chiều', 'Đêm' trong tệp."
            }
            return ParseResult(emptyList(), msg, extractedMembers, extractedOtherRoles)
        }

        val ym = YearMonth.of(targetYear, targetMonth)
        val maxDay = ym.lengthOfMonth()
        val result = mutableListOf<DaySchedule>()

        val colCount = maxOf(
            dayRow?.size ?: 0,
            morningRow?.size ?: 0,
            afternoonRow?.size ?: 0,
            nightRow?.size ?: 0
        )

        var sequentialDay = 1
        for (col in 1 until colCount) {
            val rawDayNum = dayRow?.getOrNull(col)?.filter { it.isDigit() }?.toIntOrNull()
            val dayNum = rawDayNum ?: sequentialDay
            if (dayNum in 1..maxDay) {
                val mKip = normalizeKip(morningRow?.getOrNull(col))
                val aKip = normalizeKip(afternoonRow?.getOrNull(col))
                val nKip = normalizeKip(nightRow?.getOrNull(col))
                if (mKip.isNotEmpty() || aKip.isNotEmpty() || nKip.isNotEmpty()) {
                    val mClean = mKip.ifEmpty { "-" }
                    val aClean = aKip.ifEmpty { "-" }
                    val nClean = nKip.ifEmpty { "-" }
                    result.add(
                        DaySchedule(
                            date = LocalDate.of(targetYear, targetMonth, dayNum).toString(),
                            morningKip = mClean,
                            afternoonKip = aClean,
                            nightKip = nClean,
                            morningMembers = extractedMembers[mClean].orEmpty(),
                            afternoonMembers = extractedMembers[aClean].orEmpty(),
                            nightMembers = extractedMembers[nClean].orEmpty()
                        )
                    )
                }
            }
            if (rawDayNum != null && rawDayNum in 1..maxDay) {
                sequentialDay = rawDayNum + 1
            } else {
                sequentialDay++
            }
        }

        val crewSuffix = if (extractedMembers.isNotEmpty()) {
            " Kèm nhân sự ${extractedMembers.keys.sorted().joinToString(", ") { "Kíp $it" }}."
        } else {
            ""
        }

        return ParseResult(
            schedules = result,
            summary = "Đã đọc được ${result.size} ngày trực cho tháng %02d/%04d.$crewSuffix".format(targetMonth, targetYear),
            kipMembers = extractedMembers,
            otherRolesByKip = extractedOtherRoles
        )
    }

    fun parseOcrText(rawText: String, targetYear: Int, targetMonth: Int): ParseResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val rows = mutableListOf<List<String>>()
        val kipLineCandidates = mutableListOf<List<String>>()
        val ocrMembers = extractKipMembersFromLines(lines)

        var detectedDayHeader: List<String>? = null
        for (line in lines) {
            val lower = line.lowercase()
            val tokens = Regex("\\b[A-Ea-e]\\b").findAll(line).map { it.value.uppercase() }.toList()
            val dayNums = Regex("\\b([1-9]|[12][0-9]|3[01])\\b").findAll(line).map { it.value }.toList()

            if ((lower.startsWith("ngày") || lower.startsWith("ngay")) && dayNums.size >= 2) {
                detectedDayHeader = listOf("Ngày") + dayNums
                continue
            }

            val label = when {
                lower.contains("sáng") || lower.contains("sang") -> "Sáng"
                lower.contains("chiều") || lower.contains("chieu") -> "Chiều"
                lower.contains("đêm") || lower.contains("dem") || lower.contains("khuya") -> "Đêm"
                else -> null
            }
            if (label != null && tokens.isNotEmpty()) {
                rows.add(listOf(label) + tokens)
            } else if (tokens.size >= 3) {
                kipLineCandidates.add(tokens)
            }
        }

        val finalRows = mutableListOf<List<String>>()
        detectedDayHeader?.let { finalRows.add(it) }
        if (rows.isNotEmpty()) {
            finalRows.addAll(rows)
        } else if (kipLineCandidates.isNotEmpty()) {
            val labels = listOf("Sáng", "Chiều", "Đêm")
            kipLineCandidates.take(3).forEachIndexed { i, tok ->
                finalRows.add(listOf(labels.getOrElse(i) { "Sáng" }) + tok)
            }
        }

        val baseResult = parseRowsMatrix(finalRows, targetYear, targetMonth)
        val mergedMembers = if (ocrMembers.isNotEmpty()) ocrMembers else baseResult.kipMembers
        val enrichedSchedules = if (mergedMembers.isNotEmpty()) {
            baseResult.schedules.map { s ->
                s.copy(
                    morningMembers = s.morningMembers.ifBlank { mergedMembers[s.morningKip].orEmpty() },
                    afternoonMembers = s.afternoonMembers.ifBlank { mergedMembers[s.afternoonKip].orEmpty() },
                    nightMembers = s.nightMembers.ifBlank { mergedMembers[s.nightKip].orEmpty() }
                )
            }
        } else {
            baseResult.schedules
        }

        val suffix = if (mergedMembers.isNotEmpty() && !baseResult.summary.contains("Kèm nhân sự")) {
            " Kèm nhân sự ${mergedMembers.keys.sorted().joinToString(", ") { "Kíp $it" }}."
        } else {
            ""
        }

        return baseResult.copy(
            schedules = enrichedSchedules,
            summary = baseResult.summary + suffix,
            kipMembers = mergedMembers
        )
    }

    private data class PersonnelBundle(
        val primaryMembers: Map<String, String>,
        val otherRolesByKip: Map<String, List<RolePersonnelEntry>>
    )

    private fun extractPersonnelFromRows(rows: List<List<String>>): PersonnelBundle {
        var kipColMap: Map<Int, String> = emptyMap()
        val priorityCrew = linkedMapOf<String, MutableList<String>>()
        val fallbackCrew = linkedMapOf<String, MutableList<String>>()
        val otherRolesMap = linkedMapOf<String, MutableList<RolePersonnelEntry>>()

        for (row in rows) {
            val cleaned = row.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) continue

            val detectedCols = mutableMapOf<Int, String>()
            cleaned.forEachIndexed { idx, cell ->
                val upper = cell.uppercase().replace("KÍP", "").replace("KIP", "").trim()
                if (upper in DefaultScheduleData.ALL_KIPS) {
                    detectedCols[idx] = upper
                }
            }
            if (detectedCols.size >= 2) {
                kipColMap = detectedCols
                continue
            }

            if (kipColMap.isEmpty()) continue
            val minKipCol = kipColMap.keys.minOrNull() ?: 0
            val roleLabel = cleaned.take(minKipCol)
                .filter { it.isNotBlank() && !it.matches(Regex("^\\d+$")) }
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifEmpty { "Chức danh khác" }

            val isPriorityRole = isPrimaryCiRole(roleLabel)

            kipColMap.forEach { (colIdx, kip) ->
                val rawCell = cleaned.getOrNull(colIdx)?.trim().orEmpty()
                val normalized = normalizeMemberNamesString(rawCell)
                if (normalized.isNotBlank()) {
                    val splitNames = normalized.split(", ")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }

                    if (isPriorityRole) {
                        val list = priorityCrew.getOrPut(kip) { mutableListOf() }
                        splitNames.forEach { name -> if (name !in list) list.add(name) }
                    } else {
                        val fallbackList = fallbackCrew.getOrPut(kip) { mutableListOf() }
                        splitNames.forEach { name -> if (name !in fallbackList) fallbackList.add(name) }

                        val roleEntries = otherRolesMap.getOrPut(kip) { mutableListOf() }
                        val existingIdx = roleEntries.indexOfFirst { it.roleTitle.equals(roleLabel, ignoreCase = true) }
                        if (existingIdx >= 0) {
                            val combined = normalizeMemberNamesString(
                                roleEntries[existingIdx].membersText + ", " + normalized
                            )
                            roleEntries[existingIdx] = roleEntries[existingIdx].copy(membersText = combined)
                        } else {
                            roleEntries.add(RolePersonnelEntry(roleTitle = roleLabel, membersText = normalized))
                        }
                    }
                }
            }
        }

        val primaryResult = linkedMapOf<String, String>()
        DefaultScheduleData.ALL_KIPS.forEach { kip ->
            val chosen = priorityCrew[kip]?.takeIf { it.isNotEmpty() }
                ?: fallbackCrew[kip]?.takeIf { it.isNotEmpty() }
            if (chosen != null) {
                primaryResult[kip] = chosen.joinToString(", ")
            }
        }
        return PersonnelBundle(
            primaryMembers = primaryResult,
            otherRolesByKip = otherRolesMap.mapValues { it.value.toList() }
        )
    }

    private fun extractKipMembersFromLines(lines: List<String>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var currentRoleIsPriority = false
        for (line in lines) {
            val lower = line.lowercase()
            if (isPrimaryCiRole(lower)) {
                currentRoleIsPriority = true
            } else if (lower.startsWith("phụ lục 2") || lower.startsWith("ngày") || lower.startsWith("sáng")) {
                currentRoleIsPriority = false
            }

            val match = Regex("(?i)^k[íi]p\\s*([A-E])\\s*[:\\-–]\\s*(.+)$").find(line)
            if (match != null) {
                val kip = match.groupValues[1].uppercase()
                val names = normalizeMemberNamesString(match.groupValues[2].trim())
                if (names.isNotBlank() && (currentRoleIsPriority || kip !in result)) {
                    result[kip] = names
                }
            }
        }
        return result
    }

    private fun normalizeKip(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().uppercase().replace("KÍP", "").replace("KIP", "").trim()
    }

    private fun parseCsv(input: InputStream, targetYear: Int, targetMonth: Int): ParseResult {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            reader.lineSequence().forEach { line ->
                val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
                rows.add(line.split(delimiter).map { it.trim().trim('"') })
            }
        }
        return parseRowsMatrix(rows, targetYear, targetMonth)
    }

    private fun parseDocx(input: InputStream, targetYear: Int, targetMonth: Int): ParseResult {
        var docXmlBytes: ByteArray? = null
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    docXmlBytes = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        val xmlBytes = docXmlBytes ?: return ParseResult(emptyList(), "Không tìm thấy nội dung bảng trong file Word (.docx).")

        val rows = mutableListOf<List<String>>()
        val paragraphLines = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var currentCellText: StringBuilder? = null
        var currentParagraphText: StringBuilder? = null
        var inTableCell = false
        var inText = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "w:tr" -> currentRow = mutableListOf()
                    "w:tc" -> {
                        inTableCell = true
                        currentCellText = StringBuilder()
                    }
                    "w:p" -> if (!inTableCell) currentParagraphText = StringBuilder()
                    "w:t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) {
                    currentCellText?.append(parser.text)
                    if (!inTableCell) currentParagraphText?.append(parser.text)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "w:t" -> inText = false
                    "w:tc" -> {
                        val rawCell = currentCellText?.toString()?.trim().orEmpty()
                        currentRow?.add(normalizeMemberNamesString(rawCell))
                        currentCellText = null
                        inTableCell = false
                    }
                    "w:p" -> {
                        if (!inTableCell) {
                            val pLine = currentParagraphText?.toString()?.trim().orEmpty()
                            if (pLine.isNotEmpty()) paragraphLines.add(pLine)
                            currentParagraphText = null
                        }
                    }
                    "w:tr" -> {
                        currentRow?.let { rows.add(it) }
                        currentRow = null
                    }
                }
            }
            event = parser.next()
        }

        val matrixResult = parseRowsMatrix(rows, targetYear, targetMonth)
        if (matrixResult.schedules.isNotEmpty() || matrixResult.kipMembers.isNotEmpty() || matrixResult.otherRolesByKip.isNotEmpty()) {
            return matrixResult
        }
        return parseOcrText(paragraphLines.joinToString("\n"), targetYear, targetMonth)
    }

    private fun parseXlsx(input: InputStream, targetYear: Int, targetMonth: Int): ParseResult {
        var sharedStringsBytes: ByteArray? = null
        val sheetEntries = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/sharedStrings.xml" -> sharedStringsBytes = zis.readBytes()
                    entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml") -> {
                        sheetEntries.add(entry.name to zis.readBytes())
                    }
                }
                entry = zis.nextEntry
            }
        }

        if (sheetEntries.isEmpty()) {
            return ParseResult(emptyList(), "Không tìm thấy sheet dữ liệu trong file Excel (.xlsx).")
        }

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()

        val allRows = mutableListOf<List<String>>()
        for ((_, sheetBytes) in sheetEntries.sortedBy { it.first }) {
            allRows.addAll(parseSheetXml(sheetBytes, sharedStrings))
        }

        val combinedResult = parseRowsMatrix(allRows, targetYear, targetMonth)
        if (combinedResult.schedules.isNotEmpty() || combinedResult.kipMembers.isNotEmpty() || combinedResult.otherRolesByKip.isNotEmpty()) {
            return combinedResult
        }
        return ParseResult(emptyList(), "Không tìm thấy bảng có hàng Sáng/Chiều/Đêm trong file Excel.")
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var current = StringBuilder()
        var inSi = false
        var inT = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> { inSi = true; current = StringBuilder() }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inT) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> { inSi = false; list.add(current.toString()) }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRowMap = mutableMapOf<Int, String>()
        var currentColIndex = 0
        var cellType: String? = null
        var valueBuilder = StringBuilder()
        var inValue = false
        var inInlineText = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRowMap = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        currentColIndex = columnRefToIndex(ref)
                        cellType = parser.getAttributeValue(null, "t")
                        valueBuilder = StringBuilder()
                    }
                    "v" -> inValue = true
                    "t" -> inInlineText = true
                }
                XmlPullParser.TEXT -> if (inValue || inInlineText) valueBuilder.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        val rawVal = valueBuilder.toString().trim()
                        val resolved = when (cellType) {
                            "s" -> rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            else -> rawVal
                        }
                        if (currentColIndex >= 0) currentRowMap[currentColIndex] = resolved
                    }
                    "row" -> if (currentRowMap.isNotEmpty()) {
                        val maxCol = currentRowMap.keys.maxOrNull() ?: 0
                        rows.add(MutableList(maxCol + 1) { idx -> currentRowMap[idx].orEmpty() })
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnRefToIndex(cellRef: String): Int {
        val letters = cellRef.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var index = 0
        for (ch in letters) index = index * 26 + (ch - 'A' + 1)
        return index - 1
    }
}
```[cite: 15]

---

### Các tệp còn lại cần gửi để xuất hoàn chỉnh 100% không thiếu code cũ
Để mình xuất **toàn bộ nội dung từng tệp hoàn chỉnh từ đầu đến cuối** (không bị mất hàm/code cũ nào trên GitHub), bạn vui lòng dán giúp nội dung hiện tại của các tệp còn liên quan:
1. **`app/src/main/java/com/trucca/alarm/data/ScheduleRepository.kt`**
2. **`app/src/main/java/com/trucca/alarm/alarm/AlarmService.kt`**
3. **`app/src/main/java/com/trucca/alarm/alarm/ShiftAlarmScheduler.kt`**
4. **`app/src/main/java/com/trucca/alarm/MainActivity.kt`**
5. **`app/src/main/java/com/trucca/alarm/ui/MainScreen.kt`**

Bạn có thể gửi từng tệp hoặc gộp vài tệp một lượt — ngay khi có đủ, mình sẽ xuất trọn bộ tệp hoàn chỉnh để bạn dán đè một lần trên GitHub.
