package com.linkup.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class SessionStorage(context: Context) {
    private val prefs = context.getSharedPreferences("linkup_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun getDeviceId(): String {
        val existing = prefs.getString("linkup_device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = "dev_${UUID.randomUUID()}"
        prefs.edit().putString("linkup_device_id", created).apply()
        return created
    }

    fun getTheme(): String = prefs.getString("linkup_theme", "dark") ?: "dark"
    fun setTheme(theme: String) = prefs.edit().putString("linkup_theme", theme).apply()

    fun getLanguage(): String = prefs.getString("linkup_language", "en") ?: "en"
    fun setLanguage(lang: String) = prefs.edit().putString("linkup_language", lang).apply()

    fun getLastStreakDate(userId: String): String? =
        prefs.getString("linkup_streak_$userId", null)

    fun setLastStreakDate(userId: String, dateIso: String) =
        prefs.edit().putString("linkup_streak_$userId", dateIso).apply()

    fun saveSession(session: AuthSession) {
        val computedExpiresAt = if (session.expiresAt > 0L) {
            session.expiresAt
        } else {
            (System.currentTimeMillis() / 1000L) + session.expiresIn
        }
        val normalized = session.copy(expiresAt = computedExpiresAt)
        prefs.edit().putString("auth_session", json.encodeToString(normalized)).apply()
    }

    fun loadSession(): AuthSession? {
        val raw = prefs.getString("auth_session", null) ?: return null
        return try {
            json.decodeFromString<AuthSession>(raw)
        } catch (e: Exception) {
            null
        }
    }

    fun clearSession() {
        prefs.edit().remove("auth_session").apply()
    }
}