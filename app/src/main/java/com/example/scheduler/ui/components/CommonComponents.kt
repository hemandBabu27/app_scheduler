package com.example.scheduler.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scheduler.R
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.data.model.tintColor
import com.example.scheduler.ui.ToastState
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.AccentBlueTint
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.SplashTaglineInk
import com.example.scheduler.ui.theme.TodayRed

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    val bg = when {
        primary -> AccentBlue
        else -> FillGray
    }
    val fg = when {
        primary -> BackgroundWhite
        danger -> TodayRed
        else -> AccentBlue
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) bg else bg.copy(alpha = 0.5f),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (enabled) fg else fg.copy(alpha = 0.5f),
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CategoryPill(category: String, modifier: Modifier = Modifier) {
    val color = SchedulERFormat.categoryColor(category)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tintColor(color, 0.12f),
        modifier = modifier
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EventRowCard(
    event: CalendarEvent,
    todayKey: String,
    withWhenBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val days = SchedulERFormat.daysBetween(todayKey, event.date)
    val meta = if (withWhenBadge) {
        val dateText = event.localDate?.format(SchedulERFormat.shortDay) ?: event.date
        if (event.time.isNotBlank()) "$dateText · ${SchedulERFormat.formatTime(event.time)}" else dateText
    } else {
        if (event.time.isNotBlank()) SchedulERFormat.formatTime(event.time) else "All day"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(event.color)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                CategoryPill(event.normalizedCategory)
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
                )
                if (!withWhenBadge && event.notes.isNotBlank()) {
                    Text(
                        text = if (event.notes.length > 140) event.notes.take(140) + "…" else event.notes,
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (withWhenBadge) {
                val label = when {
                    days == 0L -> "Today"
                    days == 1L -> "Tomorrow"
                    else -> "In $days days"
                }
                val bg = when {
                    days == 0L -> TodayRed
                    days <= 3L -> AccentBlueTint
                    else -> FillGray
                }
                val fg = when {
                    days == 0L -> BackgroundWhite
                    days <= 3L -> AccentBlue
                    else -> InkSecondary
                }
                Surface(shape = RoundedCornerShape(999.dp), color = bg) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(color = fg),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = LineGray, thickness = 1.dp)
    }
}

@Composable
fun NoteBanner(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = FillGray,
    textColor: Color = InkSecondary,
    borderColor: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = backgroundColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(color = textColor, fontSize = 15.sp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun SplashOverlay(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(450))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFFFDFEFF),
                            Color(0xFFEBF3FC),
                            Color(0xFFFFFFFF)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.schedul_er_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.width(260.dp)
                )
                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = SplashTaglineInk,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }
    }
}

@Composable
fun ToastBanner(
    toast: ToastState?,
    onUndo: (List<CalendarEvent>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        if (toast != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = InkPrimary,
                shadowElevation = 6.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = toast.message,
                        style = MaterialTheme.typography.bodyMedium.copy(color = BackgroundWhite)
                    )
                    if (toast.undoEvents.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { onUndo(toast.undoEvents) }) {
                            Text(
                                text = "Undo",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color(0xFF9ECBFF),
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
