package com.linkup.app.ui.exams

import com.linkup.app.data.ExamQuestion
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONArray
import org.json.JSONObject

data class NormalizedMatchingData(
    val leftColumn: List<String>,
    val rightColumn: List<String>
)

sealed interface ExamUserAnswer {
    data class BoolPick(val value: Boolean) : ExamUserAnswer
    data class McPick(val index: Int, val text: String) : ExamUserAnswer
    data class MatchPick(val pairs: Map<Int, Int>) : ExamUserAnswer
    data class FibPick(val values: List<String>) : ExamUserAnswer
    data class TextPick(val text: String) : ExamUserAnswer
}

object ExamQuestionHelper {

    fun normalizedType(q: ExamQuestion): String {
        val raw = (q.questionType ?: "").lowercase()
        val hasMatchingOpt = (q.options as? JsonArray)?.any {
            val s = (it as? JsonPrimitive)?.contentOrNull ?: (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
            s.contains("Column A")
        } == true
        return when {
            raw == "matching" || q.matchingData != null || hasMatchingOpt -> "matching"
            raw.isBlank() -> "multiple_choice"
            else -> raw
        }
    }

    fun extractOptionTexts(el: JsonElement?): List<String> {
        if (el !is JsonArray) return emptyList()
        return el.map { item ->
            when (item) {
                is JsonObject -> item["text"]?.jsonPrimitive?.contentOrNull ?: item.toString()
                is JsonPrimitive -> item.contentOrNull ?: ""
                else -> item.toString()
            }
        }
    }

    fun extractMatchingData(q: ExamQuestion): NormalizedMatchingData {
        val md = q.matchingData as? JsonObject
        val leftArr = md?.get("left_column") as? JsonArray
        val rightArr = md?.get("right_column") as? JsonArray
        if (leftArr != null && rightArr != null && leftArr.isNotEmpty()) {
            return NormalizedMatchingData(
                leftColumn = extractOptionTexts(leftArr),
                rightColumn = extractOptionTexts(rightArr)
            )
        }
        val opts = extractOptionTexts(q.options)
        val leftStr = opts.firstOrNull { it.contains("Column A") }
        val rightStr = opts.firstOrNull { it.contains("Column B") }
        if (leftStr != null && rightStr != null) {
            fun parseCol(raw: String, prefix: String, regex: Regex): List<String> {
                val cleaned = raw.replace(Regex(".*$prefix:?", RegexOption.IGNORE_CASE), "").trim()
                val matches = regex.findAll(cleaned).toList()
                if (matches.isEmpty()) return emptyList()
                val out = mutableListOf<String>()
                for (i in matches.indices) {
                    val start = matches[i].range.last + 1
                    val end = if (i + 1 < matches.size) matches[i + 1].range.first else cleaned.length
                    val piece = cleaned.substring(start, end).trim().replace(Regex("[,;]+$"), "").trim()
                    if (piece.isNotBlank()) out.add(piece)
                }
                return out
            }
            return NormalizedMatchingData(
                leftColumn = parseCol(leftStr, "Column A", Regex("""\b\d+\.\s*""")),
                rightColumn = parseCol(rightStr, "Column B", Regex("""\b[A-Z]\.\s*"""))
            )
        }
        return NormalizedMatchingData(emptyList(), emptyList())
    }

    fun extractCorrectBool(el: JsonElement?): Boolean? {
        val prim = el as? JsonPrimitive ?: return null
        return prim.booleanOrNull ?: prim.contentOrNull?.equals("true", ignoreCase = true)
    }

    fun extractCorrectMcIndex(el: JsonElement?): Int {
        return when (el) {
            is JsonArray -> el.firstOrNull()?.jsonPrimitive?.intOrNull ?: -1
            is JsonPrimitive -> el.intOrNull ?: -1
            else -> -1
        }
    }

    fun extractCorrectMatching(el: JsonElement?): Map<Int, Int> {
        val obj = el as? JsonObject ?: return emptyMap()
        val map = mutableMapOf<Int, Int>()
        obj.forEach { (k, v) ->
            val keyInt = k.toIntOrNull()
            val valInt = (v as? JsonPrimitive)?.intOrNull
            if (keyInt != null && valInt != null) map[keyInt] = valInt
        }
        return map
    }

    fun extractCorrectFib(el: JsonElement?): List<String> {
        return when (el) {
            is JsonArray -> el.map { (it as? JsonPrimitive)?.contentOrNull.orEmpty() }
            is JsonPrimitive -> listOf(el.contentOrNull.orEmpty())
            else -> emptyList()
        }
    }

    fun evaluateAnswer(q: ExamQuestion, answer: ExamUserAnswer?): Boolean {
        if (answer == null) return false
        return when (normalizedType(q)) {
            "true_false" -> {
                val expected = extractCorrectBool(q.correctAnswer)
                val picked = (answer as? ExamUserAnswer.BoolPick)?.value
                expected != null && picked == expected
            }
            "multiple_choice", "reading_comprehension" -> {
                val expectedIdx = extractCorrectMcIndex(q.correctAnswer)
                val pickedIdx = (answer as? ExamUserAnswer.McPick)?.index ?: -1
                pickedIdx != -1 && pickedIdx == expectedIdx
            }
            "matching" -> {
                val expectedMap = extractCorrectMatching(q.correctAnswer)
                val pickedMap = (answer as? ExamUserAnswer.MatchPick)?.pairs ?: return false
                expectedMap.isNotEmpty() && expectedMap.all { (k, v) -> pickedMap[k] == v }
            }
            "fill_in_the_blank" -> {
                val expected = extractCorrectFib(q.correctAnswer)
                val picked = (answer as? ExamUserAnswer.FibPick)?.values ?: return false
                expected.isNotEmpty() && expected.indices.all { idx ->
                    (picked.getOrNull(idx) ?: "").trim().equals(expected[idx].trim(), ignoreCase = true)
                }
            }
            else -> true
        }
    }

    fun toRpcPayload(answer: ExamUserAnswer?): Any {
        return when (answer) {
            is ExamUserAnswer.BoolPick -> if (answer.value) "True" else "False"
            is ExamUserAnswer.McPick -> answer.text
            is ExamUserAnswer.MatchPick -> JSONObject().apply {
                answer.pairs.forEach { (k, v) -> put(k.toString(), v) }
            }
            is ExamUserAnswer.FibPick -> JSONArray(answer.values)
            is ExamUserAnswer.TextPick -> answer.text
            null -> JSONObject.NULL
        }
    }
}