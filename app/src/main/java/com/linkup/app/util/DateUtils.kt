package com.linkup.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class CountdownDisplay(
    val number: Int,
    val unitKey: String,
    val isUrgent: Boolean
)

object DateUtils {
    private val addisTz: TimeZone = TimeZone.getTimeZone("Africa/Addis_Ababa")

    fun todayAddisIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = addisTz
        return fmt.format(Date())
    }

    fun currentLocalHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val normalized = iso.replace("Z", "+00:00")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ssXXX"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = fmt.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun computeCountdown(iso: String?): CountdownDisplay {
        val targetMillis = parseIsoMillis(iso) ?: return CountdownDisplay(0, "common_hours_left", false)
        val diffMs = targetMillis - System.currentTimeMillis()
        val diffHours = max(0, floor(diffMs / 3600000.0).toInt())
        val isUrgent = diffHours <= 24

        return when {
            diffHours >= 48 -> {
                val days = ceil(diffHours / 24.0).toInt()
                CountdownDisplay(days, "common_days_left", false)
            }
            diffHours > 0 -> CountdownDisplay(diffHours, "common_hours_left", isUrgent)
            else -> {
                val mins = max(1, floor(diffMs / 60000.0).toInt())
                CountdownDisplay(mins, "common_mins_left", true)
            }
        }
    }

    fun formatEventDisplay(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return iso.orEmpty()
        val date = Date(millis)
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).apply { timeZone = addisTz }
        val timeFmt = SimpleDateFormat("h:mm a", Locale.ENGLISH).apply { timeZone = addisTz }
        val cal = Calendar.getInstance(addisTz).apply { time = date }
        val westernHour = cal.get(Calendar.HOUR_OF_DAY)
        val minutes = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))

        var habeshaHour = (westernHour - 6 + 24) % 12
        if (habeshaHour == 0) habeshaHour = 12
        val period = when {
            westernHour in 6..11 -> "ጠዋት"
            westernHour == 12 -> "ቀትር"
            westernHour in 13..17 -> "ከሰዓት"
            westernHour in 18..22 -> "ማታ"
            else -> "ሌሊት"
        }
        return "${dateFmt.format(date)} • $period $habeshaHour:$minutes (${timeFmt.format(date)})"
    }

    fun formatChannelTitle(raw: String?): String {
        if (raw.isNullOrBlank()) return "Class Notice"
        return raw.removePrefix("@")
            .replace(Regex("[_-]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch -> ch.uppercase() }
            }
    }
    fun formatMessageTime(iso: String?): String {
        val millis = parseIsoMillis(iso) ?: return ""
        val fmt = SimpleDateFormat("h:mm a", Locale.ENGLISH)
        fmt.timeZone = TimeZone.getDefault()
        return fmt.format(Date(millis))
    }
}