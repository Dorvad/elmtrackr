package com.elmtrackr.app.data.orbit

import com.elmtrackr.app.data.local.preferences.OrbitPreferenceValues
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.fake.FakeCurrentUserProvider
import com.elmtrackr.app.fake.FakeOrbitPreferences
import com.elmtrackr.app.fake.FakeOrbitRepository
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.fake.FakeShiftsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The one answer behind the dashboard card, the notification, the shortcut and the
 * "What's new" card: what each is told, and — because this is read from the home
 * screen — when the year is priced to tell them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OrbitEntryPointsTest {

    private val users = FakeCurrentUserProvider(USER)
    private val settings = FakeSettingsRepository().apply { setSettings(OrbitFixtures.settings()) }
    private val shifts = FakeShiftsRepository()
    private val repository = FakeOrbitRepository(
        years = mapOf(2026 to orbitYear(2026), 2025 to orbitYear(2025)),
        thinYears = mapOf(2027 to 4),
    )
    private val preferences = FakeOrbitPreferences()
    private val flag = Flag(enabled = true)

    /** 10 December 2026, midday in Jerusalem: in season, "so far". */
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private val entryPoints = OrbitEntryPoints(users, settings, shifts, repository, preferences, flag, clock)

    // ── One reading ───────────────────────────────────────────────────────────

    @Test
    fun `in December an eligible user who has not looked gets every entry point`() = runTest {
        val state = entryPoints.current()!!

        assertEquals(2026, state.seasonYear)
        assertEquals(OrbitEdition.SO_FAR, state.edition)
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, state.dashboardState)
        assertTrue(state.notificationApplies)
        assertTrue(state.shortcutApplies)
        assertTrue(state.introducible)
        assertEquals(orbitYear(2026).summary(), state.summary)
    }

    @Test
    fun `once opened the card is compact and the notification no longer applies`() = runTest {
        preferences.markOpened(2026)

        val state = entryPoints.current()!!

        assertEquals(OrbitDashboardState.COMPACT, state.dashboardState)
        assertFalse(state.notificationApplies)
        assertTrue(state.shortcutApplies)
    }

    @Test
    fun `a dismissed compact card is gone for the season and the shortcut stays`() = runTest {
        preferences.markOpened(2026)
        entryPoints.dismissDashboardCard(2026)

        val state = entryPoints.current()!!

        assertEquals(2026, preferences.current.dashboardDismissedYear)
        assertEquals(OrbitDashboardState.NONE, state.dashboardState)
        assertTrue(state.shortcutApplies)
    }

    @Test
    fun `a notification that went out is never due again`() = runTest {
        assertTrue(entryPoints.current()!!.notificationApplies)

        entryPoints.markNotified(2026)

        assertEquals(2026, preferences.current.notifiedYear)
        assertFalse(entryPoints.current()!!.notificationApplies)
        // The card does not depend on it.
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, entryPoints.current()!!.dashboardState)
    }

    @Test
    fun `in January the season is still last year's, now final`() = runTest {
        clock.now = at("2027-01-05", "09:00")

        val state = entryPoints.current()!!

        assertEquals(2026, state.seasonYear)
        assertEquals(OrbitEdition.FINAL, state.edition)
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, state.dashboardState)
        assertEquals(listOf(2026), repository.summaryRequests)
    }

    @Test
    fun `from 1 February nothing is offered, and the year is not priced to find that out`() = runTest {
        clock.now = at("2027-02-01", "00:30")

        val state = entryPoints.current()!!

        assertEquals(OrbitDashboardState.NONE, state.dashboardState)
        assertFalse(state.notificationApplies)
        assertFalse(state.shortcutApplies)
        assertNull(state.summary)
        assertTrue(repository.summaryRequests.isEmpty())
    }

    /** The season turns over on the user's working calendar, not on the server's. */
    @Test
    fun `the date is read in the work time zone`() = runTest {
        // 23:30 on 30 November in UTC is already 1 December in Jerusalem.
        clock.now = Instant.parse("2026-11-30T23:30:00Z")
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, entryPoints.current()!!.dashboardState)

        // And 21:30 UTC is still November there.
        clock.now = Instant.parse("2026-11-30T21:30:00Z")
        assertEquals(OrbitDashboardState.NONE, entryPoints.current()!!.dashboardState)
    }

    @Test
    fun `a year with too few shifts has no entry point`() = runTest {
        // December 2027: four shifts on record.
        clock.now = at("2027-12-10", "12:00")

        val state = entryPoints.current()!!

        assertEquals(2027, state.seasonYear)
        assertEquals(OrbitDashboardState.NONE, state.dashboardState)
        assertFalse(state.notificationApplies)
        assertFalse(state.shortcutApplies)
        assertFalse(state.introducible)
        assertEquals(false, state.summary?.eligible)
    }

    /** Decision D7. */
    @Test
    fun `with Insights off every entry point is hidden, and the year is not priced`() = runTest {
        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))

        val state = entryPoints.current()!!

        assertEquals(OrbitDashboardState.NONE, state.dashboardState)
        assertFalse(state.notificationApplies)
        assertFalse(state.shortcutApplies)
        assertTrue(repository.summaryRequests.isEmpty())
    }

    @Test
    fun `with Orbit switched off in the build there is no state at all`() = runTest {
        flag.enabled = false

        assertNull(entryPoints.current())
        assertNull(entryPoints.current(always = true))
        assertTrue(repository.summaryRequests.isEmpty())
    }

    @Test
    fun `with nobody signed in, or no settings yet, there is no state`() = runTest {
        users.setUserId(null)
        assertNull(entryPoints.current())

        users.setUserId(USER)
        settings.setSettings(null)
        assertNull(entryPoints.current())
        assertTrue(repository.summaryRequests.isEmpty())
    }

    /** "What's new" opens the viewer, which does not wait for December. */
    @Test
    fun `asked to, it prices the year outside the season`() = runTest {
        clock.now = at("2027-03-10", "12:00")

        assertFalse("not unless asked", entryPoints.current()!!.introducible)
        val state = entryPoints.current(always = true)!!

        assertEquals(2026, state.seasonYear)
        assertEquals(true, state.summary?.eligible)
        assertTrue(state.introducible)
        // Knowing the year is eligible does not put a card on a March dashboard.
        assertEquals(OrbitDashboardState.NONE, state.dashboardState)
        assertFalse(state.shortcutApplies)
    }

    @Test
    fun `Orbit cannot be introduced to someone with Insights off, and is not priced to try`() = runTest {
        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))

        val state = entryPoints.current(always = true)!!

        assertFalse(state.introducible)
        assertTrue(repository.summaryRequests.isEmpty())
    }

    @Test
    fun `it knows whether a shift is running`() = runTest {
        assertFalse(entryPoints.isShiftRunning())
        shifts.clockIn(USER, null)
        assertTrue(entryPoints.isShiftRunning())

        users.setUserId(null)
        assertFalse(entryPoints.isShiftRunning())
    }

    // ── As it changes ─────────────────────────────────────────────────────────

    @Test
    fun `the dashboard's state follows what the device remembers without pricing again`() =
        runTest(UnconfinedTestDispatcher()) {
            val seen = mutableListOf<OrbitEntryPointState?>()
            val job = launch { entryPoints.observe(USER, MutableStateFlow(0)).collect { seen += it } }

            assertEquals(OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)

            preferences.markOpened(2026)
            assertEquals(OrbitDashboardState.COMPACT, seen.last()?.dashboardState)

            entryPoints.dismissDashboardCard(2026)
            assertEquals(OrbitDashboardState.NONE, seen.last()?.dashboardState)

            assertEquals("priced once, however often the device's memory changed", listOf(2026), repository.summaryRequests)
            job.cancel()
        }

    @Test
    fun `while a shift runs there is no state and nothing is priced, and it returns when the shift ends`() =
        runTest(UnconfinedTestDispatcher()) {
            val running = shifts.clockIn(USER, null)
            val seen = mutableListOf<OrbitEntryPointState?>()
            val job = launch { entryPoints.observe(USER, MutableStateFlow(0)).collect { seen += it } }

            assertNull(seen.last())
            assertTrue(repository.summaryRequests.isEmpty())

            shifts.clockOut(running.id)

            assertNotNull(seen.last())
            assertEquals(OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)
            assertEquals(listOf(2026), repository.summaryRequests)
            job.cancel()
        }

    @Test
    fun `a refresh reads the date again`() = runTest(UnconfinedTestDispatcher()) {
        val refresh = MutableStateFlow(0)
        val seen = mutableListOf<OrbitEntryPointState?>()
        val job = launch { entryPoints.observe(USER, refresh).collect { seen += it } }
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)

        // The app sat in the background until February.
        clock.now = at("2027-02-01", "08:00")
        assertEquals("nothing has told it yet", OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)

        refresh.value++

        assertEquals(OrbitDashboardState.NONE, seen.last()?.dashboardState)
        job.cancel()
    }

    @Test
    fun `turning Insights off takes the card away, and on brings it back`() = runTest(UnconfinedTestDispatcher()) {
        val seen = mutableListOf<OrbitEntryPointState?>()
        val job = launch { entryPoints.observe(USER, MutableStateFlow(0)).collect { seen += it } }
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)

        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))
        assertEquals(OrbitDashboardState.NONE, seen.last()?.dashboardState)

        settings.setSettings(OrbitFixtures.settings())
        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, seen.last()?.dashboardState)
        job.cancel()
    }

    /** A settings change that is neither Insights nor the time zone is not Orbit's business. */
    @Test
    fun `an unrelated settings change does not price the year again`() = runTest(UnconfinedTestDispatcher()) {
        val job = launch { entryPoints.observe(USER, MutableStateFlow(0)).collect { } }
        assertEquals(1, repository.summaryRequests.size)

        settings.setSettings(OrbitFixtures.settings().copy(hourlyRate = 71.0))

        assertEquals(1, repository.summaryRequests.size)
        job.cancel()
    }

    @Test
    fun `an unreadable device memory reads as nothing remembered`() = runTest {
        // What parseOrbitPreferences hands on when the stored values are noise.
        val blank = FakeOrbitPreferences(OrbitPreferenceValues())
        val fresh = OrbitEntryPoints(users, settings, shifts, repository, blank, flag, clock)

        assertEquals(OrbitDashboardState.FIRST_APPEARANCE, fresh.current()!!.dashboardState)
    }

    private fun orbitYear(year: Int): OrbitYear = OrbitBuilder.build(
        OrbitFixtures.inputs(
            shifts = OrbitFixtures.weekdayShifts(40, firstDate = "$year-03-01", minutes = 600),
            year = year,
        ),
        today = LocalDate.of(2026, 12, 10),
    )!!

    private class Flag(override var enabled: Boolean) : OrbitFeatureFlag()

    /** UTC, like the clock the app injects; the entry points apply the work zone. */
    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
