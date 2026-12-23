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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.data.ReferralItem
import com.linkup.app.data.ReferralMilestoneItem
import com.linkup.app.data.ReferralMilestonesResponse
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.StreakMissionData
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.TargetTgGroup
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.SleekModalDialog
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.bounceClick
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import com.linkup.app.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder

private fun formatRelativeJoined(iso: String?): String {
    val ms = DateUtils.parseIsoMillis(iso) ?: return ""
    val mins = ((System.currentTimeMillis() - ms) / 60_000L).coerceAtLeast(0L)
    if (mins < 60) return "${mins}m ago"
    val hrs = mins / 60
    if (hrs < 24) return "${hrs}h ago"
    return "${hrs / 24}d ago"
}

@Composable
fun MissionControlScreen(
    userProfile: UserProfile,
    userId: String,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onProfileChanged: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeTab by remember { mutableStateOf("daily") } // daily | network | milestones
    var noticeModal by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) } // title, msg, success

    // Daily / Telegram Mission states
    var tgMissionState by remember { mutableStateOf("loading") } // loading | unverified | unclaimed | claimed
    var isClaimingTg by remember { mutableStateOf(false) }

    var targetGroups by remember { mutableStateOf<List<TargetTgGroup>>(emptyList()) }
    var groupsLoading by remember { mutableStateOf(true) }
    var groupsError by remember { mutableStateOf(false) }
    val groupStates = remember { mutableStateMapOf<String, String>() } // id -> join | verify | claimed
    var verifyingGroupId by remember { mutableStateOf<String?>(null) }

    // Referral Network states
    var referrals by remember { mutableStateOf<List<ReferralItem>>(emptyList()) }
    var loadingReferrals by remember { mutableStateOf(false) }
    var milestonesData by remember { mutableStateOf<ReferralMilestonesResponse?>(null) }
    var claimingTier by remember { mutableStateOf<Int?>(null) }
    var copySuccess by remember { mutableStateOf(false) }

    // Streak Milestone states
    var streakLoading by remember { mutableStateOf(false) }
    var streakData by remember { mutableStateOf<StreakMissionData?>(null) }
    var isClaimingStreak by remember { mutableStateOf(false) }

    fun refreshDailyMissions() {
        scope.launch {
            val freshProfile = supabase.fetchProfile(userId).getOrNull() ?: userProfile
            val hasTgReward = supabase.hasLinkoinTransaction("tg_verify_reward_$userId")
            tgMissionState = when {
                hasTgReward -> "claimed"
                freshProfile.registeredWithTelegram -> "unclaimed"
                else -> "unverified"
            }

            groupsLoading = true
            groupsError = false
            val cached = storage.loadTargetTgGroups()
            val groupsRes = if (cached != null) Result.success(cached) else supabase.fetchTargetTgGroups().also { r ->
                r.getOrNull()?.let { storage.saveTargetTgGroups(it) }
            }
            val claimedKeys = supabase.fetchClaimedGroupTxKeys(userId)

            groupsRes.onSuccess { list ->
                targetGroups = list
                list.forEach { g ->
                    val cleanHandleKey = g.handle.replace(Regex("[^a-zA-Z0-9_]"), "").lowercase()
                    val groupKey = "tg_group_join_reward_${cleanHandleKey}_$userId"
                    val legacyKey = "tg_group_join_reward_$userId"
                    if (groupKey in claimedKeys || legacyKey in claimedKeys) {
                        groupStates[g.id] = "claimed"
                    } else if (groupStates[g.id] == null) {
                        groupStates[g.id] = "join"
                    }
                }
            }.onFailure {
                groupsError = true
                targetGroups = emptyList()
            }
            groupsLoading = false
        }
    }

    fun loadReferralsAndMilestones() {
        scope.launch {
            loadingReferrals = true
            supabase.fetchMyReferrals().onSuccess { referrals = it }
            supabase.fetchReferralMilestones().onSuccess { milestonesData = it }
            loadingReferrals = false
        }
    }

    fun loadStreakMission() {
        scope.launch {
            streakLoading = true
            supabase.fetchCurrentStreakMission().onSuccess { streakData = it }
            streakLoading = false
        }
    }

    LaunchedEffect(userId) { refreshDailyMissions() }

    LaunchedEffect(activeTab) {
        when (activeTab) {
            "network" -> loadReferralsAndMilestones()
            "milestones" -> loadStreakMission()
        }
    }

    // Re-check verification status automatically when returning from Telegram/browser
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = tgMissionState == "unverified" || groupStates.values.any { it == "verify" }
                if (pending) refreshDailyMissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler { onClose() }

    val baseSite = LinkUpConfig.TELEGRAM_REDIRECT_URI.trimEnd('/')
    val referralLink = if (!userProfile.username.isNullOrBlank()) "$baseSite?ref=${userProfile.username}" else ""
    val shareMessage = "Yo! Join me on LinkUp for freshman prep, university exam pavilion archives, and 24/7 AI tutoring with Miron. Use my link to get started:\n"

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("tasks_rewards", "Tasks & Rewards"),
                color = colors.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.bg.copy(alpha = 0.6f))
                    .border(1.dp, colors.border, CircleShape)
            ) {
                Icon(LinkUpIcons.X, contentDescription = "Close", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
            }
        }

        // 3-Way Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf(
                "daily" to t("missions_tab_daily", "Daily"),
                "network" to t("missions_tab_network", "Network"),
                "milestones" to t("missions_tab_milestones", "Milestones")
            ).forEach { (key, label) ->
                val active = activeTab == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.accentTeal else Color.Transparent)
                        .clickable { activeTab = key }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color(0xFF06090B) else colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                "daily" -> {
                    // Secure Identity Mission Card
                    MissionTaskCard(
                        iconBg = Color(0xFF29A9EA).copy(alpha = 0.14f),
                        iconTint = Color(0xFF29A9EA),
                        icon = LinkUpIcons.TelegramLogo,
                        title = t("mission_secure_identity", "Secure Identity"),
                        subtitle = t("mission_link_phone", "Link & verify your phone"),
                        reward = 50,
                        dimmed = false,
                        actionContent = {
                            when {
                                tgMissionState == "loading" || isClaimingTg -> {
                                    CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                }
                                tgMissionState == "unverified" -> {
                                    MissionActionPill(
                                        label = t("missions_verify", "Verify"),
                                        bg = Color(0xFF29A9EA).copy(alpha = 0.16f),
                                        fg = Color(0xFF29A9EA),
                                        border = Color(0xFF29A9EA).copy(alpha = 0.5f),
                                        onClick = {
                                            isClaimingTg = true
                                            scope.launch {
                                                supabase.initTelegramOidcLink()
                                                    .onSuccess { authUrl -> openExternalUrl(context, authUrl) }
                                                    .onFailure { err ->
                                                        noticeModal = Triple("Verification Failed", err.message ?: "Failed to initiate verification.", false)
                                                    }
                                                isClaimingTg = false
                                            }
                                        }
                                    )
                                }
                                tgMissionState == "unclaimed" -> {
                                    MissionActionPill(
                                        label = t("missions_claim", "Claim"),
                                        bg = colors.linkoinGold,
                                        fg = Color(0xFF06090B),
                                        border = colors.linkoinGold,
                                        onClick = {
                                            isClaimingTg = true
                                            scope.launch {
                                                supabase.claimTelegramVerificationReward()
                                                    .onSuccess {
                                                        tgMissionState = "claimed"
                                                        onProfileChanged()
                                                        noticeModal = Triple(
                                                            t("missions_reward_claimed", "Reward Claimed!"),
                                                            t("missions_tg_reward_msg", "You have received +50 LinkUp Credits for verifying your identity."),
                                                            true
                                                        )
                                                    }
                                                    .onFailure { err ->
                                                        noticeModal = Triple(
                                                            t("missions_claim_failed", "Claim Failed"),
                                                            err.message ?: "Failed to claim reward.",
                                                            false
                                                        )
                                                    }
                                                isClaimingTg = false
                                            }
                                        }
                                    )
                                }
                                else -> {
                                    MissionDoneBadge()
                                }
                            }
                        }
                    )

                    // Dynamic Community Group Missions
                    when {
                        groupsLoading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(shape = RoundedCornerShape(16.dp), containerColor = colors.surface)
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(color = Color(0xFF29A9EA), strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(t("missions_loading_community", "Loading community missions..."), color = colors.textSecondary, fontSize = 13.sp)
                            }
                        }
                        groupsError || targetGroups.isEmpty() -> {
                            MissionTaskCard(
                                iconBg = colors.surfaceElevated,
                                iconTint = colors.textSecondary,
                                icon = LinkUpIcons.AlertCircle,
                                title = t("missions_community_unavail", "Community Tasks Unavailable"),
                                subtitle = t("missions_community_unavail_desc", "Group reward missions are temporarily unavailable. Check back soon."),
                                reward = null,
                                dimmed = true,
                                actionContent = {}
                            )
                        }
                        else -> {
                            targetGroups.forEach { group ->
                                val isLocked = tgMissionState == "unverified"
                                val status = groupStates[group.id] ?: "join"
                                val isVerifying = verifyingGroupId == group.id
                                MissionTaskCard(
                                    iconBg = Color(0xFF29A9EA).copy(alpha = 0.14f),
                                    iconTint = Color(0xFF29A9EA),
                                    icon = LinkUpIcons.Users,
                                    title = t("missions_join_group", "Join {name}").replace("{name}", group.title?.takeIf { it.isNotBlank() } ?: group.handle),
                                    subtitle = if (isLocked) {
                                        t("missions_requires_verify", "Requires Identity Verification")
                                    } else {
                                        t("missions_join_group", "Join {name}").replace("{name}", group.handle)
                                    },
                                    reward = group.reward,
                                    dimmed = isLocked,
                                    actionContent = {
                                        when {
                                            isLocked -> {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(colors.surfaceElevated)
                                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                                ) {
                                                    Icon(LinkUpIcons.Lock, contentDescription = "Locked", tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            status == "join" -> {
                                                MissionActionPill(
                                                    label = t("missions_join", "Join"),
                                                    bg = Color(0xFF29A9EA).copy(alpha = 0.16f),
                                                    fg = Color(0xFF29A9EA),
                                                    border = Color(0xFF29A9EA).copy(alpha = 0.5f),
                                                    onClick = {
                                                        val url = group.url?.takeIf { it.isNotBlank() } ?: "https://t.me/${group.handle.removePrefix("@")}"
                                                        openExternalUrl(context, url)
                                                        groupStates[group.id] = "verify"
                                                    }
                                                )
                                            }
                                            status == "verify" -> {
                                                if (isVerifying) {
                                                    CircularProgressIndicator(color = colors.linkoinGold, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                                } else {
                                                    MissionActionPill(
                                                        label = t("missions_verify", "Verify"),
                                                        bg = colors.linkoinGold,
                                                        fg = Color(0xFF06090B),
                                                        border = colors.linkoinGold,
                                                        onClick = {
                                                            verifyingGroupId = group.id
                                                            scope.launch {
                                                                supabase.verifyTgGroupJoin(group.id, group.handle)
                                                                    .onSuccess {
                                                                        groupStates[group.id] = "claimed"
                                                                        onProfileChanged()
                                                                        noticeModal = Triple(
                                                                            t("missions_completed_title", "Mission Completed!"),
                                                                            t("missions_group_reward_msg", "Membership verified in {handle}! +{reward} Credits added to your account.")
                                                                                .replace("{handle}", group.handle)
                                                                                .replace("{reward}", "${group.reward}"),
                                                                            true
                                                                        )
                                                                    }
                                                                    .onFailure { err ->
                                                                        noticeModal = Triple(
                                                                            t("missions_membership_verify", "Membership Verification"),
                                                                            err.message ?: "Make sure you have joined ${group.handle}.",
                                                                            false
                                                                        )
                                                                    }
                                                                verifyingGroupId = null
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            else -> MissionDoneBadge()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                "network" -> {
                    val completedCount = milestonesData?.completedCount ?: 0
                    val milestones = milestonesData?.milestones?.takeIf { it.isNotEmpty() } ?: listOf(
                        ReferralMilestoneItem(3, "1 Month Free", false, false),
                        ReferralMilestoneItem(7, "1 Semester Free", false, false),
                        ReferralMilestoneItem(15, "1 Year Free", false, false)
                    )

                    // Hero Referral Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    if (colors.isDark) listOf(Color(0xFF231807), Color(0xFF14111D))
                                    else listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7))
                                )
                            )
                            .border(1.2.dp, colors.linkoinGold.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(LinkUpIcons.Crown, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(22.dp))
                            Text(
                                text = t("mission_invite_friends", "Invite Friends, Get Free Gold"),
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = t("mission_invite_desc", "Invite verified classmates to unlock up to a full year of LinkUp Gold for free!"),
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )

                        milestones.forEach { m ->
                            val pct = (completedCount.toFloat() / m.tier.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            val isClaiming = claimingTier == m.tier
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.bg.copy(alpha = 0.55f))
                                    .border(
                                        1.dp,
                                        when {
                                            m.isClaimed -> colors.accentTeal.copy(alpha = 0.5f)
                                            m.isUnlocked -> colors.linkoinGold
                                            else -> colors.border
                                        },
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${m.tier} ${t("missions_friends_tag", "Friends")}", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(m.durationLabel, color = colors.linkoinGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colors.border)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(pct)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (m.isClaimed) colors.accentTeal else colors.linkoinGold)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${minOf(completedCount, m.tier)} / ${m.tier}",
                                        color = colors.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp
                                    )
                                    when {
                                        m.isClaimed -> {
                                            Text("✓ ${t("ref_claimed", "Claimed")}", color = colors.accentTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        m.isUnlocked -> {
                                            if (isClaiming) {
                                                CircularProgressIndicator(color = colors.linkoinGold, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                            } else {
                                                MissionActionPill(
                                                    label = t("ref_claim_gold", "Claim Gold"),
                                                    bg = colors.linkoinGold,
                                                    fg = Color(0xFF06090B),
                                                    border = colors.linkoinGold,
                                                    onClick = {
                                                        claimingTier = m.tier
                                                        scope.launch {
                                                            supabase.claimReferralMilestone(m.tier)
                                                                .onSuccess { duration ->
                                                                    loadReferralsAndMilestones()
                                                                    onProfileChanged()
                                                                    noticeModal = Triple(
                                                                        t("missions_gold_unlocked", "LinkUp Gold Unlocked! 👑"),
                                                                        t("missions_gold_unlocked_msg", "Congratulations! You unlocked {duration} of LinkUp Gold for free!")
                                                                            .replace("{duration}", duration),
                                                                        true
                                                                    )
                                                                }
                                                                .onFailure { err ->
                                                                    noticeModal = Triple(
                                                                        t("missions_claim_failed", "Claim Failed"),
                                                                        err.message ?: "Failed to claim milestone.",
                                                                        false
                                                                    )
                                                                }
                                                            claimingTier = null
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                        else -> {
                                            Text(t("missions_in_progress", "In Progress"), color = colors.textSecondary, fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Referral Link Copy Box
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.bg.copy(alpha = 0.7f))
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = referralLink.ifBlank { t("common_loading", "Loading link...") },
                                color = colors.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (copySuccess) colors.accentTeal else colors.accentTeal.copy(alpha = 0.16f))
                                    .bounceClick(enabled = referralLink.isNotBlank()) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Referral Link", referralLink))
                                        copySuccess = true
                                        Toast.makeText(context, t("common_copied", "Copied"), Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            delay(2000)
                                            copySuccess = false
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (copySuccess) LinkUpIcons.Check else LinkUpIcons.Copy,
                                    contentDescription = "Copy",
                                    tint = if (copySuccess) Color(0xFF06090B) else colors.accentTeal,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    if (copySuccess) t("common_copied", "Copied") else t("common_copy", "Copy"),
                                    color = if (copySuccess) Color(0xFF06090B) else colors.accentTeal,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Share Buttons
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF29A9EA))
                                    .bounceClick(enabled = referralLink.isNotBlank()) {
                                        val u = URLEncoder.encode(referralLink, "UTF-8")
                                        val txt = URLEncoder.encode(shareMessage, "UTF-8")
                                        openExternalUrl(context, "https://t.me/share/url?url=$u&text=$txt")
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(LinkUpIcons.TelegramLogo, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Telegram", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF25D366))
                                    .bounceClick(enabled = referralLink.isNotBlank()) {
                                        val txt = URLEncoder.encode("$shareMessage $referralLink", "UTF-8")
                                        openExternalUrl(context, "https://api.whatsapp.com/send?text=$txt")
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(LinkUpIcons.WhatsappLogo, contentDescription = null, tint = Color(0xFF06090B), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", color = Color(0xFF06090B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Squad Network List
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            t("missions_squad_network", "Squad Network").uppercase(),
                            color = colors.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            t("missions_invites_count", "{count} Invites").replace("{count}", "${referrals.size}"),
                            color = colors.accentTeal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    when {
                        loadingReferrals -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(t("missions_syncing", "Syncing Ledger..."), color = colors.textSecondary, fontSize = 13.sp)
                            }
                        }
                        referrals.isEmpty() -> {
                            Text(
                                text = t("missions_empty_network_gold", "Your network is currently empty.\nShare your link to start unlocking Gold!"),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                            )
                        }
                        else -> {
                            referrals.forEach { ref ->
                                val isDone = ref.status == "completed"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sleekCard(shape = RoundedCornerShape(14.dp), containerColor = colors.surface)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = ref.refereeAvatar?.takeIf { it.isNotBlank() } ?: profileAvatarFallbackUrl(ref.refereeName, 128),
                                        contentDescription = ref.refereeName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(40.dp).clip(CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ref.refereeName} (@${ref.refereeUsername})",
                                            color = colors.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = t("missions_joined_time", "Joined {time}").replace("{time}", formatRelativeJoined(ref.createdAt)),
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background((if (isDone) colors.accentTeal else colors.warning).copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            if (isDone) LinkUpIcons.CheckCircle else LinkUpIcons.Hourglass,
                                            contentDescription = null,
                                            tint = if (isDone) colors.accentTeal else colors.warning,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            if (isDone) t("missions_verified_badge", "Verified") else t("missions_pending", "Pending"),
                                            color = if (isDone) colors.accentTeal else colors.warning,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "milestones" -> {
                    when {
                        streakLoading -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(color = Color(0xFFFFAB40), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(t("missions_checking_logs", "Checking Logs..."), color = colors.textSecondary, fontSize = 13.sp)
                            }
                        }
                        streakData == null || streakData?.status == "maxed_out" -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(shape = RoundedCornerShape(18.dp), containerColor = colors.surface)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(LinkUpIcons.Trophy, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(34.dp))
                                Text("All Streak Milestones Claimed!", color = colors.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                Text("Keep your streak burning — you've conquered every quest so far.", color = colors.textSecondary, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                            }
                        }
                        else -> {
                            val sd = streakData!!
                            val claimable = sd.status == "claimable"
                            val pct = (sd.current.toFloat() / sd.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sleekCard(
                                        shape = RoundedCornerShape(18.dp),
                                        containerColor = colors.surface,
                                        accentGlow = if (claimable) colors.accentTeal else Color(0xFFFFAB40).copy(alpha = 0.5f)
                                    )
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFFFAB40).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(LinkUpIcons.Flame, contentDescription = null, tint = Color(0xFFFFAB40), modifier = Modifier.size(21.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = t("missions_streak_quest", "{target}-Day Streak Quest").replace("{target}", "${sd.target}"),
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (claimable) {
                                                t("missions_streak_claimable", "Milestone achieved! Claim your reward.")
                                            } else {
                                                t("missions_streak_progress", "Log in daily to build consistency.")
                                            },
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(LinkUpIcons.Coins, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(13.dp))
                                            Text("${sd.reward}", color = colors.linkoinGold, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                        if (isClaimingStreak) {
                                            CircularProgressIndicator(color = colors.accentTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        } else {
                                            MissionActionPill(
                                                label = if (claimable) t("missions_claim", "Claim") else t("missions_in_progress", "In Progress"),
                                                bg = if (claimable) colors.linkoinGold else colors.surfaceElevated,
                                                fg = if (claimable) Color(0xFF06090B) else colors.textSecondary,
                                                border = if (claimable) colors.linkoinGold else colors.border,
                                                enabled = claimable,
                                                onClick = {
                                                    isClaimingStreak = true
                                                    scope.launch {
                                                        supabase.claimStreakMilestone(sd.target)
                                                            .onSuccess {
                                                                onProfileChanged()
                                                                loadStreakMission()
                                                                noticeModal = Triple(
                                                                    t("missions_milestone_claimed", "Milestone Claimed!"),
                                                                    t("missions_streak_reward_msg", "Streak quest completed! +{reward} Credits awarded.").replace("{reward}", "${sd.reward}"),
                                                                    true
                                                                )
                                                            }
                                                            .onFailure { err ->
                                                                noticeModal = Triple(
                                                                    t("missions_claim_failed", "Claim Failed"),
                                                                    err.message ?: "Failed to claim streak milestone.",
                                                                    false
                                                                )
                                                            }
                                                        isClaimingStreak = false
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(colors.bg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(pct)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (claimable) colors.accentTeal else Color(0xFFFFAB40))
                                    )
                                }

                                Text(
                                    text = t("missions_days_count", "{current} / {target} Days")
                                        .replace("{current}", "${sd.current}")
                                        .replace("{target}", "${sd.target}"),
                                    color = colors.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    noticeModal?.let { (title, msg, isSuccess) ->
        SleekModalDialog(
            onDismissRequest = { noticeModal = null },
            icon = if (isSuccess) LinkUpIcons.CheckCircle else LinkUpIcons.AlertCircle,
            iconTint = if (isSuccess) colors.accentTeal else colors.liveRed,
            eyebrow = if (isSuccess) "REWARD" else "NOTICE",
            title = title,
            body = {
                Text(
                    text = msg,
                    color = colors.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            },
            actions = {
                SleekPrimaryButton(
                    text = t("btn_got_it", "Got It"),
                    onClick = { noticeModal = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

@Composable
private fun MissionTaskCard(
    iconBg: Color,
    iconTint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    reward: Int?,
    dimmed: Boolean,
    actionContent: @Composable () -> Unit
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sleekCard(
                shape = RoundedCornerShape(16.dp),
                containerColor = if (dimmed) colors.surface.copy(alpha = 0.65f) else colors.surface
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (dimmed) colors.textSecondary else colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.textSecondary, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (reward != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(LinkUpIcons.Coins, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(12.dp))
                    Text("$reward", color = colors.linkoinGold, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            actionContent()
        }
    }
}

@Composable
private fun MissionActionPill(
    label: String,
    bg: Color,
    fg: Color,
    border: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MissionDoneBadge() {
    val colors = LinkUpTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.accentTeal.copy(alpha = 0.16f))
            .border(1.dp, colors.accentTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Icon(LinkUpIcons.Check, contentDescription = "Claimed", tint = colors.accentTeal, modifier = Modifier.size(14.dp))
    }
}