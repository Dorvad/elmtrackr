package com.elmtrackr.app.debug

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDate

/**
 * The arithmetic behind the debug date override. Lives in `testDebug` because the
 * code under test exists only in the debug source set.
 */
class DateOverrideTest {

    private val realToday = LocalDate.of(2026, 11, 30)

    @Test
    fun `no target means no offset`() {
        assertEquals(Duration.ZERO, DateOverride.offsetFor(realToday, null))
    }

    @Test
    fun `pinning today is no offset`() {
        assertEquals(Duration.ZERO, DateOverride.offsetFor(realToday, realToday))
    }

    @Test
    fun `the offset is whole days forward`() {
        assertEquals(Duration.ofDays(1), DateOverride.offsetFor(realToday, LocalDate.of(2026, 12, 1)))
        assertEquals(Duration.ofDays(31), DateOverride.offsetFor(realToday, LocalDate.of(2026, 12, 31)))
        assertEquals(Duration.ofDays(63), DateOverride.offsetFor(realToday, LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun `the offset can go back, for replaying an earlier year`() {
        assertEquals(Duration.ofDays(-365), DateOverride.offsetFor(realToday, LocalDate.of(2025, 11, 30)))
    }

    @Test
    fun `the presets are the six dates the season is tested against`() {
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 1),
            ),
            seasonBoundaries(2026),
        )
    }
}
