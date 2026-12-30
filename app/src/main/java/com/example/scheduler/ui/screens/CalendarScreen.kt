package com.example.scheduler.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scheduler.R
import com.example.scheduler.data.model.AppDestination
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.ClassMapping
import com.example.scheduler.data.model.EventWindowStatus
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.data.model.tintColor
import com.example.scheduler.ui.SchedulERUiState
import com.example.scheduler.ui.components.EventRowCard
import com.example.scheduler.ui.components.NoteBanner
import com.example.scheduler.ui.components.SoftButton
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.ColorBlue
import com.example.scheduler.ui.theme.ColorOrange
import com.example.scheduler.ui.theme.ColorPurple
import com.example.scheduler.ui.theme.ColorRed
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.InkTertiary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.TodayRed
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@Composable
fun CalendarScreen(
    state: SchedulERUiState,
    onNavigate: (AppDestination) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onJumpToYearMonth: (Int, Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onToggleCategory: (String) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenAddEvent: (String?) -> Unit,
    onOpenBulkDelete: () -> Unit,
    onOpenEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var lastMonthDir by remember { mutableIntStateOf(1) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundWhite)
    ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 1120.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Month title + Profile avatar & Report icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val monthName = state.viewMonth.atDay(1).format(SchedulERFormat.monthOnly)
                val yearText = state.viewMonth.year.toString()
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = InkPrimary, fontWeight = FontWeight.Bold)) {
                            append("$monthName ")
                        }
                        withStyle(SpanStyle(color = InkSecondary, fontWeight = FontWeight.Normal)) {
                            append(yearText)
                        }
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.session != null) {
                        IconButton(
                            onClick = onOpenMonthlyReport,
                            modifier = Modifier.testTag("monthly_report_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = BackgroundWhite,
                                border = BorderStroke(1.dp, LineGray),
                                shadowElevation = 1.dp,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Assessment,
                                        contentDescription = stringResource(R.string.cd_monthly_report),
                                        tint = AccentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("profile_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(state.session.avatarColor)
                                    .border(2.dp, BackgroundWhite, CircleShape)
                            ) {
                                Text(
                                    text = state.session.initial,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = BackgroundWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    } else {
                        SoftButton(
                            text = stringResource(R.string.action_sign_in),
                            onClick = onOpenAuth,
                            modifier = Modifier.testTag("sign_in_button")
                        )
                    }
                }
            }

            // Section navigation & month controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoftButton(
                    text = stringResource(R.string.nav_notice_board),
                    onClick = { onNavigate(AppDestination.NoticeBoard) },
                    modifier = Modifier.testTag("notice_board_nav_button")
                )
                SoftButton(
                    text = stringResource(R.string.nav_timetable),
                    onClick = { onNavigate(AppDestination.Timetable) },
                    modifier = Modifier.testTag("timetable_nav_button")
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FillGray,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clickable {
                            lastMonthDir = -1
                            onPrevMonth()
                        }
                        .testTag("prev_month_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_prev_month),
                            tint = AccentBlue
                        )
                    }
                }
                SoftButton(
                    text = stringResource(R.string.action_today),
                    onClick = onToday,
                    modifier = Modifier.testTag("today_button")
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FillGray,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clickable {
                            lastMonthDir = 1
                            onNextMonth()
                        }
                        .testTag("next_month_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_month),
                            tint = AccentBlue
                        )
                    }
                }
            }

            // Admin actions
            if (state.isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SoftButton(
                        text = stringResource(R.string.action_add_event),
                        onClick = { onOpenAddEvent(state.selectedDate) },
                        primary = true,
                        modifier = Modifier.testTag("add_event_button")
                    )
                    SoftButton(
                        text = stringResource(R.string.action_bulk_delete),
                        onClick = onOpenBulkDelete,
                        danger = true,
                        modifier = Modifier.testTag("bulk_delete_button")
                    )
                }
            }

            // Jump to Year / Month
            CalendarJumpRow(
                currentMonth = state.viewMonth,
                onJump = onJumpToYearMonth
            )

            // Status banners
            val infoText = when {
                state.session == null -> stringResource(R.string.label_signed_out_calendar)
                state.activeClass != null -> {
                    val role = if (state.isAdmin) "administrator access" else "read-only student access"
                    "${ClassMapping.classLabel(state.activeClass)} calendar — $role."
                }
                else -> "This account is not assigned to a supported class."
            }
            NoteBanner(text = infoText)

            if (state.isAdmin && (state.commonFreeLastHourDays != null || state.commonFreeLastHourError != null)) {
                val msg = if (state.commonFreeLastHourError != null) {
                    "Could not check common free last-hour days: ${state.commonFreeLastHourError}"
                } else {
                    val days = state.commonFreeLastHourDays.orEmpty()
                        .mapNotNull { ClassMapping.timetableShortDays.getOrNull(it) }
                    "Common free last-hour days (Period 6 or 7): ${if (days.isNotEmpty()) days.joinToString(", ") else "None"}"
                }
                NoteBanner(text = msg)
            }

            if (state.calendarBannerNote.isNotBlank()) {
                NoteBanner(text = state.calendarBannerNote)
            }

            // Main content: adaptive side-by-side on wide screens, stacked on phones
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MonthGridSection(
                            state = state,
                            isWide = true,
                            direction = lastMonthDir,
                            onSwipeMonth = { dir ->
                                lastMonthDir = dir
                                if (dir < 0) onPrevMonth() else onNextMonth()
                            },
                            onSelectDate = onSelectDate,
                            onToggleCategory = onToggleCategory,
                            onOpenEvent = onOpenEvent
                        )
                    }
                    Column(modifier = Modifier.widthIn(min = 300.dp, max = 340.dp)) {
                        SidePanelSection(
                            state = state,
                            onOpenEvent = onOpenEvent,
                            onAddToSelected = { onOpenAddEvent(state.selectedDate) }
                        )
                    }
                }
            } else {
                MonthGridSection(
                    state = state,
                    isWide = false,
                    direction = lastMonthDir,
                    onSwipeMonth = { dir ->
                        lastMonthDir = dir
                        if (dir < 0) onPrevMonth() else onNextMonth()
                    },
                    onSelectDate = onSelectDate,
                    onToggleCategory = onToggleCategory,
                    onOpenEvent = onOpenEvent
                )
                Spacer(modifier = Modifier.height(12.dp))
                SidePanelSection(
                    state = state,
                    onOpenEvent = onOpenEvent,
                    onAddToSelected = { onOpenAddEvent(state.selectedDate) }
                )
            }

            // Registered users footer
            val counterText = when {
                state.registeredUserCount != null -> {
                    val c = state.registeredUserCount
                    val noun = if (c == 1) "registered user" else "registered users"
                    "${String.format(Locale.getDefault(), "%,d", c)} $noun"
                }
                state.registeredUserError -> "Registered-user count unavailable"
                else -> "Loading registered users…"
            }
            Text(
                text = counterText,
                style = MaterialTheme.typography.labelSmall.copy(color = InkTertiary),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun CalendarJumpRow(
    currentMonth: YearMonth,
    onJump: (Int, Int) -> Unit
) {
    val thisYear = remember { YearMonth.now().year }
    val years = remember(thisYear) { (thisYear - 10..thisYear + 10).toList() }
    val months = remember {
        (1..12).map { m -> m to LocalDate.of(2020, m, 1).format(SchedulERFormat.monthOnly) }
    }
    var selectedYear by remember(currentMonth.year) { mutableIntStateOf(currentMonth.year) }
    var selectedMonth by remember(currentMonth.monthValue) { mutableIntStateOf(currentMonth.monthValue) }
    var yearExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Text(
            text = "Go to",
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
        )
        Box {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = FillGray,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { yearExpanded = true }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
            DropdownMenu(expanded = yearExpanded, onDismissRequest = { yearExpanded = false }) {
                years.forEach { y ->
                    DropdownMenuItem(
                        text = { Text(y.toString()) },
                        onClick = {
                            selectedYear = y
                            yearExpanded = false
                        }
                    )
                }
            }
        }
        Box {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = FillGray,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { monthExpanded = true }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = months.firstOrNull { it.first == selectedMonth }?.second ?: "Jan",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
            DropdownMenu(expanded = monthExpanded, onDismissRequest = { monthExpanded = false }) {
                months.forEach { (num, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            selectedMonth = num
                            monthExpanded = false
                        }
                    )
                }
            }
        }
        SoftButton(
            text = "Go",
            onClick = { onJump(selectedYear, selectedMonth) },
            modifier = Modifier.testTag("jump_go_button")
        )
    }
}

@Composable
private fun MonthGridSection(
    state: SchedulERUiState,
    isWide: Boolean,
    direction: Int,
    onSwipeMonth: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onToggleCategory: (String) -> Unit,
    onOpenEvent: (CalendarEvent) -> Unit
) {
    val dowLabels = remember { listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat") }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Day of week header
        Row(modifier = Modifier.fillMaxWidth()) {
            dowLabels.forEach { day ->
                Text(
                    text = day.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = InkSecondary,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    textAlign = if (isWide) TextAlign.Start else TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = if (isWide) 6.dp else 0.dp, vertical = 6.dp)
                )
            }
        }

        AnimatedContent(
            targetState = state.viewMonth,
            transitionSpec = {
                val enterOffset = if (direction >= 0) 60 else -60
                val exitOffset = if (direction >= 0) -60 else 60
                (slideInHorizontally { enterOffset } + fadeIn()) togetherWith
                    (slideOutHorizontally { exitOffset } + fadeOut())
            },
            label = "month_grid_anim",
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onDragEnd = {
                            if (dragAccum < -90f) onSwipeMonth(1)
                            else if (dragAccum > 90f) onSwipeMonth(-1)
                            dragAccum = 0f
                        },
                        onHorizontalDrag = { _, delta -> dragAccum += delta }
                    )
                }
        ) { month ->
            val firstDay = month.atDay(1)
            val lead = firstDay.dayOfWeek.value % 7 // Sun=0, Mon=1..Sat=6
            val dim = month.lengthOfMonth()
            val totalRows = (lead + dim + 6) / 7
            val byDate = state.eventsByDate

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, LineGray)
            ) {
                for (r in 0 until totalRows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val offset = r * 7 + c - lead
                            val date = firstDay.plusDays(offset.toLong())
                            val dateKey = date.format(SchedulERFormat.isoDate)
                            val inMonth = date.monthValue == month.monthValue
                            val isToday = dateKey == state.todayKey
                            val isSelected = dateKey == state.selectedDate
                            val dayEvents = byDate[dateKey].orEmpty()

                            CalendarDayCell(
                                dayNumber = date.dayOfMonth,
                                inMonth = inMonth,
                                isToday = isToday,
                                isSelected = isSelected,
                                todayKey = state.todayKey,
                                events = dayEvents,
                                isWide = isWide,
                                onClick = { onSelectDate(dateKey) },
                                onOpenEvent = onOpenEvent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Category Filter Legend
        CategoryFilterLegend(state = state, onToggleCategory = onToggleCategory)

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.label_legend),
            style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary, fontSize = 13.sp)
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    todayKey: String,
    events: List<CalendarEvent>,
    isWide: Boolean,
    onClick: () -> Unit,
    onOpenEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstColor = events.firstOrNull()?.color
    val bgColor = when {
        firstColor != null -> tintColor(firstColor, 0.14f)
        isSelected -> FillGray
        else -> BackgroundWhite
    }
    val cellBorderColor = when {
        isSelected && firstColor != null -> firstColor
        else -> LineGray
    }
    val cellBorderWidth = if (isSelected && firstColor != null) 2.dp else 0.5.dp

    Column(
        horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .heightIn(min = if (isWide) 96.dp else 56.dp)
            .background(bgColor)
            .border(cellBorderWidth, cellBorderColor)
            .clickable(onClick = onClick)
            .padding(horizontal = if (isWide) 5.dp else 2.dp, vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isToday) TodayRed else Color.Transparent)
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = when {
                        isToday -> BackgroundWhite
                        !inMonth -> InkTertiary
                        else -> InkPrimary
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            )
        }

        if (events.isNotEmpty()) {
            if (isWide) {
                events.take(2).forEach { e ->
                    val status = SchedulERFormat.eventStatus(e.date, todayKey)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (status == EventWindowStatus.REMINDER) tintColor(e.color, 0.14f) else Color.Transparent)
                            .clickable { onOpenEvent(e) }
                            .alpha(if (status == EventWindowStatus.PAST) 0.45f else 1f)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .then(
                                    if (status == EventWindowStatus.FAR) {
                                        Modifier.border(1.5.dp, e.color, CircleShape)
                                    } else {
                                        Modifier.background(e.color)
                                    }
                                )
                        )
                        Text(
                            text = e.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (events.size > 2) {
                    Text(
                        text = "+${events.size - 2} more",
                        style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    events.take(4).forEach { e ->
                        val status = SchedulERFormat.eventStatus(e.date, todayKey)
                        val dotColor = e.categoryColor
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(if (status == EventWindowStatus.PAST) 0.45f else 1f)
                                .clip(CircleShape)
                                .then(
                                    if (status == EventWindowStatus.FAR) {
                                        Modifier.border(1.5.dp, dotColor, CircleShape)
                                    } else {
                                        Modifier.background(dotColor)
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterLegend(
    state: SchedulERUiState,
    onToggleCategory: (String) -> Unit
) {
    val monthEvents = state.monthEventsAll
    val counts = remember(monthEvents) {
        monthEvents.groupingBy { it.normalizedCategory }.eachCount()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val allActive = state.activeCategoryFilter.isBlank()
        FilterChipPill(
            text = "All ${monthEvents.size}",
            active = allActive,
            dotBrush = Brush.horizontalGradient(listOf(ColorRed, ColorOrange, ColorBlue, ColorPurple)),
            borderColor = if (allActive) AccentBlue else LineGray,
            onClick = { onToggleCategory("") }
        )
        state.allCategoryNames.forEach { name ->
            val color = SchedulERFormat.categoryColor(name)
            val active = state.activeCategoryFilter == name
            FilterChipPill(
                text = "$name ${counts[name] ?: 0}",
                active = active,
                dotColor = color,
                borderColor = if (active) color else LineGray,
                onClick = { onToggleCategory(name) }
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    text: String,
    active: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    dotColor: Color? = null,
    dotBrush: Brush? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = BackgroundWhite,
        border = BorderStroke(if (active) 2.dp else 1.dp, borderColor),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .then(
                        when {
                            dotBrush != null -> Modifier.background(dotBrush)
                            dotColor != null -> Modifier.background(dotColor)
                            else -> Modifier.background(AccentBlue)
                        }
                    )
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun SidePanelSection(
    state: SchedulERUiState,
    onOpenEvent: (CalendarEvent) -> Unit,
    onAddToSelected: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        // Reminders (14 days)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_reminders),
                    style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary)
                )
                if (state.reminders.isNotEmpty()) {
                    Surface(shape = CircleShape, color = TodayRed) {
                        Text(
                            text = state.reminders.size.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = BackgroundWhite,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.label_reminders_sub),
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
            HorizontalDivider(color = LineGray)
            if (state.reminders.isEmpty()) {
                Text(
                    text = if (state.eventsLoaded) "Nothing in the next 2 weeks." else "Reminders will appear here.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                HorizontalDivider(color = LineGray)
            } else {
                state.reminders.forEach { e ->
                    EventRowCard(
                        event = e,
                        todayKey = state.todayKey,
                        withWhenBadge = true,
                        onClick = { onOpenEvent(e) }
                    )
                }
            }
        }

        // Selected Day
        Column(modifier = Modifier.fillMaxWidth()) {
            val selectedLabel = runCatching {
                LocalDate.parse(state.selectedDate).format(SchedulERFormat.longDay)
            }.getOrDefault(state.selectedDate)
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary),
                modifier = Modifier.padding(bottom = 8.dp)
            )
            HorizontalDivider(color = LineGray)
            if (state.selectedDayEvents.isEmpty()) {
                Text(
                    text = "Nothing planned.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                HorizontalDivider(color = LineGray)
            } else {
                state.selectedDayEvents.forEach { e ->
                    EventRowCard(
                        event = e,
                        todayKey = state.todayKey,
                        withWhenBadge = false,
                        onClick = { onOpenEvent(e) }
                    )
                }
            }
            if (state.isAdmin) {
                Spacer(modifier = Modifier.height(12.dp))
                SoftButton(
                    text = "Add to this day",
                    onClick = onAddToSelected,
                    modifier = Modifier.testTag("add_to_selected_day_button")
                )
            }
        }
    }
}
