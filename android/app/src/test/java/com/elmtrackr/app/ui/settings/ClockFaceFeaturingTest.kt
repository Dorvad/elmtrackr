package com.elmtrackr.app.ui.settings

import com.elmtrackr.app.domain.seasonal.SeasonalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** When the store and the dashboard put the Holiday pack forward. */
class ClockFaceFeaturingTest {

    private val everythingButHoliday = ClockFaceGroup.entries.toSet() - ClockFaceGroup.HOLIDAY

    @Test
    fun `the holiday season is December on the calendar`() {
        assertFalse(ClockFaceFeaturing.isHolidaySeason(LocalDate.of(2026, 11, 30)))
        assertTrue(ClockFaceFeaturing.isHolidaySeason(LocalDate.of(2026, 12, 1)))
        assertTrue(ClockFaceFeaturing.isHolidaySeason(LocalDate.of(2026, 12, 31)))
        assertFalse(ClockFaceFeaturing.isHolidaySeason(LocalDate.of(2027, 1, 1)))
        assertTrue(ClockFaceFeaturing.isHolidaySeason(LocalDate.of(2027, 12, 15)))
    }

    /**
     * The seasonal kill switch hides the decor. The pack is catalogue content and
     * is featured on the date alone, which is why this rule does not take the
     * switch at all — and why it is checked against the theme with the switch off.
     */
    @Test
    fun `the pack is still in season when the seasonal touches are switched off in the build`() {
        val december = LocalDate.of(2026, 12, 10)
        assertNull(SeasonalTheme.seasonInProgress(december, enabledByBuild = false))
        assertTrue(ClockFaceFeaturing.isHolidaySeason(december))
    }

    @Test
    fun `the holiday pack is featured in season until it has been added`() {
        assertEquals(
            ClockFaceGroup.HOLIDAY,
            ClockFaceFeaturing.featuredPack(holidaySeason = true, availablePacks = everythingButHoliday),
        )
        assertEquals(
            ClockFaceGroup.HOLIDAY,
            ClockFaceFeaturing.featuredPack(holidaySeason = true, availablePacks = ClockFaceGroup.bundled.toSet()),
        )
    }

    @Test
    fun `nothing is featured once the pack is the user's`() {
        assertNull(
            ClockFaceFeaturing.featuredPack(holidaySeason = true, availablePacks = ClockFaceGroup.entries.toSet()),
        )
    }

    @Test
    fun `nothing is featured outside the season`() {
        assertNull(ClockFaceFeaturing.featuredPack(holidaySeason = false, availablePacks = everythingButHoliday))
    }
}
