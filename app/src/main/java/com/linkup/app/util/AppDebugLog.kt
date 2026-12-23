package com.linkup.app.util

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class DebugLogEntry(
    val id: Long,
    val time: String,
    val level: String,
    val tag: String,
    val message: String
)

object AppDebugLog {
    private const val MAX_ENTRIES = 400
    private val seq = AtomicLong(0L)
    private val timeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }

    private val _entries = MutableStateFlow<List<DebugLogEntry>>(emptyList())
    val entries: StateFlow<List<DebugLogEntry>> = _entries.asStateFlow()

    fun d(tag: String, message: String) = append("D", tag, message)
    fun w(tag: String, message: String) = append("W", tag, message)
    fun e(tag: String, message: String, err: Throwable? = null) {
        val full = if (err != null) "$message | ${err.javaClass.simpleName}: ${err.message}" else message
        append("E", tag, full)
    }

    private fun append(level: String, tag: String, message: String) {
        when (level) {
            "E" -> Log.e("LinkUp/$tag", message)
            "W" -> Log.w("LinkUp/$tag", message)
            else -> Log.d("LinkUp/$tag", message)
        }
        val ts = timeFmt.get()?.format(Date()).orEmpty()
        val entry = DebugLogEntry(
            id = seq.incrementAndGet(),
            time = ts,
            level = level,
            tag = tag,
            message = message
        )
        _entries.update { cur ->
            val next = cur + entry
            if (next.size > MAX_ENTRIES) next.drop(next.size - MAX_ENTRIES) else next
        }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun exportAll(): String {
        val list = _entries.value
        if (list.isEmpty()) return "(No logs recorded yet)"
        return list.joinToString("\n") { "[${it.time}] [${it.level}/${it.tag}] ${it.message}" }
    }
}