package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.orbit.OrbitDashboardState.COMPACT
import com.elmtrackr.app.domain.orbit.OrbitDashboardState.FIRST_APPEARANCE
import com.elmtrackr.app.domain.orbit.OrbitDashboardState.NONE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What Orbit shows where, on the six dates that matter.
 *
 * | Date | Season year | Edition |
 * |---|---|---|
 * | 30 Nov 2026 | 2025 | final — out of season |
 * | 1 Dec 2026 | 2026 | so far |
 * | 31 Dec 2026 | 2026 | so far |
 * | 1 Jan 2027 | 2026 | final |
 * | 31 Jan 2027 | 2026 | final |
 * | 1 Feb 2027 | 2026 | final — out of season |
 */
class OrbitAvailabilityTest {

    private val nov30 = LocalDate.of(2026, 11, 30)
    private val dec1 = LocalDate.of(2026, 12, 1)
    private val dec31 = LocalDate.of(2026, 12, 31)
    private val jan1 = LocalDate.of(2027, 1, 1)
    private val jan31 = LocalDate.of(2027, 1, 31)
    private val feb1 = LocalDate.of(2027, 2, 1)

    private val fresh = OrbitLocalState()
    private val opened = OrbitLocalState(openedYears = setOf(2026))
    private val dismissed = OrbitLocalState(openedYears = setOf(2026), dashboardDismissedYear = 2026)
    private val notified = OrbitLocalState(notifiedYear = 2026)

    private fun resolve(
        today: LocalDate,
        eligible: Boolean = true,
        state: OrbitLocalState = fresh,
        enabled: Boolean = true,
        hidden: Boolean = false,
    ) = OrbitAvailability.resolve(today, eligible, state, enabled, hidden)

    // ── Year and edition ──────────────────────────────────────────────────────

    @Test
    fun `the season year and edition follow the date`() {
        data class Row(val today: LocalDate, val year: Int, val inSeason: Boolean, val edition: OrbitEdition)

        val rows = listOf(
            Row(nov30, 2025, inSeason = false, edition = OrbitEdition.FINAL),
            Row(dec1, 2026, inSeason = true, edition = OrbitEdition.SO_FAR),
            Row(dec31, 2026, inSeason = true, edition = OrbitEdition.SO_FAR),
            Row(jan1, 2026, inSeason = true, edition = OrbitEdition.FINAL),
            Row(jan31, 2026, inSeason = true, edition = OrbitEdition.FINAL),
            Row(feb1, 2026, inSeason = false, edition = OrbitEdition.FINAL),
        )

        rows.forEach { row ->
            val result = resolve(row.today)
            assertEquals("season year on ${row.today}", row.year, result.seasonYear)
            assertEquals("in season on ${row.today}", row.inSeason, result.inSeason)
            assertEquals("edition on ${row.today}", row.edition, result.edition)
        }
    }

    // ── Dashboard ─────────────────────────────────────────────────────────────

    @Test
    fun `the dashboard card over dates, eligibility and what the device remembers`() {
        data class Row(
            val today: LocalDate,
            val eligible: Boolean,
            val state: OrbitLocalState,
            val expected: OrbitDashboardState,
        )

        val rows = listOf(
            // Out of season: nothing, whatever else is true.
            Row(nov30, true, fresh, NONE),
            Row(nov30, true, opened, NONE),
            Row(feb1, true, fresh, NONE),
            Row(feb1, true, opened, NONE),
            // In season, never opened: the large card, which cannot be dismissed.
            Row(dec1, true, fresh, FIRST_APPEARANCE),
            Row(dec31, true, fresh, FIRST_APPEARANCE),
            Row(jan1, true, fresh, FIRST_APPEARANCE),
            Row(jan31, true, fresh, FIRST_APPEARANCE),
            // Opened once: the one-line replay card for the rest of the season.
            Row(dec1, true, opened, COMPACT),
            Row(dec31, true, opened, COMPACT),
            Row(jan1, true, opened, COMPACT),
            Row(jan31, true, opened, COMPACT),
            // Dismissed: gone for that year.
            Row(dec1, true, dismissed, NONE),
            Row(jan31, true, dismissed, NONE),
            // Not eligible: no entry point on any date.
            Row(dec1, false, fresh, NONE),
            Row(dec31, false, opened, NONE),
            Row(jan1, false, fresh, NONE),
            Row(jan31, false, opened, NONE),
        )

        rows.forEach { row ->
            assertEquals(
                "dashboard on ${row.today}, eligible=${row.eligible}, ${row.state}",
                row.expected,
                resolve(row.today, row.eligible, row.state).dashboardState,
            )
        }
    }

    @Test
    fun `a dismissal alone does not hide the first appearance`() {
        // The large card has no dismiss button, so a dismissed year that was never
        // opened can only be a stale or corrupt value. Showing the card is the
        // safe reading of it.
        val odd = OrbitLocalState(dashboardDismissedYear = 2026)

        assertEquals(FIRST_APPEARANCE, resolve(dec1, state = odd).dashboardState)
    }

    @Test
    fun `last year's memory does not carry into this year's season`() {
        val lastYear = OrbitLocalState(openedYears = setOf(2025), dashboardDismissedYear = 2025, notifiedYear = 2025)

        val result = resolve(dec1, state = lastYear)

        assertEquals(FIRST_APPEARANCE, result.dashboardState)
        assertTrue(result.notificationApplies)
    }

    // ── Notification and shortcut ─────────────────────────────────────────────

    @Test
    fun `the notification is for someone in season who has neither opened nor been told`() {
        data class Row(val today: LocalDate, val eligible: Boolean, val state: OrbitLocalState, val expected: Boolean)

        val rows = listOf(
            Row(nov30, true, fresh, false),
            Row(dec1, true, fresh, true),
            Row(dec31, true, fresh, true),
            Row(jan1, true, fresh, true),
            Row(jan31, true, fresh, true),
            Row(feb1, true, fresh, false),
            Row(dec1, true, opened, false),
            Row(dec1, true, notified, false),
            Row(jan31, true, notified, false),
            Row(dec1, false, fresh, false),
        )

        rows.forEach { row ->
            assertEquals(
                "notification on ${row.today}, eligible=${row.eligible}, ${row.state}",
                row.expected,
                resolve(row.today, row.eligible, row.state).notificationApplies,
            )
        }
    }

    @Test
    fun `the shortcut exists through the season and is gone on 1 February`() {
        assertFalse(resolve(nov30).shortcutApplies)
        assertTrue(resolve(dec1).shortcutApplies)
        assertTrue(resolve(jan31, state = dismissed).shortcutApplies)
        assertFalse(resolve(feb1).shortcutApplies)
        assertFalse(resolve(dec1, eligible = false).shortcutApplies)
    }

    // ── Kill switch and Insights ──────────────────────────────────────────────

    @Test
    fun `the kill switch hides everything on every date`() {
        listOf(nov30, dec1, dec31, jan1, jan31, feb1).forEach { today ->
            val result = resolve(today, state = opened, enabled = false)

            assertEquals("dashboard on $today", NONE, result.dashboardState)
            assertFalse("notification on $today", result.notificationApplies)
            assertFalse("shortcut on $today", result.shortcutApplies)
            assertFalse("archive on $today", result.archiveVisible)
            assertFalse("viewer on $today", result.viewerAvailable)
        }
    }

    @Test
    fun `with Insights off the entry points stand down but the deep link still opens`() {
        val result = resolve(dec1, hidden = true)

        assertEquals(NONE, result.dashboardState)
        assertFalse(result.notificationApplies)
        assertFalse(result.shortcutApplies)
        assertFalse(result.archiveVisible)
        assertTrue("the user asking for it is not the app pushing it", result.viewerAvailable)
    }

    @Test
    fun `the archive stays on the Reports tab all year`() {
        listOf(nov30, dec1, jan31, feb1).forEach { today ->
            assertTrue("archive on $today", resolve(today).archiveVisible)
        }
    }

    @Test
    fun `an ineligible year cannot be opened by any route`() {
        assertFalse(resolve(dec1, eligible = false).viewerAvailable)
        assertTrue(resolve(feb1).viewerAvailable)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    @Test
    fun `the date is read in the work time zone`() {
        // 22:30 UTC on 30 November is already 00:30 on 1 December in Jerusalem.
        val now = Instant.parse("2026-11-30T22:30:00Z")

        val jerusalem = OrbitAvailability.resolve(now, ZoneId.of("Asia/Jerusalem"), eligible = true, state = fresh)
        val utc = OrbitAvailability.resolve(now, ZoneId.of("UTC"), eligible = true, state = fresh)

        assertEquals(2026, jerusalem.seasonYear)
        assertEquals(FIRST_APPEARANCE, jerusalem.dashboardState)
        assertEquals(2025, utc.seasonYear)
        assertEquals(NONE, utc.dashboardState)
    }

    @Test
    fun `an archived year is always final`() {
        assertEquals(OrbitEdition.FINAL, OrbitAvailability.editionOf(2024, dec1))
        assertEquals(OrbitEdition.SO_FAR, OrbitAvailability.editionOf(2026, dec31))
        assertEquals(OrbitEdition.FINAL, OrbitAvailability.editionOf(2026, jan1))
    }

    @Test
    fun `ten shifts is the threshold`() {
        assertFalse(OrbitAvailability.isEligible(9))
        assertTrue(OrbitAvailability.isEligible(10))
    }
}
