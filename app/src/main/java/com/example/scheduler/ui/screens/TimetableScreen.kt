package com.example.scheduler.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scheduler.R
import com.example.scheduler.data.model.ClassMapping
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.ui.SchedulERUiState
import com.example.scheduler.ui.components.SoftButton
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.TimetableMergeBg
import com.example.scheduler.ui.theme.TodayRed

@Composable
fun TimetableScreen(
    state: SchedulERUiState,
    onBack: () -> Unit,
    onSaveSemester: (String) -> Unit,
    onOpenCourseDetail: (String) -> Unit,
    onMergeOrUnmerge: (dayIndex: Int, startPeriod: Int, title: String, unmerge: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var semesterInput by remember(state.timetableSemester) { mutableStateOf(state.timetableSemester) }
    var mergeDay by remember { mutableIntStateOf(0) }
    var mergeStart by remember { mutableIntStateOf(1) }
    var mergeTitle by remember { mutableStateOf("") }
    var dayMenuOpen by remember { mutableStateOf(false) }
    var startMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundWhite),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SoftButton(
                    text = "← ${stringResource(R.string.action_back_calendar)}",
                    onClick = onBack,
                    modifier = Modifier.testTag("timetable_back_button")
                )
                Text(
                    text = stringResource(R.string.label_class_timetable),
                    style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary)
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BackgroundWhite,
                border = BorderStroke(1.dp, LineGray),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Semester header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isAdmin) {
                            OutlinedTextField(
                                value = semesterInput,
                                onValueChange = { if (it.length <= 12) semesterInput = it.uppercase() },
                                placeholder = { Text("Enter semester (e.g. S6)") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = BackgroundWhite,
                                    unfocusedContainerColor = FillGray,
                                    focusedBorderColor = AccentBlue,
                                    unfocusedBorderColor = LineGray
                                ),
                                modifier = Modifier.weight(1f).testTag("semester_input")
                            )
                            SoftButton(
                                text = "Save",
                                onClick = { onSaveSemester(semesterInput) },
                                modifier = Modifier.testTag("save_semester_button")
                            )
                        } else {
                            Text(
                                text = state.timetableSemester.ifBlank {
                                    ClassMapping.classLabel(state.activeClass).ifBlank { "Timetable" }
                                },
                                style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary)
                            )
                        }
                    }

                    // Admin merge periods tool
                    if (state.isAdmin) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TimetableMergeBg,
                            border = BorderStroke(1.dp, LineGray),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Merge two periods",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = InkPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            onClick = { dayMenuOpen = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = BackgroundWhite,
                                            border = BorderStroke(1.dp, LineGray),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.CenterStart,
                                                modifier = Modifier.padding(horizontal = 10.dp)
                                            ) {
                                                Text(ClassMapping.timetableDays[mergeDay], color = InkPrimary)
                                            }
                                        }
                                        DropdownMenu(expanded = dayMenuOpen, onDismissRequest = { dayMenuOpen = false }) {
                                            ClassMapping.timetableDays.forEachIndexed { idx, d ->
                                                DropdownMenuItem(
                                                    text = { Text(d) },
                                                    onClick = {
                                                        mergeDay = idx
                                                        dayMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            onClick = { startMenuOpen = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = BackgroundWhite,
                                            border = BorderStroke(1.dp, LineGray),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.CenterStart,
                                                modifier = Modifier.padding(horizontal = 10.dp)
                                            ) {
                                                Text("Period $mergeStart + ${mergeStart + 1}", color = InkPrimary)
                                            }
                                        }
                                        DropdownMenu(expanded = startMenuOpen, onDismissRequest = { startMenuOpen = false }) {
                                            (1..6).forEach { p ->
                                                DropdownMenuItem(
                                                    text = { Text("Period $p + ${p + 1}") },
                                                    onClick = {
                                                        mergeStart = p
                                                        startMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = mergeTitle,
                                    onValueChange = { if (it.length <= 80) mergeTitle = it },
                                    placeholder = { Text("Combined period title") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = BackgroundWhite,
                                        unfocusedContainerColor = BackgroundWhite,
                                        focusedBorderColor = AccentBlue,
                                        unfocusedBorderColor = LineGray
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SoftButton(
                                        text = "Merge",
                                        primary = true,
                                        onClick = {
                                            onMergeOrUnmerge(mergeDay, mergeStart, mergeTitle, false)
                                            mergeTitle = ""
                                        }
                                    )
                                    SoftButton(
                                        text = "Unmerge",
                                        onClick = {
                                            onMergeOrUnmerge(mergeDay, mergeStart, "", true)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Timetable grid
                    when {
                        state.session == null || state.activeClass == null -> {
                            Text(
                                text = if (state.session == null) stringResource(R.string.label_signed_out_timetable)
                                else "No class access for this account.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                        state.timetableError != null -> {
                            Text(
                                text = "Timetable setup required or unavailable: ${state.timetableError}",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TodayRed),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                        state.timetableLoading && state.timetableEntries.isEmpty() -> {
                            Text(
                                text = "Loading timetable…",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                        else -> {
                            TimetableGrid(
                                entries = state.timetableEntries,
                                onCellClick = onOpenCourseDetail
                            )
                        }
                    }

                    Text(
                        text = state.timetableInfo,
                        style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary, fontSize = 13.sp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TimetableGrid(
    entries: Map<String, com.example.scheduler.data.model.TimetableEntry>,
    onCellClick: (String) -> Unit
) {
    val dayColWidth = 70.dp
    val periodWidth = 104.dp
    val rowHeight = 84.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LineGray, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Column(modifier = Modifier.background(BackgroundWhite)) {
            // Header Row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(dayColWidth)
                        .height(44.dp)
                        .background(FillGray)
                        .border(1.dp, BackgroundWhite)
                ) {
                    Text(
                        text = "Day",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = InkPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                for (p in 1..7) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(periodWidth)
                            .height(44.dp)
                            .background(FillGray)
                            .border(1.dp, BackgroundWhite)
                    ) {
                        Text(
                            text = p.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            // Weekday Rows
            ClassMapping.timetableShortDays.forEachIndexed { dayIndex, shortDay ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(dayColWidth)
                            .height(rowHeight + 6.dp)
                            .background(Color(0xFFF8F8FA))
                            .border(1.dp, BackgroundWhite)
                    ) {
                        Text(
                            text = shortDay,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    var p = 1
                    while (p <= 7) {
                        val key = "$dayIndex:$p"
                        val entry = entries[key]
                        val span = (entry?.periodSpan ?: 1).coerceIn(1, 2).let {
                            if (p == 7) 1 else it
                        }
                        val subject = entry?.subject.orEmpty()
                        val cellColor = SchedulERFormat.timetableSubjectColor(subject)
                        val width = if (span == 2) periodWidth * 2 else periodWidth

                        Box(
                            modifier = Modifier
                                .width(width)
                                .height(rowHeight + 6.dp)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(cellColor)
                                .clickable { onCellClick(key) }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = subject.ifBlank { "—" },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = BackgroundWhite,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        p += span
                    }
                }
            }
        }
    }
}
