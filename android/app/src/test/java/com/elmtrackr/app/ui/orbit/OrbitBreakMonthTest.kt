package com.elmtrackr.app.ui.orbit

import com.elmtrackr.app.domain.orbit.OrbitDayRun
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit

/** Which month card 7 names for the longest break. */
class OrbitBreakMonthTest {

    private fun gap(from: String, to: String): OrbitDayRun {
        val start = LocalDate.parse(from)
        val end = LocalDate.parse(to)
        return OrbitDayRun(ChronoUnit.DAYS.between(start, end).toInt() + 1, start, end)
    }

    @Test
    fun `a break inside one month is in that month`() {
        assertEquals(Month.APRIL, orbitBreakMonth(gap("2026-04-05", "2026-04-20")))
        assertEquals(Month.APRIL, orbitBreakMonth(gap("2026-04-05", "2026-04-05")))
    }

    @Test
    fun `a break that starts at the end of a month is in the month it mostly fell in`() {
        // 28 August to 10 October: four days of August, all of September, ten of October.
        assertEquals(Month.SEPTEMBER, orbitBreakMonth(gap("2026-08-28", "2026-10-10")))
        // 30 March to 12 April.
        assertEquals(Month.APRIL, orbitBreakMonth(gap("2026-03-30", "2026-04-12")))
    }

    @Test
    fun `a break that mostly fell in its first month keeps that month`() {
        assertEquals(Month.MARCH, orbitBreakMonth(gap("2026-03-10", "2026-04-02")))
    }

    @Test
    fun `an even split names the earlier month`() {
        // Three days of June, three of July.
        assertEquals(Month.JUNE, orbitBreakMonth(gap("2026-06-28", "2026-07-03")))
    }
}
