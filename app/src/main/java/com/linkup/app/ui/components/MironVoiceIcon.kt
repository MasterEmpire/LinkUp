package com.linkup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MironVoiceIcon(
    size: Dp = 36.dp,
    variantBadge: Boolean = true,
    tint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Canvas(modifier = Modifier.size(if (variantBadge) size * 0.82f else size)) {
            val sx = this.size.width / 100f
            val sy = this.size.height / 100f
            val stroke = Stroke(
                width = (if (variantBadge) 6.8f else 7.5f) * sx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            // Stylized speaking profile curve matching MironVoiceIcon.jsx
            val profile = Path().apply {
                moveTo(43f * sx, 21f * sy)
                quadraticBezierTo(47f * sx, 29f * sy, 51f * sx, 36f * sy)
                lineTo(56f * sx, 42f * sy)
                quadraticBezierTo(58f * sx, 45f * sy, 53f * sx, 46.5f * sy)
                lineTo(50f * sx, 47.5f * sy)
                quadraticBezierTo(53f * sx, 50f * sy, 50.5f * sx, 53f * sy)
                lineTo(48f * sx, 55f * sy)
                quadraticBezierTo(51.5f * sx, 57.5f * sy, 49f * sx, 60.5f * sy)
                quadraticBezierTo(47.5f * sx, 68f * sy, 38f * sx, 68.5f * sy)
                lineTo(24f * sx, 68.5f * sy)
            }
            drawPath(profile, color = tint, style = stroke)

            // Inner sound wave arc
            drawArc(
                color = tint,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset((50.8f - 15f) * sx, (48f - 15f) * sy),
                size = androidx.compose.ui.geometry.Size(30f * sx, 30f * sy),
                style = stroke
            )

            // Outer sound wave arc
            drawArc(
                color = tint,
                startAngle = -46f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset((53.3f - 25f) * sx, (48f - 25f) * sy),
                size = androidx.compose.ui.geometry.Size(50f * sx, 50f * sy),
                style = stroke
            )
        }
    }

    if (variantBadge) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    } else {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            content()
        }
    }
}