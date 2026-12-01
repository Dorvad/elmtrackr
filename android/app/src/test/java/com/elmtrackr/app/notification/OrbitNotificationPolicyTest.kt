package com.elmtrackr.app.notification

import com.elmtrackr.app.notification.OrbitNotificationPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The one Orbit notification of the year: whether the worker posts it when its
 * evening comes, and which evening that is.
 */
class OrbitNotificationPolicyTest {

    // ── Whether ───────────────────────────────────────────────────────────────

    @Test
    fun `it is posted when it applies, no shift is running and the app may post`() {
        assertEquals(
            Decision.POST,
            OrbitNotificationPolicy.decide(notificationApplies = true, shiftRunning = false, permissionGranted = true),
        )
    }

    /** Every combination: posting needs all three, and nothing else produces it. */
    @Test
    fun `each condition on its own stops it`() {
        for (applies in listOf(true, false)) {
            for (running in listOf(true, false)) {
                for (permitted in listOf(true, false)) {
                    val expected = if (applies && !running && permitted) Decision.POST else Decision.SKIP
                    assertEquals(
                        "applies=$applies running=$running permitted=$permitted",
                        expected,
                        OrbitNotificationPolicy.decide(applies, running, permitted),
                    )
                }
            }
        }
    }

    // ── When ──────────────────────────────────────────────────────────────────

    private val jerusalem = ZoneId.of("Asia/Jerusalem")

    private fun at(text: String, zone: ZoneId = jerusalem): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    @Test
    fun `it is due three days later at seven in the evening, local time`() {
        assertEquals(at("2026-12-18T19:00"), OrbitNotificationPolicy.sendAt(at("2026-12-15T10:30")))
    }

    /** By calendar day: an early riser and a night owl who update the same day hear the same evening. */
    @Test
    fun `the hour of the launch does not move the evening`() {
        val evening = at("2026-12-18T19:00")
        for (launch in listOf("2026-12-15T00:00", "2026-12-15T07:00", "2026-12-15T19:00", "2026-12-15T23:59")) {
            assertEquals("launched at $launch", evening, OrbitNotificationPolicy.sendAt(at(launch)))
        }
    }

    @Test
    fun `the evening is in the phone's zone, whichever that is`() {
        for (zone in listOf("Asia/Jerusalem", "America/New_York", "Asia/Tokyo", "UTC").map(ZoneId::of)) {
            val due = OrbitNotificationPolicy.sendAt(at("2026-12-15T10:30", zone))
            assertEquals(zone, due.zone)
            assertEquals(LocalDate.of(2026, 12, 18), due.toLocalDate())
            assertEquals(OrbitNotificationPolicy.EVENING, due.toLocalTime())
        }
    }

    @Test
    fun `a launch at the end of December is due in January`() {
        assertEquals(at("2027-01-02T19:00"), OrbitNotificationPolicy.sendAt(at("2026-12-30T08:00")))
    }

    @Test
    fun `the wait is the time until that evening, and never less than two days`() {
        assertEquals(
            Duration.ofDays(3).plusHours(8).plusMinutes(30),
            OrbitNotificationPolicy.delayFrom(at("2026-12-15T10:30")),
        )
        // The latest launch of a day is the shortest wait there is.
        val shortest = OrbitNotificationPolicy.delayFrom(at("2026-12-15T23:59"))
        assertEquals(Duration.ofDays(2).plusHours(19).plusMinutes(1), shortest)
        assertTrue(shortest > Duration.ofDays(2))
    }

    /** Clocks go forward in Israel on 26 March 2027; the wait is counted in real hours. */
    @Test
    fun `a clock change in between shortens the wait and not the evening`() {
        val launch = at("2027-03-25T19:00")
        assertEquals(at("2027-03-28T19:00"), OrbitNotificationPolicy.sendAt(launch))
        assertEquals(Duration.ofHours(71), OrbitNotificationPolicy.delayFrom(launch))
    }
}
