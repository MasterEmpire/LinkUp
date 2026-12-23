package com.linkup.app.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.MiniMironContext
import com.linkup.app.data.MiniMironMessage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.SleekBottomSheet
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun cleanMironText(raw: String): String =
    raw.replace(Regex("""\[SNAPSHOT_\d+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[QUIZ_\d+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[BOARD_[a-zA-Z0-9_\-]+]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[FLASHCARD_\d+]""", RegexOption.IGNORE_CASE), "")
        .trim()

@Composable
fun MiniMironSheet(
    context: MiniMironContext,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onExpandToFullChat: ((List<MiniMironMessage>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var lang by remember { mutableStateOf("am") }
    var isTyping by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var streamingText by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<MiniMironMessage>() }

    fun runQuery(targetLang: String, promptText: String, historyMsgs: List<MiniMironMessage>) {
        isTyping = true
        streamingText = ""
        val historyArr = JSONArray().apply {
            historyMsgs.takeLast(8).forEach { m ->
                put(
                    JSONObject()
                        .put("side", if (m.isUser) "user" else "miron")
                        .put("text", m.text)
                )
            }
        }
        val payload = JSONObject()
            .put("mode", "passage_explain")
            .put("lang", targetLang)
            .put("prompt", promptText)
            .put("history", historyArr)
            .put("context", context.surroundingText.ifBlank { JSONObject.NULL })

        scope.launch {
            val buf = StringBuilder()
            supabase.streamMironPassage(
                payload = payload,
                onChunk = { delta ->
                    buf.append(delta)
                    streamingText = cleanMironText(buf.toString())
                },
                onDone = {
                    val finalTxt = cleanMironText(buf.toString())
                    if (finalTxt.isNotBlank()) {
                        messages.add(MiniMironMessage(System.currentTimeMillis(), false, finalTxt))
                    }
                    streamingText = ""
                    isTyping = false
                },
                onError = { errMsg ->
                    messages.add(MiniMironMessage(System.currentTimeMillis(), false, errMsg))
                    streamingText = ""
                    isTyping = false
                }
            )
        }
    }

    LaunchedEffect(context) {
        messages.clear()
        messages.add(MiniMironMessage(1L, true, context.selectedText))
        runQuery("am", context.fullPrompt, emptyList())
    }

    LaunchedEffect(messages.size, streamingText) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    SleekBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.74f)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t("ac_miron_passage_sync", "Miron AI Passage Sync"),
                        color = colors.accentTeal,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                    Text(
                        text = "${context.bookTitle} • p. ${context.pageNumber}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (lang == "am") Color(0x26F1C40F) else colors.accentTeal.copy(alpha = 0.14f)
                            )
                            .border(
                                1.dp,
                                if (lang == "am") Color(0x73F1C40F) else colors.accentTeal.copy(alpha = 0.45f),
                                RoundedCornerShape(99.dp)
                            )
                            .bounceClick(enabled = !isTyping) {
                                val next = if (lang == "am") "en" else "am"
                                lang = next
                                messages.clear()
                                messages.add(MiniMironMessage(1L, true, context.selectedText))
                                runQuery(next, context.fullPrompt, emptyList())
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lang == "am") "🇪🇹 አማርኛ" else "🇬🇧 EN",
                            color = if (lang == "am") Color(0xFFF1C40F) else colors.accentTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (onExpandToFullChat != null && messages.isNotEmpty() && !isTyping) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), CircleShape)
                                .bounceClick { onExpandToFullChat(messages.toList()) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Maximize2, contentDescription = "Expand", tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.X, contentDescription = "Dismiss", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                    }
                }
            }

            HorizontalDivider(color = colors.border)

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (msg.isUser) 18.dp else 5.dp,
                                        bottomEnd = if (msg.isUser) 5.dp else 18.dp
                                    )
                                )
                                .background(
                                    if (msg.isUser) colors.accentTeal else colors.surface
                                )
                                .border(
                                    1.dp,
                                    if (msg.isUser) Color.Transparent else colors.border,
                                    RoundedCornerShape(18.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isUser) Color(0xFF06090B) else colors.textPrimary,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                if (isTyping) {
                    item {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .sleekCard(shape = RoundedCornerShape(18.dp), containerColor = colors.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            if (streamingText.isNotBlank()) {
                                Text(
                                    text = streamingText,
                                    color = colors.textPrimary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        color = colors.accentTeal,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (lang == "am") "ሚሮን እያብራራ ነው..." else "Miron is analyzing...",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(24.dp), containerColor = colors.surface)
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (input.isEmpty()) {
                            Text(
                                text = t("mini_follow_up", "Ask a follow-up about this passage..."),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (input.isNotBlank() && !isTyping) colors.accentTeal else colors.surfaceElevated
                            )
                            .bounceClick(enabled = input.isNotBlank() && !isTyping) {
                                val q = input.trim()
                                input = ""
                                messages.add(MiniMironMessage(System.currentTimeMillis(), true, q))
                                runQuery(lang, q, messages.toList())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LinkUpIcons.Send,
                            contentDescription = "Send",
                            tint = if (input.isNotBlank() && !isTyping) Color(0xFF06090B) else colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}