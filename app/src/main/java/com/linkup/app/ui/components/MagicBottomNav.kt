package com.linkup.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.AppTab
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeChild

private data class NavTabItem(
    val tab: AppTab,
    val label: String,
    val icon: ImageVector
)

@Composable
fun MagicBottomNav(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    t: (String, String) -> String,
    hasActiveLive: Boolean,
    connectUnreadCount: Int,
    hazeState: HazeState? = null
) {
    val colors = LinkUpTheme.colors
    val items = remember(t) {
        listOf(
            NavTabItem(AppTab.HOME, t("nav_home", "Home"), LinkUpIcons.Home),
            NavTabItem(AppTab.DISCOVER, t("nav_discover", "Discover"), LinkUpIcons.Compass),
            NavTabItem(AppTab.STUDY, t("nav_study", "Study"), LinkUpIcons.BookOpen),
            NavTabItem(AppTab.CONNECT, t("nav_connect", "Connect"), LinkUpIcons.Users),
            NavTabItem(AppTab.PROFILE, t("nav_profile", "Profile"), LinkUpIcons.User)
        )
    }

    val activeIndex = items.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)
    val dockShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(dockShape)
                .then(
                    if (hazeState != null) {
                        Modifier.hazeChild(
                            state = hazeState,
                            style = HazeDefaults.style(
                                backgroundColor = colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.72f else 0.84f),
                                blurRadius = 22.dp
                            )
                        )
                    } else {
                        Modifier.background(colors.glassBg)
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(colors.specularBorder, colors.border)
                    ),
                    shape = dockShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val pillOffset by animateDpAsState(
                targetValue = slotWidth * activeIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "navPillSlide"
            )

            // Sliding frosted glow pill behind active tab
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .size(width = slotWidth, height = 52.dp)
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.accentTeal.copy(alpha = 0.20f),
                                colors.accentTeal.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        colors.accentTeal.copy(alpha = 0.30f),
                        RoundedCornerShape(22.dp)
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isActive = item.tab == activeTab
                    val tint by animateColorAsState(
                        targetValue = if (isActive) colors.accentTeal else colors.textSecondary,
                        animationSpec = tween(180),
                        label = "navTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isActive) 1.08f else 0.96f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "navScale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(item.tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )

                            if (item.tab == AppTab.CONNECT && connectUnreadCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 9.dp, y = (-5).dp)
                                        .clip(CircleShape)
                                        .background(colors.accentTeal)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (connectUnreadCount > 99) "99+" else "$connectUnreadCount",
                                        color = Color(0xFF06090B),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            if (item.tab == AppTab.CONNECT && hasActiveLive) {
                                Box(
                                    modifier = Modifier
                                        .offset(
                                            x = if (connectUnreadCount > 0) (-12).dp else 7.dp,
                                            y = (-4).dp
                                        )
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(colors.liveRed)
                                        .border(1.5.dp, colors.surfaceElevated, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LinkUpIcons.Mic,
                                        contentDescription = "Live",
                                        tint = Color.White,
                                        modifier = Modifier.size(7.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}