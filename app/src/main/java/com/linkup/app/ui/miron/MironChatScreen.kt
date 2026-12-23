package com.linkup.app.ui.miron

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.MironLaunchPayload
import com.linkup.app.data.MironThread
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class MironUiMessage(
    val id: String,
    val side: String, // "user" | "miron"
    val text: String,
    val status: String? = null,
    val statusKind: String? = null, // "thinking" | "status"
    val isStreaming: Boolean = false,
    val isBroke: Boolean = false,
    val isHighTraffic: Boolean = false,
    val retryText: String? = null,
    val snapshotsJson: String? = null,
    val quizzesJson: String? = null,
    val flashcardsJson: String? = null,
    val uiCommandJson: String? = null,
    val telemetryJson: JSONObject? = null
)

private fun nowUtcIso(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date())
}

private fun sortThreads(list: List<MironThread>): List<MironThread> =
    list.sortedWith(
        compareByDescending<MironThread> { it.isPinned }
            .thenByDescending { DateUtils.parseIsoMillis(it.lastMessageAt ?: it.createdAt) ?: 0L }
    )

@Composable
fun MironChatScreen(
    userProfile: UserProfile,
    userId: String,
    launchPayload: MironLaunchPayload?,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onClearLaunchPayload: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenMathLesson: (String) -> Unit,
    onVoiceSoonToast: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var threads by remember { mutableStateOf<List<MironThread>>(emptyList()) }
    var activeThread by remember { mutableStateOf<MironThread?>(null) }
    val messages = remember { mutableStateListOf<MironUiMessage>() }

    var input by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("am") } // Default Amharic matching web app
    var isTyping by remember { mutableStateOf(false) }
    var isLoadingMessages by remember { mutableStateOf(false) }
    var isSidebarOpen by remember { mutableStateOf(false) }
    var copiedId by remember { mutableStateOf<String?>(null) }
    var activeTelemetry by remember { mutableStateOf<JSONObject?>(null) }
    var activeBoardPayload by remember { mutableStateOf<JSONObject?>(null) }
    var lastHandledPayloadKey by remember { mutableStateOf<Long?>(null) }

    val nearBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }
    }

    LaunchedEffect(userId) {
        supabase.fetchMironThreads(userId).onSuccess { list ->
            threads = sortThreads(list)
        }
    }

    fun selectThread(thread: MironThread) {
        activeThread = thread
        isLoadingMessages = true
        scope.launch {
            supabase.fetchMironMessages(thread.id, limit = 60).onSuccess { descList ->
                messages.clear()
                messages.addAll(
                    descList.reversed().map { row ->
                        MironUiMessage(
                            id = row.id,
                            side = if (row.role == "user") "user" else "miron",
                            text = row.text,
                            snapshotsJson = row.snapshots?.toString(),
                            quizzesJson = row.quizzes?.toString(),
                            flashcardsJson = row.flashcards?.toString(),
                            uiCommandJson = row.uiCommand?.toString()
                        )
                    }
                )
            }
            isLoadingMessages = false
            if (messages.isNotEmpty()) {
                listState.scrollToItem(messages.lastIndex)
            }
        }
    }

    fun deleteThread(threadId: String) {
        scope.launch {
            supabase.deleteMironThread(threadId)
            val remaining = threads.filterNot { it.id == threadId }
            threads = remaining
            if (activeThread?.id == threadId) {
                if (remaining.isNotEmpty()) selectThread(remaining.first())
                else {
                    activeThread = null
                    messages.clear()
                }
            }
        }
    }

    fun sendMessage(rawText: String) {
        val textToSend = rawText.trim()
        if (textToSend.isEmpty() || isTyping) return

        val tSendStart = SystemClock.elapsedRealtime()
        var tInvokeStart: Long? = null
        var tFirstStatus: Long? = null
        var tFirstThinking: Long? = null
        var tFirstChunk: Long? = null

        val userTempId = "temp_${System.currentTimeMillis()}"
        val mironTempId = "miron_stream_${System.currentTimeMillis()}"
        val initialStatus = if (lang == "am") "ጥያቄህን እያየሁ ነው..." else "Miron is thinking..."

        val historySnapshot = messages.takeLast(10).map { it.side to it.text }

        messages.add(MironUiMessage(id = userTempId, side = "user", text = textToSend))
        messages.add(
            MironUiMessage(
                id = mironTempId,
                side = "miron",
                text = "",
                status = initialStatus,
                statusKind = "thinking",
                isStreaming = true
            )
        )
        isTyping = true

        scope.launch {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))

            var currentThread = activeThread
            if (currentThread == null) {
                val cleanBase = textToSend
                    .replace(Regex("""^\[(?:Textbook Inquiry|Book Quote|Quiz Submission):?\s*([^|\]]+).*?]""", RegexOption.IGNORE_CASE), "$1")
                    .replace(Regex("""^\[[^\]]+]\s*"""), "")
                    .trim()
                val title = if (cleanBase.length > 38) "${cleanBase.take(38).trim()}..." else cleanBase.ifBlank { "Study Session" }
                supabase.createMironThread(userId = userId, title = title).onSuccess { created ->
                    currentThread = created
                    activeThread = created
                    threads = sortThreads(listOf(created) + threads)
                }
            } else {
                val nowIso = nowUtcIso()
                val cid = currentThread!!.id
                threads = sortThreads(threads.map { if (it.id == cid) it.copy(lastMessageAt = nowIso) else it })
                launch { supabase.touchMironThread(cid, nowIso) }
            }

            val threadId = currentThread?.id
            var savedUserMsgId = userTempId
            if (!threadId.isNullOrBlank()) {
                launch {
                    val userPayload = JSONObject()
                        .put("thread_id", threadId)
                        .put("user_id", userId)
                        .put("role", "user")
                        .put("text", textToSend)
                    supabase.insertMironMessage(userPayload).onSuccess { saved ->
                        savedUserMsgId = saved.id
                        val idx = messages.indexOfFirst { it.id == userTempId }
                        if (idx >= 0) messages[idx] = messages[idx].copy(id = saved.id)
                    }
                }
            }

            val historyArr = JSONArray().apply {
                historySnapshot.forEach { (side, txt) ->
                    put(JSONObject().put("side", side).put("text", txt))
                }
            }
            val requestPayload = JSONObject()
                .put("prompt", textToSend)
                .put("history", historyArr)
                .put("context", currentThread?.contextPassage ?: JSONObject.NULL)
                .put("lang", lang)
                .put("sex", userProfile.sex ?: JSONObject.NULL)
                .put("name", userProfile.fullName ?: JSONObject.NULL)
                .put("thread_id", threadId ?: JSONObject.NULL)

            val buf = StringBuilder()
            tInvokeStart = SystemClock.elapsedRealtime()

            supabase.streamMironChat(
                payload = requestPayload,
                onStatus = { statusMsg, kind, stage ->
                    val now = SystemClock.elapsedRealtime()
                    if (tFirstStatus == null) tFirstStatus = now
                    val isRealThinking = stage == "thinking" ||
                        (stage.isBlank() && Regex("""thinking|reasoning|በጥልቀት|እያሰብ|እያሰበ""", RegexOption.IGNORE_CASE).containsMatchIn(statusMsg))
                    if (tFirstThinking == null && isRealThinking) tFirstThinking = now
                    val isThinkUi = kind == "thinking" || isRealThinking
                    scope.launch {
                        val idx = messages.indexOfFirst { it.id == mironTempId }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(
                                status = statusMsg,
                                statusKind = if (isThinkUi) "thinking" else "status"
                            )
                        }
                    }
                },
                onChunk = { delta ->
                    if (tFirstChunk == null) tFirstChunk = SystemClock.elapsedRealtime()
                    buf.append(delta)
                    val snapshot = buf.toString()
                    scope.launch {
                        val idx = messages.indexOfFirst { it.id == mironTempId }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(
                                text = snapshot,
                                status = null,
                                statusKind = null,
                                isStreaming = true
                            )
                        }
                        if (nearBottom && messages.isNotEmpty()) {
                            listState.scrollToItem(messages.lastIndex)
                        }
                    }
                },
                onDone = { doneEvt ->
                    val finalText = buf.toString()
                    val tDone = SystemClock.elapsedRealtime()
                    val firstAny = listOfNotNull(tFirstThinking, tFirstChunk).minOrNull()
                    val serverTel = doneEvt.optJSONObject("telemetry")
                    val mergedTel = JSONObject()
                        .put("provider_used", serverTel?.optString("provider_used", "unknown") ?: "unknown")
                        .put("fallback_reason", serverTel?.opt("fallback_reason") ?: JSONObject.NULL)
                        .put(
                            "client",
                            JSONObject()
                                .put("pre_invoke_ms", tInvokeStart?.let { it - tSendStart } ?: JSONObject.NULL)
                                .put("first_status_ms", tFirstStatus?.let { it - tSendStart } ?: JSONObject.NULL)
                                .put("first_thinking_ms", tFirstThinking?.let { it - tSendStart } ?: JSONObject.NULL)
                                .put("first_chunk_ms", tFirstChunk?.let { it - tSendStart } ?: JSONObject.NULL)
                                .put("first_any_token_ms", firstAny?.let { it - tSendStart } ?: JSONObject.NULL)
                                .put("total_ms", tDone - tSendStart)
                        )
                        .put("edge", serverTel?.optJSONObject("edge_ms") ?: JSONObject.NULL)
                        .put("phone", serverTel?.optJSONObject("phone") ?: JSONObject.NULL)

                    val snapshotsArr = doneEvt.optJSONArray("snapshots")
                    val quizzesArr = doneEvt.optJSONArray("quizzes")
                    val rawFlashcardsArr = doneEvt.optJSONArray("flashcards")
                    val uiCmdObj = doneEvt.optJSONObject("ui_command")

                    scope.launch {
                        var finalFlashcardsArr = rawFlashcardsArr
                        if (rawFlashcardsArr != null && rawFlashcardsArr.length() > 0) {
                            supabase.saveMironFlashcards(rawFlashcardsArr).onSuccess { savedCards ->
                                if (savedCards.length() > 0) finalFlashcardsArr = savedCards
                            }
                        }

                        var persistedId = "miron_${System.currentTimeMillis()}"
                        if (!threadId.isNullOrBlank()) {
                            val saveObj = JSONObject()
                                .put("thread_id", threadId)
                                .put("user_id", userId)
                                .put("role", "miron")
                                .put("text", finalText)
                                .put("thought_process", JSONObject.NULL)
                                .put("snapshots", snapshotsArr ?: JSONObject.NULL)
                                .put("quizzes", quizzesArr ?: JSONObject.NULL)
                                .put("flashcards", finalFlashcardsArr ?: JSONObject.NULL)
                                .put("ui_command", uiCmdObj ?: JSONObject.NULL)
                            supabase.insertMironMessage(saveObj).onSuccess { saved ->
                                persistedId = saved.id
                            }
                        }

                        val idx = messages.indexOfFirst { it.id == mironTempId }
                        if (idx >= 0) {
                            messages[idx] = MironUiMessage(
                                id = persistedId,
                                side = "miron",
                                text = finalText,
                                isStreaming = false,
                                status = null,
                                statusKind = null,
                                snapshotsJson = snapshotsArr?.toString(),
                                quizzesJson = quizzesArr?.toString(),
                                flashcardsJson = finalFlashcardsArr?.toString(),
                                uiCommandJson = uiCmdObj?.toString(),
                                telemetryJson = mergedTel
                            )
                        }
                        val uIdx = messages.indexOfFirst { it.id == userTempId }
                        if (uIdx >= 0 && savedUserMsgId != userTempId) {
                            messages[uIdx] = messages[uIdx].copy(id = savedUserMsgId)
                        }

                        if (uiCmdObj != null) {
                            val action = uiCmdObj.optString("action", "")
                            if (action == "draw_flow" || action == "draw") {
                                activeBoardPayload = uiCmdObj
                            } else if (action == "open_math_lesson") {
                                uiCmdObj.optJSONObject("lesson")?.let { lesson ->
                                    onOpenMathLesson(lesson.toString())
                                }
                            }
                        }
                        isTyping = false
                    }
                },
                onError = { code, rawMsg ->
                    val lower = rawMsg.lowercase(Locale.US)
                    val isBroke = code == 402 ||
                        lower.contains("402") ||
                        lower.contains("insufficient_credits") ||
                        lower.contains("insufficient linkup credits") ||
                        lower.contains("out of linkup credits")
                    val is503 = code == 503 ||
                        lower.contains("503") ||
                        lower.contains("model_unavailable") ||
                        lower.contains("unavailable") ||
                        lower.contains("high traffic") ||
                        lower.contains("overloaded") ||
                        lower.contains("capacity")

                    scope.launch {
                        val idx = messages.indexOfFirst { it.id == mironTempId }
                        if (idx >= 0) {
                            messages[idx] = when {
                                isBroke -> MironUiMessage(
                                    id = "broke_${System.currentTimeMillis()}",
                                    side = "miron",
                                    text = t(
                                        "miron_credits_exhausted_desc",
                                        "You've used all your LinkUp Credits for this study session. Upgrade to LinkUp Gold for unlimited 24/7 Miron AI, complete exam archives, and live audio co-hosting."
                                    ),
                                    isBroke = true
                                )
                                is503 -> MironUiMessage(
                                    id = "traffic_${System.currentTimeMillis()}",
                                    side = "miron",
                                    text = t(
                                        "miron_high_traffic_desc",
                                        "Miron is currently experiencing high traffic across campus networks and the model is momentarily unavailable."
                                    ),
                                    isHighTraffic = true,
                                    retryText = textToSend
                                )
                                else -> MironUiMessage(
                                    id = "err_${System.currentTimeMillis()}",
                                    side = "miron",
                                    text = t(
                                        "miron_error_fallback",
                                        "I apologize, but I am currently having trouble processing your request. Please try asking again in a moment."
                                    )
                                )
                            }
                        }
                        isTyping = false
                    }
                }
            )
        }
    }

    // Ingest launch payload from Home / Study / Connect
    LaunchedEffect(launchPayload?.key) {
        val lp = launchPayload ?: return@LaunchedEffect
        if (lp.key == lastHandledPayloadKey) return@LaunchedEffect
        lastHandledPayloadKey = lp.key

        val preloaded = lp.preloadedHistory
        if (!preloaded.isNullOrEmpty()) {
            val threadTitle = lp.title ?: "Passage Study"
            supabase.createMironThread(userId = userId, title = threadTitle, courseCode = lp.courseCode)
                .onSuccess { created ->
                    activeThread = created
                    threads = sortThreads(listOf(created) + threads)
                    messages.clear()
                    preloaded.forEachIndexed { idx, item ->
                        val role = if (item.side == "user") "user" else "miron"
                        messages.add(MironUiMessage(id = "handoff_${created.id}_$idx", side = role, text = item.text))
                        supabase.insertMironMessage(
                            JSONObject()
                                .put("thread_id", created.id)
                                .put("user_id", userId)
                                .put("role", role)
                                .put("text", item.text)
                        )
                    }
                }
        } else {
            val txt = lp.text
            if (!txt.isNullOrBlank()) {
                if (lp.autoSend) sendMessage(txt)
                else input = txt
            }
        }
        onClearLaunchPayload()
    }

    BackHandler {
        when {
            activeBoardPayload != null -> activeBoardPayload = null
            activeTelemetry != null -> activeTelemetry = null
            isSidebarOpen -> isSidebarOpen = false
            else -> onClose()
        }
    }

    val visibleMessages = remember(messages.toList()) {
        messages.filter { !it.text.startsWith("[Quiz Submission:") }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) {
        // Subtle Ambient Aurora Backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(colors.accentTeal.copy(alpha = if (colors.isDark) 0.10f else 0.06f), Color.Transparent),
                        radius = 1000f
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg.copy(alpha = 0.9f))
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
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { isSidebarOpen = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border, CircleShape)
                    ) {
                        Icon(LinkUpIcons.List, contentDescription = "History", tint = colors.accentTeal, modifier = Modifier.size(17.dp))
                    }
                    AsyncImage(
                        model = LinkUpConfig.MIRON_AVATAR_URL,
                        contentDescription = "Miron",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.accentTeal, CircleShape)
                    )
                    Text(
                        text = activeThread?.title?.let { cleanMironThreadTitle(it) } ?: "Miron",
                        color = colors.textPrimary,
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Language Toggle (AM / EN)
                    val isAm = lang == "am"
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (isAm) Color(0x20F1C40F) else colors.accentTeal.copy(alpha = 0.14f))
                            .border(
                                1.dp,
                                if (isAm) Color(0x73F1C40F) else colors.accentTeal.copy(alpha = 0.5f),
                                RoundedCornerShape(99.dp)
                            )
                            .bounceClick(enabled = !isTyping) { lang = if (isAm) "en" else "am" }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(if (isAm) "🇪🇹" else "🇬🇧", fontSize = 12.sp)
                        Text(
                            text = if (isAm) "አማርኛ" else "EN",
                            color = if (isAm) Color(0xFFF1C40F) else colors.accentTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Live Voice BETA button
                    Box(modifier = Modifier.size(38.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(listOf(colors.accentTeal, Color(0xFF0D9488)))
                                )
                                .bounceClick(onClick = onVoiceSoonToast),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Mic, contentDescription = "Live Voice", tint = Color(0xFF06090B), modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 3.dp, y = (-3).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFF59E0B))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        ) {
                            Text("BETA", color = Color(0xFF0C0805), fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            // Main Chat Stream Viewport
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoadingMessages -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.accentTeal)
                        }
                    }
                    visibleMessages.isEmpty() -> {
                        MironWelcomeState(
                            title = t("miron_welcome_title", "How can I help you with your courses?"),
                            subtitle = t("miron_welcome_subtitle", "Ask Miron about formulas, textbook concepts, or assignments.")
                        )
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(visibleMessages, key = { it.id }) { m ->
                                MironMessageBubble(
                                    msg = m,
                                    isCopied = copiedId == m.id,
                                    t = t,
                                    onCopy = {
                                        val clean = cleanMironForCopy(m.text)
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Miron Message", clean))
                                        copiedId = m.id
                                        Toast.makeText(context, t("common_copied", "Copied"), Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            delay(2000)
                                            if (copiedId == m.id) copiedId = null
                                        }
                                    },
                                    supabase = supabase,
                                    onOpenPremium = onOpenPremium,
                                    onRetry = { retry -> sendMessage(retry) },
                                    onOpenTelemetry = { tel -> activeTelemetry = tel },
                                    onOpenBoard = { payload -> activeBoardPayload = payload },
                                    onOpenMathLesson = onOpenMathLesson,
                                    onSubmitQuizToMiron = { quizPrompt -> sendMessage(quizPrompt) }
                                )
                            }
                        }
                    }
                }
            }

            // Floating Capsule Input Dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, colors.bg.copy(alpha = 0.94f), colors.bg))
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(
                            shape = RoundedCornerShape(26.dp),
                            containerColor = colors.surfaceElevated,
                            accentGlow = if (input.isNotBlank()) colors.accentTeal else null
                        )
                        .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp, max = 140.dp)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (input.isEmpty()) {
                            Text(
                                text = t("miron_input_placeholder", "Message Miron..."),
                                color = colors.textSecondary,
                                fontSize = 14.5.sp
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp, lineHeight = 21.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val canSend = input.isNotBlank() && !isTyping
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (canSend) colors.accentTeal else colors.accentTeal.copy(alpha = 0.25f))
                            .bounceClick(enabled = canSend) {
                                val txt = input
                                input = ""
                                sendMessage(txt)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.ArrowUp, contentDescription = "Send", tint = Color(0xFF06090B), modifier = Modifier.size(19.dp))
                    }
                }
            }
        }

        AnimatedVisibility(visible = isSidebarOpen, enter = fadeIn(), exit = fadeOut()) {
            MironThreadSidebar(
                threads = threads,
                activeThreadId = activeThread?.id,
                t = t,
                onSelectThread = ::selectThread,
                onNewThread = {
                    activeThread = null
                    messages.clear()
                    isLoadingMessages = false
                },
                onDeleteThread = ::deleteThread,
                onClose = { isSidebarOpen = false }
            )
        }
    }

    activeBoardPayload?.let { boardJson ->
        InteractiveBoardOverlay(
            payload = boardJson,
            onClose = { activeBoardPayload = null }
        )
    }
    activeTelemetry?.let { tel ->
        MironTelemetryDialog(
            telemetryJson = tel,
            onDismiss = { activeTelemetry = null }
        )
    }
}

@Composable
private fun MironWelcomeState(title: String, subtitle: String) {
    val colors = LinkUpTheme.colors
    val infinite = rememberInfiniteTransition(label = "mironWelcome")
    val bob by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
        label = "bob"
    )
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .offset(y = bob.dp)
                .size(68.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(colors.accentTeal, Color(0xFF0D9488)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontFamily = FontFamily.Serif,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = 30.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun MironMessageBubble(
    msg: MironUiMessage,
    isCopied: Boolean,
    t: (String, String) -> String,
    supabase: SupabaseClient,
    onCopy: () -> Unit,
    onOpenPremium: () -> Unit,
    onRetry: (String) -> Unit,
    onOpenTelemetry: (JSONObject) -> Unit,
    onOpenBoard: (JSONObject) -> Unit,
    onOpenMathLesson: (String) -> Unit,
    onSubmitQuizToMiron: (String) -> Unit
) {
    val colors = LinkUpTheme.colors

    if (msg.side == "user") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                    .background(colors.accentTeal)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = msg.text,
                    color = Color(0xFF06090B),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 21.sp
                )
            }
        }
        return
    }

    if (msg.isBroke) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF231605), Color(0xFF140E08)))
                )
                .border(1.dp, Color(0x66F1C40F), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x33F1C40F))
                        .border(1.dp, Color(0xFFF1C40F), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.Crown, contentDescription = null, tint = Color(0xFFF1C40F), modifier = Modifier.size(16.dp))
                }
                Text(
                    text = t("miron_credits_exhausted_title", "LinkUp Credits Exhausted").uppercase(),
                    color = Color(0xFFF1C40F),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            Text(msg.text, color = Color(0xFFE5E5EB), fontSize = 13.5.sp, lineHeight = 20.sp)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFF3A8), Color(0xFFF1C40F), Color(0xFFB78A08))))
                    .bounceClick(onClick = onOpenPremium)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(LinkUpIcons.Crown, contentDescription = null, tint = Color(0xFF0C0805), modifier = Modifier.size(15.dp))
                Text(t("miron_upgrade_gold", "Upgrade to LinkUp Gold"), color = Color(0xFF0C0805), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Icon(LinkUpIcons.ArrowRight, contentDescription = null, tint = Color(0xFF0C0805), modifier = Modifier.size(14.dp))
            }
        }
        return
    }

    if (msg.isHighTraffic) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E140A), Color(0xFF140F0C))))
                .border(1.dp, Color(0x66FFAB40), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x33FFAB40))
                        .border(1.dp, Color(0xFFFFAB40), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.AlertTriangle, contentDescription = null, tint = Color(0xFFFFAB40), modifier = Modifier.size(16.dp))
                }
                Text(
                    text = t("miron_high_traffic_title", "High Traffic Alert (503)").uppercase(),
                    color = Color(0xFFFFAB40),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            Text(msg.text, color = Color(0xFFE5E5EB), fontSize = 13.5.sp, lineHeight = 20.sp)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFD180), Color(0xFFFFAB40))))
                    .bounceClick(enabled = !msg.retryText.isNullOrBlank()) { msg.retryText?.let(onRetry) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(LinkUpIcons.RotateCw, contentDescription = null, tint = Color(0xFF0C0805), modifier = Modifier.size(14.dp))
                Text(t("miron_retry_req", "Retry Request"), color = Color(0xFF0C0805), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    // Standard Miron Editorial Message
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!msg.status.isNullOrBlank()) {
            if (msg.statusKind == "thinking") {
                MironThinkingPill(text = msg.status)
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.accentTeal.copy(alpha = 0.1f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                    Text(msg.status, color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        var flashcardRendered = false
        if (msg.text.isNotBlank()) {
            val tagRegex = Regex("""(\[SNAPSHOT_\d+]|\[QUIZ_\d+]|\[BOARD_[a-zA-Z0-9_\-]+]|\[FLASHCARD_\d+])""")
            val parts = msg.text.split(tagRegex)
            val tags = tagRegex.findAll(msg.text).map { it.value }.toList()

            parts.forEachIndexed { idx, chunk ->
                if (chunk.isNotBlank()) {
                    MironRichChunk(
                        markdown = chunk.trim(),
                        isStreaming = msg.isStreaming
                    )
                }
                if (idx < tags.size) {
                    val tag = tags[idx]
                    when {
                        tag.startsWith("[BOARD_") -> {
                            val boardId = tag.removePrefix("[BOARD_").removeSuffix("]")
                            InlineBoardTriggerButton(
                                boardId = boardId,
                                supabase = supabase,
                                t = t,
                                onOpenBoard = onOpenBoard
                            )
                        }
                        tag.startsWith("[QUIZ_") -> {
                            val qId = tag.removePrefix("[QUIZ_").removeSuffix("]").toIntOrNull()
                            val quizData = qId?.let { parseInlineQuizById(msg.quizzesJson, it) }
                            if (quizData != null) {
                                MironInlineQuiz(
                                    quiz = quizData,
                                    supabase = supabase,
                                    t = t,
                                    onSubmitToMiron = onSubmitQuizToMiron
                                )
                            }
                        }
                        tag.startsWith("[FLASHCARD_") -> {
                            if (!flashcardRendered && !msg.flashcardsJson.isNullOrBlank()) {
                                flashcardRendered = true
                                MironInlineFlashcards(
                                    flashcardsJson = msg.flashcardsJson,
                                    supabase = supabase,
                                    t = t
                                )
                            }
                        }
                        tag.startsWith("[SNAPSHOT_") -> {
                            val sId = tag.removePrefix("[SNAPSHOT_").removeSuffix("]").toIntOrNull()
                            val snapData = sId?.let { parseInlineSnapshotById(msg.snapshotsJson, it) }
                            if (snapData != null) {
                                MironInlineSnapshot(snapshot = snapData)
                            }
                        }
                    }
                }
            }
        }

        if (!flashcardRendered && !msg.isStreaming && !msg.flashcardsJson.isNullOrBlank()) {
            MironInlineFlashcards(
                flashcardsJson = msg.flashcardsJson,
                supabase = supabase,
                t = t
            )
        }

        if (!msg.isStreaming && !msg.uiCommandJson.isNullOrBlank()) {
            val mathLesson = remember(msg.uiCommandJson) {
                try {
                    val cmd = JSONObject(msg.uiCommandJson)
                    if (cmd.optString("action", "") == "open_math_lesson") cmd.optJSONObject("lesson") else null
                } catch (_: Exception) {
                    null
                }
            }
            mathLesson?.let { lesson ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentTeal.copy(alpha = 0.14f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .bounceClick { onOpenMathLesson(lesson.toString()) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(LinkUpIcons.Calculator, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                    Text(
                        text = lesson.optString("title", "Open Step-by-Step Board"),
                        color = colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(LinkUpIcons.ExternalLink, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                }
            }
        }

        if (msg.isStreaming) {
            val blink by rememberInfiniteTransition(label = "cursor").animateFloat(
                initialValue = 1f,
                targetValue = 0.1f,
                animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                label = "cursorAlpha"
            )
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(16.dp)
                    .alpha(blink)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.accentTeal)
            )
        }

        if (!msg.isStreaming && msg.text.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isCopied) colors.accentTeal.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (isCopied) LinkUpIcons.Check else LinkUpIcons.Copy,
                        contentDescription = "Copy",
                        tint = if (isCopied) colors.accentTeal else colors.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        if (isCopied) t("common_copied", "Copied") else t("common_copy", "Copy"),
                        color = if (isCopied) colors.accentTeal else colors.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                msg.telemetryJson?.let { tel ->
                    val clientObj = tel.optJSONObject("client")
                    val ttftMs = when {
                        clientObj != null && !clientObj.isNull("first_chunk_ms") -> clientObj.optLong("first_chunk_ms")
                        clientObj != null && !clientObj.isNull("first_any_token_ms") -> clientObj.optLong("first_any_token_ms")
                        else -> null
                    }
                    val label = ttftMs?.let { "${String.format(Locale.US, "%.2f", it / 1000.0)}s TTFT" } ?: "Telemetry"
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.accentTeal.copy(alpha = 0.08f))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.28f), RoundedCornerShape(7.dp))
                            .clickable { onOpenTelemetry(tel) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(LinkUpIcons.Clock, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(12.dp))
                        Text(label, color = colors.accentTeal, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MironThinkingPill(text: String) {
    val colors = LinkUpTheme.colors
    val infinite = rememberInfiniteTransition(label = "think")
    val orbScale by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "orb"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (colors.isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
            .border(1.dp, colors.border, RoundedCornerShape(99.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .scale(orbScale)
                .clip(CircleShape)
                .background(colors.accentTeal)
        )
        Text(
            text = text,
            color = colors.textPrimary.copy(alpha = 0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}