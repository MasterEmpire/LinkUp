package com.linkup.app.ui.connect

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.DiscoveryPeerItem
import com.linkup.app.data.GlobalSearchItem
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.components.SleekBadge
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import java.net.URLEncoder

fun avatarFallbackUrl(name: String?): String =
    "https://ui-avatars.com/api/?name=${URLEncoder.encode(name?.takeIf { it.isNotBlank() } ?: "U", "UTF-8")}&background=1e1e1e&color=3ee4c0"

@Composable
fun DiscoveryScreen(
    currentUserId: String,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onStartChat: (DiscoveryPeerItem) -> Unit,
    onOpenSearch: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var suggestions by remember { mutableStateOf<List<DiscoveryPeerItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(currentUserId) {
        loading = true
        supabase.fetchSocialDiscovery(currentUserId).onSuccess { suggestions = it }
        loading = false
    }

    BackHandler { onClose() }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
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
            Text(
                text = t("discovery_peers_title", "Discover Peers"),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bg.copy(alpha = 0.6f))
                    .border(1.dp, colors.border, CircleShape)
                    .bounceClick(onClick = onOpenSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(LinkUpIcons.Search, contentDescription = "Search", tint = colors.textPrimary, modifier = Modifier.size(17.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = colors.accentTeal.copy(alpha = 0.12f),
                            accentGlow = colors.accentTeal
                        )
                        .bounceClick(onClick = onOpenSearch)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accentTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(LinkUpIcons.Search, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = t("discovery_global_search", "Global Search"),
                            color = colors.accentTeal,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = t("discovery_find_prompt", "Find users or public groups"),
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accentTeal)
                    }
                }
            } else if (suggestions.isEmpty()) {
                item {
                    Text(
                        text = t("discovery_empty", "No new suggestions right now."),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
                    )
                }
            } else {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = t("discovery_suggested_classmates", "Suggested Classmates").uppercase(),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                items(suggestions, key = { it.id }) { peer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(18.dp), containerColor = colors.surfaceElevated)
                            .bounceClick { onStartChat(peer) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = peer.avatarUrl?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(peer.fullName),
                            contentDescription = peer.fullName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.dp, colors.border, CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = peer.fullName ?: peer.username ?: "Student",
                                color = colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val (badgeText, badgeFg) = when (peer.tier) {
                                    1 -> t("discovery_tier_classmate", "Classmate") to colors.accentTeal
                                    2 -> t("discovery_tier_campus", "Campus") to colors.purpleGlow
                                    else -> t("discovery_tier_global", "Global") to colors.textSecondary
                                }
                                SleekBadge(text = badgeText.uppercase(), accent = badgeFg)
                                Text(
                                    text = "@${peer.username.orEmpty()}",
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = LinkUpIcons.Send,
                            contentDescription = "Message",
                            tint = colors.accentTeal,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalSearchOverlay(
    currentUserId: String,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onSelectUser: (GlobalSearchItem) -> Unit,
    onSelectGroup: (GlobalSearchItem) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GlobalSearchItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(400L)
        supabase.globalNetworkSearch(query, currentUserId).onSuccess { results = it }
        searching = false
    }

    BackHandler { onClose() }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceElevated)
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
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.accentTeal.copy(alpha = 0.6f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LinkUpIcons.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = t("sq_global_search_ph", "Search names, usernames, or groups..."),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(colors.accentTeal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searching) {
                    CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else if (query.isNotEmpty()) {
                    Icon(
                        imageVector = LinkUpIcons.X,
                        contentDescription = "Clear",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp).clickable { query = "" }
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (query.isNotBlank() && results.isEmpty() && !searching) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(14.dp), containerColor = colors.liveRed.copy(alpha = 0.1f), accentGlow = colors.liveRed)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = t("sq_global_not_found", "No users or groups found matching \"{query}\".")
                                .replace("{query}", query),
                            color = colors.liveRed,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            items(results, key = { "${it.type}_${it.id}" }) { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surfaceElevated)
                        .bounceClick {
                            onClose()
                            if (res.type == "user") onSelectUser(res) else onSelectGroup(res)
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (res.type == "user") {
                        AsyncImage(
                            model = res.avatarUrl?.takeIf { it.isNotBlank() } ?: avatarFallbackUrl(res.title),
                            contentDescription = res.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(LinkUpIcons.Users, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = res.title,
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (res.type == "user") "@${res.subtitle.orEmpty()}" else res.subtitle.orEmpty(),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val statusLabel = if (res.type == "user") {
                        if (res.isMember) t("sq_connected", "Connected") else t("sq_connect", "Connect")
                    } else {
                        if (res.isMember) t("joined", "Joined") else t("join", "Join")
                    }
                    SleekBadge(
                        text = statusLabel,
                        accent = if (res.isMember) colors.accentTeal else colors.textSecondary
                    )
                }
            }
        }
    }
}