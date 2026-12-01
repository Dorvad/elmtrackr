package com.elmtrackr.app.ui.seasonal

import com.elmtrackr.app.domain.seasonal.Season
import com.elmtrackr.app.domain.seasonal.SeasonalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The injected clock is UTC (see `TimeModule`), and the season follows the device's
 * calendar. These are the minutes either side of the window where reading the date
 * off the wrong zone would put the snow on a day early or leave it up a day late.
 */
class DeviceTodayTest {

    private val jerusalem = ZoneId.of("Asia/Jerusalem") // UTC+2 in December
    private val newYork = ZoneId.of("America/New_York") // UTC-5 in December

    @Test
    fun `the date is read in the device zone, not the clock's`() {
        // 22:30 UTC on 30 November is already 00:30 on 1 December in Jerusalem.
        val clock = fixed("2026-11-30T22:30:00Z")
        assertEquals(LocalDate.of(2026, 12, 1), deviceToday(clock, jerusalem))
        assertEquals(LocalDate.of(2026, 11, 30), deviceToday(clock, ZoneOffset.UTC))
        assertEquals(LocalDate.of(2026, 11, 30), deviceToday(clock, newYork))
    }

    @Test
    fun `1 December 00h00 on the device starts the season`() {
        val oneMinuteBefore = fixed("2026-11-30T21:59:00Z") // 23:59 on 30 November in Jerusalem
        val midnight = fixed("2026-11-30T22:00:00Z") // 00:00 on 1 December in Jerusalem
        assertNull(seasonAt(oneMinuteBefore, jerusalem))
        assertEquals(Season.DECEMBER, seasonAt(midnight, jerusalem))
    }

    @Test
    fun `31 December 23h59 on the device is the last minute of the season`() {
        val lastMinute = fixed("2026-12-31T21:59:00Z") // 23:59 on 31 December in Jerusalem
        val midnight = fixed("2026-12-31T22:00:00Z") // 00:00 on 1 January in Jerusalem
        assertEquals(Season.DECEMBER, seasonAt(lastMinute, jerusalem))
        assertNull(seasonAt(midnight, jerusalem))
    }

    @Test
    fun `a device west of UTC keeps the season until its own midnight`() {
        // 03:00 UTC on 1 January is still 22:00 on 31 December in New York.
        assertEquals(Season.DECEMBER, seasonAt(fixed("2027-01-01T03:00:00Z"), newYork))
        assertNull(seasonAt(fixed("2027-01-01T05:00:00Z"), newYork))
    }

    private fun seasonAt(clock: Clock, zone: ZoneId): Season? =
        SeasonalTheme.activeSeason(deviceToday(clock, zone), enabledByUser = true, enabledByBuild = true)

    private fun fixed(instant: String): Clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)
}
