package com.linkup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linkup.app.ui.theme.LinkUpIcons

enum class GoldBadgeSize(val iconSize: Dp, val glowSize: Dp, val glowAlpha: Float) {
    SM(iconSize = 15.dp, glowSize = 21.dp, glowAlpha = 0.34f),
    MD(iconSize = 18.dp, glowSize = 26.dp, glowAlpha = 0.40f),
    LG(iconSize = 22.dp, glowSize = 32.dp, glowAlpha = 0.48f)
}

@Composable
fun GoldBadge(
    size: GoldBadgeSize = GoldBadgeSize.MD,
    modifier: Modifier = Modifier
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF4ADE80),
            Color(0xFF22C55E),
            Color(0xFF16A34A)
        )
    )

    Box(
        modifier = modifier.size(size.iconSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size.glowSize)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF22C55E).copy(alpha = size.glowAlpha),
                        Color.Transparent
                    )
                )
            )
        }
        Icon(
            imageVector = LinkUpIcons.CheckCircle,
            contentDescription = "LinkUp Premium Member",
            tint = Color.White,
            modifier = Modifier
                .size(size.iconSize)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithCache {
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = gradient, blendMode = BlendMode.SrcAtop)
                    }
                }
        )
    }
}