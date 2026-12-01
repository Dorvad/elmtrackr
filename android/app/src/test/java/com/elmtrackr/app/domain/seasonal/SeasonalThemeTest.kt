package com.elmtrackr.app.domain.seasonal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * The season window (decision D8: 1–31 December on the device's date) and the two
 * switches in front of it.
 *
 * The resolver takes a date, not an instant, so "1 December 00:00" and "31 December
 * 23:59" are simply the first and last dates inside the window. Turning an instant
 * into that date is `deviceToday`, tested separately.
 */
class SeasonalThemeTest {

    private val lastDayBefore = LocalDate.of(2026, 11, 30)
    private val firstDay = LocalDate.of(2026, 12, 1)
    private val lastDay = LocalDate.of(2026, 12, 31)
    private val firstDayAfter = LocalDate.of(2027, 1, 1)

    @Test
    fun `30 November is outside the season`() {
        assertNull(SeasonalTheme.activeSeason(lastDayBefore, enabledByUser = true, enabledByBuild = true))
        assertNull(SeasonalTheme.seasonInProgress(lastDayBefore, enabledByBuild = true))
    }

    @Test
    fun `1 December starts the season`() {
        assertEquals(
            Season.DECEMBER,
            SeasonalTheme.activeSeason(firstDay, enabledByUser = true, enabledByBuild = true),
        )
        assertEquals(Season.DECEMBER, SeasonalTheme.seasonInProgress(firstDay, enabledByBuild = true))
    }

    @Test
    fun `31 December is still inside the season`() {
        assertEquals(
            Season.DECEMBER,
            SeasonalTheme.activeSeason(lastDay, enabledByUser = true, enabledByBuild = true),
        )
        assertEquals(Season.DECEMBER, SeasonalTheme.seasonInProgress(lastDay, enabledByBuild = true))
    }

    @Test
    fun `1 January ends the season`() {
        assertNull(SeasonalTheme.activeSeason(firstDayAfter, enabledByUser = true, enabledByBuild = true))
        assertNull(SeasonalTheme.seasonInProgress(firstDayAfter, enabledByBuild = true))
    }

    @Test
    fun `every day of December is in season and no other day of the year is`() {
        var day = LocalDate.of(2026, 1, 1)
        while (day.year == 2026) {
            val expected = if (day.monthValue == 12) Season.DECEMBER else null
            assertEquals(
                "on $day",
                expected,
                SeasonalTheme.activeSeason(day, enabledByUser = true, enabledByBuild = true),
            )
            day = day.plusDays(1)
        }
    }

    @Test
    fun `the season returns the following December`() {
        assertEquals(
            Season.DECEMBER,
            SeasonalTheme.activeSeason(LocalDate.of(2027, 12, 15), enabledByUser = true, enabledByBuild = true),
        )
    }

    @Test
    fun `the user's switch turns the touches off but leaves the season in progress`() {
        assertNull(SeasonalTheme.activeSeason(firstDay, enabledByUser = false, enabledByBuild = true))
        // The Appearance row hangs off this answer: it has to stay on screen so the
        // user can switch the touches back on.
        assertEquals(Season.DECEMBER, SeasonalTheme.seasonInProgress(firstDay, enabledByBuild = true))
    }

    @Test
    fun `the kill switch turns everything off, whatever the user chose`() {
        assertNull(SeasonalTheme.activeSeason(firstDay, enabledByUser = true, enabledByBuild = false))
        assertNull(SeasonalTheme.activeSeason(firstDay, enabledByUser = false, enabledByBuild = false))
        assertNull(SeasonalTheme.seasonInProgress(firstDay, enabledByBuild = false))
    }
}
