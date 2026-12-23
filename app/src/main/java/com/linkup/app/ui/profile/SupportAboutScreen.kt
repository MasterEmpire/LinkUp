package com.linkup.app.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SupportAboutScreen(
    t: (String, String) -> String,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedEmail by remember { mutableStateOf<String?>(null) }

    BackHandler { onClose() }

    fun copyEmail(email: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Email", email))
        copiedEmail = email
        Toast.makeText(context, t("common_copied", "Copied!"), Toast.LENGTH_SHORT).show()
        scope.launch {
            delay(2000)
            if (copiedEmail == email) copiedEmail = null
        }
    }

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
                text = t("support_about", "Support & About"),
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            SupportInfoCard(
                sectionTitle = t("support_about_platform", "About the Platform"),
                cardTitle = t("support_what_is", "What is LinkUp?"),
                paragraphs = listOf(
                    t("sup_what_is_p1", "<strong>LinkUp</strong> is an academic platform built specifically for Ethiopian university students. It unifies course textbooks, past university examination archives, peer discussion groups, and interactive AI tutoring into a single, distraction-free environment."),
                    t("sup_what_is_p2", "Whether preparing for midterms, reviewing challenging textbook chapters with step-by-step mathematical derivations, or collaborating with classmates in live study sessions, LinkUp is designed to streamline your daily academic journey.")
                )
            )

            SupportInfoCard(
                sectionTitle = t("support_rollout", "Rollout & Testing Status"),
                cardTitle = t("sup_beta_title", "Freshman Beta Testing"),
                paragraphs = listOf(
                    t("sup_beta_p1", "LinkUp is currently in its active <strong>Beta Testing Phase</strong>, rolling out initially for <strong>Freshman students</strong> across Ethiopian universities in both Natural Science and Social Science streams."),
                    t("sup_beta_p2", "Starting with the universal freshman curriculum allows us to thoroughly test textbook navigation, past exam questions, and study algorithms with real student feedback."),
                    t("sup_beta_p3", "<strong>Upcoming Department Expansions:</strong> Standardized curriculum materials, senior exam collections, and specialized resources for upper-year departments are actively being prepared and will be deployed in upcoming releases.")
                )
            )

            SupportInfoCard(
                sectionTitle = t("privacy_security", "Privacy & Security"),
                cardTitle = t("support_privacy_pledge", "How Your Data is Handled"),
                paragraphs = listOf(
                    t("sup_priv_intro", "We take student privacy and account safety seriously. Here is our direct commitment to how information is stored and managed:")
                ),
                bullets = listOf(
                    t("sup_priv_li1", "<strong>Phone & Identity Verification:</strong> When you verify your phone number via Telegram, it is used strictly for identity confirmation, spam protection, and account recovery."),
                    t("sup_priv_li2", "<strong>Academic Privacy:</strong> You retain complete control over your profile and can opt out of the campus leaderboard at any time in Privacy & Security settings."),
                    t("sup_priv_li3", "<strong>Group & Communication Integrity:</strong> Private study groups are restricted to invited members only."),
                    t("sup_priv_li4", "<strong>No Third-Party Tracking:</strong> We do not track your activity across other websites or sell behavioral data to external companies.")
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("support_community_channels", "Help & Community Channels").uppercase(),
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 2.dp)
                )

                ContactChannelCard(
                    icon = LinkUpIcons.TelegramLogo,
                    iconTint = Color(0xFF29A9EA),
                    title = t("sup_comm_tg", "Official Community & Discussion"),
                    subtitle = "t.me/link_up_official",
                    isCopied = false,
                    onCopy = null,
                    onClick = { openExternalUrl(context, "https://t.me/link_up_official") }
                )

                ContactChannelCard(
                    icon = LinkUpIcons.Mail,
                    iconTint = colors.accentTeal,
                    title = t("sup_comm_tech", "Technical Support & Feedback"),
                    subtitle = "linkupteam03@gmail.com",
                    isCopied = copiedEmail == "linkupteam03@gmail.com",
                    onCopy = { copyEmail("linkupteam03@gmail.com") },
                    onClick = { openExternalUrl(context, "mailto:linkupteam03@gmail.com") }
                )

                ContactChannelCard(
                    icon = LinkUpIcons.Landmark,
                    iconTint = colors.accentTeal,
                    title = t("sup_comm_inst", "General & Institutional Inquiries"),
                    subtitle = "linkupofficialhub@gmail.com",
                    isCopied = copiedEmail == "linkupofficialhub@gmail.com",
                    onCopy = { copyEmail("linkupofficialhub@gmail.com") },
                    onClick = { openExternalUrl(context, "mailto:linkupofficialhub@gmail.com") }
                )
            }

            Text(
                text = "${t("sup_footer_v", "LinkUp Platform • Version 3.0 (Campus Edition)")}\n${t("sup_footer_sub", "Developed for university students across Ethiopia.")}",
                color = colors.textSecondary,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun SupportInfoCard(
    sectionTitle: String,
    cardTitle: String,
    paragraphs: List<String>,
    bullets: List<String> = emptyList()
) {
    val colors = LinkUpTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            sectionTitle.uppercase(),
            color = colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 2.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(cardTitle, color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            paragraphs.forEach { p ->
                Text(
                    text = parseBoldHtmlText(p),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
            bullets.forEach { b ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = colors.accentTeal, fontWeight = FontWeight.Bold)
                    Text(
                        text = parseBoldHtmlText(b),
                        color = colors.textSecondary,
                        fontSize = 12.8.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactChannelCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    isCopied: Boolean,
    onCopy: (() -> Unit)?,
    onClick: () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sleekCard(shape = RoundedCornerShape(14.dp), containerColor = colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.textSecondary, fontSize = 12.sp)
        }
        if (onCopy != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCopied) colors.accentTeal else colors.accentTeal.copy(alpha = 0.12f))
                    .border(1.dp, colors.accentTeal.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .bounceClick(onClick = onCopy)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    if (isCopied) LinkUpIcons.Check else LinkUpIcons.Copy,
                    contentDescription = "Copy",
                    tint = if (isCopied) Color(0xFF06090B) else colors.accentTeal,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Icon(LinkUpIcons.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
    }
}