package com.example.scheduler.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.scheduler.MainActivity
import com.example.scheduler.R
import com.example.scheduler.data.local.LocalCache
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.SchedulERFormat

object NotificationHelper {
    private const val CHANNEL_ID = "scheduler_reminders"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Event reminders & updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "14-day, 1-day, event-day reminders and class event updates."
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun scanAndNotify(
        context: Context,
        cache: LocalCache,
        email: String,
        classId: String,
        events: List<CalendarEvent>,
        previousSignatures: Map<String, String>,
        hadBaseline: Boolean
    ): Map<String, String> {
        val newSignatures = events.associate { it.id to signature(it) }
        if (!cache.isLocalNotificationsEnabled(classId) || !hasPermission(context)) {
            return newSignatures
        }

        ensureChannel(context)
        val today = SchedulERFormat.todayKey()
        events.forEach { e ->
            val days = SchedulERFormat.daysBetween(today, e.date)
            if (days == 14L || days == 1L || days == 0L) {
                val kind = if (days == 0L) "today" else "reminder_$days"
                notifyOnce(context, cache, email, classId, e, kind)
            }
            if (hadBaseline) {
                val prev = previousSignatures[e.id]
                when {
                    prev == null -> notifyOnce(context, cache, email, classId, e, "new")
                    prev != newSignatures[e.id] -> notifyOnce(context, cache, email, classId, e, "updated")
                }
            }
        }
        return newSignatures
    }

    private fun signature(e: CalendarEvent): String =
        listOf(e.title, e.date, e.time, e.notes, e.category).joinToString("|")

    private fun notifyOnce(
        context: Context,
        cache: LocalCache,
        email: String,
        classId: String,
        event: CalendarEvent,
        kind: String
    ) {
        val key = "$email:$classId:${event.id}:${event.date}:$kind"
        if (cache.hasNotified(key)) return
        cache.markNotified(key)

        val heading = when {
            kind == "updated" -> "Event updated"
            kind == "new" -> "New class event"
            kind == "today" -> "Event today"
            else -> "Upcoming event reminder"
        }
        val details = buildList {
            add(event.title)
            event.localDate?.let { add("Date: ${it.format(SchedulERFormat.fullDay)}") }
            add("Time: ${if (event.time.isNotBlank()) SchedulERFormat.formatTime(event.time) else "Not specified"}")
            add("Category: ${event.normalizedCategory}")
            if (event.notes.isNotBlank()) add("Details: ${event.notes}")
        }.joinToString("\n")

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(heading)
            .setContentText(event.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(key.hashCode(), notification)
        }
    }
}
