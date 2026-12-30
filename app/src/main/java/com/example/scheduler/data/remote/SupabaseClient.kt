package com.example.scheduler.data.remote

import com.example.scheduler.BuildConfig
import com.example.scheduler.data.model.AuthSession
import com.example.scheduler.data.model.CalendarEvent
import com.example.scheduler.data.model.NoticeItem
import com.example.scheduler.data.model.NoticeLike
import com.example.scheduler.data.model.NoticePollVote
import com.example.scheduler.data.model.SchedulERFormat
import com.example.scheduler.data.model.TimetableEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.TimeUnit

class SupabaseException(
    override val message: String,
    val code: String? = null,
    val status: Int? = null
) : Exception(message)

data class NoticeBundle(
    val notices: List<NoticeItem>,
    val likes: List<NoticeLike>,
    val votes: List<NoticePollVote>
)

data class TimetableBundle(
    val entries: Map<String, TimetableEntry>,
    val semester: String
)

class SupabaseClient(
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/'),
    private val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.trim()
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private suspend fun execute(
        path: String,
        method: String = "GET",
        bodyJson: String? = null,
        accessToken: String? = null,
        prefer: String? = null
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || anonKey.isBlank()) {
            throw SupabaseException("Supabase URL or publishable key is not configured.")
        }
        val builder = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer ${accessToken ?: anonKey}")
        if (prefer != null) {
            builder.header("Prefer", prefer)
        }
        val requestBody = bodyJson?.toRequestBody(jsonMedia)
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: "{}".toRequestBody(jsonMedia))
            "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody(jsonMedia))
            "PUT" -> builder.put(requestBody ?: "{}".toRequestBody(jsonMedia))
            "DELETE" -> if (requestBody != null) builder.delete(requestBody) else builder.delete()
            else -> builder.method(method, requestBody)
        }
        try {
            http.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsed = parseError(text, response.code)
                    throw parsed
                }
                response.code to text
            }
        } catch (e: SupabaseException) {
            throw e
        } catch (e: Exception) {
            throw SupabaseException("Couldn't reach the server. Check your connection.", "unavailable")
        }
    }

    private fun parseError(body: String, status: Int): SupabaseException {
        return runCatching {
            val obj = JSONObject(body)
            val msg = obj.optString("msg")
                .ifBlank { obj.optString("message") }
                .ifBlank { obj.optString("error_description") }
                .ifBlank { obj.optString("error") }
                .ifBlank { "Supabase returned HTTP $status." }
            val details = obj.optString("details")
            val hint = obj.optString("hint")
            val code = obj.optString("code").ifBlank { if (status == 401 || status == 403) "42501" else null }
            val fullMsg = buildString {
                append(msg)
                if (details.isNotBlank() && details != "null") append(" — $details")
                if (hint.isNotBlank() && hint != "null") append(" (Hint: $hint)")
            }
            SupabaseException(fullMsg, code, status)
        }.getOrElse {
            SupabaseException(
                body.ifBlank { "Supabase returned HTTP $status." },
                if (status == 401 || status == 403) "42501" else null,
                status
            )
        }
    }

    private fun parseSession(jsonText: String): AuthSession? {
        val obj = JSONObject(jsonText)
        val access = obj.optString("access_token")
        if (access.isBlank()) return null
        val refresh = obj.optString("refresh_token")
        val expiresIn = obj.optLong("expires_in", 3600L)
        val expiresAt = obj.optLong("expires_at", Instant.now().epochSecond + expiresIn)
        val user = obj.optJSONObject("user") ?: return null
        val metadata = user.optJSONObject("user_metadata")
        return AuthSession(
            accessToken = access,
            refreshToken = refresh,
            userId = user.optString("id"),
            email = user.optString("email").trim().lowercase(),
            displayName = metadata?.optString("full_name").orEmpty(),
            expiresAtEpochSeconds = expiresAt
        )
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    // -------- Auth --------

    suspend fun signInWithPassword(email: String, password: String): AuthSession {
        val payload = JSONObject().apply {
            put("email", email.trim().lowercase())
            put("password", password)
        }
        val (_, text) = execute("/auth/v1/token?grant_type=password", "POST", payload.toString())
        return parseSession(text) ?: throw SupabaseException("Sign in did not return a valid session.")
    }

    suspend fun signUp(email: String, password: String, displayName: String): AuthSession? {
        val payload = JSONObject().apply {
            put("email", email.trim().lowercase())
            put("password", password)
            put("data", JSONObject().apply {
                put("full_name", displayName.trim())
            })
        }
        val (_, text) = execute("/auth/v1/signup", "POST", payload.toString())
        return parseSession(text)
    }

    suspend fun refreshSession(refreshToken: String): AuthSession {
        val payload = JSONObject().apply { put("refresh_token", refreshToken) }
        val (_, text) = execute("/auth/v1/token?grant_type=refresh_token", "POST", payload.toString())
        return parseSession(text) ?: throw SupabaseException("Could not refresh session.")
    }

    suspend fun updateUserDisplayName(accessToken: String, displayName: String): AuthSession? {
        val payload = JSONObject().apply {
            put("data", JSONObject().apply { put("full_name", displayName.trim()) })
        }
        val (_, text) = execute("/auth/v1/user", "PUT", payload.toString(), accessToken = accessToken)
        return runCatching {
            val user = JSONObject(text)
            AuthSession(
                accessToken = accessToken,
                refreshToken = "",
                userId = user.optString("id"),
                email = user.optString("email").trim().lowercase(),
                displayName = user.optJSONObject("user_metadata")?.optString("full_name").orEmpty(),
                expiresAtEpochSeconds = 0L
            )
        }.getOrNull()
    }

    suspend fun updatePassword(accessToken: String, newPassword: String) {
        val payload = JSONObject().apply { put("password", newPassword) }
        execute("/auth/v1/user", "PUT", payload.toString(), accessToken = accessToken)
    }

    suspend fun signOut(accessToken: String) {
        runCatching {
            execute("/auth/v1/logout", "POST", "{}", accessToken = accessToken)
        }
    }

    // -------- Stats RPC --------

    suspend fun getRegisteredUserCount(): Int {
        val (_, text) = execute("/rest/v1/rpc/get_registered_user_count", "POST", "{}")
        val trimmed = text.trim()
        val total = trimmed.toIntOrNull() ?: throw SupabaseException("Invalid user count returned.")
        return (total - 4).coerceAtLeast(0)
    }

    suspend fun getCommonFreeLastHourDays(accessToken: String): List<Int> {
        val (_, text) = execute(
            "/rest/v1/rpc/get_common_free_last_hour_days",
            "POST",
            "{}",
            accessToken = accessToken
        )
        val arr = JSONArray(text)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val day = obj.optInt("day_index", -1)
                if (day in 0..4 && !contains(day)) add(day)
            }
        }
    }

    // -------- Events --------

    suspend fun fetchEvents(accessToken: String, classId: String): List<CalendarEvent> {
        val path = "/rest/v1/events?select=id,title,date,time,notes,color,category,created_at,updated_at&class_id=eq.${enc(classId)}"
        val (_, text) = execute(path, "GET", accessToken = accessToken)
        val arr = JSONArray(text)
        val list = mutableListOf<CalendarEvent>()
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            val title = v.optString("title").take(120).trim()
            val date = v.optString("date").take(10)
            if (title.isEmpty() || !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(date)) continue
            val rawTime = if (v.isNull("time")) "" else v.optString("time")
            val cleanTime = if (Regex("^\\d{2}:\\d{2}").containsMatchIn(rawTime)) rawTime.take(5) else ""
            list.add(
                CalendarEvent(
                    id = v.opt("id")?.toString().orEmpty(),
                    title = title,
                    date = date,
                    time = cleanTime,
                    notes = if (v.isNull("notes")) "" else v.optString("notes"),
                    colorHex = SchedulERFormat.normalizeColorHex(if (v.isNull("color")) null else v.optString("color")),
                    category = if (v.isNull("category")) "Custom" else v.optString("category").ifBlank { "Custom" },
                    createdAt = v.optString("created_at"),
                    updatedAt = v.optString("updated_at")
                )
            )
        }
        return list.sortedWith(SchedulERFormat::compareEvents)
    }

    suspend fun saveEvent(accessToken: String, classId: String, existingId: String?, event: CalendarEvent) {
        val row = JSONObject().apply {
            put("class_id", classId)
            put("title", event.title.trim())
            put("date", event.date)
            put("time", event.time)
            put("notes", event.notes.trim())
            put("color", SchedulERFormat.normalizeColorHex(event.colorHex))
            put("category", event.normalizedCategory)
            put("updated_at", Instant.now().toString())
        }
        if (existingId != null) {
            val (_, text) = execute(
                "/rest/v1/events?id=eq.${enc(existingId)}&class_id=eq.${enc(classId)}&select=id",
                "PATCH",
                row.toString(),
                accessToken = accessToken,
                prefer = "return=representation"
            )
            if (JSONArray(text).length() == 0) {
                throw SupabaseException("This account is not allowed to update this event.", "42501")
            }
        } else {
            execute(
                "/rest/v1/events",
                "POST",
                row.toString(),
                accessToken = accessToken,
                prefer = "return=minimal"
            )
        }
    }

    suspend fun saveEventSeries(
        accessToken: String,
        classId: String,
        dates: List<String>,
        template: CalendarEvent,
        existingId: String?
    ) {
        if (dates.isEmpty()) return
        val now = Instant.now().toString()
        val rows = dates.map { dateStr ->
            JSONObject().apply {
                put("class_id", classId)
                put("title", template.title.trim())
                put("date", dateStr)
                put("time", template.time)
                put("notes", template.notes.trim())
                put("color", SchedulERFormat.normalizeColorHex(template.colorHex))
                put("category", template.normalizedCategory)
                put("updated_at", now)
            }
        }
        if (existingId != null) {
            val first = rows.first()
            val (_, text) = execute(
                "/rest/v1/events?id=eq.${enc(existingId)}&class_id=eq.${enc(classId)}&select=id",
                "PATCH",
                first.toString(),
                accessToken = accessToken,
                prefer = "return=representation"
            )
            if (JSONArray(text).length() == 0) {
                throw SupabaseException("The original event could not be updated.", "42501")
            }
            if (rows.size > 1) {
                val arr = JSONArray()
                rows.drop(1).forEach { arr.put(it) }
                execute("/rest/v1/events", "POST", arr.toString(), accessToken = accessToken, prefer = "return=minimal")
            }
        } else {
            val arr = JSONArray()
            rows.forEach { arr.put(it) }
            execute("/rest/v1/events", "POST", arr.toString(), accessToken = accessToken, prefer = "return=minimal")
        }
    }

    suspend fun deleteEvents(accessToken: String, classId: String, ids: List<String>) {
        if (ids.isEmpty()) return
        val joined = ids.joinToString(",")
        val (_, text) = execute(
            "/rest/v1/events?id=in.(${enc(joined)})&class_id=eq.${enc(classId)}&select=id",
            "DELETE",
            accessToken = accessToken,
            prefer = "return=representation"
        )
        if (JSONArray(text).length() == 0) {
            throw SupabaseException("Not allowed to delete selected events.", "42501")
        }
    }

    suspend fun restoreEvents(accessToken: String, classId: String, items: List<CalendarEvent>) {
        if (items.isEmpty()) return
        val now = Instant.now().toString()
        val arr = JSONArray()
        items.forEach { e ->
            arr.put(JSONObject().apply {
                put("class_id", classId)
                put("title", e.title)
                put("date", e.date)
                put("time", e.time)
                put("notes", e.notes)
                put("color", SchedulERFormat.normalizeColorHex(e.colorHex))
                put("category", e.normalizedCategory)
                put("created_at", e.createdAt.ifBlank { now })
                put("updated_at", now)
            })
        }
        execute("/rest/v1/events", "POST", arr.toString(), accessToken = accessToken, prefer = "return=minimal")
    }

    // -------- Noticeboard --------

    suspend fun fetchNoticeBundle(accessToken: String, classId: String): NoticeBundle {
        val (_, noticesText) = execute(
            "/rest/v1/notices?select=*&class_id=eq.${enc(classId)}&order=created_at.desc&limit=100",
            "GET",
            accessToken = accessToken
        )
        val nArr = JSONArray(noticesText)
        val notices = mutableListOf<NoticeItem>()
        val ids = mutableListOf<String>()
        for (i in 0 until nArr.length()) {
            val n = nArr.getJSONObject(i)
            val id = n.opt("id")?.toString().orEmpty()
            ids.add(id)
            val pollOpts = mutableListOf<String>()
            val rawOpts = n.optJSONArray("poll_options")
            if (rawOpts != null) {
                for (j in 0 until rawOpts.length()) {
                    pollOpts.add(rawOpts.optString(j))
                }
            }
            notices.add(
                NoticeItem(
                    id = id,
                    classId = n.optString("class_id", classId),
                    title = if (n.isNull("title")) null else n.optString("title"),
                    body = if (n.isNull("body")) null else n.optString("body"),
                    authorEmail = n.optString("author_email"),
                    authorName = n.optString("author_name").ifBlank { "Member" },
                    createdAt = n.optString("created_at"),
                    isPinned = n.optBoolean("is_pinned", false),
                    pollQuestionRaw = if (n.isNull("poll_question")) null else n.optString("poll_question"),
                    pollOptions = pollOpts
                )
            )
        }

        if (ids.isEmpty()) return NoticeBundle(emptyList(), emptyList(), emptyList())

        val idFilter = enc(ids.joinToString(","))
        val (_, likesText) = execute(
            "/rest/v1/notice_likes?select=notice_id,user_email&notice_id=in.($idFilter)",
            "GET",
            accessToken = accessToken
        )
        val lArr = JSONArray(likesText)
        val likes = List(lArr.length()) { i ->
            val obj = lArr.getJSONObject(i)
            NoticeLike(
                noticeId = obj.opt("notice_id")?.toString().orEmpty(),
                userEmail = obj.optString("user_email")
            )
        }

        val (_, votesText) = execute(
            "/rest/v1/notice_poll_votes?select=notice_id,user_email,option_index&notice_id=in.($idFilter)",
            "GET",
            accessToken = accessToken
        )
        val vArr = JSONArray(votesText)
        val votes = List(vArr.length()) { i ->
            val obj = vArr.getJSONObject(i)
            NoticePollVote(
                noticeId = obj.opt("notice_id")?.toString().orEmpty(),
                userEmail = obj.optString("user_email"),
                optionIndex = obj.optInt("option_index", 0)
            )
        }

        val sorted = notices.sortedWith(
            compareByDescending<NoticeItem> { it.isPinned }.thenByDescending { it.createdAt }
        )
        return NoticeBundle(sorted, likes, votes)
    }

    suspend fun createNotice(
        accessToken: String,
        classId: String,
        authorEmail: String,
        authorName: String,
        title: String?,
        body: String?,
        pollQuestionEncoded: String? = null,
        pollOptions: List<String>? = null
    ) {
        val payload = JSONObject().apply {
            put("class_id", classId)
            if (pollOptions != null && pollOptions.size >= 2) {
                put("title", JSONObject.NULL)
                put("body", JSONObject.NULL)
                put("poll_question", pollQuestionEncoded)
                put("poll_options", JSONArray(pollOptions))
            } else {
                put("title", title?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                put("body", body.orEmpty())
            }
            put("author_email", authorEmail)
            put("author_name", authorName.ifBlank { authorEmail })
        }
        execute("/rest/v1/notices", "POST", payload.toString(), accessToken = accessToken, prefer = "return=minimal")
    }

    suspend fun updateNotice(
        accessToken: String,
        classId: String,
        noticeId: String,
        isPoll: Boolean,
        titleOrQuestion: String,
        body: String?,
        pollQuestionEncoded: String?,
        pollOptions: List<String>?
    ) {
        val payload = JSONObject().apply {
            if (isPoll) {
                put("title", titleOrQuestion)
                put("body", JSONObject.NULL)
                put("poll_question", pollQuestionEncoded)
                put("poll_options", JSONArray(pollOptions.orEmpty()))
            } else {
                put("title", titleOrQuestion)
                put("body", body.orEmpty())
            }
        }
        val (_, text) = execute(
            "/rest/v1/notices?id=eq.${enc(noticeId)}&class_id=eq.${enc(classId)}&select=id",
            "PATCH",
            payload.toString(),
            accessToken = accessToken,
            prefer = "return=representation"
        )
        if (JSONArray(text).length() == 0) {
            throw SupabaseException("Not permitted to edit this notice.", "42501")
        }
    }

    suspend fun toggleNoticePin(accessToken: String, classId: String, noticeId: String, pinned: Boolean) {
        val payload = JSONObject().apply { put("is_pinned", pinned) }
        val (_, text) = execute(
            "/rest/v1/notices?id=eq.${enc(noticeId)}&class_id=eq.${enc(classId)}&select=id",
            "PATCH",
            payload.toString(),
            accessToken = accessToken,
            prefer = "return=representation"
        )
        if (JSONArray(text).length() == 0) {
            throw SupabaseException("Not permitted to pin this notice.", "42501")
        }
    }

    suspend fun deleteNotice(
        accessToken: String,
        classId: String,
        noticeId: String,
        isAdmin: Boolean,
        authorEmail: String
    ) {
        val filter = buildString {
            append("/rest/v1/notices?id=eq.${enc(noticeId)}&class_id=eq.${enc(classId)}")
            if (!isAdmin) append("&author_email=eq.${enc(authorEmail)}")
            append("&select=id")
        }
        val (_, text) = execute(filter, "DELETE", accessToken = accessToken, prefer = "return=representation")
        if (JSONArray(text).length() == 0) {
            throw SupabaseException("Not allowed to delete this notice.", "42501")
        }
    }

    suspend fun addLike(accessToken: String, classId: String, noticeId: String, userEmail: String) {
        val payload = JSONObject().apply {
            put("notice_id", noticeId.toLongOrNull() ?: noticeId)
            put("user_email", userEmail)
            put("class_id", classId)
        }
        execute("/rest/v1/notice_likes", "POST", payload.toString(), accessToken = accessToken, prefer = "return=minimal")
    }

    suspend fun removeLike(accessToken: String, noticeId: String, userEmail: String) {
        execute(
            "/rest/v1/notice_likes?notice_id=eq.${enc(noticeId)}&user_email=eq.${enc(userEmail)}",
            "DELETE",
            accessToken = accessToken
        )
    }

    suspend fun castVote(accessToken: String, classId: String, noticeId: String, userEmail: String, optionIndex: Int) {
        val payload = JSONObject().apply {
            put("notice_id", noticeId.toLongOrNull() ?: noticeId)
            put("class_id", classId)
            put("user_email", userEmail)
            put("option_index", optionIndex)
        }
        execute(
            "/rest/v1/notice_poll_votes?on_conflict=notice_id,user_email",
            "POST",
            payload.toString(),
            accessToken = accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }

    suspend fun removeVote(accessToken: String, noticeId: String, userEmail: String) {
        execute(
            "/rest/v1/notice_poll_votes?notice_id=eq.${enc(noticeId)}&user_email=eq.${enc(userEmail)}",
            "DELETE",
            accessToken = accessToken
        )
    }

    // -------- Timetable --------

    suspend fun fetchTimetable(accessToken: String, classId: String): TimetableBundle {
        val tableText = try {
            execute(
                "/rest/v1/class_timetable?select=day_index,period_index,subject,course_code,faculty_name,faculty_designation,room,legend,period_span&class_id=eq.${enc(classId)}",
                "GET",
                accessToken = accessToken
            ).second
        } catch (e: SupabaseException) {
            if (e.message.contains("period_span", ignoreCase = true) || e.message.contains("schema cache", ignoreCase = true)) {
                execute(
                    "/rest/v1/class_timetable?select=day_index,period_index,subject,course_code,faculty_name,faculty_designation,room,legend&class_id=eq.${enc(classId)}",
                    "GET",
                    accessToken = accessToken
                ).second
            } else {
                throw e
            }
        }

        val arr = JSONArray(tableText)
        val entries = mutableMapOf<String, TimetableEntry>()
        for (i in 0 until arr.length()) {
            val x = arr.getJSONObject(i)
            val entry = TimetableEntry(
                classId = classId,
                dayIndex = x.optInt("day_index", 0),
                periodIndex = x.optInt("period_index", 1),
                subject = if (x.isNull("subject")) "" else x.optString("subject"),
                courseCode = if (x.isNull("course_code")) "" else x.optString("course_code"),
                facultyName = if (x.isNull("faculty_name")) "" else x.optString("faculty_name"),
                facultyDesignation = if (x.isNull("faculty_designation")) "" else x.optString("faculty_designation"),
                room = if (x.isNull("room")) "" else x.optString("room"),
                legend = if (x.isNull("legend")) "" else x.optString("legend"),
                periodSpan = x.optInt("period_span", 1).coerceIn(1, 2)
            )
            entries[entry.cellKey] = entry
        }

        val (_, settingsText) = execute(
            "/rest/v1/class_timetable_settings?select=semester&class_id=eq.${enc(classId)}",
            "GET",
            accessToken = accessToken
        )
        val sArr = JSONArray(settingsText)
        val semester = if (sArr.length() > 0 && !sArr.getJSONObject(0).isNull("semester")) {
            sArr.getJSONObject(0).optString("semester")
        } else {
            ""
        }

        return TimetableBundle(entries, semester)
    }

    suspend fun upsertTimetableEntries(accessToken: String, entries: List<TimetableEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("class_id", e.classId)
                put("day_index", e.dayIndex)
                put("period_index", e.periodIndex)
                put("subject", e.subject.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("course_code", e.courseCode.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("faculty_name", e.facultyName.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("faculty_designation", e.facultyDesignation.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("room", e.room.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("legend", e.legend.trim().ifEmpty { null } ?: JSONObject.NULL)
                put("period_span", e.periodSpan.coerceIn(1, 2))
            })
        }
        execute(
            "/rest/v1/class_timetable?on_conflict=class_id,day_index,period_index",
            "POST",
            arr.toString(),
            accessToken = accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }

    suspend fun saveSemester(accessToken: String, classId: String, semester: String) {
        val payload = JSONObject().apply {
            put("class_id", classId)
            put("semester", semester.trim().uppercase().ifEmpty { null } ?: JSONObject.NULL)
        }
        execute(
            "/rest/v1/class_timetable_settings?on_conflict=class_id",
            "POST",
            payload.toString(),
            accessToken = accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }
}
