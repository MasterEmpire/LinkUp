package com.linkup.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.linkup.app.ui.theme.LinkUpTheme

enum class MironRingState {
    IDLE,
    CONNECTING,
    THINKING,
    SPEAKING,
    ERROR
}

@Composable
fun MironConnectionRing(
    isConnected: Boolean,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    MironConnectionRing(
        ringState = if (isConnected) MironRingState.SPEAKING else MironRingState.CONNECTING,
        size = size,
        modifier = modifier
    )
}

@Composable
fun MironConnectionRing(
    ringState: MironRingState,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val colors = LinkUpTheme.colors
    val infinite = rememberInfiniteTransition(label = "connRing")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringSpin"
    )
    val sweepOsc by infinite.animateFloat(
        initialValue = 75f,
        targetValue = 275f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringSweep"
    )
    val speakPulse by infinite.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speakPulse"
    )

    val isAnimatedArc = ringState == MironRingState.CONNECTING || ringState == MironRingState.THINKING

    Canvas(
        modifier = modifier
            .size(size)
            .let { if (isAnimatedArc) it.rotate(rotation) else it }
    ) {
        val strokeW = 2.2.dp.toPx()
        when (ringState) {
            MironRingState.CONNECTING -> {
                drawCircle(
                    color = colors.warning.copy(alpha = 0.18f),
                    style = Stroke(width = strokeW)
                )
                drawArc(
                    color = colors.warning,
                    startAngle = -90f,
                    sweepAngle = sweepOsc,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
            MironRingState.THINKING -> {
                drawCircle(
                    color = colors.purpleGlow.copy(alpha = 0.2f),
                    style = Stroke(width = strokeW)
                )
                drawArc(
                    color = colors.purpleGlow,
                    startAngle = -90f,
                    sweepAngle = sweepOsc,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
            MironRingState.SPEAKING -> {
                drawCircle(
                    color = colors.accentTeal.copy(alpha = speakPulse),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
            MironRingState.ERROR -> {
                drawCircle(
                    color = colors.liveRed.copy(alpha = 0.85f),
                    style = Stroke(width = strokeW)
                )
            }
            MironRingState.IDLE -> {
                drawCircle(
                    color = colors.accentTeal.copy(alpha = 0.38f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun MironVoiceEqualizer(
    isSpeaking: Boolean,
    barColor: Color = LinkUpTheme.colors.accentTeal,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "eqBars")
    val h1 by infinite.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val h2 by infinite.animateFloat(0.95f, 0.28f, infiniteRepeatable(tween(340), RepeatMode.Reverse), label = "b2")
    val h3 by infinite.animateFloat(0.35f, 1f, infiniteRepeatable(tween(490), RepeatMode.Reverse), label = "b3")
    val h4 by infinite.animateFloat(0.85f, 0.3f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "b4")

    val fracs = if (isSpeaking) listOf(h1, h2, h3, h4) else listOf(0.3f, 0.3f, 0.3f, 0.3f)
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        fracs.forEach { f ->
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * f).dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(barColor)
            )
        }
    }
}