package com.linkup.app.ui.miron

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.MironThread
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekSecondaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils

internal fun cleanMironThreadTitle(rawTitle: String?): String {
    if (rawTitle.isNullOrBlank()) return "New Conversation"
    val inquiry = Regex("""\[Textbook Inquiry:\s*([^|\]]+)""", RegexOption.IGNORE_CASE).find(rawTitle)
    if (inquiry != null) return inquiry.groupValues[1].trim()
    val quote = Regex("""\[Book Quote:\s*([^|(\]]+)""", RegexOption.IGNORE_CASE).find(rawTitle)
    if (quote != null) return "${quote.groupValues[1].trim()} Excerpt"
    val quiz = Regex("""\[Quiz Submission:\s*([^\]]+)]""", RegexOption.IGNORE_CASE).find(rawTitle)
    if (quiz != null) return "${quiz.groupValues[1].trim()} Quiz"
    return rawTitle.replace(Regex("""^\[[^\]]+]\s*"""), "").trim().ifBlank { rawTitle }
}

private fun formatThreadRelativeTime(iso: String?, t: (String, String) -> String): String {
    val ms = DateUtils.parseIsoMillis(iso) ?: return ""
    val mins = ((System.currentTimeMillis() - ms) / 60_000L).coerceAtLeast(0L)
    val hrs = mins / 60
    return when {
        mins < 1 -> t("common_just_now", "Just now")
        mins < 60 -> t("common_minutes_ago", "{m}m ago").replace("{m}", "$mins")
        hrs < 24 -> t("common_hours_ago", "{h}h ago").replace("{h}", "$hrs")
        else -> DateUtils.formatMessageTime(iso)
    }
}

@Composable
fun MironThreadSidebar(
    threads: List<MironThread>,
    activeThreadId: String?,
    t: (String, String) -> String,
    onSelectThread: (MironThread) -> Unit,
    onNewThread: () -> Unit,
    onDeleteThread: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var pendingDelete by remember { mutableStateOf<MironThread?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable(onClick = onClose)
    ) {
        Column(
            modifier = Modifier
                .width(305.dp)
                .fillMaxHeight()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(LinkUpIcons.Sparkles, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(18.dp))
                    Text(
                        text = t("miron_history", "Miron History"),
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.bg.copy(alpha = 0.6f))
                        .border(1.dp, colors.border, CircleShape)
                ) {
                    Icon(LinkUpIcons.X, contentDescription = "Close", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                }
            }
            HorizontalDivider(color = colors.border)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentTeal.copy(alpha = 0.12f))
                    .border(1.dp, colors.accentTeal, RoundedCornerShape(14.dp))
                    .bounceClick {
                        onNewThread()
                        onClose()
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LinkUpIcons.Plus, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = t("miron_new_chat", "New Conversation"),
                    color = colors.accentTeal,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (threads.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = t("miron_no_threads", "No previous study threads."),
                        color = colors.textSecondary,
                        fontSize = 13.5.sp,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp)
                ) {
                    items(threads, key = { it.id }) { thread ->
                        val active = thread.id == activeThreadId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active) colors.accentTeal.copy(alpha = 0.12f)
                                    else colors.bg.copy(alpha = 0.45f)
                                )
                                .border(
                                    1.dp,
                                    if (active) colors.accentTeal else colors.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onSelectThread(thread)
                                    onClose()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = cleanMironThreadTitle(thread.title),
                                    color = if (active) colors.textPrimary else colors.textPrimary.copy(alpha = 0.9f),
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!thread.courseCode.isNullOrBlank()) {
                                        Text(
                                            text = thread.courseCode.uppercase(),
                                            color = colors.accentTeal,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.accentTeal.copy(alpha = 0.14f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = formatThreadRelativeTime(thread.lastMessageAt ?: thread.createdAt, t),
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            IconButton(
                                onClick = { pendingDelete = thread },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    LinkUpIcons.Trash2,
                                    contentDescription = "Delete Thread",
                                    tint = colors.textSecondary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        SleekModalDialog(
            onDismissRequest = { pendingDelete = null },
            icon = LinkUpIcons.Trash2,
            iconTint = colors.liveRed,
            eyebrow = "CONFIRM",
            title = t("miron_delete_thread", "Delete Thread"),
            body = {
                Text(
                    text = "Delete \"${cleanMironThreadTitle(target.title)}\" permanently?",
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("common_delete", "Delete"),
                    containerColor = colors.liveRed,
                    contentColor = Color.White,
                    onClick = {
                        pendingDelete = null
                        onDeleteThread(target.id)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SleekSecondaryButton(
                    text = t("common_cancel", "Cancel"),
                    contentColor = colors.textSecondary,
                    onClick = { pendingDelete = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}