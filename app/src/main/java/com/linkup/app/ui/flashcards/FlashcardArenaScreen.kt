package com.linkup.app.ui.flashcards

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.FlashcardChapterItem
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SrsFlashcard
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun formatChapterPillLabel(title: String, index: Int): String {
    if (title.isBlank()) return "Ch ${index + 1}"
    val wordToNum = mapOf(
        "one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5",
        "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9", "ten" to "10",
        "eleven" to "11", "twelve" to "12", "i" to "1", "ii" to "2", "iii" to "3",
        "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10"
    )
    val match = Regex("""^(chapter|unit)[-\s:]+([0-9]+|[a-z]+)\b""", RegexOption.IGNORE_CASE).find(title.trim())
    if (match != null) {
        val prefix = if (match.groupValues[1].lowercase().startsWith("u")) "Unit" else "Ch"
        val rawNum = match.groupValues[2].lowercase()
        val num = wordToNum[rawNum] ?: rawNum.uppercase()
        return "$prefix $num"
    }
    return if (title.length > 16) title.take(14) + "..." else title
}

private fun cleanCardHtml(raw: String): String =
    raw.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("""</p>""", RegexOption.IGNORE_CASE), "\n\n")
        .replace(Regex("""<[^>]+>"""), "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
        .trim()

private fun nowIsoUtc(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date())
}

@Composable
fun FlashcardArenaScreen(
    courseCode: String,
    deckTitle: String,
    isProUser: Boolean,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isVault = courseCode == "VAULT"

    var chapters by remember { mutableStateOf<List<FlashcardChapterItem>>(emptyList()) }
    var selectedChapter by remember { mutableStateOf<String?>(null) }
    val cards = remember { mutableStateListOf<SrsFlashcard>() }
    val sessionCache = remember { mutableStateMapOf<String, List<SrsFlashcard>>() }
    val batchQueue = remember { mutableListOf<JSONObject>() }

    var loadingChapters by remember { mutableStateOf(!isVault) }
    var loadingCards by remember { mutableStateOf(true) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var hardCount by remember { mutableIntStateOf(0) }
    var goodCount by remember { mutableIntStateOf(0) }
    var easyCount by remember { mutableIntStateOf(0) }
    var isCompleted by remember { mutableStateOf(false) }

    fun flushBatchQueue() {
        if (batchQueue.isEmpty()) return
        val copy = JSONArray().apply { batchQueue.forEach { put(it) } }
        batchQueue.clear()
        scope.launch {
            supabase.recordFlashcardReviewsBatch(copy)
        }
    }

    suspend fun loadChapterCards(chapterTitle: String?) {
        val cacheKey = if (isVault) "vault_all" else (chapterTitle ?: return)
        flushBatchQueue()

        sessionCache[cacheKey]?.let { cached ->
            cards.clear()
            cards.addAll(cached)
            currentIndex = 0
            isFlipped = false
            isCompleted = false
            loadingCards = false
            return
        }

        loadingCards = true
        supabase.fetchSrsSessionQueue(
            courseCode = if (isVault) "VAULT" else courseCode,
            chapterTitle = if (isVault) null else chapterTitle,
            limit = if (isVault) 50 else 35,
            isVault = isVault
        ).onSuccess { list ->
            sessionCache[cacheKey] = list
            cards.clear()
            cards.addAll(list)
            currentIndex = 0
            isFlipped = false
            isCompleted = false
        }
        loadingCards = false
    }

    LaunchedEffect(courseCode) {
        if (isVault) {
            loadingChapters = false
            loadChapterCards(null)
            return@LaunchedEffect
        }
        loadingChapters = true
        val cached = storage.loadFlashcardChapters(courseCode)
        val chList = if (cached != null) {
            cached
        } else {
            val fetched = supabase.fetchCourseFlashcardChapters(courseCode).getOrDefault(emptyList())
            if (fetched.isNotEmpty()) storage.saveFlashcardChapters(courseCode, fetched)
            fetched
        }
        chapters = chList
        val saved = storage.getLastFlashcardChapter(courseCode)
        val candidate = chList.firstOrNull { it.title == saved }
        val allowed = candidate != null && (!candidate.isProGated || isProUser)
        val initialCh = if (allowed) candidate?.title else chList.firstOrNull()?.title
        loadingChapters = false
        if (initialCh != null) {
            selectedChapter = initialCh
            loadChapterCards(initialCh)
        } else {
            loadingCards = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { flushBatchQueue() }
    }

    BackHandler {
        flushBatchQueue()
        onClose()
    }

    val currentCard = cards.getOrNull(currentIndex)
    val progressRatio = if (cards.isNotEmpty()) ((currentIndex + 1).toFloat() / cards.size.toFloat()).coerceIn(0f, 1f) else 0f

    fun rateCard(difficulty: String) {
        val card = currentCard ?: return
        when (difficulty) {
            "hard" -> hardCount++
            "good" -> goodCount++
            "easy" -> easyCount++
        }

        if (card.id.isNotBlank()) {
            batchQueue.add(
                JSONObject()
                    .put("card_id", card.id)
                    .put("card_type", if (card.isMistake) "mistake" else "course")
                    .put("difficulty", difficulty)
                    .put("reviewed_at", nowIsoUtc())
            )
            if (batchQueue.size >= 8) flushBatchQueue()
        }

        if (difficulty == "hard") {
            val insertIdx = minOf(currentIndex + 4, cards.size)
            cards.add(insertIdx, card)
        }

        isFlipped = false
        if (currentIndex + 1 < cards.size || difficulty == "hard") {
            currentIndex++
        } else {
            isCompleted = true
            flushBatchQueue()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        if (!isCompleted) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            flushBatchQueue()
                            onClose()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = if (loadingCards) t("common_loading", "Loading...") else t("flashcards_card_counter", "Card {current} / {total}")
                            .replace("{current}", "${if (cards.isNotEmpty()) currentIndex + 1 else 0}")
                            .replace("{total}", "${cards.size}"),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )

                    Spacer(Modifier.size(36.dp))
                }

                LinearProgressIndicator(
                    progress = { progressRatio },
                    color = colors.accentTeal,
                    trackColor = colors.border,
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )

                // Chapter Selector Strip
                if (!isVault && chapters.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(chapters) { idx, ch ->
                            val isLocked = ch.isProGated && !isProUser
                            val isActive = selectedChapter == ch.title
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (isActive) colors.accentTeal.copy(alpha = 0.15f) else colors.surface)
                                    .border(
                                        1.dp,
                                        when {
                                            isActive -> colors.accentTeal
                                            isLocked -> Color(0x4DF1C40F)
                                            else -> colors.border
                                        },
                                        RoundedCornerShape(99.dp)
                                    )
                                    .clickable {
                                        if (isLocked) {
                                            Toast.makeText(context, "LinkUp Gold unlocks all Pro Flashcard chapters!", Toast.LENGTH_SHORT).show()
                                        } else if (!isActive) {
                                            selectedChapter = ch.title
                                            storage.setLastFlashcardChapter(courseCode, ch.title)
                                            scope.launch { loadChapterCards(ch.title) }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isLocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = if (isLocked) Color(0xFFF1C40F) else if (isActive) colors.accentTeal else colors.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = formatChapterPillLabel(ch.title, idx),
                                    color = if (isActive) colors.accentTeal else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (isLocked) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "PRO",
                                        color = Color(0xFFF1C40F),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }

                // Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadingCards || loadingChapters -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colors.accentTeal)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = t("common_loading", "Loading cards..."),
                                    color = colors.textSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        currentCard == null -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(t("ac_no_ch_cards_title", "No Cards in Chapter"), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(t("ac_no_ch_cards_desc", "No flashcards were found for this section yet."), color = colors.textSecondary, fontSize = 13.sp)
                            }
                        }

                        else -> {
                            val rotation by animateFloatAsState(
                                targetValue = if (isFlipped) 180f else 0f,
                                animationSpec = tween(durationMillis = 280),
                                label = "flashcardFlip"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(380.dp)
                                    .graphicsLayer {
                                        rotationY = rotation
                                        cameraDistance = 12f * density
                                    }
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(colors.surface)
                                    .border(
                                        1.2.dp,
                                        if (rotation > 90f) colors.accentTeal.copy(alpha = 0.45f) else colors.border,
                                        RoundedCornerShape(24.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { isFlipped = !isFlipped }
                                    .padding(22.dp)
                            ) {
                                if (rotation <= 90f) {
                                    // FRONT FACE
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "$courseCode ${currentCard.chapterTitle?.let { "• $it" }.orEmpty()}",
                                            color = colors.accentTeal,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = cleanCardHtml(currentCard.front),
                                                color = colors.textPrimary,
                                                fontSize = 20.sp,
                                                fontFamily = FontFamily.Serif,
                                                lineHeight = 29.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = t("flashcards_tap_reveal", "Tap card to reveal answer"),
                                                color = colors.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                } else {
                                    // BACK FACE
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { rotationY = 180f },
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = t("flashcards_explanation_label", "Explanation & Answer").uppercase(),
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp)
                                                .verticalScroll(rememberScrollState()),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = cleanCardHtml(currentCard.back),
                                                color = colors.textPrimary,
                                                fontSize = 15.sp,
                                                lineHeight = 23.sp
                                            )
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = currentCard.ref?.takeIf { it.isNotBlank() } ?: deckTitle,
                                                color = colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Dock
                if (!loadingCards && currentCard != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        if (!isFlipped) {
                            Button(
                                onClick = { isFlipped = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.surface,
                                    contentColor = colors.textPrimary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(t("flashcards_show_answer", "Show Answer"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SrsRateButton(
                                    label = "🔴 ${t("flashcards_hard", "Hard")}",
                                    tint = colors.liveRed,
                                    modifier = Modifier.weight(1f),
                                    onClick = { rateCard("hard") }
                                )
                                SrsRateButton(
                                    label = "🟡 ${t("flashcards_good", "Good")}",
                                    tint = Color(0xFFF1C40F),
                                    modifier = Modifier.weight(1f),
                                    onClick = { rateCard("good") }
                                )
                                SrsRateButton(
                                    label = "🟢 ${t("flashcards_easy", "Easy")}",
                                    tint = colors.accentTeal,
                                    modifier = Modifier.weight(1f),
                                    onClick = { rateCard("easy") }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Completion Summary
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(colors.accentTeal.copy(alpha = 0.14f))
                        .border(2.dp, colors.accentTeal, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = t("flashcards_session_complete_title", "Session Complete!"),
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = t("flashcards_session_complete_desc", "You have practiced all cards in this deck. Your spaced repetition schedule has been updated."),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCol("${cards.size}", t("flashcards_reviewed_count", "Reviewed"), colors.textPrimary)
                    StatCol("$easyCount", t("flashcards_easy", "Easy"), colors.accentTeal)
                    StatCol("$goodCount", t("flashcards_good", "Good"), Color(0xFFF1C40F))
                    StatCol("$hardCount", t("flashcards_hard", "Hard"), colors.liveRed)
                }

                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = {
                        isCompleted = false
                        currentIndex = 0
                        hardCount = 0
                        goodCount = 0
                        easyCount = 0
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surface, contentColor = colors.textPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(t("flashcards_review_again", "Review Again"), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color(0xFF0C0C0C)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(t("flashcards_return_to_decks", "Return to Decks"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SrsRateButton(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatCol(num: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(num, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(label.uppercase(), color = LinkUpTheme.colors.textSecondary, fontSize = 10.sp)
    }
}