package com.linkup.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linkup.app.data.ObservatoryData
import com.linkup.app.data.SessionStorage
import com.linkup.app.data.SupabaseClient
import com.linkup.app.data.UserProfile
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.components.GoldBadge
import com.linkup.app.ui.components.GoldBadgeSize
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

private data class StarPoint(val x: Float, val y: Float, val r: Float, val speed: Float)

@Composable
fun ObservatoryScreen(
    userProfile: UserProfile,
    userId: String,
    supabase: SupabaseClient,
    storage: SessionStorage,
    t: (String, String) -> String,
    onRatingUpdated: (Int) -> Unit,
    onClose: () -> Unit
) {
    val colors = LinkUpTheme.colors
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ObservatoryData?>(null) }
    var starTick by remember { mutableFloatStateOf(0f) }

    val stars = remember {
        val rng = Random(42)
        List(70) {
            StarPoint(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                r = 0.7f + rng.nextFloat() * 1.4f,
                speed = 0.0005f + rng.nextFloat() * 0.0014f
            )
        }
    }

    LaunchedEffect(colors.isDark) {
        if (!colors.isDark) return@LaunchedEffect
        while (true) {
            delay(33L)
            starTick += 1f
        }
    }

    LaunchedEffect(userId) {
        val (cached, isFresh) = storage.loadObservatoryData(userId)
        if (cached != null) {
            data = cached
            loading = false
            onRatingUpdated(cached.masteryRating)
            if (isFresh) return@LaunchedEffect
        } else {
            loading = true
        }
        supabase.fetchPersonalObservatoryData(userId)
            .onSuccess { res ->
                storage.saveObservatoryData(userId, res)
                data = res
                onRatingUpdated(res.masteryRating)
            }
        loading = false
    }

    BackHandler { onClose() }

    val animatedScore by animateIntAsState(
        targetValue = data?.masteryRating ?: 0,
        animationSpec = tween(durationMillis = 1000),
        label = "obsScore"
    )
    val animatedStreak by animateIntAsState(
        targetValue = data?.currentStreak ?: 0,
        animationSpec = tween(durationMillis = 900),
        label = "obsStreak"
    )

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        if (colors.isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                stars.forEach { s ->
                    val movedY = ((s.y - starTick * s.speed) % 1f + 1f) % 1f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = s.r * density,
                        center = Offset(s.x * w, movedY * h)
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = if (colors.isDark) 0.9f else 1f))
                    .border(0.5.dp, colors.border)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t("study_analytics", "Study Analytics"),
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

            if (loading && data == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentTeal)
                }
            } else {
                val obs = data ?: ObservatoryData()
                val weeklyBars = obs.weeklyVelocity
                val totalHours = weeklyBars.sumOf { min(max(it.hours, 0.0), 16.0) }
                val activeDays = weeklyBars.count { it.activeSeconds > 0 }
                val dailyAvg = totalHours / 7.0
                val activePct = ((activeDays / 7.0) * 100.0).roundToInt()
                val maxBarHours = max(weeklyBars.maxOfOrNull { min(max(it.hours, 0.0), 16.0) } ?: 0.0, 2.0)

                val animatedRingSweep by animateFloatAsState(
                    targetValue = 360f * (activePct / 100f),
                    animationSpec = tween(durationMillis = 850),
                    label = "habitRing"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Duo Stat Cards
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .sleekCard(
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = colors.accentTeal
                                )
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.accentTeal.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(LinkUpIcons.BarChart2, contentDescription = null, tint = colors.accentTeal, modifier = Modifier.size(19.dp))
                            }
                            Text(
                                text = "$animatedScore",
                                color = colors.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = t("observatory_score", "Study Score"),
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .sleekCard(
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = colors.surfaceElevated,
                                    accentGlow = Color(0xFFFFAB40)
                                )
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0xFFFFAB40).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(LinkUpIcons.Flame, contentDescription = null, tint = Color(0xFFFFAB40), modifier = Modifier.size(19.dp))
                            }
                            Text(
                                text = "$animatedStreak",
                                color = colors.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = t("observatory_streak", "Day Streak"),
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Campus Leaderboard Showcase
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(
                                shape = RoundedCornerShape(22.dp),
                                containerColor = colors.surfaceElevated,
                                accentGlow = colors.linkoinGold.copy(alpha = 0.7f)
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.linkoinGold.copy(alpha = 0.16f))
                                    .border(1.5.dp, colors.linkoinGold.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(LinkUpIcons.Trophy, contentDescription = null, tint = colors.linkoinGold, modifier = Modifier.size(23.dp))
                            }
                            Text(
                                text = t("campus_leaderboard", "Campus Leaderboard"),
                                color = colors.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val standing = obs.myStanding
                            val standingText = if (standing?.isHidden == true) {
                                t("leaderboard_hidden", "Rank: Hidden (Private)")
                            } else {
                                t("observatory_standing", "Rank #{rank} of {total} Students")
                                    .replace("{rank}", standing?.rank?.toString() ?: "--")
                                    .replace("{total}", standing?.totalScholars?.toString() ?: "--")
                            }
                            Text(
                                text = standingText,
                                color = if (standing?.isHidden == true) Color(0xFFFFAB40) else colors.accentTeal,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                t("observatory_top_scholars", "Top Scholars").uppercase(),
                                color = colors.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                t("observatory_score_label", "Score").uppercase(),
                                color = colors.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        HorizontalDivider(color = colors.border)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            obs.leaderboard.forEach { player ->
                                LeaderboardPlayerRow(
                                    rankLabel = when (player.rank) {
                                        1 -> "🥇"
                                        2 -> "🥈"
                                        3 -> "🥉"
                                        else -> "#${player.rank}"
                                    },
                                    name = if (player.isUser) t("obs_you", "You") else player.name,
                                    avatarUrl = player.avatarUrl?.takeIf { it.isNotBlank() } ?: profileAvatarFallbackUrl(player.name, 128),
                                    score = player.masteryRating,
                                    isUser = player.isUser,
                                    isPro = player.isPro,
                                    isTop3 = player.rank in 1..3,
                                    rankHighlightColor = when (player.rank) {
                                        1 -> Color(0xFFF1C40F)
                                        2 -> Color(0xFFCBD5E1)
                                        3 -> Color(0xFFEA580C)
                                        else -> colors.border
                                    },
                                    unlistedLabel = null,
                                    ptsLabel = t("obs_pts", "pts")
                                )
                            }

                            val myStanding = obs.myStanding
                            if (myStanding != null && !myStanding.isTop10) {
                                Text(
                                    text = "• • •",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                )
                                LeaderboardPlayerRow(
                                    rankLabel = if (myStanding.isHidden) "—" else "#${myStanding.rank ?: "--"}",
                                    name = t("obs_you", "You"),
                                    avatarUrl = myStanding.avatarUrl?.takeIf { it.isNotBlank() }
                                        ?: userProfile.avatarUrl?.takeIf { it.isNotBlank() }
                                        ?: profileAvatarFallbackUrl(myStanding.name ?: userProfile.fullName, 128),
                                    score = myStanding.masteryRating,
                                    isUser = true,
                                    isPro = myStanding.isPro || userProfile.isPro,
                                    isTop3 = false,
                                    rankHighlightColor = colors.accentTeal,
                                    unlistedLabel = if (myStanding.isHidden) t("observatory_unlisted", "(Unlisted)") else null,
                                    ptsLabel = t("obs_pts", "pts")
                                )
                            }
                        }
                    }

                    // Weekly Study Analytics
                    Text(
                        text = t("observatory_weekly_analytics", "Weekly Study Analytics").uppercase(),
                        color = colors.accentTeal,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        modifier = Modifier.padding(start = 2.dp)
                    )

                    // Weekly Consistency Ring Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(20.dp), containerColor = colors.surfaceElevated)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = t("observatory_weekly_consistency", "Weekly Consistency"),
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 8.dp.toPx()
                                    drawArc(
                                        color = colors.border,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeW)
                                    )
                                    drawArc(
                                        brush = Brush.linearGradient(listOf(colors.accentTeal, colors.linkoinGold)),
                                        startAngle = -90f,
                                        sweepAngle = animatedRingSweep,
                                        useCenter = false,
                                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$activeDays/7",
                                        color = colors.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = t("observatory_days", "Days"),
                                        color = colors.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HabitStatRow(
                                    label = t("observatory_time_studied", "Time Studied"),
                                    value = "${String.format(java.util.Locale.US, "%.1f", totalHours)} ${t("obs_hrs", "hrs")}",
                                    valueColor = colors.textPrimary
                                )
                                HabitStatRow(
                                    label = t("observatory_daily_avg", "Daily Average"),
                                    value = "${String.format(java.util.Locale.US, "%.1f", dailyAvg)} ${t("obs_hrs_day", "hrs/day")}",
                                    valueColor = colors.textPrimary
                                )
                                HabitStatRow(
                                    label = t("observatory_consistency", "Consistency"),
                                    value = "$activePct%",
                                    valueColor = colors.accentTeal
                                )
                            }
                        }
                    }

                    // Daily Hours Bar Chart Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sleekCard(shape = RoundedCornerShape(20.dp), containerColor = colors.surfaceElevated)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = t("observatory_daily_hours", "Daily Study Hours"),
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = t("observatory_mon_sun", "Mon — Sun"),
                                color = colors.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            weeklyBars.forEach { b ->
                                val displayHours = min(max(b.hours, 0.0), 16.0)
                                val frac = (displayHours / maxBarHours).toFloat().coerceIn(0.08f, 1f)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    if (displayHours > 0.0) {
                                        Text(
                                            text = "${formatPriceValue(displayHours)}h",
                                            color = if (b.isToday) colors.accentTeal else colors.textSecondary,
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(22.dp)
                                                .fillMaxHeight(frac)
                                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                                .background(
                                                    if (b.isToday) {
                                                        Brush.verticalGradient(listOf(colors.accentTeal, Color(0xFF0D9488)))
                                                    } else {
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                colors.accentTeal.copy(alpha = 0.5f),
                                                                colors.accentTeal.copy(alpha = 0.16f)
                                                            )
                                                        )
                                                    }
                                                )
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = b.day,
                                        color = if (b.isToday) colors.accentTeal else colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (b.isToday) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun LeaderboardPlayerRow(
    rankLabel: String,
    name: String,
    avatarUrl: String,
    score: Int,
    isUser: Boolean,
    isPro: Boolean,
    isTop3: Boolean,
    rankHighlightColor: Color,
    unlistedLabel: String?,
    ptsLabel: String
) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isUser -> colors.accentTeal.copy(alpha = 0.12f)
                    isTop3 -> rankHighlightColor.copy(alpha = 0.08f)
                    else -> colors.bg.copy(alpha = 0.5f)
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    isUser -> colors.accentTeal.copy(alpha = 0.55f)
                    isTop3 -> rankHighlightColor.copy(alpha = 0.4f)
                    else -> colors.border
                },
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = rankLabel,
            color = if (isTop3) rankHighlightColor else colors.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = if (rankLabel.length <= 2 && !rankLabel.startsWith("#")) 16.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(30.dp)
        )
        AsyncImage(
            model = avatarUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(1.dp, if (isUser) colors.accentTeal else colors.border, CircleShape)
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = name,
                color = if (isUser) colors.accentTeal else colors.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = if (isUser) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isPro) {
                GoldBadge(size = GoldBadgeSize.SM)
            }
            if (!unlistedLabel.isNullOrBlank()) {
                Text(unlistedLabel, color = Color(0xFFFFAB40), fontSize = 10.5.sp)
            }
        }
        Text(
            text = "$score $ptsLabel",
            color = colors.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HabitStatRow(label: String, value: String, valueColor: Color) {
    val colors = LinkUpTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.textSecondary, fontSize = 12.5.sp)
        Text(value, color = valueColor, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}