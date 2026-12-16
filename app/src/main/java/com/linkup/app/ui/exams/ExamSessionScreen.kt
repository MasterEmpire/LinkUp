package com.linkup.app.ui.exams

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.SleekTextField
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.BookItem
import com.linkup.app.data.ExamItem
import com.linkup.app.data.ExamQuestion
import com.linkup.app.data.ExamSection
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val typeOrder = mapOf(
    "true_false" to 1,
    "matching" to 2,
    "reading_comprehension" to 3,
    "multiple_choice" to 4,
    "fill_in_the_blank" to 5,
    "short_answer" to 6,
    "workout" to 7
)

private val typeTitles = mapOf(
    "true_false" to ("ac_sec_tf" to "Part: True or False"),
    "matching" to ("ac_sec_match" to "Part: Matching"),
    "reading_comprehension" to ("ac_sec_rc" to "Part: Reading Comprehension"),
    "multiple_choice" to ("ac_sec_mc" to "Part: Multiple Choice"),
    "fill_in_the_blank" to ("ac_sec_fib" to "Part: Fill in the Blanks"),
    "short_answer" to ("ac_sec_short" to "Part: Short Answer"),
    "workout" to ("ac_sec_workout" to "Part: Workout")
)

private val typeInstructions = mapOf(
    "true_false" to ("ac_inst_tf" to "Read each statement carefully and decide whether it is True or False."),
    "matching" to ("ac_inst_match" to "Match the items in Column A with the correct items in Column B."),
    "reading_comprehension" to ("ac_inst_rc" to "Read the passage and answer the questions that follow."),
    "multiple_choice" to ("ac_inst_mc" to "Choose the best answer from the given alternatives."),
    "fill_in_the_blank" to ("ac_inst_fib" to "Fill in the blank spaces with the appropriate word or phrase."),
    "short_answer" to ("ac_inst_short" to "Provide a concise and accurate answer for each question."),
    "workout" to ("ac_inst_workout" to "Show all necessary steps and clearly state your final answer.")
)

private sealed interface ExamListRow {
    data class SectionHeader(val id: String, val title: String, val instructions: String) : ExamListRow
    data class QuestionRow(val question: ExamQuestion, val globalIndex: Int) : ExamListRow
}

private fun formatTimer(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

@Composable
fun ExamSessionScreen(
    exam: ExamItem,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onOpenBookAtPage: (BookItem, Int) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var loading by remember { mutableStateOf(true) }
    var courseName by remember { mutableStateOf(exam.courseName ?: "Assessment") }
    var courseCode by remember { mutableStateOf(exam.courseCode ?: "EXAM") }
    var sections by remember { mutableStateOf<List<ExamSection>>(emptyList()) }
    var timeLeft by remember { mutableIntStateOf((exam.timeAllowedMinutes ?: 60) * 60) }

    var gradingMode by remember { mutableStateOf(storage.getExamGradingMode()) }
    var showModeModal by remember { mutableStateOf(storage.getExamGradingMode() == null) }
    var dontShowAgain by remember { mutableStateOf(false) }
    var showResultsModal by remember { mutableStateOf(false) }

    val answers = remember { mutableStateMapOf<String, ExamUserAnswer>() }
    val flagged = remember { mutableStateMapOf<String, Boolean>() }
    val evaluatedQs = remember { mutableStateMapOf<String, Boolean>() }
    val loggedQs = remember { mutableStateMapOf<String, Boolean>() }
    val hints = remember { mutableStateMapOf<String, HintUiState>() }
    val activeMatchLeft = remember { mutableStateMapOf<String, Int?>() }
    val explanations = remember { mutableStateMapOf<String, String>() }

    var reportTargetId by remember { mutableStateOf<String?>(null) }
    var reportText by remember { mutableStateOf("") }
    var isReporting by remember { mutableStateOf(false) }

    LaunchedEffect(exam.id) {
        loading = true
        supabase.fetchExamQuestions(exam.id).onSuccess { res ->
            courseName = res.courseName?.takeIf { it.isNotBlank() } ?: courseName
            courseCode = res.courseCode?.takeIf { it.isNotBlank() } ?: courseCode
            val allQs = res.sections.flatMap { it.questions }
            val grouped = allQs.groupBy { ExamQuestionHelper.normalizedType(it) }
            val sortedKeys = grouped.keys.sortedBy { typeOrder[it] ?: 99 }
            sections = sortedKeys.map { key ->
                val tPair = typeTitles[key]
                val iPair = typeInstructions[key]
                ExamSection(
                    id = "sec-$key",
                    title = if (tPair != null) t(tPair.first, tPair.second) else "Part: ${key.replace('_', ' ')}",
                    instructions = if (iPair != null) t(iPair.first, iPair.second) else "",
                    questions = grouped[key].orEmpty()
                )
            }
        }
        loading = false
    }

    LaunchedEffect(showModeModal, showResultsModal, loading) {
        if (showModeModal || showResultsModal || loading) return@LaunchedEffect
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft -= 1
        }
    }

    val allQuestions = remember(sections) { sections.flatMap { it.questions } }
    val flatRows = remember(sections) {
        val rows = mutableListOf<ExamListRow>()
        var gIdx = 0
        sections.forEach { sec ->
            rows.add(ExamListRow.SectionHeader(sec.id, sec.title, sec.instructions))
            sec.questions.forEach { q ->
                rows.add(ExamListRow.QuestionRow(q, gIdx))
                gIdx++
            }
        }
        rows
    }

    val questionRowIndexMap = remember(flatRows) {
        val map = mutableMapOf<String, Int>()
        flatRows.forEachIndexed { idx, row ->
            if (row is ExamListRow.QuestionRow) map[row.question.id] = idx
        }
        map
    }

    fun evaluateSingleQuestion(q: ExamQuestion) {
        evaluatedQs[q.id] = true
        if (loggedQs[q.id] == true) return
        loggedQs[q.id] = true
        scope.launch {
            supabase.submitQuestionAttempt(
                questionId = q.id,
                userAnswerJson = ExamQuestionHelper.toRpcPayload(answers[q.id]),
                sourceType = "exam",
                sourceId = exam.id,
                topicTag = q.topicTag ?: q.questionType ?: "Exam Topic",
                courseCode = courseCode
            ).onSuccess { res ->
                val exp = res.optString("explanation", "")
                if (exp.isNotBlank()) explanations[q.id] = exp
            }
        }
    }

    fun finishExam() {
        val batch = JSONArray()
        allQuestions.forEach { q ->
            if (evaluatedQs[q.id] != true && answers[q.id] != null && loggedQs[q.id] != true) {
                loggedQs[q.id] = true
                batch.put(
                    JSONObject()
                        .put("question_id", q.id)
                        .put("user_answer", ExamQuestionHelper.toRpcPayload(answers[q.id]))
                        .put("source_type", "exam")
                        .put("source_id", exam.id)
                        .put("topic_tag", q.topicTag ?: q.questionType ?: "Exam Topic")
                        .put("course_code", courseCode)
                )
            }
        }
        if (batch.length() > 0) {
            scope.launch { supabase.submitQuestionAttemptsBatch(batch) }
        }
        showResultsModal = true
    }

    BackHandler {
        when {
            reportTargetId != null -> reportTargetId = null
            showResultsModal -> onClose()
            else -> onClose()
        }
    }

    val totalCount = allQuestions.size.coerceAtLeast(1)
    val answeredCount = answers.size
    val progressRatio = (answeredCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.ChevronLeft, contentDescription = "Exit", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = courseCode.uppercase(),
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = courseName,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Serif,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val isUrgent = timeLeft < 300
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isUrgent) colors.liveRed.copy(alpha = 0.1f) else colors.bg)
                        .border(1.dp, if (isUrgent) colors.liveRed.copy(alpha = 0.4f) else colors.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = formatTimer(timeLeft),
                        color = if (isUrgent) colors.liveRed else colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Quick Question Nav Strip
            if (allQuestions.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(0.5.dp, colors.border),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(allQuestions, key = { _, q -> q.id }) { idx, q ->
                        val ans = answers[q.id]
                        val evaluated = evaluatedQs[q.id] == true || showResultsModal
                        val isWrong = evaluated && ans != null && !ExamQuestionHelper.evaluateAnswer(q, ans)
                        val isFlagged = flagged[q.id] == true

                        val bgColor = when {
                            isWrong -> colors.liveRed.copy(alpha = 0.16f)
                            ans != null -> colors.accentTeal.copy(alpha = 0.16f)
                            else -> colors.bg
                        }
                        val borderColor = when {
                            isFlagged -> colors.warning
                            isWrong -> colors.liveRed.copy(alpha = 0.5f)
                            ans != null -> colors.accentTeal.copy(alpha = 0.5f)
                            else -> colors.border
                        }
                        val textColor = when {
                            isFlagged -> colors.warning
                            isWrong -> colors.liveRed
                            ans != null -> colors.accentTeal
                            else -> colors.textSecondary
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable {
                                    questionRowIndexMap[q.id]?.let { rowIdx ->
                                        scope.launch { listState.animateScrollToItem(rowIdx) }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Questions Viewport
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (loading) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = colors.accentTeal)
                        Spacer(Modifier.height(12.dp))
                        Text(t("ac_assembling_exam", "Assembling Exam Papers..."), color = colors.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        itemsIndexed(
                            flatRows,
                            key = { _, row ->
                                when (row) {
                                    is ExamListRow.SectionHeader -> row.id
                                    is ExamListRow.QuestionRow -> row.question.id
                                }
                            }
                        ) { _, row ->
                            when (row) {
                                is ExamListRow.SectionHeader -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 6.dp)
                                    ) {
                                        Text(
                                            text = row.title,
                                            color = colors.accentTeal,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (row.instructions.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = row.instructions,
                                                color = colors.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        HorizontalDivider(color = colors.border)
                                    }
                                }

                                is ExamListRow.QuestionRow -> {
                                    val q = row.question
                                    val patchedQ = explanations[q.id]?.let { q.copy(explanation = it) } ?: q
                                    ExamQuestionCard(
                                        q = patchedQ,
                                        index = row.globalIndex,
                                        answer = answers[q.id],
                                        isFlagged = flagged[q.id] == true,
                                        isEvaluated = evaluatedQs[q.id] == true || showResultsModal,
                                        gradingMode = gradingMode,
                                        hintState = hints[q.id],
                                        activeMatchLeftIndex = activeMatchLeft[q.id],
                                        t = t,
                                        onSelectAnswer = { ans -> answers[q.id] = ans },
                                        onEvaluate = { evaluateSingleQuestion(q) },
                                        onToggleFlag = { flagged[q.id] = !(flagged[q.id] == true) },
                                        onToggleHint = {
                                            val cur = hints[q.id]
                                            if (cur?.data != null || cur?.loading == true) {
                                                hints[q.id] = cur.copy(open = !cur.open)
                                            } else {
                                                hints[q.id] = HintUiState(open = true, loading = true)
                                                scope.launch {
                                                    val res = supabase.fetchQuestionHint(q.id).getOrNull()
                                                        ?: com.linkup.app.data.QuestionHintResponse(found = false)
                                                    val latestOpen = hints[q.id]?.open ?: true
                                                    hints[q.id] = HintUiState(open = latestOpen, loading = false, data = res)
                                                }
                                            }
                                        },
                                        onSetActiveMatchLeft = { lIdx -> activeMatchLeft[q.id] = lIdx },
                                        onReport = { reportTargetId = q.id },
                                        onShowInBook = { hint ->
                                            if (!hint.bookId.isNullOrBlank()) {
                                                onOpenBookAtPage(
                                                    BookItem(
                                                        id = hint.bookId,
                                                        title = hint.bookTitle ?: courseName,
                                                        courseCode = courseCode
                                                    ),
                                                    hint.pageNumber ?: 1
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Session Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(0.5.dp, colors.border)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$answeredCount / $totalCount Answered", color = colors.textSecondary, fontSize = 11.sp)
                        Text("${(progressRatio * 100).toInt()}%", color = colors.textSecondary, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        color = colors.accentTeal,
                        trackColor = colors.border,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                }

                SleekPrimaryButton(
                    text = t("exam_finish_btn", "Finish Exam"),
                    onClick = { finishExam() }
                )
            }
        }
    }

    if (showModeModal) {
        SleekModalDialog(
            onDismissRequest = { if (gradingMode != null) showModeModal = false else onClose() },
            icon = LinkUpIcons.Zap,
            iconTint = colors.accentTeal,
            eyebrow = "EXAM MODE",
            title = t("exam_mode_prompt_title", "How do you want to practice?"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = t("exam_mode_prompt_subtitle", "You can adjust this preference later in your settings."),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.bg, accentGlow = colors.accentTeal)
                            .bounceClick {
                                if (dontShowAgain) storage.setExamGradingMode("on_the_go")
                                gradingMode = "on_the_go"
                                showModeModal = false
                            }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(t("exam_mode_instant_title", "Grade as I go"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text(t("exam_mode_instant_desc", "Immediate feedback after every question."), color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.bg)
                            .bounceClick {
                                if (dontShowAgain) storage.setExamGradingMode("at_end")
                                gradingMode = "at_end"
                                showModeModal = false
                            }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(LinkUpIcons.Flag, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(t("exam_mode_end_title", "Grade at the end"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text(t("exam_mode_end_desc", "Simulate a real exam environment."), color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { dontShowAgain = !dontShowAgain },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = dontShowAgain,
                            onCheckedChange = { dontShowAgain = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accentTeal)
                        )
                        Text(t("exam_mode_dont_show", "Don't show this again"), color = colors.textSecondary, fontSize = 13.sp)
                    }
                }
            },
            actions = {}
        )
    }

    // Results Modal
    if (showResultsModal) {
        val correctCount = allQuestions.count { q ->
            answers[q.id] != null && ExamQuestionHelper.evaluateAnswer(q, answers[q.id])
        }
        val pct = ((correctCount.toFloat() / totalCount.toFloat()) * 100).toInt()
        SleekModalDialog(
            onDismissRequest = onClose,
            icon = LinkUpIcons.Award,
            iconTint = colors.accentTeal,
            eyebrow = "SCORE",
            title = t("exam_completed_title", "Exam Completed!"),
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .border(4.dp, colors.accentTeal, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$pct%", color = colors.accentTeal, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = t("exam_time_left", "Time Remaining: {time}").replace("{time}", formatTimer(timeLeft)),
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("exam_return_btn", "Return to Pavilion"),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    // Report Issue Dialog
    reportTargetId?.let { targetId ->
        SleekModalDialog(
            onDismissRequest = { if (!isReporting) reportTargetId = null },
            icon = LinkUpIcons.AlertTriangle,
            iconTint = colors.liveRed,
            eyebrow = "FEEDBACK",
            title = t("exam_report_issue", "Report Issue"),
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = t("ac_report_desc", "Did you find an error, typo, or invalid option? Describe it below (optional)."),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    SleekTextField(
                        value = reportText,
                        onValueChange = { reportText = it },
                        placeholder = t("ac_report_ph", "E.g. The correct answer should be Option B..."),
                        singleLine = false
                    )
                }
            },
            actions = {
                SleekPrimaryButton(
                    text = t("ac_report_submit", "Submit Report"),
                    enabled = !isReporting,
                    isLoading = isReporting,
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        isReporting = true
                        scope.launch {
                            supabase.submitBookReaderReport(targetId, "exam", reportText.trim())
                                .onSuccess {
                                    Toast.makeText(context, t("ac_report_sent", "Report submitted securely."), Toast.LENGTH_SHORT).show()
                                    reportText = ""
                                    reportTargetId = null
                                }
                                .onFailure {
                                    Toast.makeText(context, t("ac_report_err", "Failed to send report."), Toast.LENGTH_SHORT).show()
                                }
                            isReporting = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    enabled = !isReporting,
                    contentColor = colors.textSecondary,
                    onClick = { reportTargetId = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}
    if (showModeModal) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.surface,
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = t("exam_mode_prompt_title", "How do you want to practice?"),
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = t("exam_mode_prompt_subtitle", "You can adjust this preference later in your settings."),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable {
                                if (dontShowAgain) storage.setExamGradingMode("on_the_go")
                                gradingMode = "on_the_go"
                                showModeModal = false
                            }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(t("exam_mode_instant_title", "Grade as I go"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text(t("exam_mode_instant_desc", "Immediate feedback after every question."), color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable {
                                if (dontShowAgain) storage.setExamGradingMode("at_end")
                                gradingMode = "at_end"
                                showModeModal = false
                            }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(t("exam_mode_end_title", "Grade at the end"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text(t("exam_mode_end_desc", "Simulate a real exam environment."), color = colors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { dontShowAgain = !dontShowAgain },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = dontShowAgain,
                            onCheckedChange = { dontShowAgain = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accentTeal)
                        )
                        Text(t("exam_mode_dont_show", "Don't show this again"), color = colors.textSecondary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Results Modal
    if (showResultsModal) {
        val correctCount = allQuestions.count { q ->
            answers[q.id] != null && ExamQuestionHelper.evaluateAnswer(q, answers[q.id])
        }
        val pct = ((correctCount.toFloat() / totalCount.toFloat()) * 100).toInt()
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.surface,
            title = {
                Text(
                    text = t("exam_completed_title", "Exam Completed!"),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .border(4.dp, colors.accentTeal, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$pct%", color = colors.accentTeal, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = t("exam_time_left", "Time Remaining: {time}").replace("{time}", formatTimer(timeLeft)),
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t("exam_return_btn", "Return to Pavilion"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Report Issue Dialog
    reportTargetId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { if (!isReporting) reportTargetId = null },
            containerColor = colors.surface,
            title = {
                Text(t("exam_report_issue", "Report Issue"), color = colors.liveRed, fontWeight = FontWeight.Bold)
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
                        placeholder = { Text(t("ac_report_ph", "E.g. The correct answer should be Option B...")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.liveRed,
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
                            supabase.submitBookReaderReport(targetId, "exam", reportText.trim())
                                .onSuccess {
                                    Toast.makeText(context, t("ac_report_sent", "Report submitted securely."), Toast.LENGTH_SHORT).show()
                                    reportText = ""
                                    reportTargetId = null
                                }
                                .onFailure {
                                    Toast.makeText(context, t("ac_report_err", "Failed to send report."), Toast.LENGTH_SHORT).show()
                                }
                            isReporting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.liveRed, contentColor = Color.White)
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