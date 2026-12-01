package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.Month

/** Card 7: the longest run of work days, the busiest month, the longest break. */
class OrbitStreaksTest {

    private fun day(date: String, minutes: Int = 480, id: String = date) = fact(id, date, minutes = minutes)

    private fun date(text: String) = LocalDate.parse(text)

    @Test
    fun `the longest streak is the longest run of consecutive worked days`() {
        val facts = listOf(
            day("2026-03-01"), day("2026-03-02"),
            day("2026-03-08"), day("2026-03-09"), day("2026-03-10"), day("2026-03-11"),
            day("2026-03-15"),
        )

        val card = OrbitMetrics.streaks(facts)

        assertEquals(OrbitDayRun(4, date("2026-03-08"), date("2026-03-11")), card.longestStreak)
        assertEquals(OrbitStreaksHeadline.STREAK, card.headline)
    }

    @Test
    fun `two shifts on one day are one worked day`() {
        val facts = listOf(
            day("2026-03-01", id = "am"), fact("pm", "2026-03-01", "18:00"),
            day("2026-03-02"),
        )

        assertEquals(2, OrbitMetrics.streaks(facts).longestStreak.days)
    }

    @Test
    fun `a shift belongs to the day it started on`() {
        // 22:00 on the 1st to 06:00 on the 2nd is one worked day, the 1st. With a
        // shift on the 3rd that is two separate days, not a three-day run.
        val facts = listOf(fact("night", "2026-03-01", "22:00", minutes = 480), day("2026-03-03"))

        val card = OrbitMetrics.streaks(facts)

        assertEquals(1, card.longestStreak.days)
        assertEquals(OrbitDayRun(1, date("2026-03-02"), date("2026-03-02")), card.longestBreak)
    }

    @Test
    fun `on a tie the later streak is reported`() {
        val facts = listOf(
            day("2026-02-01"), day("2026-02-02"), day("2026-02-03"),
            day("2026-06-01"), day("2026-06-02"), day("2026-06-03"),
        )

        assertEquals(date("2026-06-01"), OrbitMetrics.streaks(facts).longestStreak.start)
    }

    @Test
    fun `a streak runs across a month boundary`() {
        val facts = listOf(day("2026-01-30"), day("2026-01-31"), day("2026-02-01"), day("2026-02-02"))

        assertEquals(OrbitDayRun(4, date("2026-01-30"), date("2026-02-02")), OrbitMetrics.streaks(facts).longestStreak)
    }

    @Test
    fun `when no two days are consecutive the card leads with the busiest month`() {
        val facts = listOf(day("2026-03-01"), day("2026-03-03"), day("2026-08-05", minutes = 600), day("2026-08-09", minutes = 600))

        val card = OrbitMetrics.streaks(facts)

        assertEquals(1, card.longestStreak.days)
        assertEquals(OrbitStreaksHeadline.BUSIEST_MONTH, card.headline)
        assertEquals(Month.AUGUST, card.busiestMonth)
    }

    @Test
    fun `the busiest month is by worked minutes, not by shifts`() {
        val facts = listOf(
            day("2026-03-01", 120), day("2026-03-02", 120), day("2026-03-03", 120),
            day("2026-07-01", 600),
        )

        val card = OrbitMetrics.streaks(facts)

        assertEquals(Month.JULY, card.busiestMonth)
        assertEquals(12, card.monthlyWorkedMinutes.size)
        assertEquals(360, card.monthlyWorkedMinutes[Month.MARCH.ordinal])
        assertEquals(600, card.monthlyWorkedMinutes[Month.JULY.ordinal])
        assertEquals(0, card.monthlyWorkedMinutes[Month.JANUARY.ordinal])
    }

    @Test
    fun `the longest break is the longest gap between the first and last worked day`() {
        // Worked 1–2 March, then 10 March, then 30 March. Before the 1st and after
        // the 30th there is no work at all, and that is not a break.
        val facts = listOf(day("2026-03-01"), day("2026-03-02"), day("2026-03-10"), day("2026-03-30"))

        assertEquals(
            OrbitDayRun(19, date("2026-03-11"), date("2026-03-29")),
            OrbitMetrics.streaks(facts).longestBreak,
        )
    }

    @Test
    fun `someone who never missed a day has no break`() {
        val facts = listOf(day("2026-03-01"), day("2026-03-02"), day("2026-03-03"))

        assertNull(OrbitMetrics.streaks(facts).longestBreak)
    }

    @Test
    fun `a single worked day is a streak of one with no break`() {
        val card = OrbitMetrics.streaks(listOf(day("2026-05-05")))

        assertEquals(OrbitDayRun(1, date("2026-05-05"), date("2026-05-05")), card.longestStreak)
        assertNull(card.longestBreak)
        assertEquals(Month.MAY, card.busiestMonth)
    }
}
