package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import com.elmtrackr.app.ui.theme.OrbitBackground
import com.elmtrackr.app.ui.theme.OrbitGlow

/**
 * The page an Orbit card is drawn on: the dark base with three soft lights.
 *
 * The same construction as the app's `AuroraMeshBackground` — radial fades over a
 * flat ground — but still, and with its colours handed in. The app background drifts
 * and follows the hour of the day; a card that is on screen for eight seconds with a
 * headline to read wants neither, and each card brings its own [glow] so the
 * sequence changes colour as it goes.
 *
 * Reusable outside the viewer: the "What's new" card that introduces Orbit sits on
 * this same page so that opening Orbit from it feels like one movement.
 */
@Composable
fun OrbitMeshBackground(glow: OrbitGlow, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(OrbitBackground)
        val w = size.width
        val h = size.height
        // The lights sit on the start and end sides, so they mirror with the layout.
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun x(fraction: Float) = if (rtl) w * (1f - fraction) else w * fraction

        fun light(center: Offset, radius: Float, color: Color) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = OrbitGlow.MAX_ALPHA), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        light(Offset(x(0.02f), h * 0.04f), w * 0.85f, glow.start)
        light(Offset(x(1.00f), h * 0.58f), w * 0.90f, glow.end)
        light(Offset(x(0.30f), h * 1.02f), w * 0.95f, glow.low)
    }
}
