package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Card 1: the year's hours, its shifts, and one everyday comparison. */
class OrbitBigNumberTest {

    @Test
    fun `hours are every shift's worked minutes, rounded down`() {
        val facts = listOf(
            fact("a", "2026-03-02", minutes = 480),
            fact("b", "2026-03-03", minutes = 459),
        )

        val card = OrbitMetrics.bigNumber(facts)

        assertEquals(939, card.workedMinutes)
        assertEquals("15 h 39 min is 15 whole hours, not 16", 15, card.hours)
        assertEquals(2, card.shiftCount)
    }

    @Test
    fun `project time counts toward the hours`() {
        val project = shift("p", "2026-03-04", minutes = 300, source = CompensationSource.PROJECT)
        val facts = listOf(
            fact("a", "2026-03-02", minutes = 480),
            fact("p", "2026-03-04", minutes = 300, shift = project),
        )

        val card = OrbitMetrics.bigNumber(facts)

        assertEquals(780, card.workedMinutes)
        assertEquals(2, card.shiftCount)
    }

    // ── The comparison ────────────────────────────────────────────────────────

    @Test
    fun `a full year is measured in flights`() {
        assertEquals(
            OrbitComparison(OrbitComparisonKind.FLIGHT_TEL_AVIV_NEW_YORK, 133),
            OrbitComparisons.pick(hours = 1600),
        )
    }

    @Test
    fun `the first comparison that reaches three is used`() {
        // 36 hours is exactly three flights.
        assertEquals(OrbitComparisonKind.FLIGHT_TEL_AVIV_NEW_YORK, OrbitComparisons.pick(36)?.kind)
        // 35 is two flights, which is too few to say, but three seasons.
        assertEquals(OrbitComparison(OrbitComparisonKind.TV_DRAMA_SEASON, 3), OrbitComparisons.pick(35))
        // 29 is two of either, and fourteen films.
        assertEquals(OrbitComparison(OrbitComparisonKind.FEATURE_FILM, 14), OrbitComparisons.pick(29))
    }

    @Test
    fun `a handful of hours gets no comparison at all`() {
        assertEquals(OrbitComparison(OrbitComparisonKind.FEATURE_FILM, 3), OrbitComparisons.pick(6))
        assertNull("two films is not worth saying", OrbitComparisons.pick(5))
        assertNull(OrbitComparisons.pick(0))
    }

    @Test
    fun `a count past 999 moves to nothing rather than to a smaller unit`() {
        // 12,000 hours is more than a year holds; the guard is for corrupt data.
        // 1,000 flights is out of range, and so are 1,200 seasons and 6,000 films.
        assertNull(OrbitComparisons.pick(12_000))
    }

    @Test
    fun `the card carries the comparison for its own hours`() {
        val facts = (1..20).map { fact("s$it", "2026-03-%02d".format(it), minutes = 480) }

        val card = OrbitMetrics.bigNumber(facts)

        assertEquals(160, card.hours)
        assertEquals(OrbitComparison(OrbitComparisonKind.FLIGHT_TEL_AVIV_NEW_YORK, 13), card.comparison)
    }
}
