package com.elmtrackr.app.ui.seasonal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.elmtrackr.app.ui.theme.AuroraLegibleGradientStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * White text on the seasonal sweep — indigo, violet ink, pine ink.
 *
 * The same rule `LegibleGradientContrastTest` holds the brand sweep to, measured the
 * same way: across the part of the sweep a label can occupy, 10% to 90%, for full
 * white (the figure) and 90% white (the caption above it). Stops are interpolated
 * per channel in sRGB, as the gradient is painted.
 */
class SeasonalTotalGradientContrastTest {

    @Test
    fun `white labels reach AA across the label area`() {
        assertFloor(textAlpha = 1f)
    }

    @Test
    fun `ninety percent white reaches AA across the label area`() {
        assertFloor(textAlpha = 0.9f)
    }

    @Test
    fun `the sweep starts where the brand sweep starts and differs only in where it ends`() {
        // Same indigo, same violet ink: in December the card changes its far corner,
        // not its identity.
        assertEquals(AuroraLegibleGradientStops.first().second, SeasonalTotalGradientStops.first().second)
        assertEquals(AuroraLegibleGradientStops[1].second, SeasonalTotalGradientStops[1].second)
        assertTrue(AuroraLegibleGradientStops.last().second != SeasonalTotalGradientStops.last().second)
        assertEquals(0f, SeasonalTotalGradientStops.first().first)
        assertEquals(1f, SeasonalTotalGradientStops.last().first)
    }

    private fun assertFloor(textAlpha: Float) {
        val failures = (10..90).mapNotNull { percent ->
            val t = percent / 100f
            val background = colorAt(t)
            val text = Color.White.copy(alpha = textAlpha).compositeOver(background)
            val ratio = contrastRatio(text, background)
            if (ratio < 4.5f) "t=$t: %.2f".format(ratio) else null
        }
        assertTrue("White at $textAlpha below 4.5:1 —\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    private fun colorAt(t: Float): Color {
        val stops = SeasonalTotalGradientStops
        for (i in 0 until stops.size - 1) {
            val (t0, c0) = stops[i]
            val (t1, c1) = stops[i + 1]
            if (t in t0..t1) return srgbLerp(c0, c1, (t - t0) / (t1 - t0))
        }
        return stops.last().second
    }

    /**
     * Per-channel interpolation in sRGB, which is how the gradient is painted.
     * Compose's `lerp(Color, Color, Float)` works in Oklab and would measure a
     * different midpoint than the one on screen.
     */
    private fun srgbLerp(a: Color, b: Color, f: Float): Color = Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
    )

    private fun contrastRatio(a: Color, b: Color): Float {
        val light = max(a.luminance(), b.luminance())
        val dark = min(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }
}
