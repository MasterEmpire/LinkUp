package com.linkup.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.AppTab
import com.linkup.app.data.ExtractedDeadline
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.LiveStudySession
import com.linkup.app.ui.LinkUpUiState
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import java.net.URLEncoder

@Composable
fun HomeScreen(
    state: LinkUpUiState,
    t: (String, String) -> String,
    onNavigateTab: (AppTab) -> Unit,
    onOpenMiron: (String?) -> Unit,
    onShowSoonToast: (String) -> Unit
) {
    val colors = LinkUpTheme.colors
    val profile = state.userProfile
    val firstName = profile?.fullName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Scholar"
    val streak = profile?.currentStreak ?: 0
    var mironQuery by remember { mutableStateOf("") }
    var selectedDeadline by remember { mutableStateOf<ExtractedDeadline?>(null) }

    val hour = remember { DateUtils.currentLocalHour() }
    val (greetingKey, punctuation) = remember(hour) {
        when {
            hour in 0..3 -> "greeting_midnight" to "?"
            hour in 4..6 -> "greeting_early" to "?"
            hour in 7..11 -> "greeting_morning" to "."
            hour in 12..16 -> "greeting_afternoon" to "."
            hour in 17..20 -> "greeting_evening" to "."
            else -> "greeting_late" to "?"
        }
    }
    val heroImageUrl = remember(hour) {
        when {
            hour < 12 -> "https://images.unsplash.com/photo-1500382017468-9049fed747ef?auto=format&fit=crop&w=1200&q=80"
            hour < 18 -> "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1200&q=80"
            else -> "https://images.unsplash.com/photo-1475924156734-496f6cac6ec1?auto=format&fit=crop&w=1200&q=80"
        }
    }
    val avatarUrl = remember(profile?.avatarUrl, profile?.fullName) {
        profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: "https://ui-avatars.com/api/?name=${URLEncoder.encode(profile?.fullName ?: "Scholar", "UTF-8")}&background=1e1e1e&color=42d7b8"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Hero Banner + Overlay Top Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(255.dp)
            ) {
                AsyncImage(
                    model = heroImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x730C0C0C),
                                    Color(0x260C0C0C),
                                    colors.bg
                                )
                            )
                        )
                )

                // Top App Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${t(greetingKey, "Hello")}, $firstName$punctuation",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(2.dp, colors.accentTeal, CircleShape)
                                .clickable { onOpenMiron(null) }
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
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onShowSoonToast("Activity Hub coming in Phase 2") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            if (state.unreadCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(colors.liveRed)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (state.unreadCount > 9) "9+" else "${state.unreadCount}",
                                        color = Color.White,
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(2.dp, colors.accentTeal, CircleShape)
                                .clickable { onNavigateTab(AppTab.PROFILE) }
                        )
                    }
                }

                // Hero Streak Summary
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    val streakTitle = if (streak > 0) {
                        t("streak_active", "{streak} Day Streak").replace("{streak}", "$streak") + " \uD83D\uDD25"
                    } else {
                        t("streak_zero", "Start Your Streak") + " \uD83D\uDD25"
                    }
                    val streakSub = if (streak > 0) {
                        t("streak_sub_active", "Your daily learning consistency is on fire.")
                    } else {
                        t("streak_sub_zero", "Complete a study session today to start your streak.")
                    }
                    Text(
                        text = streakTitle,
                        color = if (colors.isDark) Color.White else colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = streakSub,
                        color = if (colors.isDark) Color(0xFFD1D5DB) else colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Interactive "Ask Miron" Quick Dock
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.accentTeal.copy(alpha = 0.3f), RoundedCornerShape(99.dp))
                        .clickable { if (mironQuery.isBlank()) onOpenMiron(null) }
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = LinkUpConfig.MIRON_AVATAR_URL,
                        contentDescription = "Miron",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, colors.accentTeal, CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (mironQuery.isEmpty()) {
                            Text(
                                text = t("miron_dock_placeholder", "Ask Miron a formula, concept, or question..."),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = mironQuery,
                            onValueChange = { mironQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(colors.accentTeal),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (mironQuery.isNotBlank()) {
                                        val q = mironQuery.trim()
                                        mironQuery = ""
                                        onOpenMiron(q)
                                    }
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (mironQuery.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal)
                                .clickable {
                                    val q = mironQuery.trim()
                                    mironQuery = ""
                                    onOpenMiron(q)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Send",
                                tint = Color(0xFF0C0C0C),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                .clickable { onShowSoonToast("Miron Live Voice arrives in Phase 5") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice",
                                tint = colors.accentTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        QuickChip(
                            icon = Icons.Rounded.AutoAwesome,
                            label = t("home_summarize_chapter", "Summarize Chapter"),
                            onClick = { onOpenMiron("Explain the key concepts of our current course chapters") }
                        )
                    }
                    item {
                        QuickChip(
                            icon = Icons.Rounded.Psychology,
                            label = t("home_quiz_me", "Quiz Me"),
                            onClick = { onOpenMiron("Generate 5 practice quiz questions from my textbooks") }
                        )
                    }
                    item {
                        QuickChip(
                            icon = Icons.Rounded.TrackChanges,
                            label = t("home_recall_training", "Recall Training"),
                            onClick = { onNavigateTab(AppTab.STUDY) }
                        )
                    }
                }
            }
        }

        // Coming Up Section (Real Deadlines OR Promo Cards)
        item {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t("coming_up", "Coming Up").uppercase(),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                    if (state.deadlines.isNotEmpty()) {
                        val badge = if (state.deadlines.size == 1) {
                            t("home_deadline_due", "1 Deadline Due")
                        } else {
                            t("home_deadlines_due", "{count} Deadlines Due")
                                .replace("{count}", "${state.deadlines.size}")
                        }
                        Text(
                            text = badge,
                            color = colors.accentTeal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (state.deadlines.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.deadlines, key = { it.id }) { item ->
                            DeadlineCard(
                                item = item,
                                t = t,
                                onClick = { selectedDeadline = item }
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (profile?.classId.isNullOrBlank()) {
                            item {
                                PromoCard(
                                    icon = Icons.Rounded.Groups,
                                    accent = colors.accentTeal,
                                    title = t("link_class_title", "Link Your Class"),
                                    desc = t("link_class_desc", "Connect your section to receive automated assignment deadlines."),
                                    onClick = { onNavigateTab(AppTab.CONNECT) }
                                )
                            }
                        }
                        item {
                            PromoCard(
                                icon = Icons.Rounded.PlayArrow,
                                accent = colors.accentTeal,
                                title = t("learn_linkup", "Learn LinkUp"),
                                desc = t("learn_linkup_desc", "Watch a quick guided tour of the platform's features."),
                                onClick = { onShowSoonToast("Guided tour player coming next") }
                            )
                        }
                        item {
                            PromoCard(
                                icon = Icons.Rounded.MonetizationOn,
                                accent = colors.linkoinGold,
                                title = t("earn_credits", "Earn Credits"),
                                desc = t("earn_credits_desc", "Complete verification and referral missions to collect Credits."),
                                onClick = { onNavigateTab(AppTab.PROFILE) }
                            )
                        }
                        item {
                            PromoCard(
                                icon = Icons.Rounded.WorkspacePremium,
                                accent = colors.linkoinGold,
                                title = t("linkup_premium", "LinkUp Premium"),
                                desc = t("linkup_premium_desc", "Unlock unlimited Miron AI, Exam Archives, & Audio Stages."),
                                badge = "PRO",
                                onClick = { onShowSoonToast("Premium upgrade overlay coming in Phase 2") }
                            )
                        }
                        item {
                            PromoCard(
                                icon = Icons.Rounded.VerifiedUser,
                                accent = Color(0xFF00D2FF),
                                title = t("about_us", "Learn About Us"),
                                desc = t("about_us_desc", "Built by students, for students. Discover the mission behind LinkUp."),
                                onClick = { onShowSoonToast("Support & About coming in Phase 2") }
                            )
                        }
                    }
                }
            }
        }

        // Live Now Carousel
        if (!state.liveSessionsLoading && state.liveStudySessions.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(top = 24.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.liveRed)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = t("live_now", "Live Now").uppercase(),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        val countLabel = if (state.liveStudySessions.size == 1) {
                            t("home_active_room_single", "1 Active Room")
                        } else {
                            t("home_active_rooms_plural", "{count} Active Rooms")
                                .replace("{count}", "${state.liveStudySessions.size}")
                        }
                        Text(
                            text = countLabel,
                            color = colors.accentTeal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(state.liveStudySessions, key = { it.id }) { session ->
                            LiveStageOrb(
                                session = session,
                                t = t,
                                onClick = { onNavigateTab(AppTab.CONNECT) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedDeadline?.let { deadline ->
        AlertDialog(
            onDismissRequest = { selectedDeadline = null },
            containerColor = colors.surface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.formatChannelTitle(deadline.channelName ?: deadline.eventType),
                        color = colors.accentTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { selectedDeadline = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = deadline.title,
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = deadline.description?.takeIf { it.isNotBlank() }
                            ?: t("home_no_details", "No additional details provided."),
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.accentTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = DateUtils.formatEventDisplay(deadline.eventDate),
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedDeadline = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentTeal,
                        contentColor = Color(0xFF0C0C0C)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t("btn_got_it", "Got It"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DeadlineCard(
    item: ExtractedDeadline,
    t: (String, String) -> String,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val cd = remember(item.eventDate) { DateUtils.computeCountdown(item.eventDate) }
    val borderColor = if (cd.isUrgent) colors.warning else colors.border
    val unitLabel = t(cd.unitKey, "{count} left").replace("{count}", "${cd.number}")

    Column(
        modifier = Modifier
            .width(240.dp)
            .height(145.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.glassBg)
            .border(if (cd.isUrgent) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (item.eventType == "deadline") Icons.Rounded.HourglassBottom else Icons.Rounded.Event,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = DateUtils.formatChannelTitle(item.channelName ?: item.eventType),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "${cd.number}",
                color = if (cd.isUrgent) colors.warning else colors.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = unitLabel,
                color = colors.textSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
private fun PromoCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    desc: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Box(
        modifier = Modifier
            .width(265.dp)
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                        colors.surface
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(20.dp)
    ) {
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge,
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = desc,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveStageOrb(
    session: LiveStudySession,
    t: (String, String) -> String,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Column(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF30BDA6), Color(0xFF0D9488), Color(0xFF064E3B))
                        )
                    )
                    .border(3.dp, colors.accentTeal, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(colors.liveRed)
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "LIVE",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = session.courseName?.takeIf { it.isNotBlank() } ?: "Study Room",
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (session.participantCount > 0) {
                "${session.participantCount} ${t("home_attending", "attending")}"
            } else {
                t("home_join_stage", "Join Stage")
            },
            color = colors.accentTeal,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}