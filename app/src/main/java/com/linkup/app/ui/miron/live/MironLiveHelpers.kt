package com.linkup.app.ui.miron.live

import com.linkup.app.data.AudioLessonStub
import com.linkup.app.data.BookItem
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.TocNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val liveJson = Json { ignoreUnknownKeys = true; isLenient = true }

data class ChapterSectionPreview(
    val lessonId: String,
    val sectionTag: String,
    val title: String,
    val startTime: Double,
    val endTime: Double,
    val duration: Double
)

data class CourseChapterGroup(
    val chapterTitle: String,
    val isReady: Boolean,
    val rows: List<AudioLessonStub>,
    val sections: List<ChapterSectionPreview>,
    val totalDuration: Double,
    val minPage: Int
)

fun proxyMironUrl(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return url.replace(Regex("""https://[^/]+\.supabase\.co""", RegexOption.IGNORE_CASE), LinkUpConfig.GATEWAY_BASE)
}

fun formatLiveClock(seconds: Double): String {
    if (seconds.isNaN() || seconds <= 0.0) return "0:00"
    val total = seconds.toInt()
    val m = total / 60
    val s = total % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

fun formatDurationMinutes(seconds: Double): String {
    val mins = max(1, (seconds / 60.0).roundToInt())
    return "$mins min"
}

fun compareSectionTags(tagA: String?, tagB: String?): Int {
    val aParts = (tagA?.takeIf { it.isNotBlank() } ?: "999").split(".").map { it.toIntOrNull() ?: 0 }
    val bParts = (tagB?.takeIf { it.isNotBlank() } ?: "999").split(".").map { it.toIntOrNull() ?: 0 }
    val len = max(aParts.size, bParts.size)
    for (i in 0 until len) {
        val diff = (aParts.getOrElse(i) { -1 }) - (bParts.getOrElse(i) { -1 })
        if (diff != 0) return diff
    }
    return 0
}

fun parseManifestArray(el: JsonElement?): List<JsonObject> {
    if (el == null) return emptyList()
    return when (el) {
        is JsonArray -> el.mapNotNull { it as? JsonObject }
        is JsonPrimitive -> {
            val raw = el.contentOrNull.orEmpty().trim()
            if (!raw.startsWith("[")) emptyList()
            else try {
                (liveJson.parseToJsonElement(raw) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        else -> emptyList()
    }
}

fun extractTagFromStub(row: AudioLessonStub): String {
    val firstManifest = parseManifestArray(row.sectionsManifest).firstOrNull()
    val fromManifest = (firstManifest?.get("section_tag") as? JsonPrimitive)?.contentOrNull?.trim()
    if (!fromManifest.isNullOrBlank()) return fromManifest
    val m = Regex("""^([0-9]+(?:\.[0-9]+)*)""").find(row.sectionTitle.orEmpty())
    return m?.groupValues?.get(1).orEmpty()
}

fun buildChaptersForBook(
    book: BookItem,
    readyRows: List<AudioLessonStub>,
    tocNodes: List<TocNode> = emptyList()
): List<CourseChapterGroup> {
    val bookRows = readyRows.filter { it.bookId == book.id }
    val map = linkedMapOf<String, MutableList<AudioLessonStub>>()
    bookRows.forEach { row ->
        val key = row.chapterTitle?.trim().takeIf { !it.isNullOrBlank() } ?: "Core Chapter"
        map.getOrPut(key) { mutableListOf() }.add(row)
    }

    val list = map.entries.map { (chTitle, rows) ->
        val sections = mutableListOf<ChapterSectionPreview>()
        var totalDur = 0.0
        var minPg = 9999
        rows.forEach { row ->
            val dur = row.durationSeconds ?: 0.0
            totalDur += dur
            row.pageNumber?.let { if (it < minPg) minPg = it }
            val manifest = parseManifestArray(row.sectionsManifest)
            if (manifest.isNotEmpty()) {
                manifest.forEach { sec ->
                    val tag = (sec["section_tag"] as? JsonPrimitive)?.contentOrNull ?: extractTagFromStub(row)
                    val title = (sec["title"] as? JsonPrimitive)?.contentOrNull ?: row.sectionTitle ?: "Core Lecture"
                    val startT = (sec["start_time"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
                    val endT = (sec["end_time"] as? JsonPrimitive)?.doubleOrNull ?: dur
                    val sDur = (sec["duration"] as? JsonPrimitive)?.doubleOrNull ?: dur
                    sections.add(ChapterSectionPreview(row.id, tag, title, startT, endT, sDur))
                }
            } else {
                sections.add(
                    ChapterSectionPreview(
                        lessonId = row.id,
                        sectionTag = extractTagFromStub(row),
                        title = row.sectionTitle ?: "Core Lecture",
                        startTime = 0.0,
                        endTime = dur,
                        duration = dur
                    )
                )
            }
        }
        sections.sortWith { a, b -> compareSectionTags(a.sectionTag, b.sectionTag) }
        CourseChapterGroup(
            chapterTitle = chTitle,
            isReady = true,
            rows = rows.sortedWith(
                compareBy<AudioLessonStub, String>(Comparator { a, b -> compareSectionTags(a, b) }) { extractTagFromStub(it) }
                    .thenBy { it.pageNumber ?: 0 }
            ),
            sections = sections,
            totalDuration = totalDur,
            minPage = minPg
        )
    }.sortedBy { it.minPage }.toMutableList()

    val readyLower = list.map { it.chapterTitle.lowercase() }
    tocNodes.forEach { node ->
        val title = node.title.trim()
        if (title.isEmpty()) return@forEach
        val covered = readyLower.any { rt ->
            val tl = title.lowercase()
            rt == tl || tl.contains(rt) || rt.contains(tl)
        }
        if (!covered) {
            list.add(
                CourseChapterGroup(
                    chapterTitle = title,
                    isReady = false,
                    rows = emptyList(),
                    sections = emptyList(),
                    totalDuration = 0.0,
                    minPage = node.page ?: 9999
                )
            )
        }
    }
    return list
}