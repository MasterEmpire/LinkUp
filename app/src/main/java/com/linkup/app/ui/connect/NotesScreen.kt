package com.linkup.app.ui.connect

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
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
import com.linkup.app.data.BookItem
import com.linkup.app.data.ChatMessageItem
import com.linkup.app.data.ForwardPayload
import com.linkup.app.data.NoteAttachment
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.SupabaseRealtimeClient
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun parseMessageRecord(rec: JSONObject): ChatMessageItem {
    val atts = mutableListOf<NoteAttachment>()
    rec.optJSONArray("attachments")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            atts.add(
                NoteAttachment(
                    name = o.optString("name", "").ifBlank { null },
                    url = o.optString("url", "").ifBlank { null },
                    path = o.optString("path", "").ifBlank { null },
                    type = o.optString("type", "").ifBlank { null },
                    size = o.optLong("size", 0L),
                    bookId = o.optString("book_id", "").ifBlank { null },
                    bookTitle = o.optString("book_title", "").ifBlank { null },
                    courseCode = o.optString("course_code", "").ifBlank { null },
                    pageNumber = o.optInt("page_number", 1),
                    text = o.optString("text", "").ifBlank { null }
                )
            )
        }
    }
    return ChatMessageItem(
        id = rec.optString("id", ""),
        conversationId = rec.optString("conversation_id", ""),
        senderId = rec.optString("sender_id", "").ifBlank { null },
        text = rec.optString("text", "").ifBlank { null },
        attachments = atts,
        createdAt = rec.optString("created_at", "").ifBlank { null }
    )
}

@Composable
fun NotesScreen(
    currentUserId: String,
    supabase: SupabaseClient,
    storage: SessionStorage,
    realtime: SupabaseRealtimeClient,
    t: (String, String) -> String,
    onDraftChanged: () -> Unit,
    onOpenBookAtPage: (BookItem, Int) -> Unit,
    onForwardNote: (ForwardPayload) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var conversationId by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<ChatMessageItem>() }
    var loading by remember { mutableStateOf(true) }
    var initialScrolled by remember { mutableStateOf(false) }
    var hasOlder by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf(storage.getDraft("my_notes")) }

    var menuTargetId by remember { mutableStateOf<String?>(null) }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var fullscreenImageUrl by remember { mutableStateOf<String?>(null) }

    fun downloadAttachment(url: String?, name: String?) {
        if (url.isNullOrBlank()) return
        try {
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(name ?: "LinkUp Note File")
                .setDescription("Downloading from LinkUp Notes")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name ?: "linkup_file")
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            Toast.makeText(context, "Downloading ${name ?: "file"}...", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to start download.", Toast.LENGTH_SHORT).show()
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val cid = conversationId ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploading = true
            try {
                var fileName = "note_file"
                var fileSize = 0L
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }
                if (fileSize > 10 * 1024 * 1024) {
                    Toast.makeText(context, "File is too large. Please select a file under 10MB.", Toast.LENGTH_LONG).show()
                    isUploading = false
                    return@launch
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Cannot read file")
                if (bytes.size > 10 * 1024 * 1024) {
                    Toast.makeText(context, "File is too large. Max 10MB.", Toast.LENGTH_LONG).show()
                    isUploading = false
                    return@launch
                }
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9.\\-_]"), "_")
                val path = "$currentUserId/${System.currentTimeMillis()}_$safeName"

                val publicUrl = supabase.uploadUserNoteFile(path, bytes, mime).getOrThrow()
                val att = JSONObject()
                    .put("name", fileName)
                    .put("url", publicUrl)
                    .put("path", path)
                    .put("type", mime)
                    .put("size", bytes.size.toLong())
                supabase.insertMessage(cid, currentUserId, "", JSONArray().put(att))
                    .onSuccess { inserted ->
                        if (inserted != null && messages.none { it.id == inserted.id }) {
                            messages.add(inserted)
                        }
                    }
            } catch (_: Exception) {
                Toast.makeText(context, "Media upload failed. Check size (<10MB) & connection.", Toast.LENGTH_SHORT).show()
            }
            isUploading = false
        }
    }

    LaunchedEffect(currentUserId) {
        loading = true
        initialScrolled = false
        try {
            supabase.getOrCreateNotes(currentUserId).onSuccess { cid ->
                conversationId = cid
                supabase.fetchConversationMessages(cid, limit = 50).onSuccess { descList ->
                    hasOlder = descList.size == 50
                    messages.clear()
                    messages.addAll(descList.reversed())
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Failed to load notes", Toast.LENGTH_SHORT).show()
                }
                realtime.subscribeRoom(
                    conversationId = cid,
                    onInsert = { rec ->
                        val msg = parseMessageRecord(rec)
                        scope.launch {
                            if (messages.none { it.id == msg.id }) {
                                messages.add(msg)
                            }
                        }
                    },
                    onDelete = { deletedId ->
                        scope.launch { messages.removeAll { it.id == deletedId } }
                    }
                )
            }
        } finally {
            loading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { realtime.unsubscribeRoom() }
    }

    val nearTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex <= 2 }
    }

    LaunchedEffect(loading, messages.size) {
        if (!loading && !initialScrolled && messages.isNotEmpty()) {
            initialScrolled = true
            listState.scrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(nearTop, hasOlder, loading, initialScrolled) {
        val cid = conversationId ?: return@LaunchedEffect
        if (nearTop && initialScrolled && hasOlder && !loading && !loadingOlder && messages.isNotEmpty()) {
            val oldest = messages.firstOrNull { !it.id.startsWith("temp-") && !it.createdAt.isNullOrBlank() } ?: return@LaunchedEffect
            loadingOlder = true
            supabase.fetchConversationMessages(cid, limit = 50, beforeIso = oldest.createdAt)
                .onSuccess { olderDesc ->
                    hasOlder = olderDesc.size == 50
                    val existing = messages.map { it.id }.toSet()
                    val fresh = olderDesc.reversed().filter { it.id !in existing }
                    if (fresh.isNotEmpty()) {
                        messages.addAll(0, fresh)
                    }
                }
            loadingOlder = false
        }
    }

    BackHandler {
        if (fullscreenImageUrl != null) fullscreenImageUrl = null
        else onClose()
    }

    fun sendTextNote() {
        val cid = conversationId ?: return
        val txt = inputText.trim()
        if (txt.isEmpty()) return
        inputText = ""
        storage.setDraft("my_notes", "")
        onDraftChanged()

        val tempId = "temp-${System.currentTimeMillis()}"
        messages.add(
            ChatMessageItem(
                id = tempId,
                conversationId = cid,
                senderId = currentUserId,
                text = txt,
                createdAt = ""
            )
        )
        scope.launch {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
            supabase.insertMessage(cid, currentUserId, txt).onSuccess { saved ->
                if (saved != null) {
                    val idx = messages.indexOfFirst { it.id == tempId }
                    if (idx >= 0) messages[idx] = saved
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.bg.copy(alpha = 0.6f))
                        .border(1.dp, colors.border, CircleShape)
                        .bounceClick(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentTeal.copy(alpha = 0.16f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.Bookmark, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = t("my_notes", "My Notes"),
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = t("notes_cloud_clips", "Personal cloud & quick clips"),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            // Flow
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = colors.accentTeal)
                            Spacer(Modifier.height(10.dp))
                            Text(t("notes_opening", "Opening your notes..."), color = colors.textSecondary, fontSize = 13.sp)
                        }
                    }

                    messages.isEmpty() && !isUploading -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(LinkUpIcons.UploadCloud, contentDescription = null, tint = colors.textSecondary.copy(alpha = 0.5f), modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = t("my_notes_desc", "Your secure space for links, files, and thoughts."),
                                color = colors.textSecondary,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (loadingOlder) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            items(messages, key = { it.id }) { msg ->
                                NoteCardBubble(
                                    msg = msg,
                                    menuOpen = menuTargetId == msg.id,
                                    t = t,
                                    onOpenMenu = { menuTargetId = msg.id },
                                    onDismissMenu = { menuTargetId = null },
                                    onForward = {
                                        menuTargetId = null
                                        onForwardNote(
                                            ForwardPayload(
                                                text = msg.text,
                                                attachments = msg.attachments,
                                                forwardMeta = msg.forwardMeta,
                                                sourceTitle = "My Notes"
                                            )
                                        )
                                    },
                                    onCopy = {
                                        menuTargetId = null
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("LinkUp Note", msg.text.orEmpty()))
                                        Toast.makeText(context, t("common_copied", "Copied"), Toast.LENGTH_SHORT).show()
                                    },
                                    onDownload = { att ->
                                        menuTargetId = null
                                        downloadAttachment(att.url, att.name)
                                    },
                                    onDelete = {
                                        menuTargetId = null
                                        deleteConfirmId = msg.id
                                    },
                                    onImageClick = { url -> fullscreenImageUrl = url },
                                    onOpenBook = onOpenBookAtPage
                                )
                            }

                            if (isUploading) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surfaceElevated)
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(t("notes_uploading", "Uploading file..."), color = colors.textSecondary, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sleek Input Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(0.5.dp, colors.border)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(24.dp), containerColor = colors.surfaceElevated)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick(enabled = !isUploading && conversationId != null) {
                                filePicker.launch("*/*")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.Paperclip, contentDescription = "Attach", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp, max = 140.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = t("notes_placeholder", "Save a note or link..."),
                                color = colors.textSecondary,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { txt ->
                                inputText = txt
                                storage.setDraft("my_notes", txt)
                                onDraftChanged()
                            },
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp, lineHeight = 20.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val canSend = inputText.isNotBlank() && !isUploading && conversationId != null
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (canSend) colors.accentTeal else colors.accentTeal.copy(alpha = 0.25f))
                            .bounceClick(enabled = canSend) { sendTextNote() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            LinkUpIcons.ArrowUp,
                            contentDescription = "Send",
                            tint = Color(0xFF06090B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Fullscreen Image Preview
        fullscreenImageUrl?.let { url ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0000000))
                    .clickable { fullscreenImageUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xB3000000))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .bounceClick { fullscreenImageUrl = null },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.X, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    deleteConfirmId?.let { targetId ->
        SleekModalDialog(
            onDismissRequest = { deleteConfirmId = null },
            icon = LinkUpIcons.Trash2,
            iconTint = colors.liveRed,
            eyebrow = "CONFIRM",
            title = t("notes_delete_note", "Delete Note"),
            body = {
                Text(
                    text = t("notes_delete_desc", "Are you sure you want to permanently delete this note and its attachments?"),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("notes_delete_note", "Delete Note"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        deleteConfirmId = null
                        val note = messages.firstOrNull { it.id == targetId }
                        messages.removeAll { it.id == targetId }
                        scope.launch {
                            val paths = note?.attachments?.mapNotNull { it.path }.orEmpty()
                            if (paths.isNotEmpty()) supabase.deleteUserNotePaths(paths)
                            supabase.deleteMessage(targetId)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { deleteConfirmId = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCardBubble(
    msg: ChatMessageItem,
    menuOpen: Boolean,
    t: (String, String) -> String,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onDownload: (NoteAttachment) -> Unit,
    onDelete: () -> Unit,
    onImageClick: (String) -> Unit,
    onOpenBook: (BookItem, Int) -> Unit
) {
    val colors = LinkUpTheme.colors
    val fileAtt = msg.attachments.firstOrNull { !it.url.isNullOrBlank() && it.type != "book_quote" && it.type != "poll" }
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)

    Box {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .sleekCard(shape = shape, containerColor = colors.surfaceElevated)
                .combinedClickable(
                    onClick = onOpenMenu,
                    onLongClick = onOpenMenu
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            msg.forwardMeta?.let { fm ->
                Column(modifier = Modifier.padding(start = 2.dp)) {
                    Text(
                        text = t("forwarded_message", "Forwarded message").uppercase(),
                        color = colors.textSecondary,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = buildString {
                            append(fm.originalSenderName ?: "Classmate")
                            if (!fm.originalConversationTitle.isNullOrBlank()) append(" • ${fm.originalConversationTitle}")
                        },
                        color = colors.accentTeal,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!msg.text.isNullOrBlank()) {
                Text(
                    text = msg.text,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }

            msg.attachments.forEach { att ->
                when {
                    att.type == "book_quote" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = colors.bg,
                                    accentGlow = colors.accentTeal.copy(alpha = 0.7f)
                                )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t("textbook_excerpt", "TEXTBOOK EXCERPT"),
                                        color = colors.accentTeal,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = att.bookTitle ?: att.courseCode ?: t("ml_curriculum_book", "Textbook"),
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "p. ${att.pageNumber}",
                                    color = colors.accentTeal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            HorizontalDivider(color = colors.border)
                            Text(
                                text = att.text.orEmpty(),
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontFamily = FontFamily.Serif,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                            if (!att.bookId.isNullOrBlank()) {
                                HorizontalDivider(color = colors.border)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick {
                                            onOpenBook(
                                                BookItem(
                                                    id = att.bookId,
                                                    title = att.bookTitle ?: "Textbook",
                                                    courseCode = att.courseCode
                                                ),
                                                att.pageNumber
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(t("read_in_book", "Read in Book"), color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Icon(LinkUpIcons.ArrowRight, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    att.type?.startsWith("image/") == true && !att.url.isNullOrBlank() -> {
                        AsyncImage(
                            model = att.url,
                            contentDescription = att.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onImageClick(att.url) }
                        )
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sleekCard(shape = RoundedCornerShape(12.dp), containerColor = colors.bg)
                                .bounceClick { onDownload(att) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accentTeal),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(LinkUpIcons.FileText, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = att.name ?: "Attachment",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val mb = att.size.toDouble() / (1024.0 * 1024.0)
                                Text(
                                    text = String.format("%.2f MB", mb),
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            if (!msg.createdAt.isNullOrBlank()) {
                Text(
                    text = DateUtils.formatMessageTime(msg.createdAt),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            modifier = Modifier.background(colors.surfaceElevated)
        ) {
            DropdownMenuItem(
                text = { Text(t("sq_ctx_forward_note", "Forward Note"), color = colors.textPrimary) },
                leadingIcon = { Icon(LinkUpIcons.Reply, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(17.dp)) },
                onClick = onForward
            )
            if (!msg.text.isNullOrBlank()) {
                DropdownMenuItem(
                    text = { Text(t("sq_ctx_copy", "Copy Text"), color = colors.textPrimary) },
                    leadingIcon = { Icon(LinkUpIcons.Copy, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(17.dp)) },
                    onClick = onCopy
                )
            }
            if (fileAtt != null) {
                DropdownMenuItem(
                    text = { Text(t("sq_ctx_dl_file", "Download File"), color = colors.textPrimary) },
                    leadingIcon = { Icon(LinkUpIcons.Download, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(17.dp)) },
                    onClick = { onDownload(fileAtt) }
                )
            }
            DropdownMenuItem(
                text = { Text(t("notes_delete_note", "Delete Note"), color = colors.liveRed) },
                leadingIcon = { Icon(LinkUpIcons.Trash2, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(17.dp)) },
                onClick = onDelete
            )
        }
    }
}