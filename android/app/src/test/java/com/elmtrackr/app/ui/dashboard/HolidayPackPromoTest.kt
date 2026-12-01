package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.billing.ClockFacePackEntitlements
import com.elmtrackr.app.billing.FreeClockFacePackEntitlements
import com.elmtrackr.app.data.clockfaces.ClockFacePackInstaller
import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.data.local.preferences.ClockFacePreferences
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.Profile
import com.elmtrackr.app.fake.FakeAppPreferencesStore
import com.elmtrackr.app.fake.FakeAuthRepository
import com.elmtrackr.app.fake.FakeClockFacePreferences
import com.elmtrackr.app.fake.FakeCompensationProfilesRepository
import com.elmtrackr.app.fake.FakeFeatureDiscoveryPreferences
import com.elmtrackr.app.fake.FakePremiumProfilesRepository
import com.elmtrackr.app.fake.FakeProjectsRepository
import com.elmtrackr.app.fake.FakeReportsRepository
import com.elmtrackr.app.fake.FakeReviewPromptRecorder
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.fake.FakeSetupChecklistPreferences
import com.elmtrackr.app.fake.FakeShiftsRepository
import com.elmtrackr.app.fake.FakeTasksRepository
import com.elmtrackr.app.fake.FakeWidgetPinInspector
import com.elmtrackr.app.ui.dashboard.DashboardViewModel.HolidayPackPromo
import com.elmtrackr.app.ui.dashboard.DashboardViewModel.HolidayPackPromoStatus
import com.elmtrackr.app.ui.seasonal.deviceToday
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The dashboard's Holiday-pack nudge: when it shows, and what Add and the × do.
 *
 * Two halves. `resolveHolidayPackPromo` is the rule the screen applies and is
 * tested directly, date by date. The view-model half is what the buttons do —
 * through the real installer, because "adding from the dashboard leaves the pack
 * installed and the selected face unchanged" is only true if that is the path
 * taken.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HolidayPackPromoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val december = LocalDate.of(2026, 12, 10)

    private fun promo(
        stored: Set<ClockFaceGroup> = emptySet(),
        dismissedYear: String? = null,
        status: HolidayPackPromoStatus = HolidayPackPromoStatus.OFFER,
    ) = HolidayPackPromo(storedPacks = stored, dismissedYear = dismissedYear, sellsPacks = false, status = status)

    // ── The rule ──────────────────────────────────────────────────────────────

    @Test
    fun `nothing is shown until the stored packs are known`() {
        assertNull(resolveHolidayPackPromo(null, december, ClockStyle.CLASSIC))
    }

    @Test
    fun `the offer is shown in December when the pack is not installed`() {
        assertEquals(HolidayPackPromoUi.OFFER, resolveHolidayPackPromo(promo(), december, ClockStyle.CLASSIC))
    }

    @Test
    fun `the offer follows the calendar, from 1 to 31 December`() {
        val cases = mapOf(
            LocalDate.of(2026, 11, 30) to null,
            LocalDate.of(2026, 12, 1) to HolidayPackPromoUi.OFFER,
            LocalDate.of(2026, 12, 31) to HolidayPackPromoUi.OFFER,
            LocalDate.of(2027, 1, 1) to null,
        )
        for ((date, expected) in cases) {
            assertEquals("on $date", expected, resolveHolidayPackPromo(promo(), date, ClockStyle.CLASSIC))
        }
    }

    @Test
    fun `no offer once the pack is stored as installed`() {
        assertNull(
            resolveHolidayPackPromo(promo(stored = setOf(ClockFaceGroup.HOLIDAY)), december, ClockStyle.CLASSIC),
        )
    }

    /**
     * A selection synced from another device makes its pack available here without
     * the pack ever being stored. Offering to add what the clock above is already
     * drawing would be nonsense.
     */
    @Test
    fun `no offer when the selected face is a Holiday face`() {
        assertNull(resolveHolidayPackPromo(promo(), december, ClockStyle.EVERGREEN))
    }

    @Test
    fun `the offer does not wait for the settings to load`() {
        assertEquals(HolidayPackPromoUi.OFFER, resolveHolidayPackPromo(promo(), december, selected = null))
    }

    @Test
    fun `a dismissal silences this December and not the next`() {
        val dismissed = promo(dismissedYear = "2026")
        assertNull(resolveHolidayPackPromo(dismissed, december, ClockStyle.CLASSIC))
        assertEquals(
            HolidayPackPromoUi.OFFER,
            resolveHolidayPackPromo(dismissed, LocalDate.of(2027, 12, 10), ClockStyle.CLASSIC),
        )
    }

    @Test
    fun `an unreadable dismissal is treated as none`() {
        assertEquals(
            HolidayPackPromoUi.OFFER,
            resolveHolidayPackPromo(promo(dismissedYear = "garbage"), december, ClockStyle.CLASSIC),
        )
    }

    @Test
    fun `a failed add keeps the offer, saying so`() {
        assertEquals(
            HolidayPackPromoUi.OFFER_FAILED,
            resolveHolidayPackPromo(promo(status = HolidayPackPromoStatus.FAILED), december, ClockStyle.CLASSIC),
        )
    }

    /**
     * The pack is installed by the time this shows, which would otherwise take the
     * card away before the user had read what happened.
     */
    @Test
    fun `the confirmation stays although the pack is now installed`() {
        val added = promo(stored = setOf(ClockFaceGroup.HOLIDAY), status = HolidayPackPromoStatus.ADDED)
        assertEquals(HolidayPackPromoUi.ADDED, resolveHolidayPackPromo(added, december, ClockStyle.CLASSIC))
        // Even if the session runs past midnight on the 31st.
        assertEquals(
            HolidayPackPromoUi.ADDED,
            resolveHolidayPackPromo(added, LocalDate.of(2027, 1, 1), ClockStyle.CLASSIC),
        )
    }

    @Test
    fun `nothing is shown while a shift is running, and it returns when the shift ends`() {
        val offer = promo()
        val added = promo(stored = setOf(ClockFaceGroup.HOLIDAY), status = HolidayPackPromoStatus.ADDED)
        assertNull(resolveHolidayPackPromo(offer, december, ClockStyle.CLASSIC, shiftRunning = true))
        assertNull(resolveHolidayPackPromo(added, december, ClockStyle.CLASSIC, shiftRunning = true))
        assertEquals(
            HolidayPackPromoUi.OFFER,
            resolveHolidayPackPromo(offer, december, ClockStyle.CLASSIC, shiftRunning = false),
        )
        assertEquals(
            HolidayPackPromoUi.ADDED,
            resolveHolidayPackPromo(added, december, ClockStyle.CLASSIC, shiftRunning = false),
        )
    }

    // ── The buttons ───────────────────────────────────────────────────────────

    private val calendar: Clock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC)
    private val discoveryPrefs = FakeFeatureDiscoveryPreferences()
    private val settingsRepo = FakeSettingsRepository()

    private fun buildVm(
        clockFacePrefs: ClockFacePreferences = FakeClockFacePreferences(),
        entitlements: ClockFacePackEntitlements = FreeClockFacePackEntitlements(),
        withInstaller: Boolean = true,
    ) = DashboardViewModel(
        FakeShiftsRepository(), settingsRepo, FakeReportsRepository(),
        FakeAuthRepository().apply {
            setProfile(Profile("u1", "test@test.com", null, Instant.EPOCH, Instant.EPOCH))
        },
        FakeCompensationProfilesRepository(), FakeTasksRepository(), FakeAppPreferencesStore(),
        FakePremiumProfilesRepository(), FakeSetupChecklistPreferences(), FakeWidgetPinInspector(),
        FakeProjectsRepository(), discoveryPrefs, FakeReviewPromptRecorder(),
        computationDispatcher = mainDispatcherRule.dispatcher,
        clockFacePackInstaller = if (withInstaller) ClockFacePackInstaller(entitlements, clockFacePrefs) else null,
        calendarClock = calendar,
    )

    @Test
    fun `the view model reports the stored packs and an open offer`() = runTest {
        val vm = buildVm(FakeClockFacePreferences(initialPacks = setOf("NATURE")))
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        val promo = vm.holidayPackPromo.value!!
        assertEquals(setOf(ClockFaceGroup.NATURE), promo.storedPacks)
        assertEquals(HolidayPackPromoStatus.OFFER, promo.status)
        assertNull(promo.dismissedYear)
        assertEquals(false, promo.sellsPacks)
        job.cancel()
    }

    @Test
    fun `adding from the dashboard installs the pack and turns the offer into the confirmation`() = runTest {
        val clockFacePrefs = FakeClockFacePreferences(initial = listOf("VINYL"), initialPacks = setOf("NATURE"))
        val vm = buildVm(clockFacePrefs)
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        vm.addHolidayPack()
        advanceUntilIdle()

        assertEquals(setOf("NATURE", "HOLIDAY"), clockFacePrefs.installedClockFacePacks)
        // Nothing about which face is on the clock moved.
        assertEquals(listOf("VINYL"), clockFacePrefs.recentClockFaces)
        assertNull(settingsRepo.getSettings("u1"))
        val today = deviceToday(calendar)
        assertEquals(
            HolidayPackPromoUi.ADDED,
            resolveHolidayPackPromo(vm.holidayPackPromo.value, today, ClockStyle.CLASSIC),
        )
        job.cancel()
    }

    @Test
    fun `closing the confirmation puts it away without recording a dismissal`() = runTest {
        val vm = buildVm()
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()
        vm.addHolidayPack()
        advanceUntilIdle()

        vm.dismissHolidayPackPromo()
        advanceUntilIdle()

        assertNull(discoveryPrefs.holidayPackPromoDismissedYear)
        assertNull(resolveHolidayPackPromo(vm.holidayPackPromo.value, deviceToday(calendar), ClockStyle.CLASSIC))
        job.cancel()
    }

    @Test
    fun `dismissing the offer records this calendar year and hides it`() = runTest {
        val vm = buildVm()
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        vm.dismissHolidayPackPromo()
        advanceUntilIdle()

        val today = deviceToday(calendar)
        assertEquals(today.year.toString(), discoveryPrefs.holidayPackPromoDismissedYear)
        assertNull(resolveHolidayPackPromo(vm.holidayPackPromo.value, today, ClockStyle.CLASSIC))
        job.cancel()
    }

    @Test
    fun `a failed add leaves the pack off and the offer up, marked as failed`() = runTest {
        val failing = object : ClockFacePreferences {
            override val preferences: Flow<AppPreferenceValues> = flowOf(AppPreferenceValues())
            override suspend fun setRecentClockFaces(styleNames: List<String>) = Unit
            override suspend fun setInstalledClockFacePacks(packNames: Set<String>) = throw IOException("disk full")
            override suspend fun setRemovedClockFacePacks(packNames: Set<String>) = Unit
        }
        val vm = buildVm(failing)
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        vm.addHolidayPack()
        advanceUntilIdle()

        assertEquals(
            HolidayPackPromoUi.OFFER_FAILED,
            resolveHolidayPackPromo(vm.holidayPackPromo.value, deviceToday(calendar), ClockStyle.CLASSIC),
        )
        job.cancel()
    }

    @Test
    fun `with paid packs on the card is told that packs are sold`() = runTest {
        val nothingBought = object : ClockFacePackEntitlements {
            override suspend fun isEntitled(pack: ClockFaceGroup) = pack.isBundled || pack.isFree
            override suspend fun anyPackRequiresPurchase() = true
            override fun observeOwned(): Flow<Set<ClockFaceGroup>> = flowOf(emptySet())
        }
        val clockFacePrefs = FakeClockFacePreferences()
        val vm = buildVm(clockFacePrefs, nothingBought)
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        assertTrue(vm.holidayPackPromo.value!!.sellsPacks)

        // And the free pack is still added without a purchase.
        vm.addHolidayPack()
        advanceUntilIdle()
        assertEquals(setOf("HOLIDAY"), clockFacePrefs.installedClockFacePacks)
        job.cancel()
    }

    @Test
    fun `without an installer there is never an offer`() = runTest {
        val vm = buildVm(withInstaller = false)
        val job = launch { vm.holidayPackPromo.collect { } }
        advanceUntilIdle()

        assertNull(vm.holidayPackPromo.value)
        vm.addHolidayPack() // must not throw
        advanceUntilIdle()
        assertNull(vm.holidayPackPromo.value)
        job.cancel()
    }
}
