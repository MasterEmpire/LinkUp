package com.linkup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AppTab
import com.linkup.app.data.BookItem
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.ui.LinkUpUiState
import com.linkup.app.ui.components.BookShelfPreview
import com.linkup.app.ui.components.FullBookShelfGrid
import com.linkup.app.ui.components.SleekBadge
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import java.net.URLEncoder

@Composable
fun StudyScreen(
    state: LinkUpUiState,
    t: (String, String) -> String,
    onNavigateTab: (AppTab) -> Unit,
    onOpenMiron: () -> Unit,
    onOpenMironLive: () -> Unit,
    onOpenBook: (BookItem, Int) -> Unit,
    onOpenExams: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenMathVisualizer: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val colors = LinkUpTheme.colors
    val profile = state.userProfile
    var isLibraryOpen by remember { mutableStateOf(false) }
    var isHeaderFiltersExpanded by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("All") }

    val avatarUrl = remember(profile?.avatarUrl, profile?.fullName) {
        profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: "https://ui-avatars.com/api/?name=${URLEncoder.encode(profile?.fullName ?: "Scholar", "UTF-8")}&background=1e1e1e&color=3ee4c0"
    }

    BackHandler(enabled = isLibraryOpen) {
        if (isSearchActive) {
            isSearchActive = false
            searchQuery = ""
        } else {
            isLibraryOpen = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Study Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.glassBg)
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("study_hub", "Study Hub"),
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.accentTeal, CircleShape)
                            .bounceClick(onClick = onOpenMiron)
                    ) {
                        AsyncImage(
                            model = LinkUpConfig.MIRON_AVATAR_URL,
                            contentDescription = "Miron",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick { onShowToast("Activity Hub coming in Phase 2") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LinkUpIcons.Bell,
                            contentDescription = "Notifications",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        if (state.unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(colors.accentTeal)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (state.unreadCount > 9) "9+" else "${state.unreadCount}",
                                    color = Color(0xFF06090B),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "Profile",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.specularBorder, CircleShape)
                            .bounceClick { onNavigateTab(AppTab.PROFILE) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 104.dp)
            ) {
                // Wooden Bookshelf Preview + Expand Prompt
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        BookShelfPreview(
                            items = state.books,
                            isLoading = state.isBooksLoading,
                            t = t,
                            onExpandLibrary = { isLibraryOpen = true },
                            onBookClick = { book -> onOpenBook(book, 1) },
                            onExamTrigger = onOpenExams,
                            onFlashcardTrigger = onOpenFlashcards
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, colors.bg.copy(alpha = 0.88f))
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0xB8090B10))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
                                .bounceClick { isLibraryOpen = true }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LinkUpIcons.Maximize2,
                                contentDescription = null,
                                tint = Color(0xFFE5E7EB),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = t("tap_to_expand", "Tap to expand"),
                                color = Color(0xFFE5E7EB),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Study Hub Action Cards
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Voice Study with Miron
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(
                                        shape = RoundedCornerShape(22.dp),
                                        containerColor = colors.surfaceElevated,
                                        accentGlow = colors.accentTeal.copy(alpha = 0.6f)
                                    )
                                    .bounceClick(onClick = onOpenMironLive)
                                    .padding(start = 58.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = t("voice_study_title", "Voice Study with Miron"),
                                            color = colors.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        SleekBadge(text = "BETA", accent = Color(0xFFF59E0B))
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = t("voice_study_typewriter", "1-on-1 personal tutoring • Tap to talk..."),
                                        color = Color(0xFFB1D34B),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = LinkUpIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset(x = (-12).dp)
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color(0xFF3EE4C0), Color(0xFF1D4ED8), Color(0xFF0F172A))
                                        )
                                    )
                                    .border(2.dp, colors.accentTeal, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LinkUpIcons.Mic,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        // 2. Continue Studying Desk Anchor
                        state.lastReadBook?.let { lastBook ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(
                                        shape = RoundedCornerShape(20.dp),
                                        containerColor = colors.surfaceElevated,
                                        accentGlow = colors.accentTeal
                                    )
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.accentTeal.copy(alpha = 0.12f), Color.Transparent)
                                        )
                                    )
                                    .bounceClick {
                                        onOpenBook(
                                            BookItem(
                                                id = lastBook.id,
                                                title = lastBook.title,
                                                courseCode = lastBook.courseCode,
                                                coverUrl = lastBook.coverUrl
                                            ),
                                            lastBook.page
                                        )
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.accentTeal.copy(alpha = 0.16f))
                                        .border(1.dp, colors.accentTeal.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LinkUpIcons.BookOpen,
                                        contentDescription = null,
                                        tint = colors.accentTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val tag = if (!lastBook.courseCode.isNullOrBlank()) {
                                        "${lastBook.courseCode} • ${t("ml_badge_page", "Page {p}").replace("{p}", "${lastBook.page}")}"
                                    } else {
                                        t("curriculum_textbook", "Curriculum Textbook")
                                    }
                                    Text(
                                        text = tag.uppercase(),
                                        color = colors.accentTeal,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = lastBook.title,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = t("resume_study_desc", "Pick up right where you left off on Page {page}")
                                            .replace("{page}", "${lastBook.page}"),
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.bg.copy(alpha = 0.45f))
                                        .border(1.dp, colors.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LinkUpIcons.ArrowRight,
                                        contentDescription = null,
                                        tint = colors.accentTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // 3. Mistake Vault Quick Drill Card
                        val drillRed = colors.liveRed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = drillRed
                                )
                                .background(
                                    Brush.linearGradient(
                                        listOf(drillRed.copy(alpha = 0.10f), Color.Transparent)
                                    )
                                )
                                .bounceClick(onClick = onOpenFlashcards)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(drillRed.copy(alpha = 0.16f))
                                    .border(1.dp, drillRed.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LinkUpIcons.Target,
                                    contentDescription = null,
                                    tint = drillRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = t("recall_training", "Recall Training").uppercase(),
                                        color = drillRed,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    if (state.mistakeCount > 0) {
                                        Spacer(Modifier.width(8.dp))
                                        SleekBadge(
                                            text = t("flashcards_due_badge", "{count} Due").replace("{count}", "${state.mistakeCount}"),
                                            accent = drillRed
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = t("mistake_vault", "Mistake Vault Quick Drill"),
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (state.mistakeCount > 0) {
                                        t("study_mistake_due", "{count} Missed Questions Ready")
                                            .replace("{count}", "${state.mistakeCount}")
                                    } else {
                                        t("study_mistake_empty", "Review concepts and questions you missed during practice.")
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(drillRed.copy(alpha = 0.16f))
                                    .border(1.dp, drillRed.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t("practice", "Practice"),
                                    color = drillRed,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = LinkUpIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = drillRed,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // 4. Step-by-Step Math Canvas Card
                        val mathPink = Color(0xFFFB7185)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = mathPink
                                )
                                .background(
                                    Brush.linearGradient(
                                        listOf(mathPink.copy(alpha = 0.10f), Color.Transparent)
                                    )
                                )
                                .bounceClick(onClick = onOpenMathVisualizer)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(mathPink.copy(alpha = 0.16f))
                                    .border(1.dp, mathPink.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LinkUpIcons.Calculator,
                                    contentDescription = null,
                                    tint = mathPink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = t("math_visualizer_tag", "Interactive Solver").uppercase(),
                                    color = mathPink,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = t("math_visualizer_title", "Step-by-Step Math Canvas"),
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = t("math_visualizer_desc", "Explore interactive math derivations with expandable detail branches."),
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(mathPink.copy(alpha = 0.16f))
                                    .border(1.dp, mathPink.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t("open", "Open"),
                                    color = mathPink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = LinkUpIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = mathPink,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen Library Overlay
        AnimatedVisibility(
            visible = isLibraryOpen,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceElevated)
                        .border(0.5.dp, colors.border)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.bg.copy(alpha = 0.5f))
                                .border(1.dp, colors.border, CircleShape)
                                .bounceClick {
                                    if (isSearchActive) {
                                        isSearchActive = false
                                        searchQuery = ""
                                    } else {
                                        isLibraryOpen = false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSearchActive) LinkUpIcons.X else LinkUpIcons.ArrowLeft,
                                contentDescription = "Back",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        if (isSearchActive) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(colors.bg)
                                    .border(1.dp, colors.accentTeal.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = t("study_search_books", "Search books or code (e.g. PHYS 1011)..."),
                                            color = colors.textSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                                        cursorBrush = SolidColor(colors.accentTeal),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = LinkUpIcons.X,
                                        contentDescription = "Clear",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { isHeaderFiltersExpanded = !isHeaderFiltersExpanded },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t("my_library", "My Library"),
                                    color = colors.textPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isHeaderFiltersExpanded) LinkUpIcons.ChevronUp else LinkUpIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.bg.copy(alpha = 0.5f))
                                    .border(1.dp, colors.border, CircleShape)
                                    .bounceClick { isSearchActive = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LinkUpIcons.Search,
                                    contentDescription = "Search",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isHeaderFiltersExpanded && !isSearchActive) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    label = t("all_books", "All Books"),
                                    selected = activeCategory == "All",
                                    onClick = { activeCategory = "All" }
                                )
                            }
                            item {
                                FilterChip(
                                    label = t("textbooks", "Textbooks"),
                                    selected = activeCategory == "Textbooks",
                                    onClick = { activeCategory = "Textbooks" }
                                )
                            }
                            item {
                                FilterChip(
                                    label = t("exams", "Exams"),
                                    selected = false,
                                    onClick = onOpenExams
                                )
                            }
                            item {
                                FilterChip(
                                    label = t("flashcards", "Flashcards"),
                                    selected = activeCategory == "Flashcards",
                                    onClick = {
                                        activeCategory = "Flashcards"
                                        onOpenFlashcards()
                                    }
                                )
                            }
                        }
                    }
                }

                val filteredList = remember(state.books, activeCategory, searchQuery) {
                    var list = state.books
                    if (activeCategory == "Textbooks") {
                        list = list.filter { !it.isExamTrigger && !it.isFlashcardTrigger }
                    }
                    if (searchQuery.isNotBlank()) {
                        val q = searchQuery.trim().lowercase()
                        list = list.filter {
                            it.title.lowercase().contains(q) ||
                                (it.courseCode?.lowercase()?.contains(q) == true)
                        }
                    }
                    list
                }

                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF2B1B17))
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = LinkUpIcons.Search,
                                contentDescription = null,
                                tint = colors.accentTeal.copy(alpha = 0.65f),
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    t("study_search_empty", "No materials found matching \"{query}\".")
                                        .replace("{query}", searchQuery)
                                } else {
                                    t("study_no_items", "No items discovered yet")
                                },
                                color = colors.textSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    FullBookShelfGrid(
                        items = filteredList,
                        t = t,
                        onBookClick = { book -> onOpenBook(book, 1) },
                        onExamTrigger = onOpenExams,
                        onFlashcardTrigger = onOpenFlashcards
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Box(
        modifier = Modifier
            .sleekCard(
                shape = RoundedCornerShape(99.dp),
                containerColor = if (selected) colors.accentTeal.copy(alpha = 0.16f) else colors.bg.copy(alpha = 0.55f),
                accentGlow = if (selected) colors.accentTeal else null
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) colors.accentTeal else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}