package com.example.scheduler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduler.data.model.AppDestination
import com.example.scheduler.ui.SchedulERViewModel
import com.example.scheduler.ui.components.SplashOverlay
import com.example.scheduler.ui.components.ToastBanner
import com.example.scheduler.ui.dialogs.AuthDialog
import com.example.scheduler.ui.dialogs.BulkDeleteDialog
import com.example.scheduler.ui.dialogs.CourseDetailDialog
import com.example.scheduler.ui.dialogs.EventEditorDialog
import com.example.scheduler.ui.dialogs.MonthlyReportDialog
import com.example.scheduler.ui.dialogs.ProfileDialog
import com.example.scheduler.ui.screens.CalendarScreen
import com.example.scheduler.ui.screens.NoticeBoardScreen
import com.example.scheduler.ui.screens.TimetableScreen
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.SchedulERTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SchedulERTheme {
                SchedulERApp()
            }
        }
    }
}

@Composable
private fun SchedulERApp(viewModel: SchedulERViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = BackgroundWhite,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.destination) {
                AppDestination.Calendar -> {
                    CalendarScreen(
                        state = state,
                        onNavigate = viewModel::navigate,
                        onPrevMonth = viewModel::prevMonth,
                        onNextMonth = viewModel::nextMonth,
                        onToday = viewModel::goToToday,
                        onJumpToYearMonth = viewModel::jumpToYearMonth,
                        onSelectDate = viewModel::selectDate,
                        onToggleCategory = viewModel::toggleCategoryFilter,
                        onOpenAuth = viewModel::openAuthDialog,
                        onOpenProfile = viewModel::openProfileDialog,
                        onOpenMonthlyReport = viewModel::openMonthlyReportDialog,
                        onOpenAddEvent = viewModel::openNewEventEditor,
                        onOpenBulkDelete = viewModel::openBulkDeleteDialog,
                        onOpenEvent = viewModel::openEventViewerOrEditor
                    )
                }
                AppDestination.NoticeBoard -> {
                    NoticeBoardScreen(
                        state = state,
                        onBack = { viewModel.navigate(AppDestination.Calendar) },
                        onMarkAllRead = viewModel::markAllNoticesRead,
                        onPostNotice = viewModel::postNotice,
                        onToggleLike = viewModel::toggleLike,
                        onToggleVote = viewModel::toggleVote,
                        onEditNotice = viewModel::editNotice,
                        onTogglePin = viewModel::togglePin,
                        onDeleteNotice = viewModel::deleteNotice
                    )
                }
                AppDestination.Timetable -> {
                    TimetableScreen(
                        state = state,
                        onBack = { viewModel.navigate(AppDestination.Calendar) },
                        onSaveSemester = viewModel::saveSemester,
                        onOpenCourseDetail = viewModel::openCourseDetail,
                        onMergeOrUnmerge = viewModel::mergeOrUnmergePeriods
                    )
                }
            }

            // Dialogs / overlays
            if (state.showAuthDialog) {
                AuthDialog(
                    initialEmail = state.lastEmail,
                    onDismiss = viewModel::closeAuthDialog,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp
                )
            }

            if (state.showProfileDialog && state.session != null) {
                ProfileDialog(
                    session = state.session!!,
                    notificationsEnabled = state.notificationsEnabled,
                    onDismiss = viewModel::closeProfileDialog,
                    onSaveName = viewModel::updateDisplayName,
                    onSavePassword = viewModel::updatePassword,
                    onToggleNotifications = viewModel::setLocalNotificationsEnabled,
                    onSignOut = viewModel::signOut
                )
            }

            state.eventEditor?.let { editor ->
                EventEditorDialog(
                    editorState = editor,
                    existingCategories = state.allCategoryNames,
                    isSignedIn = state.session != null,
                    onDismiss = viewModel::closeEventEditor,
                    onOpenSignIn = {
                        viewModel.closeEventEditor()
                        viewModel.openAuthDialog()
                    },
                    onSave = viewModel::saveEvent,
                    onDelete = viewModel::deleteEvent
                )
            }

            if (state.showBulkDeleteDialog) {
                BulkDeleteDialog(
                    events = state.events,
                    onDismiss = viewModel::closeBulkDeleteDialog,
                    onConfirmDelete = viewModel::bulkDeleteEvents
                )
            }

            if (state.showMonthlyReportDialog) {
                MonthlyReportDialog(
                    state = state,
                    onDismiss = viewModel::closeMonthlyReportDialog,
                    onToggleCategory = viewModel::toggleCategoryFilter,
                    onCopied = { msg -> viewModel.showToast(msg) }
                )
            }

            state.courseDetailKey?.let { key ->
                CourseDetailDialog(
                    cellKey = key,
                    existing = state.timetableEntries[key],
                    classId = state.activeClass.orEmpty(),
                    isAdmin = state.isAdmin,
                    onDismiss = viewModel::closeCourseDetail,
                    onSave = viewModel::saveCourseDetails
                )
            }

            ToastBanner(
                toast = state.toast,
                onUndo = viewModel::undoDelete,
                onDismiss = viewModel::dismissToast,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    SplashOverlay(visible = state.showSplash)
}
