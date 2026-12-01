package com.elmtrackr.app.data.local.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Whatever is on disk, the dashboard gets values it can use.
 *
 * Every case here is a way the file could plausibly end up wrong — a hand-edited
 * backup, a future version writing a different shape, a half-finished write of the
 * three resume keys — and each must come back as "nothing remembered" for that one
 * value, never as an exception and never by discarding the values beside it.
 */
class OrbitPreferencesParsingTest {

    @Test
    fun `nothing stored is the empty state`() {
        assertEquals(OrbitPreferenceValues(), parse())
    }

    @Test
    fun `well-formed values round-trip`() {
        val values = parse(
            openedYears = setOf("2026", "2027"),
            dashboardDismissedYear = "2026",
            notifiedYear = "2027",
            resumeYear = "2027",
            resumeCardIndex = "4",
            resumeEpochDay = "20800",
        )
        assertEquals(setOf(2026, 2027), values.openedYears)
        assertEquals(2026, values.dashboardDismissedYear)
        assertEquals(2027, values.notifiedYear)
        assertEquals(OrbitResume(year = 2027, cardIndex = 4, epochDay = 20800), values.resume)
    }

    @Test
    fun `an unreadable opened year is dropped and the readable ones kept`() {
        val values = parse(openedYears = setOf("2026", "twenty", "", "20 27", " 2028 ", "-1", "99999"))
        assertEquals(setOf(2026, 2028), values.openedYears)
    }

    @Test
    fun `an unreadable dismissed year means not dismissed`() {
        for (corrupt in listOf("", "  ", "abc", "2026-12", "0", "-2026", "20260")) {
            assertNull("for '$corrupt'", parse(dashboardDismissedYear = corrupt).dashboardDismissedYear)
        }
    }

    @Test
    fun `an unreadable notified year means not notified`() {
        assertNull(parse(notifiedYear = "soon").notifiedYear)
    }

    @Test
    fun `one bad value does not take the others with it`() {
        val values = parse(
            openedYears = setOf("2026"),
            dashboardDismissedYear = "garbage",
            notifiedYear = "2026",
        )
        assertEquals(setOf(2026), values.openedYears)
        assertNull(values.dashboardDismissedYear)
        assertEquals(2026, values.notifiedYear)
    }

    @Test
    fun `a resume point needs all three parts`() {
        assertNull(parse(resumeYear = "2026", resumeCardIndex = "3").resume)
        assertNull(parse(resumeYear = "2026", resumeEpochDay = "20800").resume)
        assertNull(parse(resumeCardIndex = "3", resumeEpochDay = "20800").resume)
    }

    @Test
    fun `a resume point with an impossible part starts from the first card instead`() {
        assertNull(parse(resumeYear = "2026", resumeCardIndex = "-1", resumeEpochDay = "20800").resume)
        assertNull(parse(resumeYear = "2026", resumeCardIndex = "three", resumeEpochDay = "20800").resume)
        assertNull(parse(resumeYear = "26", resumeCardIndex = "3", resumeEpochDay = "20800").resume)
        assertNull(parse(resumeYear = "2026", resumeCardIndex = "3", resumeEpochDay = "yesterday").resume)
    }

    @Test
    fun `the first card is a valid place to resume`() {
        assertEquals(
            OrbitResume(year = 2026, cardIndex = 0, epochDay = 20800),
            parse(resumeYear = "2026", resumeCardIndex = "0", resumeEpochDay = "20800").resume,
        )
    }

    private fun parse(
        openedYears: Set<String>? = null,
        dashboardDismissedYear: String? = null,
        notifiedYear: String? = null,
        resumeYear: String? = null,
        resumeCardIndex: String? = null,
        resumeEpochDay: String? = null,
    ) = parseOrbitPreferences(
        openedYears = openedYears,
        dashboardDismissedYear = dashboardDismissedYear,
        notifiedYear = notifiedYear,
        resumeYear = resumeYear,
        resumeCardIndex = resumeCardIndex,
        resumeEpochDay = resumeEpochDay,
    )
}
