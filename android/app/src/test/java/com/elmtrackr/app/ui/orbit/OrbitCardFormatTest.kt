package com.elmtrackr.app.ui.orbit

import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.orbit.OrbitOffHours
import com.elmtrackr.app.domain.orbit.OrbitOffHoursTile
import com.elmtrackr.app.domain.orbit.OrbitPayLadderRow
import com.elmtrackr.app.domain.orbit.OrbitRankedEntry
import com.elmtrackr.app.domain.orbit.OrbitRateStep
import com.elmtrackr.app.domain.orbit.OrbitTimeOff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** The decisions cards 3 to 10 make between a model and its drawing. */
class OrbitCardFormatTest {

    // ── Rates ─────────────────────────────────────────────────────────────────

    @Test
    fun `a rate is written the way the locale writes a percentage`() {
        assertEquals("150%", orbitPercent(150, Locale.ENGLISH))
        assertEquals("100%", orbitPercent(100, Locale.ENGLISH))
        // Whatever the locale puts around it, the digits are the rate's own.
        assertTrue(orbitPercent(175, Locale.forLanguageTag("ru")).startsWith("175"))
    }

    // ── Card 3 ────────────────────────────────────────────────────────────────

    @Test
    fun `the headline quotes whole hours, rounded down`() {
        assertEquals(OrbitSpan(37, OrbitSpanUnit.HOURS), orbitLadderSpan(37 * 60 + 59))
        assertEquals(OrbitSpan(1, OrbitSpanUnit.HOURS), orbitLadderSpan(60))
    }

    @Test
    fun `a rung of less than an hour is quoted in minutes, never as zero hours`() {
        assertEquals(OrbitSpan(59, OrbitSpanUnit.MINUTES), orbitLadderSpan(59))
        assertEquals(OrbitSpan(40, OrbitSpanUnit.MINUTES), orbitLadderSpan(40))
        assertEquals(OrbitSpan(0, OrbitSpanUnit.MINUTES), orbitLadderSpan(-5))
    }

    @Test
    fun `rungs above the base rate are measured against the longest of themselves`() {
        val rows = listOf(
            OrbitPayLadderRow(200, 9 * 60),
            OrbitPayLadderRow(150, 37 * 60),
            OrbitPayLadderRow(125, 96 * 60),
            OrbitPayLadderRow(100, 1184 * 60),
        )

        val fractions = orbitLadderFractions(rows)

        assertEquals(9f / 96f, fractions[0], 1e-6f)
        assertEquals(37f / 96f, fractions[1], 1e-6f)
        assertEquals("the longest premium rung fills its track", 1f, fractions[2], 0f)
        assertEquals("the base rung is the ground, on a scale of its own", 1f, fractions[3], 0f)
    }

    @Test
    fun `the merged other rung is scaled with the premium rungs`() {
        val rows = listOf(
            OrbitPayLadderRow(150, 600),
            OrbitPayLadderRow(null, 300),
            OrbitPayLadderRow(100, 6000),
        )

        assertEquals(listOf(1f, 0.5f, 1f), orbitLadderFractions(rows))
        assertTrue(OrbitPayLadderRow(null, 300).isAboveBase)
    }

    @Test
    fun `a ladder with no base rung still scales`() {
        // Someone who only ever worked rest days: every hour is above 100%.
        val rows = listOf(OrbitPayLadderRow(200, 60), OrbitPayLadderRow(150, 240))

        assertEquals(listOf(0.25f, 1f), orbitLadderFractions(rows))
    }

    @Test
    fun `a bar is a share of the longest and never more than all of it`() {
        assertEquals(0.5f, orbitBarFraction(21, 42), 0f)
        assertEquals(1f, orbitBarFraction(50, 42), 0f)
        assertEquals(0f, orbitBarFraction(0, 42), 0f)
        assertEquals("nothing against nothing is nothing", 0f, orbitBarFraction(0, 0), 0f)
        assertEquals(0f, orbitBarFraction(-3, 42), 0f)
    }

    // ── Card 4 ────────────────────────────────────────────────────────────────

    @Test
    fun `with no hourly rate the off-hours card is counts only, and carries no money caveat`() {
        val unpriced = OrbitOffHours(
            restDays = OrbitOffHoursTile(31, premium = null),
            holidays = null,
            nights = OrbitOffHoursTile(18, premium = null),
        )

        assertFalse(unpriced.showsMoney)
    }

    @Test
    fun `one priced tile is enough for the caveat`() {
        val card = OrbitOffHours(
            restDays = OrbitOffHoursTile(31, premium = null),
            holidays = OrbitOffHoursTile(4, PayByCurrency.of("ILS", 610.0)),
            nights = null,
        )

        assertTrue(card.showsMoney)
    }

    // ── Card 5 ────────────────────────────────────────────────────────────────

    private fun entry(id: String, color: String?) =
        OrbitRankedEntry(id = id, name = id, icon = null, color = color, workedMinutes = 60, shiftCount = 1)

    private val palette = listOf("#111111", "#222222", "#333333")

    @Test
    fun `an entry keeps the colour it was given`() {
        val colours = orbitEntryColors(listOf(entry("a", "#F43F5E"), entry("b", "#10B981")), palette)

        assertEquals(listOf("#F43F5E", "#10B981"), colours)
    }

    @Test
    fun `an entry with no colour takes the first one nobody on the card is wearing`() {
        val colours = orbitEntryColors(
            listOf(entry("a", null), entry("b", "#111111"), entry("c", null)),
            palette,
        )

        assertEquals(listOf("#222222", "#111111", "#333333"), colours)
    }

    @Test
    fun `a stored value that is not a colour is treated as none`() {
        val colours = orbitEntryColors(listOf(entry("a", "teal"), entry("b", "#12"), entry("c", "  ")), palette)

        assertEquals(listOf("#111111", "#222222", "#333333"), colours)
    }

    @Test
    fun `a chosen colour matches the palette whatever its case`() {
        val colours = orbitEntryColors(listOf(entry("a", "#aabbcc"), entry("b", null)), listOf("#AABBCC", "#222222"))

        assertEquals(listOf("#aabbcc", "#222222"), colours)
    }

    @Test
    fun `when the palette runs out it starts again`() {
        val colours = orbitEntryColors(List(5) { entry("e$it", null) }, palette)

        assertEquals(listOf("#111111", "#222222", "#333333", "#111111", "#222222"), colours)
    }

    @Test
    fun `when every palette colour is taken the palette is used anyway`() {
        val colours = orbitEntryColors(
            listOf(entry("a", "#111111"), entry("b", "#222222"), entry("c", "#333333"), entry("d", null)),
            palette,
        )

        assertEquals("#111111", colours.last())
    }

    @Test
    fun `the real task palette is the default`() {
        val colours = orbitEntryColors(listOf(entry("a", null), entry("b", null)))

        assertEquals(com.elmtrackr.app.ui.tasks.TASK_COLOR_OPTIONS.take(2), colours)
    }

    @Test
    fun `a tile with no emoji shows the name's first letter`() {
        assertEquals("K", orbitEntryInitial("kitchen", Locale.ENGLISH))
        assertEquals("מ", orbitEntryInitial(" מטבח", Locale.forLanguageTag("he")))
        assertEquals("3", orbitEntryInitial("#3 line", Locale.ENGLISH))
        assertEquals("", orbitEntryInitial("—", Locale.ENGLISH))
        assertEquals("", orbitEntryInitial(null, Locale.ENGLISH))
    }

    // ── Card 6 ────────────────────────────────────────────────────────────────

    @Test
    fun `each rate holds from its first day to the next rate's, and the last to the year's end`() {
        val steps = listOf(
            OrbitRateStep(LocalDate.of(2026, 1, 1), 48.0),
            OrbitRateStep(LocalDate.of(2026, 3, 3), 52.0),
        )

        val segments = orbitRateSegments(steps)

        assertEquals(2, segments.size)
        assertEquals(0f, segments[0].start, 0f)
        // 3 March is the 62nd day of 2026: sixty-one days in.
        assertEquals(61f / 365f, segments[0].end, 1e-6f)
        assertEquals(segments[0].end, segments[1].start, 0f)
        assertEquals(1f, segments[1].end, 0f)
        assertEquals("the lower rate is the chart's floor", 0f, segments[0].level, 0f)
        assertEquals("and the higher its ceiling", 1f, segments[1].level, 0f)
    }

    @Test
    fun `a cut and a raise sit at their own heights between the year's lowest and highest`() {
        val steps = listOf(
            OrbitRateStep(LocalDate.of(2026, 1, 5), 60.0),
            OrbitRateStep(LocalDate.of(2026, 2, 2), 50.0),
            OrbitRateStep(LocalDate.of(2026, 3, 2), 55.0),
        )

        assertEquals(listOf(1f, 0f, 0.5f), orbitRateSegments(steps).map { it.level })
        assertEquals(0.5f, orbitRateLevel(55.0, steps), 0f)
    }

    @Test
    fun `nothing is drawn before the first recorded rate`() {
        val steps = listOf(OrbitRateStep(LocalDate.of(2026, 7, 2), 50.0), OrbitRateStep(LocalDate.of(2026, 9, 1), 55.0))

        assertEquals(182f / 365f, orbitRateSegments(steps).first().start, 1e-6f)
    }

    @Test
    fun `steps are placed by date whatever order they arrive in`() {
        val steps = listOf(
            OrbitRateStep(LocalDate.of(2026, 6, 1), 55.0),
            OrbitRateStep(LocalDate.of(2026, 1, 1), 50.0),
        )

        assertEquals(listOf(50.0, 55.0), orbitRateSegments(steps).map { it.rate })
    }

    @Test
    fun `a single rate is drawn halfway up, with no scale to place it on`() {
        val steps = listOf(OrbitRateStep(LocalDate.of(2026, 1, 1), 50.0))

        assertEquals(0.5f, orbitRateSegments(steps).single().level, 0f)
        assertEquals(0.5f, orbitRateLevel(50.0, emptyList()), 0f)
    }

    @Test
    fun `the year fraction knows a leap year`() {
        assertEquals(0f, orbitYearFraction(LocalDate.of(2026, 1, 1)), 0f)
        assertEquals(364f / 365f, orbitYearFraction(LocalDate.of(2026, 12, 31)), 1e-6f)
        assertEquals(365f / 366f, orbitYearFraction(LocalDate.of(2028, 12, 31)), 1e-6f)
    }

    // ── Card 8 ────────────────────────────────────────────────────────────────

    private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 7, dayOfMonth)

    @Test
    fun `the days off are every date with leave on it, once`() {
        val timeOff = OrbitTimeOff(
            vacationDates = listOf(day(1), day(2), day(3)),
            sickDates = listOf(day(3), day(10)),
            longestGetaway = null,
        )

        assertEquals("the day that is both counts once", 4, orbitDaysOff(timeOff))
    }

    @Test
    fun `a dozen days are six dots to a row, as designed`() {
        val grid = orbitDotGrid(vacation = 9, sick = 3)

        assertEquals(OrbitDotGrid(columns = 6, vacation = 9, sick = 3, hidden = 0), grid)
        assertEquals(2, grid.rows)
    }

    @Test
    fun `more days are more dots to a row, so the picture stays about as tall`() {
        assertEquals(8, orbitDotGrid(20, 4).columns)
        assertEquals(3, orbitDotGrid(20, 4).rows)
        assertEquals(10, orbitDotGrid(30, 5).columns)
        assertEquals(12, orbitDotGrid(50, 10).columns)
        assertEquals(5, orbitDotGrid(50, 10).rows)
    }

    @Test
    fun `one day is one dot and no days is no row`() {
        assertEquals(1, orbitDotGrid(0, 1).rows)
        assertEquals(0, orbitDotGrid(0, 0).rows)
        assertEquals(0, orbitDotGrid(-2, 0).shown)
    }

    @Test
    fun `past sixty days the rest are counted, and the sick days stay visible`() {
        val grid = orbitDotGrid(vacation = 70, sick = 5)

        assertEquals(ORBIT_MAX_DAY_DOTS, grid.shown)
        assertEquals(5, grid.sick)
        assertEquals(55, grid.vacation)
        assertEquals(15, grid.hidden)
    }

    @Test
    fun `a year of mostly sick days fills the grid with them`() {
        val grid = orbitDotGrid(vacation = 4, sick = 80)

        assertEquals(4, grid.vacation)
        assertEquals(56, grid.sick)
        assertEquals(24, grid.hidden)
    }

    // ── Card 10 ───────────────────────────────────────────────────────────────

    @Test
    fun `an inferred count keeps two figures`() {
        assertEquals(1000, orbitAboutCount(1034))
        assertEquals(1100, orbitAboutCount(1050))
        assertEquals(490, orbitAboutCount(487))
        assertEquals(64, orbitAboutCount(64))
        assertEquals(12000, orbitAboutCount(12345))
    }

    @Test
    fun `a small count is not rounded`() {
        assertEquals(7, orbitAboutCount(7))
        assertEquals(19, orbitAboutCount(19))
        assertEquals(0, orbitAboutCount(-1))
    }
}
