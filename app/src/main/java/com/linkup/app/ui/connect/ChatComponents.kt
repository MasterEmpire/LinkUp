package com.linkup.app.ui.connect

import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.BookItem
import com.linkup.app.data.ChatMemberUi
import com.linkup.app.data.ChatMessageItem
import com.linkup.app.data.NoteAttachment
import com.linkup.app.data.PollData
import com.linkup.app.data.PollVoteItem
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class PendingLocalAttachment(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val size: Long,
    val isMedia: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatBubbleCard(
    msg: ChatMessageItem,
    currentUserId: String,
    isMine: Boolean,
    isGroup: Boolean,
    sender: ChatMemberUi?,
    isPreview: Boolean,
    otherReadAt: String?,
    repliedMsg: ChatMessageItem?,
    isMissingReply: Boolean,
    resolvedReplyName: String,
    canDownload: Boolean,
    canForward: Boolean,
    canPin: Boolean,
    canDeleteAny: Boolean,
    isHighlighted: Boolean,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onOriginClick: () -> Unit,
    onOpenUser: (String) -> Unit,
    onScrollToMessage: (String) -> Unit,
    onOpenMedia: (List<NoteAttachment>, Int) -> Unit,
    onDownloadFile: (NoteAttachment) -> Unit,
    onDownloadAll: (List<NoteAttachment>) -> Unit,
    onOpenBook: (BookItem, Int) -> Unit,
    onReply: (ChatMessageItem) -> Unit,
    onCopy: (String) -> Unit,
    onForward: (ChatMessageItem) -> Unit,
    onEdit: (ChatMessageItem) -> Unit,
    onPin: (ChatMessageItem) -> Unit,
    onDeleteOrStopPoll: (ChatMessageItem, Boolean) -> Unit
) {
    val colors = LinkUpTheme.colors
    var menuOpen by remember { mutableStateOf(false) }

    val pollAtt = msg.attachments.firstOrNull { it.type == "poll" }?.pollData
    val quoteAtt = msg.attachments.firstOrNull { it.type == "book_quote" }
    val mediaItems = msg.attachments.filter { it.type?.startsWith("image/") == true || it.type?.startsWith("video/") == true }
    val docItems = msg.attachments.filter {
        it.type != "poll" && it.type != "book_quote" &&
            it.type?.startsWith("image/") != true && it.type?.startsWith("video/") != true
    }
    val downloadable = msg.attachments.filter { !it.url.isNullOrBlank() && it.type != "poll" && it.type != "book_quote" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (isGroup && !isMine) {
            AsyncImage(
                model = sender?.avatar?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(sender?.name),
                contentDescription = sender?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.border, CircleShape)
                    .clickable(enabled = !msg.senderId.isNullOrBlank()) {
                        msg.senderId?.let(onOpenUser)
                    }
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            if (isGroup && !isMine && sender != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                ) {
                    Text(
                        text = sender.name,
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sender.isPro) {
                        Spacer(Modifier.width(4.dp))
                        Text("★", color = colors.linkoinGold, fontSize = 11.sp)
                    }
                    if (sender.role == "owner") {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = colors.warning, modifier = Modifier.size(12.dp))
                    }
                }
            }

            Box {
                val bubbleShape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp
                )
                val bgBrush = when {
                    pollAtt != null || quoteAtt != null -> SolidColor(Color.Transparent)
                    isMine -> Brush.linearGradient(listOf(colors.accentTeal, Color(0xFF2E5A52)))
                    else -> SolidColor(colors.surface)
                }

                Column(
                    modifier = Modifier
                        .clip(bubbleShape)
                        .background(bgBrush)
                        .then(
                            when {
                                isHighlighted -> Modifier.border(2.dp, colors.accentTeal, bubbleShape)
                                pollAtt == null && quoteAtt == null && !isMine -> Modifier.border(1.dp, colors.border, bubbleShape)
                                else -> Modifier
                            }
                        )
                        .combinedClickable(
                            enabled = !isPreview,
                            onClick = { menuOpen = true },
                            onLongClick = { menuOpen = true }
                        )
                        .then(
                            if (pollAtt == null && quoteAtt == null) Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
                            else Modifier
                        ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Forward Banner
                    msg.forwardMeta?.let { fm ->
                        Row(
                            modifier = Modifier
                                .clickable(onClick = onOriginClick)
                                .padding(bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isMine) Color.Black else colors.accentTeal)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = t("forwarded_message", "Forwarded message"),
                                    color = if (isMine) Color(0x99000000) else colors.textSecondary,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = fm.originalSenderName ?: "Scholar",
                                    color = if (isMine) Color.Black else colors.accentTeal,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Reply Quote
                    if (repliedMsg != null || isMissingReply) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isMine) Color.White.copy(alpha = 0.16f) else colors.bg.copy(alpha = 0.6f)
                                )
                                .clickable(enabled = repliedMsg != null) {
                                    msg.replyToId?.let(onScrollToMessage)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(26.dp)
                                    .background(if (isMissingReply) colors.liveRed else if (isMine) Color.Black else colors.accentTeal)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isMissingReply) t("sq_system", "System") else resolvedReplyName,
                                    color = if (isMine) Color.Black else colors.accentTeal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isMissingReply) t("sq_orig_deleted", "Original message deleted") else (repliedMsg?.text ?: "Attachment"),
                                    color = if (isMine) Color(0xAA000000) else colors.textSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Poll Card
                    if (pollAtt != null) {
                        InteractivePollView(
                            pollData = pollAtt,
                            msgId = msg.id,
                            currentUserId = currentUserId,
                            supabase = supabase,
                            t = t
                        )
                    }

                    // Book Quote Card
                    if (quoteAtt != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t("textbook_excerpt", "TEXTBOOK EXCERPT"), color = colors.accentTeal, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = quoteAtt.bookTitle ?: quoteAtt.courseCode ?: t("ml_curriculum_book", "Textbook"),
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("p. ${quoteAtt.pageNumber}", color = colors.accentTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            HorizontalDivider(color = colors.border)
                            Text(
                                text = quoteAtt.text.orEmpty(),
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Serif,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                            if (!quoteAtt.bookId.isNullOrBlank()) {
                                HorizontalDivider(color = colors.border)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onOpenBook(
                                                BookItem(id = quoteAtt.bookId, title = quoteAtt.bookTitle ?: "Textbook", courseCode = quoteAtt.courseCode),
                                                quoteAtt.pageNumber
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(t("read_in_book", "Read in Book"), color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    // Media Grid (Images / Videos)
                    if (mediaItems.isNotEmpty()) {
                        val shown = mediaItems.take(4)
                        val rows = shown.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEachIndexed { rIdx, rowList ->
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowList.forEachIndexed { cIdx, att ->
                                        val flatIdx = rIdx * 2 + cIdx
                                        val isLastExtra = flatIdx == 3 && mediaItems.size > 4
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(if (shown.size == 1) 190.dp else 110.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.bg)
                                                .clickable { onOpenMedia(mediaItems, flatIdx) }
                                        ) {
                                            AsyncImage(
                                                model = att.url,
                                                contentDescription = att.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isLastExtra) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("+${mediaItems.size - 4}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Document Files
                    docItems.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isMine) Color.Black.copy(alpha = 0.14f) else colors.bg)
                                .clickable { onDownloadFile(doc) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = if (isMine) Color.Black else colors.accentTeal, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.name ?: "Document", color = if (isMine) Color.Black else colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val mb = doc.size.toDouble() / (1024.0 * 1024.0)
                                Text(String.format(Locale.US, "%.2f MB", mb), color = if (isMine) Color(0xAA000000) else colors.textSecondary, fontSize = 10.5.sp)
                            }
                        }
                    }

                    // Body Text
                    val txt = msg.text.orEmpty()
                    val hideQuoteFallback = quoteAtt != null && (txt.startsWith("📖 Quote:") || txt.startsWith("[Quote:"))
                    if (txt.isNotBlank() && !hideQuoteFallback) {
                        Text(
                            text = txt,
                            color = if (isMine && pollAtt == null && quoteAtt == null) Color(0xFF0C0C0C) else colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isMine) FontWeight.Medium else FontWeight.Normal,
                            lineHeight = 20.sp
                        )
                    }

                    // Group Meta inside bubble
                    if (isGroup && pollAtt == null) {
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (msg.isEdited) {
                                Text(t("sq_edited", "edited"), color = if (isMine) Color(0x88000000) else colors.textSecondary, fontSize = 9.5.sp)
                            }
                            Text(
                                text = DateUtils.formatMessageTime(msg.createdAt),
                                color = if (isMine) Color(0x99000000) else colors.textSecondary,
                                fontSize = 10.sp
                            )
                            if (isMine) {
                                when (msg.status) {
                                    "pending" -> Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0x99000000), modifier = Modifier.size(11.dp))
                                    "failed" -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(12.dp))
                                    else -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0x99000000), modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                // Context Menu
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(colors.surface)
                ) {
                    if (!isMine) {
                        DropdownMenuItem(
                            text = { Text(t("sq_ctx_reply", "Reply"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = colors.accentTeal) },
                            onClick = { menuOpen = false; onReply(msg) }
                        )
                    }
                    if (!msg.text.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text(t("sq_ctx_copy", "Copy Text"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = colors.textSecondary) },
                            onClick = { menuOpen = false; onCopy(msg.text) }
                        )
                    }
                    if (canDownload && downloadable.isNotEmpty()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (downloadable.size > 1) t("sq_ctx_dl_all", "Download All Files") else t("sq_ctx_dl_file", "Download File"),
                                    color = colors.textPrimary
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.accentTeal) },
                            onClick = {
                                menuOpen = false
                                if (downloadable.size > 1) onDownloadAll(downloadable)
                                else onDownloadFile(downloadable.first())
                            }
                        )
                    }
                    if (canForward) {
                        DropdownMenuItem(
                            text = { Text(t("sq_ctx_forward", "Forward"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.textSecondary) },
                            onClick = { menuOpen = false; onForward(msg) }
                        )
                    }
                    if (isMine && quoteAtt == null) {
                        DropdownMenuItem(
                            text = { Text(t("common_edit", "Edit"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.warning) },
                            onClick = { menuOpen = false; onEdit(msg) }
                        )
                    }
                    if (canPin) {
                        DropdownMenuItem(
                            text = { Text(t("mod_pin", "Pin"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.accentTeal) },
                            onClick = { menuOpen = false; onPin(msg) }
                        )
                    }
                    if (pollAtt != null && isMine && !pollAtt.isStopped) {
                        DropdownMenuItem(
                            text = { Text(t("stop_poll", "Stop Poll"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = colors.warning) },
                            onClick = { menuOpen = false; onDeleteOrStopPoll(msg, true) }
                        )
                    }
                    if (isMine || canDeleteAny) {
                        DropdownMenuItem(
                            text = { Text(if (isMine) t("common_delete", "Delete") else t("sq_ctx_admin_del", "Admin Delete"), color = colors.liveRed) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.liveRed) },
                            onClick = { menuOpen = false; onDeleteOrStopPoll(msg, false) }
                        )
                    }
                }
            }

            // DM Meta below bubble
            if (!isGroup) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp)
                ) {
                    if (msg.isEdited) {
                        Text(t("sq_edited", "edited"), color = colors.textSecondary, fontSize = 10.sp)
                    }
                    Text(DateUtils.formatMessageTime(msg.createdAt), color = colors.textSecondary, fontSize = 10.sp)
                    if (isMine) {
                        when (msg.status) {
                            "pending" -> Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(12.dp))
                            "failed" -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.liveRed, modifier = Modifier.size(13.dp))
                            else -> {
                                val msgMs = DateUtils.parseIsoMillis(msg.createdAt) ?: Long.MAX_VALUE
                                val readMs = DateUtils.parseIsoMillis(otherReadAt) ?: 0L
                                val isRead = readMs >= msgMs && readMs > 0L
                                Icon(
                                    imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (isRead) colors.accentTeal else colors.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractivePollView(
    pollData: PollData,
    msgId: String,
    currentUserId: String,
    supabase: SupabaseClient,
    t: (String, String) -> String
) {
    val colors = LinkUpTheme.colors
    val scope = rememberCoroutineScope()
    var votes by remember(msgId) { mutableStateOf<List<PollVoteItem>>(emptyList()) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    val deadlineMs = remember(pollData.deadline) { DateUtils.parseIsoMillis(pollData.deadline) }
    val isExpired = pollData.isStopped || (deadlineMs != null && deadlineMs < nowMs)

    LaunchedEffect(msgId, isExpired) {
        if (msgId.startsWith("temp-")) return@LaunchedEffect
        votes = supabase.fetchPollVotes(msgId)
        while (!isExpired) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
            votes = supabase.fetchPollVotes(msgId)
        }
    }

    val myVotes = votes.filter { it.userId == currentUserId }.map { it.optionIndex }
    val hasVoted = myVotes.isNotEmpty()
    val totalVotes = votes.size
    val showResults = hasVoted || isExpired

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
            Text(
                text = if (pollData.quizMode) "QUIZ POLL" else t("sq_poll_tag", "Poll").uppercase(),
                color = colors.accentTeal,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Text(pollData.question, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (!pollData.description.isNullOrBlank()) {
            Text(pollData.description, color = colors.textSecondary, fontSize = 12.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            pollData.options.forEachIndexed { idx, opt ->
                val count = votes.count { it.optionIndex == idx }
                val pct = if (totalVotes == 0) 0 else ((count.toFloat() / totalVotes.toFloat()) * 100f).roundToInt()
                val selected = idx in myVotes
                val locked = isExpired || (hasVoted && (!pollData.allowRevote || pollData.quizMode))

                val accentClr = when {
                    pollData.quizMode && showResults && idx == pollData.correctOptionIndex -> colors.accentTeal
                    pollData.quizMode && showResults && selected -> colors.liveRed
                    selected -> colors.accentTeal
                    else -> colors.border
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bg)
                        .border(1.dp, accentClr, RoundedCornerShape(12.dp))
                        .clickable(enabled = !locked && !msgId.startsWith("temp-")) {
                            val next = votes.toMutableList()
                            if (!pollData.multipleAnswers && !selected) {
                                next.removeAll { it.userId == currentUserId }
                            }
                            if (selected) {
                                if (pollData.allowRevote) next.removeAll { it.userId == currentUserId && it.optionIndex == idx }
                            } else {
                                next.add(PollVoteItem(currentUserId, idx))
                            }
                            votes = next
                            scope.launch { supabase.castPollVote(msgId, idx) }
                        }
                ) {
                    if (showResults && pct > 0) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .fillMaxWidth(pct / 100f)
                                .background(accentClr.copy(alpha = 0.16f))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (selected || (pollData.quizMode && showResults && idx == pollData.correctOptionIndex)) accentClr else Color.Transparent)
                                .border(2.dp, accentClr, CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(opt, color = colors.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (showResults) {
                            Text("$pct%", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (totalVotes == 1) t("poll_vote_singular", "1 vote") else t("poll_vote_plural", "{count} votes").replace("{count}", "$totalVotes"),
                color = colors.textSecondary,
                fontSize = 11.sp
            )
            if (pollData.isStopped || deadlineMs != null) {
                val label = if (isExpired) {
                    t("poll_ended", "Poll Ended")
                } else {
                    val rem = ((deadlineMs ?: nowMs) - nowMs).coerceAtLeast(0L)
                    val hrs = rem / 3_600_000L
                    val mins = (rem % 3_600_000L) / 60_000L
                    if (hrs >= 24) "Ends in ${hrs / 24}d"
                    else if (hrs > 0) "Ends in ${hrs}h ${mins}m"
                    else "Ends in ${mins}m"
                }
                Text(label, color = colors.textSecondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun PollComposerDialog(
    initialPoll: PollData?,
    t: (String, String) -> String,
    onDismiss: () -> Unit,
    onSubmit: (PollData) -> Unit
) {
    val colors = LinkUpTheme.colors
    var question by remember { mutableStateOf(initialPoll?.question.orEmpty()) }
    var description by remember { mutableStateOf(initialPoll?.description.orEmpty()) }
    val options = remember {
        mutableStateListOf<String>().apply {
            if (initialPoll != null && initialPoll.options.isNotEmpty()) addAll(initialPoll.options)
            else { add(""); add("") }
        }
    }
    var quizMode by remember { mutableStateOf(initialPoll?.quizMode ?: false) }
    var correctIdx by remember { mutableStateOf(initialPoll?.correctOptionIndex) }
    var multiAns by remember { mutableStateOf(initialPoll?.multipleAnswers ?: false) }
    var allowRevote by remember { mutableStateOf(initialPoll?.allowRevote ?: true) }
    var durationHours by remember { mutableStateOf<Int?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialPoll != null) t("poll_update_title", "Update Poll") else t("poll_create_title", "Create Poll"),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = colors.liveRed, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text(t("poll_q_label", "Question")) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentTeal,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(t("poll_desc_label", "Description (Optional)")) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentTeal,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(t("poll_opt_label", "Options"), color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                options.forEachIndexed { i, opt ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (quizMode) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (correctIdx == i) colors.accentTeal else Color.Transparent)
                                    .border(2.dp, if (correctIdx == i) colors.accentTeal else colors.textSecondary, CircleShape)
                                    .clickable { correctIdx = i }
                            )
                        }
                        OutlinedTextField(
                            value = opt,
                            onValueChange = { options[i] = it },
                            placeholder = { Text("Option ${i + 1}") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accentTeal,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        if (options.size > 2) {
                            IconButton(
                                onClick = {
                                    options.removeAt(i)
                                    if (correctIdx == i) correctIdx = null
                                    else if (correctIdx != null && correctIdx!! > i) correctIdx = correctIdx!! - 1
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Remove", tint = colors.liveRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (options.size < 10) {
                    Text(
                        text = t("poll_add_opt", "+ Add Option"),
                        color = colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { options.add("") }.padding(vertical = 4.dp)
                    )
                }

                HorizontalDivider(color = colors.border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(t("poll_quiz_mode", "Quiz Mode"), color = colors.textPrimary, fontSize = 13.sp)
                    Switch(
                        checked = quizMode,
                        onCheckedChange = {
                            quizMode = it
                            if (it) { multiAns = false; allowRevote = false }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = colors.accentTeal)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(t("poll_multi_ans", "Multiple Answers"), color = colors.textPrimary, fontSize = 13.sp)
                    Switch(
                        checked = multiAns,
                        onCheckedChange = {
                            multiAns = it
                            if (it) { quizMode = false; allowRevote = true }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = colors.accentTeal)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(t("poll_allow_revote", "Allow Revoting"), color = colors.textPrimary, fontSize = 13.sp)
                    Switch(
                        checked = allowRevote,
                        enabled = !multiAns,
                        onCheckedChange = { allowRevote = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = colors.accentTeal)
                    )
                }

                Text(t("poll_limit_dur", "Limit Duration"), color = colors.textSecondary, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val choices = listOf<Int?>(null, 3, 8, 12, 24, 72)
                    items(choices) { hrs ->
                        val active = durationHours == hrs
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.accentTeal else colors.bg)
                                .border(1.dp, if (active) colors.accentTeal else colors.border, RoundedCornerShape(8.dp))
                                .clickable { durationHours = hrs }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = hrs?.let { "${it}h" } ?: t("poll_infinite", "Infinite"),
                                color = if (active) Color.Black else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
                    if (question.isBlank()) {
                        errorMsg = "Please enter a question."
                        return@Button
                    }
                    if (cleanOpts.size < 2) {
                        errorMsg = "Provide at least 2 options."
                        return@Button
                    }
                    if (quizMode && (correctIdx == null || correctIdx!! >= cleanOpts.size)) {
                        errorMsg = "Select the correct option circle for Quiz Mode."
                        return@Button
                    }
                    val deadlineIso = durationHours?.let { hrs ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        fmt.format(Date(System.currentTimeMillis() + hrs * 3_600_000L))
                    }
                    onSubmit(
                        PollData(
                            question = question.trim(),
                            description = description.trim().ifBlank { null },
                            options = cleanOpts,
                            quizMode = quizMode,
                            correctOptionIndex = if (quizMode) correctIdx else null,
                            multipleAnswers = if (quizMode) false else multiAns,
                            allowRevote = allowRevote,
                            deadline = deadlineIso
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentTeal, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (initialPoll != null) t("poll_update_title", "Update Poll") else t("poll_create_title", "Create Poll"), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun ChatInputDockBar(
    canPoll: Boolean,
    editingMsg: ChatMessageItem?,
    replyingTo: ChatMessageItem?,
    resolveReplyName: (String?) -> String,
    pendingAttachments: List<PendingLocalAttachment>,
    isUploading: Boolean,
    uploadProgress: Int,
    input: String,
    restrictedNotice: String?,
    t: (String, String) -> String,
    onCancelEdit: () -> Unit,
    onCancelReply: () -> Unit,
    onScrollToReply: (String) -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onClearAttachments: () -> Unit,
    onPickFiles: () -> Unit,
    onOpenPollComposer: () -> Unit,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var attachMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg)
            .border(0.5.dp, colors.border)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (!restrictedNotice.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.liveRed.copy(alpha = 0.1f))
                    .border(1.dp, colors.liveRed.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(restrictedNotice, color = colors.liveRed, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            return
        }

        if (editingMsg != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.warning.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(t("editing_message", "Editing message"), color = colors.warning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(editingMsg.text.orEmpty(), color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onCancelEdit, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (replyingTo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .clickable { onScrollToReply(replyingTo.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(3.dp).height(26.dp).background(colors.accentTeal))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t("replying_to", "Replying to {name}").replace("{name}", resolveReplyName(replyingTo.senderId)),
                        color = colors.accentTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(replyingTo.text ?: "Attachment", color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onCancelReply, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (pendingAttachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accentTeal.copy(alpha = 0.08f))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(pendingAttachments) { idx, pa ->
                        Box(modifier = Modifier.size(44.dp)) {
                            if (pa.isMedia) {
                                AsyncImage(
                                    model = pa.uri,
                                    contentDescription = pa.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(colors.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(20.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC000000))
                                    .clickable { onRemoveAttachment(idx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
                            }
                        }
                    }
                }
                IconButton(onClick = onClearAttachments, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Clear", tint = colors.liveRed, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box {
                IconButton(
                    onClick = { attachMenuOpen = true },
                    enabled = !isUploading,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.bg)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Attach", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                }
                DropdownMenu(
                    expanded = attachMenuOpen,
                    onDismissRequest = { attachMenuOpen = false },
                    modifier = Modifier.background(colors.surface)
                ) {
                    DropdownMenuItem(
                        text = { Text(t("files_and_media", "Files & Media"), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.accentTeal) },
                        onClick = { attachMenuOpen = false; onPickFiles() }
                    )
                    if (canPoll) {
                        DropdownMenuItem(
                            text = { Text(t("create_poll", "Create Poll"), color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null, tint = colors.accentTeal) },
                            onClick = { attachMenuOpen = false; onOpenPollComposer() }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = 140.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (input.isEmpty()) {
                    Text(t("chat_placeholder", "Message..."), color = colors.textSecondary, fontSize = 14.sp)
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChanged,
                    enabled = !isUploading,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.5.sp, lineHeight = 20.sp),
                    cursorBrush = SolidColor(colors.accentTeal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isUploading) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { (uploadProgress / 100f).coerceIn(0f, 1f) },
                        color = colors.accentTeal,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(34.dp)
                    )
                    Text("$uploadProgress%", color = colors.accentTeal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                val canSend = input.isNotBlank() || pendingAttachments.isNotEmpty()
                IconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (canSend) colors.accentTeal else colors.accentTeal.copy(alpha = 0.25f))
                ) {
                    Icon(
                        imageVector = if (editingMsg != null) Icons.Rounded.Check else Icons.Rounded.ArrowUpward,
                        contentDescription = "Send",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSearchHeaderAndSheet(
    messages: List<ChatMessageItem>,
    resolveSenderName: (String?) -> String,
    t: (String, String) -> String,
    onJumpToMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var query by remember { mutableStateOf("") }
    var currentIdx by remember { mutableIntStateOf(-1) }
    var showSheet by remember { mutableStateOf(false) }

    val results = remember(query, messages) {
        if (query.isBlank()) emptyList()
        else {
            val q = query.trim().lowercase()
            messages.filter { it.text?.lowercase()?.contains(q) == true }.reversed()
        }
    }

    LaunchedEffect(results) {
        if (results.isNotEmpty()) {
            currentIdx = 0
            onJumpToMessage(results[0].id)
        } else {
            currentIdx = -1
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(0.5.dp, colors.border)
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close", tint = colors.textPrimary)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bg)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) Text(t("common_search", "Search..."), color = colors.textSecondary, fontSize = 13.5.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(colors.accentTeal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = if (results.isNotEmpty()) "${currentIdx + 1}/${results.size}" else "0/0",
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        IconButton(
            enabled = results.isNotEmpty(),
            onClick = {
                val next = if (currentIdx + 1 >= results.size) 0 else currentIdx + 1
                currentIdx = next
                onJumpToMessage(results[next].id)
            }
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Older", tint = colors.textPrimary)
        }
        IconButton(
            enabled = results.isNotEmpty(),
            onClick = {
                val next = if (currentIdx - 1 < 0) results.lastIndex else currentIdx - 1
                currentIdx = next
                onJumpToMessage(results[next].id)
            }
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Newer", tint = colors.textPrimary)
        }
        IconButton(enabled = results.isNotEmpty(), onClick = { showSheet = true }) {
            Icon(Icons.AutoMirrored.Rounded.List, contentDescription = "List", tint = colors.accentTeal)
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showSheet = false }, sheetState = sheetState, containerColor = colors.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(t("sq_search_results", "Search Results"), color = colors.accentTeal, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.id }) { m ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.bg)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    showSheet = false
                                    onJumpToMessage(m.id)
                                }
                                .padding(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(resolveSenderName(m.senderId), color = colors.accentTeal, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text(DateUtils.formatMessageTime(m.createdAt), color = colors.textSecondary, fontSize = 11.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(m.text.orEmpty(), color = colors.textPrimary, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullscreenMediaViewer(
    items: List<NoteAttachment>,
    initialIndex: Int,
    onDownload: (NoteAttachment) -> Unit,
    onClose: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)), pageCount = { items.size })
    Box(modifier = Modifier.fillMaxSize().background(Color(0xF5000000))) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { idx ->
            val att = items[idx]
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = att.url,
                    contentDescription = att.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.clip(CircleShape).background(Color(0x99000000))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            Text(
                text = "${pagerState.currentPage + 1} / ${items.size}",
                color = Color.White,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
            IconButton(
                onClick = { items.getOrNull(pagerState.currentPage)?.let(onDownload) },
                modifier = Modifier.clip(CircleShape).background(Color(0x99000000))
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color.White)
            }
        }
    }
}