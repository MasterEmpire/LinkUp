package com.linkup.app.ui.miron.live

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AudioLessonFull
import com.linkup.app.data.AudioLessonStub
import com.linkup.app.data.BookItem
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MironLectureProgress
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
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

    var stage by remember(initialBook?.id) {
        mutableStateOf(if (initialBook != null) "toc_select" else "course_select")
    }
    var selectedBook by remember(initialBook?.id) { mutableStateOf(initialBook) }
    var readyRows by remember { mutableStateOf<List<AudioLessonStub>>(emptyList()) }
    var loadingCatalog by remember { mutableStateOf(false) }
    var resumeProgress by remember { mutableStateOf<MironLectureProgress?>(storage.loadLectureProgress()) }
    val completedIds = remember(resumeProgress) {
        resumeProgress?.completedLessonIds?.toSet() ?: emptySet()
    }

    // Selected chapter preview state (Wave 2 replaces studio placeholder with live MediaPlayer + cue engine!)
    var activeChapter by remember { mutableStateOf<CourseChapterGroup?>(null) }
    var activeLesson by remember { mutableStateOf<AudioLessonFull?>(null) }
    var loadingLesson by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (cached, fresh) = storage.loadReadyLessonsCatalog()
        if (cached.isNotEmpty()) {
            readyRows = cached
            if (fresh) return@LaunchedEffect
        }
        loadingCatalog = cached.isEmpty()
        supabase.fetchReadyAudioLessonStubs()
            .onSuccess { list ->
                storage.saveReadyLessonsCatalog(list)
                readyRows = list
            }
        loadingCatalog = false
    }

    fun openChapter(ch: CourseChapterGroup, resumeTarget: MironLectureProgress?, targetBook: BookItem?) {
        val firstStub = resumeTarget?.lessonId?.let { lid -> ch.rows.firstOrNull { it.id == lid } }
            ?: ch.rows.firstOrNull()
            ?: return
        selectedBook = targetBook ?: selectedBook
        activeChapter = ch
        stage = "studio"
        loadingLesson = true
        scope.launch {
            supabase.fetchAudioLessonFull(firstStub.id)
                .onSuccess { lesson ->
                    activeLesson = lesson
                }
                .onFailure { err ->
                    Toast.makeText(context, err.message ?: "Failed to load lesson.", Toast.LENGTH_SHORT).show()
                }
            loadingLesson = false
        }
    }

    if (isMinimized) return

    BackHandler {
        when (stage) {
            "studio" -> {
                onSpeakingChanged(false)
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
        // Subtle Ambient Classroom Backdrop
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

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.92f))
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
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
                                    onSpeakingChanged(false)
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

                    AsyncImage(
                        model = LinkUpConfig.MIRON_AVATAR_URL,
                        contentDescription = "Miron",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.accentTeal, CircleShape)
                    )

                    Text(
                        text = when (stage) {
                            "course_select" -> t("miron_what_studying_today", "Select a Course")
                            "toc_select" -> selectedBook?.title ?: t("ml_course_fallback", "Course")
                            else -> activeLesson?.sectionTitle ?: activeChapter?.chapterTitle ?: "Audio Studio"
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
                        onClick = {
                            onSpeakingChanged(false)
                            onClose()
                        },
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

            // Stage Viewport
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
                    val chapters = remember(selectedBook?.id, readyRows) {
                        buildChaptersForBook(selectedBook!!, readyRows)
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
                else -> {
                    // Wave 2 plugs MironStudioStage (MediaPlayer + Cue Timeline + Karaoke + Visuals) straight here!
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (loadingLesson) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(color = colors.accentTeal)
                                Text(t("ml_loading_track", "Loading synchronized lecture track..."), color = colors.textSecondary, fontSize = 13.sp)
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(
                                        shape = RoundedCornerShape(24.dp),
                                        containerColor = colors.surfaceElevated,
                                        accentGlow = colors.accentTeal
                                    )
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = activeLesson?.sectionTitle ?: activeChapter?.chapterTitle ?: "Ready!",
                                    color = colors.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Lesson loaded from server (${formatDurationMinutes(activeLesson?.durationSeconds ?: 0.0)}). Audio Cinema Player + Synced Visuals arrive in Wave 2!",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 19.sp
                                )
                                Spacer(Modifier.height(6.dp))
                                SleekPrimaryButton(
                                    text = t("ml_return_syllabus", "Return to Syllabus"),
                                    onClick = { stage = "toc_select" },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}