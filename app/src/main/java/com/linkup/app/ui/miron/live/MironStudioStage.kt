package com.linkup.app.ui.miron.live

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.AudioLessonFull
import com.linkup.app.data.BookItem
import com.linkup.app.data.BookPageBlockRow
import com.linkup.app.data.CourseVisualAsset
import com.linkup.app.ui.components.SleekBottomSheet
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay

@Composable
fun MironStudioStage(
    book: BookItem,
    customCss: String?,
    explicitPrefix: String?,
    pageOffset: Int,
    activeLesson: AudioLessonFull,
    sections: List<ChapterSectionPreview>,
    activeSectionIndex: Int,
    completedLessonIds: Set<String>,
    visualAssets: Map<String, CourseVisualAsset>,
    pageBlocks: Map<Int, BookPageBlockRow>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentTime: Double,
    duration: Double,
    playbackRate: Float,
    completedQuizTimes: Set<Double>,
    t: (String, String) -> String,
    onTogglePlay: () -> Unit,
    onSeek: (Double) -> Unit,
    onSkip: (Double) -> Unit,
    onCycleSpeed: () -> Unit,
    onSelectSection: (ChapterSectionPreview) -> Unit,
    onStepSection: (Int) -> Unit,
    onCompleteQuizCheckpoint: (Double) -> Unit,
    onOpenLiveQA: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val railState = rememberLazyListState()

    val cues = remember(activeLesson.id, activeLesson.cueTimeline) {
        parseLessonCues(activeLesson.cueTimeline)
    }
    val words = remember(activeLesson.id, activeLesson.wordTimestamps) {
        parseWordTimestamps(activeLesson.wordTimestamps)
    }
    val (karaokeChunks, wordToChunk) = remember(words) {
        buildKaraokeChunks(words)
    }

    val stageSnap = remember(cues, currentTime, visualAssets, completedQuizTimes) {
        resolveStageAtTime(cues, currentTime, visualAssets, completedQuizTimes)
    }
    val (activeWordIdx, karaokeSnippet) = remember(words, karaokeChunks, wordToChunk, currentTime) {
        findActiveKaraokeSnippet(words, karaokeChunks, wordToChunk, currentTime)
    }

    val quizMarkers = remember(cues, duration, completedQuizTimes) {
        if (duration <= 0.0) emptyList()
        else cues.filter { it.type == "quiz" || it.type == "interactive_quiz" }.map { q ->
            LiveQuizMarker(
                time = q.time,
                pct = (q.time / duration).toFloat().coerceIn(0.01f, 0.99f),
                completed = q.time in completedQuizTimes
            )
        }
    }

    var ccEnabled by remember { mutableStateOf(false) }
    var isNotesCollapsed by remember { mutableStateOf(false) }
    var isNotesSheetOpen by remember { mutableStateOf(false) }
    var isOutlineOpen by remember { mutableStateOf(false) }

    // Spotlight Takeaway Banner (auto-dwells for 2.8s when a new bullet fires)
    var spotlightBullet by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var lastBulletCount by remember(activeLesson.id) { mutableStateOf(0) }
    LaunchedEffect(stageSnap.activeBullets.size, activeLesson.id) {
        val sz = stageSnap.activeBullets.size
        if (sz > lastBulletCount && stageSnap.activeQuizCue == null && stageSnap.activeCardData == null) {
            spotlightBullet = (sz - 1) to stageSnap.activeBullets.last()
            lastBulletCount = sz
            delay(2800L)
            spotlightBullet = null
        } else {
            lastBulletCount = sz
        }
    }

    // Auto-scroll section rail
    LaunchedEffect(activeSectionIndex) {
        if (activeSectionIndex in sections.indices) {
            railState.animateScrollToItem(activeSectionIndex)
        }
    }

    // Auto-pause at uncompleted quiz checkpoint
    LaunchedEffect(stageSnap.activeQuizCue?.time, isPlaying) {
        if (stageSnap.activeQuizCue != null && isPlaying) {
            onTogglePlay()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // --- MAIN STAGE AREA ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val quizCue = stageSnap.activeQuizCue
            val cardData = stageSnap.activeCardData
            val blockCue = stageSnap.activeBlockCue
            val diagAsset = stageSnap.activeDiagramAsset
            val imgAsset = stageSnap.activeImageAsset
            val pageRow = blockCue?.let {
                pageBlocks[it.page ?: activeLesson.pageNumber ?: 1]
            }

            when {
                quizCue != null -> {
                    // Wave 3 plugs full MironQuizCard right here!
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(22.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = colors.accentTeal
                                )
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(LinkUpIcons.Brain, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(34.dp))
                            Text(t("ml_checkpoint_quiz", "CHECKPOINT QUIZ"), color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Interactive checkpoint quizzes unlock in Wave 3! Tap below to continue the audio lecture.",
                                color = colors.textSecondary,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                            SleekPrimaryButton(
                                text = t("ml_continue_lecture", "Continue Lecture"),
                                leadingIcon = LinkUpIcons.Play,
                                onClick = {
                                    onCompleteQuizCheckpoint(quizCue.time)
                                    onTogglePlay()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                cardData != null -> {
                    MironBookendStageCard(
                        cardData = cardData,
                        isSpeaking = isPlaying && !isBuffering,
                        t = t
                    )
                }
                stageSnap.isDualStage -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (diagAsset != null) {
                            if (diagAsset.assetType == "diagram_svg" && !diagAsset.contentPayload.isNullOrBlank()) {
                                MironSvgDiagramStage(
                                    asset = diagAsset,
                                    focusedNodeSlug = stageSnap.activeNodeSlug,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                MironSpecimenImageCard(asset = diagAsset, modifier = Modifier.weight(1f))
                            }
                        }
                        if (imgAsset != null) {
                            MironSpecimenImageCard(asset = imgAsset, modifier = Modifier.weight(1f))
                        }
                        if (pageRow != null && blockCue != null && !(diagAsset != null && imgAsset != null)) {
                            MironTextbookStageView(
                                book = book,
                                customCss = customCss,
                                explicitPrefix = explicitPrefix,
                                pageOffset = pageOffset,
                                pageRow = pageRow,
                                blockCue = blockCue,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                diagAsset != null -> {
                    if (diagAsset.assetType == "diagram_svg" && !diagAsset.contentPayload.isNullOrBlank()) {
                        MironSvgDiagramStage(
                            asset = diagAsset,
                            focusedNodeSlug = stageSnap.activeNodeSlug,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        MironSpecimenImageCard(asset = diagAsset, modifier = Modifier.fillMaxSize())
                    }
                }
                imgAsset != null -> {
                    MironSpecimenImageCard(asset = imgAsset, modifier = Modifier.fillMaxSize())
                }
                pageRow != null && blockCue != null -> {
                    MironTextbookStageView(
                        book = book,
                        customCss = customCss,
                        explicitPrefix = explicitPrefix,
                        pageOffset = pageOffset,
                        pageRow = pageRow,
                        blockCue = blockCue,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    MironSoundwaveStage(
                        sectionTitle = sections.getOrNull(activeSectionIndex)?.title ?: activeLesson.sectionTitle ?: "Lecture",
                        isSpeaking = isPlaying && !isBuffering,
                        isBuffering = isBuffering,
                        t = t
                    )
                }
            }

            // Stage Mode Chip (top-left)
            val modeText = when {
                quizCue != null -> t("ml_badge_checkpoint", "Checkpoint")
                cardData != null -> if (cardData.mode == "summary") t("ml_badge_recap", "Recap") else t("ml_badge_roadmap", "Roadmap")
                stageSnap.isDualStage -> t("ml_badge_split", "Split View")
                pageRow != null -> t("ml_badge_page", "Page {p}").replace("{p}", "${pageRow.pageNumber}")
                imgAsset != null -> t("ml_badge_specimen", "Specimen")
                diagAsset != null -> t("ml_badge_diagram", "Diagram")
                else -> null
            }
            if (!modeText.isNullOrBlank()) {
                Text(
                    text = modeText.uppercase(),
                    color = colors.accentTeal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.bg.copy(alpha = 0.85f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Ask Miron HUD Button (top-right)
            if (quizCue == null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.surfaceElevated.copy(alpha = 0.94f))
                        .border(1.2.dp, colors.accentTeal, RoundedCornerShape(99.dp))
                        .bounceClick(onClick = onOpenLiveQA)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(LinkUpIcons.Hand, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                    Text(t("ask_miron", "Ask Miron"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Spotlight Takeaway Overlay
            AnimatedVisibility(
                visible = spotlightBullet != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            ) {
                spotlightBullet?.let { (idx, rawText) ->
                    val (glyph, content) = parseBulletGlyphAndContent(rawText)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = colors.surfaceElevated.copy(alpha = 0.97f),
                                accentGlow = colors.accentTeal
                            )
                            .clickable { spotlightBullet = null }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                                Text(t("ml_key_takeaway", "KEY TAKEAWAY"), color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("#${idx + 1}", color = colors.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(glyph, color = colors.accentTeal, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(content, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }

            // Bottom Floating Karaoke CC + Live Takeaway Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (ccEnabled && quizCue == null && cardData == null && karaokeSnippet.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.84f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        val line = buildAnnotatedString {
                            karaokeSnippet.forEach { w ->
                                val isCur = w.index == activeWordIdx
                                withStyle(
                                    SpanStyle(
                                        color = if (isCur) colors.accentTeal else Color.White.copy(alpha = 0.78f),
                                        fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal
                                    )
                                ) {
                                    append("${w.word} ")
                                }
                            }
                        }
                        Text(text = line, fontSize = 13.5.sp, textAlign = TextAlign.Center)
                    }
                }

                if (stageSnap.activeBullets.isNotEmpty() && spotlightBullet == null && quizCue == null && cardData == null) {
                    if (isNotesCollapsed) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.55f), RoundedCornerShape(99.dp))
                                .bounceClick { isNotesCollapsed = false }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                            Text("${stageSnap.activeBullets.size}", color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        val (glyph, content) = parseBulletGlyphAndContent(stageSnap.activeBullets.last())
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = colors.surfaceElevated.copy(alpha = 0.96f),
                                    accentGlow = colors.accentTeal.copy(alpha = 0.5f)
                                )
                                .clickable { isNotesSheetOpen = true }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(glyph, color = colors.accentTeal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                text = content,
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "⚡ ${stageSnap.activeBullets.size}",
                                color = colors.accentTeal,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { isNotesCollapsed = true }, modifier = Modifier.size(24.dp)) {
                                Icon(LinkUpIcons.Minus, contentDescription = "Minimize", tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }
        }

        // --- BOTTOM STUDIO TRANSPORT DOCK ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tier 1: Section Rail + Outline Trigger
            if (sections.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        state = railState,
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(sections) { idx, sec ->
                            val isActive = idx == activeSectionIndex
                            val isDone = idx < activeSectionIndex || sec.lessonId in completedLessonIds
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (isActive) colors.accentTeal else colors.bg)
                                    .border(1.dp, if (isActive) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                                    .clickable { onSelectSection(sec) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isDone && !isActive) {
                                    Icon(LinkUpIcons.Check, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(11.dp))
                                }
                                Text(
                                    text = sec.sectionTag.ifBlank { "${idx + 1}" },
                                    color = if (isActive) Color(0xFF06090B) else colors.accentTeal,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = sec.title,
                                    color = if (isActive) Color(0xFF06090B) else colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { isOutlineOpen = true },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.bg)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(LinkUpIcons.List, contentDescription = "Outline", tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Tier 2: Precision Scrubber with Quiz Markers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    formatLiveClock(currentTime),
                    color = colors.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .pointerInput(duration) {
                            detectTapGestures { offset ->
                                if (duration > 0.0) {
                                    val pct = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    onSeek(pct * duration)
                                }
                            }
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    val scrubPct = if (duration > 0.0) (currentTime / duration).toFloat().coerceIn(0f, 1f) else 0f
                    val teal = colors.accentTeal
                    val trackBg = colors.border
                    val gold = colors.linkoinGold
                    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                        val cy = size.height / 2f
                        drawLine(trackBg, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 5.dp.toPx())
                        drawLine(teal, Offset(0f, cy), Offset(size.width * scrubPct, cy), strokeWidth = 5.dp.toPx())
                        quizMarkers.forEach { m ->
                            drawCircle(
                                color = if (m.completed) teal else gold,
                                radius = 4.5.dp.toPx(),
                                center = Offset(size.width * m.pct, cy)
                            )
                        }
                        drawCircle(
                            color = teal,
                            radius = 6.dp.toPx(),
                            center = Offset(size.width * scrubPct, cy)
                        )
                    }
                }
                Text(
                    formatLiveClock(duration),
                    color = colors.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            // Tier 3: Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (ccEnabled) colors.accentTeal.copy(alpha = 0.16f) else colors.bg)
                        .border(1.dp, if (ccEnabled) colors.accentTeal else colors.border, RoundedCornerShape(8.dp))
                        .clickable { ccEnabled = !ccEnabled }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        "CC",
                        color = if (ccEnabled) colors.accentTeal else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = { onStepSection(-1) },
                        enabled = activeSectionIndex > 0,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            LinkUpIcons.SkipBack,
                            contentDescription = "Prev Section",
                            tint = if (activeSectionIndex > 0) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(onClick = { onSkip(-10.0) }, modifier = Modifier.size(36.dp)) {
                        Icon(LinkUpIcons.RotateCcw, contentDescription = "-10s", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(colors.accentTeal)
                            .bounceClick(enabled = stageSnap.activeQuizCue == null, onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(color = Color(0xFF06090B), strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                if (isPlaying) LinkUpIcons.Pause else LinkUpIcons.Play,
                                contentDescription = "Play/Pause",
                                tint = Color(0xFF06090B),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    IconButton(onClick = { onSkip(10.0) }, modifier = Modifier.size(36.dp)) {
                        Icon(LinkUpIcons.RotateCw, contentDescription = "+10s", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                    }

                    IconButton(
                        onClick = { onStepSection(1) },
                        enabled = activeSectionIndex < sections.lastIndex,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            LinkUpIcons.SkipForward,
                            contentDescription = "Next Section",
                            tint = if (activeSectionIndex < sections.lastIndex) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleSpeed)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${if (playbackRate % 1f == 0f) playbackRate.toInt() else playbackRate}x",
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }

    // Expanded Live Takeaways Sheet
    if (isNotesSheetOpen) {
        SleekBottomSheet(onDismissRequest = { isNotesSheetOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                    Text(
                        t("ml_core_takeaways", "CORE TAKEAWAYS ({n})").replace("{n}", "${stageSnap.activeBullets.size}"),
                        color = colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                HorizontalDivider(color = colors.border)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(stageSnap.activeBullets) { _, raw ->
                        val (g, c) = parseBulletGlyphAndContent(raw)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(shape = RoundedCornerShape(12.dp), containerColor = colors.surface)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(g, color = colors.accentTeal, fontWeight = FontWeight.Bold)
                            Text(c, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 19.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Chapter Outline Sheet
    if (isOutlineOpen) {
        SleekBottomSheet(onDismissRequest = { isOutlineOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    t("ml_chapter_outline", "Chapter Outline"),
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = colors.border)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(sections) { idx, sec ->
                        val isActive = idx == activeSectionIndex
                        val isDone = idx < activeSectionIndex || sec.lessonId in completedLessonIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (isActive) colors.accentTeal.copy(alpha = 0.12f) else colors.surface,
                                    accentGlow = if (isActive) colors.accentTeal else null
                                )
                                .clickable {
                                    isOutlineOpen = false
                                    onSelectSection(sec)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive || isDone) colors.accentTeal else colors.bg),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone && !isActive) {
                                    Icon(LinkUpIcons.Check, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(14.dp))
                                } else {
                                    Text("${idx + 1}", color = if (isActive) Color(0xFF06090B) else colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                if (sec.sectionTag.isNotBlank()) {
                                    Text(sec.sectionTag, color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(sec.title, color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium)
                            }
                            Text(formatLiveClock(sec.duration), color = colors.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}