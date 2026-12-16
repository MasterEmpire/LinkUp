package com.linkup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.ui.LinkUpUiState
import com.linkup.app.ui.components.SleekBadge
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

@Composable
fun ModulePlaceholderScreen(
    title: String,
    subtitle: String,
    phaseLabel: String
) {
    val colors = LinkUpTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(26.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = colors.accentTeal
                )
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SleekBadge(text = phaseLabel, accent = colors.accentTeal)
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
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
}

@Composable
fun ProfileShellScreen(
    state: LinkUpUiState,
    t: (String, String) -> String,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val profile = state.userProfile

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(24.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = colors.accentTeal
                )
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = profile?.avatarUrl ?: "",
                contentDescription = "Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(colors.bg)
                    .border(2.dp, colors.accentTeal, CircleShape)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile?.fullName ?: "Scholar",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${profile?.username ?: "pending"} • ${profile?.level ?: "Division V"}",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                SleekBadge(
                    text = "${profile?.linkoinBalance ?: 0} Credits",
                    accent = colors.linkoinGold
                )
            }
        }

        ProfileActionRow(
            icon = if (colors.isDark) LinkUpIcons.Sun else LinkUpIcons.Moon,
            title = if (colors.isDark) "Switch to Light Mode" else "Switch to Dark Mode",
            subtitle = if (colors.isDark) t("theme_dark_desc", "Obsidian dark palette") else t("theme_light_desc", "Clean daylight palette"),
            onClick = onToggleTheme
        )

        ProfileActionRow(
            icon = LinkUpIcons.Globe,
            title = if (state.language == "en") "Language: English" else "ቋንቋ: አማርኛ",
            subtitle = if (state.language == "en") "Tap to switch to አማርኛ" else "Tap to switch to English",
            onClick = onToggleLanguage
        )

        Spacer(Modifier.weight(1f))

        SleekPrimaryButton(
            text = t("logout", "Log Out"),
            onClick = onSignOut,
            containerColor = colors.liveRed.copy(alpha = 0.16f),
            contentColor = colors.liveRed,
            leadingIcon = LinkUpIcons.LogOut,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sleekCard(shape = RoundedCornerShape(18.dp), containerColor = colors.surfaceElevated)
            .bounceClick(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accentTeal.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.textSecondary, fontSize = 12.sp)
        }
        Icon(LinkUpIcons.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
    }
}