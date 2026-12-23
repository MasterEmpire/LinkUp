package com.linkup.app.ui.miron

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class InlineCardItem(
    val id: String?,
    val courseCode: String,
    val topic: String,
    val front: String,
    val back: String,
    val ref: String
)

internal fun parseInlineFlashcards(jsonStr: String?): List<InlineCardItem> {
    if (jsonStr.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(jsonStr)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val rawId = o.opt("id")
            val idStr = if (rawId == null || rawId == JSONObject.NULL) null else rawId.toString()
            InlineCardItem(
                id = idStr,
                courseCode = o.optString("course_code", "MIRON").ifBlank { "MIRON" },
                topic = o.optString("topic", ""),
                front = o.optString("front", ""),
                back = o.optString("back", ""),
                ref = o.optString("ref", "Miron Dynamic Synthesis")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun isoNowUtc(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date())
}

@Composable
fun MironInlineFlashcards(
    flashcardsJson: String,
    supabase: SupabaseClient,
    t: (String, String) -> String
) {
    val colors = LinkUpTheme.colors
    val scope = rememberCoroutineScope()
    val rawList = remember(flashcardsJson) { parseInlineFlashcards(flashcardsJson) }
    if (rawList.isEmpty()) return

    val queue = remember(flashcardsJson) { mutableStateListOf<InlineCardItem>().apply { addAll(rawList) } }
    var currentIndex by remember(flashcardsJson) { mutableIntStateOf(0) }
    var isFlipped by remember(flashcardsJson) { mutableStateOf(false) }
    var isCompleted by remember(flashcardsJson) { mutableStateOf(false) }
    var hardCount by remember(flashcardsJson) { mutableIntStateOf(0) }
    var goodCount by remember(flashcardsJson) { mutableIntStateOf(0) }
    var easyCount by remember(flashcardsJson) { mutableIntStateOf(0) }

    LaunchedEffect(flashcardsJson) {
        queue.clear()
        queue.addAll(rawList)
        currentIndex = 0
        isFlipped = false
        isCompleted = false
    }

    if (isCompleted) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(20.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = colors.accentTeal
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(LinkUpIcons.CheckCircle, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(34.dp))
            Text(t("inline_review_completed", "Review Completed!"), color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                text = t("inline_cards_scheduled", "{count} cards scheduled in your Spaced Repetition deck.").replace("{count}", "${rawList.size}"),
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                Text("🟢 $easyCount ${t("flashcards_easy", "Easy")}", color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("🟡 $goodCount ${t("flashcards_good", "Good")}", color = Color(0xFFF1C40F), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("🔴 $hardCount ${t("flashcards_hard", "Hard")}", color = colors.liveRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accentTeal.copy(alpha = 0.14f))
                    .border(1.dp, colors.accentTeal, RoundedCornerShape(10.dp))
                    .bounceClick {
                        queue.clear()
                        queue.addAll(rawList)
                        currentIndex = 0
                        isFlipped = false
                        isCompleted = false
                        hardCount = 0; goodCount = 0; easyCount = 0
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(LinkUpIcons.RotateCw, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                Text(t("inline_review_again", "Review Again"), color = colors.accentTeal, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val card = queue.getOrNull(currentIndex) ?: return
    val progressPct = ((currentIndex + 1).toFloat() / queue.size.toFloat()).coerceIn(0f, 1f)
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "inlineCardFlip"
    )

    fun rate(difficulty: String) {
        when (difficulty) {
            "hard" -> hardCount++
            "good" -> goodCount++
            "easy" -> easyCount++
        }
        val cid = card.id
        if (!cid.isNullOrBlank() && cid.contains("-")) {
            scope.launch {
                val arr = JSONArray().put(
                    JSONObject()
                        .put("card_id", cid)
                        .put("card_type", "custom")
                        .put("difficulty", difficulty)
                        .put("reviewed_at", isoNowUtc())
                )
                supabase.recordFlashcardReviewsBatch(arr)
            }
        }
        if (difficulty == "hard") {
            val insertIdx = minOf(currentIndex + 4, queue.size)
            queue.add(insertIdx, card)
        }
        isFlipped = false
        if (currentIndex + 1 < queue.size || difficulty == "hard") {
            currentIndex++
        } else {
            isCompleted = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = t("flashcards_card_counter", "Card {current} / {total}")
                    .replace("{current}", "${currentIndex + 1}")
                    .replace("{total}", "${queue.size}"),
                color = colors.accentTeal,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${card.courseCode}${if (card.topic.isNotBlank()) " • ${card.topic}" else ""}".uppercase(),
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(colors.border)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressPct)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.accentTeal)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        if (colors.isDark) listOf(Color(0xFF181A22), Color(0xFF101116))
                        else listOf(Color.White, Color(0xFFF3F6FA))
                    )
                )
                .border(1.2.dp, colors.accentTeal.copy(alpha = if (rotation > 90f) 0.5f else 0.3f), RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { isFlipped = !isFlipped }
                .padding(18.dp)
        ) {
            if (rotation <= 90f) {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 204.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            t("inline_active_recall", "Active Recall").uppercase(),
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(15.dp))
                    }
                    MironRichChunk(
                        markdown = card.front,
                        isStreaming = false,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.RotateCw, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                        Text(t("inline_tap_reveal", "Tap card to reveal answer"), color = colors.textSecondary, fontSize = 11.5.sp)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 204.dp)
                        .graphicsLayer { rotationY = 180f },
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        t("inline_exp_ans", "Explanation & Answer").uppercase(),
                        color = colors.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    MironRichChunk(
                        markdown = card.back,
                        isStreaming = false,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.Bookmark, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                        Text(card.ref, color = colors.textSecondary, fontSize = 11.sp, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InlineRatePill("🔴 ${t("flashcards_hard", "Hard")}", colors.liveRed, Modifier.weight(1f)) { rate("hard") }
                        InlineRatePill("🟡 ${t("flashcards_good", "Good")}", Color(0xFFF1C40F), Modifier.weight(1f)) { rate("good") }
                        InlineRatePill("🟢 ${t("flashcards_easy", "Easy")}", colors.accentTeal, Modifier.weight(1f)) { rate("easy") }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineRatePill(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .bounceClick(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}