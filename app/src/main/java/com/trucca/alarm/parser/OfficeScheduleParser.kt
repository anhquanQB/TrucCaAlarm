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

    private const val TABLE_BREAK_TOKEN = "__TABLE_BREAK__"

    private val VI_UPPER_CHARS = setOf(
        'A', 'Ă', 'Â', 'B', 'C', 'D', 'Đ', 'E', 'Ê', 'G', 'H', 'I', 'K', 'L', 'M', 'N', 'O', 'Ô', 'Ơ', 'P', 'Q', 'R', 'S', 'T', 'U', 'Ư', 'V', 'X', 'Y',
        'Á', 'À', 'Ả', 'Ã', 'Ạ', 'Ắ', 'Ằ', 'Ẳ', 'Ẵ', 'Ặ', 'Ấ', 'Ầ', 'Ẩ', 'Ẫ', 'Ậ',
        'É', 'È', 'Ẻ', 'Ẽ', 'Ẹ', 'Ế', 'Ề', 'Ể', 'Ễ', 'Ệ',
        'Í', 'Ì', 'Ỉ', 'Ĩ', 'Ị',
        'Ó', 'Ò', 'Ỏ', 'Õ', 'Ọ', 'Ố', 'Ồ', 'Ổ', 'Ỗ', 'Ộ', 'Ớ', 'Ờ', 'Ở', 'Ỡ', 'Ợ',
        'Ú', 'Ù', 'Ủ', 'Ũ', 'Ụ', 'Ứ', 'Ừ', 'Ử', 'Ữ', 'Ự',
        'Ý', 'Ỳ', 'Ỷ', 'Ỹ', 'Ỵ'
    )

    private val INVALID_ROLE_PREFIXES = listOf(
        "phụ lục", "phu luc", "ngày", "ngay", "thứ", "thu",
        "sáng", "sang", "chiều", "chieu", "đêm", "dem", "khuya",
        "ghi chú", "ghi chu", "lưu ý", "luu y", "các ký hiệu", "cac ky hieu",
        "stt", "chức danh", "chuc danh", "họ và tên", "ho va ten",
        "mã hiệu", "ma hieu", "người lập", "nguoi lap", "giờ làm thêm", "gio lam them"
    )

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
                        if (xlsxTry.schedules.isNotEmpty() || xlsxTry.kipMembers.isNotEmpty() || xlsxTry.otherRolesByKip.isNotEmpty()) xlsxTry
                        else parseDocx(ByteArrayInputStream(bytes), targetYear, targetMonth)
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

        val extractedMembers = extractKipMembersFromRows(rows)
        val extractedOtherRoles = extractOtherRolesFromRows(rows)

        // 1. Thử định dạng Bảng chấm công theo hàng Kíp A..E (ký hiệu N / CH / K) trước nếu có
        val timesheetResult = tryParseKipTimesheetMatrix(rows, targetYear, targetMonth, extractedMembers, extractedOtherRoles)
        if (timesheetResult != null && timesheetResult.schedules.isNotEmpty()) {
            return timesheetResult
        }

        // 2. Tách theo từng bảng (bỏ qua bảng lịch 4 kíp phụ lục 3 để giữ lịch chính 5 kíp phụ lục 2)
        val tableSegments = splitRowsByTable(rows)
        val selectedScheduleRows = selectFiveKipScheduleSegment(tableSegments) ?: rows

        var dayRow: List<String>? = null
        var morningRow: List<String>? = null
        var afternoonRow: List<String>? = null
        var nightRow: List<String>? = null

        for (row in selectedScheduleRows) {
            if (isTableBreak(row)) continue
            val cleaned = row.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) continue
            val first = cleaned.firstOrNull { it.isNotEmpty() }?.lowercase().orEmpty()

            when {
                first.startsWith("ngày") || first.startsWith("ngay") -> dayRow = cleaned
                first.startsWith("sáng") || first.startsWith("sang") -> morningRow = cleaned
                first.startsWith("chiều") || first.startsWith("chieu") -> afternoonRow = cleaned
                first.startsWith("đêm") || first.startsWith("dem") || first.startsWith("khuya") -> nightRow = cleaned
            }
        }

        val availableShiftRows = listOfNotNull(morningRow, afternoonRow, nightRow)
        if (availableShiftRows.isEmpty()) {
            val msg = if (extractedMembers.isNotEmpty() || extractedOtherRoles.isNotEmpty()) {
                "Đã đọc được nhân sự ${extractedMembers.size} kíp nhưng chưa tìm thấy hàng 'Sáng', 'Chiều', 'Đêm'."
            } else {
                "Chưa tìm thấy hàng 'Sáng', 'Chiều', 'Đêm' hoặc bảng Kíp A–E trong tệp."
            }
            return ParseResult(emptyList(), msg, extractedMembers, extractedOtherRoles)
        }

        val ym = YearMonth.of(targetYear, targetMonth)
        val maxDay = ym.lengthOfMonth()

        val morningTokens = expandShiftRowTokens(morningRow)
        val afternoonTokens = expandShiftRowTokens(afternoonRow)
        val nightTokens = expandShiftRowTokens(nightRow)
        val dayNumbers = expandDayRowNumbers(dayRow, maxDay)

        val totalSlots = maxOf(morningTokens.size, afternoonTokens.size, nightTokens.size)
        val result = mutableListOf<DaySchedule>()

        for (idx in 0 until totalSlots) {
            val dayNum = dayNumbers.getOrNull(idx) ?: (idx + 1)
            if (dayNum !in 1..maxDay) continue

            val mKip = morningTokens.getOrNull(idx).orEmpty()
            val aKip = afternoonTokens.getOrNull(idx).orEmpty()
            val nKip = nightTokens.getOrNull(idx).orEmpty()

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

    private fun isTableBreak(row: List<String>): Boolean =
        row.size == 1 && row.firstOrNull()?.trim() == TABLE_BREAK_TOKEN

    private fun splitRowsByTable(rows: List<List<String>>): List<List<List<String>>> {
        val segments = mutableListOf<MutableList<List<String>>>()
        var current = mutableListOf<List<String>>()
        for (row in rows) {
            if (isTableBreak(row)) {
                if (current.isNotEmpty()) {
                    segments.add(current)
                    current = mutableListOf()
                }
            } else {
                current.add(row)
            }
        }
        if (current.isNotEmpty()) segments.add(current)
        return segments
    }

    private fun selectFiveKipScheduleSegment(segments: List<List<List<String>>>): List<List<String>>? {
        if (segments.size <= 1) return null
        val candidates = segments.filter { seg ->
            val shiftRows = seg.filter { r ->
                val first = r.map { it.trim() }.firstOrNull { it.isNotEmpty() }?.lowercase().orEmpty()
                first.startsWith("sáng") || first.startsWith("sang") ||
                    first.startsWith("chiều") || first.startsWith("chieu") ||
                    first.startsWith("đêm") || first.startsWith("dem") || first.startsWith("khuya")
            }
            if (shiftRows.isEmpty()) return@filter false
            val kipsPresent = shiftRows.flatMap { expandShiftRowTokens(it) }.toSet()
            "E" in kipsPresent && kipsPresent.size >= 4
        }
        return candidates.maxByOrNull { seg ->
            seg.sumOf { expandShiftRowTokens(it).size }
        }
    }

    private fun expandShiftRowTokens(row: List<String>?): List<String> {
        if (row == null || row.size <= 1) return emptyList()
        val tokens = mutableListOf<String>()
        for (col in 1 until row.size) {
            val cell = row[col].trim()
            if (cell.isEmpty()) continue
            val normalized = cell.uppercase().replace("KÍP", "").replace("KIP", "").trim()
            if (normalized in DefaultScheduleData.ALL_KIPS) {
                tokens.add(normalized)
                continue
            }
            val letterMatches = Regex("[A-E]").findAll(normalized).map { it.value }.toList()
            if (letterMatches.isNotEmpty() && normalized.all { it in 'A'..'E' || it.isWhitespace() || it == ',' || it == '-' || it == '/' }) {
                tokens.addAll(letterMatches)
            }
        }
        return tokens
    }

    private fun expandDayRowNumbers(row: List<String>?, maxDay: Int): List<Int> {
        if (row == null || row.size <= 1) return emptyList()
        val days = mutableListOf<Int>()
        for (col in 1 until row.size) {
            val cell = row[col].trim()
            if (cell.isEmpty()) continue
            Regex("\\b([1-9]|[12][0-9]|3[01])\\b").findAll(cell).forEach { m ->
                val d = m.value.toIntOrNull()
                if (d != null && d in 1..maxDay) {
                    days.add(d)
                }
            }
        }
        return days
    }

    private fun tryParseKipTimesheetMatrix(
        rows: List<List<String>>,
        targetYear: Int,
        targetMonth: Int,
        extractedMembers: Map<String, String>,
        extractedOtherRoles: Map<String, List<RolePersonnelEntry>>
    ): ParseResult? {
        var detectedYear = targetYear
        var detectedMonth = targetMonth

        for (row in rows.take(15)) {
            if (isTableBreak(row)) continue
            for (idx in row.indices) {
                val cell = row[idx].trim()
                val lower = cell.lowercase()
                if (lower == "tháng" || lower == "thang") {
                    row.getOrNull(idx + 1)?.trim()?.toIntOrNull()?.takeIf { it in 1..12 }?.let {
                        detectedMonth = it
                    }
                } else if (lower == "năm" || lower == "nam") {
                    row.getOrNull(idx + 1)?.trim()?.toIntOrNull()?.takeIf { it in 2020..2099 }?.let {
                        detectedYear = it
                    }
                }
                val titleMatch = Regex("(?i)th[áa]ng\\s*(\\d{1,2})\\s*n[ăa]m\\s*(\\d{4})").find(cell)
                if (titleMatch != null) {
                    titleMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..12 }?.let { detectedMonth = it }
                    titleMatch.groupValues[2].toIntOrNull()?.takeIf { it in 2020..2099 }?.let { detectedYear = it }
                }
            }
        }

        val kipRows = mutableMapOf<String, List<String>>()
        for (row in rows) {
            if (isTableBreak(row)) continue
            val kipMatch = row.take(4).firstNotNullOfOrNull { cell ->
                Regex("(?i)^k[íi]p\\s*([A-E])$").find(cell.trim())?.groupValues?.get(1)?.uppercase()
            }
            if (kipMatch != null) {
                kipRows[kipMatch] = row
            }
        }

        if (kipRows.size < 2) return null

        val ym = YearMonth.of(detectedYear, detectedMonth)
        val maxDay = ym.lengthOfMonth()

        var colToDay = mapOf<Int, Int>()
        for (row in rows.take(18)) {
            if (isTableBreak(row)) continue
            val candidate = mutableMapOf<Int, Int>()
            row.forEachIndexed { colIdx, rawCell ->
                val day = parseExcelOrTextDay(rawCell, maxDay)
                if (day != null) {
                    candidate[colIdx] = day
                }
            }
            if (candidate.size >= 15) {
                colToDay = candidate
                break
            }
        }

        if (colToDay.isEmpty()) return null

        val membersByPersonShift = matchPersonsWithKipSchedules(rows, colToDay, kipRows)
        val mergedMembers = linkedMapOf<String, String>()
        DefaultScheduleData.ALL_KIPS.forEach { k ->
            val fromExplicit = extractedMembers[k].orEmpty()
            val fromPattern = membersByPersonShift[k].orEmpty()
            val chosen = fromExplicit.ifBlank { fromPattern }
            if (chosen.isNotBlank()) mergedMembers[k] = chosen
        }

        val result = mutableListOf<DaySchedule>()
        val sortedCols = colToDay.entries.sortedBy { it.value }

        for ((colIdx, dayNum) in sortedCols) {
            if (dayNum !in 1..maxDay) continue
            var mKip = "-"
            var aKip = "-"
            var nKip = "-"

            kipRows.forEach { (kip, row) ->
                val code = row.getOrNull(colIdx)?.trim()?.uppercase().orEmpty()
                when (code) {
                    "N", "S", "SÁNG" -> mKip = kip
                    "CH", "C", "CHIỀU" -> aKip = kip
                    "K", "Đ", "ĐÊM" -> nKip = kip
                }
            }

            if (mKip != "-" || aKip != "-" || nKip != "-") {
                result.add(
                    DaySchedule(
                        date = LocalDate.of(detectedYear, detectedMonth, dayNum).toString(),
                        morningKip = mKip,
                        afternoonKip = aKip,
                        nightKip = nKip,
                        morningMembers = mergedMembers[mKip].orEmpty(),
                        afternoonMembers = mergedMembers[aKip].orEmpty(),
                        nightMembers = mergedMembers[nKip].orEmpty()
                    )
                )
            }
        }

        val crewSuffix = if (mergedMembers.isNotEmpty()) {
            " Kèm nhân sự ${mergedMembers.keys.sorted().joinToString(", ") { "Kíp $it" }}."
        } else {
            ""
        }

        return ParseResult(
            schedules = result,
            summary = "Đã đọc được ${result.size} ngày trực (Bảng chấm công PXVH tháng %02d/%04d).$crewSuffix".format(detectedMonth, detectedYear),
            kipMembers = mergedMembers,
            otherRolesByKip = extractedOtherRoles
        )
    }

    private fun parseExcelOrTextDay(rawCell: String, maxDay: Int): Int? {
        val cell = rawCell.trim()
        if (cell.isEmpty()) return null

        Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(cell)?.let { m ->
            val d = m.groupValues[3].toIntOrNull()
            if (d != null && d in 1..maxDay) return d
        }

        Regex("^(\\d{1,2})[/\\-](\\d{1,2})(?:[/\\-]\\d{2,4})?$").find(cell)?.let { m ->
            val d = m.groupValues[1].toIntOrNull()
            if (d != null && d in 1..maxDay) return d
        }

        val numeric = cell.toDoubleOrNull()
        if (numeric != null) {
            val asInt = numeric.toInt()
            if (asInt in 1..maxDay) return asInt
            if (asInt in 40000..65000) {
                return try {
                    LocalDate.of(1899, 12, 30).plusDays(asInt.toLong()).dayOfMonth
                } catch (_: Exception) {
                    null
                }
            }
        }
        return null
    }

    private fun matchPersonsWithKipSchedules(
        rows: List<List<String>>,
        colToDay: Map<Int, Int>,
        kipRows: Map<String, List<String>>
    ): Map<String, String> {
        val matched = linkedMapOf<String, MutableList<String>>()
        for (row in rows) {
            if (isTableBreak(row)) continue
            val stt = row.getOrNull(0)?.trim()?.toIntOrNull() ?: continue
            if (stt <= 0) continue
            val rawName = row.getOrNull(1)?.trim().orEmpty()
            if (rawName.isBlank() || rawName.lowercase().startsWith("kíp ") || rawName.lowercase().startsWith("kip ")) continue
            val cleanPerson = rawName.replace(Regex("\\s+"), " ").trim()

            var bestKip: String? = null
            var bestMatches = 0
            var totalShiftCells = 0

            colToDay.keys.forEach { colIdx ->
                val code = row.getOrNull(colIdx)?.trim()?.uppercase().orEmpty()
                if (code in setOf("N", "CH", "K")) {
                    totalShiftCells++
                }
            }
            if (totalShiftCells < 6) continue

            kipRows.forEach { (kip, kRow) ->
                var hits = 0
                colToDay.keys.forEach { colIdx ->
                    val pCode = row.getOrNull(colIdx)?.trim()?.uppercase().orEmpty()
                    val kCode = kRow.getOrNull(colIdx)?.trim()?.uppercase().orEmpty()
                    if (pCode in setOf("N", "CH", "K") && pCode == kCode) {
                        hits++
                    }
                }
                if (hits > bestMatches) {
                    bestMatches = hits
                    bestKip = kip
                }
            }

            if (bestKip != null && bestMatches >= (totalShiftCells * 0.65).toInt().coerceAtLeast(5)) {
                val list = matched.getOrPut(bestKip!!) { mutableListOf() }
                if (cleanPerson !in list) list.add(cleanPerson)
            }
        }
        return matched.mapValues { (_, list) -> list.joinToString(", ") }
    }

    fun parseOcrText(rawText: String, targetYear: Int, targetMonth: Int): ParseResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val rows = mutableListOf<List<String>>()
        val kipLineCandidates = mutableListOf<List<String>>()
        val ocrMembers = extractKipMembersFromLines(lines)
        val ocrOtherRoles = extractOtherRolesFromLines(lines)

        var detectedDayHeader: List<String>? = null
        for (line in lines) {
            val lower = line.lowercase()
            val cleanedTokens = Regex("[A-Ea-e]")
                .findAll(line.replace(Regex("(?i)\\b(ngày|ngay|thứ|thu|sáng|sang|chiều|chieu|đêm|dem|khuya|kíp|kip)\\b"), " "))
                .map { it.value.uppercase() }
                .toList()
            val dayNums = Regex("\\b([1-9]|[12][0-9]|3[01])\\b").findAll(line).map { it.value }.toList()

            if ((lower.startsWith("ngày") || lower.startsWith("ngay")) && dayNums.size >= 2) {
                detectedDayHeader = listOf("Ngày") + dayNums
                continue
            }

            val label = when {
                lower.startsWith("sáng") || lower.startsWith("sang") -> "Sáng"
                lower.startsWith("chiều") || lower.startsWith("chieu") -> "Chiều"
                lower.startsWith("đêm") || lower.startsWith("dem") || lower.startsWith("khuya") -> "Đêm"
                else -> null
            }
            if (label != null && cleanedTokens.isNotEmpty()) {
                rows.add(listOf(label) + cleanedTokens)
            } else if (cleanedTokens.size >= 3 && !lower.startsWith("thứ") && !lower.startsWith("thu")) {
                kipLineCandidates.add(cleanedTokens)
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
        val mergedOtherRoles = if (ocrOtherRoles.isNotEmpty()) ocrOtherRoles else baseResult.otherRolesByKip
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
            kipMembers = mergedMembers,
            otherRolesByKip = mergedOtherRoles
        )
    }

    private fun isMainCiRole(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("tc tđđk") ||
            lower.contains("trực chính tự động điều khiển") ||
            lower.contains("trực chính tự động điền khiển") ||
            lower.contains("trực chính tự động điền khiến") ||
            Regex("\\btđđk\\b").containsMatchIn(lower)
    }

    private fun isScheduleBoundaryOrNoiseRow(row: List<String>): Boolean {
        val nonEmpty = row.map { it.trim() }.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return true
        val first = nonEmpty.first().lowercase()
        val joined = nonEmpty.joinToString(" ").lowercase()

        if (INVALID_ROLE_PREFIXES.any { first.startsWith(it) }) return true
        if (joined.contains("phụ lục 2") || joined.contains("phu luc 2")) return true
        if (joined.contains("lịch học tập") || joined.contains("lịch trực ca")) return true

        val dayOrWeekdayCount = nonEmpty.count { cell ->
            val up = cell.uppercase()
            up in setOf("T2", "T3", "T4", "T5", "T6", "T7", "CN") ||
                cell.toIntOrNull()?.let { it in 1..31 } == true
        }
        return dayOrWeekdayCount >= 3
    }

    private fun extractKipMembersFromRows(rows: List<List<String>>): Map<String, String> {
        var kipColMap: Map<Int, String> = emptyMap()
        val priorityCrew = linkedMapOf<String, MutableList<String>>()
        val fallbackCrew = linkedMapOf<String, MutableList<String>>()

        for (row in rows) {
            if (isTableBreak(row)) {
                kipColMap = emptyMap()
                continue
            }
            val cleaned = row.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) continue

            val detectedCols = detectKipHeaderCols(cleaned)
            if (detectedCols.size >= 2) {
                kipColMap = detectedCols
                continue
            }

            if (kipColMap.isEmpty()) continue
            if (isScheduleBoundaryOrNoiseRow(cleaned)) {
                kipColMap = emptyMap()
                continue
            }

            val rowText = cleaned.joinToString(" ")
            val isPriorityRole = isMainCiRole(rowText)

            kipColMap.forEach { (colIdx, kip) ->
                val splitNames = splitPersonNames(cleaned.getOrNull(colIdx).orEmpty())
                if (splitNames.isNotEmpty()) {
                    val targetBucket = if (isPriorityRole) priorityCrew else fallbackCrew
                    val list = targetBucket.getOrPut(kip) { mutableListOf() }
                    splitNames.forEach { name ->
                        if (name !in list) list.add(name)
                    }
                }
            }
        }

        val result = linkedMapOf<String, String>()
        DefaultScheduleData.ALL_KIPS.forEach { kip ->
            val chosen = priorityCrew[kip]?.takeIf { it.isNotEmpty() }
                ?: fallbackCrew[kip]?.takeIf { it.isNotEmpty() }
            if (chosen != null) {
                result[kip] = chosen.joinToString(", ")
            }
        }
        return result
    }

    private fun extractOtherRolesFromRows(rows: List<List<String>>): Map<String, List<RolePersonnelEntry>> {
        var kipColMap: Map<Int, String> = emptyMap()
        val collectedByKip = linkedMapOf<String, MutableList<RolePersonnelEntry>>()

        for (row in rows) {
            if (isTableBreak(row)) {
                kipColMap = emptyMap()
                continue
            }
            val cleaned = row.map { it.trim() }
            if (cleaned.all { it.isEmpty() }) continue

            val detectedCols = detectKipHeaderCols(cleaned)
            if (detectedCols.size >= 2) {
                kipColMap = detectedCols
                continue
            }

            if (kipColMap.isEmpty()) continue
            if (isScheduleBoundaryOrNoiseRow(cleaned)) {
                kipColMap = emptyMap()
                continue
            }

            val rowText = cleaned.joinToString(" ")
            if (isMainCiRole(rowText)) continue

            val firstKipCol = kipColMap.keys.minOrNull() ?: 1
            val roleCandidate = cleaned.take(firstKipCol)
                .map { it.replace(Regex("\\s+"), " ").trim() }
                .filter { cell ->
                    cell.isNotBlank() &&
                        cell != "-" &&
                        !cell.matches(Regex("^\\d{1,3}$")) &&
                        !INVALID_ROLE_PREFIXES.any { cell.lowercase().startsWith(it) }
                }
                .joinToString(" ")
                .trim()

            if (roleCandidate.isBlank() || INVALID_ROLE_PREFIXES.any { roleCandidate.lowercase().startsWith(it) }) {
                continue
            }

            kipColMap.forEach { (colIdx, kip) ->
                val names = splitPersonNames(cleaned.getOrNull(colIdx).orEmpty())
                if (names.isNotEmpty()) {
                    val list = collectedByKip.getOrPut(kip) { mutableListOf() }
                    val existingIdx = list.indexOfFirst { it.roleTitle.equals(roleCandidate, ignoreCase = true) }
                    val formattedNames = names.joinToString(", ")
                    if (existingIdx >= 0) {
                        val prev = list[existingIdx]
                        val merged = (splitPersonNames(prev.membersText) + names).distinct().joinToString(", ")
                        list[existingIdx] = prev.copy(membersText = merged)
                    } else {
                        list.add(RolePersonnelEntry(roleTitle = roleCandidate, membersText = formattedNames))
                    }
                }
            }
        }

        return collectedByKip.mapValues { (_, list) -> list.toList() }
    }

    private fun extractKipMembersFromLines(lines: List<String>): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var currentRoleIsPriority = false
        for (line in lines) {
            val lower = line.lowercase()
            if (isMainCiRole(line)) {
                currentRoleIsPriority = true
            } else if (INVALID_ROLE_PREFIXES.any { lower.startsWith(it) }) {
                currentRoleIsPriority = false
            }

            val match = Regex("(?i)^k[íi]p\\s*([A-E])\\s*[:\\-–]\\s*(.+)$").find(line)
            if (match != null) {
                val kip = match.groupValues[1].uppercase()
                val names = splitPersonNames(match.groupValues[2]).joinToString(", ")
                if (names.isNotBlank() && (currentRoleIsPriority || kip !in result)) {
                    result[kip] = names
                }
            }
        }
        return result
    }

    private fun extractOtherRolesFromLines(lines: List<String>): Map<String, List<RolePersonnelEntry>> {
        val result = linkedMapOf<String, MutableList<RolePersonnelEntry>>()
        var activeRoleTitle = ""
        for (line in lines) {
            val lower = line.lowercase()
            if (INVALID_ROLE_PREFIXES.any { lower.startsWith(it) }) {
                activeRoleTitle = ""
                continue
            }
            val match = Regex("(?i)^k[íi]p\\s*([A-E])\\s*[:\\-–]\\s*(.+)$").find(line)
            if (match != null) {
                val kip = match.groupValues[1].uppercase()
                val names = splitPersonNames(match.groupValues[2])
                if (names.isNotEmpty() && activeRoleTitle.isNotBlank() && !isMainCiRole(activeRoleTitle)) {
                    val list = result.getOrPut(kip) { mutableListOf() }
                    list.add(RolePersonnelEntry(roleTitle = activeRoleTitle, membersText = names.joinToString(", ")))
                }
            } else if (!lower.startsWith("kíp ") && !lower.startsWith("kip ") && line.length in 3..80 && !isMainCiRole(line)) {
                activeRoleTitle = line.replace(Regex("\\s+"), " ").trim()
            }
        }
        return result.mapValues { (_, list) -> list.toList() }
    }

    private fun detectKipHeaderCols(row: List<String>): Map<Int, String> {
        val detectedCols = mutableMapOf<Int, String>()
        row.forEachIndexed { idx, cell ->
            val upper = cell.uppercase().replace("KÍP", "").replace("KIP", "").trim()
            if (upper in DefaultScheduleData.ALL_KIPS) {
                detectedCols[idx] = upper
            }
        }
        return detectedCols
    }

    private fun splitPersonNames(rawCell: String): List<String> {
        val trimmed = rawCell.trim()
        if (trimmed.isBlank() || trimmed == "-") return emptyList()
        val normalizedNewlines = trimmed.replace("\r\n", "\n").replace("\r", "\n").replace(";", "\n")
        val splitJoinedNames = buildString {
            for (i in normalizedNewlines.indices) {
                val ch = normalizedNewlines[i]
                if (i > 0) {
                    val prev = normalizedNewlines[i - 1]
                    val next = normalizedNewlines.getOrNull(i + 1)
                    val skipSplit = prev == '(' || ch == '(' || ch == ')' || prev == '.' || ch == '.' || next == '.'
                    if (!skipSplit && prev.isLowerCase() && ch in VI_UPPER_CHARS) {
                        append('\n')
                    }
                }
                append(ch)
            }
        }
        return splitJoinedNames.split("\n", ",")
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter {
                it.isNotBlank() &&
                    it != "-" &&
                    it.length >= 3 &&
                    it.toIntOrNull() == null &&
                    it.uppercase() !in setOf("T2", "T3", "T4", "T5", "T6", "T7", "CN", "N", "CH", "K", "HC", "NC")
            }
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
                    "w:p" -> {
                        if (inTableCell && (currentCellText?.isNotEmpty() == true)) {
                            currentCellText?.append('\n')
                        } else if (!inTableCell) {
                            currentParagraphText = StringBuilder()
                        }
                    }
                    "w:t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) {
                    currentCellText?.append(parser.text)
                    if (!inTableCell) currentParagraphText?.append(parser.text)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "w:t" -> inText = false
                    "w:tc" -> {
                        currentRow?.add(currentCellText?.toString()?.trim().orEmpty())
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
                    "w:tbl" -> {
                        if (rows.isNotEmpty() && !isTableBreak(rows.last())) {
                            rows.add(listOf(TABLE_BREAK_TOKEN))
                        }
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
            if (allRows.isNotEmpty() && !isTableBreak(allRows.last())) {
                allRows.add(listOf(TABLE_BREAK_TOKEN))
            }
        }

        val combinedResult = parseRowsMatrix(allRows, targetYear, targetMonth)
        if (combinedResult.schedules.isNotEmpty() || combinedResult.kipMembers.isNotEmpty() || combinedResult.otherRolesByKip.isNotEmpty()) {
            return combinedResult
        }
        return ParseResult(emptyList(), "Không tìm thấy bảng phân ca hợp lệ trong file Excel.")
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
