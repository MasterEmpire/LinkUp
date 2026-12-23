package com.linkup.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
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
    suspend fun fetchConversationsList(userId: String): Result<List<ConversationSummary>> =
        rpcRaw("get_user_conversations", JSONObject().put("req_user_id", userId)).mapCatching { body ->
            json.decodeFromString<List<ConversationSummary>>(body)
        }

    suspend fun fetchSuggestedSquads(userId: String): Result<List<SuggestedSquadItem>> =
        rpcRaw("get_suggested_squads", JSONObject().put("req_user_id", userId)).mapCatching { body ->
            json.decodeFromString<List<SuggestedSquadItem>>(body)
        }

    suspend fun fetchCampusClasses(userId: String): Result<List<SuggestedSquadItem>> =
        rpcRaw("get_campus_classes", JSONObject().put("req_user_id", userId)).mapCatching { body ->
            json.decodeFromString<List<SuggestedSquadItem>>(body)
        }

    suspend fun joinStudyGroup(conversationId: String, userId: String, token: String? = null): Result<Unit> {
        val params = JSONObject()
            .put("req_conversation_id", conversationId)
            .put("req_user_id", userId)
            .put("req_token", token ?: JSONObject.NULL)
        val rpcRes = rpcRaw("join_study_group", params)
        if (rpcRes.isFailure) return Result.failure(rpcRes.exceptionOrNull()!!)

        return withContext(Dispatchers.IO) {
            executeAuthed { authToken ->
                val req = baseHeaders(authToken)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversation_members?conversation_id=eq.$conversationId&user_id=eq.$userId&select=role")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful || body.trim() == "[]") {
                        throw IllegalStateException("Join rejected. You may have been banned by group administrators.")
                    }
                }
            }
        }
    }

    suspend fun fetchSocialDiscovery(userId: String): Result<List<DiscoveryPeerItem>> =
        rpcRaw("get_social_discovery", JSONObject().put("req_user_id", userId)).mapCatching { body ->
            json.decodeFromString<List<DiscoveryPeerItem>>(body)
        }

    suspend fun globalNetworkSearch(query: String, userId: String): Result<List<GlobalSearchItem>> =
        rpcRaw(
            "global_network_search",
            JSONObject().put("search_term", query.trim()).put("req_user_id", userId)
        ).mapCatching { body ->
            json.decodeFromString<List<GlobalSearchItem>>(body)
        }

    suspend fun getOrCreateNotes(userId: String): Result<String> =
        rpcRaw("get_or_create_notes", JSONObject().put("req_user_id", userId)).mapCatching { body ->
            body.trim().removeSurrounding("\"").also {
                if (it.isBlank() || it == "null") throw IllegalStateException("Empty notes conversation ID")
            }
        }

    suspend fun fetchConversationMessages(
        conversationId: String,
        limit: Int = 50,
        beforeIso: String? = null
    ): Result<List<ChatMessageItem>> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val beforeFilter = if (!beforeIso.isNullOrBlank()) {
                "&created_at=lt.${URLEncoder.encode(beforeIso, "UTF-8")}"
            } else ""
            val req = baseHeaders(token)
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/messages?conversation_id=eq.$conversationId$beforeFilter&select=*&order=created_at.desc&limit=$limit")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Messages fetch failed (${res.code})")
                json.decodeFromString<List<ChatMessageItem>>(body)
            }
        }
    }

    suspend fun insertMessage(
        conversationId: String,
        senderId: String,
        text: String,
        attachments: JSONArray = JSONArray(),
        forwardMeta: JSONObject? = null,
        replyToId: String? = null
    ): Result<ChatMessageItem?> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val payload = JSONObject()
                .put("conversation_id", conversationId)
                .put("sender_id", senderId)
                .put("text", text)
            if (attachments.length() > 0) payload.put("attachments", attachments)
            if (forwardMeta != null) payload.put("forward_meta", forwardMeta)
            if (!replyToId.isNullOrBlank()) payload.put("reply_to_id", replyToId)

            val req = baseHeaders(token)
                .addHeader("Prefer", "return=representation")
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/messages")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Send failed (${res.code}): $body")
                json.decodeFromString<List<ChatMessageItem>>(body).firstOrNull()
            }
        }
    }

    suspend fun insertMessageWithReplyId(
        conversationId: String,
        senderId: String,
        text: String,
        replyToId: String,
        attachments: JSONArray = JSONArray()
    ): Result<ChatMessageItem?> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val payload = JSONObject()
                .put("conversation_id", conversationId)
                .put("sender_id", senderId)
                .put("text", text)
                .put("reply_to_id", replyToId)
            if (attachments.length() > 0) payload.put("attachments", attachments)

            val req = baseHeaders(token)
                .addHeader("Prefer", "return=representation")
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/messages")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Send failed (${res.code}): $body")
                json.decodeFromString<List<ChatMessageItem>>(body).firstOrNull()
            }
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val req = baseHeaders(token)
                .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/messages?id=eq.$messageId")
                .delete()
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Delete failed (${res.code})")
            }
        }
    }

    suspend fun uploadUserNoteFile(
        filePath: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val req = Request.Builder()
                .addHeader("apikey", LinkUpConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("x-upsert", "true")
                .url("${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/user_notes/$filePath")
                .post(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Upload failed (${res.code})")
                "${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/public/user_notes/$filePath"
            }
        }
    }

    suspend fun deleteUserNotePaths(paths: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        if (paths.isEmpty()) return@withContext Result.success(Unit)
        executeAuthed { token ->
            val payload = JSONObject().put("prefixes", JSONArray(paths)).toString()
            val req = baseHeaders(token)
                .url("${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/user_notes")
                .delete(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
            }
        }
    }
    suspend fun fetchPublicProfile(userId: String): Result<PublicProfileInfo?> {
        val rpcRes = rpcRaw("get_user_profile_public", JSONObject().put("target_user_id", userId))
        val parsed = rpcRes.mapCatching { body ->
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) json.decodeFromString<List<PublicProfileInfo>>(trimmed).firstOrNull()
            else if (trimmed == "null" || trimmed.isBlank()) null
            else json.decodeFromString<PublicProfileInfo>(trimmed)
        }.getOrNull()
        if (parsed != null) return Result.success(parsed)

        return withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId&select=id,full_name,username,avatar_url,department,level,bio,is_pro")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Profile fetch failed (${res.code})")
                    json.decodeFromString<List<PublicProfileInfo>>(body).firstOrNull()
                }
            }
        }
    }

    suspend fun fetchPublicProfilesBatch(userIds: List<String>): List<PublicProfileInfo> {
        if (userIds.isEmpty()) return emptyList()
        return rpcRaw("get_public_profiles", JSONObject().put("user_ids", JSONArray(userIds)))
            .mapCatching { json.decodeFromString<List<PublicProfileInfo>>(it) }
            .getOrDefault(emptyList())
    }

    suspend fun createDirectMessage(targetUserId: String): Result<String> =
        rpcRaw("create_direct_message", JSONObject().put("target_user_id", targetUserId)).mapCatching { body ->
            body.trim().removeSurrounding("\"").also {
                if (it.isBlank() || it == "null") throw IllegalStateException("Could not create conversation")
            }
        }

    suspend fun updateMessage(messageId: String, fields: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/messages?id=eq.$messageId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Message update failed (${res.code})")
                }
            }
        }

    suspend fun fetchOtherReadReceipt(conversationId: String, myUserId: String): String? =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversation_members?conversation_id=eq.$conversationId&user_id=neq.$myUserId&select=last_read_at")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) return@use null
                    val arr = JSONArray(body)
                    arr.optJSONObject(0)?.optString("last_read_at", "")?.ifBlank { null }
                }
            }.getOrNull()
        }

    suspend fun markConversationRead(conversationId: String, myUserId: String) {
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val skewFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                val ts = skewFmt.format(java.util.Date(System.currentTimeMillis() + 5000L))
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversation_members?conversation_id=eq.$conversationId&user_id=eq.$myUserId")
                    .patch(JSONObject().put("last_read_at", ts).toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    suspend fun uploadStorageObject(
        bucket: String,
        filePath: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val req = Request.Builder()
                .addHeader("apikey", LinkUpConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("x-upsert", "true")
                .url("${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/$bucket/$filePath")
                .post(bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { res ->
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw IllegalStateException("Upload failed (${res.code})")
                "${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/public/$bucket/$filePath"
            }
        }
    }

    suspend fun deleteStoragePaths(bucket: String, paths: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (paths.isEmpty()) return@withContext Result.success(Unit)
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/storage/v1/object/$bucket")
                    .delete(JSONObject().put("prefixes", JSONArray(paths)).toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    if (res.code == 401) throw UnauthorizedException()
                }
            }
        }

    suspend fun fetchPollVotes(messageId: String): List<PollVoteItem> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/poll_votes?message_id=eq.$messageId&select=user_id,option_index")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) return@use emptyList()
                    json.decodeFromString<List<PollVoteItem>>(body)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun castPollVote(messageId: String, optionIndex: Int): Result<Unit> =
        rpcRaw(
            "cast_poll_vote",
            JSONObject().put("req_message_id", messageId).put("req_option_index", optionIndex)
        ).map { Unit }

    suspend fun invokeSocialCore(payload: JSONObject): Result<JSONObject> =
        invokeEdgeFunction("social-core", payload).mapCatching { body ->
            val obj = JSONObject(body)
            if (obj.has("error") && obj.optString("error").isNotBlank()) {
                throw IllegalStateException(obj.optString("error"))
            }
            obj
        }

    suspend fun fetchGroupRow(conversationId: String): GroupConversationRow? =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversations?id=eq.$conversationId&select=id,title,avatar_url,metadata")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) return@use null
                    json.decodeFromString<List<GroupConversationRow>>(body).firstOrNull()
                }
            }.getOrNull()
        }

    suspend fun fetchGroupMembersRaw(conversationId: String): List<ConversationMemberRaw> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversation_members?conversation_id=eq.$conversationId&select=user_id,role,muted_until")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) return@use emptyList()
                    json.decodeFromString<List<ConversationMemberRaw>>(body)
                }
            }.getOrDefault(emptyList())
        }

    suspend fun updateConversationRow(conversationId: String, fields: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversations?id=eq.$conversationId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Conversation update failed (${res.code})")
                }
            }
        }

    suspend fun deleteConversationRow(conversationId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/conversations?id=eq.$conversationId")
                    .delete()
                    .build()
                http.newCall(req).execute().use { res ->
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Delete failed (${res.code})")
                }
            }
        }

    suspend fun countOwnedGroups(userId: String): Int =
        fetchTableCount("conversations?select=id&owner_id=eq.$userId&type=eq.group").getOrDefault(0)

    suspend fun checkSquadSlugAvailable(slug: String): Boolean =
        rpcRaw("check_squad_slug_available", JSONObject().put("req_slug", slug))
            .mapCatching { it.trim().equals("true", ignoreCase = true) }
            .getOrDefault(false)

    suspend fun createStudyGroup(title: String, metadata: JSONObject): Result<Unit> =
        rpcRaw("create_study_group", JSONObject().put("req_title", title).put("req_metadata", metadata)).map { Unit }

    suspend fun leaveSquad(conversationId: String): Result<Unit> =
        rpcRaw("leave_squad", JSONObject().put("req_conv_id", conversationId)).map { Unit }

    suspend fun createPrivateInviteLink(conversationId: String): Result<String> =
        rpcRaw("create_private_invite_link", JSONObject().put("req_conv_id", conversationId))
            .mapCatching { it.trim().removeSurrounding("\"") }

    suspend fun revokePrivateInviteLink(conversationId: String): Result<Unit> =
        rpcRaw("revoke_private_invite_link", JSONObject().put("req_conv_id", conversationId)).map { Unit }

    suspend fun squadKickMember(convId: String, targetId: String): Result<Unit> =
        rpcRaw("squad_kick_member", JSONObject().put("req_conv_id", convId).put("req_target_id", targetId)).map { Unit }

    suspend fun squadBanMember(convId: String, targetId: String, untilIso: String?): Result<Unit> =
        rpcRaw("squad_ban_member", JSONObject().put("req_conv_id", convId).put("req_target_id", targetId).put("req_banned_until", untilIso ?: JSONObject.NULL)).map { Unit }

    suspend fun squadMuteMember(convId: String, targetId: String, untilIso: String?): Result<Unit> =
        rpcRaw("squad_mute_member", JSONObject().put("req_conv_id", convId).put("req_target_id", targetId).put("req_muted_until", untilIso ?: JSONObject.NULL)).map { Unit }

    suspend fun updateProfileReturning(userId: String, fields: JSONObject): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<UserProfile>>(body).firstOrNull()
                        ?: throw IllegalStateException("Updated profile missing from response.")
                }
            }
        }

    suspend fun updateAuthUser(payload: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/user")
                    .put(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("msg")
                                .ifBlank { JSONObject(body).optString("error_description") }
                                .ifBlank { JSONObject(body).optString("message") }
                                .ifBlank { "Auth update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Auth update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                }
            }
        }

    suspend fun verifyCurrentPassword(email: String, password: String): Result<Unit> =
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
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Current password verification failed. Check your password and try again.")
                        )
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun checkUsernameAvailable(username: String): Result<Boolean> =
        rpcRaw("check_username_available", JSONObject().put("req_username", username))
            .mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun checkPhoneLinkStatus(normalizedPhone: String): Result<Boolean> =
        rpcRaw("check_phone_link_status", JSONObject().put("req_phone", normalizedPhone))
            .mapCatching { body -> JSONObject(body).optBoolean("exists", false) }

    suspend fun fetchProfileCompletionStatus(): Result<ProfileCompletionStatus> =
        rpcRaw("get_profile_completion_status").mapCatching { body ->
            json.decodeFromString<ProfileCompletionStatus>(body)
        }

    suspend fun fetchObservatoryRating(userId: String): Result<Int?> =
        rpcRaw("get_personal_observatory_data", JSONObject().put("p_user_id", userId))
            .mapCatching { body ->
                json.decodeFromString<ObservatorySummary>(body).masteryRating
            }

    suspend fun checkUserHasPassword(): Result<Boolean> =
        rpcRaw("user_has_password").mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun fetchPaymentMethods(): Result<PaymentMethodsResponse> =
        rpcRaw("get_payment_methods").mapCatching { body ->
            json.decodeFromString<PaymentMethodsResponse>(body)
        }

    suspend fun calculateMembershipQuote(plan: String): Result<MembershipQuoteResponse> =
        rpcRaw(
            "calculate_membership_quote",
            JSONObject().put("p_plan", plan).put("p_use_credits", false)
        ).mapCatching { body ->
            json.decodeFromString<MembershipQuoteResponse>(body)
        }

    suspend fun fetchLatestPaymentSubmission(userId: String): Result<PaymentSubmissionItem?> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions?user_id=eq.$userId&select=*&order=created_at.desc&limit=1")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Payment status check failed (${res.code})")
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                }
            }
        }

    suspend fun insertPaymentSubmission(payload: JSONObject): Result<PaymentSubmissionItem> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Submission failed (${res.code})" }
                        } catch (_: Exception) {
                            "Submission failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                        ?: throw IllegalStateException("Empty submission response.")
                }
            }
        }

    suspend fun initTelegramOidcLink(): Result<String> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val payload = JSONObject()
                .put("action", "oidc_init")
                .put("mode", "link")
                .put("platform", "android")
                .put("redirect_uri", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .put("client_origin", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .toString()
            val req = baseHeaders(token)
                .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                if (!res.isSuccessful || !obj.has("auth_url")) {
                    throw IllegalStateException(obj.optString("error").ifBlank { "Could not start Telegram verification." })
                }
                obj.getString("auth_url")
            }
        }
    }

    suspend fun completeTelegramOidc(code: String, state: String): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val payload = JSONObject()
                    .put("action", "oidc_callback")
                    .put("code", code)
                    .put("state", state)
                    .toString()
                val req = baseHeaders(token)
                    .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                    if (!res.isSuccessful || obj.optString("error").isNotBlank()) {
                        throw IllegalStateException(obj.optString("error").ifBlank { "Telegram verification failed." })
                    }
                    obj
                }
            }
        }
    suspend fun updateProfileReturning(userId: String, fields: JSONObject): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<UserProfile>>(body).firstOrNull()
                        ?: throw IllegalStateException("Updated profile missing from response.")
                }
            }
        }

    suspend fun updateAuthUser(payload: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/user")
                    .put(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("msg")
                                .ifBlank { JSONObject(body).optString("error_description") }
                                .ifBlank { JSONObject(body).optString("message") }
                                .ifBlank { "Auth update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Auth update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                }
            }
        }

    suspend fun verifyCurrentPassword(email: String, password: String): Result<Unit> =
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
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Current password verification failed. Check your password and try again.")
                        )
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun checkUsernameAvailable(username: String): Result<Boolean> =
        rpcRaw("check_username_available", JSONObject().put("req_username", username))
            .mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun checkPhoneLinkStatus(normalizedPhone: String): Result<Boolean> =
        rpcRaw("check_phone_link_status", JSONObject().put("req_phone", normalizedPhone))
            .mapCatching { body -> JSONObject(body).optBoolean("exists", false) }

    suspend fun fetchProfileCompletionStatus(): Result<ProfileCompletionStatus> =
        rpcRaw("get_profile_completion_status").mapCatching { body ->
            json.decodeFromString<ProfileCompletionStatus>(body)
        }

    suspend fun fetchObservatoryRating(userId: String): Result<Int?> =
        rpcRaw("get_personal_observatory_data", JSONObject().put("p_user_id", userId))
            .mapCatching { body ->
                json.decodeFromString<ObservatorySummary>(body).masteryRating
            }

    suspend fun checkUserHasPassword(): Result<Boolean> =
        rpcRaw("user_has_password").mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun fetchPaymentMethods(): Result<PaymentMethodsResponse> =
        rpcRaw("get_payment_methods").mapCatching { body ->
            json.decodeFromString<PaymentMethodsResponse>(body)
        }

    suspend fun calculateMembershipQuote(plan: String): Result<MembershipQuoteResponse> =
        rpcRaw(
            "calculate_membership_quote",
            JSONObject().put("p_plan", plan).put("p_use_credits", false)
        ).mapCatching { body ->
            json.decodeFromString<MembershipQuoteResponse>(body)
        }

    suspend fun fetchLatestPaymentSubmission(userId: String): Result<PaymentSubmissionItem?> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions?user_id=eq.$userId&select=*&order=created_at.desc&limit=1")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Payment status check failed (${res.code})")
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                }
            }
        }

    suspend fun insertPaymentSubmission(payload: JSONObject): Result<PaymentSubmissionItem> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Submission failed (${res.code})" }
                        } catch (_: Exception) {
                            "Submission failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                        ?: throw IllegalStateException("Empty submission response.")
                }
            }
        }

    suspend fun initTelegramOidcLink(): Result<String> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val payload = JSONObject()
                .put("action", "oidc_init")
                .put("mode", "link")
                .put("platform", "android")
                .put("redirect_uri", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .put("client_origin", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .toString()
            val req = baseHeaders(token)
                .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                if (!res.isSuccessful || !obj.has("auth_url")) {
                    throw IllegalStateException(obj.optString("error").ifBlank { "Could not start Telegram verification." })
                }
                obj.getString("auth_url")
            }
        }
    }

    suspend fun completeTelegramOidc(code: String, state: String): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val payload = JSONObject()
                    .put("action", "oidc_callback")
                    .put("code", code)
                    .put("state", state)
                    .toString()
                val req = baseHeaders(token)
                    .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                    if (!res.isSuccessful || obj.optString("error").isNotBlank()) {
                        throw IllegalStateException(obj.optString("error").ifBlank { "Telegram verification failed." })
                    }
                    obj
                }
            }
        }
    suspend fun updateProfileReturning(userId: String, fields: JSONObject): Result<UserProfile> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/profiles?id=eq.$userId")
                    .patch(fields.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<UserProfile>>(body).firstOrNull()
                        ?: throw IllegalStateException("Updated profile missing from response.")
                }
            }
        }

    suspend fun updateAuthUser(payload: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/auth/v1/user")
                    .put(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("msg")
                                .ifBlank { JSONObject(body).optString("error_description") }
                                .ifBlank { JSONObject(body).optString("message") }
                                .ifBlank { "Auth update failed (${res.code})" }
                        } catch (_: Exception) {
                            "Auth update failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                }
            }
        }

    suspend fun verifyCurrentPassword(email: String, password: String): Result<Unit> =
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
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Current password verification failed. Check your password and try again.")
                        )
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun checkUsernameAvailable(username: String): Result<Boolean> =
        rpcRaw("check_username_available", JSONObject().put("req_username", username))
            .mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun checkPhoneLinkStatus(normalizedPhone: String): Result<Boolean> =
        rpcRaw("check_phone_link_status", JSONObject().put("req_phone", normalizedPhone))
            .mapCatching { body -> JSONObject(body).optBoolean("exists", false) }

    suspend fun fetchProfileCompletionStatus(): Result<ProfileCompletionStatus> =
        rpcRaw("get_profile_completion_status").mapCatching { body ->
            json.decodeFromString<ProfileCompletionStatus>(body)
        }

    suspend fun fetchObservatoryRating(userId: String): Result<Int?> =
        rpcRaw("get_personal_observatory_data", JSONObject().put("p_user_id", userId))
            .mapCatching { body ->
                json.decodeFromString<ObservatorySummary>(body).masteryRating
            }

    suspend fun checkUserHasPassword(): Result<Boolean> =
        rpcRaw("user_has_password").mapCatching { it.trim().equals("true", ignoreCase = true) }

    suspend fun fetchPaymentMethods(): Result<PaymentMethodsResponse> =
        rpcRaw("get_payment_methods").mapCatching { body ->
            json.decodeFromString<PaymentMethodsResponse>(body)
        }

    suspend fun calculateMembershipQuote(plan: String): Result<MembershipQuoteResponse> =
        rpcRaw(
            "calculate_membership_quote",
            JSONObject().put("p_plan", plan).put("p_use_credits", false)
        ).mapCatching { body ->
            json.decodeFromString<MembershipQuoteResponse>(body)
        }

    suspend fun fetchLatestPaymentSubmission(userId: String): Result<PaymentSubmissionItem?> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions?user_id=eq.$userId&select=*&order=created_at.desc&limit=1")
                    .get()
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) throw IllegalStateException("Payment status check failed (${res.code})")
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                }
            }
        }

    suspend fun insertPaymentSubmission(payload: JSONObject): Result<PaymentSubmissionItem> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val req = baseHeaders(token)
                    .addHeader("Prefer", "return=representation")
                    .url("${LinkUpConfig.GATEWAY_BASE}/rest/v1/payment_submissions")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    if (!res.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message").ifBlank { "Submission failed (${res.code})" }
                        } catch (_: Exception) {
                            "Submission failed (${res.code})"
                        }
                        throw IllegalStateException(msg)
                    }
                    json.decodeFromString<List<PaymentSubmissionItem>>(body).firstOrNull()
                        ?: throw IllegalStateException("Empty submission response.")
                }
            }
        }

    suspend fun initTelegramOidcLink(): Result<String> = withContext(Dispatchers.IO) {
        executeAuthed { token ->
            val payload = JSONObject()
                .put("action", "oidc_init")
                .put("mode", "link")
                .put("platform", "android")
                .put("redirect_uri", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .put("client_origin", LinkUpConfig.TELEGRAM_REDIRECT_URI)
                .toString()
            val req = baseHeaders(token)
                .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                if (!res.isSuccessful || !obj.has("auth_url")) {
                    throw IllegalStateException(obj.optString("error").ifBlank { "Could not start Telegram verification." })
                }
                obj.getString("auth_url")
            }
        }
    }

    suspend fun completeTelegramOidc(code: String, state: String): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            executeAuthed { token ->
                val payload = JSONObject()
                    .put("action", "oidc_callback")
                    .put("code", code)
                    .put("state", state)
                    .toString()
                val req = baseHeaders(token)
                    .url(LinkUpConfig.TELEGRAM_AUTH_ENDPOINT)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (res.code == 401) throw UnauthorizedException()
                    val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                    if (!res.isSuccessful || obj.optString("error").isNotBlank()) {
                        throw IllegalStateException(obj.optString("error").ifBlank { "Telegram verification failed." })
                    }
                    obj
                }
            }
        }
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