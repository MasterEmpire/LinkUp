package com.linkup.app.ui.miron.live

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.CourseVisualAsset
import org.json.JSONObject
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.components.MironConnectionRing
import com.linkup.app.ui.components.MironRingState
import com.linkup.app.ui.components.MironVoiceEqualizer
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

private fun extractDiagramNodes(asset: CourseVisualAsset?): List<String> {
    if (asset == null) return emptyList()
    val metaStr = asset.metadata?.toString()
    if (!metaStr.isNullOrBlank()) {
        try {
            val camArr = JSONObject(metaStr).optJSONArray("camera_nodes")
            if (camArr != null && camArr.length() > 0) {
                val fromMeta = (0 until camArr.length()).mapNotNull { i ->
                    camArr.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
                if (fromMeta.isNotEmpty()) return fromMeta
            }
        } catch (_: Exception) {}
    }
    val payload = asset.contentPayload
    if (payload.isNullOrBlank()) return emptyList()
    return Regex("""data-node=["']([^"']+)["']""")
        .findAll(payload)
        .map { it.groupValues[1] }
        .distinct()
        .toList()
}

@Composable
fun MironLiveQaOverlay(
    state: QaUiState,
    t: (String, String) -> String,
    onAskQuestion: (String, Boolean) -> Unit,
    onSelectDiagramNode: (String?) -> Unit,
    onSelectBookBlock: (Int?) -> Unit,
    onSelectQuizQuestion: (String) -> Unit,
    onSetVisualMode: (String) -> Unit,
    onStopTour: () -> Unit,
    onRetryConnection: () -> Unit,
    onDoneResume: () -> Unit,
    onSkipBridge: () -> Unit
) {
    if (!state.isOpen) return

    val colors = LinkUpTheme.colors
    var inputText by remember { mutableStateOf("") }
    var ccEnabled by remember { mutableStateOf(false) }
    val chatListState = rememberLazyListState()

    val diagramNodes = remember(state.diagramAsset?.id, state.diagramAsset?.contentPayload, state.diagramAsset?.metadata) {
        extractDiagramNodes(state.diagramAsset)
    }

    LaunchedEffect(state.messages.size, state.liveTranscript, state.qaPhase) {
        if (state.messages.isNotEmpty()) {
            chatListState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val isBridging = state.qaPhase == "bridging"
    val isThinking = state.qaPhase == "thinking"
    val isSpeaking = state.qaPhase == "speaking"

    BackHandler {
        if (isBridging) onSkipBridge() else onDoneResume()
    }

    val showQuizStage = state.qaMode == "quiz_review" && state.quizQuestions.isNotEmpty()
    val showHtmlCardStage = !showQuizStage && state.activeVisual != null && state.visualMode == "card"
    val showBookStage = !showQuizStage && !showHtmlCardStage && state.qaMode == "book_review" && state.bookAsset != null &&
        (state.visualMode == "book" || state.visualMode != "diagram")
    val showDiagramStage = !showQuizStage && !showBookStage && !showHtmlCardStage && state.diagramAsset != null &&
        (state.visualMode == "diagram" || state.activeVisual == null)

    val statusLabel = when {
        isBridging -> t("ml_qa_returning", "Returning to lesson...")
        isThinking -> if (state.isTourActive) {
            t("ml_qa_prep_beat", "Preparing Beat #{n}...").replace("{n}", "${state.tourBeat}")
        } else t("ml_qa_thinking", "Miron is thinking...")
        isSpeaking -> if (state.isTourActive) {
            t("ml_qa_explaining_beat", "Explaining Beat #{n}...").replace("{n}", "${state.tourBeat}")
        } else t("ml_qa_explaining", "Miron is explaining...")
        state.connectionState == "reconnecting" -> t("ml_qa_reconnecting", "Reconnecting to Miron...")
        state.connectionState == "connecting" -> t("miron_connecting", "Connecting to Miron...")
        else -> t("ml_qa_ready", "Ask anything — lecture paused")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val qaRingState = when {
                    state.connectionState == "error" -> MironRingState.ERROR
                    state.connectionState == "connecting" || state.connectionState == "reconnecting" -> MironRingState.CONNECTING
                    isThinking -> MironRingState.THINKING
                    isSpeaking || isBridging -> MironRingState.SPEAKING
                    else -> MironRingState.IDLE
                }
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    MironConnectionRing(
                        ringState = qaRingState,
                        size = 44.dp
                    )
                    AsyncImage(
                        model = LinkUpConfig.MIRON_AVATAR_URL,
                        contentDescription = "Miron",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (showQuizStage) t("ml_qa_quiz_review", "Quiz Review") else "Miron Live",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.isTourActive) {
                                t("ml_qa_beat", "BEAT #{n}").replace("{n}", "${state.tourBeat}")
                            } else {
                                t("ml_qa_lecture_paused", "LECTURE PAUSED")
                            },
                            color = if (state.isTourActive) colors.accentTeal else colors.warning,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background((if (state.isTourActive) colors.accentTeal else colors.warning).copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = statusLabel,
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.isTourActive) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.liveRed.copy(alpha = 0.14f))
                            .border(1.dp, colors.liveRed.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                            .bounceClick(onClick = onStopTour)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(t("ml_qa_stop_tour", "Stop Tour"), color = colors.liveRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.accentTeal)
                        .bounceClick { if (isBridging) onSkipBridge() else onDoneResume() }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (isBridging) LinkUpIcons.ArrowRight else LinkUpIcons.Play,
                        contentDescription = null,
                        tint = Color(0xFF06090B),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isBridging) {
                            t("ml_qa_skip_to_lesson", "Skip")
                        } else if (state.hasAskedQuestion) {
                            t("ml_qa_done_back", "Done")
                        } else {
                            t("common_back", "Back")
                        },
                        color = Color(0xFF06090B),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Main Stage
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.errorMsg?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.liveRed.copy(alpha = 0.14f))
                        .border(1.dp, colors.liveRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(LinkUpIcons.AlertTriangle, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(15.dp))
                    Text(err, color = colors.liveRed, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.liveRed)
                            .bounceClick(onClick = onRetryConnection)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(t("common_retry", "Retry"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (showQuizStage || showBookStage || showDiagramStage || showHtmlCardStage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            showQuizStage -> t("ml_qa_quiz_review", "Quiz Review")
                            showBookStage -> t("ml_br_header", "PAGE {p} • {title}")
                                .replace("{p}", "${state.bookAsset!!.pageNumber}")
                                .replace("{title}", state.bookAsset.bookTitle)
                            showDiagramStage -> state.diagramAsset?.title ?: t("ml_badge_diagram", "Interactive Diagram")
                            else -> state.activeVisual?.title ?: t("ml_qa_whiteboard", "Visual Whiteboard")
                        },
                        color = colors.accentTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.diagramAsset != null && !showDiagramStage) {
                            Text(
                                text = t("ml_badge_diagram", "Diagram"),
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onSetVisualMode("diagram") }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (state.activeVisual != null && !showHtmlCardStage) {
                            Text(
                                text = t("ml_qa_view_card", "Card"),
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onSetVisualMode("card") }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (state.bookAsset != null && !showBookStage) {
                            Text(
                                text = t("ml_badge_page", "Page {p}").replace("{p}", "${state.bookAsset.pageNumber}"),
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onSetVisualMode("book") }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (isSpeaking) {
                            MironVoiceEqualizer(isSpeaking = true, barColor = colors.accentTeal)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (ccEnabled) colors.accentTeal.copy(alpha = 0.16f) else colors.surface)
                                .border(1.dp, if (ccEnabled) colors.accentTeal else colors.border, RoundedCornerShape(8.dp))
                                .clickable { ccEnabled = !ccEnabled }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("CC", color = if (ccEnabled) colors.accentTeal else colors.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    showQuizStage -> {
                        MironQuizReviewStage(
                            questions = state.quizQuestions,
                            focusedStep = state.focusedQuizStep,
                            t = t,
                            onSelectQuestion = onSelectQuizQuestion
                        )
                    }
                    showBookStage -> {
                        MironBookReviewStage(
                            bookAsset = state.bookAsset!!,
                            focusedStep = state.focusedBookStep,
                            hasAskedQuestion = state.hasAskedQuestion,
                            t = t,
                            onSelectBlock = onSelectBookBlock,
                            onAskQuestion = onAskQuestion
                        )
                    }
                    showDiagramStage -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MironSvgDiagramStage(
                                asset = state.diagramAsset!!,
                                focusedNodeSlug = state.focusedNodeId,
                                modifier = Modifier.weight(1f)
                            )
                            if (!state.hasAskedQuestion && diagramNodes.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(colors.accentTeal)
                                                .bounceClick {
                                                    onAskQuestion(
                                                        t("ml_qa_walk_diagram_prompt", "Walk me through this entire diagram step by step."),
                                                        true
                                                    )
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(13.dp))
                                            Text(t("ml_qa_walk_diagram", "Walk me through this diagram"), color = Color(0xFF06090B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(colors.surface)
                                                .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                                                .bounceClick {
                                                    onAskQuestion(t("ml_qa_key_takeaway_prompt", "Summarize the main relationship shown here."), false)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                        ) {
                                            Text(t("ml_qa_key_takeaway_btn", "Key takeaway here"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            if (diagramNodes.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        val active = state.focusedNodeId == null
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(if (active) colors.accentTeal else colors.surface)
                                                .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                                                .clickable { onSelectDiagramNode(null) }
                                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                        ) {
                                            Text(t("ml_qa_overview", "↺ Overview"), color = if (active) Color(0xFF06090B) else colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    items(diagramNodes) { slug ->
                                        val active = state.focusedNodeId == slug
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(if (active) colors.accentTeal else colors.surface)
                                                .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                                                .clickable { onSelectDiagramNode(slug) }
                                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                slug.replace(Regex("[-_]"), " "),
                                                color = if (active) Color(0xFF06090B) else colors.textSecondary,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    showHtmlCardStage -> {
                        MironQaWhiteboardWebView(
                            visual = state.activeVisual!!,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    !state.hasAskedQuestion -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = LinkUpConfig.MIRON_AVATAR_URL,
                                contentDescription = "Miron",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, colors.accentTeal, CircleShape)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = t("ml_qa_hero_title", "What would you like clarified?"),
                                color = colors.textPrimary,
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = t("ml_qa_hero_sub", "Type a quick question below — Miron remembers what was just explained and will pick right back up when you're done."),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.messages, key = { it.id }) { m ->
                                val isUser = m.role == "user"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 300.dp)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 16.dp,
                                                    topEnd = 16.dp,
                                                    bottomStart = if (isUser) 16.dp else 4.dp,
                                                    bottomEnd = if (isUser) 4.dp else 16.dp
                                                )
                                            )
                                            .background(if (isUser) colors.accentTeal else colors.surfaceElevated)
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = m.text,
                                            color = if (isUser) Color(0xFF06090B) else colors.textPrimary,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.sp
                                        )
                                    }
                                }
                            }
                            if ((isThinking || isBridging) && state.liveTranscript.isBlank()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.surfaceElevated)
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            if (isBridging) t("ml_qa_wrapping_up", "Wrapping up and returning...")
                                            else t("ml_qa_thinking_short", "Thinking..."),
                                            color = colors.accentTeal,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            if (state.liveTranscript.isNotBlank()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 300.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.surfaceElevated)
                                            .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(state.liveTranscript, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 19.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Visual Stage Live Caption Bar
            val lastUser = state.messages.lastOrNull { it.role == "user" }
            val latestSpoken = state.liveTranscript.ifBlank { state.messages.lastOrNull { it.role == "miron" }?.text.orEmpty() }
            if (ccEnabled && (showQuizStage || showBookStage || showDiagramStage || showHtmlCardStage) &&
                (lastUser != null || latestSpoken.isNotBlank() || isThinking || isBridging || isSpeaking)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (lastUser != null) {
                        Text(
                            "${t("ml_qa_you", "You:")} ${lastUser.text}",
                            color = colors.accentTeal,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = when {
                            isThinking && state.liveTranscript.isBlank() -> t("ml_qa_thinking_short", "Thinking...")
                            isBridging && state.liveTranscript.isBlank() -> t("ml_qa_returning_short", "Returning to the lecture...")
                            latestSpoken.isNotBlank() -> latestSpoken
                            else -> statusLabel
                        },
                        color = Color.White,
                        fontSize = 12.5.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Input Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isBridging) t("ml_qa_returning", "Returning to lecture...") else t("ml_qa_ph_general", "Type your question for Miron..."),
                            color = colors.textSecondary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { if (!isBridging && it.length <= 600) inputText = it },
                        enabled = !isBridging,
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(colors.accentTeal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val canSend = inputText.isNotBlank() && !isBridging
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (canSend) colors.accentTeal else colors.accentTeal.copy(alpha = 0.25f))
                    .bounceClick(enabled = canSend) {
                        val q = inputText.trim()
                        inputText = ""
                        onAskQuestion(q, false)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(LinkUpIcons.Send, contentDescription = "Send", tint = Color(0xFF06090B), modifier = Modifier.size(17.dp))
            }
        }
    }
}