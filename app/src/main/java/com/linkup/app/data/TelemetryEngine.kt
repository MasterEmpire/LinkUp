package com.linkup.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

class TelemetryEngine(
    private val supabase: SupabaseClient,
    private val scope: CoroutineScope
) {
    private var currentFeature: String = "home"
    private var startTimeMs: Long = System.currentTimeMillis()
    private var lastActiveTimeMs: Long = System.currentTimeMillis()
    private var pendingInteractions: Int = 0
    private var bookContext: JSONObject? = null
    private var bookContextDirty: Boolean = false
    private var loopJob: Job? = null
    private var isForeground: Boolean = true
    private val idleThresholdMs = 3 * 60 * 1000L

    fun start() {
        if (loopJob != null) return
        startTimeMs = System.currentTimeMillis()
        lastActiveTimeMs = startTimeMs
        loopJob = scope.launch {
            while (true) {
                delay(60_000L)
                if (isForeground) flush()
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        if (!foreground) {
            flush()
        } else {
            val now = System.currentTimeMillis()
            startTimeMs = now
            lastActiveTimeMs = now
        }
    }

    fun switchFeature(feature: String) {
        if (currentFeature == feature) return
        flush()
        currentFeature = feature
        val now = System.currentTimeMillis()
        startTimeMs = now
        lastActiveTimeMs = now
        pendingInteractions = 0
    }

    fun logInteraction() {
        pendingInteractions += 1
        lastActiveTimeMs = System.currentTimeMillis()
    }
    fun setBookContext(
        bookId: String,
        courseCode: String?,
        currentPage: Int,
        chapterTitle: String?,
        sectionTitle: String?,
        totalPages: Int
    ) {
        bookContext = JSONObject()
            .put("book_id", bookId)
            .put("course_code", courseCode ?: JSONObject.NULL)
            .put("current_page", currentPage)
            .put("chapter_title", chapterTitle ?: JSONObject.NULL)
            .put("section_title", sectionTitle ?: JSONObject.NULL)
            .put("total_pages", totalPages)
        bookContextDirty = true
        lastActiveTimeMs = System.currentTimeMillis()
    }

    fun clearBookContext() {
        bookContext = null
        bookContextDirty = false
    }

    fun flush() {
        val now = System.currentTimeMillis()
        val rawSec = ((now - startTimeMs) / 1000L).toInt()
        val isIdle = (now - lastActiveTimeMs) > idleThresholdMs
        startTimeMs = now

        if (isIdle && pendingInteractions == 0) return

        val durationSec = max(0, min(rawSec, 60))
        val interactions = pendingInteractions
        if (durationSec <= 0 && interactions == 0 && !bookContextDirty) return

        pendingInteractions = 0
        bookContextDirty = false
        val feature = currentFeature
        val ctxCopy = bookContext

        scope.launch {
            val params = JSONObject()
                .put("p_feature", feature)
                .put("p_duration_seconds", durationSec)
                .put("p_interactions", interactions)
                .put("p_book_context", ctxCopy ?: JSONObject.NULL)
            supabase.rpcRaw("record_telemetry_flush", params)
        }
    }
}