package com.elmtrackr.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `elmtrackr://orbit` and `elmtrackr://orbit/2026`, and everything that looks like
 * them and is not.
 *
 * The link is text from outside the app — a notification, another app, a typed
 * `adb` command — and what it names becomes a route argument. So the cases that
 * matter are the refusals.
 */
class OrbitDeepLinkTest {

    @Test
    fun `the bare link means the season's year`() {
        assertEquals(OrbitDeepLink.Target(year = null), OrbitDeepLink.parse("elmtrackr://orbit"))
        assertEquals(OrbitDeepLink.Target(year = null), OrbitDeepLink.parse("elmtrackr://orbit/"))
        assertEquals("orbit/current", OrbitDeepLink.routeFor("elmtrackr://orbit", orbitEnabled = true))
    }

    @Test
    fun `a year in the path names that year`() {
        assertEquals(OrbitDeepLink.Target(year = 2026), OrbitDeepLink.parse("elmtrackr://orbit/2026"))
        assertEquals(OrbitDeepLink.Target(year = 2025), OrbitDeepLink.parse("elmtrackr://orbit/2025/"))
        assertEquals("orbit/2026", OrbitDeepLink.routeFor("elmtrackr://orbit/2026", orbitEnabled = true))
    }

    @Test
    fun `case and surrounding space do not matter`() {
        assertEquals(OrbitDeepLink.Target(year = 2026), OrbitDeepLink.parse("  ElmTrackr://Orbit/2026 "))
    }

    @Test
    fun `a start card is carried, and only when it is a small number`() {
        assertEquals(
            OrbitDeepLink.Target(year = 2026, startCard = 0),
            OrbitDeepLink.parse("elmtrackr://orbit/2026?start=0"),
        )
        assertEquals(
            OrbitDeepLink.Target(year = null, startCard = 3),
            OrbitDeepLink.parse("elmtrackr://orbit?source=notification&start=3"),
        )
        assertEquals("orbit/2026?start=0", OrbitDeepLink.routeFor("elmtrackr://orbit/2026?start=0", true))
        for (bad in listOf("start=", "start=-1", "start=abc", "start=1000", "start=1.5", "starts=2")) {
            assertNull("for '$bad'", OrbitDeepLink.parse("elmtrackr://orbit/2026?$bad")?.startCard)
        }
    }

    /** The notification and the launcher shortcut write links; the same parser reads them. */
    @Test
    fun `a link the app writes is read back as what was asked for`() {
        assertEquals("elmtrackr://orbit", OrbitDeepLink.uriFor())
        assertEquals("elmtrackr://orbit/2026?start=0", OrbitDeepLink.uriFor(2026, startCard = 0))

        val asked = listOf(
            OrbitDeepLink.Target(year = null),
            OrbitDeepLink.Target(year = 2026),
            OrbitDeepLink.Target(year = 2026, startCard = 0),
            OrbitDeepLink.Target(year = null, startCard = 4),
        )
        for (target in asked) {
            assertEquals(target, OrbitDeepLink.parse(OrbitDeepLink.uriFor(target.year, target.startCard)))
        }
    }

    @Test
    fun `a year that is not a plausible year is not an Orbit link`() {
        for (bad in listOf("26", "02026", "abcd", "20a6", "1999", "3000", "-2026", "2026x", "2026/extra", "٢٠٢٦")) {
            assertNull("for '$bad'", OrbitDeepLink.parse("elmtrackr://orbit/$bad"))
            assertFalse("for '$bad'", OrbitDeepLink.isOrbitDeepLink("elmtrackr://orbit/$bad"))
        }
    }

    @Test
    fun `other links are not Orbit links`() {
        for (other in listOf(
            null,
            "",
            "elmtrackr://projects",
            "elmtrackr://auth/callback",
            "elmtrackr://orbital",
            "elmtrackr://orbits/2026",
            "https://example.com/orbit/2026",
            "orbit/2026",
            OrbitDeepLink.REPORTS,
        )) {
            assertNull("for '$other'", OrbitDeepLink.parse(other))
            assertFalse("for '$other'", OrbitDeepLink.isOrbitDeepLink(other))
        }
    }

    @Test
    fun `nothing in a link can leave the route's shape`() {
        // A path or query that tried to smuggle route syntax is refused or dropped.
        assertNull(OrbitDeepLink.parse("elmtrackr://orbit/2026/../../main"))
        assertNull(OrbitDeepLink.parse("elmtrackr://orbit/{year}"))
        assertEquals("orbit/2026", OrbitDeepLink.routeFor("elmtrackr://orbit/2026?start={card}", true))
        assertEquals("orbit/2026", OrbitDeepLink.routeFor("elmtrackr://orbit/2026#fragment", true))
    }

    @Test
    fun `with Orbit switched off a link is still recognised and opens nothing`() {
        // Recognised, so it is taken off the queue and not left for another screen
        // to misread; opens nothing, because the feature is not in this build.
        assertTrue(OrbitDeepLink.isOrbitDeepLink("elmtrackr://orbit/2026"))
        assertNull(OrbitDeepLink.routeFor("elmtrackr://orbit/2026", orbitEnabled = false))
        assertNull(OrbitDeepLink.routeFor("elmtrackr://orbit", orbitEnabled = false))
    }

    @Test
    fun `the route builder matches what the links produce`() {
        assertEquals("orbit/current", AppRoute.orbit())
        assertEquals("orbit/2026", AppRoute.orbit(2026))
        assertEquals("orbit/2026?start=0", AppRoute.orbit(2026, startCard = 0))
        assertEquals("orbit/{year}?start={start}", AppRoute.ORBIT)
    }
}
