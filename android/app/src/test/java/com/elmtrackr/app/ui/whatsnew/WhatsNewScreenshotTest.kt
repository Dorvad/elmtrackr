package com.elmtrackr.app.ui.whatsnew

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
import com.elmtrackr.app.domain.model.CurrencyCode
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.seasonal.Season
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard
import com.elmtrackr.app.ui.dashboard.DashboardReadyPreview
import com.elmtrackr.app.ui.dashboard.DashboardUiState
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.seasonal.LocalSeason
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * The "What's new" sequence, a card at a time: each of the three in English, in
 * Hebrew's right-to-left layout, in the dark theme and at the largest font size;
 * card 2 after the pack has been added; and the shorter sequences a user gets when
 * a card does not apply to them.
 *
 * What is drawn is [WhatsNewContent] — the scrim and the card — over a dashboard,
 * as the dialog shows it. The dialog's own window is not part of the picture.
 * December is asked for explicitly, as `MainActivity` does while the season is on,
 * so the first card's dashboard wears its decor on any day of the year.
 *
 * No golden images are committed for these cases yet. They are recorded with the
 * Paparazzi record task, like every other golden in this module.
 */
class WhatsNewScreenshotTest {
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

    // ── Card 1: December, lightly ─────────────────────────────────────────────

    @Test fun theme() = capture("whats-new-1-theme") { Sequence(ALL, index = 0) }

    @Test fun themeHebrew() = capture("whats-new-1-theme-he", locale = "iw") { Sequence(ALL, index = 0) }

    @Test fun themeDark() = capture("whats-new-1-theme-dark", darkTheme = true) { Sequence(ALL, index = 0) }

    @Test fun themeLargestFont() = capture("whats-new-1-theme-font-200", fontScale = 2f) {
        Sequence(ALL, index = 0)
    }

    // ── Card 2: a holiday pack, on us ─────────────────────────────────────────

    /** Paid packs on: other packs carry prices, so the badge may say "Free". */
    @Test fun pack() = capture("whats-new-2-pack") { Sequence(ALL, index = 1, details = FREE) }

    /** Every pack free: "Free" would suggest the others cost money, so it says "New". */
    @Test fun packNewBadge() = capture("whats-new-2-pack-new-badge") { Sequence(ALL, index = 1) }

    @Test fun packHebrew() = capture("whats-new-2-pack-he", locale = "iw") {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Test fun packArabic() = capture("whats-new-2-pack-ar", locale = "ar") {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Test fun packRussian() = capture("whats-new-2-pack-ru", locale = "ru") {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Test fun packDark() = capture("whats-new-2-pack-dark", darkTheme = true) {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Test fun packLargestFont() = capture("whats-new-2-pack-font-200", fontScale = 2f) {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Test fun packAdded() = capture("whats-new-2-pack-added") {
        Sequence(ALL, index = 1, details = FREE.copy(packAdded = true))
    }

    @Test fun packAddedDark() = capture("whats-new-2-pack-added-dark", darkTheme = true) {
        Sequence(ALL, index = 1, details = FREE.copy(packAdded = true))
    }

    // ── Card 3: ElmTrackr Orbit ───────────────────────────────────────────────

    @Test fun orbit() = capture("whats-new-3-orbit") { Sequence(ALL, index = 2) }

    @Test fun orbitHebrew() = capture("whats-new-3-orbit-he", locale = "iw") { Sequence(ALL, index = 2) }

    @Test fun orbitArabic() = capture("whats-new-3-orbit-ar", locale = "ar") { Sequence(ALL, index = 2) }

    @Test fun orbitRussian() = capture("whats-new-3-orbit-ru", locale = "ru") { Sequence(ALL, index = 2) }

    /** Dark in both themes; this is the case that would show it if it were not. */
    @Test fun orbitDark() = capture("whats-new-3-orbit-dark", darkTheme = true) { Sequence(ALL, index = 2) }

    @Test fun orbitLargestFont() = capture("whats-new-3-orbit-font-200", fontScale = 2f) {
        Sequence(ALL, index = 2)
    }

    // ── Shorter sequences ─────────────────────────────────────────────────────

    /** Not eligible for Orbit: two cards, and the pack is the last, so its corner closes. */
    @Test fun twoCardsWithoutOrbit() = capture("whats-new-two-cards-pack-last") {
        Sequence(listOf(WhatsNewCard.SEASONAL_THEME, WhatsNewCard.HOLIDAY_PACK), index = 1, details = FREE)
    }

    /** Seasonal touches switched off, or January: the pack leads a two-card sequence. */
    @Test fun twoCardsWithoutTheme() = capture("whats-new-two-cards-pack-first") {
        Sequence(listOf(WhatsNewCard.HOLIDAY_PACK, WhatsNewCard.ORBIT), index = 0, details = FREE)
    }

    /** The pack already installed and the touches off: Orbit alone, with a one-segment bar. */
    @Test fun oneCardOrbit() = capture("whats-new-one-card-orbit") {
        Sequence(listOf(WhatsNewCard.ORBIT), index = 0)
    }

    /** A light user in December who has the pack: the look alone, and its button closes. */
    @Test fun oneCardTheme() = capture("whats-new-one-card-theme") {
        Sequence(listOf(WhatsNewCard.SEASONAL_THEME), index = 0)
    }

    /** A short screen: the body scrolls and the buttons stay where they are. */
    @Test fun shortScreen() = capture("whats-new-2-pack-short-screen", height = 520) {
        Sequence(ALL, index = 1, details = FREE)
    }

    @Composable
    private fun Sequence(
        cards: List<WhatsNewCard>,
        index: Int,
        details: WhatsNewDetails = WhatsNewDetails(orbitYear = 2026),
    ) {
        DashboardReadyPreview(state = dashboardState())
        WhatsNewContent(
            cards = cards,
            index = index,
            details = details,
            onNext = {},
            onAddPack = {},
            onOpenOrbit = {},
            onFinished = {},
        )
    }

    private fun dashboardState(): DashboardUiState.Ready {
        val settings = UserSettings(
            "settings", "user", hourlyRate = 50.0, currency = CurrencyCode.ILS,
            featuresTravelRefunds = true, featuresInsights = true,
        )
        val shifts = listOf(
            Shift("one", "user", Instant.parse("2025-04-08T06:00:00Z"), Instant.parse("2025-04-08T15:30:00Z"), breakMinutes = 30),
            Shift("two", "user", Instant.parse("2025-04-12T20:00:00Z"), Instant.parse("2025-04-13T04:00:00Z"), notes = "Late coverage", isSpecialDay = true),
        )
        return DashboardUiState.Ready(
            activeShift = null,
            monthlyReport = MonthlyReport(2025, 4, 5604, 2400, 3204, 1896, 12, emptyList()),
            settings = settings,
            recentShifts = shifts,
            displayName = "Dor",
            paySummary = PayrollCalculator.sumMonthlyPay(shifts, settings),
        )
    }

    private fun capture(
        name: String,
        darkTheme: Boolean = false,
        locale: String? = null,
        fontScale: Float = 1f,
        height: Int = 800,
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
                LocalSeason provides Season.DECEMBER,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current,
            ) {
                ElmTrackrTheme(darkTheme = darkTheme) {
                    Surface(
                        modifier = Modifier.size(360.dp, height.dp),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Box(Modifier.size(360.dp, height.dp)) { content() }
                    }
                }
            }
        }
    }

    private companion object {
        /** 360×800 dp at density 2, as in `FullAppScreenshotJvmTest`. */
        val BASE_DEVICE = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600)

        /** `iw` is the resource qualifier Android uses for Hebrew. */
        val RTL_LOCALES = setOf("iw", "ar")

        val ALL = listOf(WhatsNewCard.SEASONAL_THEME, WhatsNewCard.HOLIDAY_PACK, WhatsNewCard.ORBIT)

        /** Paid packs on. */
        val FREE = WhatsNewDetails(orbitYear = 2026, showFreeBadge = true)
    }
}
