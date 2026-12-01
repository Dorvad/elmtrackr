package com.elmtrackr.app.ui.seasonal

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
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CurrencyCode
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Profile
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.seasonal.Season
import com.elmtrackr.app.ui.dashboard.DashboardReadyPreview
import com.elmtrackr.app.ui.dashboard.DashboardUiState
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.settings.AppearanceDetailScreen
import com.elmtrackr.app.ui.settings.SettingsUiState
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * The December look: the dashboard with its seasonal touches, and the Appearance
 * screen with the switch that turns them off.
 *
 * A class of its own, beside `FullAppScreenshotJvmTest`, and on purpose. Every case
 * there composes with no season, which is how the app looks for eleven months of the
 * year; those goldens are the proof that this feature changes nothing out of season,
 * and they must not need re-recording because of it. The cases here ask for a season
 * explicitly, the way `MainActivity` provides one in December.
 *
 * The sample data, device and capture mirror that class so a dashboard here can be
 * laid over `08-dashboard` and differ only in the decor.
 */
class SeasonalTouchesScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = BASE_DEVICE)

    @Before
    fun disableAnimations() {
        Settings.Global.putFloat(
            paparazzi.context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
    }

    // ── Dashboard ─────────────────────────────────────────────────────────────

    /** Sprig on the logo, snow in the margins, lights on the Classic clock card. */
    @Test fun dashboardLight() = capture("december-dashboard-light") {
        DashboardReadyPreview(state = dashboardState())
    }

    @Test fun dashboardDark() = capture("december-dashboard-dark", darkTheme = true) {
        DashboardReadyPreview(state = dashboardState())
    }

    /** December, with the user's switch off: the dashboard as it looks all year. */
    @Test fun dashboardTouchesOff() = capture("december-dashboard-touches-off", touchesOn = false) {
        DashboardReadyPreview(state = dashboardState())
    }

    /** Right-to-left: the layout mirrors, the sprig stays on the badge's right. */
    @Test fun dashboardHebrew() = capture("december-dashboard-he", locale = "iw") {
        DashboardReadyPreview(state = dashboardState())
    }

    /** Minimal has no card, so its lights hang in the gap above the reading. */
    @Test fun dashboardMinimal() = capture("december-dashboard-minimal") {
        DashboardReadyPreview(state = dashboardState(ClockStyle.MINIMAL))
    }

    /** On the Aurora card's gradient the wire is white and so is the fourth bulb. */
    @Test fun dashboardAurora() = capture("december-dashboard-aurora") {
        DashboardReadyPreview(state = dashboardState(ClockStyle.AURORA))
    }

    /** An Expressive face has artwork of its own and gets no lights; the rest stays. */
    @Test fun dashboardExpressiveFace() = capture("december-dashboard-sprout") {
        DashboardReadyPreview(state = dashboardState(ClockStyle.SPROUT))
    }

    // ── Appearance ────────────────────────────────────────────────────────────

    /** First visit: the row wears its "New" badge, and the preview its lights. */
    @Test fun appearance() = capture("december-appearance") {
        Appearance(ClockStyle.MINIMAL, rowSeen = false)
    }

    @Test fun appearanceDark() = capture("december-appearance-dark", darkTheme = true) {
        Appearance(ClockStyle.CLASSIC, rowSeen = false)
    }

    /** Switched off: the row stays so it can be switched back on; the lights go. */
    @Test fun appearanceTouchesOff() = capture("december-appearance-touches-off", touchesOn = false) {
        Appearance(ClockStyle.MINIMAL, rowSeen = true)
    }

    @Test fun appearanceHebrew() = capture("december-appearance-he", locale = "iw") {
        Appearance(ClockStyle.AURORA, rowSeen = false)
    }

    @Test fun appearanceLargestFont() = capture("december-appearance-font-200", fontScale = 2f) {
        Appearance(ClockStyle.MINIMAL, rowSeen = false)
    }

    @Composable
    private fun Appearance(face: ClockStyle, rowSeen: Boolean) {
        // The switch reads the stored value; the decor reads LocalSeason. In the app
        // both come from the same preference, so they are kept in step here too.
        val touchesOn = LocalSeason.current != null
        AppearanceDetailScreen(
            state = SettingsUiState.Ready(
                settings = sampleSettings(),
                profile = Profile("p1", "dor@example.com", "Dor", Instant.EPOCH, Instant.EPOCH),
                seasonalTouchesEnabled = touchesOn,
            ),
            clockStyle = face,
            onClockStyleChange = {},
            clockStylesEnabled = true,
            onClockStylesEnabledChange = {},
            reduceMotionEnabled = false,
            onReduceMotionChange = {},
            onBack = {},
            onTheme = {},
            onBrowseAllFaces = {},
            seasonalRowSeen = rowSeen,
        )
    }

    /**
     * @param touchesOn the user's switch. Off, the season is still in progress — it
     *   is still December — but nothing is drawn, which is exactly what
     *   `SeasonalTheme` answers for that case.
     */
    private fun capture(
        name: String,
        darkTheme: Boolean = false,
        locale: String? = null,
        fontScale: Float = 1f,
        touchesOn: Boolean = true,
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
                LocalSeason provides if (touchesOn) Season.DECEMBER else null,
                LocalSeasonInProgress provides Season.DECEMBER,
            ) {
                ElmTrackrTheme(darkTheme = darkTheme) {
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

    private fun dashboardState(face: ClockStyle = ClockStyle.CLASSIC): DashboardUiState.Ready {
        val settings = sampleSettings().copy(clockStyle = face)
        val shifts = sampleShifts()
        return DashboardUiState.Ready(
            activeShift = null,
            monthlyReport = MonthlyReport(2025, 4, 5604, 2400, 3204, 1896, 12, emptyList()),
            settings = settings,
            recentShifts = shifts,
            displayName = "Dor",
            paySummary = PayrollCalculator.sumMonthlyPay(shifts, settings),
        )
    }

    private fun sampleSettings() = UserSettings(
        "settings", "user", hourlyRate = 50.0, currency = CurrencyCode.ILS,
        featuresTravelRefunds = true, featuresInsights = true,
    )

    private fun sampleShifts() = listOf(
        Shift("one", "user", Instant.parse("2025-04-08T06:00:00Z"), Instant.parse("2025-04-08T15:30:00Z"), breakMinutes = 30),
        Shift("two", "user", Instant.parse("2025-04-12T20:00:00Z"), Instant.parse("2025-04-13T04:00:00Z"), notes = "Late coverage", isSpecialDay = true),
    )

    private companion object {
        // 360×800 dp content at density 2 → 720×1600 px canvas, as in FullAppScreenshotJvmTest.
        val BASE_DEVICE = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600)

        /** `iw` is the resource qualifier Android uses for Hebrew. */
        val RTL_LOCALES = setOf("iw", "ar")
    }
}
