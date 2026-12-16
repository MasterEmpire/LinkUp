package com.linkup.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SupabaseClient(private val storage: SessionStorage) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun baseHeaders(token: String? = null): Request.Builder {
        val builder = Request.Builder()
            .addHeader("apikey", LinkUpConfig.SUPABASE_ANON_KEY)
            .addHeader("Content-Type", "application/json")
        if (!token.isNullOrBlank()) {
            builder.addHeader("Authorization", "Bearer $token")
        }
        return builder
    }

    suspend fun getValidSession(): AuthSession? {
        val session = storage.loadSession() ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        if (session.expiresAt in 1..(nowSec + 60)) {
            return refreshSession(session.refreshToken).getOrNull() ?: session
        }
        return session
    }

    suspend fun signInWithPassword(email: String, password: String): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                    .toString()

                val req = baseHeaders()
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/token?grant_type=password")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("error_description")
                                .ifBlank { JSONObject(body).optString("msg") }
                                .ifBlank { "Invalid login credentials" }
                        } catch (_: Exception) {
                            "Sign in failed (${res.code})"
                        }
                        return@withContext Result.failure(IllegalStateException(msg))
                    }
                    val parsed = json.decodeFromString<AuthSession>(body)
                    storage.saveSession(parsed)
                    Result.success(parsed)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun refreshSession(refreshToken: String? = storage.loadSession()?.refreshToken): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            if (refreshToken.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Missing refresh token"))
            }
            try {
                val payload = JSONObject().put("refresh_token", refreshToken).toString()
                val req = baseHeaders()
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/token?grant_type=refresh_token")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Refresh failed (${res.code})"))
                    }
                    val parsed = json.decodeFromString<AuthSession>(body)
                    storage.saveSession(parsed)
                    Result.success(parsed)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val token = storage.loadSession()?.accessToken
        if (!token.isNullOrBlank()) {
            try {
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/logout")
                    .post("{}".toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().close()
            } catch (_: Exception) {
            }
        }
        storage.clearSession()
    }

    suspend fun fetchProfile(userId: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val req = baseHeaders(token)
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId&select=*")
                .get()
                .build()

            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Profile error ${res.code}: $body")
                json.decodeFromString<List<UserProfile>>(body).firstOrNull()
            }
        }
    }

    suspend fun updateProfile(userId: String, fields: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Update failed (${res.code})")
                }
            }
        }

    suspend fun fetchUnreadNotificationsCount(userId: String): Int =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "count=exact")
                    .addHeader("Range", "0-0")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/notifications?user_id=eq.$userId&is_read=eq.false&select=id")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use 0
                    val range = res.header("Content-Range") ?: return@use 0
                    range.substringAfter("/", "0").toIntOrNull() ?: 0
                }
            }.getOrDefault(0)
        }

    suspend fun rpcRaw(functionName: String, params: JSONObject = JSONObject()): Result<String> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/rpc/$functionName")
                    .post(params.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("RPC $functionName failed (${res.code}): $body")
                    body
                }
            }
        }

    suspend fun fetchUpcomingDeadlines(): List<ExtractedDeadline> =
        rpcRaw("get_student_upcoming_deadlines").mapCatching { body ->
            json.decodeFromString<List<ExtractedDeadline>>(body)
        }.getOrDefault(emptyList())

    suspend fun fetchLiveStudySessions(userId: String): List<LiveStudySession> =
        rpcRaw(
            "get_live_study_sessions",
            JSONObject().put("req_user_id", userId)
        ).mapCatching { body ->
            json.decodeFromString<List<LiveStudySession>>(body)
        }.getOrDefault(emptyList())

    suspend fun fetchConnectUnreadCount(userId: String): Int =
        rpcRaw(
            "get_user_conversations",
            JSONObject().put("req_user_id", userId)
        ).mapCatching { body ->
            json.decodeFromString<List<ConversationSummary>>(body).sumOf { it.unreadCount }
        }.getOrDefault(0)
    suspend fun invokeEdgeFunction(functionName: String, payload: JSONObject = JSONObject()): Result<String> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/functions/v1/$functionName")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Edge $functionName failed (${res.code}): $body")
                    BookShield.unpackIfNeeded(body)
                }
            }
        }

    suspend fun fetchBooksCatalog(): Result<List<BookItem>> =
        invokeEdgeFunction("book-reader", JSONObject().put("action", "list_books")).mapCatching { body ->
            json.decodeFromString<BookListResponse>(body).books
        }

    suspend fun fetchUniversitiesCatalog(): Result<List<UniversityItem>> =
        invokeEdgeFunction("book-reader", JSONObject().put("action", "list_universities")).mapCatching { body ->
            json.decodeFromString<UniversityListResponse>(body).universities
        }

    suspend fun fetchMistakeVaultCount(): Int =
        rpcRaw("get_flashcard_deck_stats").mapCatching { body ->
            json.decodeFromString<FlashcardDeckStats>(body).mistakesDue
        }.getOrDefault(0)
    suspend fun fetchBookPagesRaw(bookId: String): Result<String> =
        invokeEdgeFunction(
            "book-reader",
            JSONObject().put("action", "get_book_pages").put("book_id", bookId)
        )

    suspend fun fetchBookMappedQuestionsRaw(bookId: String): Result<String> =
        invokeEdgeFunction(
            "book-reader",
            JSONObject().put("action", "get_book_mapped_questions").put("book_id", bookId)
        )

    suspend fun submitQuestionAttempt(
        questionId: String,
        userAnswerJson: Any?,
        sourceType: String,
        sourceId: String,
        topicTag: String,
        courseCode: String
    ): Result<JSONObject> {
        val params = JSONObject()
            .put("p_question_id", questionId)
            .put("p_user_answer", userAnswerJson ?: JSONObject.NULL)
            .put("p_source_type", sourceType)
            .put("p_source_id", sourceId)
            .put("p_topic_tag", topicTag)
            .put("p_course_code", courseCode)
        return rpcRaw("submit_question_attempt", params).mapCatching { JSONObject(it) }
    }

    suspend fun submitQuestionReport(
        questionId: String,
        source: String,
        reportText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val body = JSONObject()
                .put("question_id", questionId)
                .put("source", source)
                .put("report_text", reportText)
                .toString()
            val req = baseHeaders(token)
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/question_reports")
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Report failed (${res.code})")
            }
        }
    }

    suspend fun fetchVisualNotebookSheets(courseCode: String, language: String = "am"): Result<List<VisualSheet>> {
        val params = JSONObject()
            .put("p_course_code", courseCode)
            .put("p_language", language)
        return rpcRaw("get_visual_notebook_sheets", params).mapCatching { body ->
            json.decodeFromString<List<VisualSheet>>(body)
        }
    }

    suspend fun getCourseNoteRequestStatus(courseCode: String, language: String = "am"): NoteRequestStatus {
        val params = JSONObject()
            .put("p_course_code", courseCode)
            .put("p_language", language)
        return rpcRaw("get_course_note_request_status", params).mapCatching { body ->
            json.decodeFromString<NoteRequestStatus>(body)
        }.getOrDefault(NoteRequestStatus())
    }

    suspend fun toggleCourseNoteRequest(courseCode: String, language: String = "am"): Result<NoteRequestStatus> {
        val params = JSONObject()
            .put("p_course_code", courseCode)
            .put("p_language", language)
        return rpcRaw("toggle_course_note_request", params).mapCatching { body ->
            json.decodeFromString<NoteRequestStatus>(body)
        }
    }

    suspend fun streamMironPassage(
        payload: JSONObject,
        onChunk: (String) -> Unit,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val session = getValidSession()
        if (session == null) {
            onError("Authentication required.")
            return@withContext
        }
        try {
            val req = baseHeaders(session.accessToken)
                .url(LinkUpConfig.MIRON_ENDPOINT)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    val msg = when (res.code) {
                        402 -> "You've run out of LinkUp Credits. Upgrade to LinkUp Gold for unlimited Miron AI."
                        429, 503 -> "Miron is experiencing high campus traffic. Please tap retry in a moment."
                        else -> "Miron is momentarily busy. Please try again."
                    }
                    onError(msg)
                    return@withContext
                }
                val source = res.body?.source() ?: run {
                    onError("Empty stream response.")
                    return@withContext
                }
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val jsonStr = trimmed.removePrefix("data:").trim()
                    if (jsonStr.isEmpty()) continue
                    try {
                        val evt = JSONObject(jsonStr)
                        when (evt.optString("type")) {
                            "chunk" -> onChunk(evt.optString("delta", ""))
                            "done" -> {
                                onDone()
                                return@withContext
                            }
                            "error" -> {
                                onError(evt.optString("message", "Miron stream error"))
                                return@withContext
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
                onDone()
            }
        } catch (e: Exception) {
            onError(e.message ?: "Connection failed.")
        }
    }
    suspend fun fetchExamsCatalog(): Result<List<ExamItem>> {
        val edgeRes = invokeEdgeFunction("book-reader", JSONObject().put("action", "list_exams"))
            .mapCatching { body -> json.decodeFromString<ExamListResponse>(body).exams }
        val edgeList = edgeRes.getOrNull().orEmpty()
        if (edgeList.isNotEmpty()) return Result.success(edgeList)

        // Direct PostgREST fallback (RLS filters locked rows)
        return withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/exams?select=id,exam_type,date,time_allowed_minutes,total_marks,university_id,courses(code,name),universities(name)&order=created_at.desc")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Exams fallback failed (${res.code})")
                    json.decodeFromString<List<ExamItem>>(body).map { e ->
                        e.copy(
                            courseName = e.courses?.name ?: "General Assessment",
                            courseCode = e.courses?.code ?: "EXAM",
                            universityName = e.universities?.name,
                            isProGated = false
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchExamQuestions(examId: String): Result<ExamQuestionsResponse> =
        invokeEdgeFunction(
            "book-reader",
            JSONObject().put("action", "get_exam_questions").put("exam_id", examId)
        ).mapCatching { body ->
            json.decodeFromString<ExamQuestionsResponse>(body)
        }

    suspend fun fetchQuestionHint(questionId: String): Result<QuestionHintResponse> =
        invokeEdgeFunction(
            "book-reader",
            JSONObject().put("action", "get_question_hint").put("question_id", questionId)
        ).mapCatching { body ->
            json.decodeFromString<QuestionHintResponse>(body)
        }

    suspend fun submitBookReaderReport(
        questionId: String,
        source: String,
        reportText: String
    ): Result<Unit> = invokeEdgeFunction(
        "book-reader",
        JSONObject()
            .put("action", "submit_report")
            .put("question_id", questionId)
            .put("source", source)
            .put("report_text", reportText)
    ).map { Unit }

    suspend fun submitQuestionAttemptsBatch(attempts: JSONArray): Result<Unit> =
        rpcRaw(
            "submit_question_attempts_batch",
            JSONObject().put("p_attempts", attempts)
        ).map { Unit }
    suspend fun fetchFullFlashcardStats(): Result<FlashcardDeckStats> =
        rpcRaw("get_flashcard_deck_stats").mapCatching { body ->
            json.decodeFromString<FlashcardDeckStats>(body)
        }

    suspend fun fetchTableCount(tableWithFilter: String): Result<Int> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val req = baseHeaders(token)
                .addHeader("Prefer", "count=exact")
                .addHeader("Range", "0-0")
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/$tableWithFilter")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Count failed (${res.code})")
                val range = res.header("Content-Range") ?: return@use 0
                range.substringAfter("/", "0").toIntOrNull() ?: 0
            }
        }
    }

    suspend fun fetchMistakeFlashcardsCount(): Result<Int> =
        fetchTableCount("user_mistake_flashcards?select=id")

    suspend fun fetchCourseFlashcardsCount(courseCode: String): Result<Int> {
        val enc = URLEncoder.encode(courseCode, "UTF-8").replace("+", "%20")
        return fetchTableCount("course_flashcards?select=id&course_code=eq.$enc")
    }

    suspend fun fetchCourseFlashcardChapters(courseCode: String): Result<List<FlashcardChapterItem>> =
        rpcRaw("get_course_flashcard_chapters", JSONObject().put("p_course_code", courseCode))
            .mapCatching { body ->
                json.decodeFromString<List<FlashcardChapterItem>>(body)
            }

    suspend fun fetchSrsSessionQueue(
        courseCode: String,
        chapterTitle: String?,
        limit: Int,
        isVault: Boolean
    ): Result<List<SrsFlashcard>> {
        val params = JSONObject()
            .put("p_course_code", courseCode)
            .put("p_chapter_title", chapterTitle ?: JSONObject.NULL)
            .put("p_limit", limit)
            .put("p_is_vault", isVault)
        return rpcRaw("get_srs_session_queue", params).mapCatching { body ->
            json.decodeFromString<List<SrsFlashcard>>(body)
        }
    }

    suspend fun recordFlashcardReviewsBatch(reviews: JSONArray): Result<Unit> =
        rpcRaw("record_flashcard_reviews_batch", JSONObject().put("p_reviews", reviews)).map { Unit }

    private suspend fun <T> executeAuthed(block: (token: String) -> T): Result<T> {
        val session = getValidSession()
            ?: return Result.failure(UnauthorizedException())
        return try {
            Result.success(block(session.accessToken))
        } catch (_: UnauthorizedException) {
            val refreshed = refreshSession(session.refreshToken).getOrNull()
                ?: return Result.failure(UnauthorizedException())
            try {
                Result.success(block(refreshed.accessToken))
            } catch (e: Exception) {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    class UnauthorizedException : IllegalStateException("Session expired or unauthorized")
}