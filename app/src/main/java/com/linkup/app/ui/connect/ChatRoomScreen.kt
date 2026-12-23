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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.GoldBadge
import com.linkup.app.ui.components.GoldBadgeSize
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.ActiveChatTarget
import com.linkup.app.data.BookItem
import com.linkup.app.data.ChatMemberUi
import com.linkup.app.data.ChatMessageItem
import com.linkup.app.data.ForwardPayload
import com.linkup.app.data.NoteAttachment
import com.linkup.app.data.NoteForwardMeta
import com.linkup.app.data.PollData
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.SupabaseRealtimeClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private fun parseRoomMsgJson(rec: JSONObject, json: kotlinx.serialization.json.Json): ChatMessageItem? {
    return try {
        json.decodeFromString<ChatMessageItem>(rec.toString()).copy(status = "sent")
    } catch (_: Exception) {
        null
    }
}

private fun formatLastSeenText(iso: String?, t: (String, String) -> String): String {
    val ms = DateUtils.parseIsoMillis(iso) ?: return t("connect_offline", "Offline")
    val diffMins = ((System.currentTimeMillis() - ms) / 60_000L).toInt()
    val diffHrs = diffMins / 60
    return when {
        diffMins < 1 -> t("connect_last_seen_now", "last seen just now")
        diffMins < 60 -> t("connect_last_seen_mins", "last seen {m}m ago").replace("{m}", "$diffMins")
        diffHrs < 24 -> t("connect_last_seen_hours", "last seen {h}h ago").replace("{h}", "$diffHrs")
        else -> t("connect_last_seen_date", "last seen {date}").replace("{date}", DateUtils.formatMessageTime(iso))
    }
}

@Composable
fun ChatRoomScreen(
    target: ActiveChatTarget,
    currentUser: UserProfile,
    onlineUsers: Set<String>,
    presenceSynced: Boolean,
    supabase: SupabaseClient,
    storage: SessionStorage,
    realtime: SupabaseRealtimeClient,
    t: (String, String) -> String,
    onDraftChanged: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenBook: (BookItem, Int) -> Unit,
    onForward: (ForwardPayload) -> Unit,
    onJoinedGroup: (String) -> Unit,
    onProfileClassUpdated: (String?) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isGroup = target.type == "group"
    var activeConvId by remember(target.key) { mutableStateOf(target.conversationId) }
    var groupTitle by remember(target.key) { mutableStateOf(target.title) }
    var groupAvatar by remember(target.key) { mutableStateOf(target.avatarUrl) }
    var groupMetadata by remember(target.key) { mutableStateOf(target.metadata) }
    var isPreview by remember(target.key) { mutableStateOf(target.isPreview) }

    val messages = remember(target.key) { mutableStateListOf<ChatMessageItem>() }
    val members = remember(target.key) { mutableStateMapOf<String, ChatMemberUi>() }
    var myRole by remember(target.key) { mutableStateOf<String?>("member") }
    var myMutedUntil by remember(target.key) { mutableStateOf<String?>(null) }
    var otherReadAt by remember(target.key) { mutableStateOf<String?>(null) }
    var peerPro by remember(target.key) { mutableStateOf(false) }

    var loading by remember(target.key) { mutableStateOf(activeConvId != null) }
    var initialScrolled by remember(target.key) { mutableStateOf(false) }
    var hasOlder by remember(target.key) { mutableStateOf(false) }
    var loadingOlder by remember(target.key) { mutableStateOf(false) }
    var kickedNotice by remember(target.key) { mutableStateOf(false) }

    val draftKey = activeConvId ?: target.otherUserId?.let { "dm_$it" } ?: target.key
    var input by remember(draftKey) { mutableStateOf(storage.getDraft(draftKey)) }
    val pendingAttachments = remember(target.key) { mutableStateListOf<PendingLocalAttachment>() }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableIntStateOf(0) }
    var editingMsg by remember { mutableStateOf<ChatMessageItem?>(null) }
    var replyingTo by remember { mutableStateOf<ChatMessageItem?>(null) }
    var showPollComposer by remember { mutableStateOf(false) }
    var editingPollMsg by remember { mutableStateOf<ChatMessageItem?>(null) }

    var isSearchActive by remember { mutableStateOf(false) }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }
    var typingUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var fullscreenGallery by remember { mutableStateOf<Pair<List<NoteAttachment>, Int>?>(null) }
    var deleteConfirm by remember { mutableStateOf<Pair<ChatMessageItem, Boolean>?>(null) } // msg to isStopPoll
    var bulkDownloadConfirm by remember { mutableStateOf<List<NoteAttachment>?>(null) }
    var isGroupInfoOpen by remember { mutableStateOf(false) }
    var autoTriggerLinkFlow by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }

    fun downloadFile(att: NoteAttachment) {
        val url = att.url ?: return
        try {
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(att.name ?: "LinkUp File")
                .setDescription("Downloading from LinkUp")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, att.name ?: "linkup_file")
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            Toast.makeText(context, "Downloading ${att.name ?: "file"}...", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(context, "Download failed.", Toast.LENGTH_SHORT).show()
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val slots = (10 - pendingAttachments.size).coerceAtLeast(0)
        if (uris.size > slots) {
            Toast.makeText(context, "Maximum 10 attachments per message.", Toast.LENGTH_SHORT).show()
        }
        uris.take(slots).forEach { uri ->
            var name = "attachment"
            var size = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst()) {
                    if (ni >= 0) name = c.getString(ni) ?: name
                    if (si >= 0) size = c.getLong(si)
                }
            }
            if (size > 10 * 1024 * 1024) {
                Toast.makeText(context, "$name exceeds 10MB limit.", Toast.LENGTH_SHORT).show()
                return@forEach
            }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            pendingAttachments.add(
                PendingLocalAttachment(
                    uri = uri,
                    name = name,
                    mimeType = mime,
                    size = size,
                    isMedia = mime.startsWith("image/") || mime.startsWith("video/")
                )
            )
        }
    }

    fun scrollToMessage(msgId: String) {
        val idx = messages.indexOfFirst { it.id == msgId }
        if (idx >= 0) {
            scope.launch {
                listState.animateScrollToItem(idx)
                highlightedMsgId = msgId
                delay(2200L)
                if (highlightedMsgId == msgId) highlightedMsgId = null
            }
        }
    }

    // Fetch DM peer pro badge
    LaunchedEffect(target.otherUserId) {
        if (!isGroup && !target.otherUserId.isNullOrBlank()) {
            supabase.fetchPublicProfile(target.otherUserId).onSuccess { prof ->
                peerPro = prof?.isPro == true
            }
        }
    }

    // Initial load + Realtime subscription
    LaunchedEffect(activeConvId) {
        val cid = activeConvId ?: run { loading = false; return@LaunchedEffect }
        loading = true
        initialScrolled = false
        try {
            supabase.fetchConversationMessages(cid, limit = 50).onSuccess { descList ->
                hasOlder = descList.size == 50
                messages.clear()
                messages.addAll(descList.reversed())
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to load messages", Toast.LENGTH_SHORT).show()
            }

            if (isGroup) {
                supabase.fetchGroupRow(cid)?.let { row ->
                    if (!row.title.isNullOrBlank()) groupTitle = row.title
                    groupAvatar = row.avatarUrl
                    groupMetadata = row.metadata
                }
                val rawMems = supabase.fetchGroupMembersRaw(cid)
                val memIds = rawMems.map { it.userId }
                val senderIds = messages.mapNotNull { it.senderId }
                val allIds = (memIds + senderIds).distinct()
                val profiles = supabase.fetchPublicProfilesBatch(allIds).associateBy { it.id }

                members.clear()
                allIds.forEach { uid ->
                    val mem = rawMems.firstOrNull { it.userId == uid }
                    val prof = profiles[uid]
                    members[uid] = ChatMemberUi(
                        userId = uid,
                        role = mem?.role,
                        isCurrentMember = mem != null,
                        name = prof?.fullName ?: "Unknown User",
                        avatar = prof?.avatarUrl.orEmpty(),
                        isPro = prof?.isPro == true,
                        mutedUntil = mem?.mutedUntil
                    )
                    if (uid == currentUser.id) {
                        myRole = mem?.role
                        myMutedUntil = mem?.mutedUntil
                        if (mem != null) isPreview = false
                    }
                }
            } else {
                otherReadAt = supabase.fetchOtherReadReceipt(cid, currentUser.id)
            }
        } finally {
            loading = false
        }
        supabase.markConversationRead(cid, currentUser.id)

        realtime.subscribeRoom(
            conversationId = cid,
            onInsert = { rec ->
                val msg = parseRoomMsgJson(rec, supabase.json) ?: return@subscribeRoom
                scope.launch {
                    if (messages.none { it.id == msg.id }) {
                        messages.add(msg)
                    }
                    supabase.markConversationRead(cid, currentUser.id)
                }
            },
            onUpdate = { rec ->
                val msg = parseRoomMsgJson(rec, supabase.json) ?: return@subscribeRoom
                scope.launch {
                    val idx = messages.indexOfFirst { it.id == msg.id }
                    if (idx >= 0) messages[idx] = msg
                }
            },
            onDelete = { delId ->
                scope.launch { messages.removeAll { it.id == delId } }
            },
            onTypingChanged = { typers ->
                scope.launch { typingUserIds = typers }
            },
            onMemberChanged = { evType, rec ->
                val uid = rec.optString("user_id", "")
                if (uid.isBlank()) return@subscribeRoom
                scope.launch {
                    when (evType) {
                        "INSERT" -> {
                            val role = rec.optString("role", "member")
                            val prof = supabase.fetchPublicProfile(uid).getOrNull()
                            members[uid] = ChatMemberUi(
                                userId = uid,
                                role = role,
                                isCurrentMember = true,
                                name = prof?.fullName ?: "Member",
                                avatar = prof?.avatarUrl.orEmpty(),
                                isPro = prof?.isPro == true
                            )
                        }
                        "UPDATE" -> {
                            if (uid == currentUser.id) {
                                myMutedUntil = rec.optString("muted_until", "").ifBlank { null }
                                myRole = rec.optString("role", "member")
                            } else {
                                otherReadAt = rec.optString("last_read_at", "").ifBlank { otherReadAt }
                                members[uid]?.let { cur ->
                                    members[uid] = cur.copy(role = rec.optString("role", cur.role))
                                }
                            }
                        }
                        "DELETE" -> {
                            if (uid == currentUser.id) kickedNotice = true
                            else members.remove(uid)
                        }
                    }
                }
            },
            onConvUpdated = { rec ->
                scope.launch {
                    supabase.fetchGroupRow(cid)?.let { row ->
                        if (!row.title.isNullOrBlank()) groupTitle = row.title
                        groupAvatar = row.avatarUrl
                        groupMetadata = row.metadata
                    }
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            realtime.sendRoomTyping(false)
            realtime.unsubscribeRoom()
        }
    }

    LaunchedEffect(loading, messages.size) {
        if (!loading && !initialScrolled && messages.isNotEmpty()) {
            initialScrolled = true
            val idx = target.targetMessageId?.let { tid -> messages.indexOfFirst { it.id == tid }.takeIf { it >= 0 } }
                ?: messages.lastIndex
            listState.scrollToItem(idx)
        }
    }

    val nearTop by remember { derivedStateOf { listState.firstVisibleItemIndex <= 2 } }
    LaunchedEffect(nearTop, hasOlder, loading, initialScrolled) {
        val cid = activeConvId ?: return@LaunchedEffect
        if (nearTop && initialScrolled && hasOlder && !loading && !loadingOlder && messages.isNotEmpty()) {
            val oldest = messages.firstOrNull { !it.id.startsWith("temp-") && !it.createdAt.isNullOrBlank() } ?: return@LaunchedEffect
            loadingOlder = true
            supabase.fetchConversationMessages(cid, limit = 50, beforeIso = oldest.createdAt).onSuccess { olderDesc ->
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
        when {
            fullscreenGallery != null -> fullscreenGallery = null
            isGroupInfoOpen -> isGroupInfoOpen = false
            isSearchActive -> isSearchActive = false
            else -> onClose()
        }
    }

    fun sendMessage(overridePoll: PollData? = null, overrideText: String? = null) {
        val textToSend = overrideText ?: input
        if (overridePoll == null && textToSend.isBlank() && pendingAttachments.isEmpty()) return

        realtime.sendRoomTyping(false)

        scope.launch {
            var cid = activeConvId
            if (cid == null) {
                val peerId = target.otherUserId ?: return@launch
                cid = supabase.createDirectMessage(peerId).getOrElse {
                    Toast.makeText(context, "Could not start conversation.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                activeConvId = cid
            }

            // Editing existing message or poll
            val editTarget = editingMsg ?: editingPollMsg
            if (editTarget != null) {
                if (overridePoll != null) {
                    val attJson = JSONArray().put(
                        JSONObject().put("type", "poll").put("poll_data", pollToJson(overridePoll))
                    )
                    supabase.updateMessage(editTarget.id, JSONObject().put("attachments", attJson))
                    val idx = messages.indexOfFirst { it.id == editTarget.id }
                    if (idx >= 0) {
                        messages[idx] = messages[idx].copy(attachments = listOf(NoteAttachment(type = "poll", pollData = overridePoll)))
                    }
                    editingPollMsg = null
                } else {
                    val cleanTxt = textToSend.trim()
                    supabase.updateMessage(editTarget.id, JSONObject().put("text", cleanTxt).put("is_edited", true))
                    val idx = messages.indexOfFirst { it.id == editTarget.id }
                    if (idx >= 0) messages[idx] = messages[idx].copy(text = cleanTxt, isEdited = true)
                    editingMsg = null
                    input = ""
                }
                return@launch
            }

            if (overridePoll == null) {
                storage.setDraft(draftKey, "")
                target.otherUserId?.let { storage.setDraft("dm_$it", "") }
                onDraftChanged()
                input = ""
            }
            val filesToUpload = if (overridePoll == null) pendingAttachments.toList() else emptyList()
            if (overridePoll == null) pendingAttachments.clear()

            val replyId = replyingTo?.id
            replyingTo = null

            val tempId = "temp-${System.currentTimeMillis()}"
            val optimisticAtts = when {
                overridePoll != null -> listOf(NoteAttachment(type = "poll", pollData = overridePoll))
                else -> filesToUpload.map { NoteAttachment(name = it.name, type = it.mimeType, url = it.uri.toString(), size = it.size) }
            }
            messages.add(
                ChatMessageItem(
                    id = tempId,
                    conversationId = cid,
                    senderId = currentUser.id,
                    text = if (overridePoll != null) "" else textToSend.trim(),
                    replyToId = replyId,
                    attachments = optimisticAtts,
                    status = "pending"
                )
            )
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))

            val attsArray = JSONArray()
            if (overridePoll != null) {
                attsArray.put(JSONObject().put("type", "poll").put("poll_data", pollToJson(overridePoll)))
            } else if (filesToUpload.isNotEmpty()) {
                isUploading = true
                uploadProgress = 0
                filesToUpload.forEachIndexed { idx, file ->
                    try {
                        val bytes = context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
                        if (bytes != null) {
                            val safeName = file.name.replace(Regex("[^a-zA-Z0-9.\\-_]"), "_")
                            val prefix = if (isGroup) "groups/$cid" else cid
                            val path = "$prefix/${currentUser.id}/${System.currentTimeMillis()}_$safeName"
                            val url = supabase.uploadStorageObject("chat_media", path, bytes, file.mimeType).getOrNull()
                            if (url != null) {
                                attsArray.put(
                                    JSONObject()
                                        .put("name", file.name)
                                        .put("url", url)
                                        .put("path", path)
                                        .put("type", file.mimeType)
                                        .put("size", bytes.size.toLong())
                                )
                            }
                        }
                    } catch (_: Exception) {
                    }
                    uploadProgress = (((idx + 1).toFloat() / filesToUpload.size.toFloat()) * 100f).roundToInt()
                }
                isUploading = false
                if (attsArray.length() == 0 && textToSend.isBlank()) {
                    messages.removeAll { it.id == tempId }
                    Toast.makeText(context, "Attachment upload failed.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
            }

            // Insert message with reply_to_id support
            val msgPayloadText = if (overridePoll != null) "" else textToSend.trim()
            val result = supabase.insertMessage(
                conversationId = cid,
                senderId = currentUser.id,
                text = msgPayloadText,
                attachments = attsArray,
                replyToId = replyId
            )
            result.onSuccess { saved ->
                if (saved != null) {
                    val idx = messages.indexOfFirst { it.id == tempId }
                    if (idx >= 0) messages[idx] = saved.copy(status = "sent")
                }
            }.onFailure { err ->
                val idx = messages.indexOfFirst { it.id == tempId }
                if (idx >= 0) messages[idx] = messages[idx].copy(status = "failed")
                Toast.makeText(context, err.message ?: "Delivery error", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val focusVal = groupMetadata?.get("focus")?.jsonPrimitive?.contentOrNull
    val isClass = isGroup && focusVal == "Class"
    val membersCanPost = groupMetadata?.get("members_can_post")?.jsonPrimitive?.booleanOrNull ?: true
    val membersCanPoll = groupMetadata?.get("members_can_poll")?.jsonPrimitive?.booleanOrNull ?: true
    val isPrivateGroup = groupMetadata?.get("privacy")?.jsonPrimitive?.contentOrNull == "private"
    val isMember = members[currentUser.id]?.isCurrentMember == true
    val canPost = !isGroup || (isMember && (myRole == "owner" || myRole == "admin" || membersCanPost))

    val muteMs = DateUtils.parseIsoMillis(myMutedUntil)
    val isMuted = muteMs != null && muteMs > System.currentTimeMillis()
    val restrictedNotice = when {
        !isGroup -> null
        isMuted -> "You are restricted from posting in this group."
        !loading && !canPost -> t("connect_admins_only_posting", "Only admins can send messages right now.")
        else -> null
    }

    val pinnedObj = groupMetadata?.get("pinned_message") as? JsonObject
    val pinnedId = pinnedObj?.get("id")?.jsonPrimitive?.contentOrNull
    val pinnedText = pinnedObj?.get("text")?.jsonPrimitive?.contentOrNull
    val pinnedSender = pinnedObj?.get("sender_name")?.jsonPrimitive?.contentOrNull

    val isOtherOnline = !isGroup && !target.otherUserId.isNullOrBlank() && target.otherUserId in onlineUsers
    val isOtherTyping = !isGroup && !target.otherUserId.isNullOrBlank() && target.otherUserId in typingUserIds
    val isOtherDeleted = !isGroup && target.otherUserId.isNullOrBlank()
    val headerTitle = if (isGroup) groupTitle else if (isOtherDeleted) "Deleted Account" else target.title

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSearchActive) {
                ChatSearchHeaderAndSheet(
                    messages = messages,
                    resolveSenderName = { uid ->
                        if (uid == currentUser.id) "You"
                        else if (isGroup) members[uid]?.name ?: "User"
                        else headerTitle
                    },
                    t = t,
                    onJumpToMessage = ::scrollToMessage,
                    onClose = { isSearchActive = false }
                )
            } else {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(0.5.dp, colors.border)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = isGroup || !isOtherDeleted) {
                                if (isGroup) isGroupInfoOpen = true
                                else target.otherUserId?.let(onOpenUser)
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(38.dp)) {
                            if (isGroup) {
                                val shape = if (isClass) RoundedCornerShape(10.dp) else CircleShape
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(shape)
                                        .background(if (isClass) Color(0xFF1E293B) else Color(0xFF101818))
                                        .border(1.dp, colors.border, shape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!groupAvatar.isNullOrBlank()) {
                                        AsyncImage(model = groupAvatar, contentDescription = headerTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(
                                            imageVector = if (isClass) LinkUpIcons.GraduationCap else LinkUpIcons.Layers,
                                            contentDescription = null,
                                            tint = if (isClass) Color(0xFF60A5FA) else colors.accentTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 2.dp, y = 2.dp)
                                        .size(15.dp)
                                        .clip(if (isClass) RoundedCornerShape(4.dp) else CircleShape)
                                        .background(if (isClass) Color(0xFF2563EB) else colors.accentTeal)
                                        .border(1.dp, colors.surface, if (isClass) RoundedCornerShape(4.dp) else CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isClass) LinkUpIcons.GraduationCap else LinkUpIcons.Users,
                                        contentDescription = null,
                                        tint = if (isClass) Color.White else Color.Black,
                                        modifier = Modifier.size(9.dp)
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = target.avatarUrl?.takeIf { it.isNotBlank() && !isOtherDeleted } ?: avatarFallbackUrl(headerTitle),
                                    contentDescription = headerTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape).border(1.dp, colors.border, CircleShape)
                                )
                                if (isOtherOnline) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentTeal)
                                            .border(1.5.dp, colors.surface, CircleShape)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = headerTitle,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!isGroup && peerPro) {
                                    GoldBadge(size = GoldBadgeSize.SM)
                                }
                            }
                            if (isGroup) {
                                if (typingUserIds.isNotEmpty()) {
                                    val firstTyper = members[typingUserIds.first()]?.name?.split(" ")?.firstOrNull().orEmpty()
                                    Text(
                                        text = if (typingUserIds.size == 1) "$firstTyper is typing..." else "${typingUserIds.size} people are typing...",
                                        color = colors.accentTeal,
                                        fontSize = 11.5.sp
                                    )
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = (focusVal ?: "General").uppercase(),
                                            color = colors.accentTeal,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "• ${members.values.count { it.isCurrentMember }} members",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = when {
                                        isOtherTyping -> "${t("sq_typing", "typing")}..."
                                        isOtherOnline -> t("connect_online", "Online")
                                        else -> formatLastSeenText(target.otherUserLastSeen, t)
                                    },
                                    color = if (isOtherOnline || isOtherTyping) colors.accentTeal else colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.6f))
                            .border(1.dp, colors.border, CircleShape)
                            .bounceClick { isSearchActive = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.Search, contentDescription = "Search", tint = colors.textPrimary, modifier = Modifier.size(17.dp))
                    }

                    val showLiveBtn = isGroup && (
                        groupMetadata?.get("is_live")?.jsonPrimitive?.booleanOrNull == true ||
                            myRole == "owner" || myRole == "admin"
                        )
                    if (showLiveBtn) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .bounceClick {
                                    Toast.makeText(context, "Live Audio Stage arrives in Connect Step 3!", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Icon(LinkUpIcons.Mic, contentDescription = "Live Stage", tint = colors.accentTeal, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Unlinked Class Banner
            if (isGroup && isMember && isClass && currentUser.classId != activeConvId && !isSearchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.accentTeal.copy(alpha = 0.1f))
                        .border(0.5.dp, colors.accentTeal.copy(alpha = 0.3f))
                        .clickable {
                            autoTriggerLinkFlow = true
                            isGroupInfoOpen = true
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(3.dp).height(30.dp).background(colors.accentTeal))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("connect_unlinked_class_title", "Unlinked Class"), color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(t("connect_unlinked_class_desc", "Link this as your official class group to track deadlines and exams?"), color = colors.textSecondary, fontSize = 11.5.sp)
                    }
                    Text("LINK", color = colors.accentTeal, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            // Pinned Message Banner
            if (isGroup && !pinnedId.isNullOrBlank() && !isSearchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(0.5.dp, colors.border)
                        .clickable { scrollToMessage(pinnedId) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(3.dp).height(30.dp).background(colors.accentTeal))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t("pinned_message", "Pinned Message"), color = colors.accentTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${pinnedSender.orEmpty()}: ${pinnedText.orEmpty()}",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (myRole == "owner" || myRole == "admin") {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .bounceClick {
                                    val cid = activeConvId ?: return@bounceClick
                                    scope.launch {
                                        supabase.invokeSocialCore(
                                            JSONObject()
                                                .put("action", "pin_message")
                                                .put("conversation_id", cid)
                                                .put("pinned_message", JSONObject.NULL)
                                        )
                                        supabase.fetchGroupRow(cid)?.let { groupMetadata = it.metadata }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.X, contentDescription = "Unpin", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Messages Flow
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.accentTeal)
                        }
                    }

                    messages.isEmpty() -> {
                        if (!isGroup) {
                            // Animated DM Wave Card
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { sendMessage(overrideText = "👋") }
                                    .padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentTeal.copy(alpha = 0.12f))
                                        .border(2.dp, colors.accentTeal.copy(alpha = 0.3f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("👋", fontSize = 40.sp)
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = t("say_hello_to", "Say hello to {name}!").replace("{name}", headerTitle.split(" ").first()),
                                    color = colors.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = t("tap_send_wave", "Tap to send a wave and kick off the conversation"),
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(18.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colors.accentTeal)
                                        .padding(horizontal = 22.dp, vertical = 10.dp)
                                ) {
                                    Text(t("send_wave", "Send Wave 👋"), color = Color(0xFF0C0C0C), fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(LinkUpIcons.Users, contentDescription = null, tint = colors.textSecondary.copy(alpha = 0.4f), modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (isPreview && !isMember) {
                                        t("connect_no_msgs_join", "No messages yet. Join to start the discussion!")
                                    } else {
                                        t("connect_no_msgs_start", "No messages yet. Start the discussion!")
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (loadingOlder) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(6.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            items(messages, key = { it.id }) { m ->
                                val isMine = m.senderId == currentUser.id
                                val sender = if (isGroup) {
                                    if (m.senderId.isNullOrBlank()) ChatMemberUi("", "member", false, "Deleted Account", "")
                                    else members[m.senderId] ?: ChatMemberUi(m.senderId, "member", false, "Unknown User", "")
                                } else null

                                val repliedMsg = m.replyToId?.let { rid -> messages.firstOrNull { it.id == rid } }
                                val isMissingReply = m.replyToId != null && repliedMsg == null
                                val resolvedReplyName = when {
                                    repliedMsg?.senderId == null -> "Deleted Account"
                                    isGroup -> members[repliedMsg.senderId]?.name ?: "Unknown User"
                                    repliedMsg.senderId == currentUser.id -> "You"
                                    else -> headerTitle
                                }

                                ChatBubbleCard(
                                    msg = m,
                                    currentUserId = currentUser.id,
                                    isMine = isMine,
                                    isGroup = isGroup,
                                    sender = sender,
                                    isPreview = isPreview && !isMember,
                                    otherReadAt = otherReadAt,
                                    repliedMsg = repliedMsg,
                                    isMissingReply = isMissingReply,
                                    resolvedReplyName = resolvedReplyName,
                                    canDownload = !isGroup || !isPrivateGroup,
                                    canForward = !isGroup || !isPrivateGroup,
                                    canPin = isGroup && (myRole == "owner" || myRole == "admin"),
                                    canDeleteAny = isGroup && (myRole == "owner" || myRole == "admin"),
                                    isHighlighted = highlightedMsgId == m.id,
                                    supabase = supabase,
                                    t = t,
                                    onOriginClick = {
                                        val origSender = m.forwardMeta?.originalSenderId
                                        if (!origSender.isNullOrBlank()) onOpenUser(origSender)
                                    },
                                    onOpenUser = onOpenUser,
                                    onScrollToMessage = ::scrollToMessage,
                                    onOpenMedia = { list, idx -> fullscreenGallery = list to idx },
                                    onDownloadFile = ::downloadFile,
                                    onDownloadAll = { list -> bulkDownloadConfirm = list },
                                    onOpenBook = onOpenBook,
                                    onReply = { replyingTo = it },
                                    onCopy = { txt ->
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("LinkUp Message", txt))
                                        Toast.makeText(context, t("common_copied", "Copied"), Toast.LENGTH_SHORT).show()
                                    },
                                    onForward = { msg ->
                                        val senderName = if (msg.senderId == currentUser.id) {
                                            currentUser.fullName ?: "Scholar"
                                        } else if (isGroup) {
                                            members[msg.senderId]?.name ?: "Unknown"
                                        } else headerTitle
                                        onForward(
                                            ForwardPayload(
                                                text = msg.text,
                                                attachments = msg.attachments,
                                                forwardMeta = msg.forwardMeta ?: NoteForwardMeta(
                                                    originalSenderId = msg.senderId,
                                                    originalSenderName = senderName,
                                                    originalConversationId = activeConvId,
                                                    originalConversationTitle = if (isGroup) groupTitle else "Direct Message"
                                                ),
                                                sourceTitle = if (isGroup) groupTitle else "Direct Message"
                                            )
                                        )
                                    },
                                    onEdit = { msg ->
                                        val isPoll = msg.attachments.any { it.type == "poll" }
                                        if (isPoll) {
                                            editingPollMsg = msg
                                            showPollComposer = true
                                        } else {
                                            editingMsg = msg
                                            input = msg.text.orEmpty()
                                        }
                                    },
                                    onPin = { msg ->
                                        val cid = activeConvId ?: return@ChatBubbleCard
                                        val isPoll = msg.attachments.any { it.type == "poll" }
                                        val pinText = msg.text?.takeIf { it.isNotBlank() } ?: if (isPoll) "📊 Poll" else "📎 Attachment"
                                        val senderName = if (msg.senderId == currentUser.id) "You" else (members[msg.senderId]?.name ?: "Unknown")
                                        val payload = JSONObject()
                                            .put("id", msg.id)
                                            .put("text", pinText)
                                            .put("sender_name", senderName)
                                        scope.launch {
                                            supabase.invokeSocialCore(
                                                JSONObject()
                                                    .put("action", "pin_message")
                                                    .put("conversation_id", cid)
                                                    .put("pinned_message", payload)
                                            ).onSuccess {
                                                supabase.fetchGroupRow(cid)?.let { groupMetadata = it.metadata }
                                            }
                                        }
                                    },
                                    onDeleteOrStopPoll = { msg, isStop -> deleteConfirm = msg to isStop }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Action Area (Preview Join OR Input Dock)
            if (isGroup && isPreview && !isMember) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    SleekPrimaryButton(
                        text = t("connect_join_squad", "Join Squad"),
                        enabled = !isJoining && activeConvId != null,
                        isLoading = isJoining,
                        onClick = {
                            val cid = activeConvId ?: return@SleekPrimaryButton
                            isJoining = true
                            scope.launch {
                                supabase.joinStudyGroup(cid, currentUser.id)
                                    .onSuccess {
                                        isPreview = false
                                        onJoinedGroup(cid)
                                        activeConvId = null
                                        activeConvId = cid
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Cannot join", Toast.LENGTH_SHORT).show()
                                    }
                                isJoining = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                ChatInputDockBar(
                    canPoll = !isGroup || myRole == "owner" || myRole == "admin" || membersCanPoll,
                    editingMsg = editingMsg,
                    replyingTo = replyingTo,
                    resolveReplyName = { uid ->
                        if (uid == null) "Deleted Account"
                        else if (isGroup) members[uid]?.name ?: "Unknown User"
                        else headerTitle
                    },
                    pendingAttachments = pendingAttachments,
                    isUploading = isUploading,
                    uploadProgress = uploadProgress,
                    input = input,
                    restrictedNotice = restrictedNotice,
                    t = t,
                    onCancelEdit = { editingMsg = null; input = "" },
                    onCancelReply = { replyingTo = null },
                    onScrollToReply = ::scrollToMessage,
                    onRemoveAttachment = { idx -> pendingAttachments.removeAt(idx) },
                    onClearAttachments = { pendingAttachments.clear() },
                    onPickFiles = { mediaPicker.launch("*/*") },
                    onOpenPollComposer = { editingPollMsg = null; showPollComposer = true },
                    onInputChanged = { txt ->
                        input = txt
                        if (editingMsg == null) {
                            storage.setDraft(draftKey, txt)
                            onDraftChanged()
                        }
                        realtime.sendRoomTyping(txt.isNotEmpty())
                    },
                    onSend = { sendMessage() }
                )
            }
        }

        // Kicked / Banned Overlay
        if (kickedNotice) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE07080B))
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = colors.surfaceElevated,
                            accentGlow = colors.liveRed
                        )
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(LinkUpIcons.UserX, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(t("connect_access_revoked_title", "Access Revoked"), color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = t("connect_access_revoked_desc", "You have been removed or banned from this group by an administrator."),
                        color = colors.textSecondary,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    SleekPrimaryButton(
                        text = t("connect_return_to_hub", "Return to Hub"),
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Group Info Sheet
        if (isGroupInfoOpen && activeConvId != null) {
            GroupInfoScreen(
                conversationId = activeConvId!!,
                title = groupTitle,
                avatarUrl = groupAvatar,
                metadata = groupMetadata,
                currentUser = currentUser,
                members = members,
                messages = messages,
                myRole = myRole,
                autoTriggerLink = autoTriggerLinkFlow,
                supabase = supabase,
                t = t,
                onClearAutoLink = { autoTriggerLinkFlow = false },
                onUpdated = { newTitle, newAvatar, newMeta ->
                    groupTitle = newTitle
                    groupAvatar = newAvatar
                    groupMetadata = newMeta
                },
                onMembersChanged = { updatedMap ->
                    members.clear()
                    members.putAll(updatedMap)
                },
                onProfileClassUpdated = onProfileClassUpdated,
                onOpenUser = onOpenUser,
                onDisbandOrLeft = {
                    isGroupInfoOpen = false
                    onClose()
                },
                onClose = { isGroupInfoOpen = false }
            )
        }

        // Fullscreen Media Gallery
        fullscreenGallery?.let { (items, idx) ->
            FullscreenMediaViewer(
                items = items,
                initialIndex = idx,
                onDownload = ::downloadFile,
                onClose = { fullscreenGallery = null }
            )
        }
    }

    if (showPollComposer) {
        val initPoll = editingPollMsg?.attachments?.firstOrNull { it.type == "poll" }?.pollData
        PollComposerDialog(
            initialPoll = initPoll,
            t = t,
            onDismiss = { showPollComposer = false; editingPollMsg = null },
            onSubmit = { pollData -> sendMessage(overridePoll = pollData) }
        )
    }

    deleteConfirm?.let { (msg, isStopPoll) ->
        SleekModalDialog(
            onDismissRequest = { deleteConfirm = null },
            icon = if (isStopPoll) LinkUpIcons.StopCircle else LinkUpIcons.Trash2,
            iconTint = if (isStopPoll) colors.warning else colors.liveRed,
            eyebrow = "CONFIRM",
            title = if (isStopPoll) t("confirm_stop_poll_title", "Stop Poll") else t("confirm_delete_msg_title", "Delete Message"),
            body = {
                Text(
                    text = if (isStopPoll) {
                        t("confirm_stop_poll_desc", "Are you sure you want to stop this poll? It will no longer accept votes.")
                    } else {
                        t("confirm_delete_msg_desc", "Are you sure you want to permanently delete this message for everyone?")
                    },
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = if (isStopPoll) t("confirm_stop_poll_btn", "Stop Poll") else t("confirm_delete_btn", "Delete"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        deleteConfirm = null
                        scope.launch {
                            if (isStopPoll) {
                                val oldPoll = msg.attachments.firstOrNull { it.type == "poll" }?.pollData ?: return@launch
                                val stopped = oldPoll.copy(isStopped = true)
                                val attJson = JSONArray().put(JSONObject().put("type", "poll").put("poll_data", pollToJson(stopped)))
                                supabase.updateMessage(msg.id, JSONObject().put("attachments", attJson))
                                val idx = messages.indexOfFirst { it.id == msg.id }
                                if (idx >= 0) {
                                    messages[idx] = messages[idx].copy(attachments = listOf(NoteAttachment(type = "poll", pollData = stopped)))
                                }
                            } else {
                                messages.removeAll { it.id == msg.id }
                                val paths = msg.attachments.mapNotNull { it.path }
                                if (paths.isNotEmpty()) supabase.deleteStoragePaths("chat_media", paths)
                                supabase.deleteMessage(msg.id)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { deleteConfirm = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    bulkDownloadConfirm?.let { list ->
        SleekModalDialog(
            onDismissRequest = { bulkDownloadConfirm = null },
            icon = LinkUpIcons.Archive,
            iconTint = colors.accentTeal,
            eyebrow = "DOWNLOAD",
            title = t("confirm_bulk_dl_title", "Bulk Download"),
            body = {
                Text(
                    text = t("confirm_bulk_dl_desc", "Download {count} files to your device?").replace("{count}", "${list.size}"),
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("confirm_dl_all", "Download All"),
                    onClick = {
                        bulkDownloadConfirm = null
                        list.forEach { downloadFile(it) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { bulkDownloadConfirm = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

private fun pollToJson(poll: PollData): JSONObject = JSONObject()
    .put("question", poll.question)
    .put("description", poll.description ?: JSONObject.NULL)
    .put("options", JSONArray(poll.options))
    .put("quiz_mode", poll.quizMode)
    .put("correct_option_index", poll.correctOptionIndex ?: JSONObject.NULL)
    .put("multiple_answers", poll.multipleAnswers)
    .put("allow_revote", poll.allowRevote)
    .put("deadline", poll.deadline ?: JSONObject.NULL)
    .put("is_stopped", poll.isStopped)

