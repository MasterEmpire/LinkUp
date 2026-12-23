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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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
import com.linkup.app.util.AppDebugLog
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
    onQuizCompleted: (Double, List<MissedQuizQuestion>) -> Unit,
    onOpenLiveQA: () -> Unit,
    isStudioBridging: Boolean = false,
    bridgeCaption: String = "",
    onSkipBridge: (() -> Unit)? = null,
    onChromeVisibilityChanged: ((Boolean) -> Unit)? = null,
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

    val brokenImageUrls = remember(activeLesson.id) { mutableStateMapOf<String, Boolean>() }
    val filteredVisualAssets = remember(visualAssets.toMap(), brokenImageUrls.toMap()) {
        visualAssets.filterValues { a ->
            val u = proxyMironUrl(a.imageUrl)
            u.isBlank() || brokenImageUrls[u] != true
        }
    }
    val rawStageSnap = remember(cues, currentTime, filteredVisualAssets, completedQuizTimes) {
        resolveStageAtTime(cues, currentTime, filteredVisualAssets, completedQuizTimes)
    }
    val stageSnap = remember(rawStageSnap, brokenImageUrls.toMap()) {
        val imgOk = rawStageSnap.activeImageAsset?.let { a ->
            val u = proxyMironUrl(a.imageUrl)
            u.isBlank() || brokenImageUrls[u] != true
        } ?: false
        val safeImg = if (imgOk) rawStageSnap.activeImageAsset else null
        val diagOk = rawStageSnap.activeDiagramAsset?.let { a ->
            if (a.assetType == "diagram_svg") true
            else {
                val u = proxyMironUrl(a.imageUrl)
                u.isBlank() || brokenImageUrls[u] != true
            }
        } ?: false
        val safeDiag = if (diagOk) rawStageSnap.activeDiagramAsset else null
        val canExcerpt = rawStageSnap.activeBlockCue != null && !(safeDiag != null && safeImg != null)
        rawStageSnap.copy(
            activeImageAsset = safeImg,
            activeDiagramAsset = safeDiag,
            isDualStage = (safeDiag != null && safeImg != null) || (canExcerpt && (safeImg != null || safeDiag != null))
        )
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
    var isScrubbing by remember { mutableStateOf(false) }

    // Ghost Auto-Hide Chrome (3.5s inactivity timer while actively playing; pauses during interaction)
    var isChromeVisible by remember { mutableStateOf(true) }
    var inactivityTick by remember { mutableIntStateOf(0) }
    fun pokeChrome() {
        isChromeVisible = true
        inactivityTick++
    }
    LaunchedEffect(isChromeVisible) {
        onChromeVisibilityChanged?.invoke(isChromeVisible)
    }
    LaunchedEffect(isPlaying, isBuffering, stageSnap.activeQuizCue != null) {
        if (stageSnap.activeQuizCue != null) {
            isChromeVisible = false
        } else if (!isPlaying || isBuffering) {
            isChromeVisible = true
        }
    }
    LaunchedEffect(isPlaying, isBuffering, stageSnap.activeQuizCue != null, isOutlineOpen, isNotesSheetOpen, isScrubbing, isChromeVisible, inactivityTick) {
        if (!isChromeVisible) return@LaunchedEffect
        if (stageSnap.activeQuizCue != null || !isPlaying || isBuffering || isOutlineOpen || isNotesSheetOpen || isScrubbing) {
            return@LaunchedEffect
        }
        delay(3500L)
        isChromeVisible = false
    }

    // Physical Flying Spotlight Takeaway State
    var spotlightBullet by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var spotlightBounds by remember { mutableStateOf<Rect?>(null) }
    var dockTargetBounds by remember { mutableStateOf<Rect?>(null) }
    var flyingBullet by remember { mutableStateOf<Triple<Int, String, Rect>?>(null) }
    var landedPulse by remember { mutableStateOf(false) }
    var lastBulletCount by remember(activeLesson.id) { mutableIntStateOf(0) }

    fun launchSpotlightFlight() {
        val cur = spotlightBullet ?: return
        val from = spotlightBounds
        spotlightBullet = null
        if (from != null && !from.isEmpty) {
            flyingBullet = Triple(cur.first, cur.second, from)
        } else {
            landedPulse = true
        }
    }

    LaunchedEffect(landedPulse) {
        if (landedPulse) {
            delay(850L)
            landedPulse = false
        }
    }

    LaunchedEffect(stageSnap.activeBullets.size, activeLesson.id) {
        val sz = stageSnap.activeBullets.size
        if (sz > lastBulletCount && stageSnap.activeQuizCue == null && stageSnap.activeCardData == null) {
            spotlightBullet = (sz - 1) to stageSnap.activeBullets.last()
            lastBulletCount = sz
            delay(2800L)
            launchSpotlightFlight()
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
    val toggleChromeTap: () -> Unit = {
        if (isChromeVisible) {
            isChromeVisible = false
        } else {
            pokeChrome()
        }
    }

    val topPad by animateDpAsState(
        targetValue = if (isChromeVisible) 56.dp else 0.dp,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "topChromePad"
    )
    val dockPaddingTarget = when {
        !isChromeVisible -> 0.dp
        sections.isNotEmpty() -> 154.dp
        else -> 114.dp
    }
    val bottomPad by animateDpAsState(
        targetValue = dockPaddingTarget,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "bottomChromePad"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // --- MAIN STAGE AREA (Smoothly expands/contracts with controls) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPad, bottom = bottomPad)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { toggleChromeTap() }
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val quizCue = stageSnap.activeQuizCue
            val cardData = stageSnap.activeCardData
            val blockCue = stageSnap.activeBlockCue
            val diagAsset = stageSnap.activeDiagramAsset
            val imgAsset = stageSnap.activeImageAsset
            val requestedPage = blockCue?.let {
                it.page ?: activeLesson.pageNumber?.let { ap -> (ap + pageOffset).coerceAtLeast(1) } ?: 1
            }
            val pageRow = requestedPage?.let { rp ->
                pageBlocks[rp] ?: pageBlocks[(rp + pageOffset).coerceAtLeast(1)]
            }
            LaunchedEffect(blockCue?.time, requestedPage, pageRow != null) {
                if (blockCue != null) {
                    AppDebugLog.d(
                        "MironStage",
                        "BookCue t=${blockCue.time}s rawPg=${blockCue.page} reqPg=$requestedPage foundRow=${pageRow != null} cachedKeys=${pageBlocks.keys.sorted()}"
                    )
                }
            }

            when {
                quizCue != null -> {
                    MironCheckpointQuizCard(
                        quizCue = quizCue,
                        t = t,
                        onComplete = { missed ->
                            onQuizCompleted(quizCue.time, missed)
                        }
                    )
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
                                    onStageTap = toggleChromeTap,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                MironSpecimenImageCard(
                                    asset = diagAsset,
                                    onImageError = { broken -> brokenImageUrls[broken] = true },
                                    onStageTap = toggleChromeTap,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (imgAsset != null) {
                            MironSpecimenImageCard(
                                asset = imgAsset,
                                onImageError = { broken -> brokenImageUrls[broken] = true },
                                onStageTap = toggleChromeTap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pageRow != null && blockCue != null && !(diagAsset != null && imgAsset != null)) {
                            MironTextbookStageView(
                                book = book,
                                customCss = customCss,
                                explicitPrefix = explicitPrefix,
                                pageOffset = pageOffset,
                                pageRow = pageRow,
                                blockCue = blockCue,
                                singleBlockOnly = true,
                                onStageTap = toggleChromeTap,
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    }
                }
                diagAsset != null -> {
                    if (diagAsset.assetType == "diagram_svg" && !diagAsset.contentPayload.isNullOrBlank()) {
                        MironSvgDiagramStage(
                            asset = diagAsset,
                            focusedNodeSlug = stageSnap.activeNodeSlug,
                            onStageTap = toggleChromeTap,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        MironSpecimenImageCard(
                            asset = diagAsset,
                            onImageError = { broken -> brokenImageUrls[broken] = true },
                            onStageTap = toggleChromeTap,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                imgAsset != null -> {
                    MironSpecimenImageCard(
                        asset = imgAsset,
                        onImageError = { broken -> brokenImageUrls[broken] = true },
                        onStageTap = toggleChromeTap,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                pageRow != null && blockCue != null -> {
                    MironTextbookStageView(
                        book = book,
                        customCss = customCss,
                        explicitPrefix = explicitPrefix,
                        pageOffset = pageOffset,
                        pageRow = pageRow,
                        blockCue = blockCue,
                        onStageTap = toggleChromeTap,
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

            // Stage Mode Chip hidden on compact mobile studio (matches Web mobile parity & prevents card collisions)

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

            // Spotlight Takeaway Overlay (measures bounds for physical flight to bottom dock)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 52.dp)
            ) {
                SpotlightTakeawayHost(
                    spotlightBullet = spotlightBullet,
                    eyebrowLabel = t("ml_key_takeaway", "KEY TAKEAWAY"),
                    onBoundsChanged = { spotlightBounds = it },
                    onTap = { launchSpotlightFlight() }
                )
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
                val showBridgeCap = isStudioBridging && ccEnabled && bridgeCaption.isNotBlank()
                if (showBridgeCap || (ccEnabled && quizCue == null && cardData == null && karaokeSnippet.isNotEmpty())) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.84f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (showBridgeCap) {
                            Text(text = bridgeCaption, color = colors.accentTeal, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        } else {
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
                }

                if (stageSnap.activeBullets.isNotEmpty() && spotlightBullet == null && quizCue == null && cardData == null) {
                    if (isNotesCollapsed) {
                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { coords -> dockTargetBounds = coords.boundsInRoot() }
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (landedPulse) colors.accentTeal.copy(alpha = 0.25f) else colors.surfaceElevated)
                                .border(
                                    if (landedPulse) 1.8.dp else 1.dp,
                                    colors.accentTeal.copy(alpha = if (landedPulse) 1f else 0.55f),
                                    RoundedCornerShape(99.dp)
                                )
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
                                .padding(horizontal = 6.dp)
                                .onGloballyPositioned { coords -> dockTargetBounds = coords.boundsInRoot() }
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (landedPulse) colors.accentTeal.copy(alpha = 0.16f) else colors.surfaceElevated.copy(alpha = 0.96f),
                                    accentGlow = if (landedPulse) colors.accentTeal else colors.accentTeal.copy(alpha = 0.5f)
                                )
                                .clickable { isNotesSheetOpen = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(glyph, color = colors.accentTeal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = content,
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.5.sp
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(colors.accentTeal.copy(alpha = 0.14f))
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(11.dp))
                                Text(
                                    "${stageSnap.activeBullets.size}",
                                    color = colors.accentTeal,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(LinkUpIcons.ChevronUp, contentDescription = "Expand", tint = colors.accentTeal, modifier = Modifier.size(11.dp))
                            }
                            IconButton(
                                onClick = { isNotesCollapsed = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(LinkUpIcons.Minus, contentDescription = "Minimize", tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }
        }

        // --- BOTTOM STUDIO TRANSPORT DOCK (Smooth Ghost Overlay) ---
        AnimatedVisibility(
            visible = isChromeVisible,
            enter = fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(300, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.copy(alpha = 0.96f))
                .border(0.5.dp, colors.border)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { pokeChrome() }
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
                                    .clickable {
                                        pokeChrome()
                                        onSelectSection(sec)
                                    }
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
                    Spacer(Modifier.width(2.dp))
                    IconButton(
                        onClick = {
                            pokeChrome()
                            isOutlineOpen = true
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(LinkUpIcons.List, contentDescription = "Outline", tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Tier 2: Precision Scrubber with Quiz Markers (Tap + Drag)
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
                        .height(24.dp)
                        .pointerInput(duration) {
                            detectTapGestures { offset ->
                                pokeChrome()
                                if (duration > 0.0) {
                                    val pct = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    onSeek(pct * duration)
                                }
                            }
                        }
                        .pointerInput(duration) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isScrubbing = true
                                    pokeChrome()
                                },
                                onDragEnd = {
                                    isScrubbing = false
                                    pokeChrome()
                                },
                                onDragCancel = {
                                    isScrubbing = false
                                    pokeChrome()
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    pokeChrome()
                                    if (duration > 0.0 && size.width > 0) {
                                        val pct = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        onSeek(pct * duration)
                                    }
                                }
                            )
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
                        .clickable {
                            pokeChrome()
                            ccEnabled = !ccEnabled
                        }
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            pokeChrome()
                            onStepSection(-1)
                        },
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

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                pokeChrome()
                                onSkip(-10.0)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.RotateCcw, contentDescription = "-10s", tint = colors.textPrimary, modifier = Modifier.size(23.dp))
                        Text(
                            "10",
                            color = colors.textPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(colors.accentTeal)
                            .bounceClick(enabled = stageSnap.activeQuizCue == null) {
                                pokeChrome()
                                if (isStudioBridging && onSkipBridge != null) onSkipBridge()
                                else onTogglePlay()
                            },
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

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                pokeChrome()
                                onSkip(10.0)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.RotateClockwise, contentDescription = "+10s", tint = colors.textPrimary, modifier = Modifier.size(23.dp))
                        Text(
                            "10",
                            color = colors.textPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            pokeChrome()
                            onStepSection(1)
                        },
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
                        .clickable {
                            pokeChrome()
                            onCycleSpeed()
                        }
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
    }

    // Physical Arc-Flying Takeaway Card Animation
    flyingBullet?.let { (idx, rawText, fromRect) ->
        val progress = remember(idx, rawText) { Animatable(0f) }
        val toRect = dockTargetBounds ?: Rect(
            fromRect.left,
            fromRect.bottom + 40f,
            fromRect.right,
            fromRect.bottom + 84f
        )
        LaunchedEffect(idx, rawText) {
            progress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
            flyingBullet = null
            landedPulse = true
        }
        val p = progress.value
        val dx = (toRect.left - fromRect.left) * p
        val arcLift = -42f * (4f * p * (1f - p))
        val dy = (toRect.top - fromRect.top) * p + arcLift
        val sx = 1f + ((toRect.width / fromRect.width.coerceAtLeast(1f)) - 1f) * p
        val sy = 1f + ((toRect.height / fromRect.height.coerceAtLeast(1f)) - 1f) * p
        val density = LocalDensity.current
        val (glyph, content) = parseBulletGlyphAndContent(rawText)

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .offset { IntOffset((fromRect.left + dx).roundToInt(), (fromRect.top + dy).roundToInt()) }
                    .width(with(density) { fromRect.width.toDp() })
                    .graphicsLayer {
                        scaleX = sx.coerceIn(0.25f, 1.05f)
                        scaleY = sy.coerceIn(0.25f, 1.05f)
                        alpha = (1f - p * 0.2f).coerceIn(0f, 1f)
                    }
                    .sleekCard(
                        shape = RoundedCornerShape(16.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = colors.accentTeal
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(t("ml_key_takeaway", "KEY TAKEAWAY"), color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(glyph, color = colors.accentTeal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(content, color = colors.textPrimary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
@Composable
private fun SpotlightTakeawayHost(
    spotlightBullet: Pair<Int, String>?,
    eyebrowLabel: String,
    onBoundsChanged: (Rect) -> Unit,
    onTap: () -> Unit
) {
    val colors = LinkUpTheme.colors
    AnimatedVisibility(
        visible = spotlightBullet != null,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut(androidx.compose.animation.core.tween(120))
    ) {
        spotlightBullet?.let { (idx, rawText) ->
            val (glyph, content) = parseBulletGlyphAndContent(rawText)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) }
                    .sleekCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.surfaceElevated.copy(alpha = 0.97f),
                        accentGlow = colors.accentTeal
                    )
                    .clickable(onClick = onTap)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                        Text(eyebrowLabel, color = colors.accentTeal, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
}