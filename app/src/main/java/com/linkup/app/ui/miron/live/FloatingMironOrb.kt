package com.linkup.app.ui.miron.live

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.linkup.app.data.LinkUpConfig
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme
import kotlin.math.roundToInt

@Composable
fun FloatingMironOrb(
    isSpeaking: Boolean,
    onRestore: () -> Unit
) {
    val colors = LinkUpTheme.colors
    val density = LocalDensity.current
    val orbSizeDp = 72.dp
    val orbSizePx = with(density) { orbSizeDp.toPx() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        var posX by remember { mutableFloatStateOf((maxW - orbSizePx - with(density) { 18.dp.toPx() }).coerceAtLeast(16f)) }
        var posY by remember { mutableFloatStateOf((maxH - with(density) { 220.dp.toPx() }).coerceAtLeast(120f)) }

        val infinite = rememberInfiniteTransition(label = "orbPulse")
        val ringScale by infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
            label = "ringScale"
        )
        val ringAlpha by infinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
            label = "ringAlpha"
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(orbSizeDp)
                .pointerInput(maxW, maxH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        posX = (posX + dragAmount.x).coerceIn(10f, (maxW - orbSizePx - 10f).coerceAtLeast(10f))
                        posY = (posY + dragAmount.y).coerceIn(with(density) { 48.dp.toPx() }, (maxH - orbSizePx - with(density) { 96.dp.toPx() }).coerceAtLeast(100f))
                    }
                }
                .clickable(onClick = onRestore),
            contentAlignment = Alignment.Center
        ) {
            if (isSpeaking) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .border(2.5.dp, colors.accentTeal, CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(14.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF181B22))
                    .border(2.dp, colors.accentTeal, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = LinkUpConfig.MIRON_AVATAR_URL,
                    contentDescription = "Miron Live Studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color.Black, CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.accentTeal)
                    .border(2.dp, Color(0xFF181B22), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(LinkUpIcons.Maximize2, contentDescription = "Restore", tint = Color(0xFF06090B), modifier = Modifier.size(12.dp))
            }
        }
    }
}