package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitFixtures.bracket
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.flatProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.inputs
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import com.elmtrackr.app.domain.orbit.OrbitFixtures.snapshot
import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Card 6: the day the hourly rate went up, and what that has been worth since. */
class OrbitRaiseTest {

    private val cafe = israeliProfile("cafe", name = "Café")
    private val bar = flatProfile("bar", name = "Bar")

    /** An eight-hour shift at 100%, carrying the rate it was clocked out at. */
    private fun rated(
        id: String,
        date: String,
        rate: Double?,
        profile: com.elmtrackr.app.domain.model.CompensationProfile = cafe,
        editedAt: Instant? = null,
        minutes: Int = 480,
        priced: Boolean = true,
    ) = fact(
        id, date, minutes = minutes, profileId = profile.id, profileName = profile.name,
        brackets = if (priced) listOf(bracket(minutes, 1.0)) else null,
        shift = shift(
            id, date, minutes = minutes, profileId = profile.id,
            snapshot = snapshot(profile, rate),
            updatedAt = editedAt,
        ),
    )

    @Test
    fun `the raise is the first shift paid at least one percent more than the one before`() {
        val facts = listOf(
            rated("jan", "2026-01-05", 50.0),
            rated("feb", "2026-02-02", 50.0),
            rated("mar", "2026-03-02", 55.0),
            rated("apr", "2026-04-01", 55.0),
        )

        val raise = OrbitMetrics.raise(facts)!!

        assertEquals("cafe", raise.profileId)
        assertEquals("Café", raise.profileName)
        assertEquals(LocalDate.of(2026, 3, 2), raise.date)
        assertEquals(50.0, raise.oldRate, 0.0)
        assertEquals(55.0, raise.newRate, 0.0)
        assertEquals("ILS", raise.currencyCode)
        // Two eight-hour shifts since, each worth 5 an hour more.
        assertEquals(80.0, raise.valueSince, 1e-9)
        assertEquals(
            listOf(OrbitRateStep(LocalDate.of(2026, 1, 5), 50.0), OrbitRateStep(LocalDate.of(2026, 3, 2), 55.0)),
            raise.steps,
        )
    }

    @Test
    fun `the value follows each bracket's multiplier`() {
        // After the raise: eight hours at 100% and two at 125%. The extra 10 an
        // hour is worth 8 × 10 + 2 × 1.25 × 10.
        val after = fact(
            "mar", "2026-03-02", minutes = 600, profileId = "cafe",
            brackets = listOf(bracket(480, 1.0), bracket(120, 1.25)),
            shift = shift("mar", "2026-03-02", minutes = 600, profileId = "cafe", snapshot = snapshot(cafe, 60.0)),
        )

        val raise = OrbitMetrics.raise(listOf(rated("feb", "2026-02-02", 50.0), after))!!

        assertEquals(105.0, raise.valueSince, 1e-9)
    }

    @Test
    fun `a change of less than one percent is not a raise`() {
        val facts = listOf(rated("a", "2026-01-05", 50.0), rated("b", "2026-02-02", 50.49))

        assertNull(OrbitMetrics.raise(facts))
        assertNotNull(OrbitMetrics.raise(listOf(rated("a", "2026-01-05", 50.0), rated("b", "2026-02-02", 50.5))))
    }

    @Test
    fun `a pay cut is not a raise, though the chart records it`() {
        val facts = listOf(
            rated("a", "2026-01-05", 60.0),
            rated("b", "2026-02-02", 50.0),
            rated("c", "2026-03-02", 55.0),
        )

        val raise = OrbitMetrics.raise(facts)!!

        assertEquals("the first increase, after the cut", LocalDate.of(2026, 3, 2), raise.date)
        assertEquals(listOf(60.0, 50.0, 55.0), raise.steps.map { it.rate })
    }

    // ── Edited after the fact ─────────────────────────────────────────────────

    @Test
    fun `a February shift edited in May does not move the raise to February`() {
        // The raise was on 2 March. In May the user corrected a February shift,
        // and the editor rebuilt its snapshot at the rate then in force.
        val facts = listOf(
            rated("jan", "2026-01-05", 50.0),
            rated("feb", "2026-02-02", 55.0, editedAt = at("2026-05-10", "12:00")),
            rated("mar", "2026-03-02", 55.0),
            rated("apr", "2026-04-01", 55.0),
        )

        val raise = OrbitMetrics.raise(facts)!!

        assertEquals(LocalDate.of(2026, 3, 2), raise.date)
        assertEquals(50.0, raise.oldRate, 0.0)
        // The edited shift still counts toward the value once the raise is dated:
        // it is before 2 March, so here it adds nothing.
        assertEquals(80.0, raise.valueSince, 1e-9)
    }

    @Test
    fun `an edited shift after the raise still earns its share of the value`() {
        val facts = listOf(
            rated("jan", "2026-01-05", 50.0),
            rated("mar", "2026-03-02", 55.0),
            rated("apr", "2026-04-01", 55.0, editedAt = at("2026-06-10", "12:00")),
            rated("may", "2026-05-03", 55.0),
        )

        assertEquals(120.0, OrbitMetrics.raise(facts)!!.valueSince, 1e-9)
    }

    @Test
    fun `when every earlier shift was edited there is no before, and no card`() {
        val facts = listOf(
            rated("jan", "2026-01-05", 55.0, editedAt = at("2026-05-10", "12:00")),
            rated("feb", "2026-02-02", 55.0, editedAt = at("2026-05-10", "12:05")),
            rated("mar", "2026-03-02", 55.0),
        )

        assertNull(OrbitMetrics.raise(facts))
    }

    @Test
    fun `the latest shift is never taken as edited`() {
        // Nothing follows it, so there is nothing its timestamp could be later than.
        val facts = listOf(
            rated("a", "2026-01-05", 50.0),
            rated("b", "2026-02-02", 55.0, editedAt = at("2026-11-30", "12:00")),
        )

        assertEquals(LocalDate.of(2026, 2, 2), OrbitMetrics.raise(facts)!!.date)
    }

    // ── Snapshots ─────────────────────────────────────────────────────────────

    @Test
    fun `shifts with no snapshot or no rate are passed over`() {
        val bare = fact("feb", "2026-02-02", profileId = "cafe", brackets = listOf(bracket(480, 1.0)))
        val facts = listOf(
            rated("jan", "2026-01-05", 50.0),
            bare,
            rated("mar", "2026-03-02", null),
            rated("apr", "2026-04-01", 55.0),
        )

        val raise = OrbitMetrics.raise(facts)!!

        assertEquals(LocalDate.of(2026, 4, 1), raise.date)
        assertEquals(50.0, raise.oldRate, 0.0)
    }

    @Test
    fun `a profile with snapshots on one side only shows nothing`() {
        val facts = listOf(
            fact("jan", "2026-01-05", profileId = "cafe", brackets = listOf(bracket(480, 1.0))),
            rated("mar", "2026-03-02", 55.0),
            rated("apr", "2026-04-01", 55.0),
        )

        assertNull(OrbitMetrics.raise(facts))
    }

    @Test
    fun `a change of currency is not a raise`() {
        val dollars = cafe.copy(currencyCode = "USD")
        val facts = listOf(
            rated("a", "2026-01-05", 50.0),
            rated("b", "2026-02-02", 80.0, profile = dollars),
        )

        assertNull(OrbitMetrics.raise(facts))
    }

    // ── More than one job ─────────────────────────────────────────────────────

    @Test
    fun `each job is followed on its own`() {
        // The bar pays more than the café throughout. Read as one sequence the
        // rate would "rise" every time the user went from one to the other.
        val facts = listOf(
            rated("c1", "2026-01-05", 50.0),
            rated("b1", "2026-01-06", 70.0, profile = bar),
            rated("c2", "2026-01-07", 50.0),
            rated("b2", "2026-01-08", 70.0, profile = bar),
        )

        assertNull(OrbitMetrics.raise(facts))
    }

    @Test
    fun `with a raise at two jobs the one worth more is shown`() {
        val facts = listOf(
            rated("c1", "2026-01-05", 50.0),
            rated("c2", "2026-02-02", 51.0),
            rated("b1", "2026-01-06", 70.0, profile = bar),
            rated("b2", "2026-03-03", 80.0, profile = bar),
        )

        val raise = OrbitMetrics.raise(facts)!!

        assertEquals("8 × 10 at the bar against 8 × 1 at the café", "bar", raise.profileId)
        assertEquals(80.0, raise.valueSince, 1e-9)
    }

    @Test
    fun `project time takes no part`() {
        val project = shift(
            "p", "2026-03-02", snapshot = snapshot(cafe, 90.0),
            source = com.elmtrackr.app.domain.model.CompensationSource.PROJECT, profileId = "cafe",
        )
        val facts = listOf(rated("a", "2026-01-05", 50.0), fact("p", "2026-03-02", shift = project))

        assertNull(OrbitMetrics.raise(facts))
    }

    // ── The builder's switch ──────────────────────────────────────────────────

    @Test
    fun `the card stays out unless the builder is told to include it`() {
        val shifts = weekdayShifts(6, "2026-01-04", profileId = "cafe").map {
            it.copy(compensationSnapshot = snapshot(cafe, 50.0))
        } + weekdayShifts(6, "2026-03-01", profileId = "cafe", prefix = "r").map {
            it.copy(compensationSnapshot = snapshot(cafe, 55.0))
        }
        val input = inputs(shifts, profiles = listOf(cafe), settings = OrbitFixtures.settings("cafe"))
        val today = LocalDate.of(2026, 12, 10)

        val off = OrbitBuilder.build(input, today)!!
        val on = OrbitBuilder.build(input, today, OrbitBuildOptions(includeRaise = true))!!

        assertNull(off.raise)
        assertEquals(false, OrbitCardId.RAISE in off.cards)
        assertEquals(LocalDate.of(2026, 3, 1), on.raise!!.date)
        assertEquals(OrbitCardId.RAISE, on.cards[on.cards.indexOf(OrbitCardId.STREAKS) - 1])
    }
}
