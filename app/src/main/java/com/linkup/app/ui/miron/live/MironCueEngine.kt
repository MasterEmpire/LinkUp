package com.linkup.app.ui.miron.live

import com.linkup.app.data.AudioLessonFull
import com.linkup.app.data.CourseVisualAsset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import org.json.JSONArray
import org.json.JSONObject

data class LiveCue(
    val time: Double,
    val type: String,
    val targetRaw: String,
    val targetJson: JSONObject? = null
)

data class LiveWordToken(
    val index: Int,
    val word: String,
    val start: Double,
    val end: Double
)

data class LiveBlockCue(
    val page: Int?,
    val blockIndex: Int,
    val sentenceIndex: Int?,
    val sentencePhrase: String?,
    val time: Double
)

data class LiveStageCardData(
    val mode: String, // "intro" | "summary"
    val badge: String?,
    val title: String,
    val subtitle: String?,
    val body: String?,
    val items: List<String>
)

data class LiveQuizMarker(
    val time: Double,
    val pct: Float,
    val completed: Boolean
)

data class ResolvedStageSnapshot(
    val activeDiagramAsset: CourseVisualAsset?,
    val activeImageAsset: CourseVisualAsset?,
    val activeNodeSlug: String?,
    val activeBlockCue: LiveBlockCue?,
    val activeBullets: List<String>,
    val activeQuizCue: LiveCue?,
    val activeCardData: LiveStageCardData?,
    val isDualStage: Boolean
)

private val cueJsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

fun parseLessonCues(el: JsonElement?): List<LiveCue> {
    val rawStr = when (el) {
        is JsonArray -> el.toString()
        is JsonPrimitive -> el.content
        else -> return emptyList()
    }.trim()
    if (!rawStr.startsWith("[")) return emptyList()
    return try {
        val arr = JSONArray(rawStr)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val tVal = o.opt("target")
            val targetStr = when (tVal) {
                is JSONObject -> tVal.toString()
                is JSONArray -> tVal.toString()
                null -> ""
                else -> tVal.toString()
            }
            LiveCue(
                time = o.optDouble("time", 0.0),
                type = o.optString("type", "").trim(),
                targetRaw = targetStr,
                targetJson = tVal as? JSONObject
            )
        }.sortedBy { it.time }
    } catch (_: Exception) {
        emptyList()
    }
}

fun parseWordTimestamps(el: JsonElement?): List<LiveWordToken> {
    val rawStr = when (el) {
        is JsonArray -> el.toString()
        is JsonPrimitive -> el.content
        else -> return emptyList()
    }.trim()
    if (!rawStr.startsWith("[")) return emptyList()
    return try {
        val arr = JSONArray(rawStr)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val word = o.optString("word", "").trim()
            if (word.isEmpty()) return@mapNotNull null
            LiveWordToken(
                index = i,
                word = word,
                start = o.optDouble("start", 0.0),
                end = o.optDouble("end", o.optDouble("start", 0.0))
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun buildKaraokeChunks(words: List<LiveWordToken>): Pair<List<List<LiveWordToken>>, IntArray> {
    if (words.isEmpty()) return emptyList<List<LiveWordToken>>() to IntArray(0)
    val chunks = mutableListOf<List<LiveWordToken>>()
    val map = IntArray(words.size)
    var cur = mutableListOf<LiveWordToken>()
    var curChars = 0

    for (i in words.indices) {
        val w = words[i]
        val addLen = (if (cur.isNotEmpty()) 1 else 0) + w.word.length
        if (cur.isNotEmpty() && (cur.size >= 6 || (curChars + addLen) > 36)) {
            chunks.add(cur)
            cur = mutableListOf()
            curChars = 0
        }
        map[i] = chunks.size
        cur.add(w)
        curChars += (if (cur.size > 1) 1 else 0) + w.word.length
        if (w.word.endsWith(".") || w.word.endsWith("!") || w.word.endsWith("?") || w.word.endsWith("።")) {
            chunks.add(cur)
            cur = mutableListOf()
            curChars = 0
        }
    }
    if (cur.isNotEmpty()) chunks.add(cur)
    return chunks to map
}

fun findActiveKaraokeSnippet(
    words: List<LiveWordToken>,
    chunks: List<List<LiveWordToken>>,
    wordToChunk: IntArray,
    currentTime: Double
): Pair<Int, List<LiveWordToken>> {
    if (words.isEmpty() || chunks.isEmpty()) return -1 to emptyList()
    var lo = 0
    var hi = words.lastIndex
    var activeIdx = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (words[mid].start <= currentTime) {
            activeIdx = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    val chunkIdx = wordToChunk.getOrElse(activeIdx) { 0 }
    return activeIdx to (chunks.getOrNull(chunkIdx) ?: emptyList())
}

fun resolveVisualAsset(target: String?, assets: Map<String, CourseVisualAsset>): CourseVisualAsset? {
    if (target.isNullOrBlank() || assets.isEmpty()) return null
    assets[target]?.let { return it }
    val trimmed = target.trim()
    assets[trimmed]?.let { return it }
    if (!trimmed.endsWith(".png", ignoreCase = true)) {
        assets["$trimmed.png"]?.let { return it }
    }
    val noExt = trimmed.replace(Regex("""\.(png|jpg|jpeg|webp|svg)$""", RegexOption.IGNORE_CASE), "")
    assets[noExt]?.let { return it }
    val lower = trimmed.lowercase()
    val lowerNoExt = noExt.lowercase()
    for ((k, v) in assets) {
        val kl = k.lowercase()
        if (kl == lower || kl == "$lower.png" || kl.replace(Regex("""\.(png|jpg|jpeg|webp|svg)$""", RegexOption.IGNORE_CASE), "") == lowerNoExt) {
            return v
        }
    }
    return null
}

private fun safeParseJsonObj(raw: String?): JSONObject? {
    if (raw.isNullOrBlank()) return null
    return try {
        JSONObject(raw)
    } catch (_: Exception) {
        try {
            val sanitized = raw.replace(Regex("[\\r\\n\\t]+"), " ").trim()
            JSONObject(sanitized)
        } catch (_: Exception) {
            null
        }
    }
}

private fun parseStageCard(cue: LiveCue): LiveStageCardData? {
    var defaultMode = if (cue.type == "card") "intro" else cue.type
    val obj = cue.targetJson ?: run {
        val m = Regex("""^([a-zA-Z0-9_\-]+):([\s\S]*)$""").find(cue.targetRaw)
        if (m != null) {
            defaultMode = m.groupValues[1]
            safeParseJsonObj(m.groupValues[2])
        } else {
            safeParseJsonObj(cue.targetRaw)
        }
    } ?: return null

    val mode = obj.optString("mode", defaultMode).lowercase()
    if (mode != "intro" && mode != "summary") return null

    val itemsArr = obj.optJSONArray("items")
    val items = if (itemsArr != null) {
        (0 until itemsArr.length()).mapNotNull { idx ->
            val el = itemsArr.opt(idx)
            when (el) {
                is JSONObject -> el.optString("text", "")
                else -> el?.toString().orEmpty()
            }.takeIf { it.isNotBlank() }
        }
    } else emptyList()

    return LiveStageCardData(
        mode = mode,
        badge = obj.optString("badge", "").ifBlank { null },
        title = obj.optString("title", if (mode == "summary") "Summary & Core Synthesis" else "Section Overview"),
        subtitle = obj.optString("subtitle", "").ifBlank { null },
        body = obj.optString("body", "").ifBlank { null },
        items = items
    )
}

fun resolveStageAtTime(
    cues: List<LiveCue>,
    currentTime: Double,
    visualAssets: Map<String, CourseVisualAsset>,
    completedQuizTimes: Set<Double>
): ResolvedStageSnapshot {
    var latestDiagram: LiveCue? = null
    var latestImage: LiveCue? = null
    var latestNodeSlug: String? = null
    var latestBlock: LiveBlockCue? = null
    var latestQuiz: LiveCue? = null
    var latestCard: LiveStageCardData? = null
    val bullets = mutableListOf<String>()
    var stageFocus = "none" // none | diagram | book | image | card

    val textbookCueTypes = setOf("page_block", "show_page", "page", "highlight", "block", "anchor_block")

    for (cue in cues) {
        if (cue.time > currentTime) break
        when (cue.type) {
            "quiz", "interactive_quiz" -> latestQuiz = cue
            "card", "intro", "summary" -> {
                latestCard = parseStageCard(cue)
                latestDiagram = null
                latestImage = null
                latestNodeSlug = null
                latestBlock = null
                stageFocus = "card"
            }
            "show_diagram" -> {
                latestCard = null
                latestBlock = null
                stageFocus = "diagram"
                val raw = cue.targetRaw
                if (raw.contains(":") && resolveVisualAsset(raw, visualAssets) == null) {
                    val parts = raw.split(":", limit = 2)
                    latestDiagram = cue.copy(targetRaw = parts[0])
                    latestNodeSlug = parts.getOrNull(1)
                } else if (raw.contains("#") && resolveVisualAsset(raw, visualAssets) == null) {
                    val parts = raw.split("#", limit = 2)
                    latestDiagram = cue.copy(targetRaw = parts[0])
                    latestNodeSlug = parts.getOrNull(1)
                } else {
                    latestDiagram = cue
                    latestNodeSlug = null
                }
                latestImage = null
            }
            "clear_diagram", "diagram:clear", "hide_diagram" -> {
                latestDiagram = null
                latestNodeSlug = null
                if (stageFocus == "diagram") stageFocus = if (latestImage != null) "image" else "none"
            }
            "show_image" -> {
                latestImage = cue
                latestCard = null
                if (stageFocus != "book") {
                    stageFocus = if (latestDiagram != null) "diagram" else "image"
                }
            }
            "clear_image", "image:clear", "reset_image" -> latestImage = null
            "clear_page", "clear_block", "page:clear", "block:clear", "unpin" -> {
                latestBlock = null
                if (stageFocus == "book") {
                    stageFocus = if (latestDiagram != null) "diagram" else if (latestImage != null) "image" else "none"
                }
            }
            "overview", "zoom_reset" -> {
                latestNodeSlug = "overview"
                latestImage = null
                latestCard = null
                if (latestDiagram != null) stageFocus = "diagram"
            }
            "zoom", "focus", "spotlight" -> {
                latestNodeSlug = cue.targetRaw.ifBlank { null }
                latestCard = null
                if (latestNodeSlug == "overview" || latestNodeSlug == "reset" || latestNodeSlug == "none") {
                    latestImage = null
                }
                if (latestDiagram != null) stageFocus = "diagram"
            }
            "bullet", "note", "takeaway" -> {
                val txt = cue.targetRaw.trim()
                if (txt.isNotEmpty() && txt !in bullets) bullets.add(txt)
            }
            "clear_notes", "notes:clear", "clear_bullets" -> bullets.clear()
            "section", "sub_section", "subsection", "clear_all", "reset_stage" -> {
                bullets.clear()
                latestImage = null
                latestBlock = null
                latestDiagram = null
                latestNodeSlug = null
                latestCard = null
                stageFocus = "none"
            }
            in textbookCueTypes -> {
                val raw = cue.targetRaw.trim()
                val parts = raw.split(":")
                var pg: Int? = null
                var blk = 0
                var sentIdx: Int? = null
                var sentPhrase: String? = null
                when (parts.size) {
                    1 -> pg = parts[0].toIntOrNull()
                    2 -> {
                        pg = parts[0].toIntOrNull()
                        val b = parts[1].toIntOrNull()
                        if (b != null) blk = b else sentPhrase = parts[1].trim()
                    }
                    else -> {
                        pg = parts[0].toIntOrNull()
                        blk = parts[1].toIntOrNull() ?: 0
                        val tail = parts.drop(2).joinToString(":").trim()
                        val sNum = tail.toIntOrNull()
                        if (sNum != null && sNum.toString() == tail) sentIdx = sNum
                        else if (tail.isNotEmpty()) sentPhrase = tail
                    }
                }
                if (stageFocus == "diagram") latestImage = null
                latestDiagram = null
                latestNodeSlug = null
                latestBlock = LiveBlockCue(pg, blk, sentIdx, sentPhrase, cue.time)
                latestCard = null
                stageFocus = "book"
            }
        }
    }

    val effDiagCue = if (stageFocus == "diagram" || (stageFocus == "image" && latestDiagram != null)) latestDiagram else null
    val effBlock = if (stageFocus == "book") latestBlock else null

    val diagAsset = effDiagCue?.let { resolveVisualAsset(it.targetRaw, visualAssets) }
    val imgAsset = latestImage?.let {
        resolveVisualAsset(it.targetRaw, visualAssets) ?: if (it.targetRaw.startsWith("http", ignoreCase = true)) {
            CourseVisualAsset(id = it.targetRaw, assetType = "image", title = it.targetRaw, imageUrl = it.targetRaw)
        } else null
    }

    val uncompletedQuiz = latestQuiz?.takeIf { q ->
        q.time !in completedQuizTimes &&
            ((q.time * 100.0).toInt() / 100.0) !in completedQuizTimes
    }

    val canShowExcerptWithVisual = effBlock != null && !(diagAsset != null && imgAsset != null)
    val isDual = (diagAsset != null && imgAsset != null) || (canShowExcerptWithVisual && (imgAsset != null || diagAsset != null))

    return ResolvedStageSnapshot(
        activeDiagramAsset = diagAsset,
        activeImageAsset = imgAsset,
        activeNodeSlug = if (effDiagCue != null) latestNodeSlug else null,
        activeBlockCue = effBlock,
        activeBullets = bullets,
        activeQuizCue = uncompletedQuiz,
        activeCardData = if (uncompletedQuiz == null) latestCard else null,
        isDualStage = isDual
    )
}

fun parseBulletGlyphAndContent(raw: String): Pair<String, String> {
    val trimmed = raw.trim()
    val numMatch = Regex("""^(\d+[.)])\s*(.*)$""").find(trimmed)
    if (numMatch != null) return numMatch.groupValues[1] to numMatch.groupValues[2]
    val symbols = listOf("•", "·", "◦", "‣", "⁃", "-", "*", "⚡", "✔", "✖", "→", ">", "▶", "■", "◆", "👉", "💡", "📝", "📌")
    for (sym in symbols) {
        if (trimmed.startsWith(sym)) return sym to trimmed.removePrefix(sym).trim()
    }
    return "—" to trimmed
}

private fun ensureBlockJsonArray(blocksJson: JsonElement?): JSONArray {
    if (blocksJson == null) return JSONArray()
    val raw = when (blocksJson) {
        is JsonArray -> blocksJson.toString()
        is JsonObject -> blocksJson.toString()
        is JsonPrimitive -> blocksJson.content
        else -> return JSONArray()
    }.trim()
    if (raw.isEmpty()) return JSONArray()
    return try {
        when {
            raw.startsWith("[") -> JSONArray(raw)
            raw.startsWith("{") -> {
                val obj = JSONObject(raw)
                obj.optJSONArray("content")
                    ?: obj.optJSONArray("blocks")
                    ?: JSONArray().put(obj)
            }
            else -> JSONArray().put(JSONObject().put("type", "paragraph").put("body", raw))
        }
    } catch (_: Exception) {
        JSONArray()
    }
}

private fun normalizeQuoteForMatch(str: String?): String {
    if (str.isNullOrEmpty()) return ""
    return str
        .replace(Regex("[\\u200B\\u200C\\u200D\\u2060\\uFEFF]"), "")
        .replace(Regex("[\\u201C\\u201D]"), "\"")
        .replace(Regex("[\\u2018\\u2019]"), "'")
        .replace(Regex("[\\u2013\\u2014]"), "-")
        .replace('\u00A0', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun buildFlexiblePhraseRegex(phrase: String): Regex? {
    val tokens = normalizeQuoteForMatch(phrase).split(" ").filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null
    val escaped = tokens.map { tok ->
        Regex.escape(tok)
            .replace("\"", """["\u201C\u201D]""")
            .replace("'", """['\u2018\u2019]""")
            .replace("-", """[-\u2013\u2014]""")
    }
    return try {
        Regex(escaped.joinToString("""(?:<[^>]+>|\s)+"""), RegexOption.IGNORE_CASE)
    } catch (_: Exception) {
        null
    }
}

private fun extractBlockPlainText(blk: JSONObject?): String {
    if (blk == null) return ""
    val body = blk.optString("body", "")
    if (body.isNotBlank()) return body
    val items = blk.optJSONArray("items") ?: return ""
    return (0 until items.length()).mapNotNull { i ->
        val it = items.opt(i)
        if (it is JSONObject) it.optString("text", "") else it?.toString()
    }.filter { it.isNotBlank() }.joinToString(" ")
}

fun applyLiveHighlightWithIndex(
    blocksJson: JsonElement?,
    blockIndex: Int,
    phrase: String?,
    sentenceIndex: Int?,
    autoLocateBlock: Boolean = false
): Pair<JsonElement?, Int> {
    val arr = ensureBlockJsonArray(blocksJson)
    if (arr.length() == 0) return blocksJson to blockIndex

    return try {
        var effectiveIdx = blockIndex
        val normPhrase = normalizeQuoteForMatch(phrase).lowercase()
        val flexRe = if (!phrase.isNullOrBlank()) buildFlexiblePhraseRegex(phrase) else null

        if (autoLocateBlock && normPhrase.isNotEmpty()) {
            fun matchesBlock(blk: JSONObject?): Boolean {
                val rawTxt = extractBlockPlainText(blk)
                if (rawTxt.isBlank()) return false
                val normTxt = normalizeQuoteForMatch(rawTxt).lowercase()
                val strippedTxt = normalizeQuoteForMatch(rawTxt.replace(Regex("<[^>]+>"), " ")).lowercase()
                return normTxt.contains(normPhrase) || strippedTxt.contains(normPhrase) || (flexRe?.containsMatchIn(rawTxt) == true)
            }
            val curOk = effectiveIdx in 0 until arr.length() && matchesBlock(arr.optJSONObject(effectiveIdx))
            if (!curOk) {
                for (i in 0 until arr.length()) {
                    if (matchesBlock(arr.optJSONObject(i))) {
                        effectiveIdx = i
                        break
                    }
                }
            }
        }

        if (effectiveIdx in 0 until arr.length()) {
            val b = arr.optJSONObject(effectiveIdx)
            if (b != null) {
                val body = b.optString("body", "")
                val items = b.optJSONArray("items")
                if (!phrase.isNullOrBlank()) {
                    if (body.isNotBlank()) {
                        val lowerPhrase = phrase.lowercase()
                        val matches = Regex("""[^.!?]+[.!?]+(?:\s+|$)|[^.!?]+$""").findAll(body).map { it.value }.toMutableList()
                        var hitSentence = false
                        for (i in matches.indices) {
                            val s = matches[i]
                            val sNorm = normalizeQuoteForMatch(s.replace(Regex("<[^>]+>"), " ")).lowercase()
                            if (s.lowercase().contains(lowerPhrase) || sNorm.contains(normPhrase) || (flexRe?.containsMatchIn(s) == true)) {
                                matches[i] = "<mark class=\"miron-active-sentence\">${s.trim()}</mark>${if (s.endsWith(" ")) " " else ""}"
                                hitSentence = true
                                break
                            }
                        }
                        if (hitSentence) {
                            b.put("body", matches.joinToString(""))
                        } else {
                            val idx = body.indexOf(phrase, ignoreCase = true)
                            if (idx >= 0) {
                                val actual = body.substring(idx, idx + phrase.length)
                                b.put("body", body.substring(0, idx) + "<mark class=\"miron-active-sentence\">$actual</mark>" + body.substring(idx + phrase.length))
                            } else if (flexRe != null) {
                                val m = flexRe.find(body)
                                if (m != null) {
                                    b.put("body", body.substring(0, m.range.first) + "<mark class=\"miron-active-sentence\">${m.value}</mark>" + body.substring(m.range.last + 1))
                                }
                            }
                        }
                    } else if (items != null) {
                        val lowerPhrase = phrase.lowercase()
                        for (i in 0 until items.length()) {
                            val rawItem = items.opt(i)
                            val itemObj = rawItem as? JSONObject
                            val txt = itemObj?.optString("text", "") ?: rawItem?.toString().orEmpty()
                            val tNorm = normalizeQuoteForMatch(txt.replace(Regex("<[^>]+>"), " ")).lowercase()
                            if (txt.isNotBlank() && (txt.lowercase().contains(lowerPhrase) || tNorm.contains(normPhrase) || (flexRe?.containsMatchIn(txt) == true))) {
                                val hl = "<mark class=\"miron-active-sentence\">$txt</mark>"
                                if (itemObj != null) itemObj.put("text", hl) else items.put(i, hl)
                                break
                            }
                        }
                    }
                } else if (sentenceIndex != null) {
                    if (body.isNotBlank()) {
                        val matches = Regex("""[^.!?]+[.!?]+(?:\s+|$)|[^.!?]+$""").findAll(body).map { it.value }.toMutableList()
                        if (sentenceIndex in matches.indices) {
                            val s = matches[sentenceIndex]
                            matches[sentenceIndex] = "<mark class=\"miron-active-sentence\">${s.trim()}</mark>${if (s.endsWith(" ")) " " else ""}"
                            b.put("body", matches.joinToString(""))
                        }
                    } else if (items != null && sentenceIndex in 0 until items.length()) {
                        val rawItem = items.opt(sentenceIndex)
                        val itemObj = rawItem as? JSONObject
                        val txt = itemObj?.optString("text", "") ?: rawItem?.toString().orEmpty()
                        if (txt.isNotBlank()) {
                            val hl = "<mark class=\"miron-active-sentence\">$txt</mark>"
                            if (itemObj != null) itemObj.put("text", hl) else items.put(sentenceIndex, hl)
                        }
                    }
                }
            }
        }
        cueJsonParser.parseToJsonElement(arr.toString()).jsonArray to effectiveIdx
    } catch (_: Exception) {
        blocksJson to blockIndex
    }
}

fun applyLiveHighlightToBlocks(
    blocksJson: JsonElement?,
    blockIndex: Int,
    phrase: String?,
    sentenceIndex: Int?
): JsonElement? = applyLiveHighlightWithIndex(blocksJson, blockIndex, phrase, sentenceIndex, autoLocateBlock = false).first

fun buildLessonPlaylist(
    lessons: List<AudioLessonFull>
): List<ChapterSectionPreview> {
    val out = mutableListOf<ChapterSectionPreview>()
    lessons.forEach { lesson ->
        val dur = lesson.durationSeconds ?: 0.0
        val manifest = parseManifestArray(lesson.sectionsManifest)
        if (manifest.isNotEmpty()) {
            manifest.forEach { sec ->
                val tag = (sec["section_tag"] as? JsonPrimitive)?.content ?: extractTagFromFull(lesson)
                val title = (sec["title"] as? JsonPrimitive)?.content ?: lesson.sectionTitle ?: "Core Lecture"
                val startT = (sec["start_time"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
                val endT = (sec["end_time"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: dur
                val sDur = (sec["duration"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: dur
                out.add(ChapterSectionPreview(lesson.id, tag, title, startT, endT, sDur))
            }
        } else {
            out.add(
                ChapterSectionPreview(
                    lessonId = lesson.id,
                    sectionTag = extractTagFromFull(lesson),
                    title = lesson.sectionTitle ?: "Core Lecture",
                    startTime = 0.0,
                    endTime = dur,
                    duration = dur
                )
            )
        }
    }
    return out
}

private fun extractTagFromFull(lesson: AudioLessonFull): String {
    val m = Regex("""^([0-9]+(?:\.[0-9]+)*)""").find(lesson.sectionTitle.orEmpty())
    return m?.groupValues?.get(1).orEmpty()
}