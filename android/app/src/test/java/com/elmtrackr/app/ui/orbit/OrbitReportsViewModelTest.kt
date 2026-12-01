package com.elmtrackr.app.ui.orbit

import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.data.orbit.OrbitRepository
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.fake.FakeCurrentUserProvider
import com.elmtrackr.app.fake.FakeOrbitRepository
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
 * The Orbit archive in Reports: which years it lists, what it says about each, and
 * how little it asks the repository to find out.
 */
class OrbitReportsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val users = FakeCurrentUserProvider(USER)
    private val settings = FakeSettingsRepository().apply { setSettings(OrbitFixtures.settings()) }
    private val flag = Flag(enabled = true)

    /** 10 December 2026, midday in Jerusalem: this year's Orbit is open, "so far". */
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private var repository = FakeOrbitRepository(
        years = mapOf(2026 to orbitYear(2026), 2025 to orbitYear(2025)),
        // 2024 was a few shifts at the start: not enough for an Orbit.
        thinYears = mapOf(2024 to 9),
    )

    private fun viewModel() = OrbitReportsViewModel(users, settings, repository, flag, clock)

    private fun loaded() = viewModel().also { it.refresh() }

    // ── Which years ───────────────────────────────────────────────────────────

    @Test
    fun `nothing is listed until the archive has been read`() {
        assertTrue(viewModel().state.value.years.isEmpty())
        assertEquals(0, repository.countRequests)
    }

    @Test
    fun `eligible years are listed newest first, the newest as the lead`() {
        val state = loaded().state.value

        assertEquals(listOf(2026, 2025), state.years.map { it.year })
        assertEquals(2026, state.lead?.year)
        assertEquals(listOf(2025), state.earlier.map { it.year })
    }

    @Test
    fun `each listed year carries its persona, hours, shifts and edition`() {
        val state = loaded().state.value
        val expected = orbitYear(2026)

        val lead = state.lead!!
        assertEquals(expected.persona.persona, lead.persona)
        assertEquals(expected.bigNumber.hours, lead.workedHours)
        assertEquals(expected.shiftCount, lead.shiftCount)
        assertEquals(OrbitEdition.SO_FAR, lead.edition)

        val earlier = state.earlier.single()
        assertNotNull(earlier.persona)
        assertEquals(40, earlier.shiftCount)
        assertEquals(OrbitEdition.FINAL, earlier.edition)
    }

    @Test
    fun `a year with too few shifts is not listed, and is never priced to find that out`() {
        val state = loaded().state.value

        assertTrue(state.years.none { it.year == 2024 })
        assertEquals(listOf(2026, 2025), repository.summaryRequests)
    }

    @Test
    fun `the ten-shift line is the eligibility rule itself`() {
        repository = FakeOrbitRepository(years = mapOf(2026 to orbitYear(2026, shifts = 10)), thinYears = mapOf(2025 to 9))

        assertEquals(listOf(2026), loaded().state.value.years.map { it.year })
    }

    /** In November the year in progress has shifts but no Orbit yet: it opens in December. */
    @Test
    fun `the year in progress is not listed before its December`() {
        clock.now = at("2026-11-20", "12:00")

        val state = loaded().state.value

        assertEquals(listOf(2025), state.years.map { it.year })
        assertEquals(OrbitEdition.FINAL, state.lead?.edition)
        assertEquals(listOf(2025), repository.summaryRequests)
    }

    @Test
    fun `after the season the same year leads, as final`() {
        clock.now = at("2027-06-01", "12:00")
        // The repository builds a year as of today; so does this stand-in for it.
        repository = FakeOrbitRepository(mapOf(2026 to orbitYear(2026, today = LocalDate.of(2027, 6, 1))))

        val lead = loaded().state.value.lead!!

        assertEquals(2026, lead.year)
        assertEquals(OrbitEdition.FINAL, lead.edition)
    }

    @Test
    fun `a user with no eligible year has no section`() {
        repository = FakeOrbitRepository(thinYears = mapOf(2026 to 3, 2025 to 9))

        assertNull(loaded().state.value.lead)
        assertTrue(repository.summaryRequests.isEmpty())
    }

    // ── Hidden altogether ─────────────────────────────────────────────────────

    /** Decision D7. */
    @Test
    fun `with Insights off there is no section and nothing is read`() {
        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))

        assertTrue(loaded().state.value.years.isEmpty())
        assertEquals(0, repository.countRequests)
        assertTrue(repository.summaryRequests.isEmpty())
    }

    @Test
    fun `with Orbit switched off in the build there is no section and nothing is read`() {
        flag.enabled = false

        assertTrue(loaded().state.value.years.isEmpty())
        assertEquals(0, repository.countRequests)
    }

    @Test
    fun `with nobody signed in, or no settings yet, there is no section`() {
        users.setUserId(null)
        assertTrue(loaded().state.value.years.isEmpty())

        users.setUserId(USER)
        settings.setSettings(null)
        assertTrue(loaded().state.value.years.isEmpty())
        assertEquals(0, repository.countRequests)
    }

    @Test
    fun `switching Insights off empties a section that was showing`() {
        val vm = loaded()
        assertEquals(2, vm.state.value.years.size)

        settings.setSettings(OrbitFixtures.settings().copy(featuresInsights = false))
        vm.refresh()

        assertTrue(vm.state.value.years.isEmpty())
    }

    // ── How much is asked ─────────────────────────────────────────────────────

    /**
     * Six eligible years. Only as many as the repository caches are described in
     * full; asking for more would price a year on every visit to Reports and push
     * this season's year out of the cache the dashboard reads next.
     */
    @Test
    fun `only the newest years are priced, and older ones are listed from the count alone`() {
        repository = FakeOrbitRepository(years = (2021..2026).associateWith { orbitYear(it) })

        val state = loaded().state.value

        assertEquals(listOf(2026, 2025, 2024, 2023, 2022, 2021), state.years.map { it.year })
        assertEquals(OrbitRepository.CACHED_YEARS, repository.summaryRequests.size)
        assertEquals(listOf(2026, 2025, 2024), repository.summaryRequests)
        for (year in state.years) {
            val detailed = year.year >= 2024
            assertEquals("persona for ${year.year}", detailed, year.persona != null)
            assertEquals("hours for ${year.year}", detailed, year.workedHours != null)
            assertEquals("shift count for ${year.year}", 40, year.shiftCount)
        }
    }

    @Test
    fun `one visit is one count and one summary a year`() {
        loaded()

        assertEquals(1, repository.countRequests)
        assertEquals(listOf(2026, 2025), repository.summaryRequests)
        assertTrue("the full year is the viewer's to ask for", repository.requests.isEmpty())
    }

    /** The count is cheap and can be wrong; the build is what the viewer would open. */
    @Test
    fun `a year the build says has no Orbit is dropped, and the next one leads`() {
        repository = FakeOrbitRepository(years = mapOf(2025 to orbitYear(2025))).apply {
            countOverrides = mapOf(2026 to 12)
        }

        val state = loaded().state.value

        assertEquals(listOf(2025), state.years.map { it.year })
        assertNotNull(state.lead?.persona)
    }

    // ── What is shown while it loads ──────────────────────────────────────────

    @Test
    fun `the lead is not shown before its persona is known`() {
        val gate = CompletableDeferred<Unit>()
        repository.summaryGate = gate
        val vm = loaded()

        assertNull("the large card would appear without its persona", vm.state.value.lead)

        gate.complete(Unit)

        assertNotNull(vm.state.value.lead?.persona)
        assertEquals(2, vm.state.value.years.size)
    }

    @Test
    fun `a second visit keeps what was showing until the new answer is ready`() {
        val vm = loaded()
        val before = vm.state.value
        val gate = CompletableDeferred<Unit>()
        repository.summaryGate = gate

        vm.refresh()

        assertEquals("no blink on returning to the tab", before, vm.state.value)
        gate.complete(Unit)
        assertEquals(before, vm.state.value)
    }

    private fun orbitYear(
        year: Int,
        shifts: Int = 40,
        today: LocalDate = LocalDate.of(2026, 12, 10),
    ): OrbitYear = OrbitBuilder.build(
        OrbitFixtures.inputs(
            shifts = OrbitFixtures.weekdayShifts(shifts, firstDate = "$year-03-01", minutes = 600),
            year = year,
        ),
        today = today,
    )!!

    private class Flag(override var enabled: Boolean) : OrbitFeatureFlag()

    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
