package com.trucca.alarm.ui

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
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
import com.trucca.alarm.parser.OfficeScheduleParser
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
    onStartNapCountdown: (Int) -> Unit = {},
    onCancelNapCountdown: () -> Unit = {},
    onOpenDevicePermissionGuide: () -> Unit = {}
) {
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

    LiquidGlassBackdrop {
        WeatherAtmosphereOverlay(weather = weatherInfo)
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(infoTitle, color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(infoBody, color = p.mutedText, fontSize = 14.sp, lineHeight = 20.sp)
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
                            fontSize = 12.sp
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
            .border(1.2.dp, rimBorder, shape)
            .padding(20.dp)
    ) {
        if (activeShift != null) {
            val range = settings.shiftTimeConfig.formattedRange(activeShift.shiftType)
            val remainingText = ScheduleRepository.formatCountdown(activeShift.remainingSeconds)
            val progress = 1f - (activeShift.remainingSeconds.toFloat() / activeShift.totalSeconds.toFloat())
            val isMyKip = activeShift.kip.equals(effectiveKip, ignoreCase = true)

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
                            color = Color.White.copy(alpha = 0.78f),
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
                    fontSize = 16.sp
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
                    text = OfficeScheduleParser.normalizeMemberNamesString(activeShift.membersText)
                        .ifBlank { "Chưa cập nhật nhân sự Kíp ${activeShift.kip}" },
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 15.sp,
                    lineHeight = 21.sp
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
                    fontWeight = FontWeight.Bold
                )
            } else if (nextShift != null) {
                Text(
                    text = "Còn ${ScheduleRepository.formatCountdown(nextShift.secondsUntilStart)}",
                    color = p.highlightYellow,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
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
                        fontWeight = FontWeight.Medium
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
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun CalendarTab(
    repo: ScheduleRepository,
    settings: AppSettings,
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
    onKeepRecentTwoMonths: () -> Unit
) {
    val p = LocalGlassPalette.current
    val today = LocalDate.now()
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
    var editingDay by remember { mutableStateOf<DaySchedule?>(null) }
    var swapTargetDay by remember { mutableStateOf<LocalDate?>(null) }
    var showSwapDialog by remember { mutableStateOf(false) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 0.dp)
    ) {
        // Mục 1 & 2: Thu gọn cụm chọn Kíp & xóa/giữ tháng vào pop-up Đổi ca, bỏ chữ cứng tháng/năm
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Tháng trước", tint = p.softWhite)
            }
            Text(
                text = "Tháng ${currentMonth.monthValue} / ${currentMonth.year}",
                color = p.softWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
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
                    message = "Chạm vào từng ngày để sửa ca và xem nhân sự. Bấm Đổi ca để đổi ca, chọn Kíp của tháng hoặc dọn bộ nhớ lịch tháng.",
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

        if (kipConflicts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEF4444).copy(alpha = 0.22f))
                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cảnh báo nghỉ dưới 12h (tối thiểu 2 ca):",
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    kipConflicts.take(3).forEach { c ->
                        Text(
                            text = "• ${c.summary()}",
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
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
                    val isToday = date == LocalDate.now()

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
                                // Mục 4: Bỏ ký hiệu * sau số ngày trên bảng Lịch tháng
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
                                modifier = Modifier.weight(1f)
                            )
                            ShiftCellBadge(
                                kip = sched.afternoonKip,
                                isHighlighted = sched.afternoonKip == monthKip,
                                isConflict = (date.toString() to ShiftType.AFTERNOON) in conflictCells,
                                modifier = Modifier.weight(1f)
                            )
                            ShiftCellBadge(
                                kip = sched.nightKip,
                                isHighlighted = sched.nightKip == monthKip,
                                isConflict = (date.toString() to ShiftType.NIGHT) in conflictCells,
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
            }
        )
    }

    if (showSwapDialog) {
        val swapSettings = settings.copy(kipMembers = monthMembersMap, selectedKip = monthKip)
        ShiftSwapDialog(
            repo = repo,
            settings = swapSettings,
            currentMonth = currentMonth,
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
    modifier: Modifier
) {
    val p = LocalGlassPalette.current
    val bgColor = when {
        isConflict -> Color(0xFFEF4444).copy(alpha = 0.35f)
        isHighlighted -> p.highlightYellow
        else -> Color.White.copy(alpha = 0.09f)
    }
    val txtColor = when {
        isConflict -> Color(0xFFFECACA)
        isHighlighted -> Color(0xFF0F172A)
        else -> p.softWhite
    }
    Box(modifier = modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(bgColor)
                .then(
                    if (isConflict) Modifier.border(1.4.dp, Color(0xFFEF4444), RoundedCornerShape(9.dp))
                    else Modifier
                )
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isConflict) "$kip!" else kip,
                color = txtColor,
                fontWeight = if (isHighlighted || isConflict) FontWeight.ExtraBold else FontWeight.Medium,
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
private fun OtherRolesDialog(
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Nhân sự khác • Kíp $cleanKip",
                color = p.softWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (roles.isEmpty()) {
                Text(
                    text = "Chưa có dữ liệu chức danh khác cho Kíp $cleanKip từ file đã nhập.",
                    color = p.mutedText,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            } else {
                roles.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = entry.roleTitle,
                            color = p.highlightYellow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = OfficeScheduleParser.normalizeMemberNamesString(entry.membersText),
                            color = p.softWhite,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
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
private fun ShiftAssignmentRow(
    kipValue: String,
    onKipChange: (String) -> Unit,
    kipLabel: String,
    membersValue: String,
    onMembersChange: (String) -> Unit,
    membersLabel: String,
    onOpenOtherRoles: () -> Unit
) {
    val p = LocalGlassPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Mục 7: Thu nhỏ ô "Kíp ca..." (chứa 1 ký tự mã Kíp)
        OutlinedTextField(
            value = kipValue,
            onValueChange = { raw ->
                val cleaned = raw.uppercase().filter { it.isLetter() }.take(1)
                onKipChange(cleaned)
            },
            label = { Text(kipLabel, maxLines = 1, fontSize = 11.sp) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier.width(86.dp)
        )

        // Mục 7: Nới rộng ô "Người đi ca..." + nút "Nhân Sự Khác" góc dưới bên phải
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = membersValue,
                onValueChange = onMembersChange,
                label = { Text(membersLabel, maxLines = 1, fontSize = 11.sp) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.accent.copy(alpha = 0.22f))
                        .border(1.dp, p.accent.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenOtherRoles)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Nhân Sự Khác",
                        color = p.softWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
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
    onSave: (DaySchedule) -> Unit
) {
    fun defaultMembersFor(kip: String): String =
        OfficeScheduleParser.normalizeMemberNamesString(
            settings.kipMembers[kip.trim().uppercase()].orEmpty()
        )

    var morning by remember(day) { mutableStateOf(day.morningKip) }
    var afternoon by remember(day) { mutableStateOf(day.afternoonKip) }
    var night by remember(day) { mutableStateOf(day.nightKip) }
    var morningMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            OfficeScheduleParser.normalizeMemberNamesString(
                day.morningMembers.ifBlank { defaultMembersFor(day.morningKip) }
            )
        )
    }
    var afternoonMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            OfficeScheduleParser.normalizeMemberNamesString(
                day.afternoonMembers.ifBlank { defaultMembersFor(day.afternoonKip) }
            )
        )
    }
    var nightMembers by remember(day, settings.kipMembers) {
        mutableStateOf(
            OfficeScheduleParser.normalizeMemberNamesString(
                day.nightMembers.ifBlank { defaultMembersFor(day.nightKip) }
            )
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
                    message = "Ô Kíp thu gọn cho 1 ký tự, ô nhân sự mở rộng và có nút Nhân Sự Khác ở góc dưới bên phải để xem các chức danh khác của Kíp đó.",
                    onShowInfo = onShowInfo
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Sáng",
                zoneTint = Color(0xFF10B981),
                borderTint = Color(0xFF34D399)
            ) {
                ShiftAssignmentRow(
                    kipValue = morning,
                    onKipChange = { newKip ->
                        morning = newKip
                        if (newKip in settings.kipMembers) {
                            morningMembers = defaultMembersFor(newKip)
                        }
                    },
                    kipLabel = "Kíp",
                    membersValue = morningMembers,
                    onMembersChange = { morningMembers = it },
                    membersLabel = "Người đi ca",
                    onOpenOtherRoles = { activeOtherRolesKip = morning.ifBlank { settings.selectedKip } }
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Chiều",
                zoneTint = Color(0xFFF59E0B),
                borderTint = Color(0xFFFBBF24)
            ) {
                ShiftAssignmentRow(
                    kipValue = afternoon,
                    onKipChange = { newKip ->
                        afternoon = newKip
                        if (newKip in settings.kipMembers) {
                            afternoonMembers = defaultMembersFor(newKip)
                        }
                    },
                    kipLabel = "Kíp",
                    membersValue = afternoonMembers,
                    onMembersChange = { afternoonMembers = it },
                    membersLabel = "Người đi ca",
                    onOpenOtherRoles = { activeOtherRolesKip = afternoon.ifBlank { settings.selectedKip } }
                )
            }

            ShiftZoneCard(
                zoneTitle = "Ca Khuya",
                zoneTint = Color(0xFF6366F1),
                borderTint = Color(0xFF818CF8)
            ) {
                ShiftAssignmentRow(
                    kipValue = night,
                    onKipChange = { newKip ->
                        night = newKip
                        if (newKip in settings.kipMembers) {
                            nightMembers = defaultMembersFor(newKip)
                        }
                    },
                    kipLabel = "Kíp",
                    membersValue = nightMembers,
                    onMembersChange = { nightMembers = it },
                    membersLabel = "Người đi ca",
                    onOpenOtherRoles = { activeOtherRolesKip = night.ifBlank { settings.selectedKip } }
                )
            }

            DialogActionBar(
                primaryLabel = "Lưu",
                onPrimary = {
                    val mKip = morning.trim().ifEmpty { "-" }
                    val aKip = afternoon.trim().ifEmpty { "-" }
                    val nKip = night.trim().ifEmpty { "-" }
                    val mMem = OfficeScheduleParser.normalizeMemberNamesString(morningMembers)
                    val aMem = OfficeScheduleParser.normalizeMemberNamesString(afternoonMembers)
                    val nMem = OfficeScheduleParser.normalizeMemberNamesString(nightMembers)
                    onSave(
                        day.copy(
                            morningKip = mKip,
                            afternoonKip = aKip,
                            nightKip = nKip,
                            morningMembers = if (mMem == defaultMembersFor(mKip)) "" else mMem,
                            afternoonMembers = if (aMem == defaultMembersFor(aKip)) "" else aMem,
                            nightMembers = if (nMem == defaultMembersFor(nKip)) "" else nMem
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
        OtherRolesDialog(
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
    currentMonth: YearMonth,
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

    var selectedIdx by remember {
        val idx = myShiftOptions.indexOfFirst { !it.first.isBefore(initialDate) }.coerceAtLeast(0)
        mutableIntStateOf(idx)
    }
    val selectedTarget = myShiftOptions.getOrNull(selectedIdx)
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

    var manualPayDate by remember { mutableStateOf((selectedTarget?.first ?: initialDate).plusDays(2).toString()) }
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

            // Mục 1: Chọn Kíp tháng đang xem chuyển vào pop-up Đổi ca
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

            // Mục 1 & 9: Dọn lịch tháng chuyển vào pop-up Đổi ca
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

            if (selectedTarget != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (selectedIdx > 0) selectedIdx-- },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = p.softWhite)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Ca muốn nghỉ", color = p.mutedText, fontSize = 10.sp)
                        Text(
                            text = "${selectedTarget.second.displayName} • ${selectedTarget.first.format(dateFmt)}",
                            color = p.highlightYellow,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { if (selectedIdx < myShiftOptions.lastIndex) selectedIdx++ },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = p.softWhite)
                    }
                }
            } else {
                Text("Không tìm thấy ca trực nào quanh ngày này.", color = p.mutedText, fontSize = 13.sp)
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
                                "Kíp $k: ${settings.kipMembers[k].orEmpty()}"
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
                    onValueChange = { manualPayDate = it.take(10) },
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
                        onValueChange = { patternName = it.take(30) },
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
                    message = "Đọc file PDF, Word, Excel, CSV và ảnh chụp màn hình (OCR), tự bóc tách lịch trực, nhân sự Kíp và các chức danh khác.",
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
                            fontSize = 16.sp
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
                            message = "Hỗ trợ PDF, Word (.docx), Excel (.xlsx), CSV. Tự động tách bảng phân ca, nhân sự Kíp và các chức danh khác.",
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
                            message = "Nhận diện chữ từ ảnh hoặc ảnh chụp màn hình bảng phân ca (kể cả ảnh chụp cắt một phần bảng).",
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
    onStartNapCountdown: (Int) -> Unit,
    onCancelNapCountdown: () -> Unit,
    onOpenDevicePermissionGuide: () -> Unit
) {
    val p = LocalGlassPalette.current
    val nowMonth = YearMonth.now()
    val monthMembers = remember(settings, nowMonth) {
        settings.effectiveKipMembersForMonth(nowMonth).mapValues { (_, v) ->
            OfficeScheduleParser.normalizeMemberNamesString(v)
        }.toMutableMap()
    }
    val otherRolesForNowMonth = remember(settings, nowMonth) {
        settings.monthlyOtherRolesByKip[settings.monthKey(nowMonth)].orEmpty()
    }

    var alarmEnabled by remember(settings) { mutableStateOf(settings.alarmEnabled) }
    var morningBefore by remember(settings) { mutableStateOf(settings.morningAlarmBeforeMin.toString()) }
    var afternoonBefore by remember(settings) { mutableStateOf(settings.afternoonAlarmBeforeMin.toString()) }
    var nightBefore by remember(settings) { mutableStateOf(settings.nightAlarmBeforeMin.toString()) }
    var napMinutesInput by remember(settings) { mutableStateOf(settings.napCountdownMinutes.coerceIn(1, 180).toString()) }
    var membersMap by remember(monthMembers) { mutableStateOf(monthMembers) }
    var selectedTheme by remember(settings) { mutableStateOf(settings.resolvedTheme()) }
    var autoRandomTheme by remember(settings) { mutableStateOf(settings.autoRandomThemeEnabled) }

    var showThemePopup by remember { mutableStateOf(false) }
    var showAlarmPopup by remember { mutableStateOf(false) }
    var showWatchPopup by remember { mutableStateOf(false) }
    var showCrewPopup by remember { mutableStateOf(false) }
    var activeOtherRolesKip by remember { mutableStateOf<String?>(null) }

    var customAlarms by remember(settings) { mutableStateOf(settings.customAlarms) }
    var editingFreeAlarm by remember { mutableStateOf<CustomAlarmItem?>(null) }

    var remainingNapSec by remember(settings.napCountdownEndEpochMs) {
        val remMs = (settings.napCountdownEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
        mutableStateOf(remMs / 1000L)
    }
    LaunchedEffect(settings.napCountdownEndEpochMs) {
        while (settings.napCountdownEndEpochMs > 0L) {
            val remSec = ((settings.napCountdownEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)) / 1000L
            remainingNapSec = remSec
            if (remSec <= 0L) break
            delay(1000L)
        }
        if (settings.napCountdownEndEpochMs <= 0L) remainingNapSec = 0L
    }

    fun buildUpdatedSettings(
        themeOverride: GlassThemeId = selectedTheme,
        autoRandomOverride: Boolean = autoRandomTheme,
        alarmsOverride: List<CustomAlarmItem> = customAlarms,
        napMinOverride: Int = napMinutesInput.toIntOrNull()?.coerceIn(1, 180) ?: settings.napCountdownMinutes
    ): AppSettings {
        val currentKey = settings.monthKey(nowMonth)
        val normalizedMembers = membersMap.mapValues { (_, v) ->
            OfficeScheduleParser.normalizeMemberNamesString(v)
        }
        val updatedMonthlyMembers = settings.monthlyKipMembers.toMutableMap().apply {
            put(currentKey, normalizedMembers)
        }
        return settings.copy(
            themeId = themeOverride.name,
            autoRandomThemeEnabled = autoRandomOverride,
            alarmEnabled = alarmEnabled,
            watchSyncEnabled = true,
            watchAutoCallEnabled = false,
            morningAlarmBeforeMin = morningBefore.toIntOrNull() ?: 60,
            afternoonAlarmBeforeMin = afternoonBefore.toIntOrNull() ?: 60,
            nightAlarmBeforeMin = nightBefore.toIntOrNull() ?: 60,
            napCountdownMinutes = napMinOverride,
            customAlarms = alarmsOverride,
            kipMembers = normalizedMembers,
            monthlyKipMembers = updatedMonthlyMembers
        )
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
                    message = "Chạm từng thẻ để mở cài đặt. Thiết bị: ${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} (Android ${Build.VERSION.RELEASE}).",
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
                        message = "Chọn tông ánh sáng phản chiếu cho giao diện kính trong suốt hoặc bật tự động đổi màu mỗi 1 phút.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }

        // Mục 5, 6, 10: Rút gọn nhãn "Báo thức", bỏ nút gạt Switch trên thẻ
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Báo thức", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        val napTag = if (remainingNapSec > 0L) {
                            " • %02d:%02d".format(remainingNapSec / 60, remainingNapSec % 60)
                        } else ""
                        Text(
                            text = "Sáng ${settings.morningAlarmBeforeMin}p • Chiều ${settings.afternoonAlarmBeforeMin}p • Khuya ${settings.nightAlarmBeforeMin}p$napTag ▾",
                            color = p.mutedText,
                            fontSize = 13.sp
                        )
                    }
                    InfoHintButton(
                        title = "Báo thức",
                        message = "Cài đặt số phút báo trước từng ca, đếm ngược ngủ thêm và báo thức tự do theo ngày/giờ.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }

        // Mục 5, 6, 10: Rút gọn nhãn "Rung đồng hồ", bỏ nút gạt Switch
        item {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showWatchPopup = true },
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
                        Text("Rung đồng hồ", color = p.softWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Đang bật ▾",
                            color = p.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    InfoHintButton(
                        title = "Rung đồng hồ",
                        message = "Luôn đẩy thông báo rung sang đồng hồ thông minh (Huawei Watch GT 6 Pro, Garmin, Xiaomi, Samsung...). Có thể thử rung hoặc mở quyền chạy ngầm của máy.",
                        onShowInfo = onShowInfo
                    )
                }
            }
        }

        // Mục 2, 6, 10: Rút gọn nhãn "Nhân sự trực ca", bỏ chữ cứng tháng/năm và "mặc định"
        item {
            val currentCrew = membersMap[settings.selectedKip].orEmpty()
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
                        message = "Cập nhật tự động theo file lịch từng tháng. Chạm để xem hoặc sửa nhân sự và chức danh khác.",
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
                // Mục 6 & 10: Tiêu đề rút gọn "Báo thức" + nút "i"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Báo thức",
                        color = p.softWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (alarmEnabled) p.accent.copy(alpha = 0.25f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    1.dp,
                                    if (alarmEnabled) p.accent else Color.White.copy(alpha = 0.22f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { alarmEnabled = !alarmEnabled }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (alarmEnabled) "Bật" else "Tắt",
                                color = p.softWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        InfoHintButton(
                            title = "Báo thức",
                            message = "Đặt số phút báo trước từng ca, đếm ngược ngủ thêm và báo thức tự do theo ngày/giờ (dùng nhắc ngày đi làm hành chính bù công).",
                            onShowInfo = onShowInfo
                        )
                    }
                }

                OutlinedTextField(
                    value = morningBefore,
                    onValueChange = { morningBefore = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Ca Sáng • báo trước") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = afternoonBefore,
                    onValueChange = { afternoonBefore = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Ca Chiều • báo trước") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nightBefore,
                    onValueChange = { nightBefore = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Ca Khuya • báo trước") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Mục 10: Nhãn rút gọn "Ngủ thêm"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (remainingNapSec > 0L) {
                            "Ngủ thêm • %02d:%02d".format(remainingNapSec / 60, remainingNapSec % 60)
                        } else {
                            "Ngủ thêm"
                        },
                        color = p.highlightYellow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = napMinutesInput,
                            onValueChange = { napMinutesInput = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Phút") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.highlightYellow.copy(alpha = 0.24f))
                                .border(1.dp, p.highlightYellow, RoundedCornerShape(12.dp))
                                .clickable {
                                    val mins = napMinutesInput.toIntOrNull()?.coerceIn(1, 180) ?: 15
                                    napMinutesInput = mins.toString()
                                    onSave(buildUpdatedSettings(napMinOverride = mins))
                                    showAlarmPopup = false
                                    onStartNapCountdown(mins)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Bắt đầu",
                                color = p.highlightYellow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (remainingNapSec > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.24f))
                                    .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(12.dp))
                                    .clickable { onCancelNapCountdown() }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text("Hủy", color = Color(0xFFFCA5A5), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Mục 10: Báo thức tự do — thẻ 2 hàng (hàng trên: ngày + giờ; hàng dưới: nội dung tô đậm)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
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
                            color = p.softWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.accent.copy(alpha = 0.24f))
                                .border(1.dp, p.accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable {
                                    val newItem = CustomAlarmItem(
                                        id = UUID.randomUUID().toString(),
                                        hour = 6,
                                        minute = 0,
                                        label = "",
                                        targetDate = LocalDate.now().toString(),
                                        repeatDaily = false,
                                        enabled = true
                                    )
                                    customAlarms = customAlarms + newItem
                                    editingFreeAlarm = newItem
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
                                    .clickable { editingFreeAlarm = item },
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Hàng trên: ngày tháng năm cùng giờ
                                Text(
                                    text = topDateTimeText,
                                    color = p.highlightYellow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                // Hàng dưới: nội dung ngắn gọn tô đậm (mặc định trống nếu chưa nhập)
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
                                        customAlarms = customAlarms.filterNot { it.id == item.id }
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
                        onTestAlarm()
                    },
                    dismissLabel = "Đóng",
                    onDismiss = { showAlarmPopup = false }
                )
            }
        }
    }

    // Mục 10: Pop-up chỉnh báo thức tự do — chọn ngày + giờ + phút + ô nội dung để trống mặc định
    editingFreeAlarm?.let { target ->
        val initialDate = target.targetDate?.let {
            try { LocalDate.parse(it) } catch (_: Exception) { LocalDate.now() }
        } ?: LocalDate.now()

        var pickedDate by remember(target.id) { mutableStateOf(initialDate) }
        var hText by remember(target.id) { mutableStateOf(target.hour.toString().padStart(2, '0')) }
        var mText by remember(target.id) { mutableStateOf(target.minute.toString().padStart(2, '0')) }
        var labelText by remember(target.id) { mutableStateOf(target.label) }
        val pickerDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        BouncyGlassDialog(onDismissRequest = { editingFreeAlarm = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Báo thức tự do", color = p.softWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { pickedDate = pickedDate.minusDays(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = p.softWhite)
                    }
                    Text(
                        text = pickedDate.format(pickerDateFmt),
                        color = p.highlightYellow,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { pickedDate = pickedDate.plusDays(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = p.softWhite)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hText,
                        onValueChange = { hText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Giờ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mText,
                        onValueChange = { mText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Phút") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it.take(50) },
                    label = { Text("Nội dung") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogActionBar(
                    primaryLabel = "Xong",
                    onPrimary = {
                        val validH = (hText.toIntOrNull() ?: target.hour).coerceIn(0, 23)
                        val validM = (mText.toIntOrNull() ?: target.minute).coerceIn(0, 59)
                        val updatedItem = target.copy(
                            hour = validH,
                            minute = validM,
                            targetDate = pickedDate.toString(),
                            label = labelText.trim()
                        )
                        customAlarms = customAlarms.map { if (it.id == target.id) updatedItem else it }
                        editingFreeAlarm = null
                    },
                    dismissLabel = "Hủy",
                    onDismiss = { editingFreeAlarm = null }
                )
            }
        }
    }

    // Mục 5, 8, 9, 10: Luôn bật đẩy rung đồng hồ, xóa nút/tùy chọn tắt, rút gọn tiêu đề
    if (showWatchPopup) {
        BouncyGlassDialog(onDismissRequest = { showWatchPopup = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rung đồng hồ",
                        color = p.softWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    InfoHintButton(
                        title = "Rung đồng hồ",
                        message = "Tính năng đẩy rung đồng hồ luôn bật để bảo đảm an toàn báo thức. Có thể mở Quyền chạy ngầm theo hãng ${Build.MANUFACTURER}.",
                        onShowInfo = onShowInfo
                    )
                }

                OutlinedButton(
                    onClick = onOpenDevicePermissionGuide,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Quyền chạy ngầm",
                        color = p.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                DialogActionBar(
                    primaryLabel = "Thử rung",
                    onPrimary = {
                        onSave(buildUpdatedSettings())
                        showWatchPopup = false
                        onTestWatchNotification()
                    },
                    dismissLabel = "Đóng",
                    onDismiss = {
                        onSave(buildUpdatedSettings())
                        showWatchPopup = false
                    }
                )
            }
        }
    }

    // Mục 2, 3, 6, 7, 10: Nhân sự trực ca (bỏ chữ cứng tháng/năm & "mặc định", chuẩn hóa dấu phẩy, nút Nhân Sự Khác)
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
                        mutableStateOf(OfficeScheduleParser.normalizeMemberNamesString(membersMap[kip].orEmpty()))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it
                                val nextMap = membersMap.toMutableMap().apply { put(kip, it) }
                                membersMap = nextMap
                            },
                            label = { Text("Kíp $kip") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.accent.copy(alpha = 0.22f))
                                    .border(1.dp, p.accent.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                    .clickable { activeOtherRolesKip = kip }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Nhân Sự Khác",
                                    color = p.softWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                DialogActionBar(
                    primaryLabel = "Lưu",
                    onPrimary = {
                        membersMap = membersMap.mapValues { (_, v) ->
                            OfficeScheduleParser.normalizeMemberNamesString(v)
                        }.toMutableMap()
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
        OtherRolesDialog(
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
