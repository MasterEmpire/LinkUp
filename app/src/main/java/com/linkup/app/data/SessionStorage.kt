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

        fun saveBooksCatalog(books: List<BookItem>) {
        prefs.edit()
            .putString("linkup_books_catalog", json.encodeToString(books))
            .putLong("linkup_books_catalog_ts", System.currentTimeMillis())
            .apply()
    }

    fun loadBooksCatalog(maxAgeMs: Long = 6 * 60 * 60 * 1000L): Pair<List<BookItem>, Boolean> {
        val raw = prefs.getString("linkup_books_catalog", null) ?: return emptyList<BookItem>() to false
        val ts = prefs.getLong("linkup_books_catalog_ts", 0L)
        return try {
            val list = json.decodeFromString<List<BookItem>>(raw)
            val isFresh = list.isNotEmpty() && (System.currentTimeMillis() - ts) < maxAgeMs
            list to isFresh
        } catch (_: Exception) {
            emptyList<BookItem>() to false
        }
    }

    fun saveUniversitiesCatalog(unis: List<UniversityItem>) {
        prefs.edit()
            .putString("linkup_universities_catalog", json.encodeToString(unis))
            .putLong("linkup_universities_catalog_ts", System.currentTimeMillis())
            .apply()
    }

    fun loadUniversitiesCatalog(maxAgeMs: Long = 6 * 60 * 60 * 1000L): Pair<List<UniversityItem>, Boolean> {
        val raw = prefs.getString("linkup_universities_catalog", null) ?: return emptyList<UniversityItem>() to false
        val ts = prefs.getLong("linkup_universities_catalog_ts", 0L)
        return try {
            val list = json.decodeFromString<List<UniversityItem>>(raw)
            val isFresh = list.isNotEmpty() && (System.currentTimeMillis() - ts) < maxAgeMs
            list to isFresh
        } catch (_: Exception) {
            emptyList<UniversityItem>() to false
        }
    }

    fun saveLastReadBook(book: LastReadBook) {
        prefs.edit().putString("linkup_last_book", json.encodeToString(book)).apply()
    }

    fun loadLastReadBook(): LastReadBook? {
        val raw = prefs.getString("linkup_last_book", null) ?: return null
        return try {
            json.decodeFromString<LastReadBook>(raw)
        } catch (_: Exception) {
            null
        }
    }
    fun getExamGradingMode(): String? = prefs.getString("linkup_exam_grading_mode", null)

    fun setExamGradingMode(mode: String) {
        prefs.edit().putString("linkup_exam_grading_mode", mode).apply()
    }
    fun getLastFlashcardChapter(courseCode: String): String? =
        prefs.getString("linkup_fc_ch_$courseCode", null)

    fun setLastFlashcardChapter(courseCode: String, chapterTitle: String) {
        prefs.edit().putString("linkup_fc_ch_$courseCode", chapterTitle).apply()
    }

    fun saveFlashcardChapters(courseCode: String, chapters: List<FlashcardChapterItem>) {
        prefs.edit()
            .putString("linkup_fc_chapters_$courseCode", json.encodeToString(chapters))
            .putLong("linkup_fc_chapters_ts_$courseCode", System.currentTimeMillis())
            .apply()
    }

    fun loadFlashcardChapters(courseCode: String, maxAgeMs: Long = 6 * 60 * 60 * 1000L): List<FlashcardChapterItem>? {
        val raw = prefs.getString("linkup_fc_chapters_$courseCode", null) ?: return null
        val ts = prefs.getLong("linkup_fc_chapters_ts_$courseCode", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try {
            json.decodeFromString<List<FlashcardChapterItem>>(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun saveExamsCatalog(exams: List<ExamItem>) {
        prefs.edit()
            .putString("linkup_exams_catalog_v1", json.encodeToString(exams))
            .putLong("linkup_exams_catalog_ts", System.currentTimeMillis())
            .apply()
    }

    fun loadExamsCatalog(maxAgeMs: Long = 6 * 60 * 60 * 1000L): Pair<List<ExamItem>, Boolean> {
        val raw = prefs.getString("linkup_exams_catalog_v1", null) ?: return emptyList<ExamItem>() to false
        val ts = prefs.getLong("linkup_exams_catalog_ts", 0L)
        return try {
            val list = json.decodeFromString<List<ExamItem>>(raw)
            val fresh = list.isNotEmpty() && (System.currentTimeMillis() - ts) < maxAgeMs
            list to fresh
        } catch (_: Exception) {
            emptyList<ExamItem>() to false
        }
    }
    fun getDraft(key: String): String =
        prefs.getString("linkup_draft_$key", "") ?: ""

    fun setDraft(key: String, text: String) {
        if (text.isBlank()) prefs.edit().remove("linkup_draft_$key").apply()
        else prefs.edit().putString("linkup_draft_$key", text).apply()
    }

    fun getDraftPreview(vararg keys: String?): String {
        for (k in keys) {
            if (k.isNullOrBlank()) continue
            val v = getDraft(k).trim()
            if (v.isNotEmpty()) return v
        }
        return ""
    }
    fun saveProfileCompletion(userId: String, status: ProfileCompletionStatus) {
        prefs.edit().putString("linkup_profile_comp_$userId", json.encodeToString(status)).apply()
    }

    fun loadProfileCompletion(userId: String): ProfileCompletionStatus? {
        val raw = prefs.getString("linkup_profile_comp_$userId", null) ?: return null
        return try { json.decodeFromString<ProfileCompletionStatus>(raw) } catch (_: Exception) { null }
    }

    fun saveObservatoryRating(userId: String, rating: Int) {
        prefs.edit()
            .putInt("linkup_obs_rating_$userId", rating)
            .putLong("linkup_obs_rating_ts_$userId", System.currentTimeMillis())
            .apply()
    }

    fun loadObservatoryRating(userId: String, maxAgeMs: Long = 5 * 60 * 1000L): Pair<Int?, Boolean> {
        val key = "linkup_obs_rating_$userId"
        if (!prefs.contains(key)) return null to false
        val value = prefs.getInt(key, 0)
        val ts = prefs.getLong("linkup_obs_rating_ts_$userId", 0L)
        return value to ((System.currentTimeMillis() - ts) < maxAgeMs)
    }

    fun savePaymentMethods(methods: PaymentMethodsResponse) {
        prefs.edit()
            .putString("linkup_payment_methods_v1", json.encodeToString(methods))
            .putLong("linkup_payment_methods_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadPaymentMethods(maxAgeMs: Long = 15 * 60 * 1000L): PaymentMethodsResponse? {
        val raw = prefs.getString("linkup_payment_methods_v1", null) ?: return null
        val ts = prefs.getLong("linkup_payment_methods_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<PaymentMethodsResponse>(raw) } catch (_: Exception) { null }
    }

    fun saveMembershipQuote(quote: MembershipQuoteResponse) {
        prefs.edit()
            .putString("linkup_membership_quote_v1", json.encodeToString(quote))
            .putLong("linkup_membership_quote_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadMembershipQuote(maxAgeMs: Long = 15 * 60 * 1000L): MembershipQuoteResponse? {
        val raw = prefs.getString("linkup_membership_quote_v1", null) ?: return null
        val ts = prefs.getLong("linkup_membership_quote_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<MembershipQuoteResponse>(raw) } catch (_: Exception) { null }
    }
    fun saveProfileCompletion(userId: String, status: ProfileCompletionStatus) {
        prefs.edit().putString("linkup_profile_comp_$userId", json.encodeToString(status)).apply()
    }

    fun loadProfileCompletion(userId: String): ProfileCompletionStatus? {
        val raw = prefs.getString("linkup_profile_comp_$userId", null) ?: return null
        return try { json.decodeFromString<ProfileCompletionStatus>(raw) } catch (_: Exception) { null }
    }

    fun saveObservatoryRating(userId: String, rating: Int) {
        prefs.edit()
            .putInt("linkup_obs_rating_$userId", rating)
            .putLong("linkup_obs_rating_ts_$userId", System.currentTimeMillis())
            .apply()
    }

    fun loadObservatoryRating(userId: String, maxAgeMs: Long = 5 * 60 * 1000L): Pair<Int?, Boolean> {
        val key = "linkup_obs_rating_$userId"
        if (!prefs.contains(key)) return null to false
        val value = prefs.getInt(key, 0)
        val ts = prefs.getLong("linkup_obs_rating_ts_$userId", 0L)
        return value to ((System.currentTimeMillis() - ts) < maxAgeMs)
    }

    fun savePaymentMethods(methods: PaymentMethodsResponse) {
        prefs.edit()
            .putString("linkup_payment_methods_v1", json.encodeToString(methods))
            .putLong("linkup_payment_methods_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadPaymentMethods(maxAgeMs: Long = 15 * 60 * 1000L): PaymentMethodsResponse? {
        val raw = prefs.getString("linkup_payment_methods_v1", null) ?: return null
        val ts = prefs.getLong("linkup_payment_methods_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<PaymentMethodsResponse>(raw) } catch (_: Exception) { null }
    }

    fun saveMembershipQuote(quote: MembershipQuoteResponse) {
        prefs.edit()
            .putString("linkup_membership_quote_v1", json.encodeToString(quote))
            .putLong("linkup_membership_quote_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadMembershipQuote(maxAgeMs: Long = 15 * 60 * 1000L): MembershipQuoteResponse? {
        val raw = prefs.getString("linkup_membership_quote_v1", null) ?: return null
        val ts = prefs.getLong("linkup_membership_quote_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<MembershipQuoteResponse>(raw) } catch (_: Exception) { null }
    }
    fun saveProfileCompletion(userId: String, status: ProfileCompletionStatus) {
        prefs.edit().putString("linkup_profile_comp_$userId", json.encodeToString(status)).apply()
    }

    fun loadProfileCompletion(userId: String): ProfileCompletionStatus? {
        val raw = prefs.getString("linkup_profile_comp_$userId", null) ?: return null
        return try { json.decodeFromString<ProfileCompletionStatus>(raw) } catch (_: Exception) { null }
    }

    fun saveObservatoryRating(userId: String, rating: Int) {
        prefs.edit()
            .putInt("linkup_obs_rating_$userId", rating)
            .putLong("linkup_obs_rating_ts_$userId", System.currentTimeMillis())
            .apply()
    }

    fun loadObservatoryRating(userId: String, maxAgeMs: Long = 5 * 60 * 1000L): Pair<Int?, Boolean> {
        val key = "linkup_obs_rating_$userId"
        if (!prefs.contains(key)) return null to false
        val value = prefs.getInt(key, 0)
        val ts = prefs.getLong("linkup_obs_rating_ts_$userId", 0L)
        return value to ((System.currentTimeMillis() - ts) < maxAgeMs)
    }

    fun savePaymentMethods(methods: PaymentMethodsResponse) {
        prefs.edit()
            .putString("linkup_payment_methods_v1", json.encodeToString(methods))
            .putLong("linkup_payment_methods_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadPaymentMethods(maxAgeMs: Long = 15 * 60 * 1000L): PaymentMethodsResponse? {
        val raw = prefs.getString("linkup_payment_methods_v1", null) ?: return null
        val ts = prefs.getLong("linkup_payment_methods_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<PaymentMethodsResponse>(raw) } catch (_: Exception) { null }
    }

    fun saveMembershipQuote(quote: MembershipQuoteResponse) {
        prefs.edit()
            .putString("linkup_membership_quote_v1", json.encodeToString(quote))
            .putLong("linkup_membership_quote_ts_v1", System.currentTimeMillis())
            .apply()
    }

    fun loadMembershipQuote(maxAgeMs: Long = 15 * 60 * 1000L): MembershipQuoteResponse? {
        val raw = prefs.getString("linkup_membership_quote_v1", null) ?: return null
        val ts = prefs.getLong("linkup_membership_quote_ts_v1", 0L)
        if (System.currentTimeMillis() - ts >= maxAgeMs) return null
        return try { json.decodeFromString<MembershipQuoteResponse>(raw) } catch (_: Exception) { null }
    }
fun clearSession() {
        prefs.edit().remove("auth_session").apply()
    }
}