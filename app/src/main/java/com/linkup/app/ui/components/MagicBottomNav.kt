package com.linkup.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.data.AppTab
import com.linkup.app.ui.theme.LinkUpTheme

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
    connectUnreadCount: Int
) {
    val colors = LinkUpTheme.colors
    val items = remember(t) {
        listOf(
            NavTabItem(AppTab.HOME, t("nav_home", "Home"), Icons.Rounded.Home),
            NavTabItem(AppTab.DISCOVER, t("nav_discover", "Discover"), Icons.Rounded.Explore),
            NavTabItem(AppTab.STUDY, t("nav_study", "Study"), Icons.AutoMirrored.Rounded.MenuBook),
            NavTabItem(AppTab.CONNECT, t("nav_connect", "Connect"), Icons.Rounded.Group),
            NavTabItem(AppTab.PROFILE, t("nav_profile", "Profile"), Icons.Rounded.Person)
        )
    }

    val activeIndex = items.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)

    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * activeIndex + (slotWidth - 42.dp) / 2,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "navIndicator"
            )

            // Floating circular teal ring matching BottomNavigation.css .indicator::before
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset, y = (-18).dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(3.dp, colors.accentTeal, CircleShape)
                    .border(6.dp, colors.bg, CircleShape)
            )

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isActive = item.tab == activeTab
                    val iconOffsetY by animateDpAsState(
                        targetValue = if (isActive) (-18).dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "iconLift"
                    )
                    val iconAlpha by animateFloatAsState(
                        targetValue = if (isActive) 1f else 0.72f,
                        label = "iconAlpha"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(item.tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier.offset(y = iconOffsetY),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (isActive) colors.accentTeal else colors.textSecondary.copy(alpha = iconAlpha),
                                    modifier = Modifier.size(22.dp)
                                )

                                if (item.tab == AppTab.CONNECT && connectUnreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 10.dp, y = (-6).dp)
                                            .clip(CircleShape)
                                            .background(colors.accentTeal)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (connectUnreadCount > 99) "99+" else "$connectUnreadCount",
                                            color = Color(0xFF071210),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                if (item.tab == AppTab.CONNECT && hasActiveLive) {
                                    Box(
                                        modifier = Modifier
                                            .offset(
                                                x = if (connectUnreadCount > 0) (-14).dp else 8.dp,
                                                y = (-6).dp
                                            )
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(colors.liveRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = "Live",
                                            tint = Color.White,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = isActive,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Text(
                                    text = item.label,
                                    color = colors.accentTeal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.offset(y = (-6).dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}