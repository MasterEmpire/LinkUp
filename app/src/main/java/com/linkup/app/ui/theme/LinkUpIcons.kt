package com.linkup.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object LinkUpIcons {

    private fun lucide(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block
            )
        }.build()

    private fun PathBuilder.drawCircle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        close()
    }

    private fun PathBuilder.drawRoundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        arcTo(r, r, 0f, false, true, x + w, y + r)
        lineTo(x + w, y + h - r)
        arcTo(r, r, 0f, false, true, x + w - r, y + h)
        lineTo(x + r, y + h)
        arcTo(r, r, 0f, false, true, x, y + h - r)
        lineTo(x, y + r)
        arcTo(r, r, 0f, false, true, x + r, y)
        close()
    }

    val Home: ImageVector by lazy {
        lucide("Home") {
            moveTo(3f, 10f); lineTo(12f, 3f); lineTo(21f, 10f); lineTo(21f, 20f)
            arcTo(2f, 2f, 0f, false, true, 19f, 22f); lineTo(5f, 22f)
            arcTo(2f, 2f, 0f, false, true, 3f, 20f); close()
            moveTo(9f, 22f); lineTo(9f, 12f); lineTo(15f, 12f); lineTo(15f, 22f)
        }
    }

    val Compass: ImageVector by lazy {
        lucide("Compass") {
            drawCircle(12f, 12f, 10f)
            moveTo(16.24f, 7.76f); lineTo(14.12f, 14.12f); lineTo(7.76f, 16.24f); lineTo(9.88f, 9.88f); close()
        }
    }

    val BookOpen: ImageVector by lazy {
        lucide("BookOpen") {
            moveTo(2f, 3f); lineTo(8f, 3f); arcTo(4f, 4f, 0f, false, true, 12f, 7f)
            lineTo(12f, 21f); arcTo(3f, 3f, 0f, false, false, 9f, 18f); lineTo(2f, 18f); close()
            moveTo(22f, 3f); lineTo(16f, 3f); arcTo(4f, 4f, 0f, false, false, 12f, 7f)
            lineTo(12f, 21f); arcTo(3f, 3f, 0f, false, true, 15f, 18f); lineTo(22f, 18f); close()
        }
    }

    val Users: ImageVector by lazy {
        lucide("Users") {
            moveTo(16f, 21f); lineTo(16f, 19f); arcTo(4f, 4f, 0f, false, false, 12f, 15f)
            lineTo(6f, 15f); arcTo(4f, 4f, 0f, false, false, 2f, 19f); lineTo(2f, 21f)
            drawCircle(9f, 7f, 4f)
            moveTo(22f, 21f); lineTo(22f, 19f); arcTo(4f, 4f, 0f, false, false, 19f, 15.13f)
            moveTo(16f, 3.13f); arcTo(4f, 4f, 0f, false, true, 16f, 10.88f)
        }
    }

    val User: ImageVector by lazy {
        lucide("User") {
            moveTo(19f, 21f); lineTo(19f, 19f); arcTo(4f, 4f, 0f, false, false, 15f, 15f)
            lineTo(9f, 15f); arcTo(4f, 4f, 0f, false, false, 5f, 19f); lineTo(5f, 21f)
            drawCircle(12f, 7f, 4f)
        }
    }

    val X: ImageVector by lazy {
        lucide("X") {
            moveTo(18f, 6f); lineTo(6f, 18f)
            moveTo(6f, 6f); lineTo(18f, 18f)
        }
    }

    val ChevronLeft: ImageVector by lazy {
        lucide("ChevronLeft") {
            moveTo(15f, 18f); lineTo(9f, 12f); lineTo(15f, 6f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucide("ChevronRight") {
            moveTo(9f, 18f); lineTo(15f, 12f); lineTo(9f, 6f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        lucide("ChevronDown") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val ChevronUp: ImageVector by lazy {
        lucide("ChevronUp") {
            moveTo(18f, 15f); lineTo(12f, 9f); lineTo(6f, 15f)
        }
    }

    val ArrowUp: ImageVector by lazy {
        lucide("ArrowUp") {
            moveTo(12f, 19f); lineTo(12f, 5f)
            moveTo(5f, 12f); lineTo(12f, 5f); lineTo(19f, 12f)
        }
    }

    val ArrowRight: ImageVector by lazy {
        lucide("ArrowRight") {
            moveTo(5f, 12f); lineTo(19f, 12f)
            moveTo(12f, 5f); lineTo(19f, 12f); lineTo(12f, 19f)
        }
    }

    val ArrowLeft: ImageVector by lazy {
        lucide("ArrowLeft") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
        }
    }

    val Search: ImageVector by lazy {
        lucide("Search") {
            drawCircle(11f, 11f, 8f)
            moveTo(21f, 21f); lineTo(16.65f, 16.65f)
        }
    }

    val Bell: ImageVector by lazy {
        lucide("Bell") {
            moveTo(6f, 8f); arcTo(6f, 6f, 0f, false, true, 18f, 8f)
            curveTo(18f, 15f, 21f, 17f, 21f, 17f); lineTo(3f, 17f)
            curveTo(3f, 17f, 6f, 15f, 6f, 8f)
            moveTo(10.3f, 21f); arcTo(1.94f, 1.94f, 0f, false, false, 13.7f, 21f)
        }
    }

    val Sparkles: ImageVector by lazy {
        lucide("Sparkles") {
            moveTo(12f, 3f); lineTo(13.8f, 8.2f); lineTo(19f, 10f); lineTo(13.8f, 11.8f)
            lineTo(12f, 17f); lineTo(10.2f, 11.8f); lineTo(5f, 10f); lineTo(10.2f, 8.2f); close()
            moveTo(19f, 3f); lineTo(19f, 6f); moveTo(17.5f, 4.5f); lineTo(20.5f, 4.5f)
            moveTo(5f, 17f); lineTo(5f, 20f); moveTo(3.5f, 18.5f); lineTo(6.5f, 18.5f)
        }
    }

    val Mic: ImageVector by lazy {
        lucide("Mic") {
            drawRoundRect(9f, 2f, 6f, 11f, 3f)
            moveTo(19f, 10f); lineTo(19f, 12f); arcTo(7f, 7f, 0f, false, true, 5f, 12f); lineTo(5f, 10f)
            moveTo(12f, 19f); lineTo(12f, 22f)
            moveTo(8f, 22f); lineTo(16f, 22f)
        }
    }

    val Brain: ImageVector by lazy {
        lucide("Brain") {
            moveTo(12f, 5f); arcTo(3f, 3f, 0f, true, false, 6f, 6f)
            arcTo(3.5f, 3.5f, 0f, false, false, 4f, 12f)
            arcTo(3.5f, 3.5f, 0f, false, false, 7f, 18f)
            arcTo(3f, 3f, 0f, false, false, 12f, 19f); close()
            moveTo(12f, 5f); arcTo(3f, 3f, 0f, true, true, 18f, 6f)
            arcTo(3.5f, 3.5f, 0f, false, true, 20f, 12f)
            arcTo(3.5f, 3.5f, 0f, false, true, 17f, 18f)
            arcTo(3f, 3f, 0f, false, true, 12f, 19f)
        }
    }

    val Target: ImageVector by lazy {
        lucide("Target") {
            drawCircle(12f, 12f, 10f)
            drawCircle(12f, 12f, 6f)
            drawCircle(12f, 12f, 2f)
        }
    }

    val Calendar: ImageVector by lazy {
        lucide("Calendar") {
            drawRoundRect(3f, 4f, 18f, 18f, 2f)
            moveTo(16f, 2f); lineTo(16f, 6f)
            moveTo(8f, 2f); lineTo(8f, 6f)
            moveTo(3f, 10f); lineTo(21f, 10f)
        }
    }

    val Clock: ImageVector by lazy {
        lucide("Clock") {
            drawCircle(12f, 12f, 10f)
            moveTo(12f, 6f); lineTo(12f, 12f); lineTo(16f, 14f)
        }
    }

    val Play: ImageVector by lazy {
        lucide("Play") {
            moveTo(6f, 3f); lineTo(20f, 12f); lineTo(6f, 21f); close()
        }
    }

    val Coins: ImageVector by lazy {
        lucide("Coins") {
            drawCircle(8f, 8f, 6f)
            moveTo(18.09f, 10.37f); arcTo(6f, 6f, 0f, true, true, 10.34f, 18f)
            moveTo(7f, 6f); lineTo(7f, 10f)
        }
    }

    val Crown: ImageVector by lazy {
        lucide("Crown") {
            moveTo(2f, 17f); lineTo(4f, 6f); lineTo(9f, 11f); lineTo(12f, 4f)
            lineTo(15f, 11f); lineTo(20f, 6f); lineTo(22f, 17f); close()
            moveTo(4f, 20f); lineTo(20f, 20f)
        }
    }

    val ShieldCheck: ImageVector by lazy {
        lucide("ShieldCheck") {
            moveTo(12f, 22f); curveTo(12f, 22f, 20f, 18f, 20f, 12f)
            lineTo(20f, 5f); lineTo(12f, 2f); lineTo(4f, 5f); lineTo(4f, 12f)
            curveTo(4f, 18f, 12f, 22f, 12f, 22f); close()
            moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
        }
    }

    val Maximize2: ImageVector by lazy {
        lucide("Maximize2") {
            moveTo(15f, 3f); lineTo(21f, 3f); lineTo(21f, 9f)
            moveTo(9f, 21f); lineTo(3f, 21f); lineTo(3f, 15f)
            moveTo(21f, 3f); lineTo(14f, 10f)
            moveTo(3f, 21f); lineTo(10f, 14f)
        }
    }

    val Calculator: ImageVector by lazy {
        lucide("Calculator") {
            drawRoundRect(4f, 2f, 16f, 20f, 2f)
            moveTo(8f, 6f); lineTo(16f, 6f)
            moveTo(8f, 10f); lineTo(8.01f, 10f); moveTo(12f, 10f); lineTo(12.01f, 10f); moveTo(16f, 10f); lineTo(16.01f, 10f)
            moveTo(8f, 14f); lineTo(8.01f, 14f); moveTo(12f, 14f); lineTo(12.01f, 14f); moveTo(16f, 14f); lineTo(16.01f, 14f)
            moveTo(8f, 18f); lineTo(8.01f, 18f); moveTo(12f, 18f); lineTo(12.01f, 18f); moveTo(16f, 18f); lineTo(16.01f, 18f)
        }
    }

    val Moon: ImageVector by lazy {
        lucide("Moon") {
            moveTo(21f, 12.79f); arcTo(9f, 9f, 0f, true, true, 11.21f, 3f)
            arcTo(7f, 7f, 0f, false, false, 21f, 12.79f); close()
        }
    }

    val Sun: ImageVector by lazy {
        lucide("Sun") {
            drawCircle(12f, 12f, 4f)
            moveTo(12f, 2f); lineTo(12f, 4f); moveTo(12f, 20f); lineTo(12f, 22f)
            moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f); moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
            moveTo(2f, 12f); lineTo(4f, 12f); moveTo(20f, 12f); lineTo(22f, 12f)
            moveTo(6.34f, 17.66f); lineTo(4.93f, 19.07f); moveTo(19.07f, 4.93f); lineTo(17.66f, 6.34f)
        }
    }

    val Globe: ImageVector by lazy {
        lucide("Globe") {
            drawCircle(12f, 12f, 10f)
            moveTo(2f, 12f); lineTo(22f, 12f)
            moveTo(12f, 2f); curveTo(14.5f, 5f, 16f, 8.4f, 16f, 12f); curveTo(16f, 15.6f, 14.5f, 19f, 12f, 22f)
            curveTo(9.5f, 19f, 8f, 15.6f, 8f, 12f); curveTo(8f, 8.4f, 9.5f, 5f, 12f, 2f); close()
        }
    }

    val LogOut: ImageVector by lazy {
        lucide("LogOut") {
            moveTo(9f, 21f); lineTo(5f, 21f); arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 5f); arcTo(2f, 2f, 0f, false, true, 5f, 3f); lineTo(9f, 3f)
            moveTo(16f, 17f); lineTo(21f, 12f); lineTo(16f, 7f)
            moveTo(21f, 12f); lineTo(9f, 12f)
        }
    }

    val Wifi: ImageVector by lazy {
        lucide("Wifi") {
            moveTo(5f, 12.55f); arcTo(11f, 11f, 0f, false, true, 19f, 12.55f)
            moveTo(8.53f, 16.11f); arcTo(6f, 6f, 0f, false, true, 15.47f, 16.11f)
            moveTo(12f, 20f); lineTo(12.01f, 20f)
        }
    }

    val WifiOff: ImageVector by lazy {
        lucide("WifiOff") {
            moveTo(2f, 2f); lineTo(22f, 22f)
            moveTo(8.5f, 16.5f); arcTo(5f, 5f, 0f, false, true, 15.5f, 16.5f)
            moveTo(5f, 12.8f); arcTo(10f, 10f, 0f, false, true, 10f, 10.2f)
            moveTo(12f, 20f); lineTo(12.01f, 20f)
        }
    }

    val Smartphone: ImageVector by lazy {
        lucide("Smartphone") {
            drawRoundRect(5f, 2f, 14f, 20f, 2f)
            moveTo(12f, 18f); lineTo(12.01f, 18f)
        }
    }

    val Pause: ImageVector by lazy {
        lucide("Pause") {
            drawRoundRect(6f, 4f, 4f, 16f, 1f)
            drawRoundRect(14f, 4f, 4f, 16f, 1f)
        }
    }

    val Flame: ImageVector by lazy {
        lucide("Flame") {
            moveTo(12f, 2f)
            curveTo(12f, 2f, 17f, 6f, 17f, 12f)
            arcTo(5f, 5f, 0f, false, true, 7f, 12f)
            curveTo(7f, 9f, 9f, 6.5f, 12f, 2f); close()
        }
    }

    val Check: ImageVector by lazy {
        lucide("Check") {
            moveTo(20f, 6f); lineTo(9f, 17f); lineTo(4f, 12f)
        }
    }

    val Lock: ImageVector by lazy {
        lucide("Lock") {
            drawRoundRect(3f, 11f, 18f, 11f, 2f)
            moveTo(7f, 11f); lineTo(7f, 7f); arcTo(5f, 5f, 0f, false, true, 17f, 7f); lineTo(17f, 11f)
        }
    }
}