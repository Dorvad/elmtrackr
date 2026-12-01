package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The caption says what the tree shows.
 *
 * Evergreen keeps the day's ornaments between shifts, and an ornament is hung for
 * each worked hour. So a clocked-out tree is "bare" only before the first hour; after
 * that it is decorated, and the caption must not contradict the picture under it.
 */
class EvergreenCaptionTest {

    @Test
    fun `a running shift is decorating, whatever the day holds`() {
        assertEquals(R.string.dashboard_clock_decorating, evergreenCaption(running = true, daySeconds = 0))
        assertEquals(R.string.dashboard_clock_decorating, evergreenCaption(running = true, daySeconds = 5 * 3600))
    }

    @Test
    fun `clocked out before the first ornament, the branches are bare`() {
        assertEquals(R.string.dashboard_clock_bare_branches, evergreenCaption(running = false, daySeconds = 0))
        assertEquals(R.string.dashboard_clock_bare_branches, evergreenCaption(running = false, daySeconds = 3599))
    }

    @Test
    fun `clocked out with ornaments on the tree, it does not call them bare`() {
        assertEquals(R.string.dashboard_clock_decorated_so_far, evergreenCaption(running = false, daySeconds = 3600))
        assertEquals(
            R.string.dashboard_clock_decorated_so_far,
            evergreenCaption(running = false, daySeconds = 5 * 3600 + 12 * 60),
        )
    }
}
