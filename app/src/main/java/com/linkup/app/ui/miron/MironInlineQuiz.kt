package com.linkup.app.ui.miron

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal data class InlineQuizQuestion(
    val id: String,
    val text: String,
    val type: String,
    val options: List<String>
)

internal data class InlineQuizData(
    val id: Int,
    val title: String,
    val courseCode: String,
    val questions: List<InlineQuizQuestion>
)

private val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)

internal fun parseInlineQuizById(quizzesJson: String?, quizId: Int): InlineQuizData? {
    if (quizzesJson.isNullOrBlank()) return null
    return try {
        val arr = JSONArray(quizzesJson)
        for (i in 0 until arr.length()) {
            val qObj = arr.optJSONObject(i) ?: continue
            if (qObj.optInt("id", -1) != quizId) continue
            val rawQs = qObj.optJSONArray("questions") ?: JSONArray()
            val questions = (0 until rawQs.length()).mapNotNull { qi ->
                val item = rawQs.optJSONObject(qi) ?: return@mapNotNull null
                val rawOpts = item.optJSONArray("options")
                val opts = if (rawOpts != null) {
                    (0 until rawOpts.length()).map { oi ->
                        val optEl = rawOpts.opt(oi)
                        if (optEl is JSONObject) optEl.optString("text", optEl.toString())
                        else optEl?.toString().orEmpty()
                    }
                } else emptyList()
                InlineQuizQuestion(
                    id = item.optString("id", "q_${qi + 1}"),
                    text = item.optString("text", ""),
                    type = item.optString("question_type", "multiple_choice").lowercase(),
                    options = opts
                )
            }
            return InlineQuizData(
                id = quizId,
                title = qObj.optString("title", "Quick Quiz"),
                courseCode = qObj.optString("course_code", "Miron Chat"),
                questions = questions
            )
        }
        null
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun MironInlineQuiz(
    quiz: InlineQuizData,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onSubmitToMiron: (String) -> Unit
) {
    val colors = LinkUpTheme.colors
    val scope = rememberCoroutineScope()
    val answers = remember(quiz.id) { mutableStateMapOf<String, String>() }
    var submitted by remember(quiz.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sleekCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.surface,
                accentGlow = colors.accentTeal.copy(alpha = 0.45f)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.accentTeal.copy(alpha = 0.08f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(LinkUpIcons.HelpCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
            Text(
                text = quiz.title.uppercase(),
                color = colors.accentTeal,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
        HorizontalDivider(color = colors.accentTeal.copy(alpha = 0.22f))

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            quiz.questions.forEachIndexed { idx, q ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "${idx + 1}. ",
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            MironRichChunk(markdown = q.text, isStreaming = false)
                        }
                    }

                    if (q.type == "true_false") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("True" to t("true", "TRUE"), "False" to t("false", "FALSE")).forEach { (value, label) ->
                                val active = answers[q.id] == value
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.accentTeal.copy(alpha = 0.16f) else colors.bg)
                                        .border(1.5.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !submitted) { answers[q.id] = value }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        color = if (active) colors.accentTeal else colors.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            q.options.forEach { opt ->
                                val active = answers[q.id] == opt
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.accentTeal.copy(alpha = 0.12f) else colors.bg)
                                        .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !submitted) { answers[q.id] = opt }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(if (active) colors.accentTeal else Color.Transparent)
                                            .border(2.dp, if (active) colors.accentTeal else colors.textSecondary, CircleShape)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        MironRichChunk(markdown = opt, isStreaming = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (submitted) colors.surfaceElevated else colors.accentTeal)
                    .bounceClick(enabled = !submitted) {
                        submitted = true
                        val summary = quiz.questions.mapIndexed { i, q ->
                            val ans = answers[q.id] ?: "Skipped"
                            "Question ${i + 1}: \"${q.text}\"\nMy Selected Answer: $ans"
                        }.joinToString("\n\n")
                        onSubmitToMiron(
                            "[Quiz Submission: ${quiz.title}]\n\n$summary\n\nPlease evaluate my answers, score them, and explain any mistakes in your informal peer tone."
                        )
                        scope.launch {
                            quiz.questions.forEach { q ->
                                if (uuidRegex.matches(q.id)) {
                                    supabase.submitQuestionAttempt(
                                        questionId = q.id,
                                        userAnswerJson = answers[q.id] ?: JSONObject.NULL,
                                        sourceType = "miron_quiz",
                                        sourceId = "",
                                        topicTag = quiz.title,
                                        courseCode = quiz.courseCode
                                    )
                                }
                            }
                        }
                    }
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (submitted) t("quiz_submitted", "Submitted") else t("quiz_submit", "Submit"),
                    color = if (submitted) colors.textSecondary else Color(0xFF06090B),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    LinkUpIcons.Check,
                    contentDescription = null,
                    tint = if (submitted) colors.textSecondary else Color(0xFF06090B),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}