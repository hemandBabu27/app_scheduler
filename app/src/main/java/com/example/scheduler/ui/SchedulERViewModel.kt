package com.example.scheduler.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.scheduler.data.local.LocalCache
import com.example.scheduler.data.model.AppDestination
import com.example.scheduler.data.model.AuthSession
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.ClassMapping
import com.example.scheduler.data.model.NoticeItem
import com.example.scheduler.data.model.NoticeLike
import com.example.scheduler.data.model.NoticePollVote
import com.example.scheduler.data.model.PollFormat
import com.example.scheduler.data.model.REMIND_DAYS
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.data.model.TimetableEntry
import com.example.scheduler.data.remote.SupabaseClient
import com.example.scheduler.data.remote.SupabaseException
import com.example.scheduler.util.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

data class EventEditorState(
    val editingEvent: CalendarEvent? = null,
    val initialDate: String = SchedulERFormat.todayKey(),
    val readOnly: Boolean = false
)

data class ToastState(
    val message: String,
    val undoEvents: List<CalendarEvent> = emptyList(),
    val id: Long = System.currentTimeMillis()
)

data class SchedulERUiState(
    val destination: AppDestination = AppDestination.Calendar,
    val showSplash: Boolean = false,
    val session: AuthSession? = null,
    val lastEmail: String = "",
    val viewMonth: YearMonth = YearMonth.now(),
    val selectedDate: String = SchedulERFormat.todayKey(),
    val todayKey: String = SchedulERFormat.todayKey(),
    val events: List<CalendarEvent> = emptyList(),
    val eventsLoaded: Boolean = false,
    val activeCategoryFilter: String = "",
    val calendarBannerNote: String = "",
    val commonFreeLastHourDays: List<Int>? = null,
    val commonFreeLastHourError: String? = null,
    val registeredUserCount: Int? = null,
    val registeredUserError: Boolean = false,
    // Notices
    val notices: List<NoticeItem> = emptyList(),
    val noticeLikes: List<NoticeLike> = emptyList(),
    val noticeVotes: List<NoticePollVote> = emptyList(),
    val readNoticeIds: Set<String> = emptySet(),
    val noticesLoading: Boolean = false,
    val noticesError: String? = null,
    // Timetable
    val timetableEntries: Map<String, TimetableEntry> = emptyMap(),
    val timetableSemester: String = "",
    val timetableLoading: Boolean = false,
    val timetableError: String? = null,
    val timetableInfo: String = "Five weekdays · Seven periods per day.",
    // Overlays
    val showAuthDialog: Boolean = false,
    val showProfileDialog: Boolean = false,
    val showBulkDeleteDialog: Boolean = false,
    val showMonthlyReportDialog: Boolean = false,
    val eventEditor: EventEditorState? = null,
    val courseDetailKey: String? = null,
    val notificationsEnabled: Boolean = false,
    val toast: ToastState? = null
) {
    val activeClass: String? get() = session?.activeClass
    val isAdmin: Boolean get() = session?.isAdmin == true
    val canPostNotice: Boolean get() = session?.canPostNotice == true

    val filteredEvents: List<CalendarEvent>
        get() = if (activeCategoryFilter.isBlank()) events
        else events.filter { it.normalizedCategory == activeCategoryFilter }

    val eventsByDate: Map<String, List<CalendarEvent>>
        get() = filteredEvents.groupBy { it.date }

    val reminders: List<CalendarEvent>
        get() = filteredEvents.filter {
            val d = SchedulERFormat.daysBetween(todayKey, it.date)
            d in 0..REMIND_DAYS
        }

    val selectedDayEvents: List<CalendarEvent>
        get() = filteredEvents.filter { it.date == selectedDate }

    val monthEventsAll: List<CalendarEvent>
        get() = events.filter {
            val d = it.localDate ?: return@filter false
            d.year == viewMonth.year && d.monthValue == viewMonth.monthValue
        }.sortedWith(SchedulERFormat::compareEvents)

    val unreadNoticeCount: Int
        get() = notices.count { !readNoticeIds.contains(it.id) }

    val allCategoryNames: List<String>
        get() {
            val list = SchedulERFormat.builtInCategories.toMutableList()
            events.map { it.normalizedCategory }.forEach { name ->
                if (!list.contains(name)) list.add(name)
            }
            return list.sortedWith(compareBy({
                val idx = SchedulERFormat.builtInCategories.indexOf(it)
                if (idx >= 0) idx else 99
            }, { it.lowercase() }))
        }
}

class SchedulERViewModel(application: Application) : AndroidViewModel(application) {
    private val cache = LocalCache(application)
    private val supabase = SupabaseClient()

    private val _uiState = MutableStateFlow(SchedulERUiState())
    val uiState: StateFlow<SchedulERUiState> = _uiState.asStateFlow()

    private var notificationSignatures: Map<String, String> = emptyMap()
    private var notificationBaseline = false
    private var pollingJob: Job? = null
    private var toastJob: Job? = null

    init {
        val today = SchedulERFormat.todayKey()
        val alreadyShown = cache.getSplashShownDay() == today
        val savedSession = cache.loadSession()
        val initialClass = savedSession?.activeClass
        if (!alreadyShown) {
            cache.setSplashShownDay(today)
        }
        _uiState.update {
            it.copy(
                showSplash = !alreadyShown,
                lastEmail = cache.getLastEmail(),
                session = savedSession,
                events = if (initialClass != null) cache.loadEventsCache(initialClass) else emptyList(),
                eventsLoaded = true,
                readNoticeIds = if (savedSession != null && initialClass != null) {
                    cache.getReadNoticeIds(initialClass, savedSession.email)
                } else emptySet(),
                notificationsEnabled = cache.isLocalNotificationsEnabled(initialClass) &&
                    NotificationHelper.hasPermission(application)
            )
        }
        if (!alreadyShown) {
            viewModelScope.launch {
                delay(1800)
                _uiState.update { it.copy(showSplash = false) }
            }
        }
        loadRegisteredUserCount()
        if (savedSession != null) {
            initializeSessionData(savedSession)
        }
        startPeriodicSync()
    }

    private fun startPeriodicSync() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (true) {
                delay(60_000)
                val today = SchedulERFormat.todayKey()
                if (today != _uiState.value.todayKey) {
                    _uiState.update { it.copy(todayKey = today) }
                }
                val s = _uiState.value.session
                if (s?.activeClass != null) {
                    refreshEventsQuietly()
                }
            }
        }
    }

    private fun initializeSessionData(session: AuthSession) {
        val classId = session.activeClass ?: return
        refreshEventsQuietly()
        fetchNotices()
        fetchTimetable()
        if (session.isAdmin) {
            fetchCommonFreeLastHourDays()
        }
        _uiState.update {
            it.copy(
                notificationsEnabled = cache.isLocalNotificationsEnabled(classId) &&
                    NotificationHelper.hasPermission(getApplication())
            )
        }
    }

    private suspend fun ensureValidAccessToken(): AuthSession? {
        val current = _uiState.value.session ?: return null
        val now = Instant.now().epochSecond
        if (current.expiresAtEpochSeconds > now + 60L || current.refreshToken.isBlank()) {
            return current
        }
        return runCatching {
            val refreshed = supabase.refreshSession(current.refreshToken)
            cache.saveSession(refreshed)
            _uiState.update { it.copy(session = refreshed) }
            refreshed
        }.getOrElse { current }
    }

    private suspend fun <T> withAuth(block: suspend (AuthSession) -> T): T {
        val session = ensureValidAccessToken() ?: throw SupabaseException("Please sign in first.")
        return try {
            block(session)
        } catch (e: SupabaseException) {
            if (e.status == 401 && session.refreshToken.isNotBlank()) {
                val refreshed = supabase.refreshSession(session.refreshToken)
                cache.saveSession(refreshed)
                _uiState.update { it.copy(session = refreshed) }
                block(refreshed)
            } else {
                throw e
            }
        }
    }

    // -------- Navigation & UI chrome --------

    fun navigate(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination) }
        when (destination) {
            AppDestination.NoticeBoard -> if (_uiState.value.activeClass != null) fetchNotices()
            AppDestination.Timetable -> if (_uiState.value.activeClass != null) fetchTimetable()
            AppDestination.Calendar -> if (_uiState.value.activeClass != null) refreshEventsQuietly()
        }
    }

    fun prevMonth() {
        _uiState.update { it.copy(viewMonth = it.viewMonth.minusMonths(1)) }
    }

    fun nextMonth() {
        _uiState.update { it.copy(viewMonth = it.viewMonth.plusMonths(1)) }
    }

    fun goToToday() {
        val today = LocalDate.now()
        _uiState.update {
            it.copy(
                todayKey = today.format(SchedulERFormat.isoDate),
                selectedDate = today.format(SchedulERFormat.isoDate),
                viewMonth = YearMonth.from(today)
            )
        }
    }

    fun jumpToYearMonth(year: Int, month: Int) {
        if (month !in 1..12) return
        val ym = YearMonth.of(year, month)
        _uiState.update {
            it.copy(
                viewMonth = ym,
                selectedDate = ym.atDay(1).format(SchedulERFormat.isoDate),
                activeCategoryFilter = ""
            )
        }
    }

    fun selectDate(dateKey: String) {
        val d = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return
        _uiState.update {
            it.copy(
                selectedDate = dateKey,
                viewMonth = YearMonth.from(d)
            )
        }
    }

    fun toggleCategoryFilter(category: String) {
        _uiState.update { state ->
            val next = if (category.isBlank() || state.activeCategoryFilter == category) "" else category
            state.copy(activeCategoryFilter = next)
        }
    }

    fun openAuthDialog() = _uiState.update { it.copy(showAuthDialog = true) }
    fun closeAuthDialog() = _uiState.update { it.copy(showAuthDialog = false) }
    fun openProfileDialog() = _uiState.update { it.copy(showProfileDialog = true) }
    fun closeProfileDialog() = _uiState.update { it.copy(showProfileDialog = false) }
    fun openBulkDeleteDialog() = _uiState.update { it.copy(showBulkDeleteDialog = true) }
    fun closeBulkDeleteDialog() = _uiState.update { it.copy(showBulkDeleteDialog = false) }
    fun openMonthlyReportDialog() = _uiState.update { it.copy(showMonthlyReportDialog = true) }
    fun closeMonthlyReportDialog() = _uiState.update { it.copy(showMonthlyReportDialog = false) }
    fun openCourseDetail(cellKey: String) = _uiState.update { it.copy(courseDetailKey = cellKey) }
    fun closeCourseDetail() = _uiState.update { it.copy(courseDetailKey = null) }

    fun openNewEventEditor(dateKey: String? = null) {
        if (!_uiState.value.isAdmin) {
            openAuthDialog()
            return
        }
        _uiState.update {
            it.copy(
                eventEditor = EventEditorState(
                    editingEvent = null,
                    initialDate = dateKey ?: it.selectedDate,
                    readOnly = false
                )
            )
        }
    }

    fun openEventViewerOrEditor(event: CalendarEvent) {
        _uiState.update {
            it.copy(
                eventEditor = EventEditorState(
                    editingEvent = event,
                    initialDate = event.date,
                    readOnly = !it.isAdmin
                )
            )
        }
    }

    fun closeEventEditor() = _uiState.update { it.copy(eventEditor = null) }

    fun showToast(message: String, undoEvents: List<CalendarEvent> = emptyList()) {
        toastJob?.cancel()
        _uiState.update { it.copy(toast = ToastState(message, undoEvents)) }
        toastJob = viewModelScope.launch {
            delay(if (undoEvents.isNotEmpty()) 8000L else 3500L)
            _uiState.update { it.copy(toast = null) }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _uiState.update { it.copy(toast = null) }
    }

    // -------- Stats --------

    private fun loadRegisteredUserCount() {
        viewModelScope.launch {
            runCatching { supabase.getRegisteredUserCount() }
                .onSuccess { count ->
                    _uiState.update { it.copy(registeredUserCount = count, registeredUserError = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(registeredUserError = true) }
                }
        }
    }

    private fun fetchCommonFreeLastHourDays() {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            runCatching {
                withAuth { s -> supabase.getCommonFreeLastHourDays(s.accessToken) }
            }.onSuccess { days ->
                _uiState.update { it.copy(commonFreeLastHourDays = days, commonFreeLastHourError = null) }
            }.onFailure { err ->
                _uiState.update { it.copy(commonFreeLastHourError = err.message ?: "Check timetable permissions.") }
            }
        }
    }

    // -------- Auth & Profile --------

    fun signIn(email: String, password: String, onResult: (String?) -> Unit) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            onResult("Enter your email and password.")
            return
        }
        if (ClassMapping.classForEmail(cleanEmail) == null) {
            onResult("Use a valid TKMCE ID ending in @tkmce.ac.in (or class admin email).")
            return
        }
        viewModelScope.launch {
            try {
                val session = supabase.signInWithPassword(cleanEmail, password)
                applySession(session)
                _uiState.update { it.copy(showAuthDialog = false) }
                onResult(null)
            } catch (e: Exception) {
                onResult(e.message ?: "Could not sign in.")
            }
        }
    }

    fun signUp(displayName: String, email: String, password: String, onResult: (String?, Boolean) -> Unit) {
        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) {
            onResult("Enter your name to display on the noticeboard.", false)
            return
        }
        if (!ClassMapping.isValidStudentSignupEmail(cleanEmail)) {
            onResult("Use an ID beginning with 23, 24, 25 or 26 and ending in @tkmce.ac.in.", false)
            return
        }
        if (password.length < 8) {
            onResult("Choose a password with at least 8 characters.", false)
            return
        }
        viewModelScope.launch {
            try {
                val session = supabase.signUp(cleanEmail, password, cleanName)
                if (session == null) {
                    onResult(
                        "Account created, but email confirmation is still enabled in Supabase. Ask the project owner to disable Confirm email in Authentication settings, then try again.",
                        true
                    )
                } else {
                    applySession(session)
                    _uiState.update { it.copy(showAuthDialog = false) }
                    onResult(null, false)
                }
            } catch (e: Exception) {
                onResult(e.message ?: "Could not create account.", false)
            }
        }
    }

    private fun applySession(session: AuthSession) {
        cache.saveSession(session)
        val classId = session.activeClass
        notificationSignatures = emptyMap()
        notificationBaseline = false
        _uiState.update {
            it.copy(
                session = session,
                lastEmail = session.email,
                events = if (classId != null) cache.loadEventsCache(classId) else emptyList(),
                eventsLoaded = true,
                readNoticeIds = if (classId != null) cache.getReadNoticeIds(classId, session.email) else emptySet(),
                timetableEntries = emptyMap(),
                timetableSemester = "",
                notices = emptyList(),
                noticeLikes = emptyList(),
                noticeVotes = emptyList(),
                commonFreeLastHourDays = null,
                commonFreeLastHourError = null,
                calendarBannerNote = if (classId == null) "This email is not assigned to a class." else ""
            )
        }
        if (classId != null) {
            initializeSessionData(session)
            loadRegisteredUserCount()
        }
    }

    fun signOut() {
        val token = _uiState.value.session?.accessToken
        viewModelScope.launch {
            if (!token.isNullOrBlank()) supabase.signOut(token)
        }
        cache.saveSession(null)
        notificationSignatures = emptyMap()
        notificationBaseline = false
        _uiState.update {
            it.copy(
                session = null,
                events = emptyList(),
                notices = emptyList(),
                noticeLikes = emptyList(),
                noticeVotes = emptyList(),
                timetableEntries = emptyMap(),
                timetableSemester = "",
                showProfileDialog = false,
                eventEditor = null,
                commonFreeLastHourDays = null,
                commonFreeLastHourError = null,
                calendarBannerNote = ""
            )
        }
    }

    fun updateDisplayName(name: String, onResult: (String) -> Unit) {
        val clean = name.trim()
        if (clean.isBlank()) {
            onResult("Enter your display name.")
            return
        }
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.updateUserDisplayName(s.accessToken, clean) }
                val updated = _uiState.value.session?.copy(displayName = clean)
                if (updated != null) {
                    cache.saveSession(updated)
                    _uiState.update { it.copy(session = updated) }
                }
                fetchNotices()
                onResult("Name updated.")
            } catch (e: Exception) {
                onResult("Could not update name: ${e.message ?: "Try again"}")
            }
        }
    }

    fun updatePassword(newPass: String, confirmPass: String, onResult: (String) -> Unit) {
        if (newPass.length < 8) {
            onResult("Password must contain at least 8 characters.")
            return
        }
        if (newPass != confirmPass) {
            onResult("Passwords do not match.")
            return
        }
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.updatePassword(s.accessToken, newPass) }
                onResult("Password updated successfully.")
            } catch (e: Exception) {
                onResult("Could not update password: ${e.message ?: "Try again"}")
            }
        }
    }

    fun setLocalNotificationsEnabled(enabled: Boolean) {
        val classId = _uiState.value.activeClass
        cache.setLocalNotificationsEnabled(classId, enabled)
        _uiState.update {
            it.copy(notificationsEnabled = enabled && NotificationHelper.hasPermission(getApplication()))
        }
        if (enabled && classId != null && _uiState.value.session != null) {
            notificationSignatures = NotificationHelper.scanAndNotify(
                context = getApplication(),
                cache = cache,
                email = _uiState.value.session!!.email,
                classId = classId,
                events = _uiState.value.events,
                previousSignatures = notificationSignatures,
                hadBaseline = false
            )
            notificationBaseline = true
        }
    }

    // -------- Calendar CRUD --------

    fun refreshEventsQuietly() {
        val classId = _uiState.value.activeClass ?: return
        viewModelScope.launch {
            try {
                val fresh = withAuth { s -> supabase.fetchEvents(s.accessToken, classId) }
                cache.saveEventsCache(classId, fresh)
                val email = _uiState.value.session?.email.orEmpty()
                notificationSignatures = NotificationHelper.scanAndNotify(
                    context = getApplication(),
                    cache = cache,
                    email = email,
                    classId = classId,
                    events = fresh,
                    previousSignatures = notificationSignatures,
                    hadBaseline = notificationBaseline
                )
                notificationBaseline = true
                _uiState.update { it.copy(events = fresh, eventsLoaded = true, calendarBannerNote = "") }
            } catch (e: Exception) {
                if (_uiState.value.events.isEmpty()) {
                    _uiState.update { it.copy(calendarBannerNote = "Couldn't sync calendar. Check your connection.") }
                }
            }
        }
    }

    fun saveEvent(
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
    ) {
        val classId = _uiState.value.activeClass ?: return
        if (!_uiState.value.isAdmin) {
            onError("Only class administrators can modify events.")
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            onError("Enter a title.")
            return
        }
        val cleanCategory = category.trim().ifBlank { "Custom" }
        if (cleanCategory.length > 32) {
            onError("Custom tag must be 32 characters or fewer.")
            return
        }
        val start = runCatching { LocalDate.parse(date) }.getOrNull()
        val end = if (isRangeMode) runCatching { LocalDate.parse(endDate ?: date) }.getOrNull() else start
        if (start == null || end == null) {
            onError("Choose valid start and end dates.")
            return
        }
        if (end.isBefore(start)) {
            onError("End date must be on or after the start date.")
            return
        }

        val model = CalendarEvent(
            id = existingId.orEmpty(),
            title = cleanTitle,
            date = start.format(SchedulERFormat.isoDate),
            time = time.trim(),
            notes = notes.trim(),
            colorHex = SchedulERFormat.normalizeColorHex(colorHex),
            category = cleanCategory
        )
        viewModelScope.launch {
            try {
                if (isRangeMode) {
                    val startNonNull: LocalDate = start
                    val endNonNull: LocalDate = end
                    val dates = buildList {
                        var cursor = startNonNull
                        while (!cursor.isAfter(endNonNull)) {
                            add(cursor.format(SchedulERFormat.isoDate))
                            cursor = cursor.plusDays(1)
                        }
                    }
                    withAuth { s -> supabase.saveEventSeries(s.accessToken, classId, dates, model, existingId) }
                } else {
                    withAuth { s -> supabase.saveEvent(s.accessToken, classId, existingId, model) }
                }
                val fresh = withAuth { s -> supabase.fetchEvents(s.accessToken, classId) }
                cache.saveEventsCache(classId, fresh)
                _uiState.update {
                    it.copy(
                        events = fresh,
                        selectedDate = start.format(SchedulERFormat.isoDate),
                        viewMonth = YearMonth.from(start),
                        eventEditor = null
                    )
                }
                showToast(
                    when {
                        existingId != null -> "Event updated"
                        isRangeMode -> "Events added for date range"
                        else -> "Event added"
                    }
                )
            } catch (e: Exception) {
                onError("Event save failed: ${e.message ?: "Check your connection."}")
            }
        }
    }

    fun deleteEvent(event: CalendarEvent, onError: (String) -> Unit) {
        val classId = _uiState.value.activeClass ?: return
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.deleteEvents(s.accessToken, classId, listOf(event.id)) }
                val fresh = withAuth { s -> supabase.fetchEvents(s.accessToken, classId) }
                cache.saveEventsCache(classId, fresh)
                _uiState.update { it.copy(events = fresh, eventEditor = null) }
                showToast("Event deleted", listOf(event))
            } catch (e: Exception) {
                onError(e.message ?: "Could not delete event.")
            }
        }
    }

    fun bulkDeleteEvents(ids: List<String>, onError: (String) -> Unit) {
        val classId = _uiState.value.activeClass ?: return
        if (ids.isEmpty()) return
        val deleted = _uiState.value.events.filter { ids.contains(it.id) }
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.deleteEvents(s.accessToken, classId, ids) }
                val fresh = withAuth { s -> supabase.fetchEvents(s.accessToken, classId) }
                cache.saveEventsCache(classId, fresh)
                _uiState.update { it.copy(events = fresh, showBulkDeleteDialog = false) }
                showToast("Deleted ${deleted.size} event(s)", deleted)
            } catch (e: Exception) {
                onError(e.message ?: "Could not delete selected events.")
            }
        }
    }

    fun undoDelete(items: List<CalendarEvent>) {
        val classId = _uiState.value.activeClass ?: return
        dismissToast()
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.restoreEvents(s.accessToken, classId, items) }
                val fresh = withAuth { s -> supabase.fetchEvents(s.accessToken, classId) }
                cache.saveEventsCache(classId, fresh)
                _uiState.update { it.copy(events = fresh) }
                showToast("Deletion undone")
            } catch (e: Exception) {
                showToast("Undo failed. Please check your connection.")
            }
        }
    }

    // -------- Noticeboard --------

    fun fetchNotices() {
        val classId = _uiState.value.activeClass ?: return
        val email = _uiState.value.session?.email.orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(noticesLoading = true, noticesError = null) }
            try {
                val bundle = withAuth { s -> supabase.fetchNoticeBundle(s.accessToken, classId) }
                val readIds = cache.getReadNoticeIds(classId, email)
                _uiState.update {
                    it.copy(
                        notices = bundle.notices,
                        noticeLikes = bundle.likes,
                        noticeVotes = bundle.votes,
                        readNoticeIds = readIds,
                        noticesLoading = false,
                        noticesError = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        noticesLoading = false,
                        noticesError = "Could not load notices: ${e.message ?: "Check connection"}"
                    )
                }
            }
        }
    }

    fun markAllNoticesRead() {
        val classId = _uiState.value.activeClass ?: return
        val email = _uiState.value.session?.email ?: return
        val ids = _uiState.value.notices.map { it.id }.toSet()
        cache.saveReadNoticeIds(classId, email, ids)
        _uiState.update { it.copy(readNoticeIds = ids) }
    }

    fun postNotice(
        title: String?,
        body: String?,
        isPoll: Boolean,
        pollQuestion: String?,
        pollFormat: PollFormat,
        pollOptions: List<String>,
        onResult: (String?) -> Unit
    ) {
        val s = _uiState.value.session ?: return
        val classId = s.activeClass ?: return
        if (!isPoll && body.isNullOrBlank()) {
            onResult("Enter the notice content.")
            return
        }
        if (isPoll && pollQuestion.isNullOrBlank()) {
            onResult("Enter a poll question.")
            return
        }
        if (isPoll && pollOptions.size < 2) {
            onResult("A poll needs at least two options.")
            return
        }
        viewModelScope.launch {
            try {
                val encodedQ = if (isPoll) SchedulERFormat.encodePollQuestion(pollQuestion.orEmpty(), pollFormat) else null
                withAuth { session ->
                    supabase.createNotice(
                        accessToken = session.accessToken,
                        classId = classId,
                        authorEmail = session.email,
                        authorName = session.displayName.ifBlank { session.email },
                        title = title,
                        body = body,
                        pollQuestionEncoded = encodedQ,
                        pollOptions = if (isPoll) pollOptions else null
                    )
                }
                fetchNotices()
                onResult(null)
            } catch (e: Exception) {
                onResult("Post failed: ${e.message ?: "Check your connection."}")
            }
        }
    }

    fun toggleLike(notice: NoticeItem) {
        val s = _uiState.value.session ?: return
        val classId = s.activeClass ?: return
        val alreadyLiked = _uiState.value.noticeLikes.any {
            it.noticeId == notice.id && it.userEmail.equals(s.email, ignoreCase = true)
        }
        viewModelScope.launch {
            try {
                withAuth { session ->
                    if (alreadyLiked) {
                        supabase.removeLike(session.accessToken, notice.id, session.email)
                    } else {
                        supabase.addLike(session.accessToken, classId, notice.id, session.email)
                    }
                }
                fetchNotices()
            } catch (e: Exception) {
                showToast("Like failed: ${e.message ?: "Check permissions"}")
            }
        }
    }

    fun toggleVote(notice: NoticeItem, optionIndex: Int) {
        val s = _uiState.value.session ?: return
        val classId = s.activeClass ?: return
        val existingVote = _uiState.value.noticeVotes.firstOrNull {
            it.noticeId == notice.id && it.userEmail.equals(s.email, ignoreCase = true)
        }
        viewModelScope.launch {
            try {
                withAuth { session ->
                    if (existingVote?.optionIndex == optionIndex) {
                        supabase.removeVote(session.accessToken, notice.id, session.email)
                    } else {
                        supabase.castVote(session.accessToken, classId, notice.id, session.email, optionIndex)
                    }
                }
                fetchNotices()
            } catch (e: Exception) {
                showToast("Vote failed: ${e.message ?: "Check permissions"}")
            }
        }
    }

    fun editNotice(
        notice: NoticeItem,
        titleOrQuestion: String,
        body: String?,
        options: List<String>,
        onResult: (String?) -> Unit
    ) {
        val classId = _uiState.value.activeClass ?: return
        val cleanQ = titleOrQuestion.trim()
        if (cleanQ.isBlank()) {
            onResult(if (notice.isPoll) "Poll question is required." else "Notice title is required.")
            return
        }
        if (notice.isPoll && options.size !in 2..4) {
            onResult("Enter 2 to 4 poll options.")
            return
        }
        if (!notice.isPoll && body.isNullOrBlank()) {
            onResult("Notice message is required.")
            return
        }
        viewModelScope.launch {
            try {
                val encodedQ = if (notice.isPoll) SchedulERFormat.encodePollQuestion(cleanQ, notice.pollFormat) else null
                withAuth { s ->
                    supabase.updateNotice(
                        s.accessToken, classId, notice.id, notice.isPoll, cleanQ, body?.trim(), encodedQ,
                        if (notice.isPoll) options else null
                    )
                }
                showToast("Notice updated.")
                fetchNotices()
                onResult(null)
            } catch (e: Exception) {
                onResult("Edit failed: ${e.message ?: "Check permissions"}")
            }
        }
    }

    fun togglePin(notice: NoticeItem) {
        val classId = _uiState.value.activeClass ?: return
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.toggleNoticePin(s.accessToken, classId, notice.id, !notice.isPinned) }
                fetchNotices()
            } catch (e: Exception) {
                showToast("Pin update failed: ${e.message ?: "Check admin permissions"}")
            }
        }
    }

    fun deleteNotice(notice: NoticeItem) {
        val s = _uiState.value.session ?: return
        val classId = s.activeClass ?: return
        viewModelScope.launch {
            try {
                withAuth { session ->
                    supabase.deleteNotice(session.accessToken, classId, notice.id, session.isAdmin, session.email)
                }
                showToast("Notice deleted")
                fetchNotices()
            } catch (e: Exception) {
                showToast("Could not delete notice.")
            }
        }
    }

    // -------- Timetable --------

    fun fetchTimetable() {
        val classId = _uiState.value.activeClass ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(timetableLoading = true, timetableError = null) }
            try {
                val bundle = withAuth { s -> supabase.fetchTimetable(s.accessToken, classId) }
                _uiState.update {
                    it.copy(
                        timetableEntries = bundle.entries,
                        timetableSemester = bundle.semester,
                        timetableLoading = false,
                        timetableError = null,
                        timetableInfo = if (it.isAdmin) {
                            "Admin: enter exactly “Free” in the subject field for every free period. Tap any period to edit course and faculty details."
                        } else {
                            "Select any period to view course and faculty details."
                        }
                    )
                }
                if (_uiState.value.isAdmin) fetchCommonFreeLastHourDays()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        timetableLoading = false,
                        timetableError = e.message ?: "Could not load timetable."
                    )
                }
            }
        }
    }

    fun saveSemester(semester: String) {
        val classId = _uiState.value.activeClass ?: return
        val clean = semester.trim().uppercase()
        if (clean.isNotEmpty() && !Regex("^S[1-8]$").matches(clean)) {
            showToast("Enter a semester like S6.")
            return
        }
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.saveSemester(s.accessToken, classId, clean) }
                _uiState.update { it.copy(timetableSemester = clean) }
                showToast("Semester saved.")
            } catch (e: Exception) {
                showToast("Could not save semester: ${e.message ?: "Check permissions"}")
            }
        }
    }

    fun saveCourseDetails(entry: TimetableEntry, onResult: (String?) -> Unit) {
        val classId = _uiState.value.activeClass ?: return
        val updated = entry.copy(classId = classId)
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.upsertTimetableEntries(s.accessToken, listOf(updated)) }
                _uiState.update {
                    it.copy(
                        timetableEntries = it.timetableEntries + (updated.cellKey to updated),
                        courseDetailKey = null
                    )
                }
                fetchCommonFreeLastHourDays()
                showToast("Course details saved.")
                onResult(null)
            } catch (e: Exception) {
                onResult("Save failed: ${e.message ?: "Check timetable permissions."}")
            }
        }
    }

    fun mergeOrUnmergePeriods(dayIndex: Int, startPeriod: Int, title: String, unmerge: Boolean) {
        val classId = _uiState.value.activeClass ?: return
        val cleanTitle = title.trim()
        if (!unmerge && cleanTitle.isBlank()) {
            _uiState.update { it.copy(timetableInfo = "Enter a title for the combined period.") }
            return
        }
        val key = "$dayIndex:$startPeriod"
        val current = _uiState.value.timetableEntries[key]
        val first = if (unmerge) {
            (current ?: TimetableEntry(classId, dayIndex, startPeriod)).copy(periodSpan = 1)
        } else {
            TimetableEntry(classId = classId, dayIndex = dayIndex, periodIndex = startPeriod, subject = cleanTitle, periodSpan = 2)
        }
        val second = TimetableEntry(classId = classId, dayIndex = dayIndex, periodIndex = startPeriod + 1, periodSpan = 1)
        viewModelScope.launch {
            try {
                withAuth { s -> supabase.upsertTimetableEntries(s.accessToken, listOf(first, second)) }
                _uiState.update {
                    val map = it.timetableEntries.toMutableMap()
                    map[first.cellKey] = first
                    map[second.cellKey] = second
                    it.copy(
                        timetableEntries = map,
                        timetableInfo = if (unmerge) "Periods separated."
                        else "Periods $startPeriod and ${startPeriod + 1} merged as “$cleanTitle”."
                    )
                }
                fetchCommonFreeLastHourDays()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(timetableInfo = "Could not ${if (unmerge) "unmerge" else "merge"} periods: ${e.message ?: "Check migration."}")
                }
            }
        }
    }
}
