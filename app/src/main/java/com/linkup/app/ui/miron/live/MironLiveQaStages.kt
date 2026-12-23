package com.linkup.app.ui.miron.live

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.linkup.app.data.BookItem
import com.linkup.app.data.BookPageBlockRow
import com.linkup.app.data.CourseVisualAsset
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.json.JSONArray
import org.json.JSONObject

private fun optionMatchesFocus(opt: MissedQuizOption, focusedOptionId: String?): Boolean {
    if (focusedOptionId.isNullOrBlank()) return false
    val normFocus = focusedOptionId.trim().lowercase()
    return normFocus == opt.id.trim().lowercase() || normFocus == opt.letter.trim().lowercase()
}

@Composable
fun MironQuizReviewStage(
    questions: List<MissedQuizQuestion>,
    focusedStep: QaQuizFocusStep?,
    t: (String, String) -> String,
    onSelectQuestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    if (questions.isEmpty()) return

    val activeIdx = remember(questions, focusedStep?.questionId) {
        focusedStep?.questionId?.let { qid ->
            questions.indexOfFirst { it.id == qid }.takeIf { it >= 0 }
        } ?: 0
    }
    val activeQ = questions[activeIdx]
    val focusedOptId = focusedStep?.optionId
    val hasSpotlight = !focusedOptId.isNullOrBlank() && focusedOptId != "overview"
    val isPromptFocused = focusedOptId == "question"
    val isTf = activeQ.type == "tf"

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Prompt Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (hasSpotlight && !isPromptFocused) 0.48f else 1f)
                    .sleekCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = if (isPromptFocused) colors.accentTeal else null
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isTf) t("ml_qr_tf", "TRUE / FALSE") else t("ml_qr_mc", "MULTIPLE CHOICE"),
                    color = colors.accentTeal,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = activeQ.prompt,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 23.sp
                )
            }

            // Option Cards
            activeQ.options.forEach { opt ->
                val isFocused = optionMatchesFocus(opt, focusedOptId)
                val isDimmed = hasSpotlight && !isFocused
                val accent = if (opt.isCorrect) colors.accentTeal else colors.liveRed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isDimmed) 0.42f else 1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = if (isFocused) 0.18f else 0.08f))
                        .border(if (isFocused) 1.8.dp else 1.dp, accent.copy(alpha = if (isFocused) 1f else 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(opt.letter, color = Color(0xFF06090B), fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(opt.text, color = colors.textPrimary, fontSize = 13.5.sp, lineHeight = 19.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (opt.isUserChoice && !opt.isCorrect) {
                            Text(
                                text = t("ml_qr_your_pick", "Your Pick"),
                                color = colors.liveRed,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.liveRed.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Icon(
                            if (opt.isCorrect) LinkUpIcons.CheckCircle else LinkUpIcons.X,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (questions.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(questions) { idx, q ->
                    val active = idx == activeIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) colors.accentTeal else colors.surface)
                            .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                            .clickable { onSelectQuestion(q.id) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = t("ml_qr_missed_n", "Missed #{n}").replace("{n}", "${idx + 1}"),
                            color = if (active) Color(0xFF06090B) else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private data class QaBlockPill(val blockIndex: Int, val label: String)

private fun extractBookBlockPills(blocksJson: JsonElement?): List<QaBlockPill> {
    val raw = when (blocksJson) {
        is JsonArray -> blocksJson.toString()
        is JsonPrimitive -> blocksJson.contentOrNull.orEmpty()
        else -> return emptyList()
    }
    if (!raw.trim().startsWith("[")) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val blk = arr.optJSONObject(idx) ?: return@mapNotNull null
            val body = blk.optString("body", "").ifBlank {
                val items = blk.optJSONArray("items")
                if (items != null) (0 until items.length()).joinToString(" ") { items.optString(it, "") } else ""
            }
            val plain = body.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ").replace(Regex("\\s+"), " ").trim()
            if (plain.isEmpty()) return@mapNotNull null
            val words = plain.split(" ").filter { it.isNotBlank() }
            val snippet = if (words.size <= 3) plain else "${words.take(3).joinToString(" ")}…"
            val tStr = blk.optString("type", "paragraph").lowercase()
            val glyph = when {
                tStr.contains("head") || tStr == "title" -> "§"
                tStr == "list" || blk.has("items") -> "≡"
                else -> "¶"
            }
            QaBlockPill(idx, "$glyph${idx + 1} · $snippet")
        }
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun MironBookReviewStage(
    bookAsset: QaBookAsset,
    focusedStep: QaBookFocusStep?,
    hasAskedQuestion: Boolean,
    t: (String, String) -> String,
    onSelectBlock: (Int?) -> Unit,
    onAskQuestion: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val pills = remember(bookAsset.blocksJson) { extractBookBlockPills(bookAsset.blocksJson) }
    val activeBlockIdx = focusedStep?.blockIndex

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MironTextbookStageView(
            book = BookItem(id = bookAsset.bookId, title = bookAsset.bookTitle, courseCode = bookAsset.courseCode),
            customCss = bookAsset.customCss,
            explicitPrefix = bookAsset.prefix.ifBlank { null },
            pageOffset = bookAsset.pageOffset,
            pageRow = BookPageBlockRow(
                bookId = bookAsset.bookId,
                bookTitle = bookAsset.bookTitle,
                courseCode = bookAsset.courseCode,
                pageNumber = bookAsset.pageNumber,
                contentJson = bookAsset.blocksJson
            ),
            blockCue = LiveBlockCue(
                page = bookAsset.pageNumber,
                blockIndex = activeBlockIdx ?: -1,
                sentenceIndex = null,
                sentencePhrase = focusedStep?.quote?.ifBlank { null },
                time = 0.0
            ),
            modifier = Modifier.weight(1f)
        )

        if (!hasAskedQuestion && pills.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.accentTeal)
                            .bounceClick {
                                onAskQuestion(
                                    t("ml_br_walk_page_prompt", "Walk me through this textbook page step by step."),
                                    true
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(13.dp))
                        Text(t("ml_br_walk_page", "Walk me through this page"), color = Color(0xFF06090B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (bookAsset.initialBlockIndex != null) {
                    item {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                .bounceClick { onSelectBlock(bookAsset.initialBlockIndex) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(LinkUpIcons.Lightbulb, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(13.dp))
                            Text(t("ml_br_explain_para", "Explain this paragraph"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (pills.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    val active = activeBlockIdx == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) colors.accentTeal else colors.surface)
                            .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                            .clickable { onSelectBlock(null) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(t("ml_qa_overview", "↺ Overview"), color = if (active) Color(0xFF06090B) else colors.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                items(pills, key = { it.blockIndex }) { pill ->
                    val active = activeBlockIdx == pill.blockIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) colors.accentTeal else colors.surface)
                            .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(99.dp))
                            .clickable { onSelectBlock(pill.blockIndex) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = pill.label,
                            color = if (active) Color(0xFF06090B) else colors.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MironQaWhiteboardWebView(
    visual: QaVisualCard,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val webBgInt = if (colors.isDark) android.graphics.Color.parseColor("#0B1220") else android.graphics.Color.parseColor("#F8FAFC")

    val docHtml = remember(visual.key, visual.html, colors.isDark) {
        val stripped = visual.html
            .replace(Regex("""<script\b[\s\S]*?</script>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\son[a-z]+\s*=\s*(['"])[\s\S]*?\1""", RegexOption.IGNORE_CASE), "")
        val bg = if (colors.isDark) "#0b1220" else "#f8fafc"
        val cardBg = if (colors.isDark) "#111827" else "#ffffff"
        val text = if (colors.isDark) "#f8fafc" else "#0f172a"
        val muted = if (colors.isDark) "#94a3b8" else "#475569"
        val border = if (colors.isDark) "#1e293b" else "#e2e8f0"
        """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Noto+Sans+Ethiopic:wght@400;600;700&family=Poppins:wght@400;500;600;700&family=Roboto+Mono:wght@500;700&display=swap" rel="stylesheet" />
<style>
  *, *::before, *::after { box-sizing: border-box; }
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    min-height: 100%;
    background: $bg;
    color: $text;
    font-family: 'Poppins', 'Noto Sans Ethiopic', -apple-system, BlinkMacSystemFont, sans-serif;
    overflow-x: hidden;
    -webkit-font-smoothing: antialiased;
  }
  body { padding: 14px; display: flex; flex-direction: column; align-items: center; justify-content: center; }
  .qa-vis-root { width: 100%; max-width: 740px; margin: 0 auto; line-height: 1.5; }
  svg, img, table, pre, code { max-width: 100% !important; height: auto; }
  table { width: 100%; border-collapse: collapse; font-size: 13px; }
  th, td { border: 1px solid $border; padding: 8px 10px; text-align: left; }
  th { background: $cardBg; }
  p, li { color: $muted; }
  h1, h2, h3, h4, strong, b { color: $text; }
</style>
</head>
<body><div class="qa-vis-root">$stripped</div></body>
</html>
        """.trimIndent()
    }

    DisposableEffect(Unit) {
        onDispose { webViewRef?.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (colors.isDark) Color(0xFF0B1220) else Color(0xFFF8FAFC))
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(webBgInt)
                    settings.javaScriptEnabled = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.textZoom = 100
                    tag = docHtml
                    loadDataWithBaseURL("https://linkup.local/", docHtml, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { view ->
                view.setBackgroundColor(webBgInt)
                if (view.tag != docHtml) {
                    view.tag = docHtml
                    view.loadDataWithBaseURL("https://linkup.local/", docHtml, "text/html", "UTF-8", null)
                }
            }
        )
    }
}