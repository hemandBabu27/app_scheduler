package com.example.scheduler.ui.dialogs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.ClassMapping
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.data.model.TimetableEntry
import com.example.scheduler.data.model.parseHexColor
import com.example.scheduler.ui.EventEditorState
import com.example.scheduler.ui.SchedulERUiState
import com.example.scheduler.ui.components.SoftButton
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.DefaultEventColorHexes
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.TodayRed
import java.time.LocalDate
import java.util.Locale

@Composable
fun EventEditorDialog(
    editorState: EventEditorState,
    existingCategories: List<String>,
    isSignedIn: Boolean,
    onDismiss: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        date: String,
        endDate: String?,
        isRangeMode: Boolean,
        time: String,
        category: String,
        notes: String,
        colorHex: String,
        onError: (String) -> Unit
    ) -> Unit,
    onDelete: (CalendarEvent, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val ev = editorState.editingEvent
    val readOnly = editorState.readOnly

    var title by remember(ev) { mutableStateOf(ev?.title.orEmpty()) }
    var date by remember(ev, editorState.initialDate) { mutableStateOf(ev?.date ?: editorState.initialDate) }
    var endDate by remember(ev, editorState.initialDate) { mutableStateOf(ev?.date ?: editorState.initialDate) }
    var time by remember(ev) { mutableStateOf(ev?.time.orEmpty()) }
    var rangeMode by remember(ev) { mutableStateOf(false) }

    val initialCat = ev?.normalizedCategory ?: "Assignment"
    val builtInAndCustom = remember(existingCategories) {
        (SchedulERFormat.builtInCategories + "Custom" + existingCategories)
            .distinct()
    }
    var selectedCategory by remember(ev) {
        mutableStateOf(if (SchedulERFormat.builtInCategories.contains(initialCat)) initialCat else "Custom")
    }
    var customTag by remember(ev) {
        mutableStateOf(
            if (ev != null && !SchedulERFormat.builtInCategories.contains(initialCat) && initialCat != "Custom") initialCat else ""
        )
    }
    var catMenuOpen by remember { mutableStateOf(false) }
    var notes by remember(ev) { mutableStateOf(ev?.notes.orEmpty()) }
    var colorHex by remember(ev) { mutableStateOf(SchedulERFormat.normalizeColorHex(ev?.colorHex ?: "#007aff")) }
    var errorMsg by remember { mutableStateOf("") }
    var deleteArmed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = FillGray,
        disabledContainerColor = FillGray.copy(alpha = 0.7f),
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = LineGray,
        disabledTextColor = InkPrimary
    )

    fun pickDate(current: String, onPicked: (String) -> Unit) {
        val d = runCatching { LocalDate.parse(current) }.getOrDefault(LocalDate.now())
        DatePickerDialog(context, { _, y, m, day ->
            onPicked(LocalDate.of(y, m + 1, day).format(SchedulERFormat.isoDate))
        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val hour = current.take(2).toIntOrNull() ?: 9
        val minute = current.drop(3).take(2).toIntOrNull() ?: 0
        TimePickerDialog(context, { _, h, m ->
            onPicked(String.format(Locale.US, "%02d:%02d", h, m))
        }, hour, minute, false).show()
    }

    val dialogTitle = when {
        readOnly -> "Event"
        ev != null -> "Edit event"
        else -> "New event"
    }

    SheetDialogShell(title = dialogTitle, onDismiss = onDismiss) {
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 120) title = it },
            label = { Text("Title") },
            enabled = !readOnly,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("event_title_input")
        )

        if (!readOnly) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { rangeMode = !rangeMode }
            ) {
                Checkbox(checked = rangeMode, onCheckedChange = { rangeMode = it })
                Text(
                    "Add this event across a date range",
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary)
                )
            }
        }

        if (!rangeMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PickerButton(
                    label = "Date",
                    value = date,
                    enabled = !readOnly,
                    onClick = { pickDate(date) { date = it } },
                    modifier = Modifier.weight(1f)
                )
                PickerButton(
                    label = "Time (optional)",
                    value = if (time.isBlank()) "All day" else SchedulERFormat.formatTime(time),
                    enabled = !readOnly,
                    onClick = { pickTime(time) { time = it } },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PickerButton(
                    label = "Start date",
                    value = date,
                    enabled = !readOnly,
                    onClick = { pickDate(date) { date = it } },
                    modifier = Modifier.weight(1f)
                )
                PickerButton(
                    label = "End date",
                    value = endDate,
                    enabled = !readOnly,
                    onClick = { pickDate(endDate) { endDate = it } },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Creates one event for every date, inclusive, with the same title, time, notes and colour.",
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary)
            )
            PickerButton(
                label = "Time (optional)",
                value = if (time.isBlank()) "All day" else SchedulERFormat.formatTime(time),
                enabled = !readOnly,
                onClick = { pickTime(time) { time = it } },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Category dropdown
        Box(modifier = Modifier.fillMaxWidth()) {
            PickerButton(
                label = "Event category",
                value = selectedCategory,
                enabled = !readOnly,
                onClick = { catMenuOpen = true },
                modifier = Modifier.fillMaxWidth()
            )
            DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                builtInAndCustom.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat) },
                        onClick = {
                            if (SchedulERFormat.builtInCategories.contains(cat) || cat == "Custom") {
                                selectedCategory = cat
                            } else {
                                selectedCategory = "Custom"
                                customTag = cat
                            }
                            catMenuOpen = false
                        }
                    )
                }
            }
        }

        if (selectedCategory == "Custom") {
            OutlinedTextField(
                value = customTag,
                onValueChange = { if (it.length <= 32) customTag = it },
                label = { Text("Custom tag name") },
                placeholder = { Text("e.g. Workshop, Holiday, Meeting") },
                enabled = !readOnly,
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { if (it.length <= 1000) notes = it },
            label = { Text("Notes") },
            enabled = !readOnly,
            minLines = 3,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        // Colour swatches
        Text("Colour", style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DefaultEventColorHexes.forEach { (hex, label) ->
                val swatch = parseHexColor(hex)
                val selected = colorHex.equals(hex, ignoreCase = true)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clickable(enabled = !readOnly) { colorHex = hex }
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) Modifier.border(3.dp, swatch, CircleShape).padding(4.dp)
                                else Modifier.border(1.dp, Color(0xFFC8C8CC), CircleShape)
                            )
                            .clip(CircleShape)
                            .background(swatch)
                    )
                }
            }
            Text(
                text = colorHex.uppercase(Locale.US),
                style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary)
            )
        }

        if (errorMsg.isNotBlank()) {
            Text(errorMsg, style = MaterialTheme.typography.bodySmall.copy(color = TodayRed))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!readOnly && ev != null) {
                SoftButton(
                    text = if (deleteArmed) "Tap again to delete" else "Delete",
                    danger = true,
                    onClick = {
                        if (!deleteArmed) {
                            deleteArmed = true
                        } else {
                            onDelete(ev) { errorMsg = it }
                        }
                    }
                )
            }
            if (readOnly && !isSignedIn) {
                SoftButton(text = "Sign in to edit", onClick = onOpenSignIn)
            }
            Box(modifier = Modifier.weight(1f))
            SoftButton(text = if (readOnly) "Close" else "Cancel", onClick = onDismiss)
            if (!readOnly) {
                SoftButton(
                    text = if (saving) "Saving…" else if (ev != null) "Save" else "Add",
                    primary = true,
                    enabled = !saving,
                    onClick = {
                        errorMsg = ""
                        val finalCat = if (selectedCategory == "Custom") customTag.trim().ifBlank { "Custom" } else selectedCategory
                        saving = true
                        onSave(
                            ev?.id, title, date, if (rangeMode) endDate else null,
                            rangeMode, time, finalCat, notes, colorHex
                        ) { err ->
                            saving = false
                            errorMsg = err
                        }
                    },
                    modifier = Modifier.testTag("event_save_button")
                )
            }
        }
    }
}

@Composable
private fun PickerButton(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary))
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            color = FillGray,
            border = BorderStroke(1.dp, LineGray),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = InkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
fun BulkDeleteDialog(
    events: List<CalendarEvent>,
    onDismiss: () -> Unit,
    onConfirmDelete: (List<String>, (String) -> Unit) -> Unit
) {
    val sorted = remember(events) { events.sortedWith(SchedulERFormat::compareEvents) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var errorMsg by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    val selectedIds = selected.filterValues { it }.keys.toList()

    SheetDialogShell(title = "Bulk delete events", onDismiss = onDismiss) {
        Text(
            "Select events to delete. This cannot be undone.",
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(text = "Select all", onClick = { sorted.forEach { selected[it.id] = true } })
            SoftButton(text = "Clear selection", onClick = { selected.clear() })
        }

        HorizontalDivider(color = LineGray)
        if (sorted.isEmpty()) {
            Text(
                "No events to delete.",
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            sorted.forEach { ev ->
                val checked = selected[ev.id] == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected[ev.id] = !checked }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Checkbox(checked = checked, onCheckedChange = { selected[ev.id] = it })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = InkPrimary))
                        val dateTxt = ev.localDate?.format(SchedulERFormat.fullDay) ?: ev.date
                        val meta = if (ev.time.isNotBlank()) "$dateTxt · ${SchedulERFormat.formatTime(ev.time)}" else dateTxt
                        Text(meta, style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary))
                    }
                }
                HorizontalDivider(color = LineGray)
            }
        }

        Text("${selectedIds.size} selected", style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary))
        if (errorMsg.isNotBlank()) {
            Text(errorMsg, style = MaterialTheme.typography.bodySmall.copy(color = TodayRed))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            SoftButton(text = "Cancel", onClick = onDismiss)
            SoftButton(
                text = "Delete selected",
                danger = true,
                enabled = selectedIds.isNotEmpty(),
                onClick = { showConfirm = true }
            )
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = BackgroundWhite,
            title = { Text("Delete ${selectedIds.size} event(s)?") },
            text = { Text("Selected events will be removed from the class calendar.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onConfirmDelete(selectedIds) { errorMsg = it }
                }) {
                    Text("Delete", color = TodayRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun MonthlyReportDialog(
    state: SchedulERUiState,
    onDismiss: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val monthEvents = state.monthEventsAll
    val monthLabel = state.viewMonth.atDay(1).format(SchedulERFormat.monthYear)

    val categories = remember(monthEvents) {
        monthEvents.groupingBy { it.normalizedCategory }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    }
    val dateCounts = remember(monthEvents) {
        monthEvents.groupingBy { it.date }.eachCount()
    }
    val busiest = dateCounts.entries.maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key })
    val upcoming = monthEvents.count { it.date >= state.todayKey }
    val past = monthEvents.size - upcoming

    val reportText = buildString {
        appendLine("Monthly Events Report — $monthLabel")
        appendLine("Total events: ${monthEvents.size}")
        if (monthEvents.isEmpty()) {
            appendLine("No events are scheduled for this month.")
        } else {
            categories.forEach { appendLine("${it.key}: ${it.value}") }
            busiest?.let {
                val formatted = runCatching { LocalDate.parse(it.key).format(SchedulERFormat.fullDay) }.getOrDefault(it.key)
                appendLine("Busiest day: $formatted (${it.value} ${if (it.value == 1) "event" else "events"})")
            }
            appendLine("Upcoming: $upcoming · Already passed: $past")
            appendLine("Events:")
            monthEvents.forEach { e ->
                val formatted = e.localDate?.format(SchedulERFormat.fullDay) ?: e.date
                val timePart = if (e.time.isNotBlank()) " at ${SchedulERFormat.formatTime(e.time)}" else ""
                val notePart = if (e.notes.isNotBlank()) " — ${e.notes}" else ""
                appendLine("• $formatted$timePart — ${e.title} (${e.normalizedCategory})$notePart")
            }
        }
    }

    SheetDialogShell(title = "Monthly Events Report", onDismiss = onDismiss) {
        Text(monthLabel, style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary))
        if (monthEvents.isEmpty()) {
            Text(
                "No events are scheduled for this month.",
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Text(
                "${monthEvents.size} total ${if (monthEvents.size == 1) "event" else "events"}",
                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary, fontWeight = FontWeight.Bold)
            )
            HorizontalDivider(color = LineGray)
            categories.forEach { (cat, count) ->
                val dot = SchedulERFormat.categoryColor(cat)
                val active = state.activeCategoryFilter == cat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (active) FillGray else BackgroundWhite)
                        .clickable { onToggleCategory(cat) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dot))
                    Text(
                        text = "$cat: $count",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = InkPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
                HorizontalDivider(color = LineGray)
            }
            busiest?.let {
                val formatted = runCatching { LocalDate.parse(it.key).format(SchedulERFormat.fullDay) }.getOrDefault(it.key)
                Text(
                    "Busiest day: $formatted (${it.value} ${if (it.value == 1) "event" else "events"})",
                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary)
                )
            }
            Text(
                "Upcoming: $upcoming · Already passed: $past",
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary)
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
            SoftButton(
                text = "Copy report",
                primary = true,
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Monthly Events Report", reportText))
                    onCopied("Monthly report copied.")
                }
            )
        }
    }
}

@Composable
fun CourseDetailDialog(
    cellKey: String,
    existing: TimetableEntry?,
    classId: String,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onSave: (TimetableEntry, (String?) -> Unit) -> Unit
) {
    val parts = cellKey.split(":")
    val dayIdx = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val periodIdx = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val dayName = ClassMapping.timetableDays.getOrElse(dayIdx) { "Day $dayIdx" }

    var subject by remember(cellKey) { mutableStateOf(existing?.subject.orEmpty()) }
    var courseCode by remember(cellKey) { mutableStateOf(existing?.courseCode.orEmpty()) }
    var facultyName by remember(cellKey) { mutableStateOf(existing?.facultyName.orEmpty()) }
    var designation by remember(cellKey) { mutableStateOf(existing?.facultyDesignation.orEmpty()) }
    var room by remember(cellKey) { mutableStateOf(existing?.room.orEmpty()) }
    var legend by remember(cellKey) { mutableStateOf(existing?.legend.orEmpty()) }
    var errorMsg by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = FillGray,
        disabledContainerColor = FillGray.copy(alpha = 0.7f),
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = LineGray,
        disabledTextColor = InkPrimary
    )

    SheetDialogShell(title = "$dayName · Period $periodIdx", onDismiss = onDismiss) {
        OutlinedTextField(
            value = subject,
            onValueChange = { if (it.length <= 80) subject = it },
            label = { Text("Course / subject (enter “Free” for free period)") },
            enabled = isAdmin,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = courseCode,
            onValueChange = { if (it.length <= 40) courseCode = it },
            label = { Text("Course code") },
            placeholder = { Text("e.g. 24ERE...") },
            enabled = isAdmin,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = facultyName,
            onValueChange = { if (it.length <= 100) facultyName = it },
            label = { Text("Faculty name") },
            enabled = isAdmin,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = designation,
            onValueChange = { if (it.length <= 120) designation = it },
            label = { Text("Designation / department") },
            placeholder = { Text("Assistant Professor · E&R") },
            enabled = isAdmin,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = room,
            onValueChange = { if (it.length <= 80) room = it },
            label = { Text("Room / venue") },
            enabled = isAdmin,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = legend,
            onValueChange = { if (it.length <= 500) legend = it },
            label = { Text("Legend / notes") },
            enabled = isAdmin,
            minLines = 2,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMsg.isNotBlank()) {
            Text(errorMsg, style = MaterialTheme.typography.bodySmall.copy(color = TodayRed))
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            SoftButton(text = "Close", onClick = onDismiss)
            if (isAdmin) {
                SoftButton(
                    text = if (saving) "Saving…" else "Save details",
                    primary = true,
                    enabled = !saving,
                    onClick = {
                        saving = true
                        errorMsg = ""
                        onSave(
                            TimetableEntry(
                                classId = classId,
                                dayIndex = dayIdx,
                                periodIndex = periodIdx,
                                subject = subject.trim(),
                                courseCode = courseCode.trim(),
                                facultyName = facultyName.trim(),
                                facultyDesignation = designation.trim(),
                                room = room.trim(),
                                legend = legend.trim(),
                                periodSpan = (existing?.periodSpan ?: 1).coerceIn(1, 2)
                            )
                        ) { err ->
                            saving = false
                            if (err != null) errorMsg = err
                        }
                    }
                )
            }
        }
    }
}
