package com.elmtrackr.app.ui.orbit

import com.elmtrackr.app.data.orbit.OrbitEntryPointState
import com.elmtrackr.app.data.orbit.OrbitEntryPoints
import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.domain.model.Profile
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.orbit.OrbitThresholds
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.fake.FakeAppPreferencesStore
import com.elmtrackr.app.fake.FakeAuthRepository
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
import com.elmtrackr.app.ui.dashboard.DashboardViewModel
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The dashboard's Orbit card: what it prints for a given state, and how the
 * dashboard's view model keeps it up to date.
 *
 * When the card is offered at all is `OrbitAvailability`'s and `OrbitEntryPoints`'
 * to decide, and tested there. Here the questions are the card's own: the number it
 * promises, and what Play, the × and a return to the screen do to it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OrbitDashboardCardTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val year2026: OrbitYear = orbitYear(2026)

    // ── What the card prints ──────────────────────────────────────────────────

    private fun state(
        dashboard: OrbitDashboardState,
        summary: OrbitSummary? = year2026.summary(),
        edition: OrbitEdition = OrbitEdition.SO_FAR,
    ) = OrbitEntryPointState(
        seasonYear = 2026,
        edition = edition,
        dashboardState = dashboard,
        notificationApplies = false,
        shortcutApplies = true,
        introducible = true,
        summary = summary,
    )

    @Test
    fun `no state, or a state with nothing for the dashboard, is no card`() {
        assertNull(orbitDashboardCard(null))
        assertNull(orbitDashboardCard(state(OrbitDashboardState.NONE)))
        assertNull(orbitDashboardCard(state(OrbitDashboardState.FIRST_APPEARANCE, summary = null)))
    }

    @Test
    fun `the card carries the year, the edition and which of the two it is`() {
        val first = orbitDashboardCard(state(OrbitDashboardState.FIRST_APPEARANCE))!!
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, first.state)
        assertEquals(2026, first.year)
        assertEquals(OrbitEdition.SO_FAR, first.edition)

        val compact = orbitDashboardCard(state(OrbitDashboardState.COMPACT, edition = OrbitEdition.FINAL))!!
        assertEquals(OrbitDashboardState.COMPACT, compact.state)
        assertEquals(OrbitEdition.FINAL, compact.edition)
    }

    /**
     * The year qualifies for more cards than this build draws. The dashboard must
     * not announce a number the viewer then falls short of.
     */
    @Test
    fun `the card counts the cards the viewer will show, not the cards the year qualifies for`() {
        val drawn = year2026.cards.filter { it in ORBIT_DRAWN_CARDS }
        assertTrue(drawn.isNotEmpty())

        val card = orbitDashboardCard(state(OrbitDashboardState.FIRST_APPEARANCE))!!

        assertEquals(drawn.size, card.cardCount)
        assertEquals((drawn.size * OrbitThresholds.SECONDS_PER_CARD + 59) / 60, card.viewingMinutes)
    }

    @Test
    fun `the viewing time is eight seconds a card, rounded up to a minute`() {
        fun minutesFor(cards: Int): Int {
            val summary = year2026.summary().copy(
                cards = List(cards) { OrbitCardId.BIG_NUMBER },
                cardCount = cards,
            )
            return orbitDashboardCard(state(OrbitDashboardState.FIRST_APPEARANCE, summary))!!.viewingMinutes
        }
        assertEquals(1, minutesFor(4))
        assertEquals(1, minutesFor(7))
        assertEquals(2, minutesFor(8))
        assertEquals(2, minutesFor(11))
    }

    @Test
    fun `a year with nothing this build can draw has no card`() {
        val undrawable = year2026.summary().copy(cards = emptyList(), cardCount = 0)
        assertNull(orbitDashboardCard(state(OrbitDashboardState.FIRST_APPEARANCE, undrawable)))
    }

    // ── In the dashboard ──────────────────────────────────────────────────────

    private val shifts = FakeShiftsRepository()
    private val settings = FakeSettingsRepository().apply { setSettings(OrbitFixtures.settings()) }
    private val repository = FakeOrbitRepository(mapOf(2026 to year2026))
    private val preferences = FakeOrbitPreferences()
    private val flag = Flag(enabled = true)
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private fun buildVm(withOrbit: Boolean = true) = DashboardViewModel(
        shifts, settings, FakeReportsRepository(),
        FakeAuthRepository().apply {
            setProfile(Profile(USER, "test@test.com", null, Instant.EPOCH, Instant.EPOCH))
        },
        FakeCompensationProfilesRepository(), FakeTasksRepository(), FakeAppPreferencesStore(),
        FakePremiumProfilesRepository(), FakeSetupChecklistPreferences(), FakeWidgetPinInspector(),
        FakeProjectsRepository(), FakeFeatureDiscoveryPreferences(), FakeReviewPromptRecorder(),
        computationDispatcher = mainDispatcherRule.dispatcher,
        calendarClock = clock,
        orbitEntryPoints = if (withOrbit) {
            OrbitEntryPoints(FakeCurrentUserProvider(USER), settings, shifts, repository, preferences, flag, clock)
        } else {
            null
        },
    )

    @Test
    fun `in December an eligible user is shown the large card`() = runTest {
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()

        val card = vm.orbitCard.value!!
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, card.state)
        assertEquals(2026, card.year)
        assertEquals(OrbitEdition.SO_FAR, card.edition)
        job.cancel()
    }

    /** What the viewer does on opening: it marks the year, and the card follows. */
    @Test
    fun `opening Orbit turns the large card into the compact one`() = runTest {
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()

        preferences.markOpened(2026)
        advanceUntilIdle()

        assertEquals(OrbitDashboardState.COMPACT, vm.orbitCard.value?.state)
        job.cancel()
    }

    @Test
    fun `dismissing the compact card records the year and removes it`() = runTest {
        preferences.markOpened(2026)
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()
        assertEquals(OrbitDashboardState.COMPACT, vm.orbitCard.value?.state)

        vm.dismissOrbitCard()
        advanceUntilIdle()

        assertEquals(2026, preferences.current.dashboardDismissedYear)
        assertNull(vm.orbitCard.value)
        job.cancel()
    }

    @Test
    fun `a dismissal lasts until the next year's season`() = runTest {
        preferences.markOpened(2026)
        preferences.setDashboardDismissedYear(2026)
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()
        assertNull(vm.orbitCard.value)

        // Still January of the same season.
        clock.now = at("2027-01-20", "12:00")
        vm.refreshOrbit()
        advanceUntilIdle()
        assertNull(vm.orbitCard.value)
        job.cancel()
    }

    @Test
    fun `the card is gone while a shift runs and back when it ends`() = runTest {
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, vm.orbitCard.value?.state)

        val running = shifts.clockIn(USER, null)
        advanceUntilIdle()
        assertNull(vm.orbitCard.value)

        shifts.clockOut(running.id)
        advanceUntilIdle()
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, vm.orbitCard.value?.state)
        job.cancel()
    }

    @Test
    fun `returning to the dashboard on 1 February finds the card gone`() = runTest {
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, vm.orbitCard.value?.state)

        clock.now = at("2027-02-01", "07:00")
        vm.refreshOrbit()
        advanceUntilIdle()

        assertNull(vm.orbitCard.value)
        job.cancel()
    }

    /** Decision D7. */
    @Test
    fun `with Insights off there is no card, and the year is not priced`() = runTest {
        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()

        assertNull(vm.orbitCard.value)
        assertTrue(repository.summaryRequests.isEmpty())
        job.cancel()
    }

    @Test
    fun `with Orbit switched off in the build there is no card, and the year is not priced`() = runTest {
        flag.enabled = false
        val vm = buildVm()
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()

        assertNull(vm.orbitCard.value)
        assertTrue(repository.summaryRequests.isEmpty())
        job.cancel()
    }

    @Test
    fun `without the entry points there is never a card`() = runTest {
        val vm = buildVm(withOrbit = false)
        val job = launch { vm.orbitCard.collect { } }
        advanceUntilIdle()

        assertNull(vm.orbitCard.value)
        vm.refreshOrbit() // must not throw
        vm.dismissOrbitCard()
        advanceUntilIdle()
        assertNull(vm.orbitCard.value)
        job.cancel()
    }

    private fun orbitYear(year: Int): OrbitYear = OrbitBuilder.build(
        OrbitFixtures.inputs(
            // Long weekday shifts: enough overtime for the pay ladder, so the year
            // qualifies for cards beyond the ones this build draws.
            shifts = OrbitFixtures.weekdayShifts(40, firstDate = "$year-03-01", minutes = 600),
            year = year,
        ),
        today = LocalDate.of(2026, 12, 10),
    )!!

    private class Flag(override var enabled: Boolean) : OrbitFeatureFlag()

    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
