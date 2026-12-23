package com.linkup.app.ui.profile

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

@Composable
fun AppearanceScreen(
    currentTheme: String,
    currentLanguage: String,
    t: (String, String) -> String,
    onSelectTheme: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    BackHandler { onClose() }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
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
                Icon(LinkUpIcons.ChevronLeft, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Text(
                text = t("appearance", "Appearance"),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("theme_mode", "Theme Mode").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                AppearanceOptionCard(
                    icon = LinkUpIcons.Moon,
                    emoji = null,
                    title = t("theme_dark", "Dark Mode"),
                    subtitle = t("theme_dark_desc", "OLED-friendly dark palette"),
                    active = currentTheme == "dark",
                    onClick = { onSelectTheme("dark") }
                )
                AppearanceOptionCard(
                    icon = LinkUpIcons.Sun,
                    emoji = null,
                    title = t("theme_light", "Light Mode"),
                    subtitle = t("theme_light_desc", "High-contrast clean daylight palette"),
                    active = currentTheme == "light",
                    onClick = { onSelectTheme("light") }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("language", "Display Language").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
                AppearanceOptionCard(
                    icon = null,
                    emoji = "🇺🇸",
                    title = "English",
                    subtitle = null,
                    active = currentLanguage == "en",
                    onClick = { onSelectLanguage("en") }
                )
                AppearanceOptionCard(
                    icon = null,
                    emoji = "🇪🇹",
                    title = "አማርኛ",
                    subtitle = null,
                    active = currentLanguage == "am",
                    onClick = { onSelectLanguage("am") }
                )
            }
        }
    }
}

@Composable
private fun AppearanceOptionCard(
    icon: ImageVector?,
    emoji: String?,
    title: String,
    subtitle: String?,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sleekCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = if (active) colors.accentTeal.copy(alpha = 0.08f) else colors.surface,
                accentGlow = if (active) colors.accentTeal else null
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (active && icon != null) colors.accentTeal else colors.surfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) Color(0xFF06090B) else colors.accentTeal,
                    modifier = Modifier.size(21.dp)
                )
            } else if (emoji != null) {
                Text(emoji, fontSize = 22.sp)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = colors.textSecondary, fontSize = 12.sp)
            }
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (active) colors.accentTeal else Color.Transparent)
                .border(
                    width = 2.dp,
                    color = if (active) colors.accentTeal else colors.textSecondary.copy(alpha = 0.35f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (active) {
                Icon(LinkUpIcons.Check, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(14.dp))
            }
        }
    }
}