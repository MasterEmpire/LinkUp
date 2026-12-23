package com.linkup.app.ui.miron.live

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import org.json.JSONArray
import org.json.JSONObject

data class CheckpointQuizOption(
    val id: String,
    val letter: String,
    val text: String,
    val isCorrect: Boolean,
    val description: String
)

data class CheckpointQuizQuestion(
    val id: String,
    val type: String, // "mc" | "tf"
    val prompt: String,
    val hint: String?,
    val explanation: String?,
    val options: List<CheckpointQuizOption>
)

data class MissedQuizOption(
    val id: String,
    val letter: String,
    val text: String,
    val isCorrect: Boolean,
    val isUserChoice: Boolean,
    val description: String
)

data class MissedQuizQuestion(
    val id: String,
    val questionIndex: Int,
    val type: String,
    val prompt: String,
    val selectedOptionId: String,
    val selectedOptionText: String,
    val correctOptionId: String,
    val correctOptionText: String,
    val explanation: String,
    val options: List<MissedQuizOption>
)

fun parseCheckpointQuestions(cue: LiveCue): List<CheckpointQuizQuestion> {
    var defaultType: String? = null
    val parsedAny: Any? = if (cue.targetJson != null) {
        cue.targetJson
    } else {
        val raw = cue.targetRaw.trim()
        val m = Regex("""^(mc|tf):([\s\S]*)$""", RegexOption.IGNORE_CASE).find(raw)
        val body = if (m != null) {
            defaultType = m.groupValues[1].lowercase()
            m.groupValues[2].trim()
        } else raw

        try {
            if (body.startsWith("[")) JSONArray(body) else JSONObject(body)
        } catch (_: Exception) {
            try {
                val clean = body.replace(Regex("[\\r\\n\\t]+"), " ").trim()
                if (clean.startsWith("[")) JSONArray(clean) else JSONObject(clean)
            } catch (_: Exception) {
                null
            }
        }
    }

    val rawArr = when (parsedAny) {
        is JSONArray -> parsedAny
        is JSONObject -> parsedAny.optJSONArray("questions") ?: JSONArray().put(parsedAny)
        else -> return emptyList()
    }

    return (0 until rawArr.length()).mapNotNull { qIdx ->
        val qObj = rawArr.optJSONObject(qIdx) ?: return@mapNotNull null
        val optsArr = qObj.optJSONArray("options") ?: JSONArray()
        val rawType = qObj.optString("type", defaultType ?: "mc").lowercase()
        val looksTf = rawType == "tf" || (optsArr.length() == 2 && (0 until optsArr.length()).any { oi ->
            val o = optsArr.optJSONObject(oi)
            o?.optString("id", "")?.equals("true", true) == true ||
                o?.optString("text", "")?.equals("true", true) == true
        })

        val opts = (0 until optsArr.length()).mapNotNull { oIdx ->
            val o = optsArr.optJSONObject(oIdx) ?: return@mapNotNull null
            val oid = o.opt("id")?.toString() ?: oIdx.toString()
            val text = o.optString("text", "")
            val letter = if (looksTf) {
                if (oid.equals("true", true) || text.equals("true", true)) "T" else "F"
            } else {
                ('A' + oIdx).toString()
            }
            val correctRaw = o.opt("correct")
            val isCorrect = correctRaw == true || correctRaw?.toString()?.equals("true", ignoreCase = true) == true
            CheckpointQuizOption(
                id = oid,
                letter = letter,
                text = text,
                isCorrect = isCorrect,
                description = o.optString("description", "").ifBlank { o.optString("explanation", "") }
            )
        }

        CheckpointQuizQuestion(
            id = qObj.opt("id")?.toString()?.ifBlank { null } ?: "q_$qIdx",
            type = if (looksTf) "tf" else "mc",
            prompt = qObj.optString("prompt", qObj.optString("text", "")),
            hint = qObj.optString("hint", "").ifBlank { null },
            explanation = qObj.optString("explanation", "").ifBlank { null },
            options = opts
        )
    }
}

@Composable
fun MironCheckpointQuizCard(
    quizCue: LiveCue,
    t: (String, String) -> String,
    onComplete: (List<MissedQuizQuestion>) -> Unit
) {
    val colors = LinkUpTheme.colors
    val questions = remember(quizCue.time, quizCue.targetRaw) { parseCheckpointQuestions(quizCue) }
    if (questions.isEmpty()) {
        SleekPrimaryButton(
            text = t("ml_continue_lecture", "Continue Lecture"),
            leadingIcon = LinkUpIcons.Play,
            onClick = { onComplete(emptyList()) }
        )
        return
    }

    var currentIndex by remember(quizCue.time) { mutableIntStateOf(0) }
    var showHint by remember(quizCue.time) { mutableStateOf(false) }
    val userAnswers = remember(quizCue.time) { mutableStateMapOf<String, String>() }

    val q = questions[currentIndex.coerceIn(0, questions.lastIndex)]
    val pickedId = userAnswers[q.id]
    val isAnswered = pickedId != null
    val allAnswered = questions.all { userAnswers[it.id] != null }
    val isLast = currentIndex == questions.lastIndex

    val selectedOpt = q.options.firstOrNull { it.id == pickedId }
    val isSelectedCorrect = selectedOpt?.isCorrect == true
    val feedbackText = selectedOpt?.description?.takeIf { it.isNotBlank() } ?: q.explanation

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = colors.accentTeal
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row: Checkpoint Badge + Hint Lightbulb
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.accentTeal.copy(alpha = 0.14f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(LinkUpIcons.Brain, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (questions.size > 1) {
                            t("ml_checkpoint_ratio", "CHECKPOINT ({cur}/{tot})")
                                .replace("{cur}", "${currentIndex + 1}")
                                .replace("{tot}", "${questions.size}")
                        } else {
                            t("ml_checkpoint_quiz", "CHECKPOINT QUIZ")
                        },
                        color = colors.accentTeal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!q.hint.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (showHint) Color(0xFFF1C40F).copy(alpha = 0.2f) else colors.bg)
                            .border(
                                1.dp,
                                if (showHint) Color(0xFFF1C40F) else colors.border,
                                RoundedCornerShape(99.dp)
                            )
                            .bounceClick { showHint = !showHint }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.Lightbulb, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(13.dp))
                        Text(t("ml_hint", "Hint"), color = Color(0xFFF1C40F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Collapsible Hint Box
            AnimatedVisibility(visible = showHint && !q.hint.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF1C40F).copy(alpha = 0.1f))
                        .border(1.dp, Color(0xFFF1C40F).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(LinkUpIcons.Lightbulb, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(15.dp))
                    Text(q.hint.orEmpty(), color = colors.textPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }

            // Question Prompt
            Text(
                text = q.prompt,
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp
            )

            // Options (2-Col Split for T/F, Stacked for MC)
            if (q.type == "tf" && q.options.size == 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    q.options.forEach { opt ->
                        QuizOptionCard(
                            opt = opt,
                            isAnswered = isAnswered,
                            isSelected = pickedId == opt.id,
                            modifier = Modifier.weight(1f),
                            onClick = { if (!isAnswered) userAnswers[q.id] = opt.id }
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    q.options.forEach { opt ->
                        QuizOptionCard(
                            opt = opt,
                            isAnswered = isAnswered,
                            isSelected = pickedId == opt.id,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { if (!isAnswered) userAnswers[q.id] = opt.id }
                        )
                    }
                }
            }

            // Feedback Description Box
            AnimatedVisibility(visible = isAnswered && !feedbackText.isNullOrBlank()) {
                val fbAccent = if (isSelectedCorrect) colors.accentTeal else colors.liveRed
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(fbAccent.copy(alpha = 0.1f))
                        .border(1.dp, fbAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (isSelectedCorrect) LinkUpIcons.CheckCircle else LinkUpIcons.AlertCircle,
                            contentDescription = null,
                            tint = fbAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSelectedCorrect) t("ml_spot_on", "Spot On!") else t("ml_not_quite", "Not Quite!"),
                            color = fbAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(feedbackText.orEmpty(), color = colors.textPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }

            // Footer Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (currentIndex > 0) {
                            currentIndex--
                            showHint = false
                        }
                    },
                    enabled = currentIndex > 0,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.bg)
                        .border(1.dp, colors.border, CircleShape)
                ) {
                    Icon(
                        LinkUpIcons.ChevronLeft,
                        contentDescription = "Previous",
                        tint = if (currentIndex > 0) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (questions.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        questions.forEachIndexed { idx, item ->
                            val active = idx == currentIndex
                            val answered = userAnswers[item.id] != null
                            Box(
                                modifier = Modifier
                                    .size(if (active) 9.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            active -> colors.accentTeal
                                            answered -> colors.accentTeal.copy(alpha = 0.45f)
                                            else -> colors.border
                                        }
                                    )
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                if (isLast) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (isAnswered && allAnswered) colors.accentTeal else colors.bg)
                            .border(
                                1.dp,
                                if (isAnswered && allAnswered) colors.accentTeal else colors.border,
                                RoundedCornerShape(99.dp)
                            )
                            .bounceClick(enabled = isAnswered && allAnswered) {
                                val missed = questions.mapIndexedNotNull { qIdx, qItem ->
                                    val ansId = userAnswers[qItem.id] ?: return@mapIndexedNotNull null
                                    val picked = qItem.options.firstOrNull { it.id == ansId }
                                    val right = qItem.options.firstOrNull { it.isCorrect }
                                    if (picked != null && !picked.isCorrect) {
                                        MissedQuizQuestion(
                                            id = qItem.id,
                                            questionIndex = qIdx,
                                            type = qItem.type,
                                            prompt = qItem.prompt,
                                            selectedOptionId = picked.id,
                                            selectedOptionText = picked.text,
                                            correctOptionId = right?.id.orEmpty(),
                                            correctOptionText = right?.text.orEmpty(),
                                            explanation = qItem.explanation.orEmpty(),
                                            options = qItem.options.map { o ->
                                                MissedQuizOption(
                                                    id = o.id,
                                                    letter = o.letter,
                                                    text = o.text,
                                                    isCorrect = o.isCorrect,
                                                    isUserChoice = o.id == ansId,
                                                    description = o.description
                                                )
                                            }
                                        )
                                    } else null
                                }
                                onComplete(missed)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = t("ml_continue_lecture", "Continue Lecture"),
                            color = if (isAnswered && allAnswered) Color(0xFF06090B) else colors.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            LinkUpIcons.Play,
                            contentDescription = null,
                            tint = if (isAnswered && allAnswered) Color(0xFF06090B) else colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (isAnswered && currentIndex < questions.lastIndex) {
                                currentIndex++
                                showHint = false
                            }
                        },
                        enabled = isAnswered,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isAnswered) colors.accentTeal else colors.bg)
                            .border(1.dp, if (isAnswered) colors.accentTeal else colors.border, CircleShape)
                    ) {
                        Icon(
                            LinkUpIcons.ChevronRight,
                            contentDescription = "Next",
                            tint = if (isAnswered) Color(0xFF06090B) else colors.textSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizOptionCard(
    opt: CheckpointQuizOption,
    isAnswered: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val isRightReveal = isAnswered && opt.isCorrect
    val isWrongPick = isAnswered && isSelected && !opt.isCorrect
    val isDimmed = isAnswered && !isSelected && !opt.isCorrect

    val borderCol = when {
        isRightReveal -> colors.accentTeal
        isWrongPick -> colors.liveRed
        else -> colors.border
    }
    val bgCol = when {
        isRightReveal -> colors.accentTeal.copy(alpha = 0.14f)
        isWrongPick -> colors.liveRed.copy(alpha = 0.14f)
        else -> colors.bg.copy(alpha = 0.65f)
    }

    Row(
        modifier = modifier
            .alpha(if (isDimmed) 0.48f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .background(bgCol)
            .border(1.3.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable(enabled = !isAnswered, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            isRightReveal -> colors.accentTeal
                            isWrongPick -> colors.liveRed
                            else -> colors.surface
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = opt.letter,
                    color = if (isRightReveal || isWrongPick) Color(0xFF06090B) else colors.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = opt.text,
                color = colors.textPrimary,
                fontSize = 13.5.sp,
                lineHeight = 19.sp
            )
        }
        if (isRightReveal) {
            Icon(LinkUpIcons.CheckCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(17.dp))
        } else if (isWrongPick) {
            Icon(LinkUpIcons.X, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(17.dp))
        }
    }
}