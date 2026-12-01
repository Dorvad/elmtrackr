package com.elmtrackr.app.ui.orbit

import androidx.lifecycle.SavedStateHandle
import com.elmtrackr.app.data.local.preferences.OrbitPreferenceValues
import com.elmtrackr.app.data.local.preferences.OrbitPreferences
import com.elmtrackr.app.data.local.preferences.OrbitResume
import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitRaise
import com.elmtrackr.app.domain.orbit.OrbitRateStep
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.fake.FakeCurrentUserProvider
import com.elmtrackr.app.fake.FakeOrbitPreferences
import com.elmtrackr.app.fake.FakeOrbitRepository
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.navigation.AppRoute
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * What the viewer does before it draws anything: which year, which card, whether to
 * open at all — and what it leaves behind when it closes.
 */
class OrbitViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val year2026: OrbitYear = orbitYear(2026)
    private val year2025: OrbitYear = orbitYear(2025)

    /** Where the share card is in the fixture year's sequence: the last card shown. */
    private val personaIndex: Int = year2026.cards.filter { it in ORBIT_DRAWN_CARDS }.lastIndex

    private val users = FakeCurrentUserProvider(USER)
    private val settings = FakeSettingsRepository().apply { setSettings(OrbitFixtures.settings()) }
    private val repository = FakeOrbitRepository(mapOf(2026 to year2026, 2025 to year2025))
    private val preferences = CountingOrbitPreferences()
    private val flag = Flag(enabled = true)

    /** 10 December 2026, midday in Jerusalem — in season, "so far". */
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private fun viewModel(year: String? = "2026", start: Int? = null) = OrbitViewModel(
        savedStateHandle = SavedStateHandle(
            buildMap {
                if (year != null) put(AppRoute.ORBIT_ARG_YEAR, year)
                if (start != null) put(AppRoute.ORBIT_ARG_START, start)
            },
        ),
        currentUserProvider = users,
        settingsRepository = settings,
        orbitRepository = repository,
        orbitPreferences = preferences,
        featureFlag = flag,
        calendarClock = clock,
    )

    private fun OrbitViewModel.ready() = state.value as OrbitUiState.Ready

    // ── Opening ───────────────────────────────────────────────────────────────

    @Test
    fun `the viewer is loading until the year has been worked out`() {
        repository.gate = CompletableDeferred()
        val vm = viewModel()
        assertEquals(OrbitUiState.Loading, vm.state.value)

        repository.gate!!.complete(Unit)

        assertEquals(2026, vm.ready().year.year)
        assertEquals(0, vm.ready().index)
    }

    @Test
    fun `the sequence is every card the year has, the raise included when the year has one`() {
        // The fixture year carries a raise. Whether a real year does is the build
        // flag's business, decided where the year is built; the viewer draws what it
        // is given.
        assertTrue(OrbitCardId.RAISE in year2026.cards)

        val cards = viewModel().ready().cards

        assertEquals(year2026.cards, cards)
        assertEquals(
            listOf(
                OrbitCardId.BIG_NUMBER,
                OrbitCardId.WORK_CLOCK,
                OrbitCardId.PAY_LADDER,
                OrbitCardId.RAISE,
                OrbitCardId.STREAKS,
                OrbitCardId.FAVOURITE_CLOCK,
                OrbitCardId.PERSONA,
            ),
            cards,
        )
    }

    @Test
    fun `every card has a drawing`() {
        assertEquals(OrbitCardId.entries.toSet(), ORBIT_DRAWN_CARDS)
    }

    @Test
    fun `a year with no Orbit closes instead of showing an empty viewer`() {
        val vm = viewModel(year = "2024")
        assertEquals(OrbitUiState.Closed, vm.state.value)
        assertEquals(listOf(2024), repository.requests)
        // Nothing was opened, so nothing is remembered as opened.
        assertTrue(preferences.current.openedYears.isEmpty())
    }

    @Test
    fun `a year that is not a year closes without reaching the repository`() {
        for (bad in listOf("soon", "26", "1999", "20260", "2026.0", "")) {
            assertEquals("for '$bad'", OrbitUiState.Closed, viewModel(year = bad).state.value)
        }
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun `with nobody signed in, or no settings yet, there is nothing to open`() {
        users.setUserId(null)
        assertEquals(OrbitUiState.Closed, viewModel().state.value)

        users.setUserId(USER)
        settings.setSettings(null)
        assertEquals(OrbitUiState.Closed, viewModel().state.value)
        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun `with Orbit switched off in the build the viewer closes at once`() {
        flag.enabled = false
        val vm = viewModel()
        assertEquals(OrbitUiState.Closed, vm.state.value)
        assertTrue(repository.requests.isEmpty())
        assertEquals(0, preferences.markOpenedCalls)
    }

    @Test
    fun `no year named means the season's year`() {
        // December: this year.
        assertEquals(2026, viewModel(year = AppRoute.ORBIT_CURRENT_YEAR).ready().year.year)
        assertEquals(2026, viewModel(year = null).ready().year.year)

        // January: still the year that just ended.
        clock.now = at("2027-01-05", "09:00")
        assertEquals(2026, viewModel(year = AppRoute.ORBIT_CURRENT_YEAR).ready().year.year)
    }

    @Test
    fun `the season's year turns over at midnight in the work time zone, not in UTC`() {
        // 23:30 on 30 November 2027 in Jerusalem: still "last year's" season (2026).
        clock.now = at("2027-11-30", "23:30")
        viewModel(year = AppRoute.ORBIT_CURRENT_YEAR)
        // 00:30 on 1 December in Jerusalem is 22:30 on 30 November in UTC, and is
        // already this year's season.
        clock.now = at("2027-12-01", "00:30")
        viewModel(year = AppRoute.ORBIT_CURRENT_YEAR)

        assertEquals(listOf(2026, 2027), repository.requests)
    }

    // ── Opened once ───────────────────────────────────────────────────────────

    @Test
    fun `opening a year marks it opened, once`() {
        viewModel()
        assertEquals(setOf(2026), preferences.current.openedYears)
        assertEquals(1, preferences.markOpenedCalls)

        viewModel()
        viewModel()
        assertEquals("already opened: not written again", 1, preferences.markOpenedCalls)

        viewModel(year = "2025")
        assertEquals(setOf(2025, 2026), preferences.current.openedYears)
        assertEquals(2, preferences.markOpenedCalls)
    }

    // ── Resuming ──────────────────────────────────────────────────────────────

    @Test
    fun `reopening the same day picks up where the user stopped`() {
        preferences.seedResume(OrbitResume(2026, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        assertEquals(2, viewModel().ready().index)
    }

    @Test
    fun `the next day it starts from the first card`() {
        preferences.seedResume(OrbitResume(2026, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 9).toEpochDay()))
        assertEquals(0, viewModel().ready().index)
    }

    @Test
    fun `'the same day' is a day in the work time zone`() {
        // Stopped at 23:50 on the 10th in Jerusalem; reopened at 00:10 on the 11th.
        // Both moments are 10 December in UTC.
        preferences.seedResume(OrbitResume(2026, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        clock.now = at("2026-12-11", "00:10")
        assertEquals(0, viewModel().ready().index)
    }

    @Test
    fun `a resume point for another year does not apply`() {
        preferences.seedResume(OrbitResume(2025, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        assertEquals(0, viewModel().ready().index)
    }

    @Test
    fun `a resume point past the end lands on the last card`() {
        // Saved by a build that drew more cards than this one.
        preferences.seedResume(OrbitResume(2026, cardIndex = 9, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        val ready = viewModel().ready()
        assertEquals(ready.cards.lastIndex, ready.index)
    }

    @Test
    fun `a caller that names a card gets that card, whatever was saved`() {
        preferences.seedResume(OrbitResume(2026, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        assertEquals(0, viewModel(start = 0).ready().index)
        assertEquals(1, viewModel(start = 1).ready().index)
        // "No card named" is the route's default, and means resume.
        assertEquals(2, viewModel(start = AppRoute.ORBIT_NO_START).ready().index)
    }

    // ── Moving ────────────────────────────────────────────────────────────────

    @Test
    fun `next and previous stop at the ends`() {
        val vm = viewModel()
        vm.previous()
        assertEquals(0, vm.ready().index)
        assertTrue(vm.ready().isFirst)

        repeat(10) { vm.next() }
        assertEquals(vm.ready().cards.lastIndex, vm.ready().index)
        assertTrue(vm.ready().isLast)

        vm.previous()
        assertEquals(vm.ready().cards.lastIndex - 1, vm.ready().index)

        vm.replay()
        assertEquals(0, vm.ready().index)
    }

    // ── Hide pay ──────────────────────────────────────────────────────────────

    @Test
    fun `pay is hidden by default`() {
        assertTrue(viewModel().ready().hidePay)
        assertTrue(viewModel(start = personaIndex).ready().hidePay)
    }

    @Test
    fun `pay is hidden again every time the share card comes up`() {
        val vm = viewModel(start = personaIndex)
        assertEquals(OrbitCardId.PERSONA, vm.ready().card)

        vm.setHidePay(false)
        assertFalse(vm.ready().hidePay)

        // Away and back by the tap zones…
        vm.previous()
        vm.next()
        assertEquals(OrbitCardId.PERSONA, vm.ready().card)
        assertTrue(vm.ready().hidePay)

        // …and round again by Replay.
        vm.setHidePay(false)
        vm.replay()
        repeat(personaIndex) { vm.next() }
        assertEquals(OrbitCardId.PERSONA, vm.ready().card)
        assertTrue(vm.ready().hidePay)
    }

    @Test
    fun `the choice is not remembered between viewings`() {
        viewModel(start = personaIndex).setHidePay(false)
        assertTrue(viewModel(start = personaIndex).ready().hidePay)
    }

    // ── Closing ───────────────────────────────────────────────────────────────

    @Test
    fun `closing midway saves the card and the day`() {
        clock.now = at("2026-12-10", "23:30") // 21:30 UTC on the same date
        val vm = viewModel()
        vm.next()
        vm.next()

        vm.close()

        assertEquals(OrbitUiState.Closed, vm.state.value)
        assertEquals(
            OrbitResume(year = 2026, cardIndex = 2, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()),
            preferences.current.resume,
        )
    }

    @Test
    fun `the saved day is the work zone's, when it differs from UTC's`() {
        clock.now = at("2026-12-11", "00:30") // still 10 December in UTC
        val vm = viewModel()
        vm.next()
        vm.close()
        assertEquals(LocalDate.of(2026, 12, 11).toEpochDay(), preferences.current.resume!!.epochDay)
    }

    @Test
    fun `closing on the last card leaves nothing to resume`() {
        preferences.seedResume(OrbitResume(2026, cardIndex = 1, epochDay = LocalDate.of(2026, 12, 10).toEpochDay()))
        val vm = viewModel()
        repeat(10) { vm.next() }

        vm.close()

        assertNull(preferences.current.resume)
    }

    @Test
    fun `closing while still loading saves nothing and stays closed`() {
        repository.gate = CompletableDeferred()
        val vm = viewModel()

        vm.close()
        repository.gate!!.complete(Unit)

        assertEquals(OrbitUiState.Closed, vm.state.value)
        assertNull(preferences.current.resume)
    }

    @Test
    fun `closing twice is harmless`() {
        val vm = viewModel()
        vm.next()
        vm.close()
        vm.close()
        assertEquals(1, preferences.current.resume!!.cardIndex)
    }

    // ── Fixtures ──────────────────────────────────────────────────────────────

    private fun orbitYear(year: Int): OrbitYear = OrbitBuilder.build(
        OrbitFixtures.inputs(
            // Long weekday shifts: enough overtime for the pay ladder, so the year
            // has more than the four cards every year has.
            shifts = OrbitFixtures.weekdayShifts(40, firstDate = "$year-03-01", minutes = 600),
            year = year,
        ),
        today = LocalDate.of(2026, 12, 10),
    )!!.copy(
        // And a raise, set by hand: the builder leaves it out unless the build's flag
        // is on, and the viewer has to draw it when a year does carry one.
        raise = OrbitRaise(
            profileId = "job-il",
            profileName = "Café",
            date = LocalDate.of(year, 3, 15),
            oldRate = 50.0,
            newRate = 55.0,
            currencyCode = "ILS",
            valueSince = 900.0,
            steps = listOf(
                OrbitRateStep(LocalDate.of(year, 3, 1), 50.0),
                OrbitRateStep(LocalDate.of(year, 3, 15), 55.0),
            ),
        ),
    )

    private class Flag(override var enabled: Boolean) : OrbitFeatureFlag()

    private class CountingOrbitPreferences(
        private val delegate: FakeOrbitPreferences = FakeOrbitPreferences(),
    ) : OrbitPreferences by delegate {
        var markOpenedCalls = 0
            private set
        val current: OrbitPreferenceValues get() = delegate.current

        override suspend fun markOpened(year: Int) {
            markOpenedCalls++
            delegate.markOpened(year)
        }

        fun seedResume(resume: OrbitResume) = kotlinx.coroutines.runBlocking { delegate.setResume(resume) }
    }

    /** UTC, like the clock the app injects; the view model applies the work zone. */
    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
