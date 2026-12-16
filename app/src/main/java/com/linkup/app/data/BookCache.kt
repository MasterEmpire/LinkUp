package com.linkup.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

class BookCache(context: Context) {
    private val cacheDir = File(context.filesDir, "book_cache").apply {
        if (!exists()) mkdirs()
    }
    private val ttlMs = 24 * 60 * 60 * 1000L

    suspend fun load(bookId: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        val file = File(cacheDir, "$bookId.json")
        if (!file.exists()) return@withContext null
        try {
            val root = JSONObject(file.readText())
            val cachedAt = root.optLong("cachedAt", 0L)
            if (System.currentTimeMillis() - cachedAt >= ttlMs) return@withContext null
            val bookJson = root.optString("bookJson", "")
            val questionsJson = root.optString("questionsJson", "")
            if (bookJson.isBlank()) return@withContext null
            bookJson to questionsJson
        } catch (_: Exception) {
            null
        }
    }

    suspend fun save(bookId: String, bookJson: String, questionsJson: String) = withContext(Dispatchers.IO) {
        try {
            val file = File(cacheDir, "$bookId.json")
            val root = JSONObject()
                .put("cachedAt", System.currentTimeMillis())
                .put("bookJson", bookJson)
                .put("questionsJson", questionsJson)
            file.writeText(root.toString())
        } catch (_: Exception) {
        }
    }
}