package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.billing.ClockFacePackEntitlements
import com.elmtrackr.app.billing.FreeClockFacePackEntitlements
import com.elmtrackr.app.data.clockfaces.ClockFacePackInstaller
import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.data.local.preferences.ClockFacePreferences
import com.elmtrackr.app.data.orbit.OrbitEntryPoints
import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.data.seasonal.SeasonalFeatureFlag
import com.elmtrackr.app.domain.dashboard.DashboardPromo
import com.elmtrackr.app.domain.dashboard.DashboardPromoInputs
import com.elmtrackr.app.domain.dashboard.resolveDashboardPromos
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.Profile
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.whatsnew.WHATS_NEW_RELEASE
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.HOLIDAY_PACK
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.ORBIT
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.SEASONAL_THEME
import com.elmtrackr.app.fake.FakeAppPreferencesStore
import com.elmtrackr.app.fake.FakeAuthRepository
import com.elmtrackr.app.fake.FakeClockFacePreferences
import com.elmtrackr.app.fake.FakeCompensationProfilesRepository
import com.elmtrackr.app.fake.FakeCurrentUserProvider
import com.elmtrackr.app.fake.FakeFeatureDiscoveryPreferences
import com.elmtrackr.app.fake.FakeOrbitPreferences
import com.elmtrackr.app.fake.FakeOrbitRepository
import com.elmtrackr.app.fake.FakePremiumProfilesRepository
import com.elmtrackr.app.fake.FakeProjectsRepository
import com.elmtrackr.app.fake.FakeReportsRepository
import com.elmtrackr.app.fake.FakeReviewPromptRecorder
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.fake.FakeSetupChecklistPreferences
import com.elmtrackr.app.fake.FakeShiftsRepository
import com.elmtrackr.app.fake.FakeTasksRepository
import com.elmtrackr.app.fake.FakeWidgetPinInspector
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.whatsnew.WhatsNewSession
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The "What's new" sequence as the dashboard decides it: which cards an existing
 * user is shown, what holds it back, and that every way out records the release —
 * once, and for good.
 *
 * The rules themselves are `resolveWhatsNew`'s and are tested there, input by
 * input. This is the wiring: where each input comes from, and what the buttons do.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DashboardWhatsNewTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val shifts = FakeShiftsRepository()
    private val settings = FakeSettingsRepository()
    private val discovery = FakeFeatureDiscoveryPreferences(
        // The Paid Projects wizard has been answered, unless a test says otherwise.
        AppPreferenceValues(paidProjectsDiscoveryDismissed = true),
    )
    private val review = FakeReviewPromptRecorder()
    private val session = WhatsNewSession()
    private val clockFacePrefs = FakeClockFacePreferences(initial = listOf("VINYL"))
    private val orbitRepository = FakeOrbitRepository(mapOf(2026 to orbitYear()))
    private val orbitFlag = Flag(enabled = true)
    private val seasonal = SeasonalFlag(enabled = true)

    /** 10 December 2026: the season is on and Orbit is open. */
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private fun existingUser(
        onboardingCompleted: Boolean = true,
        insights: Boolean = true,
        clockStyle: ClockStyle = ClockStyle.VINYL,
    ): UserSettings = OrbitFixtures.settings().copy(
        onboardingCompleted = onboardingCompleted,
        featuresInsights = insights,
        clockStyle = clockStyle,
    )

    private fun buildVm(
        packPrefs: ClockFacePreferences = clockFacePrefs,
        entitlements: ClockFacePackEntitlements = FreeClockFacePackEntitlements(),
        withInstaller: Boolean = true,
        withOrbit: Boolean = true,
    ) = DashboardViewModel(
        shifts, settings, FakeReportsRepository(),
        FakeAuthRepository().apply {
            setProfile(Profile(USER, "test@test.com", null, Instant.EPOCH, Instant.EPOCH))
        },
        FakeCompensationProfilesRepository(), FakeTasksRepository(), FakeAppPreferencesStore(),
        FakePremiumProfilesRepository(), FakeSetupChecklistPreferences(), FakeWidgetPinInspector(),
        FakeProjectsRepository(), discovery, review,
        computationDispatcher = mainDispatcherRule.dispatcher,
        clockFacePackInstaller = if (withInstaller) ClockFacePackInstaller(entitlements, packPrefs) else null,
        calendarClock = clock,
        orbitEntryPoints = if (withOrbit) {
            OrbitEntryPoints(
                FakeCurrentUserProvider(USER), settings, shifts, orbitRepository, FakeOrbitPreferences(), orbitFlag, clock,
            )
        } else {
            null
        },
        whatsNewSession = session,
        seasonalFlag = seasonal,
    )

    /** Collects the dashboard and the dialog's details, as the screen does. */
    private fun TestScope.open(vm: DashboardViewModel): Job {
        val job = launch {
            launch { vm.uiState.collect { } }
            launch { vm.whatsNewDetails.collect { } }
        }
        advanceUntilIdle()
        return job
    }

    private fun DashboardViewModel.cards(): List<WhatsNewCard> =
        (uiState.value as DashboardUiState.Ready).whatsNewCards

    // ── Who sees it ───────────────────────────────────────────────────────────

    @Test
    fun `an existing user in December is shown all three cards`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)

        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), vm.cards())
        assertEquals(2026, vm.whatsNewDetails.value.orbitYear)
        assertNull("showing is not seeing", discovery.whatsNewSeenRelease)
        job.cancel()
    }

    /** Decision D6. Onboarding records the release itself; the dashboard only stays out of it. */
    @Test
    fun `a new user who has not finished onboarding sees nothing and nothing is recorded`() = runTest {
        settings.setSettings(existingUser(onboardingCompleted = false))
        val vm = buildVm()
        val job = open(vm)

        assertTrue(vm.cards().isEmpty())
        assertNull(discovery.whatsNewSeenRelease)
        job.cancel()
    }

    @Test
    fun `a device that has seen the release shows nothing, and does not price the year to decide`() = runTest {
        settings.setSettings(existingUser())
        discovery.setWhatsNewSeenRelease(WHATS_NEW_RELEASE)
        // December, so the dashboard's own Orbit card prices the year; this is
        // about the request "What's new" would add on top of that.
        clock.now = at("2027-03-10", "12:00")
        val vm = buildVm()
        val job = open(vm)

        assertTrue(vm.cards().isEmpty())
        assertTrue(orbitRepository.summaryRequests.isEmpty())
        job.cancel()
    }

    // ── Which cards ───────────────────────────────────────────────────────────

    @Test
    fun `the seasonal card follows the calendar, the user's switch and the build's`() = runTest {
        settings.setSettings(existingUser())

        clock.now = at("2027-01-05", "12:00")
        val january = buildVm()
        val januaryJob = open(january)
        assertEquals(listOf(HOLIDAY_PACK, ORBIT), january.cards())
        januaryJob.cancel()

        clock.now = at("2026-12-10", "12:00")
        seasonal.enabled = false
        val switchedOffInBuild = buildVm()
        val buildJob = open(switchedOffInBuild)
        assertEquals(listOf(HOLIDAY_PACK, ORBIT), switchedOffInBuild.cards())
        buildJob.cancel()
    }

    @Test
    fun `a user who switched the seasonal touches off is not shown the card about them`() = runTest {
        settings.setSettings(existingUser())
        val touchesOff = FakeFeatureDiscoveryPreferences(
            AppPreferenceValues(paidProjectsDiscoveryDismissed = true, seasonalTouchesEnabled = false),
        )
        val vm = DashboardViewModel(
            shifts, settings, FakeReportsRepository(),
            FakeAuthRepository().apply {
                setProfile(Profile(USER, "test@test.com", null, Instant.EPOCH, Instant.EPOCH))
            },
            FakeCompensationProfilesRepository(), FakeTasksRepository(), FakeAppPreferencesStore(),
            FakePremiumProfilesRepository(), FakeSetupChecklistPreferences(), FakeWidgetPinInspector(),
            FakeProjectsRepository(), touchesOff, review,
            computationDispatcher = mainDispatcherRule.dispatcher,
            clockFacePackInstaller = ClockFacePackInstaller(FreeClockFacePackEntitlements(), clockFacePrefs),
            calendarClock = clock,
            whatsNewSession = session,
            seasonalFlag = seasonal,
        )
        val job = open(vm)

        assertEquals(listOf(HOLIDAY_PACK), vm.cards())
        job.cancel()
    }

    @Test
    fun `the pack card is left out when the pack is installed, or already on the clock`() = runTest {
        settings.setSettings(existingUser())
        val installed = buildVm(packPrefs = FakeClockFacePreferences(initialPacks = setOf("HOLIDAY")))
        val installedJob = open(installed)
        assertEquals(listOf(SEASONAL_THEME, ORBIT), installed.cards())
        installedJob.cancel()

        // A Holiday face synced from another device makes its pack available here.
        settings.setSettings(existingUser(clockStyle = ClockStyle.EVERGREEN))
        val selected = buildVm()
        val selectedJob = open(selected)
        assertEquals(listOf(SEASONAL_THEME, ORBIT), selected.cards())
        selectedJob.cancel()
    }

    @Test
    fun `the Orbit card needs an eligible year, Insights on and Orbit in the build`() = runTest {
        // Insights off (decision D7).
        settings.setSettings(existingUser(insights = false))
        val hidden = buildVm()
        val hiddenJob = open(hidden)
        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK), hidden.cards())
        hiddenJob.cancel()

        // The kill switch.
        settings.setSettings(existingUser())
        orbitFlag.enabled = false
        val off = buildVm()
        val offJob = open(off)
        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK), off.cards())
        offJob.cancel()

        // A year with too few shifts: December 2027 has none on record.
        orbitFlag.enabled = true
        clock.now = at("2027-12-10", "12:00")
        val thin = buildVm()
        val thinJob = open(thin)
        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK), thin.cards())
        thinJob.cancel()
    }

    /** A release that slipped: in March the year is still there to open, as final. */
    @Test
    fun `out of season Orbit is still introduced, and the year named is the one it opens`() = runTest {
        settings.setSettings(existingUser())
        clock.now = at("2027-03-10", "12:00")
        val vm = buildVm()
        val job = open(vm)

        assertEquals(listOf(HOLIDAY_PACK, ORBIT), vm.cards())
        assertEquals(2026, vm.whatsNewDetails.value.orbitYear)
        job.cancel()
    }

    // ── Nothing to say ────────────────────────────────────────────────────────

    @Test
    fun `with no card that applies the release is recorded without anything being shown`() = runTest {
        settings.setSettings(existingUser(insights = false))
        clock.now = at("2027-02-10", "12:00")
        val vm = buildVm(packPrefs = FakeClockFacePreferences(initialPacks = setOf("HOLIDAY")))
        val job = open(vm)

        assertTrue(vm.cards().isEmpty())
        assertEquals(WHATS_NEW_RELEASE, discovery.whatsNewSeenRelease)
        assertEquals("recorded once, not on every emission", 1, discovery.whatsNewSeenWrites)
        assertEquals("nothing was shown, so nothing was announced", 0, review.whatsNewShown)
        job.cancel()
    }

    // ── What holds it back ────────────────────────────────────────────────────

    @Test
    fun `it waits while a shift is running, and comes up when the shift ends`() = runTest {
        settings.setSettings(existingUser())
        val running = shifts.clockIn(USER, null)
        val vm = buildVm()
        val job = open(vm)

        assertTrue(vm.cards().isEmpty())
        assertNull("waiting is not seeing", discovery.whatsNewSeenRelease)

        shifts.clockOut(running.id)
        advanceUntilIdle()

        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), vm.cards())
        job.cancel()
    }

    @Test
    fun `it waits when the app was opened for an action, for the whole of that visit`() = runTest {
        settings.setSettings(existingUser())
        session.onLaunch(forAction = true, fresh = true)
        val vm = buildVm()
        val job = open(vm)

        assertTrue(vm.cards().isEmpty())
        assertNull(discovery.whatsNewSeenRelease)
        // The hand-over is cleared, so it cannot reach a later launch…
        assertFalse(session.launchedForAction.value)
        // …and clearing it does not let the sequence through on this one.
        advanceUntilIdle()
        assertTrue(vm.cards().isEmpty())
        job.cancel()
    }

    /**
     * Back on the main screen sends the task to the background without finishing the
     * activity (Android 12 and later), so the icon resumes the same dashboard.
     */
    @Test
    fun `leaving the app ends the visit, and coming back from the icon shows it`() = runTest {
        settings.setSettings(existingUser())
        session.onLaunch(forAction = true, fresh = true)
        val vm = buildVm()
        val job = open(vm)
        assertTrue(vm.cards().isEmpty())

        session.onBackgrounded()
        advanceUntilIdle()

        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), vm.cards())
        job.cancel()
    }

    @Test
    fun `leaving and coming back through another action keeps it waiting`() = runTest {
        settings.setSettings(existingUser())
        session.onLaunch(forAction = true, fresh = true)
        val vm = buildVm()
        val job = open(vm)

        // Home, then the widget: onStop, then onNewIntent, in that order.
        session.onBackgrounded()
        session.onLaunch(forAction = true, fresh = false)
        advanceUntilIdle()

        assertTrue(vm.cards().isEmpty())
        assertNull(discovery.whatsNewSeenRelease)
        job.cancel()
    }

    @Test
    fun `a new activity started from the icon shows it`() = runTest {
        settings.setSettings(existingUser())
        session.onLaunch(forAction = true, fresh = true)
        val first = buildVm()
        val firstJob = open(first)
        assertTrue(first.cards().isEmpty())
        firstJob.cancel()

        // A new activity, started from the launcher icon, with its own view model.
        session.onLaunch(forAction = false, fresh = true)
        val second = buildVm()
        val secondJob = open(second)

        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), second.cards())
        secondJob.cancel()
    }

    /** A notification tapped while the app sat in the background reaches the same dashboard. */
    @Test
    fun `an action that arrives while the dashboard is alive takes the sequence down`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)
        assertEquals(3, vm.cards().size)

        session.onLaunch(forAction = true, fresh = false)
        advanceUntilIdle()

        assertTrue(vm.cards().isEmpty())
        assertNull("put away, not seen", discovery.whatsNewSeenRelease)
        job.cancel()
    }

    @Test
    fun `it waits behind the Paid Projects wizard, and for the rest of that visit once the wizard is answered`() =
        runTest {
            settings.setSettings(existingUser().copy(featuresPaidProjects = false))
            discovery.setPaidProjectsDiscoveryDismissed(false)
            val vm = buildVm()
            val job = open(vm)

            val ready = vm.uiState.value as DashboardUiState.Ready
            assertTrue(ready.showPaidProjectsWizard)
            assertTrue("never both", ready.whatsNewCards.isEmpty())

            vm.dismissPaidProjectsWizard()
            advanceUntilIdle()

            val after = vm.uiState.value as DashboardUiState.Ready
            assertFalse(after.showPaidProjectsWizard)
            assertTrue("one announcement a visit", after.whatsNewCards.isEmpty())
            assertNull(discovery.whatsNewSeenRelease)

            // The user leaves and comes back from the icon, to the same dashboard:
            // the wizard is answered, and it is this one's turn.
            session.onBackgrounded()
            advanceUntilIdle()
            assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), vm.cards())
            job.cancel()

            // And so it is for a dashboard started afresh.
            val next = buildVm()
            val nextJob = open(next)
            assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), next.cards())
            nextJob.cancel()
        }

    /** Leaving while the wizard is still up must not let the sequence in beside it. */
    @Test
    fun `a wizard that is still up keeps the sequence away across a departure`() = runTest {
        settings.setSettings(existingUser().copy(featuresPaidProjects = false))
        discovery.setPaidProjectsDiscoveryDismissed(false)
        val vm = buildVm()
        val job = open(vm)

        session.onBackgrounded()
        advanceUntilIdle()

        val ready = vm.uiState.value as DashboardUiState.Ready
        assertTrue(ready.showPaidProjectsWizard)
        assertTrue(ready.whatsNewCards.isEmpty())
        job.cancel()
    }

    // ── Every way out records it ──────────────────────────────────────────────

    /**
     * Skip, Close, Later, Open my Orbit, the last card's button and Back on the first
     * card all end in this one call (see `WhatsNewDialog` and `DashboardScreen`).
     */
    @Test
    fun `closing the sequence records the release and takes it down at once`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)
        assertEquals(3, vm.cards().size)

        vm.markWhatsNewSeen()
        advanceUntilIdle()

        assertEquals(WHATS_NEW_RELEASE, discovery.whatsNewSeenRelease)
        assertTrue(vm.cards().isEmpty())
        job.cancel()
    }

    @Test
    fun `it is shown once - a later launch on the same device finds it seen`() = runTest {
        settings.setSettings(existingUser())
        val first = buildVm()
        val firstJob = open(first)
        first.markWhatsNewSeen()
        advanceUntilIdle()
        firstJob.cancel()

        val second = buildVm()
        val secondJob = open(second)

        assertTrue(second.cards().isEmpty())
        assertEquals(1, discovery.whatsNewSeenWrites)
        secondJob.cancel()
    }

    /** A dialog killed without an explicit exit starts again, from the first card. */
    @Test
    fun `a sequence that was shown and never closed is shown again`() = runTest {
        settings.setSettings(existingUser())
        val first = buildVm()
        val firstJob = open(first)
        assertEquals(3, first.cards().size)
        firstJob.cancel()

        val second = buildVm()
        val secondJob = open(second)
        assertEquals(3, second.cards().size)
        secondJob.cancel()
    }

    // ── Card 2's button ───────────────────────────────────────────────────────

    @Test
    fun `adding the pack installs it, keeps the card up and leaves the selected face alone`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)

        vm.addWhatsNewPack()
        advanceUntilIdle()

        assertEquals(setOf("HOLIDAY"), clockFacePrefs.installedClockFacePacks)
        assertTrue(vm.whatsNewDetails.value.packAdded)
        assertFalse(vm.whatsNewDetails.value.packAdding)
        // Installed now — which must not take the card away from under "Added to your faces".
        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT), vm.cards())
        // Nothing about which face is on the clock moved.
        assertEquals(listOf("VINYL"), clockFacePrefs.recentClockFaces)
        assertEquals(ClockStyle.VINYL, settings.getSettings(USER)?.clockStyle)
        assertNull("adding is not leaving", discovery.whatsNewSeenRelease)
        job.cancel()
    }

    @Test
    fun `the card never flickers out while the pack is being added`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val seen = mutableListOf<List<WhatsNewCard>>()
        val job = launch {
            launch { vm.whatsNewDetails.collect { } }
            vm.uiState.collect { state -> (state as? DashboardUiState.Ready)?.let { seen += it.whatsNewCards } }
        }
        advanceUntilIdle()
        seen.clear()

        vm.addWhatsNewPack()
        advanceUntilIdle()

        assertTrue("card 2 stayed in every state: $seen", seen.all { HOLIDAY_PACK in it })
        job.cancel()
    }

    @Test
    fun `a pack that could not be written leaves the button, says so, and adds nothing`() = runTest {
        val failing = object : ClockFacePreferences {
            override val preferences: Flow<AppPreferenceValues> = flowOf(AppPreferenceValues())
            override suspend fun setRecentClockFaces(styleNames: List<String>) = Unit
            override suspend fun setInstalledClockFacePacks(packNames: Set<String>) = throw IOException("disk full")
            override suspend fun setRemovedClockFacePacks(packNames: Set<String>) = Unit
        }
        settings.setSettings(existingUser())
        val vm = buildVm(packPrefs = failing)
        val failures = mutableListOf<Unit>()
        val job = open(vm)
        val failureJob = launch { vm.whatsNewPackFailures.collect { failures += it } }

        vm.addWhatsNewPack()
        advanceUntilIdle()

        assertEquals("the snackbar is asked for once", 1, failures.size)
        assertFalse(vm.whatsNewDetails.value.packAdded)
        assertFalse("the button is back", vm.whatsNewDetails.value.packAdding)
        assertTrue(HOLIDAY_PACK in vm.cards())

        // And it can be tried again.
        vm.addWhatsNewPack()
        advanceUntilIdle()
        assertEquals(2, failures.size)
        failureJob.cancel()
        job.cancel()
    }

    @Test
    fun `a pack the user is not entitled to is treated as a failure`() = runTest {
        val refusing = object : ClockFacePackEntitlements {
            override suspend fun isEntitled(pack: ClockFaceGroup) = false
            override suspend fun anyPackRequiresPurchase() = true
            override fun observeOwned(): Flow<Set<ClockFaceGroup>> = flowOf(emptySet())
        }
        settings.setSettings(existingUser())
        val vm = buildVm(entitlements = refusing)
        val failures = mutableListOf<Unit>()
        val job = open(vm)
        val failureJob = launch { vm.whatsNewPackFailures.collect { failures += it } }

        vm.addWhatsNewPack()
        advanceUntilIdle()

        assertEquals(1, failures.size)
        assertFalse(vm.whatsNewDetails.value.packAdded)
        assertTrue(clockFacePrefs.installedClockFacePacks.isEmpty())
        failureJob.cancel()
        job.cancel()
    }

    /** The rule the store's featured card and the dashboard nudge follow. */
    @Test
    fun `the badge says Free only where other packs carry prices`() = runTest {
        settings.setSettings(existingUser())
        val everythingFree = buildVm()
        val freeJob = open(everythingFree)
        assertFalse(everythingFree.whatsNewDetails.value.showFreeBadge)
        freeJob.cancel()

        val selling = object : ClockFacePackEntitlements {
            override suspend fun isEntitled(pack: ClockFaceGroup) = pack.isBundled || pack.isFree
            override suspend fun anyPackRequiresPurchase() = true
            override fun observeOwned(): Flow<Set<ClockFaceGroup>> = flowOf(emptySet())
        }
        val paid = buildVm(entitlements = selling)
        val paidJob = open(paid)
        assertTrue(paid.whatsNewDetails.value.showFreeBadge)
        paidJob.cancel()
    }

    @Test
    fun `without an installer there is no pack card, and Add does nothing`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm(withInstaller = false)
        val job = open(vm)

        assertEquals(listOf(SEASONAL_THEME, ORBIT), vm.cards())
        vm.addWhatsNewPack() // must not throw
        advanceUntilIdle()
        assertFalse(vm.whatsNewDetails.value.packAdded)
        job.cancel()
    }

    // ── While it is up ────────────────────────────────────────────────────────

    @Test
    fun `the activity is told while the sequence is up, and no review is asked for in that session`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)

        vm.onWhatsNewVisibilityChanged(true)
        assertTrue(session.dialogVisible.value)
        assertEquals(1, review.whatsNewShown)

        vm.onWhatsNewVisibilityChanged(false)
        assertFalse(session.dialogVisible.value)
        assertEquals("hiding it is not showing it again", 1, review.whatsNewShown)
        job.cancel()
    }

    /** The slot's own rule, with the value the dashboard feeds it. */
    @Test
    fun `the promo slot is empty while the sequence is up`() = runTest {
        settings.setSettings(existingUser())
        val vm = buildVm()
        val job = open(vm)
        val everything = DashboardPromoInputs(
            unresolvedRefundCount = 2,
            isRefundWindow = true,
            refundReminderDismissed = false,
            hasNoShifts = false,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            shiftRecapAvailable = true,
            holidayPackPromoEligible = true,
            whatsNewVisible = vm.cards().isNotEmpty(),
        )

        assertTrue(resolveDashboardPromos(everything).isEmpty())

        vm.markWhatsNewSeen()
        advanceUntilIdle()
        val after = everything.copy(whatsNewVisible = vm.cards().isNotEmpty())
        assertEquals(DashboardPromo.SHIFT_RECAP, resolveDashboardPromos(after).first())
        job.cancel()
    }

    private fun orbitYear() = OrbitBuilder.build(
        OrbitFixtures.inputs(shifts = OrbitFixtures.weekdayShifts(40, firstDate = "2026-03-01", minutes = 600)),
        today = LocalDate.of(2026, 12, 10),
    )!!

    private class Flag(override var enabled: Boolean) : OrbitFeatureFlag()

    private class SeasonalFlag(override var enabled: Boolean) : SeasonalFeatureFlag()

    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
