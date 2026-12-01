package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

/** Card 2: the usual clock-in, the week by hour, and when most shifts began. */
class OrbitWorkClockTest {

    // ── Usual clock-in ────────────────────────────────────────────────────────

    @Test
    fun `the usual clock-in is the median start`() {
        val facts = listOf(
            fact("a", "2026-03-02", "08:00"),
            fact("b", "2026-03-03", "08:30"),
            fact("c", "2026-03-04", "11:00"),
        )

        assertEquals(LocalTime.of(8, 30), OrbitMetrics.workClock(facts, DayOfWeek.SUNDAY).usualClockIn)
    }

    @Test
    fun `an even count takes the midpoint of the middle two, to the nearest minute`() {
        val facts = listOf(
            fact("a", "2026-03-02", "08:00"),
            fact("b", "2026-03-03", "08:15"),
            fact("c", "2026-03-04", "08:30"),
            fact("d", "2026-03-05", "12:00"),
        )

        // 08:15 and 08:30 meet at 08:22:30, which rounds up.
        assertEquals(LocalTime.of(8, 23), OrbitMetrics.workClock(facts, DayOfWeek.SUNDAY).usualClockIn)
    }

    @Test
    fun `starts after midnight belong to the night before`() {
        // A night worker: 23:00, 23:30, 00:30, 01:00. Taken as clock times the
        // median would be 12:15 in the afternoon, an hour they never work.
        val facts = listOf(
            fact("a", "2026-03-02", "23:00"),
            fact("b", "2026-03-03", "23:30"),
            fact("c", "2026-03-05", "00:30"),
            fact("d", "2026-03-06", "01:00"),
        )

        assertEquals(LocalTime.MIDNIGHT, OrbitMetrics.workClock(facts, DayOfWeek.SUNDAY).usualClockIn)
    }

    @Test
    fun `a four o'clock start is an early morning, not a late night`() {
        val facts = listOf(
            fact("a", "2026-03-02", "04:00"),
            fact("b", "2026-03-03", "04:00"),
            fact("c", "2026-03-04", "22:00"),
        )

        assertEquals(LocalTime.of(4, 0), OrbitMetrics.workClock(facts, DayOfWeek.SUNDAY).usualClockIn)
    }

    // ── Heatmap ───────────────────────────────────────────────────────────────

    @Test
    fun `each hour gets the minutes worked inside it`() {
        // Monday 2 March 2026, 09:30 to 12:15.
        val heatmap = OrbitMetrics.heatmap(listOf(fact("a", "2026-03-02", "09:30", minutes = 165)), DayOfWeek.SUNDAY)

        val monday = heatmap.minutes[heatmap.days.indexOf(DayOfWeek.MONDAY)]
        assertEquals(30, monday[9])
        assertEquals(60, monday[10])
        assertEquals(60, monday[11])
        assertEquals(15, monday[12])
        assertEquals(165, heatmap.minutes.sumOf { it.sum() })
    }

    @Test
    fun `a shift over midnight spills into the next day's row`() {
        // Thursday 22:00 to Friday 02:00.
        val heatmap = OrbitMetrics.heatmap(listOf(fact("a", "2026-03-05", "22:00", minutes = 240)), DayOfWeek.SUNDAY)

        val thursday = heatmap.minutes[heatmap.days.indexOf(DayOfWeek.THURSDAY)]
        val friday = heatmap.minutes[heatmap.days.indexOf(DayOfWeek.FRIDAY)]
        assertEquals(listOf(60, 60), thursday.subList(22, 24))
        assertEquals(listOf(60, 60), friday.subList(0, 2))
    }

    @Test
    fun `rows start on the day asked for`() {
        val sunday = OrbitMetrics.heatmap(emptyList(), DayOfWeek.SUNDAY)
        val monday = OrbitMetrics.heatmap(emptyList(), DayOfWeek.MONDAY)

        assertEquals(DayOfWeek.SUNDAY, sunday.days.first())
        assertEquals(DayOfWeek.SATURDAY, sunday.days.last())
        assertEquals(DayOfWeek.MONDAY, monday.days.first())
        assertEquals(DayOfWeek.SUNDAY, monday.days.last())
        assertEquals(7, sunday.minutes.size)
        assertTrue(sunday.minutes.all { it.size == 24 })
    }

    @Test
    fun `levels rank the worked hours and leave empty ones at zero`() {
        // Ten Mondays 09:00–10:00, four Tuesdays, two Wednesdays, one Thursday:
        // four worked cells holding 600, 240, 120 and 60 minutes.
        val facts = buildList {
            repeat(10) { add(fact("m$it", "2026-03-02", "09:00", minutes = 60)) }
            repeat(4) { add(fact("t$it", "2026-03-03", "09:00", minutes = 60)) }
            repeat(2) { add(fact("w$it", "2026-03-04", "09:00", minutes = 60)) }
            add(fact("h", "2026-03-05", "09:00", minutes = 60))
        }

        val heatmap = OrbitMetrics.heatmap(facts, DayOfWeek.SUNDAY)
        fun level(day: DayOfWeek) = heatmap.levels[heatmap.days.indexOf(day)][9]

        assertEquals("the busiest hour reaches every cut", 5, level(DayOfWeek.MONDAY))
        assertEquals(4, level(DayOfWeek.TUESDAY))
        assertEquals(3, level(DayOfWeek.WEDNESDAY))
        // With only four worked cells the 0th and 25th percentiles are the same
        // value, so the quietest of them reaches both.
        assertEquals(2, level(DayOfWeek.THURSDAY))
        assertEquals("an hour never worked", 0, level(DayOfWeek.FRIDAY))
        assertEquals(0, heatmap.levels[heatmap.days.indexOf(DayOfWeek.MONDAY)][10])
    }

    // ── First day of the week ─────────────────────────────────────────────────

    @Test
    fun `the week starts on the first working day after the weekend`() {
        // 0 = Sunday … 6 = Saturday, as the rules store them.
        assertEquals(
            "Israel: Friday and Saturday off, so Sunday to Saturday",
            DayOfWeek.SUNDAY,
            OrbitMetrics.firstDayOfWeek(weekendDays = listOf(5, 6), weekStartDay = 0),
        )
        assertEquals(
            "Saturday and Sunday off, so Monday to Sunday",
            DayOfWeek.MONDAY,
            OrbitMetrics.firstDayOfWeek(weekendDays = listOf(0, 6), weekStartDay = 0),
        )
    }

    @Test
    fun `with no weekend the pay week's own first day is used`() {
        assertEquals(DayOfWeek.SUNDAY, OrbitMetrics.firstDayOfWeek(emptyList(), weekStartDay = 0))
        assertEquals(DayOfWeek.MONDAY, OrbitMetrics.firstDayOfWeek(emptyList(), weekStartDay = 1))
        assertEquals(
            "a seven-day weekend is no weekend to follow either",
            DayOfWeek.MONDAY,
            OrbitMetrics.firstDayOfWeek((0..6).toList(), weekStartDay = 1),
        )
    }

    // ── Busiest start window ──────────────────────────────────────────────────

    @Test
    fun `the footer names the two hours most shifts started in`() {
        val facts = listOf(
            fact("a", "2026-03-02", "07:10"),
            fact("b", "2026-03-03", "07:50"),
            fact("c", "2026-03-04", "08:20"),
            fact("d", "2026-03-05", "14:00"),
        )

        assertEquals(OrbitHourWindow(startHour = 7, endHour = 9, shiftCount = 3), OrbitMetrics.busiestStartWindow(facts))
    }

    @Test
    fun `the window can wrap midnight`() {
        val facts = listOf(
            fact("a", "2026-03-02", "23:15"),
            fact("b", "2026-03-03", "23:40"),
            fact("c", "2026-03-05", "00:20"),
            fact("d", "2026-03-06", "09:00"),
        )

        assertEquals(OrbitHourWindow(startHour = 23, endHour = 1, shiftCount = 3), OrbitMetrics.busiestStartWindow(facts))
    }
}
