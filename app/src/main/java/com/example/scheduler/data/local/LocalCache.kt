package com.example.scheduler.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.scheduler.data.model.AuthSession
import com.example.scheduler.data.model.CalendarEvent
import org.json.JSONArray
import org.json.JSONObject

class LocalCache(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("schedul_er_prefs", Context.MODE_PRIVATE)

    fun saveSession(session: AuthSession?) {
        prefs.edit().apply {
            if (session == null) {
                remove(KEY_SESSION)
            } else {
                val obj = JSONObject().apply {
                    put("access_token", session.accessToken)
                    put("refresh_token", session.refreshToken)
                    put("user_id", session.userId)
                    put("email", session.email)
                    put("display_name", session.displayName)
                    put("expires_at", session.expiresAtEpochSeconds)
                }
                putString(KEY_SESSION, obj.toString())
                putString(KEY_LAST_EMAIL, session.email)
            }
            apply()
        }
    }

    fun loadSession(): AuthSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            AuthSession(
                accessToken = obj.getString("access_token"),
                refreshToken = obj.getString("refresh_token"),
                userId = obj.getString("user_id"),
                email = obj.getString("email"),
                displayName = obj.optString("display_name", ""),
                expiresAtEpochSeconds = obj.optLong("expires_at", 0L)
            )
        }.getOrNull()
    }

    fun getLastEmail(): String = prefs.getString(KEY_LAST_EMAIL, "").orEmpty()

    fun saveEventsCache(classId: String, events: List<CalendarEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("date", e.date)
                put("time", e.time)
                put("notes", e.notes)
                put("color", e.colorHex)
                put("category", e.category)
                put("createdAt", e.createdAt)
                put("updatedAt", e.updatedAt)
            })
        }
        prefs.edit().putString("calendar_cache_$classId", arr.toString()).apply()
    }

    fun loadEventsCache(classId: String): List<CalendarEvent> {
        val raw = prefs.getString("calendar_cache_$classId", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                CalendarEvent(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    date = obj.optString("date"),
                    time = obj.optString("time"),
                    notes = obj.optString("notes"),
                    colorHex = obj.optString("color", "#007aff"),
                    category = obj.optString("category", "Custom"),
                    createdAt = obj.optString("createdAt"),
                    updatedAt = obj.optString("updatedAt")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getReadNoticeIds(classId: String, email: String): Set<String> {
        val key = noticeReadKey(classId, email)
        val raw = prefs.getString(key, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) add(arr.optString(i))
            }
        }.getOrDefault(emptySet())
    }

    fun saveReadNoticeIds(classId: String, email: String, ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(noticeReadKey(classId, email), arr.toString()).apply()
    }

    fun getSplashShownDay(): String = prefs.getString(KEY_SPLASH_DAY, "").orEmpty()

    fun setSplashShownDay(dayKey: String) {
        prefs.edit().putString(KEY_SPLASH_DAY, dayKey).apply()
    }

    fun isLocalNotificationsEnabled(classId: String?): Boolean {
        val key = "local_notify_${classId.orEmpty()}"
        return prefs.getBoolean(key, false)
    }

    fun setLocalNotificationsEnabled(classId: String?, enabled: Boolean) {
        val key = "local_notify_${classId.orEmpty()}"
        prefs.edit().putBoolean(key, enabled).apply()
    }

    fun hasNotified(key: String): Boolean = prefs.getBoolean("notif_$key", false)

    fun markNotified(key: String) {
        prefs.edit().putBoolean("notif_$key", true).apply()
    }

    private fun noticeReadKey(classId: String, email: String): String =
        "notice_read_${classId}_${email.trim().lowercase()}"

    companion object {
        private const val KEY_SESSION = "supabase_session"
        private const val KEY_LAST_EMAIL = "last_email"
        private const val KEY_SPLASH_DAY = "splash_shown_day"
    }
}
