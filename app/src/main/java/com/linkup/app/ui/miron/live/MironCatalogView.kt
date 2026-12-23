package com.linkup.app.ui.miron.live

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AudioLessonStub
import com.linkup.app.data.BookItem
import com.linkup.app.data.MironLectureProgress
import com.linkup.app.ui.components.MironVoiceIcon
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MironCourseGridView(
    books: List<BookItem>,
    readyLessonRows: List<AudioLessonStub>,
    resumeProgress: MironLectureProgress?,
    t: (String, String) -> String,
    onSelectCourse: (BookItem) -> Unit,
    onResumeLastSession: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val readyCountByBook = remember(readyLessonRows) {
        readyLessonRows.groupingBy { it.bookId }.eachCount()
    }

    val filteredBooks = remember(books, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) books
        else books.filter {
            it.title.lowercase().contains(q) ||
                it.courseCode.orEmpty().lowercase().contains(q) ||
                it.friendlyName.orEmpty().lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = t("miron_what_studying_today", "What are we studying today?"),
                        color = colors.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                    Text(
                        text = t("ml_catalog_sub", "Select a curriculum textbook to launch synchronized visual audio chapters."),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (isSearchOpen) colors.accentTeal.copy(alpha = 0.16f) else colors.surface)
                        .border(1.dp, if (isSearchOpen) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                        .bounceClick {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) searchQuery = ""
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (isSearchOpen) LinkUpIcons.X else LinkUpIcons.Search,
                        contentDescription = "Search",
                        tint = if (isSearchOpen) colors.accentTeal else colors.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        if (isSearchOpen) t("common_close", "Close") else t("ml_search_btn", "Search"),
                        color = if (isSearchOpen) colors.accentTeal else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            AnimatedVisibility(visible = isSearchOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(LinkUpIcons.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(t("ml_search_ph", "Search by course title or code..."), color = colors.textSecondary, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(LinkUpIcons.X, contentDescription = "Clear", tint = colors.textSecondary, modifier = Modifier.size(16.dp).clickable { searchQuery = "" })
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        "${filteredBooks.size}",
                        color = colors.accentTeal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (resumeProgress != null && resumeProgress.bookId.isNotBlank() && searchQuery.isBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                if (colors.isDark) listOf(Color(0xFF102A28), Color(0xFF0E1729))
                                else listOf(Color(0xFFECFDF5), Color(0xFFEFF6FF))
                            )
                        )
                        .border(1.2.dp, colors.accentTeal.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .bounceClick(onClick = onResumeLastSession)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(LinkUpIcons.Zap, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(12.dp))
                            Text(
                                t("ml_continue_studying", "CONTINUE STUDYING"),
                                color = colors.accentTeal,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            text = buildString {
                                if (resumeProgress.courseCode.isNotBlank()) append("${resumeProgress.courseCode} • ")
                                if (resumeProgress.sectionTag.isNotBlank()) append("${resumeProgress.sectionTag} ")
                                append(resumeProgress.sectionTitle)
                            },
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resumeProgress.chapterTitle,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.accentTeal)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(LinkUpIcons.Play, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(13.dp))
                        Text(t("live_resume", "Resume"), color = Color(0xFF06090B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (filteredBooks.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(LinkUpIcons.BookOpen, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(34.dp))
                    Text(
                        t("ml_no_courses_match", "No courses matched \"{query}\".").replace("{query}", searchQuery.trim()),
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            val rows = filteredBooks.chunked(2)
            itemsIndexed(rows) { _, rowPair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowPair.forEach { book ->
                        val readyCnt = readyCountByBook[book.id] ?: 0
                        CourseCatalogCard(
                            book = book,
                            readyCount = readyCnt,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectCourse(book) }
                        )
                    }
                    if (rowPair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CourseCatalogCard(
    book: BookItem,
    readyCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .height(152.dp)
            .clip(shape)
            .background(colors.surfaceElevated)
            .border(1.dp, if (readyCount > 0) colors.accentTeal.copy(alpha = 0.45f) else colors.border, shape)
            .bounceClick(onClick = onClick)
    ) {
        if (!book.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = proxyMironUrl(book.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x990E0E14), Color(0xE6090A0F))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentTeal.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.BookOpen, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (readyCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0xAA0F172A))
                                .border(1.dp, Color(0x803B82F6), RoundedCornerShape(99.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            MironVoiceIcon(size = 14.dp)
                            Text("$readyCount", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = book.courseCode?.takeIf { it.isNotBlank() } ?: "COURSE",
                    color = colors.accentTeal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = book.friendlyName?.takeIf { it.isNotBlank() } ?: book.title,
                    color = if (!book.coverUrl.isNullOrBlank()) Color.White else colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MironChaptersHubView(
    book: BookItem,
    chapters: List<CourseChapterGroup>,
    completedLessonIds: Set<String>,
    resumeProgress: MironLectureProgress?,
    t: (String, String) -> String,
    onSelectChapter: (CourseChapterGroup, MironLectureProgress?) -> Unit
) {
    val colors = LinkUpTheme.colors
    val readyChaptersCount = chapters.count { it.isReady }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Showcase Header Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sleekCard(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = colors.accentTeal.copy(alpha = 0.55f)
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 74.dp, height = 102.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!book.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = proxyMironUrl(book.coverUrl),
                            contentDescription = book.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(LinkUpIcons.BookOpen, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(28.dp))
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = book.courseCode?.takeIf { it.isNotBlank() } ?: "CURRICULUM",
                        color = colors.accentTeal,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = book.title,
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = t("ml_ready_chapters", "{count} Ready Chapter(s)").replace("{count}", "$readyChaptersCount"),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MironVoiceIcon(size = 18.dp)
                        Text(
                            text = t("ml_toc_tip", "Tap any chapter to launch the lecture studio."),
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(18.dp), containerColor = colors.surface)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(LinkUpIcons.Hourglass, contentDescription = null, tint = colors.warning, modifier = Modifier.size(30.dp))
                    Text(t("ml_audio_in_prod_title", "Audio Lectures In Production"), color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "No ready audio chapters published for ${book.title} yet. Check back soon!",
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }
        } else {
            itemsIndexed(chapters) { idx, ch ->
                val uniqueIds = ch.rows.map { it.id }.distinct()
                val doneCnt = uniqueIds.count { it in completedLessonIds }
                val pct = if (uniqueIds.isNotEmpty()) doneCnt.toFloat() / uniqueIds.size.toFloat() else 0f
                val isResumable = resumeProgress?.bookId == book.id && resumeProgress.chapterTitle == ch.chapterTitle

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (ch.isReady) 1f else 0.55f)
                        .sleekCard(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = colors.surface,
                            accentGlow = if (ch.isReady) colors.accentTeal.copy(alpha = 0.45f) else null
                        )
                        .bounceClick(enabled = ch.isReady) {
                            onSelectChapter(ch, if (isResumable) resumeProgress else null)
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "CH ${idx + 1}",
                                color = colors.accentTeal,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentTeal.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                            if (ch.isReady) {
                                Text(
                                    text = "${ch.sections.size} ${if (ch.sections.size == 1) t("ml_section_single", "Section") else t("ml_section_plural", "Sections")} • ${formatDurationMinutes(ch.totalDuration)}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            } else {
                                Text(
                                    text = t("ml_in_production", "In Production"),
                                    color = colors.warning,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (ch.isReady) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(colors.accentTeal)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    if (isResumable) t("live_resume", "Resume") else t("ml_play", "Play"),
                                    color = Color(0xFF06090B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(LinkUpIcons.Play, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(11.dp))
                            }
                        }
                    }

                    Text(
                        text = ch.chapterTitle,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (ch.isReady && ch.sections.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ch.sections.take(4).forEachIndexed { sIdx, s ->
                                Text(
                                    text = s.sectionTag.ifBlank { t("ml_part_n", "Part {n}").replace("{n}", "${sIdx + 1}") },
                                    color = colors.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.bg)
                                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (ch.sections.size > 4) {
                                Text(
                                    text = t("ml_more_count", "+{n} more").replace("{n}", "${ch.sections.size - 4}"),
                                    color = colors.accentTeal,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (ch.isReady && doneCnt > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(colors.border)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct.coerceIn(0f, 1f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colors.accentTeal)
                                )
                            }
                            Text(
                                text = t("ml_done_ratio", "{done}/{total} done")
                                    .replace("{done}", "$doneCnt")
                                    .replace("{total}", "${uniqueIds.size}"),
                                color = colors.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}