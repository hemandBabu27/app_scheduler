package com.example.scheduler.data.model

import androidx.compose.ui.graphics.Color
import com.example.scheduler.ui.theme.AvatarAdminRed
import com.example.scheduler.ui.theme.AvatarEr27
import com.example.scheduler.ui.theme.AvatarEr28
import com.example.scheduler.ui.theme.AvatarEr29
import com.example.scheduler.ui.theme.AvatarEr30
import com.example.scheduler.ui.theme.AvatarFallback
import com.example.scheduler.ui.theme.ColorBlue
import com.example.scheduler.ui.theme.ColorOrange
import com.example.scheduler.ui.theme.ColorPurple
import com.example.scheduler.ui.theme.ColorRed
import com.example.scheduler.ui.theme.TimetableEmptyGray
import com.example.scheduler.ui.theme.TimetableFreeGreen
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

const val REMIND_DAYS = 14

enum class AppDestination {
    Calendar,
    NoticeBoard,
    Timetable
}

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val displayName: String,
    val expiresAtEpochSeconds: Long
) {
    val activeClass: String? get() = ClassMapping.classForEmail(email)
    val isAdmin: Boolean get() = activeClass != null && ClassMapping.isAdminEmail(email)
    val canPostNotice: Boolean get() = activeClass != null
    val avatarColor: Color get() = ClassMapping.avatarColor(activeClass, isAdmin)
    val initial: String
        get() = displayName.trim().ifEmpty { email.ifEmpty { "U" } }.first().uppercaseChar().toString()
}

data class CalendarEvent(
    val id: String,
    val title: String,
    val date: String, // yyyy-MM-dd
    val time: String = "", // HH:mm or empty
    val notes: String = "",
    val colorHex: String = "#007aff",
    val category: String = "Custom",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    val localDate: LocalDate?
        get() = runCatching { LocalDate.parse(date) }.getOrNull()

    val normalizedCategory: String
        get() = category.trim().ifEmpty { "Custom" }

    val color: Color
        get() = parseHexColor(colorHex)

    val categoryColor: Color
        get() = SchedulERFormat.categoryColor(normalizedCategory)
}

enum class PollFormat(val wire: String, val label: String) {
    CHOICE("choice", "Multiple choice"),
    STARS("stars", "Star rating"),
    SCALE("scale", "Linear scale"),
    EMOJI("emoji", "Emoji");

    companion object {
        fun fromRaw(rawQuestion: String?): PollFormat {
            val match = Regex("^\\[\\[se:(choice|stars|scale|emoji)]]").find(rawQuestion.orEmpty())
            val key = match?.groupValues?.getOrNull(1) ?: "choice"
            return entries.firstOrNull { it.wire == key } ?: CHOICE
        }
    }
}

data class NoticeItem(
    val id: String,
    val classId: String,
    val title: String?,
    val body: String?,
    val authorEmail: String,
    val authorName: String,
    val createdAt: String,
    val isPinned: Boolean = false,
    val pollQuestionRaw: String? = null,
    val pollOptions: List<String> = emptyList()
) {
    val isPoll: Boolean get() = pollOptions.size >= 2
    val pollFormat: PollFormat get() = PollFormat.fromRaw(pollQuestionRaw)
    val pollQuestionText: String
        get() = pollQuestionRaw.orEmpty().replace(Regex("^\\[\\[se:(?:choice|stars|scale|emoji)]]"), "")
}

data class NoticeLike(
    val noticeId: String,
    val userEmail: String
)

data class NoticePollVote(
    val noticeId: String,
    val userEmail: String,
    val optionIndex: Int
)

data class TimetableEntry(
    val classId: String,
    val dayIndex: Int, // 0..4 (Mon..Fri)
    val periodIndex: Int, // 1..7
    val subject: String = "",
    val courseCode: String = "",
    val facultyName: String = "",
    val facultyDesignation: String = "",
    val room: String = "",
    val legend: String = "",
    val periodSpan: Int = 1
) {
    val cellKey: String get() = "$dayIndex:$periodIndex"
}

object ClassMapping {
    private val adminEmailMap = mapOf(
        "er27@gmail.com" to "23",
        "er28@gmail.com" to "24",
        "er29@gmail.com" to "25",
        "er30@gmail.com" to "26"
    )

    private val studentEmailRegex = Regex("^(23|24|25|26).+@tkmce[.]ac[.]in$")

    val timetableDays = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
    val timetableShortDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri")

    fun classForEmail(rawEmail: String?): String? {
        val email = rawEmail.orEmpty().trim().lowercase(Locale.ROOT)
        adminEmailMap[email]?.let { return it }
        return studentEmailRegex.find(email)?.groupValues?.getOrNull(1)
    }

    fun isAdminEmail(rawEmail: String?): Boolean {
        val email = rawEmail.orEmpty().trim().lowercase(Locale.ROOT)
        return adminEmailMap.containsKey(email)
    }

    fun isValidStudentSignupEmail(rawEmail: String?): Boolean {
        val email = rawEmail.orEmpty().trim().lowercase(Locale.ROOT)
        return studentEmailRegex.matches(email)
    }

    fun classLabel(classId: String?): String = when (classId) {
        "23" -> "ER-27"
        "24" -> "ER-28"
        "25" -> "ER-29"
        "26" -> "ER-30"
        null -> ""
        else -> "Class $classId"
    }

    fun avatarColor(classId: String?, isAdmin: Boolean): Color {
        if (isAdmin) return AvatarAdminRed
        return when (classId) {
            "23" -> AvatarEr27
            "24" -> AvatarEr28
            "25" -> AvatarEr29
            "26" -> AvatarEr30
            else -> AvatarFallback
        }
    }
}

object SchedulERFormat {
    private val indianLocale = Locale("en", "IN")
    val isoDate: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    val monthOnly: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM", indianLocale)
    val monthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", indianLocale)
    val longDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", indianLocale)
    val shortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", indianLocale)
    val fullDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", indianLocale)
    val time12Hour: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", indianLocale)

    private val legacyColors = mapOf(
        "blue" to "#007aff",
        "red" to "#ff3b30",
        "orange" to "#ff9500",
        "green" to "#34c759",
        "purple" to "#af52de",
        "gray" to "#8e8e93"
    )

    val builtInCategories = listOf("Assignment", "Exam", "Presentation")

    fun todayKey(): String = LocalDate.now().format(isoDate)

    fun daysBetween(fromKey: String, toKey: String): Long {
        val from = runCatching { LocalDate.parse(fromKey) }.getOrNull() ?: return 0
        val to = runCatching { LocalDate.parse(toKey) }.getOrNull() ?: return 0
        return ChronoUnit.DAYS.between(from, to)
    }

    fun formatTime(time24: String): String {
        if (time24.isBlank()) return ""
        return runCatching {
            val clean = if (time24.length >= 5) time24.substring(0, 5) else time24
            LocalTime.parse(clean).format(time12Hour).uppercase(Locale.US)
        }.getOrDefault(time24)
    }

    fun normalizeColorHex(raw: String?): String {
        val v = raw.orEmpty().trim().lowercase(Locale.ROOT)
        legacyColors[v]?.let { return it }
        return if (Regex("^#[0-9a-f]{6}$").matches(v)) v else "#007aff"
    }

    fun categoryColor(name: String): Color = when (name.trim().lowercase(Locale.ROOT)) {
        "assignment" -> ColorRed
        "exam" -> ColorOrange
        "presentation" -> ColorBlue
        else -> ColorPurple
    }

    fun encodePollQuestion(question: String, format: PollFormat): String {
        return "[[se:${format.wire}]]${question.trim()}"
    }

    fun eventStatus(dateKey: String, today: String = todayKey()): EventWindowStatus {
        val d = daysBetween(today, dateKey)
        return when {
            d < 0 -> EventWindowStatus.PAST
            d <= REMIND_DAYS -> EventWindowStatus.REMINDER
            else -> EventWindowStatus.FAR
        }
    }

    fun compareEvents(a: CalendarEvent, b: CalendarEvent): Int {
        val dc = a.date.compareTo(b.date)
        if (dc != 0) return dc
        val tc = a.time.compareTo(b.time)
        if (tc != 0) return tc
        return a.title.compareTo(b.title, ignoreCase = true)
    }

    fun formatTimestamp(isoString: String): String {
        return runCatching {
            val instant = java.time.OffsetDateTime.parse(isoString).toLocalDateTime()
            instant.format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", indianLocale))
        }.getOrElse {
            isoString.replace("T", " ").take(16)
        }
    }

    /**
     * Exact port of timetableSubjectStyle from index.html using FNV-1a 32-bit hashing.
     */
    fun timetableSubjectColor(subject: String?): Color {
        val value = subject.orEmpty().trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        if (value.isEmpty()) return TimetableEmptyGray
        if (value == "free") return TimetableFreeGreen
        var hash = 2166136261L.toInt()
        for (ch in value) {
            hash = hash xor ch.code
            hash *= 16777619
        }
        val unsigned = hash.toLong() and 0xFFFFFFFFL
        val hue = (unsigned.toDouble() / 4294967296.0) * 360.0
        val saturation = (84 + ((unsigned ushr 8) % 9L)).toFloat() / 100f
        val lightness = (40 + ((unsigned ushr 16) % 8L)).toFloat() / 100f
        return Color.hsl(hue.toFloat(), saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))
    }
}

enum class EventWindowStatus {
    PAST,
    REMINDER,
    FAR
}

fun parseHexColor(hex: String): Color {
    val clean = SchedulERFormat.normalizeColorHex(hex).removePrefix("#")
    return runCatching {
        Color(clean.toLong(16) or 0xFF000000L)
    }.getOrDefault(ColorBlue)
}

fun tintColor(color: Color, alpha: Float = 0.14f): Color {
    return Color(
        red = color.red * alpha + (1f - alpha),
        green = color.green * alpha + (1f - alpha),
        blue = color.blue * alpha + (1f - alpha),
        alpha = 1f
    )
}
