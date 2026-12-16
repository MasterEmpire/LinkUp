package com.linkup.app.ui.flashcards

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.BookItem
import com.linkup.app.data.FlashcardDeckStats
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch

@Composable
fun FlashcardPavilionScreen(
    books: List<BookItem>,
    isProUser: Boolean,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val scope = rememberCoroutineScope()

    var stats by remember { mutableStateOf(FlashcardDeckStats()) }
    var loading by remember { mutableStateOf(true) }
    var openingDeckId by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var activeSession by remember { mutableStateOf<Pair<String, String>?>(null) } // courseCode to title

    fun refreshStats() {
        scope.launch {
            loading = true
            supabase.fetchFullFlashcardStats().onSuccess { stats = it }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refreshStats() }

    BackHandler {
        if (activeSession != null) {
            activeSession = null
            refreshStats()
        } else {
            onClose()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = t("flashcards_title", "Flashcard Decks"),
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "⚡ ${t("flashcards_recovery", "Personalized Recovery").uppercase()}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                // Mistake Vault Card
                item {
                    val mvRed = Color(0xFFFF5F5F)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(listOf(mvRed.copy(alpha = 0.12f), colors.surface))
                            )
                            .border(1.dp, mvRed.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .clickable(enabled = openingDeckId == null) {
                                openingDeckId = "vault"
                                scope.launch {
                                    supabase.fetchMistakeFlashcardsCount()
                                        .onSuccess { count ->
                                            if (count == 0) {
                                                notice = t("flashcards_empty_vault_title", "Mistake Vault Empty") to
                                                    t("flashcards_empty_vault_desc", "You haven't missed any questions yet! Questions you miss in exams and book checkpoints appear here.")
                                            } else {
                                                activeSession = "VAULT" to t("flashcards_mistake_vault", "Mistake Vault")
                                            }
                                        }
                                        .onFailure { err ->
                                            notice = t("ac_load_cards_err_title", "Unable to Load Cards") to
                                                (err.message ?: "Failed to load your mistake cards.")
                                        }
                                    openingDeckId = null
                                }
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(mvRed.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (openingDeckId == "vault") {
                                CircularProgressIndicator(color = mvRed, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = mvRed, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t("flashcards_mistake_vault", "Mistake Vault"),
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = t("flashcards_mistake_desc", "Questions you missed on recent exam drills and book checkpoints"),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(mvRed.copy(alpha = 0.2f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (stats.mistakesDue > 0) {
                                    t("flashcards_due_badge", "{count} Due").replace("{count}", "${stats.mistakesDue}")
                                } else {
                                    t("flashcards_review_badge", "Review")
                                },
                                color = mvRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "📚 ${t("flashcards_course_decks", "Course Decks").uppercase()}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                when {
                    loading -> {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = colors.accentTeal)
                            }
                        }
                    }

                    stats.courseDecks.isEmpty() -> {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = t("ac_no_decks_yet", "No course flashcard decks available yet.\nDecks will appear here as textbook sections are processed."),
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    else -> {
                        items(stats.courseDecks, key = { it.courseCode }) { deck ->
                            val matchedCover = remember(deck, books) {
                                books.firstOrNull {
                                    !it.isExamTrigger && !it.isFlashcardTrigger && (
                                        it.courseCode?.equals(deck.courseCode, ignoreCase = true) == true ||
                                            it.title.equals(deck.title, ignoreCase = true)
                                        )
                                }?.coverUrl
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                    .clickable(enabled = openingDeckId == null) {
                                        openingDeckId = deck.courseCode
                                        scope.launch {
                                            supabase.fetchCourseFlashcardsCount(deck.courseCode)
                                                .onSuccess { cnt ->
                                                    if (cnt == 0) {
                                                        notice = t("flashcards_deck_in_prep_title", "Deck Not Generated Yet") to
                                                            t("flashcards_deck_in_prep_desc", "No flashcards have been published for {title} yet.")
                                                                .replace("{title}", deck.title.ifBlank { deck.courseCode })
                                                    } else {
                                                        activeSession = deck.courseCode to deck.title
                                                    }
                                                }
                                                .onFailure { err ->
                                                    notice = t("ac_load_deck_err_title", "Unable to Load Deck") to
                                                        (err.message ?: "Failed to load course flashcards.")
                                                }
                                            openingDeckId = null
                                        }
                                    }
                            ) {
                                if (!matchedCover.isNullOrBlank()) {
                                    AsyncImage(
                                        model = matchedCover,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .background(
                                                if (colors.isDark) Color(0xCC0C0C10) else Color(0xE6FFFFFF)
                                            )
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.accentTeal.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (openingDeckId == deck.courseCode) {
                                            CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = deck.courseCode,
                                            color = colors.accentTeal,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = deck.title,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${deck.totalCards} ${t("ac_cards_word", "Cards")}",
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(colors.accentTeal.copy(alpha = 0.16f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = t("flashcards_due_badge", "{count} Due").replace("{count}", "${deck.dueCards}"),
                                            color = colors.accentTeal,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        activeSession?.let { (code, title) ->
            FlashcardArenaScreen(
                courseCode = code,
                deckTitle = title,
                isProUser = isProUser,
                supabase = supabase,
                storage = storage,
                t = t,
                onClose = {
                    activeSession = null
                    refreshStats()
                }
            )
        }
    }

    notice?.let { (title, msg) ->
        AlertDialog(
            onDismissRequest = { notice = null },
            containerColor = colors.surface,
            icon = {
                Box(
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(colors.accentTeal.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentTeal)
                }
            },
            title = { Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
            text = { Text(msg, color = colors.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center) },
            confirmButton = {
                Button(
                    onClick = { notice = null },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t("common_ok", "Okay"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}