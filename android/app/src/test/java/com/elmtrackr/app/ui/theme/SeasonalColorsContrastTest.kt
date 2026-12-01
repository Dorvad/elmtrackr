package com.elmtrackr.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * The text-safe pairs of the December palette, held to WCAG AA.
 *
 * The palette's own comments say which tokens may carry text and which are graphic
 * only. That split is the whole reason there is an `Ink` beside each mid-tone, and a
 * comment cannot stop a later tweak from sliding a fill under the floor — so each
 * promised pair is measured here, and the graphic-only ones are pinned as failing so
 * that nobody "fixes" a label by reaching for them.
 */
class SeasonalColorsContrastTest {

    @Test
    fun `white text reaches AA on every seasonal button fill`() {
        assertContrast("white on SeasonalPine", Color.White, SeasonalPine)
        assertContrast("white on SeasonalCranberryInk", Color.White, SeasonalCranberryInk)
        assertContrast("white on SeasonalNightTop", Color.White, SeasonalNightTop)
        assertContrast("white on SeasonalPineInk", Color.White, SeasonalPineInk)
    }

    @Test
    fun `inks reach AA on white and on their own containers`() {
        assertContrast("SeasonalPineInk on white", SeasonalPineInk, Color.White)
        assertContrast("SeasonalPineInk on SeasonalPineContainer", SeasonalPineInk, SeasonalPineContainer)
        assertContrast("SeasonalPineInk on SeasonalEvergreenPlate", SeasonalPineInk, SeasonalEvergreenPlate)
        assertContrast("SeasonalCranberryInk on white", SeasonalCranberryInk, Color.White)
        assertContrast(
            "SeasonalCranberryInk on SeasonalCranberryContainer",
            SeasonalCranberryInk,
            SeasonalCranberryContainer,
        )
    }

    @Test
    fun `the night plate holds its text from top to bottom`() {
        // A vertical gradient: the two stops bound every colour in between.
        for ((name, stop) in listOf("top" to SeasonalNightTop, "bottom" to SeasonalNightBottom)) {
            assertContrast("white on the night plate's $name", Color.White, stop)
            assertContrast("SeasonalNightInk on the night plate's $name", SeasonalNightInk, stop)
        }
    }

    /**
     * Not a wish that these were darker — a record that they are not, so a failing
     * label is never patched by borrowing one. If a redesign makes one of them
     * text-safe, this test should fail and the palette's comments be rewritten.
     *
     * [SeasonalPineLight] and [SeasonalCranberry] are graphic-only by design rule
     * rather than by measurement — they sit at 4.5:1 and 4.6:1 on white, a hair over
     * the floor and with no margin on any tinted surface — so they are not pinned
     * here; each has an ink for text.
     */
    @Test
    fun `graphic-only tones are not text-safe and must not be used as if they were`() {
        assertBelowAA("SeasonalGold on white", SeasonalGold, Color.White)
        assertBelowAA("SeasonalGoldDeep on white", SeasonalGoldDeep, Color.White)
        // The dark arm of pine is a leaf colour for dark surfaces. It is too light to
        // sit under white text, which is why button fills use SeasonalPine in both themes.
        assertBelowAA("white on SeasonalDarkPine", Color.White, SeasonalDarkPine)
    }

    @Test
    fun `the palette resolves a different set of graphic hues for each theme`() {
        assertTrue(LightSeasonalPalette != DarkSeasonalPalette)
        assertTrue(LightSeasonalPalette.pine == SeasonalPine)
        assertTrue(DarkSeasonalPalette.pine == SeasonalDarkPine)
    }

    private fun assertContrast(name: String, foreground: Color, background: Color, minimum: Double = 4.5) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$name contrast was ${"%.2f".format(ratio)}; expected at least $minimum",
            ratio >= minimum,
        )
    }

    private fun assertBelowAA(name: String, foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$name contrast is ${"%.2f".format(ratio)}, which now passes AA — update SeasonalColors.kt's comments",
            ratio < 4.5,
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val light = max(foreground.luminance(), background.luminance()).toDouble()
        val dark = min(foreground.luminance(), background.luminance()).toDouble()
        return (light + 0.05) / (dark + 0.05)
    }
}
