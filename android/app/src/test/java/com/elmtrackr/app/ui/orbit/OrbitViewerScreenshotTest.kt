package com.elmtrackr.app.ui.orbit

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * The Orbit viewer, a card at a time: cards 1, 2, 7 and 11 in English, in Hebrew's
 * right-to-left layout and at the largest font size; the loading state; the buttons
 * a screen reader gets; and the image that is shared, with pay hidden and shown.
 *
 * The year is a real one, built by `OrbitBuilder` from a fixture, so what is drawn is
 * what the calculation layer actually produces and not a hand-filled model.
 *
 * No golden images are committed for these cases yet. They are recorded with the
 * Paparazzi record task, like every other golden in this module.
 */
class OrbitViewerScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = BASE_DEVICE)

    @Before
    fun disableAnimations() {
        Settings.Global.putFloat(paparazzi.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val year: OrbitYear = sampleYear()
    private val cards = year.cards.filter { it in ORBIT_DRAWN_CARDS }

    // ── English ───────────────────────────────────────────────────────────────

    @Test fun bigNumber() = card("orbit-01-big-number", OrbitCardId.BIG_NUMBER)

    @Test fun workClock() = card("orbit-02-work-clock", OrbitCardId.WORK_CLOCK)

    @Test fun streaks() = card("orbit-07-streaks", OrbitCardId.STREAKS)

    @Test fun persona() = card("orbit-11-persona", OrbitCardId.PERSONA)

    @Test fun personaPayShown() = card("orbit-11-persona-pay-shown", OrbitCardId.PERSONA, hidePay = false)

    /** A year whose longest run is one day leads card 7 with its busiest month. */
    @Test fun streaksMonthLed() = capture("orbit-07-streaks-month-led") {
        val sparse = sparseYear()
        Viewer(OrbitUiState.Ready(sparse, sparse.cards.filter { it in ORBIT_DRAWN_CARDS }, index = 2))
    }

    // ── Hebrew: right to left ─────────────────────────────────────────────────

    @Test fun bigNumberHebrew() = card("orbit-01-big-number-he", OrbitCardId.BIG_NUMBER, locale = "iw")

    @Test fun workClockHebrew() = card("orbit-02-work-clock-he", OrbitCardId.WORK_CLOCK, locale = "iw")

    @Test fun streaksHebrew() = card("orbit-07-streaks-he", OrbitCardId.STREAKS, locale = "iw")

    @Test fun personaHebrew() = card("orbit-11-persona-he", OrbitCardId.PERSONA, locale = "iw")

    // ── The largest font size ─────────────────────────────────────────────────

    @Test fun bigNumberLargestFont() = card("orbit-01-big-number-font-200", OrbitCardId.BIG_NUMBER, fontScale = 2f)

    @Test fun workClockLargestFont() = card("orbit-02-work-clock-font-200", OrbitCardId.WORK_CLOCK, fontScale = 2f)

    @Test fun streaksLargestFont() = card("orbit-07-streaks-font-200", OrbitCardId.STREAKS, fontScale = 2f)

    @Test fun personaLargestFont() = card("orbit-11-persona-font-200", OrbitCardId.PERSONA, fontScale = 2f)

    // ── States ────────────────────────────────────────────────────────────────

    @Test fun loading() = capture("orbit-loading") { Viewer(OrbitUiState.Loading) }

    /** With a screen reader exploring by touch, Previous and Next are real buttons. */
    @Test fun explicitControls() = capture("orbit-02-work-clock-talkback") {
        Viewer(OrbitUiState.Ready(year, cards, index = cards.indexOf(OrbitCardId.WORK_CLOCK)), explicitControls = true)
    }

    // ── The share image ───────────────────────────────────────────────────────

    @Test fun shareImagePayHidden() = shareImage("orbit-share-pay-hidden", hidePay = true)

    @Test fun shareImagePayShown() = shareImage("orbit-share-pay-shown", hidePay = false)

    @Test fun shareImageHebrew() = shareImage("orbit-share-he", hidePay = true, locale = "iw")

    private fun card(
        name: String,
        card: OrbitCardId,
        locale: String? = null,
        fontScale: Float = 1f,
        hidePay: Boolean = true,
    ) = capture(name, locale, fontScale) {
        Viewer(OrbitUiState.Ready(year, cards, index = cards.indexOf(card), hidePay = hidePay))
    }

    @Composable
    private fun Viewer(state: OrbitUiState, explicitControls: Boolean = false) {
        OrbitViewerContent(
            state = state,
            // Held still: no countdown, so the progress bar is the same on every run.
            autoAdvance = false,
            explicitControls = explicitControls,
            onNext = {},
            onPrevious = {},
            onClose = {},
            personaActions = OrbitPersonaActions(),
        )
    }

    /** The share picture on its own 9:16 canvas, at the proportions it is exported in. */
    private fun shareImage(name: String, hidePay: Boolean, locale: String? = null) =
        capture(name, locale) {
            Box(Modifier.size(360.dp, 640.dp)) {
                OrbitShareImage(rememberOrbitShareModel(year, hidePay))
            }
        }

    private fun capture(
        name: String,
        locale: String? = null,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        val rtl = locale in RTL_LOCALES
        if (locale != null) {
            paparazzi.unsafeUpdateConfig(
                deviceConfig = BASE_DEVICE.copy(
                    locale = locale,
                    layoutDirection = if (rtl) {
                        com.android.resources.LayoutDirection.RTL
                    } else {
                        com.android.resources.LayoutDirection.LTR
                    },
                ),
            )
        }
        paparazzi.snapshot(name = name) {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, fontScale),
                LocalReduceMotion provides true,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current,
            ) {
                // The light theme on purpose: Orbit is dark in both, and this is the
                // one that would show it if a colour were taken from the theme.
                ElmTrackrTheme(darkTheme = false) {
                    Surface(
                        modifier = Modifier.size(360.dp, 800.dp),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Box(Modifier.size(360.dp, 800.dp)) { content() }
                    }
                }
            }
        }
    }

    private companion object {
        val BASE_DEVICE = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600)
        val RTL_LOCALES = setOf("iw", "ar")
        val TODAY: LocalDate = LocalDate.of(2026, 12, 10)

        /**
         * A full year: weekdays from January to late August, with the Fridays and
         * Saturdays of mid-August worked as well — a nineteen-day run, longer than
         * the card has chips for — then a six-week gap and an autumn of shifts.
         */
        fun sampleYear(): OrbitYear {
            val spring = weekdayShifts(170, firstDate = "2026-01-04", time = "08:30", minutes = 540)
            val weekends = listOf("2026-08-07", "2026-08-08", "2026-08-14", "2026-08-15")
                .mapIndexed { i, date -> shift("w$i", date, time = "09:00", minutes = 420) }
            val autumn = weekdayShifts(40, firstDate = "2026-10-11", time = "08:30", minutes = 540, prefix = "a")
            return OrbitBuilder.build(OrbitFixtures.inputs(spring + weekends + autumn), TODAY)!!
        }

        /** Every other working day: no two days in a row, so no streak to speak of. */
        fun sparseYear(): OrbitYear {
            val shifts = (0 until 30).map { i ->
                shift("p$i", LocalDate.of(2026, 3, 1).plusDays(i * 2L).toString(), minutes = 480)
            }
            return OrbitBuilder.build(OrbitFixtures.inputs(shifts), TODAY)!!
        }
    }
}
