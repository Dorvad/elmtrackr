package com.elmtrackr.app.di

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The calendar clock moves; the clock that stamps rows does not.
 *
 * That second half is the reason the calendar clock exists as a separate binding, so
 * it is asserted rather than assumed: a date override that reached `updatedAt` would
 * write rows from the future, and those win every sync conflict until the real
 * calendar catches up.
 */
class CalendarClockTest {

    private val base = Clock.fixed(Instant.parse("2026-11-30T10:15:00Z"), ZoneOffset.UTC)

    @After
    fun tearDown() {
        CalendarClockOverride.offset = Duration.ZERO
    }

    @Test
    fun `with no override the calendar clock is the base clock`() {
        val calendar = CalendarClockModule.provideCalendarClock(base)
        assertEquals(base.instant(), calendar.instant())
        assertEquals(base.zone, calendar.zone)
    }

    @Test
    fun `an override shifts the calendar clock and leaves the base clock alone`() {
        val calendar = CalendarClockModule.provideCalendarClock(base)
        CalendarClockOverride.offset = Duration.ofDays(31)

        assertEquals(Instant.parse("2026-12-31T10:15:00Z"), calendar.instant())
        assertEquals(Instant.parse("2026-11-30T10:15:00Z"), base.instant())
    }

    @Test
    fun `the override is read on every call, not captured when the clock is built`() {
        val calendar = CalendarClockModule.provideCalendarClock(base)
        assertEquals(LocalDate.of(2026, 11, 30), LocalDate.now(calendar))

        CalendarClockOverride.offset = Duration.ofDays(1)
        assertEquals(LocalDate.of(2026, 12, 1), LocalDate.now(calendar))

        CalendarClockOverride.offset = Duration.ofDays(-365)
        assertEquals(LocalDate.of(2025, 11, 30), LocalDate.now(calendar))

        CalendarClockOverride.offset = Duration.ZERO
        assertEquals(LocalDate.of(2026, 11, 30), LocalDate.now(calendar))
    }

    @Test
    fun `a zoned view keeps following the override`() {
        val jerusalem = ZoneId.of("Asia/Jerusalem")
        val zoned = CalendarClockModule.provideCalendarClock(base).withZone(jerusalem)
        assertEquals(jerusalem, zoned.zone)

        // 23:15 UTC on 30 November is 01:15 on 1 December in Jerusalem.
        CalendarClockOverride.offset = Duration.ofHours(13)
        assertEquals(LocalDate.of(2026, 12, 1), LocalDate.now(zoned))
    }
}
