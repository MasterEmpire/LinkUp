package com.linkup.app.ui.exams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.ExamQuestion
import com.linkup.app.data.QuestionHintResponse
import com.linkup.app.ui.theme.LinkUpTheme

data class HintUiState(
    val open: Boolean = false,
    val loading: Boolean = false,
    val data: QuestionHintResponse? = null
)

@Composable
fun ExamQuestionCard(
    q: ExamQuestion,
    index: Int,
    answer: ExamUserAnswer?,
    isFlagged: Boolean,
    isEvaluated: Boolean,
    gradingMode: String?,
    hintState: HintUiState?,
    activeMatchLeftIndex: Int?,
    t: (String, String) -> String,
    onSelectAnswer: (ExamUserAnswer) -> Unit,
    onEvaluate: () -> Unit,
    onToggleFlag: () -> Unit,
    onToggleHint: () -> Unit,
    onSetActiveMatchLeft: (Int?) -> Unit,
    onReport: () -> Unit,
    onShowInBook: (QuestionHintResponse) -> Unit
) {
    val colors = LinkUpTheme.colors
    var isExplanationOpen by remember(q.id) { mutableStateOf(false) }

    val qType = remember(q) { ExamQuestionHelper.normalizedType(q) }
    val matchData = remember(q) {
        if (qType == "matching") ExamQuestionHelper.extractMatchingData(q) else null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Meta Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("ac_question_n", "Question {n}").replace("{n}", "${index + 1}").uppercase(),
                color = colors.accentTeal,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onReport, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Warning, contentDescription = "Report", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onToggleHint,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (hintState?.open == true) Color(0xFFB1D34B) else Color.Transparent)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "Hint",
                        tint = if (hintState?.open == true) Color.Black else Color(0xFFB1D34B),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onToggleFlag, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (isFlagged) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                        contentDescription = "Flag",
                        tint = if (isFlagged) colors.warning else colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Question Text
        Text(
            text = q.text,
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontFamily = FontFamily.Serif,
            lineHeight = 24.sp
        )

        // Answer Input Area
        when {
            qType == "true_false" -> {
                val correctBool = remember(q) { ExamQuestionHelper.extractCorrectBool(q.correctAnswer) }
                val picked = (answer as? ExamUserAnswer.BoolPick)?.value
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(true to t("true", "TRUE"), false to t("false", "FALSE")).forEach { (boolVal, label) ->
                        val isSelected = picked == boolVal
                        val borderColor = when {
                            isEvaluated && correctBool == boolVal -> colors.accentTeal
                            isEvaluated && isSelected && correctBool != boolVal -> colors.liveRed
                            isSelected -> colors.textPrimary.copy(alpha = 0.5f)
                            else -> colors.border
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isEvaluated && correctBool == boolVal -> colors.accentTeal.copy(alpha = 0.12f)
                                        isEvaluated && isSelected && correctBool != boolVal -> colors.liveRed.copy(alpha = 0.12f)
                                        isSelected -> Color.White.copy(alpha = 0.06f)
                                        else -> colors.surface
                                    }
                                )
                                .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
                                .clickable(enabled = !isEvaluated) {
                                    onSelectAnswer(ExamUserAnswer.BoolPick(boolVal))
                                    if (gradingMode == "on_the_go") onEvaluate()
                                }
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (boolVal) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = if (isEvaluated || isSelected) borderColor else colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = label,
                                color = if (isEvaluated || isSelected) colors.textPrimary else colors.textSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }

            qType == "matching" && matchData != null && matchData.leftColumn.isNotEmpty() -> {
                val pairs = (answer as? ExamUserAnswer.MatchPick)?.pairs ?: emptyMap()
                val correctMap = remember(q) { ExamQuestionHelper.extractCorrectMatching(q.correctAnswer) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Column A
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matchData.leftColumn.forEachIndexed { lIdx, itemText ->
                            val pickedRight = pairs[lIdx]
                            val isPaired = pickedRight != null
                            val isActive = activeMatchLeftIndex == lIdx
                            val pairGraded = isEvaluated || (gradingMode == "on_the_go" && isPaired)
                            val expectedRight = correctMap[lIdx]
                            val isMatchCorrect = isPaired && pickedRight == expectedRight

                            val borderColor = when {
                                pairGraded && isMatchCorrect -> colors.accentTeal
                                pairGraded && isPaired && !isMatchCorrect -> colors.liveRed
                                isActive -> colors.accentTeal
                                isPaired -> colors.textPrimary.copy(alpha = 0.35f)
                                else -> colors.border
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isActive) colors.accentTeal.copy(alpha = 0.12f) else colors.surface)
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !pairGraded) {
                                        onSetActiveMatchLeft(if (isActive) null else lIdx)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${lIdx + 1}. ", color = colors.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(itemText, color = colors.textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                if (pickedRight != null) {
                                    Spacer(Modifier.width(4.dp))
                                    if (pairGraded && !isMatchCorrect) {
                                        Text(
                                            text = ('A' + pickedRight).toString(),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textDecoration = TextDecoration.LineThrough,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.liveRed)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = expectedRight?.let { ('A' + it).toString() } ?: "?",
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.accentTeal)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    } else {
                                        Text(
                                            text = ('A' + pickedRight).toString(),
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.accentTeal)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Column B
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matchData.rightColumn.forEachIndexed { rIdx, itemText ->
                            val usedByLeft = pairs.entries.firstOrNull { it.value == rIdx }?.key
                            val isUsed = usedByLeft != null
                            val isListening = activeMatchLeftIndex != null && !isEvaluated

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isListening && !isUsed) colors.accentTeal.copy(alpha = 0.08f) else colors.surface)
                                    .border(
                                        1.dp,
                                        if (isListening && !isUsed) colors.accentTeal.copy(alpha = 0.6f) else colors.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = isListening) {
                                        val leftIdx = activeMatchLeftIndex ?: return@clickable
                                        val pairGraded = isEvaluated || (gradingMode == "on_the_go" && pairs[leftIdx] != null)
                                        if (!pairGraded) {
                                            val updated = pairs.toMutableMap()
                                            if (usedByLeft != null) updated.remove(usedByLeft)
                                            updated[leftIdx] = rIdx
                                            onSelectAnswer(ExamUserAnswer.MatchPick(updated))
                                            onSetActiveMatchLeft(null)
                                            if (gradingMode == "on_the_go" && updated.size == matchData.leftColumn.size) {
                                                onEvaluate()
                                            }
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${'A' + rIdx}. ",
                                    color = if (isUsed) colors.textSecondary.copy(alpha = 0.35f) else colors.textSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = itemText,
                                    color = if (isUsed) colors.textPrimary.copy(alpha = 0.35f) else colors.textPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            qType == "fill_in_the_blank" -> {
                val expected = remember(q) { ExamQuestionHelper.extractCorrectFib(q.correctAnswer) }
                val blankCount = expected.size.coerceAtLeast(1)
                val currentList = (answer as? ExamUserAnswer.FibPick)?.values ?: List(blankCount) { "" }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until blankCount) {
                        val valStr = currentList.getOrNull(i).orEmpty()
                        val ok = expected.getOrNull(i)?.trim()?.equals(valStr.trim(), ignoreCase = true) == true
                        OutlinedTextField(
                            value = valStr,
                            onValueChange = { txt ->
                                val updated = currentList.toMutableList()
                                while (updated.size <= i) updated.add("")
                                updated[i] = txt
                                onSelectAnswer(ExamUserAnswer.FibPick(updated))
                            },
                            enabled = !isEvaluated,
                            placeholder = { Text(t("ac_blank_n", "Blank {n}").replace("{n}", "${i + 1}")) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (isEvaluated) (if (ok) colors.accentTeal else colors.liveRed) else colors.accentTeal,
                                unfocusedBorderColor = if (isEvaluated) (if (ok) colors.accentTeal else colors.liveRed) else colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            qType == "workout" || qType == "short_answer" -> {
                val currentTxt = (answer as? ExamUserAnswer.TextPick)?.text.orEmpty()
                OutlinedTextField(
                    value = currentTxt,
                    onValueChange = { onSelectAnswer(ExamUserAnswer.TextPick(it)) },
                    enabled = !isEvaluated,
                    minLines = 3,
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
            }

            else -> {
                val options = remember(q) { ExamQuestionHelper.extractOptionTexts(q.options) }
                val correctIdx = remember(q) { ExamQuestionHelper.extractCorrectMcIndex(q.correctAnswer) }
                val pickedIdx = (answer as? ExamUserAnswer.McPick)?.index

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEachIndexed { oIdx, optText ->
                        val isSelected = pickedIdx == oIdx
                        val isRight = isEvaluated && oIdx == correctIdx
                        val isWrong = isEvaluated && isSelected && !isRight

                        val borderColor = when {
                            isRight -> colors.accentTeal
                            isWrong -> colors.liveRed
                            isSelected -> colors.textPrimary.copy(alpha = 0.45f)
                            else -> colors.border
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isRight -> colors.accentTeal.copy(alpha = 0.12f)
                                        isWrong -> colors.liveRed.copy(alpha = 0.12f)
                                        isSelected -> Color.White.copy(alpha = 0.05f)
                                        else -> colors.surface
                                    }
                                )
                                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isEvaluated) {
                                    onSelectAnswer(ExamUserAnswer.McPick(oIdx, optText))
                                    if (gradingMode == "on_the_go") onEvaluate()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isRight || isWrong || isSelected) borderColor else Color.Transparent)
                                    .border(2.dp, borderColor, CircleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(optText, color = colors.textPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
        }

        if (gradingMode == "on_the_go" && !isEvaluated && (qType == "fill_in_the_blank" || qType == "workout" || qType == "short_answer")) {
            OutlinedButton(
                onClick = onEvaluate,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("exam_check_answer", "Check Answer"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        // Expandable Miron Explanation
        if (isEvaluated && !q.explanation.isNullOrBlank()) {
            OutlinedButton(
                onClick = { isExplanationOpen = !isExplanationOpen },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isExplanationOpen) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = colors.accentTeal,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isExplanationOpen) t("exam_hide_explain", "Hide Explanation") else t("exam_view_miron_explain", "View Miron Explanation"),
                    color = colors.accentTeal,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (isExplanationOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentTeal.copy(alpha = 0.08f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = t("reader_miron_synthesis", "Miron Synthesis").uppercase(),
                            color = colors.accentTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = q.explanation.replace("**", ""),
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        // Textbook Hint Snapshot
        if (hintState?.open == true) {
            when {
                hintState.loading -> {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = Color(0xFFB1D34B), strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(t("ac_locating_source", "Locating document source..."), color = Color(0xFFB1D34B), fontSize = 13.sp)
                    }
                }

                hintState.data?.found == true -> {
                    val hint = hintState.data
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE4E4E7), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF4F4F5))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hint.bookTitle ?: "Textbook",
                                color = Color(0xFF555555),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = t("ml_badge_page", "Page {p}").replace("{p}", "${hint.pageNumber ?: 1}"),
                                color = Color(0xFF555555),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = hint.snippet?.takeIf { it.isNotBlank() } ?: "Source passage found on Page ${hint.pageNumber ?: 1}.",
                            color = Color(0xFF1A1A1A),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Serif,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(onClick = onToggleHint, shape = RoundedCornerShape(8.dp)) {
                            Text(t("common_close", "Close"), color = colors.textSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onShowInBook(hint) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(t("exam_show_in_book", "Show in Book"), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = t("ac_no_book_map", "No direct textbook source mapped for this question."),
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = colors.border)
    }
}