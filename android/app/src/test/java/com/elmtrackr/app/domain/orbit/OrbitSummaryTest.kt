package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * What a year tells the surfaces that announce it without drawing it: the dashboard
 * card, the Reports archive, the "What's new" card.
 */
class OrbitSummaryTest {

    private val year: OrbitYear = OrbitBuilder.build(
        // Long days, so the year has overtime and qualifies for the pay ladder too.
        OrbitFixtures.inputs(weekdayShifts(40, minutes = 600)),
        today = LocalDate.of(2026, 12, 10),
    )!!

    @Test
    fun `a year's summary is that year in brief`() {
        val summary = year.summary()

        assertEquals(year.year, summary.year)
        assertEquals(year.edition, summary.edition)
        assertEquals(year.shiftCount, summary.shiftCount)
        assertTrue(summary.eligible)
        assertEquals(year.cards, summary.cards)
        assertEquals(year.cards.size, summary.cardCount)
        assertEquals(year.persona.persona, summary.persona)
        assertEquals(year.bigNumber.workedMinutes, summary.workedMinutes)
        assertEquals(year.bigNumber.hours, summary.workedHours)
    }

    @Test
    fun `counted over the cards a build draws, the count and the viewing time shrink together`() {
        val drawn = setOf(OrbitCardId.BIG_NUMBER, OrbitCardId.WORK_CLOCK, OrbitCardId.STREAKS, OrbitCardId.PERSONA)
        assertTrue("the fixture must qualify for more than the four", year.cards.size > drawn.size)

        val narrowed = year.summary().drawing(drawn)

        assertEquals(drawn.toList(), narrowed.cards)
        assertEquals(4, narrowed.cardCount)
        assertEquals(1, narrowed.viewingMinutes)
        // Everything that is not about the sequence is untouched.
        assertEquals(year.summary().persona, narrowed.persona)
        assertEquals(year.summary().workedMinutes, narrowed.workedMinutes)
        assertEquals(year.summary().shiftCount, narrowed.shiftCount)
    }

    @Test
    fun `a build that draws every card changes nothing`() {
        assertEquals(year.summary(), year.summary().drawing(OrbitCardId.entries.toSet()))
    }

    @Test
    fun `a build that draws none of the year's cards is left with none`() {
        val narrowed = year.summary().drawing(emptySet())
        assertEquals(0, narrowed.cardCount)
        assertEquals(0, narrowed.viewingMinutes)
    }

    @Test
    fun `worked hours are rounded down, as card 1 shows them`() {
        val base = year.summary()
        assertEquals(0, base.copy(workedMinutes = 59).workedHours)
        assertEquals(1, base.copy(workedMinutes = 60).workedHours)
        assertEquals(1, base.copy(workedMinutes = 119).workedHours)
    }
}
