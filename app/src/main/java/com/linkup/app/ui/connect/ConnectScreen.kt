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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.linkup.app.ui.components.SleekBadge
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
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
    onCreateGroup: (String) -> Unit,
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
                        .background(colors.accentTeal.copy(alpha = 0.14f))
                        .border(0.5.dp, colors.accentTeal.copy(alpha = 0.5f))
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
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.5f))
                            .bounceClick(onClick = onCancelForward),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.X, contentDescription = "Cancel", tint = colors.accentTeal, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .border(0.5.dp, colors.border)
                    .then(if (state.forwardTarget == null) Modifier.statusBarsPadding() else Modifier)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t("social_hub", "Connect"),
                        color = colors.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.bg.copy(alpha = 0.6f))
                                .border(1.dp, colors.border, CircleShape)
                                .bounceClick(onClick = onOpenSearch),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Search, contentDescription = "Search", tint = colors.textPrimary, modifier = Modifier.size(17.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, colors.accentTeal, CircleShape)
                                .bounceClick(onClick = onOpenMiron)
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
                                .background(colors.bg.copy(alpha = 0.6f))
                                .border(1.dp, colors.border, CircleShape)
                                .bounceClick { Toast.makeText(context, "Activity Hub coming in Phase 2", Toast.LENGTH_SHORT).show() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Bell, contentDescription = "Notifications", tint = colors.textPrimary, modifier = Modifier.size(17.dp))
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
                                        color = Color(0xFF06090B),
                                        fontSize = 8.5.sp,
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
                                .border(1.5.dp, colors.specularBorder, CircleShape)
                                .bounceClick { onNavigateTab(AppTab.PROFILE) }
                        )
                    }
                }

                // 3-Way Pill Nav (Messages | Groups | Class)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrbiterNavChip(
                        icon = LinkUpIcons.Send,
                        label = t("messages", "Messages"),
                        active = pagerState.currentPage == 0,
                        onClick = { scope.launch { pagerState.animateScrollToPage(0) } }
                    )
                    OrbiterNavChip(
                        icon = LinkUpIcons.Layers,
                        label = t("groups", "Groups"),
                        active = pagerState.currentPage == 1,
                        onClick = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )
                    OrbiterNavChip(
                        icon = LinkUpIcons.Users,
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
                        onCreateNew = { onCreateGroup("academic") },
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
                        onCreateNew = { onCreateGroup("class") },
                        onChatClick = onOpenChat,
                        onJoinSquad = onJoinSquad
                    )
                }
            }
        }

        // Sleek Floating Discover Peers FAB above frosted bottom dock
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 96.dp)
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accentTeal)
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .bounceClick(onClick = onOpenDiscovery),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LinkUpIcons.MessageCircle,
                contentDescription = "Discover Peers",
                tint = Color(0xFF06090B),
                modifier = Modifier.size(23.dp)
            )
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
            .sleekCard(
                shape = RoundedCornerShape(99.dp),
                containerColor = if (active) colors.accentTeal.copy(alpha = 0.16f) else colors.bg.copy(alpha = 0.55f),
                accentGlow = if (active) colors.accentTeal else null
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) colors.accentTeal else colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        if (active) {
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = colors.accentTeal,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Miron Pinned Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sleekCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = colors.accentTeal
                    )
                    .background(
                        Brush.linearGradient(listOf(colors.accentTeal.copy(alpha = 0.10f), Color.Transparent))
                    )
                    .bounceClick(onClick = onMironClick)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF3EE4C0), Color(0xFF0D9488)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Miron", color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                        SleekBadge(text = "AI", accent = colors.accentTeal)
                    }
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
                    .sleekCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = colors.accentTeal.copy(alpha = 0.55f)
                    )
                    .bounceClick(onClick = onNotesClick)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accentTeal.copy(alpha = 0.16f))
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(LinkUpIcons.Bookmark, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(t("my_notes", "My Notes"), color = colors.accentTeal, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                    Row {
                        if (notesDraft.isNotBlank()) {
                            Text(t("connect_draft_prefix", "Draft: "), color = colors.liveRed, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                    .sleekCard(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.surfaceElevated,
                        accentGlow = if (isLive) colors.accentTeal else null
                    )
                    .bounceClick { onChatClick(chat) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(48.dp)) {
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
                                    .border(2.dp, colors.surfaceElevated, CircleShape)
                            )
                        }
                    } else {
                        val shape = if (isClass) RoundedCornerShape(13.dp) else CircleShape
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(shape)
                                .background(if (isClass) Color(0xFF1E293B) else Color(0xFF101818))
                                .border(
                                    if (isLive) 2.dp else 1.2.dp,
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
                                    imageVector = if (isClass) LinkUpIcons.GraduationCap else LinkUpIcons.Layers,
                                    contentDescription = null,
                                    tint = if (isClass) Color(0xFF60A5FA) else colors.accentTeal,
                                    modifier = Modifier.size(20.dp)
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
                                .border(1.5.dp, colors.surfaceElevated, if (isClass) RoundedCornerShape(5.dp) else CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isClass) LinkUpIcons.GraduationCap else LinkUpIcons.Users,
                                contentDescription = null,
                                tint = if (isClass) Color.White else Color(0xFF06090B),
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
                            SleekBadge(
                                text = if (isClass) "CLASS" else (focus?.uppercase() ?: "SQUAD"),
                                accent = pillColor
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row {
                        if (draft.isNotBlank()) {
                            Text(t("connect_draft_prefix", "Draft: "), color = colors.liveRed, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                                color = Color(0xFF06090B),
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 156.dp),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentTeal)
                        .bounceClick(onClick = onCreateNew)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(LinkUpIcons.Plus, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${t("new", "New")} ${if (isClassView) t("class_singular", "Class") else t("group_singular", "Group")}",
                        color = Color(0xFF06090B),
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
                        .sleekCard(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = colors.surfaceElevated,
                            accentGlow = if (isLive) colors.accentTeal else null
                        )
                        .bounceClick { onChatClick(chat) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(shape)
                            .background(if (isClassView) Color(0xFF1E293B) else Color(0xFF101818))
                            .border(if (isLive) 2.dp else 1.2.dp, if (isLive) colors.accentTeal else colors.border, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!chat.avatarUrl.isNullOrBlank()) {
                            AsyncImage(model = chat.avatarUrl, contentDescription = chat.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(
                                imageVector = if (isClassView) LinkUpIcons.GraduationCap else LinkUpIcons.Layers,
                                contentDescription = null,
                                tint = if (isClassView) Color(0xFF60A5FA) else colors.accentTeal,
                                modifier = Modifier.size(20.dp)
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
                                Text("${chat.unreadCount}", color = Color(0xFF06090B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                        .sleekCard(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = colors.surface,
                            accentGlow = colors.accentTeal.copy(alpha = 0.45f)
                        )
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
                                imageVector = if (isClassView) LinkUpIcons.GraduationCap else LinkUpIcons.Globe,
                                contentDescription = null,
                                tint = if (isClassView) Color(0xFF60A5FA) else colors.accentTeal,
                                modifier = Modifier.size(20.dp)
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
                                SleekBadge(text = badge, accent = clr)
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
                            .background(colors.accentTeal.copy(alpha = 0.14f))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .bounceClick(enabled = !isJoining) { onJoinSquad(item.conversationId) }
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
                        .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surface)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = t("connect_cant_find_class", "Can't find your class section?"),
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    SleekSecondaryButton(
                        text = t("connect_create_class_prompt", "Create it and invite your batchmates"),
                        onClick = onCreateNew,
                        contentColor = colors.accentTeal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}