package com.elmtrackr.app.ui.dashboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.elmtrackr.app.ui.theme.DarkColorScheme
import com.elmtrackr.app.ui.theme.LightColorScheme
import com.elmtrackr.app.ui.theme.contrastRatio
import com.elmtrackr.app.ui.theme.labelOnFill
import com.elmtrackr.app.ui.theme.readableInk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The clock-in button and the status caption on every expressive face, idle and
 * running, normal and overtime, in both themes.
 *
 * Each face brings its own accent and plate, so the button's label used to be fixed
 * white on the accent and the running label the accent on a tint of itself. Measured
 * that way, 15 of the faces put the main action on the main screen below AA: 1.5:1 on
 * gold, about 2:1 on aqua and peach. The card now asks [labelOnFill] and
 * [readableInk] for its colours; this repeats that arithmetic over every face so a
 * new face, accent or plate that cannot be made legible fails here first.
 *
 * Mirrors `ExpressiveClockCard` in DashboardScreen.kt: the fill alphas and the 55%
 * idle caption are copied from it. Which plate, ground and ink a face has is not
 * copied — both ask the same functions in ClockFaceCanvas.kt.
 */
class ClockFaceButtonContrastTest {

    private val surfaces = listOf(
        "light" to LightColorScheme.surface,
        "dark" to DarkColorScheme.surface,
    )
    private val onSurfaces = mapOf(
        "light" to LightColorScheme.onSurface,
        "dark" to DarkColorScheme.onSurface,
    )

    @Test
    fun `every face's clock button label reaches AA, idle and running`() {
        val failures = mutableListOf<String>()
        forEachFace { face ->
            val idle = contrastRatio(labelOnFill(face.accent), face.accent)
            if (idle < AA) failures += "${face.name} idle: %.2f".format(idle)

            // The button stands on the face's ground — the plate, except where the
            // face says otherwise — so that is what its tint is composited over.
            val runningFill = face.accent
                .copy(alpha = if (face.style.hasDarkGround()) .25f else .12f)
                .compositeOver(face.ground)
            val running = contrastRatio(readableInk(face.accent, runningFill), runningFill)
            if (running < AA) failures += "${face.name} running: %.2f".format(running)
        }
        assertTrue("Clock button below 4.5:1 —\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun `every face's status caption reaches AA, idle and running`() {
        val failures = mutableListOf<String>()
        forEachFace { face ->
            // The inks are worked out against the plate colour the card is given, and
            // have to hold on every colour of a gradient plate.
            val runningInk = readableInk(face.accent, face.plate)
            val idleInk = readableInk(face.foreground.copy(alpha = .55f).compositeOver(face.plate), face.plate)
            face.plateColors.forEach { on ->
                val running = contrastRatio(runningInk, on)
                if (running < AA) failures += "${face.name} running caption: %.2f".format(running)
                val idle = contrastRatio(idleInk, on)
                if (idle < AA) failures += "${face.name} idle caption: %.2f".format(idle)
            }
        }
        assertTrue("Clock caption below 4.5:1 —\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    /**
     * The reading and the "since" line. Neither used to need a test: a face was either
     * dark-plated with white ink or sat on the theme's surface with the theme's ink.
     * The Holiday pack added plates that stay light in the dark theme and a card whose
     * lower half stands on snow, and on either of those the old assumption is
     * near-white on near-white.
     */
    @Test
    fun `every face's reading and since line reach AA on what they stand on`() {
        val failures = mutableListOf<String>()
        forEachFace { face ->
            face.plateColors.forEach { on ->
                val reading = contrastRatio(face.foreground, on)
                if (reading < AA) failures += "${face.name} reading: %.2f".format(reading)
            }
            val groundInk = clockFaceGroundForeground(face.style, face.foreground)
            // "Since 08:30" is 65% of the ink; "Tap to start" is 60%, held to AA.
            val since = contrastRatio(groundInk.copy(alpha = .65f).compositeOver(face.ground), face.ground)
            if (since < AA) failures += "${face.name} since line: %.2f".format(since)
            val hintInk = readableInk(groundInk.copy(alpha = .6f).compositeOver(face.ground), face.ground)
            val hint = contrastRatio(hintInk, face.ground)
            if (hint < AA) failures += "${face.name} tap-to-start line: %.2f".format(hint)
        }
        assertTrue("Reading or since line below 4.5:1 —\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    /**
     * The four Holiday buttons, by name and by number. The design gives each a fill
     * that holds a white label at 6:1 or better; the loop above would pass a face
     * whose label had quietly flipped to dark ink, and this would not.
     */
    @Test
    fun `the holiday faces' clock-in buttons hold a white label above 6 to 1`() {
        val holiday = listOf(
            SupportedClockStyle.SNOWFALL,
            SupportedClockStyle.LIGHTS,
            SupportedClockStyle.EVERGREEN,
            SupportedClockStyle.RIBBON,
        )
        holiday.forEach { style ->
            val fill = clockFaceAccent(style, overtime = false)
            val ratio = contrastRatio(Color.White, fill)
            assertEquals("$style: the label on the button should be white", Color.White, labelOnFill(fill))
            assertTrue("$style: white on the button is %.2f:1".format(ratio), ratio >= 6f)
        }
    }

    /**
     * Snowfall's button is the colour of its own sky. On the plate it would be a
     * label with no button around it; it reads as a button because the card puts
     * snow under it. This is the test that fails if the ground is ever dropped.
     */
    @Test
    fun `the snowfall button stands on snow, not on the night it is the colour of`() {
        val style = SupportedClockStyle.SNOWFALL
        val fill = clockFaceAccent(style, overtime = false)
        val plate = clockFacePlate(style, LightColorScheme.surface)
        val ground = clockFaceGround(style, plate)

        assertTrue("on its plate the button would be invisible", contrastRatio(fill, plate) < 3f)
        assertTrue(
            "against the snow it is %.2f:1".format(contrastRatio(fill, ground)),
            contrastRatio(fill, ground) >= 3f,
        )
        assertTrue(!style.hasDarkGround())
    }

    /** One face, in one theme and one overtime state, as the card resolves it. */
    private class Face(
        val name: String,
        val style: SupportedClockStyle,
        /** The plate colour the card works its inks out against. */
        val plate: Color,
        /** Every colour the plate actually shows: its stops if it is a gradient. */
        val plateColors: List<Color>,
        val ground: Color,
        val accent: Color,
        val foreground: Color,
    )

    private fun forEachFace(block: (Face) -> Unit) {
        for ((theme, surface) in surfaces) {
            for (style in SupportedClockStyle.entries) {
                val plate = clockFacePlate(style, surface)
                for (overtime in listOf(false, true)) {
                    block(
                        Face(
                            name = "$style/$theme${if (overtime) "/overtime" else ""}",
                            style = style,
                            plate = plate,
                            plateColors = clockFacePlateStops(style) ?: listOf(plate),
                            ground = clockFaceGround(style, plate),
                            accent = clockFaceAccent(style, overtime),
                            foreground = clockFaceForeground(style, onSurfaces.getValue(theme)),
                        ),
                    )
                }
            }
        }
    }

    private companion object {
        const val AA = 4.5f
    }
}
