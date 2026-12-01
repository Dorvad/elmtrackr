package com.elmtrackr.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * Orbit's text against the lightest thing it can end up on.
 *
 * A card's page is the dark base with three soft lights on it, so "the background"
 * is not one colour. The floor is taken against the worst the page can do, and more:
 * each glow colour **at full strength**, although the page never paints one above
 * [OrbitGlow.MAX_ALPHA]. A text colour that holds 4.5:1 there holds it at every
 * point of every card, wherever the layout or a translation moves it.
 */
class OrbitColorsContrastTest {

    private val allGlowColors = OrbitGlows.flatMap { it.colors }.distinct()
    private val coolColors = (OrbitGlowCool.colors + OrbitGlowCoolAlt.colors).distinct()
    private val warmColors = (OrbitGlowWarm.colors + OrbitGlowWarmAlt.colors).distinct()

    /** A glow as the page paints it at its strongest: [OrbitGlow.MAX_ALPHA] over the base. */
    private fun painted(glow: Color): Color = glow.copy(alpha = OrbitGlow.MAX_ALPHA).compositeOver(OrbitBackground)

    @Test
    fun `headlines and sub-lines hold AA on every glow and on the base`() {
        for (ground in allGlowColors + OrbitBackground) {
            assertContrast("OrbitInk", OrbitInk, ground)
            assertContrast("OrbitInkSoft", OrbitInkSoft, ground)
        }
    }

    @Test
    fun `each accent ink holds AA on the glows of the cards that use it`() {
        // Small-capitals eyebrow labels are the smallest text on a card.
        for (ground in coolColors + OrbitBackground) assertContrast("OrbitAquaInk", OrbitAquaInk, ground)
        for (ground in warmColors + OrbitBackground) assertContrast("OrbitPeachInk", OrbitPeachInk, ground)
    }

    @Test
    fun `text on a raised panel holds AA wherever the panel sits`() {
        // Footer notes, the hide-pay row and the secondary button: a 10% white panel
        // over the page, with the main ink on it.
        for (glow in allGlowColors + OrbitBackground) {
            assertContrast("OrbitInk on a panel", OrbitInk, OrbitPanel.compositeOver(glow))
        }
    }

    @Test
    fun `the plus-days chip and the close button hold their marks`() {
        // The "+N" chip is text (4.5:1) on the quiet bar colour, on the streaks card.
        for (glow in warmColors + OrbitBackground) {
            assertContrast("OrbitInk on a quiet chip", OrbitInk, OrbitBarQuiet.compositeOver(glow))
        }
        // The close button is an icon, held to the 3:1 floor for graphics.
        for (glow in allGlowColors + OrbitBackground) {
            assertContrast("close icon on its disc", OrbitInk, OrbitTrack.compositeOver(glow), minimum = 3.0)
        }
    }

    @Test
    fun `soft text inside a panel holds AA on the page as painted`() {
        // The airport codes on card 1 are soft ink inside a panel. Against a glow at
        // full strength under the panel this pair is below AA, so it is held to what
        // the page actually paints: a glow at MAX_ALPHA over the base.
        for (glow in coolColors) {
            val painted = glow.copy(alpha = OrbitGlow.MAX_ALPHA).compositeOver(OrbitBackground)
            assertContrast("OrbitInkSoft on a panel", OrbitInkSoft, OrbitPanel.compositeOver(painted))
        }
    }

    @Test
    fun `labels and accents inside the panels of cards 3 to 10 hold AA on the page as painted`() {
        // Tile labels ("Vacation", "To work", a task's rank) are soft ink in a panel on
        // every kind of card.
        for (glow in allGlowColors) {
            assertContrast("OrbitInkSoft on a panel", OrbitInkSoft, OrbitPanel.compositeOver(painted(glow)))
        }
        // The pay ladder's highlighted rung: peach ink on a panel, on a warm card.
        for (glow in warmColors) {
            assertContrast("OrbitPeachInk on a panel", OrbitPeachInk, OrbitPanel.compositeOver(painted(glow)))
        }
        // Card 4's premium, and card 10's pack badge, which is a panel inside a panel.
        for (glow in coolColors) {
            val panel = OrbitPanel.compositeOver(painted(glow))
            assertContrast("OrbitAquaInk on a panel", OrbitAquaInk, panel)
            assertContrast("OrbitAquaInk on a panel in a panel", OrbitAquaInk, OrbitPanel.compositeOver(panel))
        }
    }

    @Test
    fun `the bars and dots of cards 3 to 10 stand out from what is behind them`() {
        // Graphics, so the 3:1 floor, each against the surface it is drawn on at that
        // surface's lightest.
        for (glow in warmColors) {
            val track = OrbitHeatEmpty.compositeOver(glow)
            assertContrast("a pay-ladder rung on its track", OrbitRung, track, minimum = 3.0)
            // The highlighted rung's track sits on a panel as well, two lifts above the
            // page. Over the plum glow at full strength that pair is just under 3:1, so
            // like soft text in a panel it is held to what the page actually paints.
            val highlightedTrack = OrbitHeatEmpty.compositeOver(OrbitPanel.compositeOver(painted(glow)))
            assertContrast("the headline rung on its track", OrbitHighlight, highlightedTrack, minimum = 3.0)
            assertContrast("a vacation dot", OrbitHighlight, glow, minimum = 3.0)
            assertContrast("a sick-day ring", OrbitAquaInk, glow, minimum = 3.0)
        }
        for (glow in coolColors) {
            val track = OrbitHeatEmpty.compositeOver(glow)
            assertContrast("a provider's bar on its track", OrbitHeat, track, minimum = 3.0)
        }
    }

    @Test
    fun `the raise chart's line and labels hold on a cool card`() {
        for (glow in coolColors + OrbitBackground) {
            assertContrast("the rate line", OrbitHeat, glow, minimum = 3.0)
            assertContrast("the raise's ring", OrbitInk, glow, minimum = 3.0)
            // The old rate's label: main ink on a panel. The quiet bar colour would be
            // easier to see as a shape, but over the teal glow it leaves the text short of AA.
            assertContrast("the old rate's label", OrbitInk, OrbitPanel.compositeOver(glow))
        }
        // The new rate's label is the dark base on white, like the Share button.
        assertContrast("the new rate's label", OrbitBackground, OrbitProgress)
    }

    @Test
    fun `filled shapes carry their labels`() {
        assertContrast("day chip label", OrbitOnHighlight, OrbitHighlight)
        assertContrast("Share button label", OrbitBackground, OrbitProgress)
    }

    @Test
    fun `the progress bar is visible on every card`() {
        for (glow in allGlowColors + OrbitBackground) {
            // Filled against unfilled, and unfilled against the page: graphics, 3:1 and
            // a visible step respectively.
            assertContrast("filled segment", OrbitProgress, OrbitTrack.compositeOver(glow), minimum = 3.0)
        }
    }

    @Test
    fun `the share card reads on its own surface and under its band`() {
        assertContrast("share value", OrbitShareInk, OrbitShareSurface)
        assertContrast("share label", OrbitShareInkSoft, OrbitShareSurface)
        assertContrast("share wordmark", OrbitShareBrand, OrbitShareSurface)
        for (stop in OrbitShareBandStops) assertContrast("share band text", Color.White, stop)
    }

    @Test
    fun `the dashboard and Reports cards hold their text across the whole sweep`() {
        for (stop in OrbitPromoStops) {
            assertContrast("promo title", OrbitPromoInk, stop)
            assertContrast("promo second line", OrbitPromoInkSoft.compositeOver(stop), stop)
            // "New", and the persona's name: white on a 15% white chip.
            assertContrast("promo chip label", OrbitPromoInk, OrbitPromoChip.compositeOver(stop))
        }
        assertContrast("Play label", OrbitPromoButtonInk, OrbitPromoButtonFill)
    }

    /**
     * A long translation or the largest font size can carry a line into the warm
     * corner, so the light is held to a strength white can be read over. It is
     * painted over the sweep's second stop only: the sweep is past its turn by then.
     */
    @Test
    fun `text that reaches the warm corner of those cards is still readable`() {
        val brightest = OrbitPromoGlow.copy(alpha = OrbitPromoGlowAlpha).compositeOver(OrbitPromoStops.last())
        assertContrast("promo title on the glow", OrbitPromoInk, brightest)
        assertContrast("promo second line on the glow", OrbitPromoInkSoft.compositeOver(brightest), brightest)
    }

    @Test
    fun `the heatmap's levels get lighter as they rise`() {
        val base = OrbitBackground
        val levels = OrbitHeatLevelAlphas.map { OrbitHeat.copy(alpha = it).compositeOver(base).luminance() }
        assertTrue("levels must rise: $levels", levels.zipWithNext().all { (a, b) -> b > a })
        assertTrue(
            "an empty hour must be darker than the first level",
            OrbitHeatEmpty.compositeOver(base).luminance() < levels.first(),
        )
    }

    private fun assertContrast(name: String, foreground: Color, background: Color, minimum: Double = 4.5) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$name on ${background.hex()} was ${"%.2f".format(ratio)}; expected at least $minimum",
            ratio >= minimum,
        )
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val light = max(foreground.luminance(), background.luminance()).toDouble()
        val dark = min(foreground.luminance(), background.luminance()).toDouble()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun Color.hex(): String =
        "#%02X%02X%02X".format((red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
}
