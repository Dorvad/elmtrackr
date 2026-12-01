package com.elmtrackr.app.ui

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
import com.elmtrackr.app.billing.BillingAvailability
import com.elmtrackr.app.billing.ClockFacePackProducts
import com.elmtrackr.app.billing.ClockFacePackStorefront
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CurrencyCode
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.ui.dashboard.DashboardReadyPreview
import com.elmtrackr.app.ui.dashboard.DashboardUiState
import com.elmtrackr.app.ui.dashboard.HolidayPackPromoUi
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.ClockFaceStoreScreen
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * The two places the Holiday pack is put forward in December: the featured card
 * at the top of the face store, and the nudge on the dashboard.
 *
 * Both take "is it December?" as a plain argument, so these draw the same on any
 * day of the year. Captured at the same 360×800 dp frame as
 * [FullAppScreenshotJvmTest], whose dashboard and store cases are the "before"
 * these are read against.
 */
class HolidayPackEntryPointsScreenshotTest {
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

    // ── Store ─────────────────────────────────────────────────────────────────

    /** Paid packs on: other packs carry prices, so the card may say "Free". */
    @Test fun storeFeaturedFree() = capture("holiday-store-featured-free") {
        Store(availablePacks = setOf(ClockFaceGroup.ESSENTIALS), storefront = pricedStorefront())
    }

    /** Every pack free: "Free" would suggest the others cost money, so it wears "New". */
    @Test fun storeFeaturedNew() = capture("holiday-store-featured-new") {
        Store(availablePacks = setOf(ClockFaceGroup.ESSENTIALS), storefront = freeStorefront())
    }

    /** After Add: no featured card, and the pack is an ordinary section of the user's faces. */
    @Test fun storeAfterAdding() = capture("holiday-store-after-adding") {
        Store(
            availablePacks = setOf(ClockFaceGroup.HOLIDAY, ClockFaceGroup.ESSENTIALS),
            storefront = pricedStorefront(),
        )
    }

    @Test fun storeFeaturedHebrew() = capture("holiday-store-featured-he", locale = "iw") {
        Store(availablePacks = setOf(ClockFaceGroup.ESSENTIALS), storefront = pricedStorefront())
    }

    // ── Dashboard ─────────────────────────────────────────────────────────────

    @Test fun dashboardNudge() = capture("holiday-dashboard-nudge") {
        DashboardReadyPreview(state = dashboardState(), holidayPackPromo = HolidayPackPromoUi.OFFER)
    }

    @Test fun dashboardNudgeFreeDark() = capture("holiday-dashboard-nudge-free-dark", darkTheme = true) {
        DashboardReadyPreview(
            state = dashboardState(),
            holidayPackPromo = HolidayPackPromoUi.OFFER,
            holidayPackShowsFree = true,
        )
    }

    @Test fun dashboardNudgeAdded() = capture("holiday-dashboard-nudge-added") {
        DashboardReadyPreview(state = dashboardState(), holidayPackPromo = HolidayPackPromoUi.ADDED)
    }

    @Test fun dashboardNudgeAddedDark() = capture("holiday-dashboard-nudge-added-dark", darkTheme = true) {
        DashboardReadyPreview(state = dashboardState(), holidayPackPromo = HolidayPackPromoUi.ADDED)
    }

    @Test fun dashboardNudgeFailed() = capture("holiday-dashboard-nudge-failed") {
        DashboardReadyPreview(
            state = dashboardState(),
            holidayPackPromo = HolidayPackPromoUi.OFFER_FAILED,
            holidayPackShowsFree = true,
        )
    }

    @Test fun dashboardNudgeHebrew() = capture("holiday-dashboard-nudge-he", locale = "iw") {
        DashboardReadyPreview(
            state = dashboardState(),
            holidayPackPromo = HolidayPackPromoUi.OFFER,
            holidayPackShowsFree = true,
        )
    }

    @Test fun dashboardNudgeLargestFont() = capture("holiday-dashboard-nudge-font-200", fontScale = 2f) {
        DashboardReadyPreview(
            state = dashboardState(),
            holidayPackPromo = HolidayPackPromoUi.OFFER,
            holidayPackShowsFree = true,
        )
    }

    @Composable
    private fun Store(availablePacks: Set<ClockFaceGroup>, storefront: ClockFacePackStorefront) {
        ClockFaceStoreScreen(
            selected = ClockStyle.MINIMAL,
            availablePacks = availablePacks,
            storefront = storefront,
            justUnlocked = emptySet(),
            appVersion = "1.4.0",
            onSelect = {}, onInstallPack = {}, onBuyPack = {}, onBuyAllPacks = {},
            onRemovePack = {}, onRestore = {}, onDismissUnlocked = {}, onBack = {},
            holidaySeason = true,
        )
    }

    /** Paid packs on, nothing bought. Play prices what it sells, so the free pack has no entry. */
    private fun pricedStorefront() = ClockFacePackStorefront(
        prices = ClockFacePackProducts.purchasablePacks.associateWith { "₪5.00" },
        allPacksPrice = "₪15.00",
        availability = BillingAvailability.AVAILABLE,
    )

    /** Paid packs off: every sellable pack reported as owned, as `FreeClockFacePackStore` does. */
    private fun freeStorefront() = ClockFacePackStorefront(
        owned = ClockFacePackProducts.purchasablePacks.toSet(),
        availability = BillingAvailability.AVAILABLE,
    )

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
    }
}
