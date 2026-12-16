package com.linkup.app.ui.connect

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AppTab
import com.linkup.app.data.ConversationSummary
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SuggestedSquadItem
import com.linkup.app.ui.LinkUpUiState
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private fun isSessionLive(
    metadata: kotlinx.serialization.json.JsonObject?,
    onlineUsers: Set<String>,
    presenceSynced: Boolean
): Boolean {
    if (metadata == null) return false
    val isLive = metadata["is_live"]?.jsonPrimitive?.booleanOrNull == true
    if (!isLive) return false
    val aiHosting = metadata["ai_hosting"]?.jsonPrimitive?.booleanOrNull == true
    val hostId = metadata["live_host_id"]?.jsonPrimitive?.contentOrNull
    if (presenceSynced && !aiHosting && !hostId.isNullOrBlank() && hostId !in onlineUsers) {
        return false
    }
    val hbIso = metadata["live_heartbeat"]?.jsonPrimitive?.contentOrNull
    val hbMs = DateUtils.parseIsoMillis(hbIso) ?: System.currentTimeMillis()
    return (System.currentTimeMillis() - hbMs) <= 45_000L
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConnectScreen(
    state: LinkUpUiState,
    storage: SessionStorage,
    t: (String, String) -> String,
    onNavigateTab: (AppTab) -> Unit,
    onOpenMiron: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenDiscovery: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenChat: (ConversationSummary) -> Unit,
    onJoinSquad: (String) -> Unit,
    onCancelForward: () -> Unit,
    onLoadSquadsTab: () -> Unit,
    onLoadClassTab: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = state.userProfile
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    LaunchedEffect(pagerState.currentPage) {
        when (pagerState.currentPage) {
            1 -> onLoadSquadsTab()
            2 -> onLoadClassTab()
        }
    }

    val avatarUrl = remember(profile?.avatarUrl, profile?.fullName) {
        profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(profile?.fullName)
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Forward Mode Banner
            AnimatedVisibility(visible = state.forwardTarget != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.accentTeal.copy(alpha = 0.16f))
                        .border(0.5.dp, colors.accentTeal)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.forwardTarget?.isQuote == true) {
                            t("sq_share_quote_banner", "Share quote from {title} (p. {page})...")
                                .replace("{title}", state.forwardTarget.quoteAttachment?.bookTitle ?: t("reader_book", "Book"))
                                .replace("{page}", "${state.forwardTarget.quoteAttachment?.pageNumber ?: 1}")
                        } else {
                            t("forward_to", "Forward to...")
                        },
                        color = colors.accentTeal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCancelForward, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .then(if (state.forwardTarget == null) Modifier.statusBarsPadding() else Modifier)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t("social_hub", "Social Hub"),
                        color = colors.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Serif
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(2.dp, colors.accentTeal, CircleShape)
                                .clickable(onClick = onOpenMiron)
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
                                .clickable { Toast.makeText(context, "Activity Hub coming in Phase 2", Toast.LENGTH_SHORT).show() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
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
                                        color = colors.bg,
                                        fontSize = 9.sp,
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
                                .border(2.dp, colors.accentTeal, CircleShape)
                                .clickable { onNavigateTab(AppTab.PROFILE) }
                        )
                    }
                }

                // 3-Way Icon Orbiter Nav (Messages | Groups | Class)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrbiterNavChip(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        label = t("messages", "Messages"),
                        active = pagerState.currentPage == 0,
                        onClick = { scope.launch { pagerState.animateScrollToPage(0) } }
                    )
                    OrbiterNavChip(
                        icon = Icons.Rounded.Layers,
                        label = t("groups", "Groups"),
                        active = pagerState.currentPage == 1,
                        onClick = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )
                    OrbiterNavChip(
                        icon = Icons.Rounded.Groups,
                        label = t("class", "Class"),
                        active = pagerState.currentPage == 2,
                        onClick = { scope.launch { pagerState.animateScrollToPage(2) } }
                    )
                }
            }

            // Swipable Content Views
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> MessagesFeedList(
                        state = state,
                        storage = storage,
                        t = t,
                        onMironClick = onOpenMiron,
                        onNotesClick = onOpenNotes,
                        onChatClick = onOpenChat
                    )
                    1 -> SquadsOrClassFeed(
                        isClassView = false,
                        joinedList = state.conversations.filter { it.type == "group" && it.metadata?.get("focus")?.jsonPrimitive?.contentOrNull != "Class" },
                        suggestedList = state.suggestedSquads,
                        state = state,
                        storage = storage,
                        t = t,
                        onCreateNew = { Toast.makeText(context, "Group Creator arrives in Connect Step 2!", Toast.LENGTH_SHORT).show() },
                        onChatClick = onOpenChat,
                        onJoinSquad = onJoinSquad
                    )
                    else -> SquadsOrClassFeed(
                        isClassView = true,
                        joinedList = state.conversations.filter { it.type == "group" && it.metadata?.get("focus")?.jsonPrimitive?.contentOrNull == "Class" },
                        suggestedList = state.campusClasses.filter { !it.isMember },
                        state = state,
                        storage = storage,
                        t = t,
                        onCreateNew = { Toast.makeText(context, "Class Creator arrives in Connect Step 2!", Toast.LENGTH_SHORT).show() },
                        onChatClick = onOpenChat,
                        onJoinSquad = onJoinSquad
                    )
                }
            }
        }

        // Standard Connect FAB (Discover Peers)
        FloatingActionButton(
            onClick = onOpenDiscovery,
            containerColor = colors.accentTeal,
            contentColor = Color(0xFF0C0C0C),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .size(56.dp)
        ) {
            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Discover Peers", modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun OrbiterNavChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .then(
                    if (active) Modifier.border(2.dp, colors.accentTeal, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) colors.accentTeal else colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        if (active) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = colors.accentTeal,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MessagesFeedList(
    state: LinkUpUiState,
    storage: SessionStorage,
    t: (String, String) -> String,
    onMironClick: () -> Unit,
    onNotesClick: () -> Unit,
    onChatClick: (ConversationSummary) -> Unit
) {
    val colors = LinkUpTheme.colors
    val notesDraft = remember(state.connectDraftTick) { storage.getDraftPreview("my_notes") }
    val dmAndGroups = remember(state.conversations) {
        state.conversations
            .filter { it.type == "dm" || it.type == "group" }
            .sortedByDescending { it.lastMessageAt ?: it.createdAt.orEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Miron Pinned Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF2A2A2A), colors.surface))
                    )
                    .border(1.dp, colors.accentTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onMironClick)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF30BDA6), colors.accentTeal))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF0C0C0C), modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Miron", color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = t("connect_miron_typewriter", "Ask me anything about your courses..."),
                        color = colors.linkoinGold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // My Notes Pinned Card
        item {
            val notesConv = state.conversations.firstOrNull { it.type == "notes" }
            val subText = if (notesDraft.isNotBlank()) {
                notesDraft
            } else {
                notesConv?.lastMessageText?.takeIf { it.isNotBlank() }
                    ?: t("my_notes_subtitle", "Save thoughts, files, or links here...")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentTeal.copy(alpha = 0.06f))
                    .border(1.dp, colors.accentTeal.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onNotesClick)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(colors.accentTeal),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = Color(0xFF0C0C0C), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(t("my_notes", "My Notes"), color = colors.accentTeal, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                    Row {
                        if (notesDraft.isNotBlank()) {
                            Text(t("connect_draft_prefix", "Draft: "), color = Color(0xFFFF6B6B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = subText,
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        items(dmAndGroups, key = { it.conversationId }) { chat ->
            val isDm = chat.type == "dm"
            val focus = chat.metadata?.get("focus")?.jsonPrimitive?.contentOrNull
            val isClass = !isDm && focus == "Class"
            val title = if (isDm) (chat.otherUserName ?: "Classmate") else (chat.title ?: "Squad")
            val isLive = !isDm && isSessionLive(chat.metadata, state.onlineUsers, state.presenceSynced)
            val isOnline = isDm && !chat.otherUserId.isNullOrBlank() && chat.otherUserId in state.onlineUsers
            val draft = remember(state.connectDraftTick, chat.conversationId) {
                storage.getDraftPreview(
                    chat.conversationId,
                    if (isDm && !chat.otherUserId.isNullOrBlank()) "dm_${chat.otherUserId}" else null
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .clickable { onChatClick(chat) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(50.dp)) {
                    if (isDm) {
                        AsyncImage(
                            model = chat.otherUserAvatar?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(title),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                        if (isOnline) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentTeal)
                                    .border(2.dp, colors.surface, CircleShape)
                            )
                        }
                    } else {
                        val shape = if (isClass) RoundedCornerShape(12.dp) else CircleShape
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(shape)
                                .background(
                                    if (isClass) Color(0xFF1E293B) else Color(0xFF101818)
                                )
                                .border(
                                    if (isLive) 2.dp else 1.5.dp,
                                    when {
                                        isLive -> colors.accentTeal
                                        isClass -> Color(0x5960A5FA)
                                        else -> colors.accentTeal.copy(alpha = 0.35f)
                                    },
                                    shape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!chat.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = chat.avatarUrl,
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (isClass) Icons.Rounded.School else Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = if (isClass) Color(0xFF60A5FA) else colors.accentTeal,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                                .size(18.dp)
                                .clip(if (isClass) RoundedCornerShape(5.dp) else CircleShape)
                                .background(if (isClass) Color(0xFF2563EB) else colors.accentTeal)
                                .border(1.5.dp, colors.surface, if (isClass) RoundedCornerShape(5.dp) else CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isClass) Icons.Rounded.School else Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = if (isClass) Color.White else Color(0xFF0C0C0C),
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = title,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isDm) {
                            val pillColor = if (isClass) Color(0xFF60A5FA) else colors.accentTeal
                            Text(
                                text = if (isClass) "CLASS" else (focus?.uppercase() ?: "SQUAD"),
                                color = pillColor,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(pillColor.copy(alpha = 0.14f))
                                    .border(0.8.dp, pillColor.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row {
                        if (draft.isNotBlank()) {
                            Text(t("connect_draft_prefix", "Draft: "), color = Color(0xFFFF6B6B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = draft.ifBlank {
                                chat.lastMessageText?.takeIf { it.isNotBlank() }
                                    ?: if (isDm) t("connect_no_messages_yet", "No messages yet") else t("connect_group_established", "Group established")
                            },
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = DateUtils.formatMessageTime(chat.lastMessageAt),
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                    if (chat.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentTeal)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (chat.unreadCount > 99) "99+" else "${chat.unreadCount}",
                                color = Color(0xFF0C0C0C),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SquadsOrClassFeed(
    isClassView: Boolean,
    joinedList: List<ConversationSummary>,
    suggestedList: List<SuggestedSquadItem>,
    state: LinkUpUiState,
    storage: SessionStorage,
    t: (String, String) -> String,
    onCreateNew: () -> Unit,
    onChatClick: (ConversationSummary) -> Unit,
    onJoinSquad: (String) -> Unit
) {
    val colors = LinkUpTheme.colors
    val sortedJoined = remember(joinedList) {
        joinedList.sortedByDescending { it.lastMessageAt ?: it.createdAt.orEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isClassView) t("your_classes", "Your Classes") else t("your_groups", "Your Groups"),
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentTeal)
                        .clickable(onClick = onCreateNew)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${t("new", "New")} ${if (isClassView) t("class_singular", "Class") else t("group_singular", "Group")}",
                        color = Color.Black,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (sortedJoined.isEmpty()) {
            item {
                Text(
                    text = if (isClassView) {
                        t("connect_no_classes_joined", "You haven't joined any official classes yet.")
                    } else {
                        t("connect_no_groups_joined", "You haven't joined any academic groups yet.")
                    },
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp)
                )
            }
        } else {
            items(sortedJoined, key = { it.conversationId }) { chat ->
                val isLive = isSessionLive(chat.metadata, state.onlineUsers, state.presenceSynced)
                val shape = if (isClassView) RoundedCornerShape(12.dp) else CircleShape
                val draft = remember(state.connectDraftTick, chat.conversationId) { storage.getDraftPreview(chat.conversationId) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .clickable { onChatClick(chat) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(shape)
                            .background(if (isClassView) Color(0xFF1E293B) else Color(0xFF101818))
                            .border(if (isLive) 2.dp else 1.5.dp, if (isLive) colors.accentTeal else colors.border, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!chat.avatarUrl.isNullOrBlank()) {
                            AsyncImage(model = chat.avatarUrl, contentDescription = chat.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(
                                imageVector = if (isClassView) Icons.Rounded.School else Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = if (isClassView) Color(0xFF60A5FA) else colors.accentTeal
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chat.title ?: "Group", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = draft.ifBlank {
                                chat.lastMessageText?.takeIf { it.isNotBlank() }
                                    ?: if (isClassView) t("connect_class_established", "Class established") else t("connect_group_established", "Group established")
                            },
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(DateUtils.formatMessageTime(chat.lastMessageAt), color = colors.textSecondary, fontSize = 11.sp)
                        if (chat.unreadCount > 0) {
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier.clip(CircleShape).background(colors.accentTeal).padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("${chat.unreadCount}", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Delimiter
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
                Text(
                    text = if (isClassView) t("campus_classes", "Campus Classes") else t("suggested_groups", "Suggested Groups"),
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = colors.border)
            }
        }

        if (suggestedList.isEmpty()) {
            item {
                Text(
                    text = if (isClassView) {
                        t("connect_no_campus_classes", "No new classes available on your campus right now.")
                    } else {
                        t("connect_no_suggested_groups", "No public study groups available right now.")
                    },
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                )
            }
        } else {
            items(suggestedList, key = { it.conversationId }) { item ->
                val shape = if (isClassView) RoundedCornerShape(12.dp) else CircleShape
                val isJoining = state.joiningSquadId == item.conversationId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(shape)
                            .background(if (isClassView) Color(0xFF1E293B) else Color(0xFF101818)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!item.avatarUrl.isNullOrBlank()) {
                            AsyncImage(model = item.avatarUrl, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(
                                imageVector = if (isClassView) Icons.Rounded.School else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (isClassView) Color(0xFF60A5FA) else colors.accentTeal
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (isClassView && item.relevanceScore >= 5) {
                                val badge = if (item.relevanceScore >= 10) t("sq_friend_badge", "Friend") else t("sq_dept_badge", "Department")
                                val clr = if (item.relevanceScore >= 10) colors.warning else colors.accentTeal
                                Text(
                                    text = badge,
                                    color = clr,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(clr.copy(alpha = 0.14f)).padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isClassView && !item.ownerName.isNullOrBlank()) {
                                t("connect_by_owner", "By {owner}").replace("{owner}", item.ownerName)
                            } else {
                                t("members_count", "{count} Members").replace("{count}", "${item.memberCount}")
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentTeal.copy(alpha = 0.12f))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable(enabled = !isJoining) { onJoinSquad(item.conversationId) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isJoining) {
                            CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Text(t("join", "Join"), color = colors.accentTeal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (isClassView) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.02f))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = t("connect_cant_find_class", "Can't find your class section?"),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onCreateNew, shape = RoundedCornerShape(8.dp)) {
                        Text(t("connect_create_class_prompt", "Create it and invite your batchmates"), color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}