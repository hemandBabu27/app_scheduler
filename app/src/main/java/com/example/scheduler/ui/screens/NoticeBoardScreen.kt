package com.example.scheduler.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scheduler.R
import com.example.scheduler.data.model.ClassMapping
import com.example.scheduler.data.model.NoticeItem
import com.example.scheduler.data.model.PollFormat
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.ui.SchedulERUiState
import com.example.scheduler.ui.components.SoftButton
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.PinnedBg
import com.example.scheduler.ui.theme.PinnedBorder
import com.example.scheduler.ui.theme.PinnedInk
import com.example.scheduler.ui.theme.TodayRed
import com.example.scheduler.ui.theme.UnreadBg
import com.example.scheduler.ui.theme.UnreadBorder
import com.example.scheduler.ui.theme.UnreadButtonBg
import com.example.scheduler.ui.theme.UnreadButtonInk
import com.example.scheduler.ui.theme.UnreadInk

@Composable
fun NoticeBoardScreen(
    state: SchedulERUiState,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onPostNotice: (
        title: String?,
        body: String?,
        isPoll: Boolean,
        pollQuestion: String?,
        pollFormat: PollFormat,
        pollOptions: List<String>,
        onResult: (String?) -> Unit
    ) -> Unit,
    onToggleLike: (NoticeItem) -> Unit,
    onToggleVote: (NoticeItem, Int) -> Unit,
    onEditNotice: (NoticeItem, String, String?, List<String>, (String?) -> Unit) -> Unit,
    onTogglePin: (NoticeItem) -> Unit,
    onDeleteNotice: (NoticeItem) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var pendingDelete by remember { mutableStateOf<NoticeItem?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundWhite),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SoftButton(
                        text = "← ${stringResource(R.string.action_back_calendar)}",
                        onClick = onBack,
                        modifier = Modifier.testTag("notice_back_button")
                    )
                    Text(
                        text = stringResource(R.string.nav_notice_board),
                        style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary)
                    )
                }
            }

            item {
                val headTitle = if (state.activeClass != null) {
                    "${ClassMapping.classLabel(state.activeClass)} noticeboard"
                } else {
                    stringResource(R.string.label_class_noticeboard)
                }
                val headInfo = if (state.activeClass != null) {
                    "${ClassMapping.classLabel(state.activeClass)} notices are visible only to signed-in members of this class."
                } else {
                    stringResource(R.string.label_signed_out_notices)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = headTitle,
                        style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary)
                    )
                    Text(
                        text = headInfo,
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
                    )
                }
            }

            // Unread bar
            if (state.session != null && state.activeClass != null) {
                item {
                    val unread = state.unreadNoticeCount
                    val isClear = unread == 0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isClear) FillGray else UnreadBg,
                        border = BorderStroke(1.dp, if (isClear) LineGray else UnreadBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isClear) "You’re all caught up"
                                else "$unread unread notice${if (unread == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = if (isClear) InkSecondary else UnreadInk,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            if (!isClear) {
                                Surface(
                                    onClick = onMarkAllRead,
                                    shape = RoundedCornerShape(8.dp),
                                    color = UnreadButtonBg,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("mark_all_read_button")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = "Mark all as read",
                                            style = MaterialTheme.typography.labelLarge.copy(color = UnreadButtonInk)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compose notice form
            if (state.canPostNotice) {
                item {
                    NoticeComposeForm(onPost = onPostNotice)
                }
            }

            // Notice list states
            when {
                state.session == null || state.activeClass == null -> {
                    item {
                        Text(
                            text = if (state.session == null) "Sign in to view class notices."
                            else "No class access for this account.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                }
                state.noticesError != null -> {
                    item {
                        Text(
                            text = state.noticesError,
                            style = MaterialTheme.typography.bodyMedium.copy(color = TodayRed),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                state.noticesLoading && state.notices.isEmpty() -> {
                    item {
                        Text(
                            text = "Loading notices…",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                state.notices.isEmpty() -> {
                    item {
                        Text(
                            text = "No notices posted yet.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                else -> {
                    val myEmail = state.session.email
                    items(state.notices, key = { it.id }) { notice ->
                        val isAuthor = myEmail.equals(notice.authorEmail, ignoreCase = true)
                        val ownLike = state.noticeLikes.any {
                            it.noticeId == notice.id && it.userEmail.equals(myEmail, ignoreCase = true)
                        }
                        val likeCount = state.noticeLikes.count { it.noticeId == notice.id }
                        val votes = state.noticeVotes.filter { it.noticeId == notice.id }
                        val myVoteIndex = votes.firstOrNull {
                            it.userEmail.equals(myEmail, ignoreCase = true)
                        }?.optionIndex

                        NoticeCard(
                            notice = notice,
                            isAdmin = state.isAdmin,
                            isAuthor = isAuthor,
                            ownLike = ownLike,
                            likeCount = likeCount,
                            votesByOption = votes.groupingBy { it.optionIndex }.eachCount(),
                            myVoteIndex = myVoteIndex,
                            onLike = { onToggleLike(notice) },
                            onVote = { idx -> onToggleVote(notice, idx) },
                            onEdit = { t, b, opts, cb -> onEditNotice(notice, t, b, opts, cb) },
                            onPin = { onTogglePin(notice) },
                            onDeleteClick = { pendingDelete = notice }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = BackgroundWhite,
            title = { Text("Delete notice?") },
            text = { Text("This will remove the notice from the class noticeboard.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNotice(target)
                    pendingDelete = null
                }) {
                    Text("Delete", color = TodayRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NoticeComposeForm(
    onPost: (
        title: String?,
        body: String?,
        isPoll: Boolean,
        pollQuestion: String?,
        pollFormat: PollFormat,
        pollOptions: List<String>,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var titleEnabled by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pollEnabled by remember { mutableStateOf(false) }
    var pollQuestion by remember { mutableStateOf("") }
    var pollFormat by remember { mutableStateOf(PollFormat.CHOICE) }
    var formatMenuOpen by remember { mutableStateOf(false) }
    val options = remember { mutableStateListOf("", "", "", "") }
    var starCount by remember { mutableIntStateOf(5) }
    var starMenuOpen by remember { mutableStateOf(false) }
    var scaleMin by remember { mutableStateOf("1") }
    var scaleMax by remember { mutableStateOf("5") }
    var scaleMinLabel by remember { mutableStateOf("") }
    var scaleMaxLabel by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = FillGray,
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = LineGray
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!pollEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { titleEnabled = !titleEnabled }
            ) {
                Checkbox(checked = titleEnabled, onCheckedChange = { titleEnabled = it })
                Text("Add a title (optional)", style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary))
            }
            if (titleEnabled) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    placeholder = { Text("Notice title") },
                    singleLine = true,
                    shape = RoundedCornerShape(11.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("notice_title_input")
                )
            }
            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= 2000) body = it },
                placeholder = { Text("Write a notice for your class…") },
                minLines = 2,
                shape = RoundedCornerShape(11.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("notice_body_input")
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { pollEnabled = !pollEnabled }
        ) {
            Checkbox(checked = pollEnabled, onCheckedChange = { pollEnabled = it })
            Text("Add a poll", style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary))
        }

        if (pollEnabled) {
            OutlinedTextField(
                value = pollQuestion,
                onValueChange = { if (it.length <= 160) pollQuestion = it },
                placeholder = { Text("Poll question") },
                singleLine = true,
                shape = RoundedCornerShape(11.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
            )
            Box {
                Surface(
                    onClick = { formatMenuOpen = true },
                    shape = RoundedCornerShape(11.dp),
                    color = FillGray,
                    border = BorderStroke(1.dp, LineGray),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Poll format: ${pollFormat.label}", color = InkPrimary)
                        Text("▾", color = InkSecondary)
                    }
                }
                DropdownMenu(expanded = formatMenuOpen, onDismissRequest = { formatMenuOpen = false }) {
                    listOf(PollFormat.CHOICE, PollFormat.STARS, PollFormat.SCALE).forEach { fmt ->
                        DropdownMenuItem(
                            text = { Text(fmt.label) },
                            onClick = {
                                pollFormat = fmt
                                formatMenuOpen = false
                            }
                        )
                    }
                }
            }

            when (pollFormat) {
                PollFormat.CHOICE -> {
                    options.forEachIndexed { idx, value ->
                        val hint = if (idx < 2) "Option ${idx + 1}" else "Option ${idx + 1} (optional)"
                        OutlinedTextField(
                            value = value,
                            onValueChange = { if (it.length <= 100) options[idx] = it },
                            placeholder = { Text(hint) },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                PollFormat.STARS -> {
                    Box {
                        Surface(
                            onClick = { starMenuOpen = true },
                            shape = RoundedCornerShape(11.dp),
                            color = FillGray,
                            border = BorderStroke(1.dp, LineGray),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text("$starCount stars", color = InkPrimary)
                            }
                        }
                        DropdownMenu(expanded = starMenuOpen, onDismissRequest = { starMenuOpen = false }) {
                            listOf(3, 4, 5, 10).forEach { n ->
                                DropdownMenuItem(
                                    text = { Text("$n stars") },
                                    onClick = {
                                        starCount = n
                                        starMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                PollFormat.SCALE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scaleMin,
                            onValueChange = { scaleMin = it.filter(Char::isDigit).take(2) },
                            label = { Text("Min (0–10)") },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = scaleMax,
                            onValueChange = { scaleMax = it.filter(Char::isDigit).take(2) },
                            label = { Text("Max (1–10)") },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scaleMinLabel,
                            onValueChange = { if (it.length <= 40) scaleMinLabel = it },
                            placeholder = { Text("Low label (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = scaleMaxLabel,
                            onValueChange = { if (it.length <= 40) scaleMaxLabel = it },
                            placeholder = { Text("High label (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                PollFormat.EMOJI -> {}
            }
        }

        if (errorMsg.isNotBlank()) {
            Text(errorMsg, style = MaterialTheme.typography.bodySmall.copy(color = TodayRed))
        }

        SoftButton(
            text = if (posting) "Posting…" else "Post notice",
            primary = true,
            enabled = !posting,
            onClick = {
                errorMsg = ""
                if (!pollEnabled && titleEnabled && title.trim().isEmpty()) {
                    errorMsg = "Enter the optional title or untick Add a title."
                    return@SoftButton
                }
                val builtOptions = if (pollEnabled) {
                    when (pollFormat) {
                        PollFormat.CHOICE -> options.map { it.trim() }.filter { it.isNotEmpty() }
                        PollFormat.STARS -> (1..starCount).map { "$it ⭐" }
                        PollFormat.SCALE -> {
                            val min = scaleMin.toIntOrNull()
                            val max = scaleMax.toIntOrNull()
                            if (min == null || max == null || min < 0 || max > 10 || max <= min) {
                                errorMsg = "Choose a valid scale range (0–10)."
                                return@SoftButton
                            }
                            val list = (min..max).map { it.toString() }.toMutableList()
                            if (scaleMinLabel.isNotBlank()) list[0] = "${list[0]} · ${scaleMinLabel.trim()}"
                            if (scaleMaxLabel.isNotBlank()) list[list.lastIndex] = "${list.last()} · ${scaleMaxLabel.trim()}"
                            list
                        }
                        PollFormat.EMOJI -> emptyList()
                    }
                } else emptyList()

                posting = true
                onPost(
                    if (pollEnabled || !titleEnabled) null else title.trim(),
                    if (pollEnabled) null else body.trim(),
                    pollEnabled,
                    if (pollEnabled) pollQuestion.trim() else null,
                    pollFormat,
                    builtOptions
                ) { err ->
                    posting = false
                    if (err != null) {
                        errorMsg = err
                    } else {
                        title = ""
                        titleEnabled = false
                        body = ""
                        pollEnabled = false
                        pollQuestion = ""
                        pollFormat = PollFormat.CHOICE
                        for (i in options.indices) options[i] = ""
                        scaleMin = "1"
                        scaleMax = "5"
                        scaleMinLabel = ""
                        scaleMaxLabel = ""
                    }
                }
            },
            modifier = Modifier.testTag("post_notice_button")
        )
    }
}

@Composable
private fun NoticeCard(
    notice: NoticeItem,
    isAdmin: Boolean,
    isAuthor: Boolean,
    ownLike: Boolean,
    likeCount: Int,
    votesByOption: Map<Int, Int>,
    myVoteIndex: Int?,
    onLike: () -> Unit,
    onVote: (Int) -> Unit,
    onEdit: (String, String?, List<String>, (String?) -> Unit) -> Unit,
    onPin: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var editTitle by remember(notice) {
        mutableStateOf(if (notice.isPoll) notice.pollQuestionText else notice.title.orEmpty())
    }
    var editBody by remember(notice) { mutableStateOf(notice.body.orEmpty()) }
    val editOptions = remember(notice) {
        mutableStateListOf(
            notice.pollOptions.getOrElse(0) { "" },
            notice.pollOptions.getOrElse(1) { "" },
            notice.pollOptions.getOrElse(2) { "" },
            notice.pollOptions.getOrElse(3) { "" }
        )
    }
    var editErr by remember { mutableStateOf("") }
    val likeScale by animateFloatAsState(
        targetValue = if (ownLike) 1.08f else 1f,
        animationSpec = spring(),
        label = "like_scale"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (notice.isPinned) PinnedBg else BackgroundWhite,
        border = BorderStroke(1.dp, if (notice.isPinned) PinnedBorder else LineGray),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (notice.isPinned) {
                Text(
                    text = "Pinned",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = PinnedInk,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Text(
                text = notice.authorName,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            if (!notice.isPoll && (!notice.title.isNullOrBlank() || !notice.body.isNullOrBlank())) {
                val text = buildString {
                    if (!notice.title.isNullOrBlank()) append("${notice.title} — ")
                    append(notice.body.orEmpty())
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary)
                )
            }

            if (notice.isPoll && !editing) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FillGray,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = notice.pollQuestionText.ifBlank { "Poll" },
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        notice.pollOptions.forEachIndexed { idx, opt ->
                            val count = votesByOption[idx] ?: 0
                            val voted = myVoteIndex == idx
                            Surface(
                                onClick = { onVote(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (voted) Color(0xFFE5F1FF) else BackgroundWhite,
                                border = BorderStroke(1.dp, if (voted) AccentBlue else LineGray),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (voted) AccentBlue else InkPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (voted) AccentBlue else InkSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (editing) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FillGray,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (notice.isPoll) "Poll question" else "Notice title",
                            style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
                        )
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (notice.isPoll) {
                            Text(
                                text = "Poll options (2–4)",
                                style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
                            )
                            editOptions.forEachIndexed { idx, value ->
                                OutlinedTextField(
                                    value = value,
                                    onValueChange = { editOptions[idx] = it },
                                    placeholder = { Text("Option ${idx + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
                            )
                            OutlinedTextField(
                                value = editBody,
                                onValueChange = { editBody = it },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (editErr.isNotBlank()) {
                            Text(editErr, style = MaterialTheme.typography.bodySmall.copy(color = TodayRed))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftButton(
                                text = "Save",
                                primary = true,
                                onClick = {
                                    editErr = ""
                                    val opts = editOptions.map { it.trim() }.filter { it.isNotEmpty() }
                                    onEdit(editTitle, if (notice.isPoll) null else editBody, opts) { err ->
                                        if (err != null) editErr = err else editing = false
                                    }
                                }
                            )
                            SoftButton(text = "Cancel", onClick = { editing = false })
                        }
                    }
                }
            }

            Text(
                text = SchedulERFormat.formatTimestamp(notice.createdAt),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = InkSecondary,
                    fontSize = 10.sp
                ),
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            // Actions row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = onLike,
                    shape = RoundedCornerShape(10.dp),
                    color = if (ownLike) Color(0xFFE5F1FF) else FillGray,
                    border = if (ownLike) BorderStroke(1.dp, AccentBlue) else null,
                    modifier = Modifier.heightIn(min = 48.dp).scale(likeScale)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = "${if (ownLike) "Liked" else "Like"} · $likeCount",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                if (isAdmin || isAuthor) {
                    SoftButton(text = "Edit", onClick = { editing = !editing })
                }
                if (isAdmin) {
                    SoftButton(text = if (notice.isPinned) "Unpin" else "Pin", onClick = onPin)
                }
                if (isAdmin || isAuthor) {
                    SoftButton(text = "Delete", danger = true, onClick = onDeleteClick)
                }
            }
        }
    }
}
