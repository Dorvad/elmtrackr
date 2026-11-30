package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.domain.model.ClockStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class SupportedClockStyleTest {

    @Test
    fun `CLASSIC maps to CLASSIC`() {
        assertEquals(SupportedClockStyle.CLASSIC, ClockStyle.CLASSIC.toSupportedOrDefault())
    }

    @Test
    fun `MINIMAL maps to MINIMAL`() {
        assertEquals(SupportedClockStyle.MINIMAL, ClockStyle.MINIMAL.toSupportedOrDefault())
    }

    @Test
    fun `AURORA maps to AURORA`() {
        assertEquals(SupportedClockStyle.AURORA, ClockStyle.AURORA.toSupportedOrDefault())
    }

    @Test
    fun `every persisted style maps to its native renderer`() {
        ClockStyle.entries.forEach { style ->
            assertEquals(
                "Expected a matching native renderer for $style",
                SupportedClockStyle.valueOf(style.name),
                style.toSupportedOrDefault(),
            )
        }
    }

    @Test
    fun `the v1_2 faces parse from their wire values`() {
        assertEquals(ClockStyle.METRO, ClockStyle.fromPersisted("metro"))
        assertEquals(ClockStyle.VINYL, ClockStyle.fromPersisted("vinyl"))
        assertEquals(ClockStyle.LUNA, ClockStyle.fromPersisted("luna"))
        assertEquals(ClockStyle.SUMMIT, ClockStyle.fromPersisted("summit"))
    }

    @Test
    fun `the payday faces parse from their wire values`() {
        assertEquals(ClockStyle.METER, ClockStyle.fromPersisted("meter"))
        assertEquals(ClockStyle.STACKS, ClockStyle.fromPersisted("stacks"))
        assertEquals(ClockStyle.JAR, ClockStyle.fromPersisted("jar"))
        assertEquals(ClockStyle.TICKER, ClockStyle.fromPersisted("ticker"))
    }

    @Test
    fun `the holiday faces parse from their wire values`() {
        assertEquals(ClockStyle.SNOWFALL, ClockStyle.fromPersisted("snowfall"))
        assertEquals(ClockStyle.LIGHTS, ClockStyle.fromPersisted("lights"))
        assertEquals(ClockStyle.EVERGREEN, ClockStyle.fromPersisted("evergreen"))
        assertEquals(ClockStyle.RIBBON, ClockStyle.fromPersisted("ribbon"))
    }

    @Test
    fun `the holiday faces are appended, so no stored ordinal moved`() {
        // Persisted values are names, not ordinals, but anything that ever indexed the
        // enum — a saved instance state, a test fixture — keeps meaning what it meant.
        assertEquals(
            listOf(ClockStyle.SNOWFALL, ClockStyle.LIGHTS, ClockStyle.EVERGREEN, ClockStyle.RIBBON),
            ClockStyle.entries.takeLast(4),
        )
        assertEquals(ClockStyle.SPARK, ClockStyle.entries[ClockStyle.entries.size - 5])
    }
}
