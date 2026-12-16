package com.linkup.app.ui.reader

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.MappedQuestion
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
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

private fun extractOptionTexts(el: JsonElement?): List<String> {
    if (el == null || el !is JsonArray) return emptyList()
    return el.map { item ->
        when (item) {
            is JsonObject -> item["text"]?.jsonPrimitive?.contentOrNull ?: item.toString()
            is JsonPrimitive -> item.contentOrNull ?: ""
            else -> item.toString()
        }
    }
}

private fun extractCorrectBool(el: JsonElement?): Boolean? {
    if (el == null) return null
    return when (el) {
        is JsonPrimitive -> el.booleanOrNull ?: el.contentOrNull?.equals("true", ignoreCase = true)
        else -> null
    }
}

private fun extractCorrectMcIndex(el: JsonElement?): Int {
    if (el == null) return -1
    return when (el) {
        is JsonArray -> el.firstOrNull()?.jsonPrimitive?.intOrNull ?: -1
        is JsonPrimitive -> el.intOrNull ?: -1
        else -> -1
    }
}

private fun extractFibAnswers(el: JsonElement?): List<String> {
    if (el == null) return listOf("")
    return when (el) {
        is JsonArray -> el.map { it.jsonPrimitive.contentOrNull.orEmpty() }
        is JsonPrimitive -> listOf(el.contentOrNull.orEmpty())
        else -> listOf("")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageQuestionsSheet(
    questions: List<MappedQuestion>,
    pageNumber: Int,
    pageKey: String,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onDismiss: () -> Unit
) {
    if (questions.isEmpty()) return
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var qIndex by remember { mutableIntStateOf(0) }
    val q = questions[qIndex.coerceIn(0, questions.lastIndex)]

    val selectedMc = remember { mutableStateMapOf<String, Int>() }
    val selectedBool = remember { mutableStateMapOf<String, Boolean>() }
    val fibInputs = remember { mutableStateMapOf<String, List<String>>() }
    val workoutInputs = remember { mutableStateMapOf<String, String>() }
    val gradedQs = remember { mutableStateMapOf<String, Boolean>() }
    val explanations = remember { mutableStateMapOf<String, String>() }
    val loggedQs = remember { mutableStateMapOf<String, Boolean>() }

    var showExplanation by remember { mutableStateOf(false) }
    var reportTargetId by remember { mutableStateOf<String?>(null) }
    var reportText by remember { mutableStateOf("") }
    var isReporting by remember { mutableStateOf(false) }

    fun trackAttempt(question: MappedQuestion, payload: Any?) {
        if (loggedQs[question.id] == true) return
        loggedQs[question.id] = true
        scope.launch {
            supabase.submitQuestionAttempt(
                questionId = question.id,
                userAnswerJson = payload,
                sourceType = "book_checkpoint",
                sourceId = pageKey,
                topicTag = question.topicTag ?: "Book Review",
                courseCode = question.examMeta?.courseCode ?: "Unknown"
            ).onSuccess { res ->
                val exp = res.optString("explanation", "")
                if (exp.isNotBlank()) explanations[question.id] = exp
            }
        }
    }

    val qType = (q.questionType ?: "multiple_choice").lowercase()
    val isGraded = gradedQs[q.id] == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val uniTitle = q.examMeta?.universityName?.let { uni ->
                    val yr = q.examMeta.date?.take(4)?.let { " • $it" }.orEmpty()
                    "🏛️ $uni$yr"
                } ?: t("ac_univ_exam_archive", "🏛️ University Exam Archive")
                Text(
                    text = uniTitle,
                    color = colors.accentTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${qIndex + 1} / ${questions.size}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }
            HorizontalDivider(color = colors.border)

            // Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = q.text,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Serif,
                    lineHeight = 25.sp
                )

                when (qType) {
                    "true_false" -> {
                        val correctBool = extractCorrectBool(q.correctAnswer)
                        val picked = selectedBool[q.id]
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(true to t("true", "TRUE"), false to t("false", "FALSE")).forEach { (valBool, label) ->
                                val isSelected = picked == valBool
                                val borderColor = when {
                                    isGraded && correctBool == valBool -> colors.accentTeal
                                    isGraded && isSelected && correctBool != valBool -> colors.liveRed
                                    isSelected -> colors.accentTeal
                                    else -> colors.border
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(borderColor.copy(alpha = if (isSelected || (isGraded && correctBool == valBool)) 0.14f else 0.04f))
                                        .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isGraded) {
                                            selectedBool[q.id] = valBool
                                            gradedQs[q.id] = true
                                            trackAttempt(q, if (valBool) "True" else "False")
                                        }
                                        .padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (valBool) Icons.Rounded.Check else Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = borderColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(label, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    "fill_in_the_blank" -> {
                        val expected = extractFibAnswers(q.correctAnswer)
                        val currentList = fibInputs[q.id] ?: List(expected.size) { "" }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            expected.forEachIndexed { idx, ans ->
                                val valStr = currentList.getOrNull(idx).orEmpty()
                                val ok = valStr.trim().equals(ans.trim(), ignoreCase = true)
                                OutlinedTextField(
                                    value = valStr,
                                    onValueChange = { txt ->
                                        val updated = currentList.toMutableList()
                                        while (updated.size <= idx) updated.add("")
                                        updated[idx] = txt
                                        fibInputs[q.id] = updated
                                    },
                                    enabled = !isGraded,
                                    label = { Text(t("ac_blank_n", "Blank {n}").replace("{n}", "${idx + 1}")) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = if (isGraded) (if (ok) colors.accentTeal else colors.liveRed) else colors.accentTeal,
                                        unfocusedBorderColor = if (isGraded) (if (ok) colors.accentTeal else colors.liveRed) else colors.border,
                                        focusedTextColor = colors.textPrimary,
                                        unfocusedTextColor = colors.textPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (!isGraded) {
                                Button(
                                    onClick = {
                                        gradedQs[q.id] = true
                                        trackAttempt(q, JSONArray(currentList))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(t("check", "Check"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    "workout", "short_answer" -> {
                        val currentText = workoutInputs[q.id].orEmpty()
                        OutlinedTextField(
                            value = currentText,
                            onValueChange = { workoutInputs[q.id] = it },
                            enabled = !isGraded,
                            minLines = 4,
                            placeholder = { Text(t("ac_workout_ph", "Show your work or write your answer here...")) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accentTeal,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!isGraded) {
                            Button(
                                onClick = {
                                    gradedQs[q.id] = true
                                    trackAttempt(q, currentText)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(t("check", "Check"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    else -> {
                        // Multiple Choice / Reading Comprehension
                        val options = extractOptionTexts(q.options)
                        val correctIdx = extractCorrectMcIndex(q.correctAnswer)
                        val pickedIdx = selectedMc[q.id]

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            options.forEachIndexed { idx, optText ->
                                val isSelected = pickedIdx == idx
                                val isRight = isGraded && idx == correctIdx
                                val isWrong = isGraded && isSelected && !isRight
                                val borderColor = when {
                                    isRight -> colors.accentTeal
                                    isWrong -> colors.liveRed
                                    isSelected -> colors.accentTeal
                                    else -> colors.border
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(borderColor.copy(alpha = if (isRight || isWrong || isSelected) 0.12f else 0.03f))
                                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isGraded) {
                                            selectedMc[q.id] = idx
                                            gradedQs[q.id] = true
                                            trackAttempt(q, optText)
                                        }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(if (isRight || isSelected) borderColor else Color.Transparent)
                                            .border(2.dp, borderColor, CircleShape)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(optText, color = colors.textPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                                }
                            }
                        }
                    }
                }

                if (showExplanation) {
                    val expText = explanations[q.id] ?: q.explanation
                        ?: t("ac_no_explanation", "No explanation provided for this question.")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accentTeal.copy(alpha = 0.08f))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = t("reader_miron_synthesis", "Miron Synthesis").uppercase(),
                            color = colors.accentTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(expText, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 20.sp)
                    }
                }
            }

            // Footer Navigation
            HorizontalDivider(color = colors.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            if (qIndex > 0) {
                                qIndex--
                                showExplanation = false
                            }
                        },
                        enabled = qIndex > 0,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = colors.textPrimary)
                    }
                    IconButton(
                        onClick = {
                            if (qIndex < questions.lastIndex) {
                                qIndex++
                                showExplanation = false
                            }
                        },
                        enabled = qIndex < questions.lastIndex,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = colors.textPrimary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { reportTargetId = q.id },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.liveRed.copy(alpha = 0.1f))
                            .border(1.dp, colors.liveRed.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = "Report", tint = colors.liveRed, modifier = Modifier.size(16.dp))
                    }

                    if (isGraded) {
                        OutlinedButton(
                            onClick = { showExplanation = !showExplanation },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t("explain", "Explain"), color = colors.accentTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    reportTargetId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { if (!isReporting) reportTargetId = null },
            containerColor = colors.surface,
            title = {
                Text(t("exam_report_issue", "Report Issue"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = t("ac_report_desc", "Did you find an error, typo, or invalid option? Describe it below (optional)."),
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = reportText,
                        onValueChange = { reportText = it },
                        minLines = 3,
                        placeholder = { Text(t("ac_report_ph", "E.g. Correct answer should be Option B...")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentTeal,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isReporting,
                    onClick = {
                        isReporting = true
                        scope.launch {
                            supabase.submitQuestionReport(targetId, "book", reportText.trim())
                                .onSuccess {
                                    Toast.makeText(context, t("ac_report_sent", "Report submitted securely."), Toast.LENGTH_SHORT).show()
                                    reportText = ""
                                    reportTargetId = null
                                }.onFailure {
                                    Toast.makeText(context, t("ac_report_err", "Failed to send report."), Toast.LENGTH_SHORT).show()
                                }
                            isReporting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C))
                ) {
                    Text(t("ac_report_submit", "Submit Report"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(enabled = !isReporting, onClick = { reportTargetId = null }) {
                    Text(t("common_cancel", "Cancel"), color = colors.textSecondary)
                }
            }
        )
    }
}