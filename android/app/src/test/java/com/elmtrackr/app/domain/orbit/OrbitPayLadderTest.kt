package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.model.PayBracket
import com.elmtrackr.app.domain.model.PayCategory
import com.elmtrackr.app.domain.orbit.OrbitFixtures.bracket
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.factsOf
import com.elmtrackr.app.domain.orbit.OrbitFixtures.inputs
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Card 3: hours at each pay rate. */
class OrbitPayLadderTest {

    @Test
    fun `rungs are grouped by rate and run from the highest down`() {
        val facts = listOf(
            fact("a", "2026-03-02", brackets = listOf(bracket(516, 1.0), bracket(120, 1.25), bracket(30, 1.5))),
            fact("b", "2026-03-03", brackets = listOf(bracket(516, 1.0), bracket(60, 1.25))),
        )

        val ladder = OrbitMetrics.payLadder(facts)!!

        assertEquals(
            listOf(
                OrbitPayLadderRow(150, 30),
                OrbitPayLadderRow(125, 180),
                OrbitPayLadderRow(100, 1032),
            ),
            ladder.rows,
        )
        assertEquals("the headline is the premium rate with the most time", OrbitPayLadderRow(125, 180), ladder.headline)
        assertEquals(3, ladder.headline.hours)
    }

    @Test
    fun `the tier's multiplier is used, never the rate with night pay blended in`() {
        // A 125% tier whose rate carries a night uplift: the person was paid
        // 131.25% for those minutes, but the rule they know is called 125%.
        val blended = PayBracket(
            label = "",
            minutes = 120,
            rate = 1.3125,
            amount = 120 / 60.0 * 60.0 * 1.3125,
            category = PayCategory.DAILY_OVERTIME,
            multiplier = 1.25,
        )

        val ladder = OrbitMetrics.payLadder(listOf(fact("a", "2026-03-02", brackets = listOf(bracket(480, 1.0), blended))))!!

        assertEquals(listOf(125, 100), ladder.rows.map { it.percent })
    }

    @Test
    fun `rates a fraction apart fall on the same rung`() {
        val facts = listOf(
            fact("a", "2026-03-02", brackets = listOf(bracket(60, 1.25), bracket(60, 1.2500000001), bracket(60, 1.26))),
        )

        assertEquals(listOf(OrbitPayLadderRow(125, 180)), OrbitMetrics.payLadder(facts)!!.rows)
    }

    @Test
    fun `less than an hour above the base rate is no ladder`() {
        val facts = listOf(fact("a", "2026-03-02", brackets = listOf(bracket(480, 1.0), bracket(59, 1.25))))

        assertNull(OrbitMetrics.payLadder(facts))
        assertNotNull(
            OrbitMetrics.payLadder(listOf(fact("a", "2026-03-02", brackets = listOf(bracket(480, 1.0), bracket(60, 1.25))))),
        )
    }

    @Test
    fun `no priced shift is no ladder`() {
        assertNull(OrbitMetrics.payLadder(listOf(fact("a", "2026-03-02"), fact("b", "2026-03-03"))))
    }

    @Test
    fun `beyond five rates the least used above 100 percent merge into other`() {
        val facts = listOf(
            fact(
                "a", "2026-03-02",
                brackets = listOf(
                    bracket(4000, 1.0),
                    bracket(300, 1.25),
                    bracket(200, 1.5),
                    bracket(90, 1.75),
                    bracket(40, 2.0),
                    bracket(20, 2.5),
                ),
            ),
        )

        val ladder = OrbitMetrics.payLadder(facts)!!

        assertEquals(
            listOf(
                OrbitPayLadderRow(175, 90),
                OrbitPayLadderRow(150, 200),
                OrbitPayLadderRow(125, 300),
                OrbitPayLadderRow(percent = null, minutes = 60),
                OrbitPayLadderRow(100, 4000),
            ),
            ladder.rows,
        )
        assertTrue(ladder.rows[3].isOther)
        assertEquals(125, ladder.headline.percent)
        assertEquals("nothing is lost in the merge", 4650, ladder.rows.sumOf { it.minutes })
    }

    @Test
    fun `the engine's own brackets are what the rungs add up to`() {
        // Monday 08:00, 10 h 36 min on the Israeli preset: the day is 8 h 36 min at
        // 100% and the two hours after it are at 125%.
        val long = shift("long", "2026-03-02", "08:00", minutes = 636)
        val short = shift("short", "2026-03-03", "08:00", minutes = 300)
        val input = inputs(listOf(long, short))

        val ladder = OrbitMetrics.payLadder(factsOf(input))!!

        assertEquals(listOf(OrbitPayLadderRow(125, 120), OrbitPayLadderRow(100, 816)), ladder.rows)
        val direct = listOf(long, short).flatMap {
            PayrollCalculator.calculateShiftPayInContext(it, listOf(long, short), input.settings, input.profiles)!!.brackets
        }
        assertEquals(direct.sumOf { it.minutes }, ladder.rows.sumOf { it.minutes })
    }

    @Test
    fun `with no hourly rate there are no brackets and so no ladder`() {
        val unpriced = israeliProfile(rate = null)
        val input = inputs(listOf(shift("long", "2026-03-02", "08:00", minutes = 636)), profiles = listOf(unpriced))

        val facts = factsOf(input)

        assertNull("the engine prices nothing without a rate", facts.single().pay)
        assertNull(OrbitMetrics.payLadder(facts))
        assertEquals("the classification still knows the two hours were overtime", 120, facts.single().premiumRateMinutes)
    }
}
