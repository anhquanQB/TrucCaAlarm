package com.trucca.alarm.ui

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.trucca.alarm.alarm.UnifiedAlarmCoordinator
import com.trucca.alarm.data.ScheduleRepository
import com.trucca.alarm.model.ActiveShiftInfo
import com.trucca.alarm.model.AppSettings
import com.trucca.alarm.model.CustomAlarmItem
import com.trucca.alarm.model.DaySchedule
import com.trucca.alarm.model.DefaultScheduleData
import com.trucca.alarm.model.GlassThemeId
import com.trucca.alarm.model.LunarCalendarUtil
import com.trucca.alarm.model.RolePersonnelEntry
import com.trucca.alarm.model.ShiftSwapEngine
import com.trucca.alarm.model.ShiftType
import com.trucca.alarm.model.SwapStep
import com.trucca.alarm.model.UpcomingShiftInfo
import com.trucca.alarm.ui.theme.GlassPanel
import com.trucca.alarm.ui.theme.LiquidGlassBackdrop
import com.trucca.alarm.ui.theme.LocalGlassPalette
import com.trucca.alarm.ui.theme.paletteFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.UUID

private val UNIFORM_EDGE_FADE = 16.dp
private const val LIVE_GLOW_DURATION_MS = 1650

private val VI_UPPER_CHARS = setOf(
    'A', 'Ă', 'Â', 'B', 'C', 'D', 'Đ', 'E', 'Ê', 'G', 'H', 'I', 'K', 'L', 'M', 'N', 'O', 'Ô', 'Ơ', 'P', 'Q', 'R', 'S', 'T', 'U', 'Ư', 'V', 'X', 'Y',
    'Á', 'À', 'Ả', 'Ã', 'Ạ', 'Ắ', 'Ằ', 'Ẳ', 'Ẵ', 'Ặ', 'Ấ', 'Ầ', 'Ẩ', 'Ẫ', 'Ậ',
    'É', 'È', 'Ẻ', 'Ẽ', 'Ẹ', 'Ế', 'Ề', 'Ể', 'Ễ', 'Ệ',
    'Í', 'Ì', 'Ỉ', 'Ĩ', 'Ị',
    'Ó', 'Ò', 'Ỏ', 'Õ', 'Ọ', 'Ố', 'Ồ', 'Ổ', 'Ỗ', 'Ộ', 'Ớ', 'Ờ', 'Ở', 'Ỡ', 'Ợ',
    'Ú', 'Ù', 'Ủ', 'Ũ', 'Ụ', 'Ứ', 'Ừ', 'Ử', 'Ữ', 'Ự',
    'Ý', 'Ỳ', 'Ỷ', 'Ỹ', 'Ỵ'
)

@Composable
private fun rememberLiveShiftGlowAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "live_shift_glow")
    val pulse by transition.animateFloat(
        initialValue = 0.00f,
        targetValue = 1.00f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LIVE_GLOW_DURATION_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_shift_glow_alpha"
    )
    return pulse
}

private fun resolveLiveGlowColor(isMyKip: Boolean, accent: Color, highlightYellow: Color): Color {
    return if (isMyKip) highlightYellow else accent
}

private fun Modifier.softAuraGlow(
    enabled: Boolean,
    glowColor: Color,
    pulseAlpha: Float,
    cornerRadius: Dp
): Modifier {
    if (!enabled) return this
    return this.drawBehind {
        val safePulse = pulseAlpha.coerceIn(0f, 1f)
        if (safePulse <= 0.001f) return@drawBehind
        val rPx = cornerRadius.toPx()
        drawRoundRect(
            color = glowColor.copy(alpha = (safePulse * 0.28f).coerceIn(0f, 1f)),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(rPx, rPx)
        )
    }
}

private fun parsePersonEntries(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val step1 = raw.replace("\r\n", "\n").replace("\r", "\n").replace(";", "\n")
    val step2 = buildString {
        for (i in step1.indices) {
            val ch = step1[i]
            if (i > 0) {
                val prev = step1[i - 1]
                val next = step1.getOrNull(i + 1)
                val skipSplit = prev == '(' || ch == '(' || ch == ')' || prev == '.' || ch == '.' || next == '.'
                if (!skipSplit && prev.isLowerCase() && ch in VI_UPPER_CHARS) {
                    append('\n')
                }
            }
            append(ch)
        }
    }
    val items = step2.split("\n", ",")
        .map { it.trim().replace(Regex("\\s+"), " ") }
        .filter { it.isNotBlank() && it != "-" }
    val unique = mutableListOf<String>()
    for (item in items) {
        if (item !in unique) unique.add(item)
    }
    return unique
}

private fun cleanNames(raw: String): String = parsePersonEntries(raw).joinToString(", ")

private fun formatNamesNewlineAfterComma(raw: String): String {
    val entries = parsePersonEntries(raw)
    if (entries.isEmpty()) return ""
    return entries.mapIndexed { index, name ->
        if (index < entries.lastIndex) "$name," else name
    }.joinToString("\n")
}

private fun sortCustomAlarmsChronologically(items: List<CustomAlarmItem>): List<CustomAlarmItem> {
    return items.sortedWith { a, b ->
        val dateA = a.targetDate?.let {
            try { LocalDate.parse(it) } catch (_: Exception) { null }
        } ?: LocalDate.MAX
        val dateB = b.targetDate?.let {
            try { LocalDate.parse(it) } catch (_: Exception) { null }
        } ?: LocalDate.MAX
        val cmpDate = dateA.compareTo(dateB)
        if (cmpDate != 0) return@sortedWith cmpDate
        val cmpHour = a.hour.compareTo(b.hour)
        if (cmpHour != 0) return@sortedWith cmpHour
        val cmpMin = a.minute.compareTo(b.minute)
        if (cmpMin != 0) return@sortedWith cmpMin
        a.label.compareTo(b.label)
    }
}

private data class AlarmNotificationPayload(
    val title: String,
    val message: String
)

private fun formatCountdownDurationLabel(totalSeconds: Long): String {
    val safeSec = totalSeconds.coerceAtLeast(1L)
    val h = safeSec / 3600L
    val m = (safeSec % 3600L) / 60L
    val s = safeSec % 60L
    return buildString {
        if (h > 0L) append("$h giờ ")
        if (m > 0L) append("$m phút ")
        if (s > 0L || length == 0) append("$s giây")
    }.trim()
}

private fun formatCountdownClockHms(totalSeconds: Long): String {
    val safeSec = totalSeconds.coerceAtLeast(0L)
    val h = safeSec / 3600L
    val m = (safeSec % 3600L) / 60L
    val s = safeSec % 60L
    return "%02d:%02d:%02d".format(h, m, s)
}

private object AlarmDispatchCoordinator {
    fun buildCountdownFinishedPayload(totalSeconds: Long): AlarmNotificationPayload {
        val durationLabel = formatCountdownDurationLabel(totalSeconds)
        val clockLabel = formatCountdownClockHms(totalSeconds)
        return AlarmNotificationPayload(
            title = "Đếm ngược",
            message = "HẾT GIỜ RỒI !!! ($durationLabel • $clockLabel)"
        )
    }

    fun triggerCountdownFinished(context: Context, totalSeconds: Long): AlarmNotificationPayload {
        val payload = buildCountdownFinishedPayload(totalSeconds)
        UnifiedAlarmCoordinator.triggerNow(context, payload.title, payload.message)
        return payload
    }

    fun triggerTestUnified(onTestWatchNotification: () -> Unit, onTestAlarm: () -> Unit) {
        onTestWatchNotification()
        onTestAlarm()
    }
}

private enum class CountdownControlAction {
    PLAY,
    PAUSE,
    STOP,
    RESET
}

@Composable
private fun TranslucentThemeClockIcon(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val p = LocalGlassPalette.current
    val shape = CircleShape
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            p.reflectionPrimary.copy(alpha = 0.28f),
            p.reflectionSecondary.copy(alpha = 0.14f)
        )
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, p.accent.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.64f)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = (minOf(this.size.width, this.size.height) / 2f) - 1.5f
            val strokeW = 1.8.dp.toPx()
            drawCircle(
                color = p.accent.copy(alpha = 0.90f),
                radius = r,
                center = c,
                style = Stroke(width = strokeW)
            )
            drawLine(
                color = p.softWhite.copy(alpha = 0.95f),
                start = c,
                end = Offset(c.x, c.y - r * 0.56f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = p.highlightYellow.copy(alpha = 0.95f),
                start = c,
                end = Offset(c.x + r * 0.42f, c.y + r * 0.14f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun LiquidGlassCountdownActionIcon(
    action: CountdownControlAction,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(12.dp)
    val tint = when (action) {
        CountdownControlAction.STOP -> p.highlightYellow
        CountdownControlAction.RESET -> p.accent
        else -> if (active) p.highlightYellow else p.softWhite
    }
    val glassBg = Brush.linearGradient(
        colors = listOf(
            tint.copy(alpha = if (active) 0.28f else 0.16f),
            p.reflectionPrimary.copy(alpha = 0.10f)
        )
    )
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(glassBg)
            .border(
                width = if (active) 1.4.dp else 1.dp,
                color = tint.copy(alpha = if (active) 0.85f else 0.45f),
                shape = shape
            )
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = this.size.width
            val h = this.size.height
            when (action) {
                CountdownControlAction.PLAY -> {
                    val tri = Path().apply {
                        moveTo(w * 0.24f, h * 0.16f)
                        lineTo(w * 0.84f, h * 0.50f)
                        lineTo(w * 0.24f, h * 0.84f)
                        close()
                    }
                    drawPath(path = tri, color = tint.copy(alpha = 0.92f))
                }
                CountdownControlAction.PAUSE -> {
                    val barW = w * 0.22f
                    val top = h * 0.18f
                    val barH = h * 0.64f
                    drawRoundRect(
                        color = tint.copy(alpha = 0.92f),
                        topLeft = Offset(w * 0.22f, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    drawRoundRect(
                        color = tint.copy(alpha = 0.92f),
                        topLeft = Offset(w * 0.56f, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
                CountdownControlAction.STOP -> {
                    val sq = minOf(w, h) * 0.60f
                    drawRoundRect(
                        color = tint.copy(alpha = 0.92f),
                        topLeft = Offset((w - sq) / 2f, (h - sq) / 2f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
                CountdownControlAction.RESET -> {
                    val stroke = 2.0.dp.toPx()
                    val pad = 2.5.dp.toPx()
                    val arcRect = Rect(pad, pad, w - pad, h - pad)
                    drawArc(
                        color = tint.copy(alpha = 0.92f),
                        startAngle = -55f,
                        sweepAngle = 280f,
                        useCenter = false,
                        topLeft = arcRect.topLeft,
                        size = arcRect.size,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    val tipX = w * 0.72f
                    val tipY = h * 0.18f
                    val head = Path().apply {
                        moveTo(tipX, tipY - h * 0.10f)
                        lineTo(tipX + w * 0.18f, tipY + h * 0.04f)
                        lineTo(tipX - w * 0.02f, tipY + h * 0.14f)
                        close()
                    }
                    drawPath(path = head, color = tint.copy(alpha = 0.92f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    repo: ScheduleRepository,
    settings: AppSettings,
    statusMessage: String?,
    onClearStatus: () -> Unit,
    onSettingsChanged: (AppSettings) -> Unit,
    onSchedulesUpdated: () -> Unit,
    onPickExcelOrWord: (Int, Int) -> Unit,
    onPickImageOcr: (Int, Int) -> Unit,
    onTestAlarm: () -> Unit,
    onTestWatchNotification: () -> Unit,
    onStartNapCountdown: (Long, String) -> Unit = { _, _ -> },
    onCancelNapCountdown: () -> Unit = {},
    onOpenDevicePermissionGuide: () -> Unit = {}
) {
    val hostView = LocalView.current
    SideEffect {
        val win = (hostView.context as? Activity)?.window
        if (win != null) {
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isStatusBarContrastEnforced = false
                win.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(win, hostView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val coroutineScope = rememberCoroutineScope()
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var schedulesVersion by remember { mutableIntStateOf(0) }
    var infoDialogData by remember { mutableStateOf<Pair<String, String>?>(null) }
    var weatherInfo by remember { mutableStateOf<WeatherInfo?>(null) }
    LaunchedEffect(Unit) { weatherInfo = fetchQuangTrachWeather() }
    val showInfo: (String, String) -> Unit = { t, m -> infoDialogData = t to m }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }

    val currentMonthKip = remember(now, settings) {
        settings.effectiveKipForMonth(YearMonth.from(now))
    }

    val activeShift = remember(now, settings, schedulesVersion) {
        repo.getCurrentActiveShift(now)
    }
    val upcomingMyShifts = remember(now, settings, currentMonthKip, schedulesVersion) {
        repo.getUpcomingShiftsForKip(currentMonthKip, now, 10)
    }

    val palette = LocalGlassPalette.current
    val edgeToEdgeSeamlessBrush = Brush.verticalGradient(
        0.00f to palette.reflectionPrimary.copy(alpha = 0.08f),
        0.05f to palette.reflectionPrimary.copy(alpha = 0.07f),
        0.12f to palette.reflectionSecondary.copy(alpha = 0.05f),
        0.22f to palette.heroStart.copy(alpha = 0.03f),
        0.38f to Color.Transparent,
        0.66f to Color.Transparent,
        0.82f to palette.reflectionPrimary.copy(alpha = 0.03f),
        0.92f to palette.reflectionSecondary.copy(alpha = 0.06f),
        1.00f to palette.heroEnd.copy(alpha = 0.10f)
    )

    LiquidGlassBackdrop {
        WeatherAtmosphereOverlay(weather = weatherInfo)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(edgeToEdgeSeamlessBrush)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> HomeTab(
                        now = now,
                        settings = settings,
                        effectiveKip = currentMonthKip,
                        activeShift = activeShift,
                        upcomingMyShifts = upcomingMyShifts,
                        weather = weatherInfo,
                        onRefreshWeather = {
                            coroutineScope.launch {
                                weatherInfo = fetchQuangTrachWeather()
                            }
                        },
                        onSelectKip = { kip ->
                            onSettingsChanged(settings.withKipForMonth(YearMonth.from(now), kip))
                        }
                    )
                    1 -> CalendarTab(
                        repo = repo,
                        settings = settings,
                        now = now,
                        activeShift = activeShift,
                        schedulesVersion = schedulesVersion,
                        isSelectedTab = pagerState.currentPage == 1,
                        onShowInfo = showInfo,
                        onMonthKipChanged = { ym, kip ->
                            onSettingsChanged(settings.withKipForMonth(ym, kip))
                        },
                        onDayEdited = { day ->
                            repo.saveDayExact(day)
                            schedulesVersion++
                            onSchedulesUpdated()
                        },
                        onSwapApplied = { updatedDays ->
                            repo.applySwapSchedules(updatedDays)
                            schedulesVersion++
                            onSchedulesUpdated()
                        },
                        onUndoLastSwap = {
                            if (repo.undoLastSwap()) {
                                schedulesVersion++
                                onSchedulesUpdated()
                            }
                        },
                        onRedoLastSwap = {
                            if (repo.redoLastSwap()) {
                                schedulesVersion++
                                onSchedulesUpdated()
                            }
                        },
                        onRestoreOriginal = {
                            if (repo.restoreOriginalSchedule()) {
                                schedulesVersion++
                                onSchedulesUpdated()
                            }
                        },
                        onDeleteMonth = { ym ->
                            if (repo.deleteMonthSchedule(ym)) {
                                schedulesVersion++
                                onSchedulesUpdated()
                            }
                        },
                        onKeepRecentTwoMonths = {
                            if (repo.keepRecentMonthsOnly(2) > 0) {
                                schedulesVersion++
                                onSchedulesUpdated()
                            }
                        },
                        onOtherRolesChanged = {
                            schedulesVersion++
                            onSchedulesUpdated()
                        }
                    )
                    2 -> ImportTab(
                        onShowInfo = showInfo,
                        onPickExcelOrWord = onPickExcelOrWord,
                        onPickImageOcr = onPickImageOcr
                    )
                    3 -> SettingsTab(
                        repo = repo,
                        settings = settings,
                        onShowInfo = showInfo,
                        onSave = onSettingsChanged,
                        onTestAlarm = onTestAlarm,
                        onTestWatchNotification = onTestWatchNotification,
                        onStartNapCountdown = onStartNapCountdown,
                        onCancelNapCountdown = onCancelNapCountdown,
                        onOpenDevicePermissionGuide = onOpenDevicePermissionGuide
                    )
                }
            }

            FloatingGlassBottomBar(
                selectedTab = pagerState.currentPage,
                onSelectTab = { index ->
                    coroutineScope.launch { pagerState.animateScrollToPage(index) }
                }
            )
        }

        infoDialogData?.let { (infoTitle, infoBody) ->
            BouncyGlassDialog(onDismissRequest = { infoDialogData = null }) {
                val p = LocalGlassPalette.current
                val infoScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .softVerticalFade(
                            showTopFade = infoScroll.value > 0,
                            showBottomFade = infoScroll.value < infoScroll.maxValue,
                            topFade = UNIFORM_EDGE_FADE,
                            bottomFade = UNIFORM_EDGE_FADE
                        )
                        .verticalScroll(infoScroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(infoTitle, color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(infoBody, color = p.mutedText, fontSize = 14.sp, lineHeight = 21.sp)
                    DialogActionBar(
                        primaryLabel = "Đã hiểu",
                        onPrimary = { infoDialogData = null },
                        dismissLabel = "Đóng",
                        onDismiss = { infoDialogData = null }
                    )
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            BouncyGlassDialog(onDismissRequest = onClearStatus) {
                val p = LocalGlassPalette.current
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Thông báo", color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(statusMessage, color = p.mutedText, fontSize = 14.sp, lineHeight = 20.sp)
                    DialogActionBar(
                        dismissLabel = "Đóng",
                        onDismiss = {
                            schedulesVersion++
                            onClearStatus()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogActionBar(
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    dismissLabel: String,
    onDismiss: () -> Unit
) {
    val p = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (primaryLabel != null && onPrimary != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.accent.copy(alpha = 0.34f))
                    .border(1.dp, p.accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onPrimary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = primaryLabel,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.highlightYellow.copy(alpha = 0.24f))
                    .border(1.dp, p.highlightYellow.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onSecondary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = secondaryLabel,
                    color = p.softWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dismissLabel,
                color = p.softWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FloatingGlassBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val p = LocalGlassPalette.current
    val items = listOf(
        Triple(0, "Trực ca", Icons.Default.Home),
        Triple(1, "Lịch tháng", Icons.Default.DateRange),
        Triple(2, "Nhập lịch", Icons.Default.AddCircle),
        Triple(3, "Cài đặt", Icons.Default.Settings)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            alphaBoost = 0.04f
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (index, label, icon) ->
                    val selected = selectedTab == index
                    GlassNavItem(
                        icon = icon,
                        label = label,
                        selected = selected,
                        accent = p.accent,
                        onClick = { onSelectTab(index) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.28f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color(0xFF94A3B8),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_fg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_scale"
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(pillColor)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun HomeTab(
    now: LocalDateTime,
    settings: AppSettings,
    effectiveKip: String,
    activeShift: ActiveShiftInfo?,
    upcomingMyShifts: List<UpcomingShiftInfo>,
    weather: WeatherInfo?,
    onRefreshWeather: () -> Unit,
    onSelectKip: (String) -> Unit
) {
    val p = LocalGlassPalette.current
    val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")
    var kipExpanded by remember { mutableStateOf(false) }

    val islandCorner by animateDpAsState(
        targetValue = if (kipExpanded) 24.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "island_corner"
    )

    val homeListState = rememberLazyListState()
    LazyColumn(
        state = homeListState,
        modifier = Modifier
            .fillMaxSize()
            .softVerticalFade(
                showTopFade = homeListState.canScrollBackward,
                showBottomFade = homeListState.canScrollForward,
                topFade = UNIFORM_EDGE_FADE,
                bottomFade = UNIFORM_EDGE_FADE
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lịch Trực Ca",
                            color = p.softWhite,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${vietnameseWeekday(now.dayOfWeek)}, ${now.format(dateFmt)} ${LunarCalendarUtil.fromSolar(now.toLocalDate()).fullTag()} • ${now.format(timeFmt)}",
                            color = p.mutedText,
                            fontSize = 12.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(islandCorner))
                            .background(
                                if (kipExpanded) p.highlightYellow.copy(alpha = 0.26f)
                                else p.highlightYellow.copy(alpha = 0.16f)
                            )
                            .border(
                                1.2.dp,
                                p.highlightYellow.copy(alpha = if (kipExpanded) 0.9f else 0.65f),
                                RoundedCornerShape(islandCorner)
                            )
                            .clickable { kipExpanded = !kipExpanded }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (kipExpanded) "Chọn Kíp ▴" else "Kíp tôi: $effectiveKip ▾",
                            color = p.highlightYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                if (kipExpanded) {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = islandCorner,
                        alphaBoost = 0.06f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DefaultScheduleData.ALL_KIPS.forEach { kip ->
                                val isSelected = kip == effectiveKip
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) p.highlightYellow
                                            else Color.White.copy(alpha = 0.09f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) p.highlightYellow else Color.White.copy(alpha = 0.22f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            kipExpanded = false
                                            onSelectKip(kip)
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Kíp $kip",
                                        color = if (isSelected) Color(0xFF0F172A) else p.softWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            ActiveShiftHeroCard(
                activeShift = activeShift,
                effectiveKip = effectiveKip,
                settings = settings,
                weather = weather,
                onRefreshWeather = onRefreshWeather
            )
        }

        item {
            MyShiftCountdownCard(
                settings = settings,
                effectiveKip = effectiveKip,
                activeShift = activeShift,
                nextShift = upcomingMyShifts.firstOrNull()
            )
        }

        item {
            Text(
                text = "Ca sắp tới • Kíp $effectiveKip",
                color = p.softWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (upcomingMyShifts.isEmpty()) {
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Text(
                        text = "Chưa có lịch trực sắp tới. Hãy sang mục Nhập lịch để nạp file hoặc ảnh chụp bảng lịch.",
                        color = p.mutedText,
                        modifier = Modifier.padding(16.dp),
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(upcomingMyShifts.take(6)) { shift ->
                UpcomingShiftRow(shift = shift, settings = settings)
            }
        }
    }
}

@Composable
private fun ActiveShiftHeroCard(
    activeShift: ActiveShiftInfo?,
    effectiveKip: String,
    settings: AppSettings,
    weather: WeatherInfo?,
    onRefreshWeather: () -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(28.dp)
    val glowPulse = rememberLiveShiftGlowAlpha()
    val isMyKip = activeShift?.kip.equals(effectiveKip, ignoreCase = true)
    val liveGlowColor = resolveLiveGlowColor(
        isMyKip = isMyKip,
        accent = p.accent,
        highlightYellow = p.highlightYellow
    )

    val baseGradient = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.20f),
            p.reflectionPrimary.copy(alpha = 0.10f),
            p.reflectionSecondary.copy(alpha = 0.14f)
        )
    )
    val glassSheen = Brush.linearGradient(
        colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent, p.reflectionPrimary.copy(alpha = 0.12f))
    )
    val rimBorder = Brush.linearGradient(
        colors = listOf(Color.White.copy(alpha = 0.88f), p.reflectionPrimary.copy(alpha = 0.55f), p.reflectionSecondary.copy(alpha = 0.72f))
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(baseGradient)
            .background(glassSheen)
            .softAuraGlow(
                enabled = activeShift != null,
                glowColor = liveGlowColor,
                pulseAlpha = glowPulse,
                cornerRadius = 28.dp
            )
            .border(1.2.dp, rimBorder, shape)
            .padding(20.dp)
    ) {
        if (activeShift != null) {
            val range = settings.shiftTimeConfig.formattedRange(activeShift.shiftType)
            val remainingText = ScheduleRepository.formatCountdown(activeShift.remainingSeconds)
            val progress = 1f - (activeShift.remainingSeconds.toFloat() / activeShift.totalSeconds.toFloat())

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ĐANG TRỰC",
                            color = liveGlowColor.copy(alpha = (0.72f + glowPulse * 0.28f).coerceIn(0f, 1f)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        if (isMyKip) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(p.highlightYellow)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CA CỦA TÔI",
                                    color = Color(0xFF0F172A),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        WeatherPillBadge(
                            weather = weather,
                            onClick = onRefreshWeather
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    ShiftMascotIcon(shiftType = activeShift.shiftType)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Kíp ${activeShift.kip} • ${activeShift.shiftType.displayName}",
                    color = Color.White,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "$range · còn $remainingText",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 16.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isMyKip) p.highlightYellow else Color.White.copy(alpha = 0.88f),
                    trackColor = Color.White.copy(alpha = 0.22f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = formatNamesNewlineAfterComma(activeShift.membersText)
                        .ifBlank { "Chưa cập nhật nhân sự Kíp ${activeShift.kip}" },
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        } else {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ĐANG TRỰC",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        WeatherPillBadge(
                            weather = weather,
                            onClick = onRefreshWeather
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Chưa có dữ liệu hôm nay",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Vào mục Nhập lịch để nạp file hoặc ảnh chụp bảng lịch.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun MyShiftCountdownCard(
    settings: AppSettings,
    effectiveKip: String,
    activeShift: ActiveShiftInfo?,
    nextShift: UpcomingShiftInfo?
) {
    val p = LocalGlassPalette.current
    val isCurrentlyWorking = activeShift?.kip.equals(effectiveKip, ignoreCase = true)
    val dateFmt = DateTimeFormatter.ofPattern("dd/MM")
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = p.highlightYellow,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCurrentlyWorking) {
                        "Kíp $effectiveKip đang trong ca"
                    } else {
                        "Ca kế tiếp • Kíp $effectiveKip"
                    },
                    color = p.softWhite,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (isCurrentlyWorking && activeShift != null) {
                Text(
                    text = "Còn ${ScheduleRepository.formatCountdown(activeShift.remainingSeconds)} là hết ${activeShift.shiftType.displayName}",
                    color = p.highlightYellow,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            } else if (nextShift != null) {
                Text(
                    text = "Còn ${ScheduleRepository.formatCountdown(nextShift.secondsUntilStart)}",
                    color = p.highlightYellow,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${nextShift.shiftType.displayName} • ${vietnameseWeekday(nextShift.shiftDate.dayOfWeek)} ${nextShift.shiftDate.format(dateFmt)} ${LunarCalendarUtil.fromSolar(nextShift.shiftDate).fullTag()} (${settings.shiftTimeConfig.formattedRange(nextShift.shiftType)})",
                    color = p.softWhite,
                    fontSize = 14.sp
                )
                if (settings.alarmEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Báo thức ${nextShift.alarmDateTime.format(timeFmt)} • ${nextShift.alarmDateTime.format(dateFmt)}",
                        color = p.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            } else {
                Text(
                    text = "Chưa tìm thấy ca tiếp theo trong dữ liệu.",
                    color = p.mutedText,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun UpcomingShiftRow(shift: UpcomingShiftInfo, settings: AppSettings) {
    val p = LocalGlassPalette.current
    val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${vietnameseWeekday(shift.shiftDate.dayOfWeek)}, ${shift.shiftDate.format(dateFmt)} ${LunarCalendarUtil.fromSolar(shift.shiftDate).fullTag()}",
                    color = p.softWhite,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${shift.shiftType.displayName} • ${settings.shiftTimeConfig.formattedRange(shift.shiftType)}",
                    color = p.highlightYellow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "Báo thức", color = p.mutedText, fontSize = 11.sp)
                Text(
                    text = if (settings.alarmEnabled) shift.alarmDateTime.format(timeFmt) else "Đang tắt",
                    color = if (settings.alarmEnabled) p.accent else p.mutedText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onConfirm: (YearMonth) -> Unit
) {
    val p = LocalGlassPalette.current
    var selectedMonth by remember(initialMonth) { mutableIntStateOf(initialMonth.monthValue) }
    var yearText by remember(initialMonth) { mutableStateOf(initialMonth.year.toString()) }

    BouncyGlassDialog(onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Chọn tháng / năm",
                color = p.softWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = yearText,
                onValueChange = { updated -> yearText = updated.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Năm", maxLines = 1, fontSize = 12.sp) },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..12).chunked(4).forEach { rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEach { m ->
                            val isSelected = selectedMonth == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) p.highlightYellow
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) p.highlightYellow else Color.White.copy(alpha = 0.18f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedMonth = m }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "T$m",
                                    color = if (isSelected) Color(0xFF0F172A) else p.softWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }

            DialogActionBar(
                primaryLabel = "OK",
                onPrimary = {
                    val safeYear = (yearText.toIntOrNull() ?: initialMonth.year).coerceIn(1900, 2100)
                    onConfirm(YearMonth.of(safeYear, selectedMonth.coerceIn(1, 12)))
                },
                dismissLabel = "Hủy",
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun CalendarTab(
    repo: ScheduleRepository,
    settings: AppSettings,
    now: LocalDateTime,
    activeShift: ActiveShiftInfo?,
    schedulesVersion: Int,
    isSelectedTab: Boolean,
    onShowInfo: (String, String) -> Unit,
    onMonthKipChanged: (YearMonth, String) -> Unit,
    onDayEdited: (DaySchedule) -> Unit,
    onSwapApplied: (List<DaySchedule>) -> Unit,
    onUndoLastSwap: () -> Unit,
    onRedoLastSwap: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onDeleteMonth: (YearMonth) -> Unit,
    onKeepRecentTwoMonths: () -> Unit,
    onOtherRolesChanged: () -> Unit
) {
    val p = LocalGlassPalette.current
    val today = now.toLocalDate()
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    val monthKip = remember(currentMonth, settings) {
        settings.effectiveKipForMonth(currentMonth)
    }
    val monthMembersMap = remember(currentMonth, settings) {
        settings.effectiveKipMembersForMonth(currentMonth)
    }
    val listState = rememberLazyListState()
    val allSchedules = remember(schedulesVersion) { repo.getAllSchedules() }
    val monthSchedules = remember(currentMonth, schedulesVersion) {
        repo.getSchedulesForMonth(currentMonth).associateBy { it.date }
    }
    val kipConflicts = remember(allSchedules, monthKip) {
        ShiftSwapEngine.findConflictsForKip(allSchedules, monthKip)
    }
    val conflictCells = remember(kipConflicts) {
        ShiftSwapEngine.conflictCellKeys(kipConflicts)
    }
    val glowPulse = rememberLiveShiftGlowAlpha()
    val liveGlowColor = resolveLiveGlowColor(
        isMyKip = activeShift?.kip.equals(monthKip, ignoreCase = true),
        accent = p.accent,
        highlightYellow = p.highlightYellow
    )

    var editingDay by remember { mutableStateOf<DaySchedule?>(null) }
    var swapTargetDay by remember { mutableStateOf<LocalDate?>(null) }
    var showSwapDialog by remember { mutableStateOf(false) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    LaunchedEffect(isSelectedTab) {
        if (isSelectedTab) {
            val nowDate = LocalDate.now()
            val targetMonth = YearMonth.from(nowDate)
            if (currentMonth != targetMonth) {
                currentMonth = targetMonth
            }
            val targetIndex = (nowDate.dayOfMonth - 1).coerceIn(0, targetMonth.lengthOfMonth() - 1)
            listState.scrollToItem(index = targetIndex, scrollOffset = 0)
        }
    }

    LaunchedEffect(currentMonth) {
        val targetIndex = if (currentMonth == YearMonth.from(LocalDate.now())) {
            (LocalDate.now().dayOfMonth - 1).coerceIn(0, currentMonth.lengthOfMonth() - 1)
        } else {
            0
        }
        listState.scrollToItem(index = targetIndex, scrollOffset = 0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Tháng trước", tint = p.softWhite)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, p.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { showMonthYearPicker = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tháng ${currentMonth.monthValue} / ${currentMonth.year}",
                    color = p.softWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Tháng sau", tint = p.softWhite)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.accent.copy(alpha = 0.22f))
                        .border(1.dp, p.accent.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .clickable {
                            swapTargetDay = LocalDate.now()
                            showSwapDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("Đổi ca", color = p.softWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                InfoHintButton(
                    title = "Lịch tháng",
                    message = "- Chạm vào Tháng / Năm để chọn nhanh tháng và năm bất kỳ.\n- Chạm từng ngày để sửa ca và xem nhân sự; bấm Đổi ca để đổi ca hoặc quản lý tháng.\n- Chữ N đứng sau ngày/tháng Âm lịch nghĩa là tháng Nhuận (ví dụ 8/5 N là mùng 8 tháng 5 nhuận).",
                    onShowInfo = onShowInfo
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, alphaBoost = 0.04f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 8.dp)
            ) {
                Text("Ngày", color = p.softWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center, fontSize = 13.sp)
                Text("Sáng", color = p.softWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp)
                Text("Chiều", color = p.softWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp)
                Text("Đêm", color = p.softWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp)
            }
        }

        val daysInMonth = (1..currentMonth.lengthOfMonth()).toList()
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val endScrollSpacer = (maxHeight - 64.dp).coerceAtLeast(360.dp)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .softVerticalFade(
                        showTopFade = listState.canScrollBackward,
                        showBottomFade = listState.canScrollForward,
                        topFade = UNIFORM_EDGE_FADE,
                        bottomFade = UNIFORM_EDGE_FADE
                    ),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 0.dp)
            ) {
                items(daysInMonth) { dayNum ->
                    val date = currentMonth.atDay(dayNum)
                    val sched = monthSchedules[date.toString()] ?: DaySchedule(date.toString(), "-", "-", "-")
                    val isToday = date == today

                    val isLiveMorning = isToday && activeShift?.shiftType == ShiftType.MORNING &&
                        sched.morningKip.equals(activeShift.kip, ignoreCase = true)
                    val isLiveAfternoon = isToday && activeShift?.shiftType == ShiftType.AFTERNOON &&
                        sched.afternoonKip.equals(activeShift.kip, ignoreCase = true)
                    val isLiveNight = isToday && activeShift?.shiftType == ShiftType.NIGHT &&
                        sched.nightKip.equals(activeShift.kip, ignoreCase = true)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isToday) p.accent.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                1.dp,
                                if (isToday) p.accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { editingDay = sched }
                            .padding(vertical = 8.dp, horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                modifier = Modifier.weight(1.2f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$dayNum",
                                    color = if (isToday) p.highlightYellow else p.softWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "${vietnameseShortWeekday(date.dayOfWeek)} • ${LunarCalendarUtil.fromSolar(date).shortLabel()}",
                                    color = p.mutedText,
                                    fontSize = 10.sp
                                )
                            }
                            ShiftCellBadge(
                                kip = sched.morningKip,
                                isHighlighted = sched.morningKip == monthKip,
                                isConflict = (date.toString() to ShiftType.MORNING) in conflictCells,
                                isLiveActive = isLiveMorning,
                                liveGlowColor = liveGlowColor,
                                glowPulse = glowPulse,
                                modifier = Modifier.weight(1f)
                            )
                            ShiftCellBadge(
                                kip = sched.afternoonKip,
                                isHighlighted = sched.afternoonKip == monthKip,
                                isConflict = (date.toString() to ShiftType.AFTERNOON) in conflictCells,
                                isLiveActive = isLiveAfternoon,
                                liveGlowColor = liveGlowColor,
                                glowPulse = glowPulse,
                                modifier = Modifier.weight(1f)
                            )
                            ShiftCellBadge(
                                kip = sched.nightKip,
                                isHighlighted = sched.nightKip == monthKip,
                                isConflict = (date.toString() to ShiftType.NIGHT) in conflictCells,
                                isLiveActive = isLiveNight,
                                liveGlowColor = liveGlowColor,
                                glowPulse = glowPulse,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                item(key = "calendar_bottom_scroll_spacer") {
                    Spacer(modifier = Modifier.height(endScrollSpacer))
                }
            }
        }
    }

    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            initialMonth = currentMonth,
            onDismiss = { showMonthYearPicker = false },
            onConfirm = { pickedMonth ->
                currentMonth = pickedMonth
                showMonthYearPicker = false
            }
        )
    }

    editingDay?.let { day ->
        val dayDate = try { LocalDate.parse(day.date) } catch (_: Exception) { currentMonth.atDay(1) }
        val dayYm = YearMonth.from(dayDate)
        val otherRolesForDayMonth = settings.monthlyOtherRolesByKip[settings.monthKey(dayYm)].orEmpty()
        val daySettings = settings.copy(kipMembers = monthMembersMap, selectedKip = monthKip)
        EditDayDialog(
            day = day,
            settings = daySettings,
            otherRolesByKip = otherRolesForDayMonth,
            onShowInfo = onShowInfo,
            onDismiss = { editingDay = null },
            onOpenSwap = {
                editingDay = null
                swapTargetDay = dayDate
                showSwapDialog = true
            },
            onSave = { updated ->
                onDayEdited(updated)
                editingDay = null
            },
            onSaveOtherRoles = { kip, updatedRoles ->
                repo.saveMonthOtherRolesForKip(dayYm, kip, updatedRoles)
                onOtherRolesChanged()
            }
        )
    }

    if (showSwapDialog) {
        val swapSettings = settings.copy(kipMembers = monthMembersMap, selectedKip = monthKip)
        ShiftSwapDialog(
            repo = repo,
            settings = swapSettings,
            selectedMonthKip = monthKip,
            initialDate = swapTargetDay ?: LocalDate.now(),
            onSelectMonthKip = { kip -> onMonthKipChanged(currentMonth, kip) },
            onDeleteCurrentMonth = {
                onDeleteMonth(currentMonth)
                showSwapDialog = false
            },
            onKeepRecentTwo = {
                onKeepRecentTwoMonths()
                showSwapDialog = false
            },
            onDismiss = { showSwapDialog = false },
            onApplySwap = { updatedDays ->
                onSwapApplied(updatedDays)
                showSwapDialog = false
            },
            onUndoLastSwap = {
                onUndoLastSwap()
                showSwapDialog = false
            },
            onRedoLastSwap = {
                onRedoLastSwap()
                showSwapDialog = false
            },
            onRestoreOriginal = {
                onRestoreOriginal()
                showSwapDialog = false
            }
        )
    }
}

@Composable
private fun ShiftCellBadge(
    kip: String,
    isHighlighted: Boolean,
    isConflict: Boolean = false,
    isLiveActive: Boolean = false,
    liveGlowColor: Color = Color.Transparent,
    glowPulse: Float = 0f,
    modifier: Modifier
) {
    val p = LocalGlassPalette.current
    val bgColor = when {
        isConflict -> Color(0xFFEF4444).copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.09f)
    }
    val txtColor = when {
        isConflict -> Color(0xFFFECACA)
        isHighlighted -> p.highlightYellow
        else -> p.softWhite
    }
    val cellShape = RoundedCornerShape(9.dp)
    Box(modifier = modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cellShape)
                .background(bgColor)
                .softAuraGlow(
                    enabled = isLiveActive,
                    glowColor = liveGlowColor,
                    pulseAlpha = glowPulse,
                    cornerRadius = 9.dp
                )
                .then(
                    when {
                        isConflict -> Modifier.border(1.4.dp, Color(0xFFEF4444), cellShape)
                        isHighlighted -> Modifier.border(1.35.dp, p.highlightYellow.copy(alpha = 0.85f), cellShape)
                        else -> Modifier
                    }
                )
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isConflict) "$kip!" else kip,
                color = txtColor,
                fontWeight = if (isHighlighted || isConflict || isLiveActive) FontWeight.ExtraBold else FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun ShiftZoneCard(
    zoneTitle: String,
    zoneTint: Color,
    borderTint: Color,
    content: @Composable () -> Unit
) {
    val p = LocalGlassPalette.current
    val zoneShape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(zoneShape)
            .background(zoneTint.copy(alpha = 0.14f))
            .border(1.2.dp, borderTint.copy(alpha = 0.72f), zoneShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = zoneTitle,
            color = p.softWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}

@Composable
private fun OtherRolesSummaryDialog(
    kip: String,
    roles: List<RolePersonnelEntry>,
    onDismiss: () -> Unit
) {
    val p = LocalGlassPalette.current
    val cleanKip = kip.trim().uppercase()

    BouncyGlassDialog(onDismissRequest = onDismiss) {
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .softVerticalFade(
                    showTopFade = scroll.value > 0,
                    showBottomFade = scroll.value < scroll.maxValue,
                    topFade = UNIFORM_EDGE_FADE,
                    bottomFade = UNIFORM_EDGE_FADE
                )
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Nhân sự khác • Kíp $cleanKip",
                color = p.softWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            if (roles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Chưa có dữ liệu chức danh khác cho Kíp $cleanKip.",
                        color = p.mutedText,
                        fontSize = 13.sp
                    )
                }
            } else {
                roles.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = entry.roleTitle.ifBlank { "Chức danh khác" },
                            color = p.highlightYellow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatNamesNewlineAfterComma(entry.membersText),
                            color = p.softWhite,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            DialogActionBar(
                dismissLabel = "Đóng",
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun CompactCrewBoxWithOtherRoles(
    boxTitle: String,
    membersValue: String,
    onMembersChange: (String) -> Unit,
    onOpenOtherRoles: () -> Unit
) {
    val p = LocalGlassPalette.current
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = membersValue,
            onValueChange = onMembersChange,
            label = { Text(boxTitle, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(p.accent.copy(alpha = 0.26f))
                .border(1.dp, p.accent.copy(alpha = 0.78f), RoundedCornerShape(9.dp))
                .clickable(onClick = onOpenOtherRoles)
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Nhân Sự Khác",
                color = p.softWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EditDayDialog(
    day: DaySchedule,
    settings: AppSettings,
    otherRolesByKip: Map<String, List<RolePersonnelEntry>>,
    onShowInfo: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onOpenSwap: () -> Unit,
    onSave: (DaySchedule) -> Unit,
    onSaveOtherRoles: (String, List<RolePersonnelEntry>) -> Unit
) {
    fun defaultMembersFor(kip: String): String =
        formatNamesNewlineAfterComma(settings.kipMembers[kip.trim().uppercase()].orEmpty())

    var morning by remember(day) { mutableStateOf(day.morningKip) }
    var afternoon by remember(day) { mutableStateOf(day.afternoonKip) }
    var night by remember(day) { mutableStateOf(day.nightKip) }
    var morningMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            formatNamesNewlineAfterComma(day.morningMembers.ifBlank { defaultMembersFor(day.morningKip) })
        )
    }
    var afternoonMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            formatNamesNewlineAfterComma(day.afternoonMembers.ifBlank { defaultMembersFor(day.afternoonKip) })
        )
    }
    var nightMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            formatNamesNewlineAfterComma(day.nightMembers.ifBlank { defaultMembersFor(day.nightKip) })
        )
    }
    var activeOtherRolesKip by remember { mutableStateOf<String?>(null) }

    BouncyGlassDialog(onDismissRequest = onDismiss) {
        val p = LocalGlassPalette.current
        val editScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .softVerticalFade(
                    showTopFade = editScroll.value > 0,
                    showBottomFade = editScroll.value < editScroll.maxValue,
                    topFade = UNIFORM_EDGE_FADE,
                    bottomFade = UNIFORM_EDGE_FADE
                )
                .verticalScroll(editScroll),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sửa ca • ${day.date}",
                    color = p.softWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                InfoHintButton(
                    title = "Sửa ca",
                    message = "- Chỉnh trực tiếp nhân sự từng ca (mỗi người một dòng sau dấu phẩy).\n- Bấm Nhân Sự Khác trong góc ô để xem các chức danh khác.",
                    onShowInfo = onShowInfo
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Sáng",
                zoneTint = Color(0xFF10B981),
                borderTint = Color(0xFF34D399)
            ) {
                CompactCrewBoxWithOtherRoles(
                    boxTitle = "Kíp ${morning.trim().uppercase().ifEmpty { "-" }}",
                    membersValue = morningMembers,
                    onMembersChange = { updated -> morningMembers = updated },
                    onOpenOtherRoles = { activeOtherRolesKip = morning.ifBlank { settings.selectedKip } }
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Chiều",
                zoneTint = Color(0xFFF59E0B),
                borderTint = Color(0xFFFBBF24)
            ) {
                CompactCrewBoxWithOtherRoles(
                    boxTitle = "Kíp ${afternoon.trim().uppercase().ifEmpty { "-" }}",
                    membersValue = afternoonMembers,
                    onMembersChange = { updated -> afternoonMembers = updated },
                    onOpenOtherRoles = { activeOtherRolesKip = afternoon.ifBlank { settings.selectedKip } }
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Khuya",
                zoneTint = Color(0xFF6366F1),
                borderTint = Color(0xFF818CF8)
            ) {
                CompactCrewBoxWithOtherRoles(
                    boxTitle = "Kíp ${night.trim().uppercase().ifEmpty { "-" }}",
                    membersValue = nightMembers,
                    onMembersChange = { updated -> nightMembers = updated },
                    onOpenOtherRoles = { activeOtherRolesKip = night.ifBlank { settings.selectedKip } }
                )
            }

            DialogActionBar(
                primaryLabel = "Lưu",
                onPrimary = {
                    val mKip = morning.trim().ifEmpty { "-" }
                    val aKip = afternoon.trim().ifEmpty { "-" }
                    val nKip = night.trim().ifEmpty { "-" }
                    val mMem = cleanNames(morningMembers)
                    val aMem = cleanNames(afternoonMembers)
                    val nMem = cleanNames(nightMembers)
                    val mDef = cleanNames(settings.kipMembers[mKip.uppercase()].orEmpty())
                    val aDef = cleanNames(settings.kipMembers[aKip.uppercase()].orEmpty())
                    val nDef = cleanNames(settings.kipMembers[nKip.uppercase()].orEmpty())
                    onSave(
                        day.copy(
                            morningKip = mKip,
                            afternoonKip = aKip,
                            nightKip = nKip,
                            morningMembers = if (mMem == mDef) "" else mMem,
                            afternoonMembers = if (aMem == aDef) "" else aMem,
                            nightMembers = if (nMem == nDef) "" else nMem
                        )
                    )
                },
                secondaryLabel = "Đổi ca",
                onSecondary = onOpenSwap,
                dismissLabel = "Hủy",
                onDismiss = onDismiss
            )
        }
    }

    activeOtherRolesKip?.let { targetKip ->
        val normalizedKip = targetKip.trim().uppercase()
        OtherRolesSummaryDialog(
            kip = normalizedKip,
            roles = otherRolesByKip[normalizedKip].orEmpty(),
            onDismiss = { activeOtherRolesKip = null }
        )
    }
}

@Composable
private fun ShiftSwapDialog(
    repo: ScheduleRepository,
    settings: AppSettings,
    selectedMonthKip: String,
    initialDate: LocalDate,
    onSelectMonthKip: (String) -> Unit,
    onDeleteCurrentMonth: () -> Unit,
    onKeepRecentTwo: () -> Unit,
    onDismiss: () -> Unit,
    onApplySwap: (List<DaySchedule>) -> Unit,
    onUndoLastSwap: () -> Unit,
    onRedoLastSwap: () -> Unit,
    onRestoreOriginal: () -> Unit
) {
    val p = LocalGlassPalette.current
    val allSchedules = remember { repo.getAllSchedules() }
    val myKip = selectedMonthKip
    var mode by remember { mutableIntStateOf(0) }
    var confirmDeleteMonth by remember { mutableStateOf(false) }

    val swapConflicts = remember(allSchedules, myKip) {
        ShiftSwapEngine.findConflictsForKip(allSchedules, myKip)
    }

    val myShiftOptions = remember(allSchedules, myKip, initialDate) {
        val list = mutableListOf<Pair<LocalDate, ShiftType>>()
        var d = initialDate.minusDays(7)
        val end = initialDate.plusDays(30)
        while (!d.isAfter(end)) {
            val s = allSchedules[d.toString()]
            if (s != null) {
                for (t in ShiftType.entries) {
                    if (s.kipFor(t).equals(myKip, ignoreCase = true)) {
                        list.add(d to t)
                    }
                }
            }
            d = d.plusDays(1)
        }
        list
    }

    var wishDayInput by remember(initialDate) { mutableStateOf(initialDate.dayOfMonth.toString().padStart(2, '0')) }
    var wishMonthInput by remember(initialDate) { mutableStateOf(initialDate.monthValue.toString().padStart(2, '0')) }
    var wishYearInput by remember(initialDate) { mutableStateOf(initialDate.year.toString()) }
    var wishShiftType by remember(initialDate, allSchedules, myKip) {
        val matched = myShiftOptions.firstOrNull { it.first == initialDate }?.second
            ?: myShiftOptions.firstOrNull { !it.first.isBefore(initialDate) }?.second
            ?: ShiftType.MORNING
        mutableStateOf(matched)
    }

    val resolvedWishDate = remember(wishDayInput, wishMonthInput, wishYearInput, initialDate) {
        val y = (wishYearInput.toIntOrNull() ?: initialDate.year).coerceIn(2020, 2099)
        val m = (wishMonthInput.toIntOrNull() ?: initialDate.monthValue).coerceIn(1, 12)
        val maxD = YearMonth.of(y, m).lengthOfMonth()
        val d = (wishDayInput.toIntOrNull() ?: initialDate.dayOfMonth).coerceIn(1, maxD)
        LocalDate.of(y, m, d)
    }

    val selectedTarget: Pair<LocalDate, ShiftType>? = remember(resolvedWishDate, wishShiftType, allSchedules, myKip) {
        val daySched = allSchedules[resolvedWishDate.toString()]
        if (daySched != null && daySched.kipFor(wishShiftType).equals(myKip, ignoreCase = true)) {
            resolvedWishDate to wishShiftType
        } else {
            myShiftOptions.firstOrNull { it.first == resolvedWishDate }
        }
    }

    var learnedPatterns by remember { mutableStateOf(repo.getLearnedSwapPatterns()) }

    val suggestions = remember(selectedTarget, learnedPatterns, allSchedules, myKip) {
        if (selectedTarget == null) emptyList()
        else ShiftSwapEngine.findSwapSuggestions(
            schedules = allSchedules,
            targetDate = selectedTarget.first,
            targetShiftType = selectedTarget.second,
            myKip = myKip,
            learnedPatterns = learnedPatterns,
            maxDays = 30
        )
    }

    var manualPayDate by remember(resolvedWishDate) { mutableStateOf(resolvedWishDate.plusDays(2).toString()) }
    var manualPayShift by remember { mutableStateOf(ShiftType.MORNING) }
    var patternName by remember { mutableStateOf("") }
    var teachStatus by remember { mutableStateOf<String?>(null) }

    val dateFmt = DateTimeFormatter.ofPattern("dd/MM")

    BouncyGlassDialog(onDismissRequest = onDismiss) {
        val swapScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .softVerticalFade(
                    showTopFade = swapScroll.value > 0,
                    showBottomFade = swapScroll.value < swapScroll.maxValue,
                    topFade = UNIFORM_EDGE_FADE,
                    bottomFade = UNIFORM_EDGE_FADE
                )
                .verticalScroll(swapScroll),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Đổi ca",
                color = p.softWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            if (swapConflicts.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFEF4444).copy(alpha = 0.22f))
                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Cảnh báo nghỉ dưới 12h (tối thiểu 2 ca):",
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        swapConflicts.take(3).forEach { c ->
                            Text(
                                text = "• ${c.summary()}",
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kíp:",
                    color = p.mutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                DefaultScheduleData.ALL_KIPS.forEach { kip ->
                    val active = kip == myKip
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) p.highlightYellow else Color.White.copy(alpha = 0.08f))
                            .border(
                                1.dp,
                                if (active) p.highlightYellow else Color.White.copy(alpha = 0.16f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectMonthKip(kip) }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = kip,
                            color = if (active) Color(0xFF0F172A) else p.softWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (confirmDeleteMonth) Color(0xFFEF4444).copy(alpha = 0.28f)
                            else Color.White.copy(alpha = 0.07f)
                        )
                        .border(
                            1.dp,
                            if (confirmDeleteMonth) Color(0xFFEF4444) else Color.White.copy(alpha = 0.16f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            if (confirmDeleteMonth) {
                                confirmDeleteMonth = false
                                onDeleteCurrentMonth()
                            } else {
                                confirmDeleteMonth = true
                            }
                        }
                        .padding(vertical = 6.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (confirmDeleteMonth) "Xác nhận xóa" else "Xóa tháng",
                        color = if (confirmDeleteMonth) Color(0xFFFCA5A5) else p.mutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .clickable {
                            confirmDeleteMonth = false
                            onKeepRecentTwo()
                        }
                        .padding(vertical = 6.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Giữ 2 tháng gần nhất",
                        color = p.mutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Gợi ý", "Tự đổi", "Dạy app").forEachIndexed { idx, label ->
                    val active = mode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) p.accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f))
                            .border(
                                1.dp,
                                if (active) p.accent else Color.White.copy(alpha = 0.16f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { mode = idx; teachStatus = null }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else p.mutedText,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ca muốn nghỉ", color = p.mutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (selectedTarget != null) {
                            "${selectedTarget.second.displayName} • ${selectedTarget.first.format(dateFmt)}"
                        } else {
                            "Kíp $myKip không có ca ${wishShiftType.shortName} ngày ${resolvedWishDate.format(dateFmt)}"
                        },
                        color = if (selectedTarget != null) p.highlightYellow else Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = wishDayInput,
                        onValueChange = { updated -> wishDayInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Ngày", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wishMonthInput,
                        onValueChange = { updated -> wishMonthInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Tháng", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wishYearInput,
                        onValueChange = { updated -> wishYearInput = updated.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Năm", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShiftType.entries.forEach { st ->
                        val active = wishShiftType == st
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) p.highlightYellow else Color.White.copy(alpha = 0.08f))
                                .clickable { wishShiftType = st }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = st.shortName,
                                color = if (active) Color(0xFF0F172A) else p.softWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (mode == 0 && selectedTarget != null) {
                if (suggestions.isEmpty()) {
                    Text(
                        text = "Chưa có phương án đổi ca phù hợp. Có thể sang tab 'Dạy app' để lưu mẫu đổi ca.",
                        color = p.mutedText,
                        fontSize = 13.sp
                    )
                } else {
                    suggestions.take(6).forEach { sug ->
                        val headerTag = buildString {
                            if (sug.isFromLearnedPattern) append("Đã học (${sug.patternLabel}) • ")
                            append("${sug.participantCount} kíp • ")
                            append(if (sug.allSameMonth) "Trong tháng" else "Sang tháng")
                            append(" (${sug.maxDayDistance} ngày)")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(
                                    1.dp,
                                    if (sug.isFromLearnedPattern) p.highlightYellow.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.18f),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(headerTag, color = p.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            sug.steps.forEach { st ->
                                val dShort = try { LocalDate.parse(st.dateStr).format(dateFmt) } catch (_: Exception) { st.dateStr }
                                Text(
                                    text = "• ${st.shiftType.shortName} $dShort: Kíp ${st.fromKip} → Kíp ${st.toKip}",
                                    color = p.softWhite,
                                    fontSize = 12.sp
                                )
                            }
                            val partnerKips = sug.steps.map { it.toKip }.filter { it != myKip }.distinct()
                            val partnerText = partnerKips.joinToString(" | ") { k ->
                                "Kíp $k: ${cleanNames(settings.kipMembers[k].orEmpty())}"
                            }
                            if (partnerText.isNotBlank()) {
                                Text(partnerText, color = p.mutedText, fontSize = 11.sp, maxLines = 2)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(p.highlightYellow.copy(alpha = 0.22f))
                                        .border(1.dp, p.highlightYellow.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            val updated = ShiftSwapEngine.applySwap(allSchedules, sug.steps)
                                            onApplySwap(updated)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Áp dụng đổi ca",
                                        color = p.highlightYellow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if ((mode == 1 || mode == 2) && selectedTarget != null) {
                OutlinedTextField(
                    value = manualPayDate,
                    onValueChange = { updated -> manualPayDate = updated.take(10) },
                    label = { Text("Ngày trực trả") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShiftType.entries.forEach { st ->
                        val active = manualPayShift == st
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) p.highlightYellow else Color.White.copy(alpha = 0.08f))
                                .clickable { manualPayShift = st }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = st.shortName,
                                color = if (active) Color(0xFF0F172A) else p.softWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val payDaySched = allSchedules[manualPayDate.trim()]
                val partnerKip = payDaySched?.kipFor(manualPayShift)
                val manualSteps = if (partnerKip != null && partnerKip != "-" && !partnerKip.equals(myKip, ignoreCase = true)) {
                    listOf(
                        SwapStep(selectedTarget.first.toString(), selectedTarget.second, myKip, partnerKip),
                        SwapStep(manualPayDate.trim(), manualPayShift, partnerKip, myKip)
                    )
                } else emptyList()

                val manualConflicts = remember(manualSteps, allSchedules) {
                    if (manualSteps.isEmpty()) emptyList()
                    else ShiftSwapEngine.validateSwap(allSchedules, manualSteps)
                }

                if (partnerKip == null || partnerKip == "-") {
                    Text("Ngày $manualPayDate chưa có dữ liệu lịch.", color = Color(0xFFFCA5A5), fontSize = 12.sp)
                } else if (partnerKip.equals(myKip, ignoreCase = true)) {
                    Text("Ca này đã thuộc Kíp $myKip.", color = Color(0xFFFCA5A5), fontSize = 12.sp)
                } else if (manualConflicts.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.25f))
                            .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Vi phạm nghỉ tối thiểu 12h (2 ca):", color = Color(0xFFFCA5A5), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            manualConflicts.take(3).forEach { c ->
                                Text("• ${c.summary()}", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Hợp lệ • Đổi với Kíp $partnerKip",
                        color = Color(0xFF86EFAC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (mode == 2) {
                    OutlinedTextField(
                        value = patternName,
                        onValueChange = { updated -> patternName = updated.take(30) },
                        label = { Text("Tên mẫu đổi ca") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (manualSteps.isNotEmpty() && manualConflicts.isEmpty()) {
                                val pat = ShiftSwapEngine.extractLearnedPattern(
                                    targetDate = selectedTarget.first,
                                    steps = manualSteps,
                                    myKip = myKip,
                                    name = patternName
                                )
                                repo.saveLearnedSwapPattern(pat)
                                learnedPatterns = repo.getLearnedSwapPatterns()
                                teachStatus = "Đã lưu mẫu '${pat.name}'."
                                patternName = ""
                            }
                        },
                        enabled = manualSteps.isNotEmpty() && manualConflicts.isEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Lưu mẫu đổi ca") }
                    teachStatus?.let {
                        Text(it, color = p.highlightYellow, fontSize = 12.sp)
                    }
                    if (learnedPatterns.isNotEmpty()) {
                        Text("Mẫu đã học: ${learnedPatterns.joinToString { it.name }}", color = p.mutedText, fontSize = 11.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            if (manualSteps.isNotEmpty()) {
                                val updated = ShiftSwapEngine.applySwap(allSchedules, manualSteps)
                                onApplySwap(updated)
                            }
                        },
                        enabled = manualSteps.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (manualConflicts.isEmpty()) "Áp dụng đổi ca" else "Áp dụng (cảnh báo)")
                    }
                }
            }

            val canUndo = remember { repo.canUndoSwap() }
            val canRedo = remember { repo.canRedoSwap() }
            var confirmResetOriginal by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onUndoLastSwap,
                    enabled = canUndo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Quay lại",
                        color = if (canUndo) p.highlightYellow else p.mutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onRedoLastSwap,
                    enabled = canRedo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Tiến lại",
                        color = if (canRedo) p.accent else p.mutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (confirmResetOriginal) {
                            onRestoreOriginal()
                        } else {
                            confirmResetOriginal = true
                        }
                    },
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (confirmResetOriginal) "Xác nhận?" else "Lịch gốc",
                        color = if (confirmResetOriginal) Color(0xFFFCA5A5) else p.softWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            DialogActionBar(
                dismissLabel = "Đóng",
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun ImportTab(
    onShowInfo: (String, String) -> Unit,
    onPickExcelOrWord: (Int, Int) -> Unit,
    onPickImageOcr: (Int, Int) -> Unit
) {
    val p = LocalGlassPalette.current
    var targetMonth by remember { mutableStateOf(YearMonth.now()) }
    val importListState = rememberLazyListState()

    LazyColumn(
        state = importListState,
        modifier = Modifier
            .fillMaxSize()
            .softVerticalFade(
                showTopFade = importListState.canScrollBackward,
                showBottomFade = importListState.canScrollForward,
                topFade = UNIFORM_EDGE_FADE,
                bottomFade = UNIFORM_EDGE_FADE
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Nhập lịch", color = p.softWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                InfoHintButton(
                    title = "Nhập lịch",
                    message = "- Đọc file PDF, Word, Excel, CSV và ảnh chụp màn hình (OCR).\n- Tự tách lịch trực, nhân sự Kíp và các chức danh khác.",
                    onShowInfo = onShowInfo
                )
            }
        }

        item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tháng áp dụng", color = p.softWhite, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { targetMonth = targetMonth.minusMonths(1) }) {
                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = p.softWhite)
                        }
                        Text(
                            text = "%02d/%04d".format(targetMonth.monthValue, targetMonth.year),
                            color = p.highlightYellow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        IconButton(onClick = { targetMonth = targetMonth.plusMonths(1) }) {
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = p.softWhite)
                        }
                    }
                }
            }
        }

        item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tài liệu", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        InfoHintButton(
                            title = "Tài liệu",
                            message = "- Hỗ trợ PDF, Word (.docx), Excel (.xlsx), CSV.\n- Tự động tách bảng phân ca, nhân sự Kíp và các chức danh khác.",
                            onShowInfo = onShowInfo
                        )
                    }
                    Button(
                        onClick = { onPickExcelOrWord(targetMonth.year, targetMonth.monthValue) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Chọn tệp")
                    }
                }
            }
        }

        item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hình ảnh", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        InfoHintButton(
                            title = "Hình ảnh",
                            message = "- Nhận diện chữ từ ảnh hoặc ảnh chụp màn hình bảng phân ca.\n- Hỗ trợ cả ảnh chụp cắt một phần bảng.",
                            onShowInfo = onShowInfo
                        )
                    }
                    OutlinedButton(
                        onClick = { onPickImageOcr(targetMonth.year, targetMonth.monthValue) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Chọn ảnh")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    repo: ScheduleRepository,
    settings: AppSettings,
    onShowInfo: (String, String) -> Unit,
    onSave: (AppSettings) -> Unit,
    onTestAlarm: () -> Unit,
    onTestWatchNotification: () -> Unit,
    onStartNapCountdown: (Long, String) -> Unit,
    onCancelNapCountdown: () -> Unit,
    onOpenDevicePermissionGuide: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalGlassPalette.current
    val nowMonth = YearMonth.now()
    val monthMembers = remember(settings, nowMonth) {
        settings.effectiveKipMembersForMonth(nowMonth).mapValues { (_, v) ->
            formatNamesNewlineAfterComma(v)
        }.toMutableMap()
    }
    val otherRolesForNowMonth = remember(settings, nowMonth) {
        settings.monthlyOtherRolesByKip[settings.monthKey(nowMonth)].orEmpty()
    }

    var morningBefore by remember(settings) { mutableStateOf(settings.morningAlarmBeforeMin.toString()) }
    var afternoonBefore by remember(settings) { mutableStateOf(settings.afternoonAlarmBeforeMin.toString()) }
    var nightBefore by remember(settings) { mutableStateOf(settings.nightAlarmBeforeMin.toString()) }

    val initialNapSec = settings.napCountdownMinutes.coerceIn(1, 180) * 60L
    var cdHoursInput by remember(settings) {
        mutableStateOf(((settings.napCountdownMinutes.coerceIn(1, 180) * 60L) / 3600L).toString())
    }
    var cdMinutesInput by remember(settings) {
        mutableStateOf((((settings.napCountdownMinutes.coerceIn(1, 180) * 60L) % 3600L) / 60L).toString())
    }
    var cdSecondsInput by remember(settings) {
        mutableStateOf(((settings.napCountdownMinutes.coerceIn(1, 180) * 60L) % 60L).toString())
    }

    var localCountdownTargetEpochMs by remember { mutableLongStateOf(0L) }
    var localCountdownPausedRemainingSec by remember { mutableLongStateOf(0L) }
    var localCountdownRemainingSec by remember { mutableLongStateOf(0L) }
    var localCountdownRunning by remember { mutableStateOf(false) }
    var localCountdownConfiguredTotalSec by remember { mutableLongStateOf(initialNapSec) }
    var countdownAlertPayload by remember { mutableStateOf<AlarmNotificationPayload?>(null) }

    var membersMap by remember(monthMembers) { mutableStateOf(monthMembers) }
    var selectedTheme by remember(settings) { mutableStateOf(settings.resolvedTheme()) }
    var autoRandomTheme by remember(settings) { mutableStateOf(settings.autoRandomThemeEnabled) }

    var showThemePopup by remember { mutableStateOf(false) }
    var showAlarmPopup by remember { mutableStateOf(false) }
    var showCrewPopup by remember { mutableStateOf(false) }
    var activeOtherRolesKip by remember { mutableStateOf<String?>(null) }

    var customAlarms by remember(settings) {
        mutableStateOf(sortCustomAlarmsChronologically(settings.customAlarms))
    }
    var editingFreeAlarm by remember { mutableStateOf<CustomAlarmItem?>(null) }
    var isCreatingNewFreeAlarm by remember { mutableStateOf(false) }

    var remainingNapSec by remember(settings.napCountdownEndEpochMs) {
        val remMs = (settings.napCountdownEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        mutableLongStateOf((remMs + 999L) / 1000L)
    }
    LaunchedEffect(settings.napCountdownEndEpochMs) {
        while (settings.napCountdownEndEpochMs > 0L) {
            val remMs = (settings.napCountdownEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
            val remSec = (remMs + 999L) / 1000L
            remainingNapSec = remSec
            if (remMs <= 0L) break
            delay(500L)
        }
        if (settings.napCountdownEndEpochMs <= 0L) remainingNapSec = 0L
    }

    LaunchedEffect(localCountdownRunning, localCountdownTargetEpochMs) {
        if (localCountdownRunning && localCountdownTargetEpochMs > 0L) {
            while (localCountdownRunning) {
                val remMs = (localCountdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                val remSec = (remMs + 999L) / 1000L
                localCountdownRemainingSec = remSec
                if (remMs <= 0L) {
                    localCountdownRunning = false
                    localCountdownTargetEpochMs = 0L
                    localCountdownPausedRemainingSec = 0L
                    countdownAlertPayload = AlarmDispatchCoordinator.triggerCountdownFinished(
                        context = context,
                        totalSeconds = localCountdownConfiguredTotalSec
                    )
                    break
                }
                delay(500L)
            }
        }
    }

    fun computeConfiguredCountdownSeconds(): Long {
        val h = (cdHoursInput.toIntOrNull() ?: 0).coerceIn(0, 99).toLong()
        val m = (cdMinutesInput.toIntOrNull() ?: 0).coerceIn(0, 59).toLong()
        val s = (cdSecondsInput.toIntOrNull() ?: 0).coerceIn(0, 59).toLong()
        val total = h * 3600L + m * 60L + s
        return if (total > 0L) total else 600L
    }

    fun buildUpdatedSettings(
        themeOverride: GlassThemeId = selectedTheme,
        autoRandomOverride: Boolean = autoRandomTheme,
        alarmsOverride: List<CustomAlarmItem> = customAlarms,
        napMinOverride: Int = ((computeConfiguredCountdownSeconds() + 59L) / 60L).toInt().coerceIn(1, 180)
    ): AppSettings {
        val currentKey = settings.monthKey(nowMonth)
        val normalizedMembers = membersMap.mapValues { (_, v) -> cleanNames(v) }
        val updatedMonthlyMembers = settings.monthlyKipMembers.toMutableMap().apply {
            put(currentKey, normalizedMembers)
        }
        return settings.copy(
            themeId = themeOverride.name,
            autoRandomThemeEnabled = autoRandomOverride,
            alarmEnabled = true,
            watchSyncEnabled = true,
            watchAutoCallEnabled = false,
            morningAlarmBeforeMin = morningBefore.toIntOrNull() ?: 60,
            afternoonAlarmBeforeMin = afternoonBefore.toIntOrNull() ?: 60,
            nightAlarmBeforeMin = nightBefore.toIntOrNull() ?: 60,
            napCountdownMinutes = napMinOverride,
            customAlarms = sortCustomAlarmsChronologically(alarmsOverride),
            kipMembers = normalizedMembers,
            monthlyKipMembers = updatedMonthlyMembers
        )
    }

    val effectiveCountdownSec = if (localCountdownRunning && localCountdownTargetEpochMs > 0L) {
        (((localCountdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)) + 999L) / 1000L
    } else if (localCountdownPausedRemainingSec > 0L) {
        localCountdownPausedRemainingSec
    } else if (localCountdownRemainingSec > 0L) {
        localCountdownRemainingSec
    } else {
        remainingNapSec
    }

    val settingsListState = rememberLazyListState()
    LazyColumn(
        state = settingsListState,
        modifier = Modifier
            .fillMaxSize()
            .softVerticalFade(
                showTopFade = settingsListState.canScrollBackward,
                showBottomFade = settingsListState.canScrollForward,
                topFade = UNIFORM_EDGE_FADE,
                bottomFade = UNIFORM_EDGE_FADE
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cài đặt",
                    color = p.softWhite,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                InfoHintButton(
                    title = "Cài đặt",
                    message = "- Chạm từng thẻ để mở cài đặt.\n- Thiết bị: ${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} (Android ${Build.VERSION.RELEASE}).",
                    onShowInfo = onShowInfo
                )
            }
        }

        item {
            val tp = paletteFor(selectedTheme)
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showThemePopup = true },
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Màu ánh phản chiếu", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(tp.heroStart, tp.accent)))
                            )
                            Text(
                                text = if (autoRandomTheme) "1 phút ▾" else "${selectedTheme.label} ▾",
                                color = p.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    InfoHintButton(
                        title = "Màu ánh phản chiếu",
                        message = "- Chọn tông ánh sáng phản chiếu cho giao diện kính trong suốt.\n- Có thể bật tự động đổi màu mỗi 1 phút.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }

        item {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAlarmPopup = true },
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TranslucentThemeClockIcon(size = 32.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Báo thức", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            val cdTag = if (effectiveCountdownSec > 0L) {
                                " • ${formatCountdownClockHms(effectiveCountdownSec)}"
                            } else ""
                            Text(
                                text = "Sáng ${settings.morningAlarmBeforeMin}p • Chiều ${settings.afternoonAlarmBeforeMin}p • Khuya ${settings.nightAlarmBeforeMin}p$cdTag ▾",
                                color = p.mutedText,
                                fontSize = 13.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    InfoHintButton(
                        title = "Báo thức",
                        message = "- Cài đặt số phút báo trước từng ca và đếm ngược.\n- Hỗ trợ báo thức tự do theo ngày/giờ và đồng bộ rung đồng hồ.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }

        item {
            val currentCrew = cleanNames(membersMap[settings.selectedKip].orEmpty())
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCrewPopup = true },
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nhân sự trực ca",
                            color = p.softWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currentCrew.ifBlank { "Chưa cập nhật" },
                            color = p.mutedText,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    InfoHintButton(
                        title = "Nhân sự trực ca",
                        message = "- Cập nhật tự động theo file lịch từng tháng.\n- Chạm để xem hoặc sửa nhân sự và chức danh khác.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }
    }

    if (showThemePopup) {
        BouncyGlassDialog(onDismissRequest = { showThemePopup = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Màu ánh phản chiếu", color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassThemeId.entries.chunked(2).forEachIndexed { rowIndex, rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { t ->
                                val tp = paletteFor(t)
                                val active = !autoRandomTheme && t == selectedTheme
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) tp.heroStart.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f))
                                        .border(
                                            width = if (active) 1.5.dp else 1.dp,
                                            color = if (active) tp.accent else Color.White.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            selectedTheme = t
                                            autoRandomTheme = false
                                            onSave(buildUpdatedSettings(themeOverride = t, autoRandomOverride = false))
                                            showThemePopup = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(tp.heroStart, tp.accent))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (active) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t.label, color = p.softWhite, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                                }
                            }
                            if (rowIndex == GlassThemeId.entries.chunked(2).lastIndex) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (autoRandomTheme) p.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
                                        .border(
                                            width = if (autoRandomTheme) 1.5.dp else 1.dp,
                                            color = if (autoRandomTheme) p.accent else Color.White.copy(alpha = 0.20f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable {
                                            autoRandomTheme = !autoRandomTheme
                                            onSave(buildUpdatedSettings(autoRandomOverride = autoRandomTheme))
                                        }
                                        .padding(horizontal = 10.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            Color(0xFF38BDF8),
                                                            Color(0xFFA855F7),
                                                            Color(0xFFFACC15)
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (autoRandomTheme) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "1 phút",
                                            color = p.softWhite,
                                            fontSize = 12.sp,
                                            fontWeight = if (autoRandomTheme) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .height(15.dp)
                                            .clip(CircleShape)
                                            .background(if (autoRandomTheme) p.accent else Color.White.copy(alpha = 0.22f))
                                            .padding(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(if (autoRandomTheme) Color(0xFF07101F) else Color.White)
                                                .align(if (autoRandomTheme) Alignment.CenterEnd else Alignment.CenterStart)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                DialogActionBar(
                    dismissLabel = "Đóng",
                    onDismiss = { showThemePopup = false }
                )
            }
        }
    }

    if (showAlarmPopup) {
        BouncyGlassDialog(onDismissRequest = { showAlarmPopup = false }) {
            val alarmScroll = rememberScrollState()
            val dateShortFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
            val zoneTitleColor = p.highlightYellow
            val zoneShape = RoundedCornerShape(16.dp)
            val zoneBg = Brush.linearGradient(
                colors = listOf(
                    p.reflectionPrimary.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
            val zoneBorder = p.accent.copy(alpha = 0.42f)

            Column(
                modifier = Modifier
                    .softVerticalFade(
                        showTopFade = alarmScroll.value > 0,
                        showBottomFade = alarmScroll.value < alarmScroll.maxValue,
                        topFade = UNIFORM_EDGE_FADE,
                        bottomFade = UNIFORM_EDGE_FADE
                    )
                    .verticalScroll(alarmScroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TranslucentThemeClockIcon(size = 26.dp)
                        Text(
                            text = "Báo thức",
                            color = p.softWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    InfoHintButton(
                        title = "Báo thức",
                        message = "- Đặt số phút báo trước từng ca và đếm ngược theo Giờ:Phút:Giây.\n- Đặt báo thức tự do theo ngày/giờ và đồng bộ rung đồng hồ.",
                        onShowInfo = onShowInfo
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(zoneShape)
                        .background(zoneBg)
                        .border(1.dp, zoneBorder, zoneShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Báo thức trực ca",
                        color = zoneTitleColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = morningBefore,
                            onValueChange = { updated -> morningBefore = updated.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Sáng", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = afternoonBefore,
                            onValueChange = { updated -> afternoonBefore = updated.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Chiều", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nightBefore,
                            onValueChange = { updated -> nightBefore = updated.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Khuya", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(zoneShape)
                        .background(zoneBg)
                        .border(1.dp, zoneBorder, zoneShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Đếm ngược",
                            color = zoneTitleColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatCountdownClockHms(effectiveCountdownSec),
                            color = if (localCountdownRunning) p.highlightYellow else p.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = cdHoursInput,
                            onValueChange = { updated -> cdHoursInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Giờ", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cdMinutesInput,
                            onValueChange = { updated -> cdMinutesInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Phút", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cdSecondsInput,
                            onValueChange = { updated -> cdSecondsInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Giây", maxLines = 1, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassCountdownActionIcon(
                            action = if (localCountdownRunning) CountdownControlAction.PAUSE else CountdownControlAction.PLAY,
                            contentDescription = if (localCountdownRunning) "Tạm dừng" else "Bắt đầu / Tiếp tục",
                            active = localCountdownRunning,
                            onClick = {
                                if (localCountdownRunning) {
                                    val remSec = if (localCountdownTargetEpochMs > 0L) {
                                        (((localCountdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)) + 999L) / 1000L
                                    } else {
                                        localCountdownRemainingSec
                                    }
                                    localCountdownRunning = false
                                    localCountdownTargetEpochMs = 0L
                                    localCountdownPausedRemainingSec = remSec
                                    localCountdownRemainingSec = remSec
                                } else {
                                    val targetSec = when {
                                        localCountdownPausedRemainingSec > 0L -> localCountdownPausedRemainingSec
                                        localCountdownRemainingSec > 0L -> localCountdownRemainingSec
                                        else -> {
                                            val configured = computeConfiguredCountdownSeconds()
                                            localCountdownConfiguredTotalSec = configured
                                            configured
                                        }
                                    }
                                    localCountdownPausedRemainingSec = 0L
                                    localCountdownRemainingSec = targetSec
                                    localCountdownTargetEpochMs = System.currentTimeMillis() + targetSec * 1000L
                                    localCountdownRunning = true
                                    onStartNapCountdown(targetSec, formatCountdownDurationLabel(targetSec))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassCountdownActionIcon(
                            action = CountdownControlAction.STOP,
                            contentDescription = "Kết thúc",
                            active = false,
                            onClick = {
                                localCountdownRunning = false
                                localCountdownTargetEpochMs = 0L
                                localCountdownPausedRemainingSec = 0L
                                localCountdownRemainingSec = 0L
                                onCancelNapCountdown()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassCountdownActionIcon(
                            action = CountdownControlAction.RESET,
                            contentDescription = "Cài đặt lại",
                            active = false,
                            onClick = {
                                localCountdownRunning = false
                                localCountdownTargetEpochMs = 0L
                                localCountdownPausedRemainingSec = 0L
                                localCountdownRemainingSec = 0L
                                onCancelNapCountdown()
                                cdHoursInput = "00"
                                cdMinutesInput = "10"
                                cdSecondsInput = "00"
                                localCountdownConfiguredTotalSec = 600L
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(zoneShape)
                        .background(zoneBg)
                        .border(1.dp, zoneBorder, zoneShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Báo thức tự do",
                            color = zoneTitleColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.accent.copy(alpha = 0.24f))
                                .border(1.dp, p.accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable {
                                    val draftItem = CustomAlarmItem(
                                        id = UUID.randomUUID().toString(),
                                        hour = 6,
                                        minute = 0,
                                        label = "",
                                        targetDate = LocalDate.now().toString(),
                                        repeatDaily = false,
                                        enabled = true
                                    )
                                    isCreatingNewFreeAlarm = true
                                    editingFreeAlarm = draftItem
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("+ Thêm giờ", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    customAlarms.forEach { item ->
                        val parsedDate = item.targetDate?.let {
                            try { LocalDate.parse(it) } catch (_: Exception) { null }
                        }
                        val topDateTimeText = if (parsedDate != null) {
                            "%02d:%02d • ${parsedDate.format(dateShortFmt)}".format(item.hour, item.minute)
                        } else {
                            "%02d:%02d".format(item.hour, item.minute)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        isCreatingNewFreeAlarm = false
                                        editingFreeAlarm = item
                                    },
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = topDateTimeText,
                                    color = p.highlightYellow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                if (item.label.isNotBlank()) {
                                    Text(
                                        text = item.label,
                                        color = p.softWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.20f))
                                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                                    .clickable {
                                        customAlarms = sortCustomAlarmsChronologically(
                                            customAlarms.filterNot { it.id == item.id }
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Xóa", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                DialogActionBar(
                    primaryLabel = "Lưu",
                    onPrimary = {
                        onSave(buildUpdatedSettings())
                        showAlarmPopup = false
                    },
                    secondaryLabel = "Thử chuông",
                    onSecondary = {
                        onSave(buildUpdatedSettings())
                        showAlarmPopup = false
                        AlarmDispatchCoordinator.triggerTestUnified(
                            onTestWatchNotification = onTestWatchNotification,
                            onTestAlarm = onTestAlarm
                        )
                    },
                    dismissLabel = "Đóng",
                    onDismiss = { showAlarmPopup = false }
                )

                OutlinedButton(
                    onClick = onOpenDevicePermissionGuide,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Quyền chạy ngầm",
                        color = p.softWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }

    editingFreeAlarm?.let { target ->
        val initialDate = target.targetDate?.let {
            try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
        } ?: LocalDate.now()
        val creatingDraft = isCreatingNewFreeAlarm

        var dayInput by remember(target.id) { mutableStateOf(initialDate.dayOfMonth.toString().padStart(2, '0')) }
        var monthInput by remember(target.id) { mutableStateOf(initialDate.monthValue.toString().padStart(2, '0')) }
        var yearInput by remember(target.id) { mutableStateOf(initialDate.year.toString()) }
        var hText by remember(target.id) { mutableStateOf(target.hour.toString().padStart(2, '0')) }
        var mText by remember(target.id) { mutableStateOf(target.minute.toString().padStart(2, '0')) }
        var labelText by remember(target.id) { mutableStateOf(target.label) }

        val cancelFreeAlarmEdit = {
            editingFreeAlarm = null
            isCreatingNewFreeAlarm = false
        }

        BouncyGlassDialog(onDismissRequest = cancelFreeAlarmEdit) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Báo thức tự do", color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dayInput,
                        onValueChange = { updated -> dayInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Ngày", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = monthInput,
                        onValueChange = { updated -> monthInput = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Tháng", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = yearInput,
                        onValueChange = { updated -> yearInput = updated.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Năm", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hText,
                        onValueChange = { updated -> hText = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Giờ", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mText,
                        onValueChange = { updated -> mText = updated.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Phút", maxLines = 1, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { updated -> labelText = updated.take(50) },
                    label = { Text("Nội dung") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogActionBar(
                    primaryLabel = "Xong",
                    onPrimary = {
                        val safeYear = (yearInput.toIntOrNull() ?: initialDate.year).coerceIn(2020, 2099)
                        val maxDayOfMonth = YearMonth.of(safeYear, (monthInput.toIntOrNull() ?: initialDate.monthValue).coerceIn(1, 12)).lengthOfMonth()
                        val safeMonth = (monthInput.toIntOrNull() ?: initialDate.monthValue).coerceIn(1, 12)
                        val safeDay = (dayInput.toIntOrNull() ?: initialDate.dayOfMonth).coerceIn(1, maxDayOfMonth)
                        val finalDate = LocalDate.of(safeYear, safeMonth, safeDay)

                        val validH = (hText.toIntOrNull() ?: target.hour).coerceIn(0, 23)
                        val validM = (mText.toIntOrNull() ?: target.minute).coerceIn(0, 59)
                        val updatedItem = target.copy(
                            hour = validH,
                            minute = validM,
                            targetDate = finalDate.toString(),
                            label = labelText.trim()
                        )
                        customAlarms = if (creatingDraft) {
                            sortCustomAlarmsChronologically(customAlarms + updatedItem)
                        } else {
                            sortCustomAlarmsChronologically(
                                customAlarms.map { if (it.id == target.id) updatedItem else it }
                            )
                        }
                        editingFreeAlarm = null
                        isCreatingNewFreeAlarm = false
                    },
                    dismissLabel = "Hủy",
                    onDismiss = cancelFreeAlarmEdit
                )
            }
        }
    }

    countdownAlertPayload?.let { payload ->
        BouncyGlassDialog(onDismissRequest = { countdownAlertPayload = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = payload.title,
                    color = p.highlightYellow,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = payload.message,
                    color = p.softWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp
                )
                DialogActionBar(
                    dismissLabel = "Đóng",
                    onDismiss = { countdownAlertPayload = null }
                )
            }
        }
    }

    if (showCrewPopup) {
        BouncyGlassDialog(onDismissRequest = { showCrewPopup = false }) {
            val crewScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .softVerticalFade(
                        showTopFade = crewScroll.value > 0,
                        showBottomFade = crewScroll.value < crewScroll.maxValue,
                        topFade = UNIFORM_EDGE_FADE,
                        bottomFade = UNIFORM_EDGE_FADE
                    )
                    .verticalScroll(crewScroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Nhân sự trực ca",
                    color = p.softWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                DefaultScheduleData.ALL_KIPS.forEach { kip ->
                    var text by remember(membersMap, kip) {
                        mutableStateOf(formatNamesNewlineAfterComma(membersMap[kip].orEmpty()))
                    }
                    CompactCrewBoxWithOtherRoles(
                        boxTitle = "Kíp $kip",
                        membersValue = text,
                        onMembersChange = { updatedText ->
                            text = updatedText
                            val nextMap = membersMap.toMutableMap().apply { put(kip, updatedText) }
                            membersMap = nextMap
                        },
                        onOpenOtherRoles = { activeOtherRolesKip = kip }
                    )
                }
                DialogActionBar(
                    primaryLabel = "Lưu",
                    onPrimary = {
                        membersMap = membersMap.mapValues { (_, v) -> formatNamesNewlineAfterComma(v) }.toMutableMap()
                        onSave(buildUpdatedSettings())
                        showCrewPopup = false
                    },
                    dismissLabel = "Hủy",
                    onDismiss = { showCrewPopup = false }
                )
            }
        }
    }

    activeOtherRolesKip?.let { targetKip ->
        val normalizedKip = targetKip.trim().uppercase()
        OtherRolesSummaryDialog(
            kip = normalizedKip,
            roles = otherRolesForNowMonth[normalizedKip].orEmpty(),
            onDismiss = { activeOtherRolesKip = null }
        )
    }
}

@Composable
private fun BouncyGlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    val p = LocalGlassPalette.current
    Dialog(onDismissRequest = onDismissRequest) {
        val dialogWindowProvider = LocalView.current.parent as? DialogWindowProvider
        SideEffect {
            dialogWindowProvider?.window?.let { win ->
                win.setDimAmount(0.45f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    win.attributes = win.attributes.apply {
                        blurBehindRadius = 48
                    }
                }
            }
        }

        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        val scale by animateFloatAsState(
            targetValue = if (visible) 1f else 0.72f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "popup_scale"
        )
        val alpha by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "popup_alpha"
        )

        val frostedTint = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF101726).copy(alpha = 0.87f),
                p.reflectionPrimary.copy(alpha = 0.14f),
                Color(0xFF0B101C).copy(alpha = 0.92f)
            )
        )

        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .clip(RoundedCornerShape(26.dp))
                .background(frostedTint),
            cornerRadius = 26.dp,
            alphaBoost = 0.16f
        ) {
            Box(modifier = Modifier.padding(20.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun InfoHintButton(
    title: String,
    message: String,
    onShowInfo: (String, String) -> Unit
) {
    val p = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, p.accent.copy(alpha = 0.55f), CircleShape)
            .clickable { onShowInfo(title, message) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "i",
            color = p.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun vietnameseWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "Thứ 2"
    DayOfWeek.TUESDAY -> "Thứ 3"
    DayOfWeek.WEDNESDAY -> "Thứ 4"
    DayOfWeek.THURSDAY -> "Thứ 5"
    DayOfWeek.FRIDAY -> "Thứ 6"
    DayOfWeek.SATURDAY -> "Thứ 7"
    DayOfWeek.SUNDAY -> "Chủ nhật"
}

private fun vietnameseShortWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "T2"
    DayOfWeek.TUESDAY -> "T3"
    DayOfWeek.WEDNESDAY -> "T4"
    DayOfWeek.THURSDAY -> "T5"
    DayOfWeek.FRIDAY -> "T6"
    DayOfWeek.SATURDAY -> "T7"
    DayOfWeek.SUNDAY -> "CN"
}

private fun Modifier.softVerticalFade(
    showTopFade: Boolean = true,
    showBottomFade: Boolean = true,
    topFade: Dp = UNIFORM_EDGE_FADE,
    bottomFade: Dp = UNIFORM_EDGE_FADE
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val h = size.height
        val topPx = if (showTopFade) topFade.toPx() else 0f
        val bottomPx = if (showBottomFade) bottomFade.toPx() else 0f
        if (h > topPx + bottomPx && (topPx > 0f || bottomPx > 0f)) {
            val topStop = (topPx / h).coerceIn(0f, 0.30f)
            val bottomStop = ((h - bottomPx) / h).coerceIn(0.70f, 1f)
            val stops = buildList {
                if (topPx > 0f) {
                    add(0.0f to Color.Transparent)
                    add(topStop to Color.Black)
                } else {
                    add(0.0f to Color.Black)
                }
                if (bottomPx > 0f) {
                    add(bottomStop to Color.Black)
                    add(1.0f to Color.Transparent)
                } else {
                    add(1.0f to Color.Black)
                }
            }.toTypedArray()
            drawRect(
                brush = Brush.verticalGradient(*stops),
                blendMode = BlendMode.DstIn
            )
        }
    }
```[cite: 7, 8, 9, 10, 11]

### [FILE CŨ - DÁN ĐÈ] `app/src/main/java/com/trucca/alarm/alarm/AlarmService.kt`

```kotlin
package com.trucca.alarm.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
        private const val SNOOZE_MS = 60L * 1000L
        private const val PULSE_INTERVAL_MS = 1_100L
        private const val POPUP_REASSERT_DELAY_MS = 900L
        private val VIB_PATTERN = longArrayOf(0, 750, 150, 750)

        private val COMPANION_WATCH_PACKAGES = listOf(
            "com.huawei.health",
            "com.garmin.android.apps.connectmobile",
            "com.mi.health",
            "com.huami.watch.hmwatchmanager",
            "com.samsung.android.app.watchmanager"
        )

        fun warmUpWatchApp(context: Context): Boolean {
            val pm = context.packageManager
            for (pkg in COMPANION_WATCH_PACKAGES) {
                try {
                    pm.getPackageInfo(pkg, 0)
                    val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                        return true
                    }
                } catch (_: PackageManager.NameNotFoundException) {
                } catch (_: Exception) {
                }
            }
            return false
        }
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
    private var seq = 0

    private var countdownTargetEpochMs = 0L
    private var countdownRemainingMs = 0L
    private var countdownConfiguredLabel = ""
    private var countdownPaused = false

    private val reassertPopupTask = Runnable {
        if (sessionActive && vibActive) {
            openPopup()
        }
    }

    private val pulseTask = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            if (System.currentTimeMillis() >= endTimeMs) {
                stopAll()
                return
            }
            if (!vibActive) return

            seq++
            if (seq % 15 == 0) {
                wakeWatchAndReassertPopup()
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
        startSession()
    }

    private val napTickTask = object : Runnable {
        override fun run() {
            if (countdownPaused || countdownTargetEpochMs <= 0L) return
            val nextRemaining = (countdownTargetEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
            countdownRemainingMs = nextRemaining
            if (nextRemaining <= 0L) {
                completeCountdownSession()
            } else {
                val nextDelay = minOf(1_000L, nextRemaining)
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
                    val nowMs = System.currentTimeMillis()
                    val targetEpoch = nowMs + countdownRemainingMs
                    countdownTargetEpochMs = targetEpoch
                    val repo = ScheduleRepository(this)
                    repo.saveSettings(repo.getSettings().copy(napCountdownEndEpochMs = targetEpoch))
                    updateFgNotif("Đang đếm ngược")
                    handler.removeCallbacks(napTickTask)
                    handler.removeCallbacks(napFinishTask)
                    handler.postDelayed(napTickTask, minOf(1_000L, countdownRemainingMs))
                    handler.postDelayed(napFinishTask, countdownRemainingMs)
                }
            }
            ACTION_STOP_NAP_TIMER -> {
                countdownPaused = false
                countdownTargetEpochMs = 0L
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
                    warmUpWatchApp(this)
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
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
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
        handler.postDelayed({ warmUpWatchApp(this) }, 300L)
        handler.postDelayed(napTickTask, minOf(1_000L, delayMs))
        handler.postDelayed(napFinishTask, delayMs)
    }

    private fun startSession() {
        clearTimers()
        releaseWakeLocks()
        val now = System.currentTimeMillis()
        endTimeMs = now + WINDOW_MS
        sessionActive = true
        vibActive = true
        seq = 1

        acquireWakeLocks()
        ensureForegroundImmediately("Đang rung")
        handler.postDelayed(expireTask, WINDOW_MS)
        vibrateNow()
        openPopup()
        wakeWatchAndReassertPopup()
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
        releaseWakeLocks()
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
        countdownTargetEpochMs = 0L
        countdownRemainingMs = 0L
        clearTimers()
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLocks()
        sendBroadcast(Intent(WakePopupActivity.ACTION_CLOSE_POPUP).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun wakeWatchAndReassertPopup() {
        val launched = warmUpWatchApp(this)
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

    private fun vibrateNow() {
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

    private fun pushWatchPulse(n: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(PULSE_ID)

        val openPopupPi = createOpenPopupPendingIntent(7000 + (n % 100))
        val cancelPi = PendingIntent.getService(
            this,
            9000 + (n % 100),
            Intent(this, AlarmService::class.java).apply { action = ACTION_CANCEL_1H },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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
        val cancelPi = PendingIntent.getService(
            this,
            999,
            Intent(this, AlarmService::class.java).apply { action = ACTION_CANCEL_1H },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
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
        handler.removeCallbacks(pulseTask)
        handler.removeCallbacks(resumeTask)
        handler.removeCallbacks(expireTask)
        handler.removeCallbacks(napTickTask)
        handler.removeCallbacks(napFinishTask)
        handler.removeCallbacks(reassertPopupTask)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val watchCh = NotificationChannel(
                CHANNEL_ID,
                "Báo thức • Đồng hồ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Đẩy nhịp rung 1,1 giây sang đồng hồ thông minh"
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
        sessionActive = false
        vibActive = false
        countdownPaused = false
        countdownTargetEpochMs = 0L
        countdownRemainingMs = 0L
        clearTimers()
        vibrator?.cancel()
        cancelPulseNotif()
        releaseWakeLocks()
        super.onDestroy()
    }
}
```[cite: 7, 8, 9, 10, 11]

### Bước tiếp theo
1. Dán đè **`MainScreen.kt`** và **`AlarmService.kt`** lên GitHub Web rồi bấm **Commit changes**.
2. Chờ **Actions** build xong, tải APK về cài đè và kiểm tra các loại báo thức + đồng hồ.
