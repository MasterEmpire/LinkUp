package com.linkup.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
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