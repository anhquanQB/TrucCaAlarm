package com.trucca.alarm

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.trucca.alarm.alarm.ShiftAlarmScheduler
import com.trucca.alarm.alarm.WatchNotifier
import com.trucca.alarm.data.ScheduleRepository
import com.trucca.alarm.model.AppSettings
import com.trucca.alarm.model.DaySchedule
import com.trucca.alarm.model.GlassThemeId
import com.trucca.alarm.model.RolePersonnelEntry
import com.trucca.alarm.parser.OfficeScheduleParser
import com.trucca.alarm.ui.ImportConfirmDialog
import com.trucca.alarm.ui.MainScreen
import com.trucca.alarm.ui.PendingImportDraft
import com.trucca.alarm.ui.theme.TrucCaTheme
import com.trucca.alarm.widget.ShiftWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

class MainActivity : ComponentActivity() {

    private lateinit var repo: ScheduleRepository
    private var appSettings by mutableStateOf(AppSettings())
    private var statusMessage by mutableStateOf<String?>(null)
    private var pendingImportDraft by mutableStateOf<PendingImportDraft?>(null)
    private var pendingYear = 2026
    private var pendingMonth = 12

    private val multiplePermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private val documentPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) handleDocumentImport(uri)
        }

    private val imagePickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) handleImageOcrImport(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = ScheduleRepository(this)
        appSettings = repo.getSettings()

        requestNeededPermissions()
        WatchNotifier.ensureChannel(this)
        ShiftAlarmScheduler.rescheduleAll(this)
        ShiftWidgetProvider.updateAllWidgets(this)

        setContent {
            var activeTheme by remember(appSettings.themeId, appSettings.autoRandomThemeEnabled) {
                mutableStateOf(appSettings.resolvedTheme())
            }

            LaunchedEffect(appSettings.autoRandomThemeEnabled) {
                if (appSettings.autoRandomThemeEnabled) {
                    val bag = mutableListOf<GlassThemeId>()
                    var lastTheme = activeTheme
                    while (true) {
                        delay(60_000L)
                        if (bag.isEmpty()) {
                            bag.addAll(GlassThemeId.entries.shuffled())
                            if (bag.size > 1 && bag.first() == lastTheme) {
                                val first = bag.removeAt(0)
                                bag.add(first)
                            }
                        }
                        val nextTheme = bag.removeAt(0)
                        lastTheme = nextTheme
                        activeTheme = nextTheme
                    }
                } else {
                    activeTheme = appSettings.resolvedTheme()
                }
            }

            TrucCaTheme(themeId = activeTheme) {
                MainScreen(
                    repo = repo,
                    settings = appSettings,
                    statusMessage = statusMessage,
                    onClearStatus = { statusMessage = null },
                    onSettingsChanged = { updated ->
                        val onlyThemeChanged = updated.copy(
                            themeId = appSettings.themeId,
                            autoRandomThemeEnabled = appSettings.autoRandomThemeEnabled
                        ) == appSettings
                        repo.saveSettings(updated)
                        val persisted = repo.getSettings()
                        appSettings = persisted
                        if (!onlyThemeChanged) {
                            val count = ShiftAlarmScheduler.rescheduleAll(this)
                            ShiftWidgetProvider.updateAllWidgets(this)
                            val activeKipNow = persisted.effectiveKipForMonth(YearMonth.now())
                            statusMessage = "Đã lưu cài đặt Kíp $activeKipNow và lên lịch $count báo thức sắp tới."
                        }
                    },
                    onSchedulesUpdated = {
                        appSettings = repo.getSettings()
                        val count = ShiftAlarmScheduler.rescheduleAll(this)
                        ShiftWidgetProvider.updateAllWidgets(this)
                        statusMessage = "Đã cập nhật lịch trực và đồng bộ $count báo thức."
                    },
                    onPickExcelOrWord = { year, month ->
                        pendingYear = year
                        pendingMonth = month
                        documentPickerLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/csv",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    onPickImageOcr = { year, month ->
                        pendingYear = year
                        pendingMonth = month
                        imagePickerLauncher.launch("image/*")
                    },
                    onTestAlarm = {
                        ShiftAlarmScheduler.scheduleTestAlarm(this, 5)
                        statusMessage = "Thử chuông sẽ kêu sau 5 giây và đồng bộ sang đồng hồ."
                    },
                    onTestWatchNotification = {
                        val kip = appSettings.effectiveKipForMonth(YearMonth.now())
                        val members = appSettings.effectiveKipMembersForMonth(YearMonth.now())[kip].orEmpty()
                        WatchNotifier.sendTestWatchNotification(this, kip, members)
                        statusMessage = "Đã gửi thông báo Thử chuông sang đồng hồ."
                    },
                    onStartNapCountdown = { totalSeconds, durationLabel ->
                        val safeSeconds = totalSeconds.coerceIn(1L, 24L * 3600L)
                        ShiftAlarmScheduler.startNapCountdownSeconds(this, safeSeconds, durationLabel)
                        appSettings = repo.getSettings()
                        statusMessage = "Đã bật đếm ngược $durationLabel."
                    },
                    onCancelNapCountdown = {
                        ShiftAlarmScheduler.cancelNapCountdown(this)
                        appSettings = repo.getSettings()
                        statusMessage = "Đã hủy đếm ngược."
                    },
                    onOpenDevicePermissionGuide = {
                        openManufacturerPermissionPage()
                    }
                )

                val draft = pendingImportDraft
                if (draft != null) {
                    ImportConfirmDialog(
                        draft = draft,
                        onConfirm = {
                            pendingImportDraft = null
                            applyParsedImportResult(
                                year = draft.year,
                                month = draft.month,
                                schedules = draft.schedules,
                                kipMembers = draft.kipMembers,
                                otherRolesByKip = draft.otherRolesByKip,
                                summaryText = draft.summaryText
                            )
                        },
                        onDismiss = {
                            pendingImportDraft = null
                            statusMessage = "Đã hủy nhập lịch tháng %02d/%04d, giữ nguyên dữ liệu cũ.".format(draft.month, draft.year)
                        },
                        onRestoreBackup = if (draft.hasBackupForMonth) {
                            {
                                pendingImportDraft = null
                                val restored = repo.restoreMonthBackup(YearMonth.of(draft.year, draft.month))
                                if (restored) {
                                    appSettings = repo.getSettings()
                                    val count = ShiftAlarmScheduler.rescheduleAll(this)
                                    ShiftWidgetProvider.updateAllWidgets(this)
                                    statusMessage = "Đã khôi phục bản sao lưu tháng %02d/%04d và đồng bộ $count báo thức.".format(draft.month, draft.year)
                                } else {
                                    statusMessage = "Chưa có bản sao lưu cho tháng %02d/%04d.".format(draft.month, draft.year)
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }

    private fun openManufacturerPermissionPage() {
        val brand = Build.MANUFACTURER.orEmpty().lowercase()
        val intents = buildList {
            if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) {
                add(Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", packageName)
                })
            }
            if (brand.contains("huawei") || brand.contains("honor")) {
                add(Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                })
            }
            if (brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus")) {
                add(Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity"
                    )
                })
            }
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            })
        }

        for (candidate in intents) {
            try {
                startActivity(candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) {
            multiplePermissionsLauncher.launch(needed.toTypedArray())
        }
    }

    private fun handleDocumentImport(uri: Uri) {
        val fileName = queryFileName(uri)
        val mimeType = contentResolver.getType(uri).orEmpty().lowercase()
        if (fileName.lowercase().endsWith(".pdf") || mimeType == "application/pdf") {
            handlePdfImport(uri, fileName)
            return
        }
        val result = OfficeScheduleParser.parseDocumentUri(
            context = this,
            uri = uri,
            fileName = fileName,
            targetYear = pendingYear,
            targetMonth = pendingMonth
        )
        requestConfirmImport(
            sourceLabel = fileName,
            schedules = result.schedules,
            kipMembers = result.kipMembers,
            otherRolesByKip = result.otherRolesByKip,
            summaryText = result.summary
        )
    }

    private fun handlePdfImport(uri: Uri, fileName: String) {
        statusMessage = "Đang đọc lịch trực từ file PDF..."
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val pfd = contentResolver.openFileDescriptor(uri, "r")
                if (pfd == null) {
                    withContext(Dispatchers.Main) { statusMessage = "Không mở được file PDF đã chọn." }
                    return@launch
                }
                val recognizer = try {
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        statusMessage = "Thiết bị chưa hỗ trợ bộ nhận diện chữ OCR (${e.localizedMessage ?: "thiếu dịch vụ"}). Bạn có thể nhập file Excel (.xlsx), Word (.docx) hoặc CSV."
                    }
                    return@launch
                }

                var bestSchedules = emptyList<DaySchedule>()
                var bestMembers = emptyMap<String, String>()
                var bestOtherRoles = emptyMap<String, List<RolePersonnelEntry>>()
                var matchedPage = -1

                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        for (pageIndex in (renderer.pageCount - 1) downTo 0) {
                            val bitmap = renderer.openPage(pageIndex).use { page ->
                                val scale = 2
                                val w = (page.width * scale).coerceAtMost(2400)
                                val h = (page.height * scale).coerceAtMost(2400)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                            try {
                                val visionText = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
                                val parsed = OfficeScheduleParser.parseOcrText(
                                    rawText = visionText.text,
                                    targetYear = pendingYear,
                                    targetMonth = pendingMonth
                                )
                                if (parsed.kipMembers.size > bestMembers.size) {
                                    bestMembers = parsed.kipMembers
                                }
                                if (parsed.otherRolesByKip.size > bestOtherRoles.size) {
                                    bestOtherRoles = parsed.otherRolesByKip
                                }
                                if (parsed.schedules.size > bestSchedules.size) {
                                    bestSchedules = parsed.schedules
                                    matchedPage = pageIndex + 1
                                }
                                if (bestSchedules.size >= 25 && bestMembers.size >= 3) break
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    if (bestSchedules.isNotEmpty() || bestMembers.isNotEmpty() || bestOtherRoles.isNotEmpty()) {
                        val crewNote = if (bestMembers.isNotEmpty()) " (kèm nhân sự ${bestMembers.size} kíp)" else ""
                        requestConfirmImport(
                            sourceLabel = "$fileName (trang $matchedPage)",
                            schedules = bestSchedules,
                            kipMembers = bestMembers,
                            otherRolesByKip = bestOtherRoles,
                            summaryText = "Đã đọc được ${bestSchedules.size} ngày trực từ trang $matchedPage file PDF cho tháng %02d/%04d$crewNote.".format(pendingMonth, pendingYear)
                        )
                    } else {
                        statusMessage = "Không tách được bảng phân ca trong file PDF này. Bạn có thể thử ảnh chụp màn hình rõ nét, file Excel (.xlsx) hoặc Word (.docx)."
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    statusMessage = "Không thể chạy OCR PDF trên thiết bị này (${e.localizedMessage ?: "lỗi dịch vụ"}). Hãy dùng file Excel/Word/CSV."
                }
            }
        }
    }

    private fun handleImageOcrImport(uri: Uri) {
        val fileName = queryFileName(uri)
        try {
            val image = InputImage.fromFilePath(this, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val result = OfficeScheduleParser.parseOcrText(
                        rawText = visionText.text,
                        targetYear = pendingYear,
                        targetMonth = pendingMonth
                    )
                    if (result.schedules.isNotEmpty() || result.kipMembers.isNotEmpty() || result.otherRolesByKip.isNotEmpty()) {
                        requestConfirmImport(
                            sourceLabel = fileName,
                            schedules = result.schedules,
                            kipMembers = result.kipMembers,
                            otherRolesByKip = result.otherRolesByKip,
                            summaryText = "${result.summary} Hãy mở tab Lịch tháng để rà soát lại."
                        )
                    } else {
                        statusMessage = "Ảnh chưa đủ rõ để tách nội dung phân ca. Bạn có thể chụp rõ hơn hoặc dùng file Excel (.xlsx), Word (.docx), CSV."
                    }
                }
                .addOnFailureListener { err ->
                    statusMessage = "Thiết bị không hỗ trợ nhận diện ảnh OCR (${err.localizedMessage ?: "lỗi dịch vụ"}). Bạn có thể nhập bằng file Excel/Word/CSV."
                }
        } catch (e: Exception) {
            statusMessage = "Không thể mở ảnh OCR trên thiết bị này (${e.localizedMessage ?: "lỗi dịch vụ"})."
        }
    }

    private fun requestConfirmImport(
        sourceLabel: String,
        schedules: List<DaySchedule>,
        kipMembers: Map<String, String>,
        otherRolesByKip: Map<String, List<RolePersonnelEntry>>,
        summaryText: String
    ) {
        if (schedules.isEmpty() && kipMembers.isEmpty() && otherRolesByKip.isEmpty()) {
            statusMessage = summaryText
            return
        }
        val ym = YearMonth.of(pendingYear, pendingMonth)
        pendingImportDraft = PendingImportDraft(
            sourceLabel = sourceLabel,
            year = pendingYear,
            month = pendingMonth,
            schedules = schedules,
            kipMembers = kipMembers,
            otherRolesByKip = otherRolesByKip,
            summaryText = summaryText,
            hasBackupForMonth = repo.hasMonthBackup(ym)
        )
    }

    private fun applyParsedImportResult(
        year: Int,
        month: Int,
        schedules: List<DaySchedule>,
        kipMembers: Map<String, String>,
        otherRolesByKip: Map<String, List<RolePersonnelEntry>>,
        summaryText: String
    ) {
        if (schedules.isNotEmpty() || kipMembers.isNotEmpty() || otherRolesByKip.isNotEmpty()) {
            val ym = YearMonth.of(year, month)
            repo.backupMonthBeforeImport(ym)
            if (kipMembers.isNotEmpty()) {
                repo.upsertMonthlyKipMembers(ym, kipMembers)
            }
            if (otherRolesByKip.isNotEmpty()) {
                repo.upsertMonthlyOtherRoles(ym, otherRolesByKip)
            }
            if (kipMembers.isNotEmpty() || otherRolesByKip.isNotEmpty()) {
                appSettings = repo.getSettings()
            }
            if (schedules.isNotEmpty()) {
                repo.upsertSchedules(schedules)
            }
            val count = ShiftAlarmScheduler.rescheduleAll(this)
            ShiftWidgetProvider.updateAllWidgets(this)
            statusMessage = "$summaryText Đã đồng bộ $count báo thức."
        } else {
            statusMessage = summaryText
        }
    }

    private fun queryFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "schedule.xlsx"
            }
        }
        return uri.lastPathSegment ?: "schedule.xlsx"
    }
}
