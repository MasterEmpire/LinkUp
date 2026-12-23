package com.linkup.app.ui.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.SupabaseClient
import com.linkup.app.ui.LinkUpUiState
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

@Composable
fun ProfileScreen(
    state: LinkUpUiState,
    supabase: SupabaseClient,
    t: (String, String) -> String,
    onRefreshProfile: () -> Unit,
    onOpenEditor: (String?) -> Unit,
    onOpenPrivacy: (String?) -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenPremium: () -> Unit,
    onWave2Toast: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val profile = state.userProfile
    val completion = state.profileCompletion
    val score = completion.score.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = 360f * (score / 100f),
        animationSpec = tween(durationMillis = 850),
        label = "profileCompletionSweep"
    )
    var showAvatarViewer by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.id) {
        onRefreshProfile()
    }

    val avatarUrl = profile?.avatarUrl?.takeIf { it.isNotBlank() }
        ?: profileAvatarFallbackUrl(profile?.fullName, 512)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp)
    ) {
        // --- HERO BANNER + AVATAR COMPLETION RING ---
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = LinkUpConfig.PROFILE_BANNER_URL,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.25f), colors.bg)
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 56.dp, start = 18.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(112.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 6.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.14f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW)
                            )
                            drawArc(
                                brush = Brush.linearGradient(
                                    listOf(colors.accentTeal, colors.linkoinGold)
                                ),
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }

                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(94.dp)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .border(3.dp, colors.bg, CircleShape)
                                .clickable { showAvatarViewer = true }
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 6.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (score == 100) colors.accentTeal else Color(0xFF0F1014))
                                .border(
                                    width = 1.8.dp,
                                    color = colors.accentTeal,
                                    shape = RoundedCornerShape(99.dp)
                                )
                                .padding(horizontal = 9.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (score == 100) {
                                Icon(
                                    LinkUpIcons.Check,
                                    contentDescription = "Complete",
                                    tint = Color(0xFF06090B),
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Text(
                                    text = "$score%",
                                    color = colors.accentTeal,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    val next = completion.nextAction
                    if (next != null && score < 100) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(colors.surfaceElevated)
                                .border(1.2.dp, colors.accentTeal, RoundedCornerShape(99.dp))
                                .bounceClick {
                                    when (next.type) {
                                        "password" -> onOpenPrivacy("password")
                                        "telegram" -> onOpenPrivacy("telegram")
                                        "editor" -> onOpenEditor(next.target)
                                        else -> onOpenEditor(null)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when (next.type) {
                                    "password" -> LinkUpIcons.Key
                                    "telegram" -> LinkUpIcons.Send
                                    else -> LinkUpIcons.Edit3
                                },
                                contentDescription = null,
                                tint = colors.accentTeal,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = next.label,
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (next.badge.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.accentTeal.copy(alpha = 0.2f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = next.badge,
                                        color = colors.accentTeal,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else if (score == 100) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                .border(1.dp, colors.accentTeal, RoundedCornerShape(99.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                LinkUpIcons.ShieldCheck,
                                contentDescription = null,
                                tint = colors.accentTeal,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = t("profile_completed_100", "100% Completed"),
                                color = colors.accentTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile?.fullName?.takeIf { it.isNotBlank() }
                                ?: t("profile_student_fallback", "Student"),
                            color = colors.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile?.isPro == true) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.linkoinGold.copy(alpha = 0.18f))
                                    .border(1.dp, colors.linkoinGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    LinkUpIcons.Crown,
                                    contentDescription = "Pro",
                                    tint = colors.linkoinGold,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    if (!profile?.username.isNullOrBlank()) {
                        Text(
                            text = "@${profile!!.username}",
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(2.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val credits = profile?.linkoinBalance ?: 0
                        HeroStatPill(
                            icon = LinkUpIcons.Coins,
                            iconTint = colors.linkoinGold,
                            borderTint = colors.border,
                            text = "$credits ${if (credits == 1) t("credit_singular", "Credit") else t("credits", "Credits")}",
                            onClick = null
                        )
                        val ptsText = state.observatoryRating?.let { "$it ${t("obs_pts", "pts")}" }
                            ?: "-- ${t("obs_pts", "pts")}"
                        HeroStatPill(
                            icon = LinkUpIcons.BarChart2,
                            iconTint = colors.accentTeal,
                            borderTint = colors.accentTeal.copy(alpha = 0.38f),
                            text = ptsText,
                            onClick = { onWave2Toast(t("study_analytics", "Study Analytics")) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // --- PORTAL CARDS ---
        Column(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PortalCard(
                icon = LinkUpIcons.BarChart2,
                iconTint = colors.accentTeal,
                title = t("study_analytics", "Study Analytics"),
                subtitle = t("study_analytics_desc", "View your study stats and global rank"),
                borderGradient = listOf(colors.accentTeal.copy(alpha = 0.55f), colors.purpleGlow.copy(alpha = 0.35f)),
                containerBrush = null,
                onClick = { onWave2Toast(t("study_analytics", "Study Analytics")) }
            )

            PortalCard(
                icon = LinkUpIcons.Award,
                iconTint = colors.linkoinGold,
                title = t("tasks_rewards", "Tasks & Rewards"),
                subtitle = t("tasks_rewards_desc", "Complete daily tasks to earn Credits"),
                borderGradient = listOf(colors.linkoinGold.copy(alpha = 0.6f), Color(0xFFE67E22).copy(alpha = 0.35f)),
                containerBrush = null,
                onClick = { onWave2Toast(t("tasks_rewards", "Tasks & Rewards")) }
            )

            val premiumBrush = if (colors.isDark) {
                Brush.linearGradient(
                    listOf(Color(0xFF231605), Color(0xFF140A23))
                )
            } else {
                Brush.linearGradient(
                    listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7))
                )
            }
            PortalCard(
                icon = LinkUpIcons.Crown,
                iconTint = if (colors.isDark) Color(0xFFF1C40F) else Color(0xFFD97706),
                title = t("linkup_premium", "LinkUp Premium"),
                subtitle = t("linkup_premium_sub", "Upgrade to unlimited AI & Archives"),
                borderGradient = listOf(Color(0xFFF1C40F).copy(alpha = 0.7f), Color(0xFF9B59B6).copy(alpha = 0.45f)),
                containerBrush = premiumBrush,
                titleColor = if (colors.isDark) Color(0xFFF7DC6F) else Color(0xFFB45309),
                subtitleColor = if (colors.isDark) Color(0xFFD5C39A) else Color(0xFF92400E),
                onClick = onOpenPremium
            )
        }

        Spacer(Modifier.height(26.dp))

        // --- SETTINGS LIST ---
        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = colors.surface
                )
        ) {
            SettingsRow(
                icon = LinkUpIcons.Edit3,
                label = t("account_settings", "Account Settings"),
                onClick = { onOpenEditor(null) }
            )
            HorizontalDivider(color = colors.border)
            SettingsRow(
                icon = LinkUpIcons.ShieldCheck,
                label = t("privacy_security", "Privacy & Security"),
                onClick = { onOpenPrivacy(null) }
            )
            HorizontalDivider(color = colors.border)
            SettingsRow(
                icon = LinkUpIcons.Palette,
                label = t("appearance", "Appearance"),
                trailingMeta = "${if (state.theme == "dark") "Dark" else "Light"} • ${if (state.language == "am") "አማርኛ" else "EN"}",
                onClick = onOpenAppearance
            )
            HorizontalDivider(color = colors.border)
            SettingsRow(
                icon = LinkUpIcons.Info,
                label = t("support_about", "Support & About"),
                onClick = onOpenSupport
            )
            HorizontalDivider(color = colors.border)
            SettingsRow(
                icon = LinkUpIcons.LogOut,
                label = t("logout", "Log Out"),
                tintOverride = colors.liveRed,
                showChevron = false,
                onClick = onSignOut
            )
        }
    }

    if (showAvatarViewer) {
        Dialog(
            onDismissRequest = { showAvatarViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { showAvatarViewer = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            showAvatarViewer = false
                            onOpenEditor("avatar")
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colors.accentTeal.copy(alpha = 0.18f))
                            .border(1.dp, colors.accentTeal.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(LinkUpIcons.Edit3, contentDescription = "Edit Photo", tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { showAvatarViewer = false },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    ) {
                        Icon(LinkUpIcons.X, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Fullscreen Avatar",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {}
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    icon: ImageVector,
    iconTint: Color,
    borderTint: Color,
    text: String,
    onClick: (() -> Unit)?
) {
    val colors = LinkUpTheme.colors
    val baseMod = Modifier
        .clip(RoundedCornerShape(99.dp))
        .background(colors.surfaceElevated.copy(alpha = 0.9f))
        .border(1.dp, borderTint, RoundedCornerShape(99.dp))
    val mod = if (onClick != null) baseMod.bounceClick(onClick = onClick) else baseMod
    Row(
        modifier = mod.padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            color = colors.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PortalCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    borderGradient: List<Color>,
    containerBrush: Brush?,
    titleColor: Color? = null,
    subtitleColor: Color? = null,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (containerBrush != null) Modifier.background(containerBrush)
                else Modifier.background(colors.surface)
            )
            .border(1.2.dp, Brush.linearGradient(borderGradient), shape)
            .bounceClick(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(iconTint.copy(alpha = 0.22f), colors.bg.copy(alpha = 0.4f))
                    )
                )
                .border(1.dp, iconTint.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(28.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                color = titleColor ?: colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = subtitleColor ?: colors.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
        }
        Icon(
            LinkUpIcons.ChevronRight,
            contentDescription = null,
            tint = iconTint.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    trailingMeta: String? = null,
    tintOverride: Color? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tintOverride ?: colors.textSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = tintOverride ?: colors.textPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!trailingMeta.isNullOrBlank()) {
            Text(
                text = trailingMeta,
                color = colors.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        if (showChevron) {
            Icon(
                LinkUpIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}