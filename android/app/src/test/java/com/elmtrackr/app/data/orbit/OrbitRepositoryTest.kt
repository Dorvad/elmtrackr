package com.elmtrackr.app.data.orbit

import com.elmtrackr.app.data.local.entity.ClockFaceUsageEntity
import com.elmtrackr.app.data.local.mapper.toEntity
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.RefundDirection
import com.elmtrackr.app.domain.model.RefundProvider
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.YEAR
import com.elmtrackr.app.domain.orbit.OrbitFixtures.USER
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import com.elmtrackr.app.domain.orbit.OrbitInputs
import com.elmtrackr.app.fake.FakeClockFacePreferences
import com.elmtrackr.app.fake.FakeClockFaceUsageDao
import com.elmtrackr.app.fake.FakeCompensationProfilesRepository
import com.elmtrackr.app.fake.FakeLeaveRepository
import com.elmtrackr.app.fake.FakePremiumProfilesRepository
import com.elmtrackr.app.fake.FakeRefundsRepository
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.fake.FakeShiftDao
import com.elmtrackr.app.fake.FakeTasksRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.coroutines.CoroutineContext

/**
 * The repository's own promises: it reads the right range, it answers from current
 * data, and it prices a year once for as long as nothing the year depends on has
 * changed.
 *
 * What the figures *are* is `OrbitBuilder`'s business and is tested there. Here the
 * builder is the oracle: the repository has to hand it the same inputs a careful
 * caller would, and give back what it returns.
 */
class OrbitRepositoryTest {

    private val scope = TestScope()
    private val computation = CountingDispatcher(StandardTestDispatcher(scope.testScheduler))
    private val clock = MutableClock(at("2026-12-10", "12:00"))

    private val shiftDao = FakeShiftDao()
    private val settings = FakeSettingsRepository()
    private val profiles = FakeCompensationProfilesRepository()
    private val premiumProfiles = FakePremiumProfilesRepository()
    private val tasks = FakeTasksRepository()
    private val leave = FakeLeaveRepository()
    private val refunds = FakeRefundsRepository()
    private val usageDao = FakeClockFaceUsageDao()
    private val clockFacePreferences = FakeClockFacePreferences(initial = listOf("FERN", "no-such-face", " vinyl "))

    private val repository = repository(raiseCard = false)

    /** A repository over the same stores, in a build with the raise card's flag set to [raiseCard]. */
    private fun repository(raiseCard: Boolean) = LocalOrbitRepository(
        shiftDao, settings, profiles, premiumProfiles, tasks, leave, refunds,
        usageDao, clockFacePreferences, RaiseFlag(raiseCard), clock, computation,
    )

    private class RaiseFlag(override val raiseCard: Boolean) : OrbitFeatureFlag()

    private suspend fun seed(shifts: List<Shift>, rate: Double = 50.0) {
        settings.setSettings(OrbitFixtures.settings(refunds = true))
        profiles.setProfiles(israeliProfile(rate = rate))
        shifts.forEach { shiftDao.insertShift(it.toEntity()) }
    }

    @Test
    fun `no settings means no Orbit and an empty summary`() = scope.runTest {
        assertNull(repository.year(USER, YEAR))

        val summary = repository.summary(USER, YEAR)
        assertFalse(summary.eligible)
        assertEquals(0, summary.shiftCount)
        assertEquals(0, summary.cardCount)
        assertEquals("nothing to price, so nothing was", 0, computation.dispatches)
    }

    @Test
    fun `a thin year has no Orbit, and the summary says how thin`() = scope.runTest {
        seed(weekdayShifts(9))

        assertNull(repository.year(USER, YEAR))
        val summary = repository.summary(USER, YEAR)
        assertFalse(summary.eligible)
        assertEquals(9, summary.shiftCount)
        assertEquals(0, summary.cardCount)
    }

    @Test
    fun `an eligible year is what the builder makes of the same data`() = scope.runTest {
        val shifts = weekdayShifts(40)
        seed(shifts)

        val year = repository.year(USER, YEAR)

        val expected = OrbitBuilder.build(
            OrbitInputs(
                year = YEAR,
                settings = OrbitFixtures.settings(refunds = true),
                shifts = shifts,
                profiles = listOf(israeliProfile()),
                recentClockFaces = listOf(ClockStyle.FERN, ClockStyle.VINYL),
            ),
            today = LocalDate.of(2026, 12, 10),
        )
        assertNotNull(year)
        assertEquals(expected, year)
        assertEquals(40, year!!.shiftCount)
        assertEquals(OrbitEdition.SO_FAR, year.edition)

        val summary = repository.summary(USER, YEAR)
        assertTrue(summary.eligible)
        assertEquals(year.cards.size, summary.cardCount)
    }

    // ── The raise card's flag ─────────────────────────────────────────────────

    /** Six weekdays clocked out at 50 an hour, then six from 1 March at 55. */
    private fun shiftsAcrossARaise(): List<Shift> {
        val job = israeliProfile()
        return weekdayShifts(6, "2026-01-04").map {
            it.copy(compensationSnapshot = OrbitFixtures.snapshot(job, 50.0))
        } + weekdayShifts(6, "2026-03-01", prefix = "r").map {
            it.copy(compensationSnapshot = OrbitFixtures.snapshot(job, 55.0))
        }
    }

    @Test
    fun `with the raise flag off a year that had a raise has no raise card`() = scope.runTest {
        seed(shiftsAcrossARaise(), rate = 55.0)

        val year = repository(raiseCard = false).year(USER, YEAR)!!

        assertNull(year.raise)
        assertFalse(OrbitCardId.RAISE in year.cards)
    }

    @Test
    fun `with the raise flag on the same year has the card, in its place`() = scope.runTest {
        seed(shiftsAcrossARaise(), rate = 55.0)

        val withRaise = repository(raiseCard = true).year(USER, YEAR)!!
        val without = repository(raiseCard = false).year(USER, YEAR)!!

        assertEquals(LocalDate.of(2026, 3, 1), withRaise.raise!!.date)
        assertEquals(50.0, withRaise.raise!!.oldRate, 0.0)
        assertEquals(55.0, withRaise.raise!!.newRate, 0.0)
        assertTrue(OrbitCardId.RAISE in withRaise.cards)
        assertEquals("the flag adds that one card and changes nothing else", without.cards, withRaise.cards - OrbitCardId.RAISE)
        assertEquals(without.cards.size + 1, repository(raiseCard = true).summary(USER, YEAR).cardCount)
    }

    @Test
    fun `the flag alone does not invent a raise`() = scope.runTest {
        seed(weekdayShifts(40))

        val year = repository(raiseCard = true).year(USER, YEAR)!!

        assertNull(year.raise)
        assertFalse(OrbitCardId.RAISE in year.cards)
    }

    @Test
    fun `the week before the year is loaded as pay context and nothing older`() = scope.runTest {
        // Sunday 28 December 2025 opens the pay week that contains New Year's Day.
        // Four long days before the 1st put the week over its weekly threshold, so
        // the January shifts of that week are overtime only if the December ones
        // were read.
        val decemberTail = listOf("2025-12-28", "2025-12-29", "2025-12-30", "2025-12-31")
            .mapIndexed { i, date -> shift("dec$i", date, minutes = 600) }
        val older = shift("old", "2025-12-20", minutes = 600)
        val year = weekdayShifts(30, firstDate = "2026-01-01")
        seed(decemberTail + older + year)

        val fromRepository = repository.year(USER, YEAR)!!

        val withContext = OrbitBuilder.build(
            OrbitFixtures.inputs(decemberTail + year, settings = OrbitFixtures.settings(refunds = true)),
            LocalDate.of(2026, 12, 10),
        )!!
        val withoutContext = OrbitBuilder.build(
            OrbitFixtures.inputs(year, settings = OrbitFixtures.settings(refunds = true)),
            LocalDate.of(2026, 12, 10),
        )!!
        // The fixture has to be one where the context matters, or this proves nothing.
        assertNotEquals(withContext.months.first().pay, withoutContext.months.first().pay)
        assertEquals(withContext.months, fromRepository.months)
        // Only shifts that started in the year are counted, whatever was loaded.
        assertEquals(30, fromRepository.shiftCount)
    }

    @Test
    fun `asking twice prices the year once`() = scope.runTest {
        seed(weekdayShifts(40))

        val first = repository.year(USER, YEAR)
        val second = repository.year(USER, YEAR)
        repository.summary(USER, YEAR)

        assertEquals(first, second)
        assertEquals(1, computation.dispatches)
    }

    @Test
    fun `a corrected shift is in the next answer`() = scope.runTest {
        val shifts = weekdayShifts(40)
        seed(shifts)
        val before = repository.year(USER, YEAR)!!

        // The user fixes a shift that was clocked out late: eight hours become six.
        val corrected = shifts.first().let { it.copy(endTime = it.startTime.plusSeconds(6 * 3600)) }
        shiftDao.upsertShift(corrected.toEntity())
        val after = repository.year(USER, YEAR)!!

        assertEquals(before.bigNumber.workedMinutes - 120, after.bigNumber.workedMinutes)
        assertEquals(2, computation.dispatches)
    }

    @Test
    fun `a change that is not a shift is in the next answer too`() = scope.runTest {
        seed(weekdayShifts(40), rate = 50.0)
        val before = repository.year(USER, YEAR)!!

        // No shift is touched, so a cache keyed on shifts alone would still say 50.
        profiles.setProfiles(israeliProfile(rate = 60.0))
        val after = repository.year(USER, YEAR)!!

        assertNotEquals(before.persona.estimatedGross, after.persona.estimatedGross)
        assertEquals(2, computation.dispatches)
    }

    @Test
    fun `the edition turns final on 1 January in the work time zone`() = scope.runTest {
        seed(weekdayShifts(40))

        // 23:30 on 31 December in Jerusalem is still "so far"…
        clock.now = at("2026-12-31", "23:30")
        assertEquals(OrbitEdition.SO_FAR, repository.year(USER, YEAR)!!.edition)
        assertEquals(OrbitEdition.SO_FAR, repository.summary(USER, YEAR).edition)

        // …and half an hour later the same shifts are the final edition, although it
        // is still 22:00 on the 31st by the UTC clock the app injects.
        clock.now = at("2027-01-01", "00:00")
        assertEquals(OrbitEdition.FINAL, repository.year(USER, YEAR)!!.edition)
        assertEquals(OrbitEdition.FINAL, repository.summary(USER, YEAR).edition)
    }

    @Test
    fun `the clock-face log is joined by shift and unknown faces are left out`() = scope.runTest {
        val shifts = weekdayShifts(40)
        seed(shifts)
        // 30 of 40 shifts logged on Fern: well over half the year, so the log decides.
        shifts.take(30).forEach { usageDao.upsert(ClockFaceUsageEntity(it.id, USER, "FERN", 0)) }
        // A face from a newer version. It must not be counted as Classic.
        shifts.drop(30).forEach { usageDao.upsert(ClockFaceUsageEntity(it.id, USER, "HOLOGRAM", 0)) }
        // Another user's log is not this user's.
        usageDao.upsert(ClockFaceUsageEntity("elsewhere", "someone-else", "CLASSIC", 0))

        val clock = repository.year(USER, YEAR)!!.favouriteClock!!

        assertEquals(ClockStyle.FERN, clock.face)
        assertFalse(clock.approximate)
        assertEquals(30 * 480, clock.loggedMinutes)
    }

    @Test
    fun `only this year's refund claims are counted`() = scope.runTest {
        seed(weekdayShifts(40))
        suspend fun claim(date: String, amount: Double) = refunds.addClaim(
            shiftLocalId = "s0", userId = USER, direction = RefundDirection.TO_WORK,
            provider = RefundProvider.LIME, amount = amount, notes = null,
            rideAt = at(date, "08:00"), receiptPath = null,
        )
        claim("2025-12-31", 100.0)
        claim("2026-01-01", 12.0)
        claim("2026-12-31", 8.0)
        claim("2027-01-01", 100.0)

        val commute = repository.year(USER, YEAR)!!.commute!!

        assertEquals(2, commute.rideCount)
        assertEquals(20.0, commute.totalAmount, 1e-9)
    }

    // ── What the entry points ask ─────────────────────────────────────────────

    @Test
    fun `the summary names the persona, the hours and the cards it counts`() = scope.runTest {
        seed(weekdayShifts(40))

        val year = repository.year(USER, YEAR)!!
        val summary = repository.summary(USER, YEAR)

        assertTrue(summary.eligible)
        assertEquals(year.persona.persona, summary.persona)
        assertEquals(year.bigNumber.workedMinutes, summary.workedMinutes)
        assertEquals(year.bigNumber.hours, summary.workedHours)
        assertEquals(year.cards, summary.cards)
        assertEquals(year.cards.size, summary.cardCount)
    }

    @Test
    fun `a thin year's summary names no persona and no cards`() = scope.runTest {
        seed(weekdayShifts(9))

        val summary = repository.summary(USER, YEAR)

        assertNull(summary.persona)
        assertTrue(summary.cards.isEmpty())
        assertEquals(0, summary.workedMinutes)
    }

    @Test
    fun `shifts are counted per year without pricing anything`() = scope.runTest {
        seed(
            weekdayShifts(12, firstDate = "2026-03-01") +
                weekdayShifts(40, firstDate = "2025-02-02", prefix = "b") +
                weekdayShifts(3, firstDate = "2024-06-02", prefix = "c"),
        )

        val counts = repository.shiftCountsByYear(USER)

        assertEquals(mapOf(2026 to 12, 2025 to 40, 2024 to 3), counts)
        assertEquals("a count is not a build", 0, computation.dispatches)
    }

    /** The same rule as the build's own count, so the archive and the viewer agree. */
    @Test
    fun `the count is the figure eligibility is decided on`() = scope.runTest {
        seed(weekdayShifts(11))

        assertEquals(repository.summary(USER, YEAR).shiftCount, repository.shiftCountsByYear(USER)[YEAR])
    }

    @Test
    fun `a shift is counted in the year it started, on the work calendar`() = scope.runTest {
        seed(
            listOf(
                // 00:30 on 1 January in Jerusalem is still 31 December in UTC.
                shift("first", "2026-01-01", time = "00:30"),
                // Runs past midnight on 31 December: it started in 2026.
                shift("last", "2026-12-31", time = "22:00", minutes = 480),
                shift("next", "2027-01-01", time = "09:00"),
            ),
        )

        assertEquals(mapOf(2026 to 2, 2027 to 1), repository.shiftCountsByYear(USER))
    }

    @Test
    fun `running and deleted shifts are not counted`() = scope.runTest {
        seed(weekdayShifts(2))
        shiftDao.insertShift(shift("running", "2026-06-01").copy(endTime = null).toEntity())
        shiftDao.insertShift(shift("gone", "2026-06-02").toEntity().copy(deletedAt = 1L))
        shiftDao.insertShift(shift("theirs", "2026-06-03").copy(userId = "someone-else").toEntity())

        assertEquals(mapOf(2026 to 2), repository.shiftCountsByYear(USER))
    }

    @Test
    fun `with no settings there are no counts`() = scope.runTest {
        shiftDao.insertShift(shift("orphan", "2026-06-01").toEntity())

        assertTrue(repository.shiftCountsByYear(USER).isEmpty())
    }

    @Test
    fun `each year is its own answer`() = scope.runTest {
        seed(weekdayShifts(40) + weekdayShifts(12, firstDate = "2025-03-02", prefix = "p"))

        assertEquals(40, repository.summary(USER, 2026).shiftCount)
        assertEquals(12, repository.summary(USER, 2025).shiftCount)
        assertEquals(OrbitEdition.FINAL, repository.summary(USER, 2025).edition)
        // Back to 2026: still held, not priced again.
        repository.summary(USER, 2026)
        assertEquals(2, computation.dispatches)
    }

    /**
     * Not a benchmark of a phone — this is a desktop JVM — but a tripwire for the
     * one way this gets slow: pricing that scales with the square of the year. The
     * plan's budget is 300 ms for 400 shifts on a mid-range phone; the bound here is
     * loose enough not to flake on a busy CI runner and tight enough that a build
     * which rescans the year for every shift would fail it.
     */
    @Test
    fun `a 400-shift year is priced in well under the tripwire`() = scope.runTest {
        val shifts = (0 until 400).map { i ->
            val day = LocalDate.of(2026, 1, 1).plusDays((i * 363L) / 400)
            // Two a day on some days, overnight on others, so weeks carry overtime.
            shift("b$i", day.toString(), time = if (i % 2 == 0) "07:00" else "19:30", minutes = 420 + (i % 5) * 45)
        }.distinctBy { it.startTime }
        val inputs = OrbitFixtures.inputs(shifts)

        OrbitBuilder.build(inputs, LocalDate.of(2026, 12, 10)) // warm the JIT once
        val started = System.nanoTime()
        val year = OrbitBuilder.build(inputs, LocalDate.of(2026, 12, 10))
        val millis = (System.nanoTime() - started) / 1_000_000

        println("Orbit build, ${shifts.size} shifts: $millis ms (desktop JVM, second run)")
        assertNotNull(year)
        assertTrue("a ${shifts.size}-shift year took $millis ms", millis < 3_000)
    }

    /** Counts how many times work was handed to the computation dispatcher: once per build. */
    private class CountingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatches = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            delegate.dispatch(context, block)
        }
    }

    /** UTC, like the clock the app injects; the repository applies the work zone itself. */
    private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }
}
