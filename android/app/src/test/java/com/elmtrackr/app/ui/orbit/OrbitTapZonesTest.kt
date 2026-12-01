package com.elmtrackr.app.ui.orbit

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Where a tap lands decides which way the viewer moves, and the two zones swap
 * sides with the reading direction.
 */
class OrbitTapZonesTest {

    private val width = 1000f

    @Test
    fun `left to right, the left 30 percent goes back and the rest goes on`() {
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(0f, width, rtl = false))
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(299f, width, rtl = false))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(300f, width, rtl = false))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(500f, width, rtl = false))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(1000f, width, rtl = false))
    }

    @Test
    fun `right to left, the zones swap sides`() {
        // The leading edge is the right one, so "back" is the right 30%.
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(1000f, width, rtl = true))
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(701f, width, rtl = true))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(700f, width, rtl = true))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(500f, width, rtl = true))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(0f, width, rtl = true))
    }

    @Test
    fun `the same physical tap means opposite things in the two directions`() {
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(100f, width, rtl = false))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(100f, width, rtl = true))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(900f, width, rtl = false))
        assertEquals(OrbitTapAction.PREVIOUS, orbitTapAction(900f, width, rtl = true))
    }

    @Test
    fun `the forward zone is the larger one in both directions`() {
        for (rtl in listOf(false, true)) {
            val forward = (0 until 1000).count { orbitTapAction(it + 0.5f, width, rtl) == OrbitTapAction.NEXT }
            assertEquals("rtl=$rtl", 700, forward)
        }
    }

    @Test
    fun `a screen that has not been measured yet goes forward, never back`() {
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(0f, 0f, rtl = false))
        assertEquals(OrbitTapAction.NEXT, orbitTapAction(0f, 0f, rtl = true))
    }
}
