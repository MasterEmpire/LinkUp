package com.linkup.app.ui.miron.live

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import kotlin.math.max
import kotlin.math.min
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AudioLessonFull
import com.linkup.app.data.AudioLessonStub
import com.linkup.app.data.BookCache
import com.linkup.app.ui.components.MironConnectionRing
import com.linkup.app.ui.components.MironVoiceEqualizer
import com.linkup.app.data.BookItem
import com.linkup.app.data.BookPageBlockRow
import com.linkup.app.data.BookReaderPayload
import com.linkup.app.data.CourseVisualAsset
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MironLectureProgress
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.AppDebugLog
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MironLiveSessionScreen(
    books: List<BookItem>,
    initialBook: BookItem?,
    isMinimized: Boolean,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onSpeakingChanged: (Boolean) -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cleanBooks = remember(books) {
        books.filter { !it.isExamTrigger && !it.isFlashcardTrigger }
    }

    val bookCache = remember { BookCache(context) }
    var stage by remember(initialBook?.id) {
        mutableStateOf(if (initialBook != null) "toc_select" else "course_select")
    }
    var selectedBook by remember(initialBook?.id) { mutableStateOf(initialBook) }
    var bookMeta by remember(initialBook?.id) { mutableStateOf<BookReaderPayload?>(null) }
    var isStudioChromeVisible by remember { mutableStateOf(true) }

    LaunchedEffect(selectedBook?.id, stage) {
        val b = selectedBook ?: return@LaunchedEffect
        if (stage == "toc_select" && bookMeta?.bookId != b.id) {
            val cachedRaw = bookCache.load(b.id)?.first
            val raw = cachedRaw ?: supabase.fetchBookPagesRaw(b.id).getOrNull()
            if (!raw.isNullOrBlank()) {
                try {
                    bookMeta = supabase.json.decodeFromString<BookReaderPayload>(raw)
                } catch (_: Exception) {}
            }
        }
    }
    LaunchedEffect(bookMeta?.bookId, bookMeta?.pages?.size) {
        val meta = bookMeta ?: return@LaunchedEffect
        var seeded = 0
        meta.pages.forEach { pg ->
            if (pg.contentJson != null && pg.pageNumber !in pageBlocks) {
                pageBlocks[pg.pageNumber] = BookPageBlockRow(
                    bookId = meta.bookId.ifBlank { selectedBook?.id },
                    bookTitle = meta.title.ifBlank { selectedBook?.title },
                    courseCode = meta.courseCode ?: selectedBook?.courseCode,
                    pageNumber = pg.pageNumber,
                    contentJson = pg.contentJson
                )
                seeded++
            }
        }
        if (seeded > 0) {
            AppDebugLog.d("MironPage", "Seeded $seeded page(s) from BookReaderPayload (${meta.bookId})")
        }
    }

    var readyRows by remember { mutableStateOf<List<AudioLessonStub>>(emptyList()) }
    var loadingCatalog by remember { mutableStateOf(false) }
    var resumeProgress by remember { mutableStateOf<MironLectureProgress?>(storage.loadLectureProgress()) }
    var completedIds by remember {
        mutableStateOf(storage.loadLectureProgress()?.completedLessonIds?.toSet() ?: emptySet())
    }

    // Active Chapter + Playlist + Audio Engine State
    var activeChapterTitle by remember { mutableStateOf("") }
    var chapterLessons by remember { mutableStateOf<List<AudioLessonFull>>(emptyList()) }
    var activeLesson by remember { mutableStateOf<AudioLessonFull?>(null) }
    var loadingLesson by remember { mutableStateOf(false) }

    val visualAssets = remember { mutableStateMapOf<String, CourseVisualAsset>() }
    val pageBlocks = remember { mutableStateMapOf<Int, BookPageBlockRow>() }
    val completedQuizTimes = remember { mutableStateMapOf<Double, Boolean>() }
    val qaController = remember { MironLiveQaController(supabase, scope) }
    val qaState by qaController.state.collectAsState()

    // MediaPlayer Audio Engine
    val mediaPlayer = remember { MediaPlayer() }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var currentTime by remember { mutableDoubleStateOf(0.0) }
    var duration by remember { mutableDoubleStateOf(0.0) }
    var playbackRate by remember { mutableFloatStateOf(1.0f) }
    var pendingSeekSec by remember { mutableDoubleStateOf(0.0) }
    var loadSeq by remember { mutableIntStateOf(0) }

    val sections = remember(chapterLessons) { buildLessonPlaylist(chapterLessons) }
    val activeSectionIndex = remember(sections, activeLesson?.id, currentTime) {
        val lid = activeLesson?.id ?: return@remember 0
        val idx = sections.indexOfFirst { s ->
            s.lessonId == lid && currentTime >= (s.startTime - 0.5).coerceAtLeast(0.0) &&
                (currentTime <= s.endTime || s.endTime == 0.0)
        }
        if (idx >= 0) idx else sections.indexOfFirst { it.lessonId == lid }.coerceAtLeast(0)
    }
    val activeLessonCues = remember(activeLesson?.id, activeLesson?.cueTimeline) {
        parseLessonCues(activeLesson?.cueTimeline)
    }
    val activeCuePageNumber = remember(activeLessonCues, currentTime) {
        var latestPg: Int? = null
        val tbTypes = setOf("page_block", "show_page", "page", "highlight", "block", "anchor_block")
        for (c in activeLessonCues) {
            if (c.time > currentTime) break
            if (c.type in tbTypes) {
                latestPg = c.targetRaw.trim().split(":").firstOrNull()?.toIntOrNull()
            }
        }
        latestPg
    }
    LaunchedEffect(activeCuePageNumber, selectedBook?.id, bookMeta?.pageOffset, stage) {
        if (stage != "studio") return@LaunchedEffect
        val b = selectedBook ?: return@LaunchedEffect
        val targetPg = activeCuePageNumber ?: return@LaunchedEffect
        val offset = bookMeta?.pageOffset ?: 0
        val candidates = listOf(targetPg, (targetPg + offset).coerceAtLeast(1)).distinct()
        if (candidates.none { it in pageBlocks }) {
            AppDebugLog.d("MironPage", "On-demand fetch for cue page(s)=$candidates book=${b.id} code=${b.courseCode}")
            supabase.fetchBookPageBlocks(b.id, b.courseCode, candidates)
                .onSuccess { rows ->
                    AppDebugLog.d("MironPage", "On-demand returned ${rows.size} row(s): ${rows.map { it.pageNumber }}")
                    rows.forEach { row -> pageBlocks[row.pageNumber] = row }
                }
                .onFailure { err ->
                    AppDebugLog.e("MironPage", "On-demand fetchBookPageBlocks failed for $candidates", err)
                }
        }
    }

    LaunchedEffect(isPlaying, isBuffering, qaState.isStudioBridging) {
        onSpeakingChanged((isPlaying && !isBuffering) || qaState.isStudioBridging)
    }

    DisposableEffect(Unit) {
        onDispose {
            qaController.destroy()
            try { mediaPlayer.stop() } catch (_: Exception) {}
            try { mediaPlayer.release() } catch (_: Exception) {}
            onSpeakingChanged(false)
        }
    }

    // Smooth 85ms playback position poller & 5s progress save
    LaunchedEffect(isPlaying, activeLesson?.id) {
        var lastSaveBucket = -1
        while (isPlaying) {
            delay(85L)
            try {
                if (mediaPlayer.isPlaying) {
                    val sec = mediaPlayer.currentPosition / 1000.0
                    currentTime = sec
                    val bucket = (sec / 5.0).toInt()
                    val b = selectedBook
                    val l = activeLesson
                    if (bucket != lastSaveBucket && b != null && l != null) {
                        lastSaveBucket = bucket
                        val curSec = sections.getOrNull(activeSectionIndex)
                        val snap = MironLectureProgress(
                            bookId = b.id,
                            bookTitle = b.title,
                            courseCode = b.courseCode.orEmpty(),
                            chapterTitle = activeChapterTitle.ifBlank { l.chapterTitle.orEmpty() },
                            lessonId = l.id,
                            sectionTitle = curSec?.title ?: l.sectionTitle.orEmpty(),
                            sectionTag = curSec?.sectionTag.orEmpty(),
                            currentTime = sec.toInt(),
                            duration = duration.toInt(),
                            updatedAt = System.currentTimeMillis(),
                            completedLessonIds = completedIds.toList()
                        )
                        resumeProgress = snap
                        storage.saveLectureProgress(snap)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun prepareAudioTrack(lesson: AudioLessonFull, seekSec: Double = 0.0) {
        val url = proxyMironUrl(lesson.audioUrl)
        completedQuizTimes.clear()
        pendingSeekSec = seekSec
        currentTime = seekSec
        duration = lesson.durationSeconds ?: 0.0

        try {
            mediaPlayer.reset()
        } catch (_: Exception) {}

        if (url.isBlank()) {
            isPlaying = false
            isBuffering = false
            return
        }

        isBuffering = true
        isPlaying = false
        try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mediaPlayer.setDataSource(url)
            mediaPlayer.setOnPreparedListener { mp ->
                isBuffering = false
                val durSec = (mp.duration / 1000.0).takeIf { it > 0.0 } ?: (lesson.durationSeconds ?: 0.0)
                duration = durSec
                if (pendingSeekSec > 0.5) {
                    mp.seekTo((pendingSeekSec * 1000.0).toInt())
                }
                try {
                    mp.playbackParams = mp.playbackParams.setSpeed(playbackRate)
                } catch (_: Exception) {}
                mp.start()
                isPlaying = true
            }
            mediaPlayer.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) isBuffering = true
                else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) isBuffering = false
                false
            }
            mediaPlayer.setOnCompletionListener {
                isPlaying = false
                isBuffering = false
                val doneId = lesson.id
                val nextCompleted = completedIds + doneId
                completedIds = nextCompleted
                val nextIdx = chapterLessons.indexOfFirst { it.id == doneId } + 1
                if (nextIdx in chapterLessons.indices) {
                    val nextLesson = chapterLessons[nextIdx]
                    activeLesson = nextLesson
                    prepareAudioTrack(nextLesson, 0.0)
                }
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                isBuffering = false
                isPlaying = false
                Toast.makeText(context, "Unable to stream lecture audio.", Toast.LENGTH_SHORT).show()
                true
            }
            mediaPlayer.prepareAsync()
        } catch (_: Exception) {
            isBuffering = false
            isPlaying = false
        }
    }

    LaunchedEffect(Unit) {
        val (cached, fresh) = storage.loadReadyLessonsCatalog()
        if (cached.isNotEmpty()) {
            readyRows = cached
            if (fresh) return@LaunchedEffect
        }
        loadingCatalog = cached.isEmpty()
        supabase.fetchReadyAudioLessonStubs().onSuccess { list ->
            storage.saveReadyLessonsCatalog(list)
            readyRows = list
        }
        loadingCatalog = false
    }

    fun openChapter(ch: CourseChapterGroup, resumeTarget: MironLectureProgress?, targetBook: BookItem?) {
        val b = targetBook ?: selectedBook ?: return
        val mySeq = ++loadSeq
        val firstStub = resumeTarget?.lessonId?.let { lid -> ch.rows.firstOrNull { it.id == lid } }
            ?: ch.rows.firstOrNull()
            ?: return

        selectedBook = b
        activeChapterTitle = ch.chapterTitle
        stage = "studio"
        loadingLesson = true
        visualAssets.clear()
        pageBlocks.clear()

        scope.launch {
            val lessonDef = async { supabase.fetchAudioLessonFull(firstStub.id).getOrNull() }
            val assetsDef = async {
                val code = b.courseCode?.trim().orEmpty()
                if (code.isNotEmpty()) supabase.fetchCourseVisualAssets(code).getOrNull().orEmpty() else emptyList()
            }
            val bookMetaDef = async {
                if (bookMeta?.bookId == b.id) bookMeta
                else {
                    val cachedRaw = bookCache.load(b.id)?.first
                    val raw = cachedRaw ?: supabase.fetchBookPagesRaw(b.id).getOrNull()?.also { fetched ->
                        if (!fetched.contains("\"error\"")) bookCache.save(b.id, fetched, null)
                    }
                    raw?.let {
                        try { supabase.json.decodeFromString<BookReaderPayload>(it) } catch (_: Exception) { null }
                    }
                }
            }

            val loadedLesson = lessonDef.await()
            if (loadSeq != mySeq) return@launch

            val loadedAssets = assetsDef.await()
            loadedAssets.forEach { a -> visualAssets[a.id] = a }
            val loadedMeta = bookMetaDef.await()
            bookMeta = loadedMeta

            if (loadedLesson == null) {
                AppDebugLog.e("MironLesson", "fetchAudioLessonFull returned null for stub=${firstStub.id}")
                loadingLesson = false
                Toast.makeText(context, "Could not load lesson.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            loadedMeta?.pages?.forEach { pg ->
                if (pg.contentJson != null) {
                    pageBlocks[pg.pageNumber] = BookPageBlockRow(
                        bookId = loadedMeta.bookId.ifBlank { b.id },
                        bookTitle = loadedMeta.title.ifBlank { b.title },
                        courseCode = loadedMeta.courseCode ?: b.courseCode,
                        pageNumber = pg.pageNumber,
                        contentJson = pg.contentJson
                    )
                }
            }

            val offset = loadedMeta?.pageOffset ?: 0
            val parsedCues = parseLessonCues(loadedLesson.cueTimeline)
            val tbCues = parsedCues.filter { it.type in setOf("page_block", "show_page", "page", "highlight", "block", "anchor_block") }
            AppDebugLog.d(
                "MironLesson",
                "Loaded lesson=${loadedLesson.id} title='${loadedLesson.sectionTitle}' pageNum=${loadedLesson.pageNumber} offset=$offset cues=${parsedCues.size} tbCues=${tbCues.size} assets=${loadedAssets.size} metaPages=${loadedMeta?.pages?.size ?: 0}"
            )

            val pagesNeeded = mutableSetOf<Int>()
            loadedLesson.pageNumber?.let {
                pagesNeeded.add((it + offset).coerceAtLeast(1))
                pagesNeeded.add(it.coerceAtLeast(1))
            }
            tbCues.forEach { c ->
                c.targetRaw.split(":").firstOrNull()?.toIntOrNull()?.let { pg ->
                    pagesNeeded.add(pg)
                    if (offset != 0) pagesNeeded.add((pg + offset).coerceAtLeast(1))
                }
            }
            val missingInitial = pagesNeeded.filter { it !in pageBlocks }
            if (missingInitial.isNotEmpty()) {
                supabase.fetchBookPageBlocks(b.id, b.courseCode, missingInitial)
                    .onSuccess { rows ->
                        AppDebugLog.d("MironPage", "Initial RPC loaded ${rows.size} row(s): ${rows.map { it.pageNumber }}")
                        rows.forEach { row -> pageBlocks[row.pageNumber] = row }
                    }
                    .onFailure { err ->
                        AppDebugLog.e("MironPage", "Initial fetchBookPageBlocks failed for $missingInitial", err)
                    }
            }
            if (loadSeq != mySeq) return@launch

            chapterLessons = listOf(loadedLesson)
            activeLesson = loadedLesson
            loadingLesson = false

            val startSec = if (resumeTarget?.lessonId == loadedLesson.id) {
                resumeTarget.currentTime.toDouble().coerceIn(0.0, ((loadedLesson.durationSeconds ?: 0.0) - 2.0).coerceAtLeast(0.0))
            } else 0.0
            prepareAudioTrack(loadedLesson, startSec)

            // Background sibling lessons + pages prefetch
            launch {
                val allInChapter = supabase.fetchChapterAudioLessons(b.id, ch.chapterTitle).getOrNull()
                if (loadSeq != mySeq || allInChapter.isNullOrEmpty()) return@launch
                chapterLessons = allInChapter
                val extraPages = mutableSetOf<Int>()
                allInChapter.forEach { l ->
                    l.pageNumber?.let { extraPages.add((it + offset).coerceAtLeast(1)) }
                    parseLessonCues(l.cueTimeline).forEach { c ->
                        if (c.type in setOf("page_block", "show_page", "page", "highlight", "block", "anchor_block")) {
                            c.targetRaw.split(":").firstOrNull()?.toIntOrNull()?.let { extraPages.add(it) }
                        }
                    }
                }
                val missing = extraPages.filter { it !in pageBlocks }
                if (missing.isNotEmpty()) {
                    supabase.fetchBookPageBlocks(b.id, b.courseCode, missing).getOrNull()?.forEach { row ->
                        pageBlocks[row.pageNumber] = row
                    }
                }
            }
        }
    }

    fun extractSurroundingContext(pausedSec: Double): Pair<String, String> {
        val lesson = activeLesson ?: return "" to ""
        val wordList = parseWordTimestamps(lesson.wordTimestamps)
        if (wordList.isNotEmpty()) {
            val before = wordList.filter { it.start <= pausedSec }.takeLast(130).joinToString(" ") { it.word }
            val upcoming = wordList.filter { it.end >= max(0.0, pausedSec - 1.5) }.take(18).joinToString(" ") { it.word }
            return before to upcoming
        }
        val clean = lesson.scriptRaw.orEmpty().replace(Regex("""\[\[(?:cue|call):[^\]]*]]"""), " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return "" to ""
        val allWords = clean.split(" ").filter { it.isNotBlank() }
        val dur = max(1.0, duration)
        val pct = (pausedSec / dur).coerceIn(0.0, 1.0)
        val splitIdx = (allWords.size * pct).toInt()
        val before = allWords.subList(max(0, splitIdx - 130), splitIdx).joinToString(" ")
        val upcoming = allWords.subList(max(0, splitIdx - 2), min(allWords.size, splitIdx + 18)).joinToString(" ")
        return before to upcoming
    }

    fun resumeLectureFromQa(pausedAt: Double) {
        val rewind = max(0.0, pausedAt - 1.5)
        currentTime = rewind
        try {
            mediaPlayer.seekTo((rewind * 1000.0).toInt())
            mediaPlayer.start()
            isPlaying = true
        } catch (_: Exception) {}
    }

    // Keep MediaPlayer alive while minimized!
    if (isMinimized) return

    BackHandler {
        if (qaState.isOpen) {
            if (qaState.qaPhase == "bridging") qaController.skipBridgeAndResume()
            else {
                val (_, upcoming) = extractSurroundingContext(currentTime)
                qaController.finishAndResume(upcoming)
            }
            return@BackHandler
        }
        when (stage) {
            "studio" -> {
                qaController.closeImmediately()
                try { if (mediaPlayer.isPlaying) mediaPlayer.pause() } catch (_: Exception) {}
                isPlaying = false
                stage = "toc_select"
            }
            "toc_select" -> {
                if (initialBook != null) onClose()
                else stage = "course_select"
            }
            else -> onClose()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(colors.accentTeal.copy(alpha = if (colors.isDark) 0.11f else 0.06f), Color.Transparent),
                        radius = 1100f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header (Ghost Auto-Hide in Studio + MironConnectionRing + Equalizer)
            AnimatedVisibility(
                visible = stage != "studio" || isStudioChromeVisible,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it }
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.92f))
                    .border(0.5.dp, colors.border)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (stage != "course_select") {
                        IconButton(
                            onClick = {
                                if (stage == "studio") {
                                    try { if (mediaPlayer.isPlaying) mediaPlayer.pause() } catch (_: Exception) {}
                                    isPlaying = false
                                    stage = "toc_select"
                                } else if (initialBook != null) {
                                    onClose()
                                } else {
                                    stage = "course_select"
                                }
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.bg.copy(alpha = 0.6f))
                                .border(1.dp, colors.border, CircleShape)
                        ) {
                            Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }

                    val speakingNow = (isPlaying && !isBuffering) || qaState.isStudioBridging
                    Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        MironConnectionRing(isConnected = true, size = 40.dp)
                        AsyncImage(
                            model = LinkUpConfig.MIRON_AVATAR_URL,
                            contentDescription = "Miron",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                        )
                    }
                    if (stage == "studio" && speakingNow) {
                        MironVoiceEqualizer(isSpeaking = true, barColor = colors.accentTeal)
                    }

                    Text(
                        text = when (stage) {
                            "course_select" -> t("miron_what_studying_today", "Select a Course")
                            "toc_select" -> selectedBook?.title ?: t("ml_course_fallback", "Course")
                            else -> sections.getOrNull(activeSectionIndex)?.title
                                ?: activeLesson?.sectionTitle
                                ?: activeChapterTitle
                        },
                        color = colors.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(LinkUpIcons.Minus, contentDescription = "Minimize", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.liveRed.copy(alpha = 0.12f))
                            .border(1.dp, colors.liveRed.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Icon(LinkUpIcons.X, contentDescription = "Close", tint = colors.liveRed, modifier = Modifier.size(16.dp))
                    }
                }
            }
            }

            when {
                loadingCatalog -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accentTeal)
                    }
                }
                stage == "course_select" -> {
                    MironCourseGridView(
                        books = cleanBooks,
                        readyLessonRows = readyRows,
                        resumeProgress = resumeProgress,
                        t = t,
                        onSelectCourse = { book ->
                            selectedBook = book
                            stage = "toc_select"
                        },
                        onResumeLastSession = {
                            val rp = resumeProgress ?: return@MironCourseGridView
                            val book = cleanBooks.firstOrNull { it.id == rp.bookId } ?: BookItem(
                                id = rp.bookId,
                                title = rp.bookTitle,
                                courseCode = rp.courseCode
                            )
                            val chs = buildChaptersForBook(book, readyRows)
                            val targetCh = chs.firstOrNull { it.chapterTitle == rp.chapterTitle } ?: chs.firstOrNull()
                            if (targetCh != null) openChapter(targetCh, rp, book)
                        }
                    )
                }
                stage == "toc_select" && selectedBook != null -> {
                    val chapters = remember(selectedBook?.id, readyRows, bookMeta?.toc) {
                        buildChaptersForBook(selectedBook!!, readyRows, bookMeta?.toc.orEmpty())
                    }
                    MironChaptersHubView(
                        book = selectedBook!!,
                        chapters = chapters,
                        completedLessonIds = completedIds,
                        resumeProgress = resumeProgress,
                        t = t,
                        onSelectChapter = { ch, rp -> openChapter(ch, rp, selectedBook) }
                    )
                }
                loadingLesson || activeLesson == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = colors.accentTeal)
                            Text(t("ml_loading_track", "Loading synchronized lecture track..."), color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
                else -> {
                    val b = selectedBook ?: BookItem(id = activeLesson!!.bookId.orEmpty(), title = "Course")
                    MironStudioStage(
                        book = b,
                        customCss = bookMeta?.customCss,
                        explicitPrefix = bookMeta?.prefix,
                        pageOffset = bookMeta?.pageOffset ?: 0,
                        activeLesson = activeLesson!!,
                        sections = sections,
                        activeSectionIndex = activeSectionIndex,
                        completedLessonIds = completedIds,
                        visualAssets = visualAssets,
                        pageBlocks = pageBlocks,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        currentTime = currentTime,
                        duration = duration,
                        playbackRate = playbackRate,
                        completedQuizTimes = completedQuizTimes.keys,
                        t = t,
                        onTogglePlay = {
                            try {
                                if (mediaPlayer.isPlaying) {
                                    mediaPlayer.pause()
                                    isPlaying = false
                                } else {
                                    mediaPlayer.start()
                                    isPlaying = true
                                }
                            } catch (_: Exception) {}
                        },
                        onSeek = { targetSec ->
                            val clamped = targetSec.coerceIn(0.0, duration.coerceAtLeast(1.0))
                            val toRemove = completedQuizTimes.keys.filter { it >= clamped - 0.5 }
                            toRemove.forEach { completedQuizTimes.remove(it) }
                            currentTime = clamped
                            try { mediaPlayer.seekTo((clamped * 1000.0).toInt()) } catch (_: Exception) {}
                        },
                        onSkip = { delta ->
                            val target = (currentTime + delta).coerceIn(0.0, duration.coerceAtLeast(1.0))
                            val toRemove = completedQuizTimes.keys.filter { it >= target - 0.5 }
                            toRemove.forEach { completedQuizTimes.remove(it) }
                            currentTime = target
                            try { mediaPlayer.seekTo((target * 1000.0).toInt()) } catch (_: Exception) {}
                        },
                        onCycleSpeed = {
                            val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                            val next = speeds[(speeds.indexOf(playbackRate) + 1) % speeds.size]
                            playbackRate = next
                            try {
                                if (mediaPlayer.isPlaying) {
                                    mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(next)
                                }
                            } catch (_: Exception) {}
                        },
                        onSelectSection = { sec ->
                            if (sec.lessonId == activeLesson?.id) {
                                val tSec = sec.startTime
                                currentTime = tSec
                                try {
                                    mediaPlayer.seekTo((tSec * 1000.0).toInt())
                                    if (!mediaPlayer.isPlaying) {
                                        mediaPlayer.start()
                                        isPlaying = true
                                    }
                                } catch (_: Exception) {}
                            } else {
                                val targetL = chapterLessons.firstOrNull { it.id == sec.lessonId }
                                if (targetL != null) {
                                    activeLesson = targetL
                                    prepareAudioTrack(targetL, sec.startTime)
                                }
                            }
                        },
                        onStepSection = { delta ->
                            val targetIdx = activeSectionIndex + delta
                            sections.getOrNull(targetIdx)?.let { sec ->
                                if (sec.lessonId == activeLesson?.id) {
                                    currentTime = sec.startTime
                                    try { mediaPlayer.seekTo((sec.startTime * 1000.0).toInt()) } catch (_: Exception) {}
                                } else {
                                    val targetL = chapterLessons.firstOrNull { it.id == sec.lessonId }
                                    if (targetL != null) {
                                        activeLesson = targetL
                                        prepareAudioTrack(targetL, sec.startTime)
                                    }
                                }
                            }
                        },
                        onQuizCompleted = { qTime, missed ->
                            completedQuizTimes[qTime] = true
                            if (missed.isEmpty()) {
                                try {
                                    mediaPlayer.start()
                                    isPlaying = true
                                } catch (_: Exception) {}
                            } else {
                                val pausedAt = currentTime
                                try { if (mediaPlayer.isPlaying) mediaPlayer.pause() } catch (_: Exception) {}
                                isPlaying = false
                                val (before, _) = extractSurroundingContext(pausedAt)
                                qaController.openQuizReview(
                                    missedQuestions = missed,
                                    contextBefore = before,
                                    onResume = { resumeLectureFromQa(pausedAt) }
                                )
                            }
                        },
                        onOpenLiveQA = {
                            val lesson = activeLesson ?: return@MironStudioStage
                            val pausedAt = currentTime
                            try { if (mediaPlayer.isPlaying) mediaPlayer.pause() } catch (_: Exception) {}
                            isPlaying = false
                            val (before, _) = extractSurroundingContext(pausedAt)
                            val cues = parseLessonCues(lesson.cueTimeline)
                            val snap = resolveStageAtTime(cues, pausedAt, visualAssets, completedQuizTimes.keys)
                            val diag = snap.activeDiagramAsset?.takeIf { it.assetType == "diagram_svg" }
                            val blk = snap.activeBlockCue
                            val blkPageRow = blk?.let { pageBlocks[it.page ?: lesson.pageNumber ?: 1] }

                            when {
                                diag != null -> {
                                    val metaNodeCount = try {
                                        diag.metadata?.toString()?.let { org.json.JSONObject(it).optJSONArray("camera_nodes")?.length() } ?: 0
                                    } catch (_: Exception) { 0 }
                                    val nodeCount = if (metaNodeCount > 0) metaNodeCount else Regex("""data-node=["']([^"']+)["']""")
                                        .findAll(diag.contentPayload.orEmpty())
                                        .map { it.groupValues[1] }.distinct().count()
                                    qaController.openLectureSession(
                                        contextBefore = before,
                                        diagramAsset = diag,
                                        nodeCount = nodeCount,
                                        onResume = { resumeLectureFromQa(pausedAt) }
                                    )
                                }
                                blk != null && blkPageRow != null -> {
                                    val resolver = com.linkup.app.ui.reader.BookHtmlBuilder.resolveBookPrefix(
                                        b.courseCode, b.title, bookMeta?.prefix
                                    )
                                    qaController.openBookReview(
                                        contextBefore = before,
                                        bookAsset = QaBookAsset(
                                            bookId = b.id,
                                            bookTitle = b.title,
                                            courseCode = b.courseCode.orEmpty(),
                                            prefix = resolver,
                                            pageOffset = bookMeta?.pageOffset ?: 0,
                                            pageNumber = blkPageRow.pageNumber,
                                            initialBlockIndex = blk.blockIndex,
                                            blocksJson = blkPageRow.contentJson,
                                            customCss = bookMeta?.customCss
                                        ),
                                        onResume = { resumeLectureFromQa(pausedAt) }
                                    )
                                }
                                else -> {
                                    qaController.openLectureSession(
                                        contextBefore = before,
                                        diagramAsset = null,
                                        nodeCount = 0,
                                        onResume = { resumeLectureFromQa(pausedAt) }
                                    )
                                }
                            }
                        },
                        isStudioBridging = qaState.isStudioBridging,
                        bridgeCaption = qaState.bridgeCaption,
                        onSkipBridge = { qaController.skipBridgeAndResume() },
                        onChromeVisibilityChanged = { vis -> isStudioChromeVisible = vis }
                    )
                }
            }
        }

        // Mid-Lecture Live Voice Q&A Overlay (Waves 4 Finale!)
        MironLiveQaOverlay(
            state = qaState,
            t = t,
            onAskQuestion = { q, forceTour -> qaController.askQuestion(q, forceTour = forceTour) },
            onSelectDiagramNode = qaController::jumpToDiagramNode,
            onSelectBookBlock = qaController::jumpToBookBlock,
            onSelectQuizQuestion = qaController::jumpToQuizQuestion,
            onSetVisualMode = qaController::setVisualMode,
            onStopTour = qaController::stopTour,
            onRetryConnection = qaController::retryConnection,
            onDoneResume = {
                val (_, upcoming) = extractSurroundingContext(currentTime)
                qaController.finishAndResume(upcoming)
            },
            onSkipBridge = qaController::skipBridgeAndResume
        )
    }
}