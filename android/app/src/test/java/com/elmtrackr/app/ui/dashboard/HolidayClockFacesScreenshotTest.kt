package com.elmtrackr.app.ui.dashboard

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.ui.common.LocalWorkZone
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * The Holiday pack on the dashboard's own clock card: each face clocked out,
 * running, at the day's target and in overtime, in both themes.
 *
 * One sheet per face and theme, the four states side by side, because these faces
 * are about change — a drift that rises, bulbs that come on, a bow that ties —
 * and a single capture shows none of it. The card is the real
 * [ExpressiveClockCard], so the sheets also pin what the drawing alone cannot:
 * Snowfall's button standing on the snow, the ink of the "since" line on it, and
 * the reading sitting clear of the art.
 *
 * **Deterministic by construction.** The elapsed time is passed in rather than
 * read from a clock, the clocked-out reading is pinned through `idleReading`
 * (it is the wall clock otherwise), the work zone is fixed to UTC so the
 * "since" time does not move with the host, and reduce-motion holds the shared
 * pulse at zero. Nothing in a sheet depends on when or where it was rendered.
 *
 * One sheet repeats the running state at the largest system font size. The
 * drawings size themselves around the reading; that is only worth claiming if
 * something checks it. The last four show the captions in Hebrew, Arabic and
 * Russian.
 */
class HolidayClockFacesScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = SHEET_DEVICE)

    @Before
    fun disableAnimations() {
        Settings.Global.putFloat(
            paparazzi.context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
    }

    @Test fun snowfallLight() = states("holiday-snowfall-light", SupportedClockStyle.SNOWFALL, darkTheme = false)
    @Test fun snowfallDark() = states("holiday-snowfall-dark", SupportedClockStyle.SNOWFALL, darkTheme = true)
    @Test fun lightsLight() = states("holiday-lights-light", SupportedClockStyle.LIGHTS, darkTheme = false)
    @Test fun lightsDark() = states("holiday-lights-dark", SupportedClockStyle.LIGHTS, darkTheme = true)
    @Test fun evergreenLight() = states("holiday-evergreen-light", SupportedClockStyle.EVERGREEN, darkTheme = false)
    @Test fun evergreenDark() = states("holiday-evergreen-dark", SupportedClockStyle.EVERGREEN, darkTheme = true)
    @Test fun ribbonLight() = states("holiday-ribbon-light", SupportedClockStyle.RIBBON, darkTheme = false)
    @Test fun ribbonDark() = states("holiday-ribbon-dark", SupportedClockStyle.RIBBON, darkTheme = true)

    @Test fun largestFont() = sheet("holiday-running-font-200", darkTheme = false, fontScale = 2f) {
        HOLIDAY_FACES.map { face -> face.name to (face to FaceState.RUNNING) }
    }

    // The captions over the clock — "SNOW FALLING", "LIGHTS OFF" — are the only words
    // these faces own. In Hebrew, Arabic and Russian they are longer or shorter than
    // the English and written without capitals, so each language gets the four faces
    // running; Russian, whose captions are the longest, also gets them clocked out.

    @Test fun captionsHebrew() = captions("holiday-captions-he", "iw", FaceState.RUNNING)

    @Test fun captionsArabic() = captions("holiday-captions-ar", "ar", FaceState.RUNNING)

    @Test fun captionsRussian() = captions("holiday-captions-ru", "ru", FaceState.RUNNING)

    @Test fun captionsRussianClockedOut() = captions("holiday-captions-idle-ru", "ru", FaceState.IDLE)

    /** The four faces in one state, in [locale]. */
    private fun captions(name: String, locale: String, state: FaceState) =
        sheet(name, darkTheme = false, fontScale = 1f, locale = locale) {
            HOLIDAY_FACES.map { face -> face.name to (face to state) }
        }

    /** Idle, running, at target, overtime — one face. */
    private fun states(name: String, face: SupportedClockStyle, darkTheme: Boolean) =
        sheet(name, darkTheme = darkTheme, fontScale = 1f) {
            FaceState.entries.map { state -> state.label to (face to state) }
        }

    private fun sheet(
        name: String,
        darkTheme: Boolean,
        fontScale: Float,
        locale: String? = null,
        cells: () -> List<Pair<String, Pair<SupportedClockStyle, FaceState>>>,
    ) {
        val rtl = locale in RTL_LOCALES
        if (locale != null) {
            paparazzi.unsafeUpdateConfig(
                deviceConfig = SHEET_DEVICE.copy(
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
                LocalWorkZone provides ZoneOffset.UTC,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current,
            ) {
                ElmTrackrTheme(darkTheme = darkTheme) {
                    Surface(
                        modifier = Modifier.size(SHEET_WIDTH.dp, SHEET_HEIGHT.dp),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Column(
                            modifier = Modifier.padding(GUTTER.dp),
                            verticalArrangement = Arrangement.spacedBy(GUTTER.dp),
                        ) {
                            cells().chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(GUTTER.dp)) {
                                    row.forEach { (label, cell) ->
                                        Cell(label = label, face = cell.first, state = cell.second)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Cell(label: String, face: SupportedClockStyle, state: FaceState) {
        Column(
            modifier = Modifier.size(width = CELL_WIDTH.dp, height = CELL_HEIGHT.dp),
            verticalArrangement = Arrangement.spacedBy(GUTTER.dp / 2),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Box {
                ExpressiveClockCard(
                    style = face,
                    activeShift = if (state.running) RUNNING_SHIFT else null,
                    elapsedSeconds = state.elapsedSeconds,
                    dailyOtMinutes = TARGET_MINUTES,
                    todayBaseMinutes = state.todayBaseMinutes,
                    activeStartedToday = true,
                    onClockIn = {},
                    onClockOut = {},
                    onEditStartTime = {},
                    idleReading = IDLE_READING,
                )
            }
        }
    }

    /**
     * The four moments, against an eight-hour target.
     *
     * Clocked out is clocked out *after* five hours of work, not at the start of
     * the day: that is what separates the faces that keep the day's progress
     * (Snowfall's drift, Evergreen's ornaments) from the ones that go dark with
     * the shift (Lights, Ribbon), and a zero-hour capture would show both the same.
     */
    private enum class FaceState(
        val label: String,
        val running: Boolean,
        val elapsedSeconds: Long,
        val todayBaseMinutes: Int,
    ) {
        IDLE("Clocked out, 5h 12m worked", running = false, elapsedSeconds = 0L, todayBaseMinutes = 312),
        RUNNING("Running, 5:12:47", running = true, elapsedSeconds = 18_767L, todayBaseMinutes = 0),
        AT_TARGET("At target, 8:00:00", running = true, elapsedSeconds = 28_800L, todayBaseMinutes = 0),
        OVERTIME("Overtime, 9:00:00", running = true, elapsedSeconds = 32_400L, todayBaseMinutes = 0),
    }

    private companion object {
        const val SHEET_WIDTH = 720
        const val SHEET_HEIGHT = 1000
        const val GUTTER = 12
        const val CELL_WIDTH = (SHEET_WIDTH - GUTTER * 3) / 2
        const val CELL_HEIGHT = (SHEET_HEIGHT - GUTTER * 3) / 2

        /** Two phones wide at the 2× density the sheets are rendered at. */
        val SHEET_DEVICE: DeviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = SHEET_WIDTH * 2,
            screenHeight = SHEET_HEIGHT * 2,
        )

        /** `iw` is the resource qualifier Android uses for Hebrew. */
        val RTL_LOCALES = setOf("iw", "ar")

        const val TARGET_MINUTES = 480
        const val IDLE_READING = "13:42"

        val HOLIDAY_FACES = listOf(
            SupportedClockStyle.SNOWFALL,
            SupportedClockStyle.LIGHTS,
            SupportedClockStyle.EVERGREEN,
            SupportedClockStyle.RIBBON,
        )

        /** Started at 08:30 UTC; only the "since" line reads it. */
        val RUNNING_SHIFT = Shift(
            id = "holiday-snapshot",
            userId = "user",
            startTime = Instant.parse("2026-12-01T08:30:00Z"),
            endTime = null,
        )
    }
}
