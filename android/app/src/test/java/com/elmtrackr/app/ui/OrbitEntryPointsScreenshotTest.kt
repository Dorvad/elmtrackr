package com.elmtrackr.app.ui

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.model.CurrencyCode
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitPersona
import com.elmtrackr.app.ui.dashboard.DashboardReadyPreview
import com.elmtrackr.app.ui.dashboard.DashboardUiState
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.orbit.OrbitArchiveUiState
import com.elmtrackr.app.ui.orbit.OrbitArchiveYear
import com.elmtrackr.app.ui.orbit.OrbitDashboardCardUi
import com.elmtrackr.app.ui.orbit.OrbitReportsSection
import com.elmtrackr.app.ui.reports.HoursReport
import com.elmtrackr.app.ui.reports.ReportsUiState
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * The ways into ElmTrackr Orbit that are drawn in the app: the dashboard's large
 * card, its one-line replay card, and the archive at the top of Reports. Each in
 * light and dark, in Hebrew's right-to-left layout and at the largest font size.
 *
 * Every case is handed its state, so these draw the same on any day of the year.
 * Captured at the same 360×800 dp frame as [FullAppScreenshotJvmTest], whose
 * dashboard and Reports cases are the "before" these are read against.
 *
 * No golden images are committed for these cases yet. They are recorded with the
 * Paparazzi record task, like every other golden in this module.
 */
class OrbitEntryPointsScreenshotTest {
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

    // ── Dashboard: the first appearance ───────────────────────────────────────

    @Test fun dashboardFirstAppearance() = capture("orbit-dashboard-first") { Dashboard(FIRST) }

    @Test fun dashboardFirstAppearanceDark() = capture("orbit-dashboard-first-dark", darkTheme = true) {
        Dashboard(FIRST)
    }

    @Test fun dashboardFirstAppearanceHebrew() = capture("orbit-dashboard-first-he", locale = "iw") {
        Dashboard(FIRST)
    }

    @Test fun dashboardFirstAppearanceArabic() = capture("orbit-dashboard-first-ar", locale = "ar") {
        Dashboard(FIRST)
    }

    @Test fun dashboardFirstAppearanceRussian() = capture("orbit-dashboard-first-ru", locale = "ru") {
        Dashboard(FIRST)
    }

    @Test fun dashboardFirstAppearanceLargestFont() = capture("orbit-dashboard-first-font-200", fontScale = 2f) {
        Dashboard(FIRST)
    }

    /** January: the same year, final, for someone who has not opened it yet. */
    @Test fun dashboardFirstAppearanceFinal() = capture("orbit-dashboard-first-final") {
        Dashboard(FIRST.copy(edition = OrbitEdition.FINAL))
    }

    // ── Dashboard: the rest of the season ─────────────────────────────────────

    @Test fun dashboardCompact() = capture("orbit-dashboard-compact") { Dashboard(COMPACT) }

    @Test fun dashboardCompactDark() = capture("orbit-dashboard-compact-dark", darkTheme = true) {
        Dashboard(COMPACT)
    }

    @Test fun dashboardCompactHebrew() = capture("orbit-dashboard-compact-he", locale = "iw") {
        Dashboard(COMPACT)
    }

    @Test fun dashboardCompactLargestFont() = capture("orbit-dashboard-compact-font-200", fontScale = 2f) {
        Dashboard(COMPACT)
    }

    @Test fun dashboardCompactSoFar() = capture("orbit-dashboard-compact-so-far") {
        Dashboard(COMPACT.copy(edition = OrbitEdition.SO_FAR))
    }

    // ── Reports: the archive ──────────────────────────────────────────────────

    @Test fun reportsArchive() = capture("orbit-reports-archive") { Reports(ARCHIVE) }

    @Test fun reportsArchiveDark() = capture("orbit-reports-archive-dark", darkTheme = true) { Reports(ARCHIVE) }

    @Test fun reportsArchiveHebrew() = capture("orbit-reports-archive-he", locale = "iw") { Reports(ARCHIVE) }

    /** The lead card's figures and its Replay button share a row: the longest words decide it. */
    @Test fun reportsArchiveArabic() = capture("orbit-reports-archive-ar", locale = "ar") { Reports(ARCHIVE) }

    @Test fun reportsArchiveRussian() = capture("orbit-reports-archive-ru", locale = "ru") { Reports(ARCHIVE) }

    @Test fun reportsArchiveLargestFont() = capture("orbit-reports-archive-font-200", fontScale = 2f) {
        Reports(ARCHIVE)
    }

    /** A first year: the large card and nothing under it. */
    @Test fun reportsArchiveOneYear() = capture("orbit-reports-archive-one-year") {
        Reports(OrbitArchiveUiState(ARCHIVE.years.take(1)))
    }

    /**
     * A long history, after the season. The year that leads is final, and the rows
     * past the three newest carry their year and shift count only.
     */
    @Test fun reportsArchiveLongHistory() = capture("orbit-reports-archive-long-history") {
        Reports(
            OrbitArchiveUiState(
                listOf(
                    ARCHIVE.years[0].copy(edition = OrbitEdition.FINAL),
                    ARCHIVE.years[1],
                    OrbitArchiveYear(2024, OrbitEdition.FINAL, 131, OrbitPersona.EARLY_BIRD, 1_020),
                    OrbitArchiveYear(2023, OrbitEdition.FINAL, 88),
                ),
            ),
        )
    }

    @Composable
    private fun Dashboard(card: OrbitDashboardCardUi) {
        DashboardReadyPreview(state = dashboardState(), orbitCard = card)
    }

    /** The archive where Reports puts it: under the title, above the month's report. */
    @Composable
    private fun Reports(archive: OrbitArchiveUiState) {
        val settings = sampleSettings()
        val shifts = sampleShifts()
        Column(
            Modifier
                .fillMaxSize()
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.reports_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            OrbitReportsSection(state = archive, onOpenYear = {})
            HoursReport(
                // A month that is over, as in FullAppScreenshotJvmTest: the report
                // adds a "month in progress" line to the current one, and that would
                // make this picture depend on the day it is taken.
                ReportsUiState.Ready(
                    year = 2025, month = 4,
                    report = MonthlyReport(2025, 4, 5604, 2400, 3204, 1896, 12, emptyList()),
                    weeklyTotals = emptyList(),
                    paySummary = PayrollCalculator.sumMonthlyPay(shifts, settings),
                    rawShifts = shifts,
                    settings = settings,
                    previousMonthMinutes = 4620,
                    zone = java.time.ZoneOffset.UTC,
                ),
                onPreviousMonth = {}, onNextMonth = {}, canGoNext = true,
                onExportCsv = {}, onExportPdf = {},
            )
        }
    }

    private fun dashboardState(): DashboardUiState.Ready {
        val settings = sampleSettings()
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

    private fun capture(
        name: String,
        darkTheme: Boolean = false,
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

    private companion object {
        /** 360×800 dp at density 2, as in [FullAppScreenshotJvmTest]. */
        val BASE_DEVICE = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600)

        /** `iw` is the resource qualifier Android uses for Hebrew. */
        val RTL_LOCALES = setOf("iw", "ar")

        /** The mockups' figures: eleven cards, about two minutes. */
        val FIRST = OrbitDashboardCardUi(
            state = OrbitDashboardState.FIRST_APPEARANCE,
            year = 2026,
            edition = OrbitEdition.SO_FAR,
            cardCount = 11,
            viewingMinutes = 2,
        )

        val COMPACT = FIRST.copy(state = OrbitDashboardState.COMPACT, edition = OrbitEdition.FINAL)

        val ARCHIVE = OrbitArchiveUiState(
            listOf(
                OrbitArchiveYear(2026, OrbitEdition.SO_FAR, 214, OrbitPersona.NIGHT_OWL, 1_348),
                OrbitArchiveYear(2025, OrbitEdition.FINAL, 98, OrbitPersona.METRONOME, 612),
            ),
        )
    }
}
