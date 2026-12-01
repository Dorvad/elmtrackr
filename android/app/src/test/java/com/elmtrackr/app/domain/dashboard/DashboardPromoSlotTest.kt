package com.elmtrackr.app.domain.dashboard

import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class DashboardPromoSlotTest {

    private fun inputs(
        unresolvedRefundCount: Int = 0,
        isRefundWindow: Boolean = false,
        refundReminderDismissed: Boolean = false,
        hasNoShifts: Boolean = false,
        setupChecklistAvailable: Boolean = false,
        projectSummaryAvailable: Boolean = false,
        updateWizardVisible: Boolean = false,
        shiftRecapAvailable: Boolean = false,
        holidayPackPromoEligible: Boolean = false,
        orbitState: OrbitDashboardState = OrbitDashboardState.NONE,
        shiftRunning: Boolean = false,
        whatsNewVisible: Boolean = false,
    ) = DashboardPromoInputs(
        unresolvedRefundCount = unresolvedRefundCount,
        isRefundWindow = isRefundWindow,
        refundReminderDismissed = refundReminderDismissed,
        hasNoShifts = hasNoShifts,
        setupChecklistAvailable = setupChecklistAvailable,
        projectSummaryAvailable = projectSummaryAvailable,
        updateWizardVisible = updateWizardVisible,
        shiftRecapAvailable = shiftRecapAvailable,
        holidayPackPromoEligible = holidayPackPromoEligible,
        orbitState = orbitState,
        shiftRunning = shiftRunning,
        whatsNewVisible = whatsNewVisible,
    )

    @Test
    fun `nothing is shown when no nudge applies`() {
        assertNull(activeDashboardPromo(inputs()))
    }

    /**
     * The state this exists to prevent. Before the slot, all four rendered at
     * once, stacked above the month summary in identical cards.
     */
    @Test
    fun `only one nudge is shown when every condition is met at once`() {
        val all = inputs(
            unresolvedRefundCount = 3,
            isRefundWindow = true,
            hasNoShifts = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
        )

        assertEquals(DashboardPromo.REFUND_REMINDER, activeDashboardPromo(all))
        assertEquals(3, resolveDashboardPromos(all).size)
    }

    @Test
    fun `the ranking is refund, checklist, project summary`() {
        val all = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            hasNoShifts = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
        )

        assertEquals(
            listOf(
                DashboardPromo.REFUND_REMINDER,
                DashboardPromo.SETUP_CHECKLIST,
                DashboardPromo.PROJECT_SUMMARY,
            ),
            resolveDashboardPromos(all),
        )
    }

    /**
     * Both surfaces ask for the same thing — the checklist's first step *is*
     * "clock in once" — so a brand-new dashboard would otherwise carry the prompt
     * twice. The checklist is the richer of the two, so the card yields.
     */
    /**
     * A clock-out answered by nothing is the failure the recap exists to fix, so it
     * outranks even the time-bounded refund reminder — which is back as soon as the
     * recap is dismissed.
     */
    @Test
    fun `the clock-out recap outranks every nudge and yields only to the wizard`() {
        val everything = inputs(
            unresolvedRefundCount = 2,
            isRefundWindow = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            shiftRecapAvailable = true,
        )
        assertEquals(DashboardPromo.SHIFT_RECAP, activeDashboardPromo(everything))
        assertEquals(
            DashboardPromo.REFUND_REMINDER,
            activeDashboardPromo(everything.copy(shiftRecapAvailable = false)),
        )
        assertNull(activeDashboardPromo(everything.copy(updateWizardVisible = true)))
    }

    @Test
    fun `the welcome card yields to the checklist`() {
        val withChecklist = inputs(hasNoShifts = true, setupChecklistAvailable = true)
        assertEquals(DashboardPromo.SETUP_CHECKLIST, activeDashboardPromo(withChecklist))
        assertFalse(resolveDashboardPromos(withChecklist).contains(DashboardPromo.FIRST_RUN_WELCOME))

        val withoutChecklist = withChecklist.copy(setupChecklistAvailable = false)
        assertEquals(DashboardPromo.FIRST_RUN_WELCOME, activeDashboardPromo(withoutChecklist))
    }

    @Test
    fun `the refund reminder needs unresolved claims, the window and no dismissal`() {
        assertNull(activeDashboardPromo(inputs(unresolvedRefundCount = 2, isRefundWindow = false)))
        assertNull(activeDashboardPromo(inputs(unresolvedRefundCount = 0, isRefundWindow = true)))
        assertNull(
            activeDashboardPromo(
                inputs(unresolvedRefundCount = 2, isRefundWindow = true, refundReminderDismissed = true),
            ),
        )
        assertEquals(
            DashboardPromo.REFUND_REMINDER,
            activeDashboardPromo(inputs(unresolvedRefundCount = 2, isRefundWindow = true)),
        )
    }

    @Test
    fun `dismissing the refund reminder promotes the next nudge`() {
        val withRefund = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            setupChecklistAvailable = true,
        )
        assertEquals(DashboardPromo.REFUND_REMINDER, activeDashboardPromo(withRefund))

        val dismissed = withRefund.copy(refundReminderDismissed = true)
        assertEquals(DashboardPromo.SETUP_CHECKLIST, activeDashboardPromo(dismissed))
    }

    /**
     * The upgrade path that motivated this: a mid-setup user opening the app
     * after an update met a full-screen wizard over a dashboard that already
     * carried a welcome card and a six-step checklist.
     */
    @Test
    fun `nothing competes with the update wizard`() {
        val everything = inputs(
            unresolvedRefundCount = 5,
            isRefundWindow = true,
            hasNoShifts = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            updateWizardVisible = true,
        )

        assertTrue(resolveDashboardPromos(everything).isEmpty())
        assertNull(activeDashboardPromo(everything))
    }

    @Test
    fun `the welcome card disappears once a shift exists`() {
        assertEquals(DashboardPromo.FIRST_RUN_WELCOME, activeDashboardPromo(inputs(hasNoShifts = true)))
        assertNull(activeDashboardPromo(inputs(hasNoShifts = false)))
    }

    // ── Refund reminder dismissal ────────────────────────────────────────────

    private val august = YearMonth.of(2026, 8)

    @Test
    fun `a reminder never dismissed is not dismissed`() {
        assertFalse(isRefundReminderDismissed(null, august))
        assertFalse(isRefundReminderDismissed("", august))
        assertFalse(isRefundReminderDismissed("   ", august))
    }

    @Test
    fun `dismissing this month silences this month`() {
        assertTrue(isRefundReminderDismissed("2026-08", august))
    }

    /**
     * The point of storing a month rather than a flag: the reminder is recurring,
     * so last month's "not now" must not answer for this month's claims.
     */
    @Test
    fun `a dismissal does not carry into the next month`() {
        assertFalse(isRefundReminderDismissed("2026-07", august))
        assertFalse(isRefundReminderDismissed("2025-08", august))
    }

    /** A future value can only come from a clock change; it still is not this month. */
    @Test
    fun `a dismissal from a later month does not silence this one`() {
        assertFalse(isRefundReminderDismissed("2026-09", august))
    }

    /**
     * This runs on the dashboard's hot path, so an unreadable stored value has to
     * degrade to "show the nudge" rather than take the main screen down.
     */
    @Test
    fun `an unparseable stored value is treated as not dismissed`() {
        listOf("2026-13", "August", "2026", "2026-08-04").forEach { stored ->
            assertFalse(stored, isRefundReminderDismissed(stored, august))
        }
    }

    /** What YearMonth prints is what the comparison reads; no second format. */
    @Test
    fun `the stored form round-trips through YearMonth`() {
        assertTrue(isRefundReminderDismissed(august.toString(), august))
    }

    // ── Holiday pack ──────────────────────────────────────────────────────────

    @Test
    fun `the holiday pack is shown when nothing else is`() {
        assertEquals(
            DashboardPromo.HOLIDAY_PACK,
            activeDashboardPromo(inputs(holidayPackPromoEligible = true)),
        )
    }

    @Test
    fun `the holiday pack ranks last, behind every other nudge`() {
        val everything = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            shiftRecapAvailable = true,
            holidayPackPromoEligible = true,
        )

        assertEquals(
            listOf(
                DashboardPromo.SHIFT_RECAP,
                DashboardPromo.REFUND_REMINDER,
                DashboardPromo.SETUP_CHECKLIST,
                DashboardPromo.PROJECT_SUMMARY,
                DashboardPromo.HOLIDAY_PACK,
            ),
            resolveDashboardPromos(everything),
        )
    }

    @Test
    fun `each other nudge on its own outranks the holiday pack`() {
        val alone = listOf(
            inputs(shiftRecapAvailable = true, holidayPackPromoEligible = true) to DashboardPromo.SHIFT_RECAP,
            inputs(unresolvedRefundCount = 2, isRefundWindow = true, holidayPackPromoEligible = true) to
                DashboardPromo.REFUND_REMINDER,
            inputs(hasNoShifts = true, holidayPackPromoEligible = true) to DashboardPromo.FIRST_RUN_WELCOME,
            inputs(setupChecklistAvailable = true, holidayPackPromoEligible = true) to
                DashboardPromo.SETUP_CHECKLIST,
            inputs(projectSummaryAvailable = true, holidayPackPromoEligible = true) to
                DashboardPromo.PROJECT_SUMMARY,
        )
        for ((given, expected) in alone) {
            assertEquals(expected, activeDashboardPromo(given))
            assertEquals(DashboardPromo.HOLIDAY_PACK, resolveDashboardPromos(given).last())
        }
    }

    @Test
    fun `the holiday pack does not appear under the update wizard`() {
        assertNull(activeDashboardPromo(inputs(holidayPackPromoEligible = true, updateWizardVisible = true)))
    }

    @Test
    fun `the holiday pack is offered in season, when not installed and not dismissed`() {
        assertTrue(isHolidayPackPromoEligible(true, false, storedDismissedYear = null, currentYear = 2026))
    }

    @Test
    fun `each of its three conditions retires the holiday pack offer on its own`() {
        assertFalse(
            "out of season",
            isHolidayPackPromoEligible(false, false, storedDismissedYear = null, currentYear = 2026),
        )
        assertFalse(
            "already installed",
            isHolidayPackPromoEligible(true, true, storedDismissedYear = null, currentYear = 2026),
        )
        assertFalse(
            "dismissed this year",
            isHolidayPackPromoEligible(true, false, storedDismissedYear = "2026", currentYear = 2026),
        )
    }

    @Test
    fun `a dismissal lasts one December and the offer returns the next`() {
        assertTrue(isHolidayPackPromoDismissed("2026", 2026))
        assertFalse(isHolidayPackPromoDismissed("2026", 2027))
        assertTrue(isHolidayPackPromoEligible(true, false, storedDismissedYear = "2026", currentYear = 2027))
    }

    @Test
    fun `an unreadable dismissed year is treated as not dismissed`() {
        for (corrupt in listOf(null, "", "   ", "twenty", "2026-12", "20 26", "2026.0")) {
            assertFalse("for '$corrupt'", isHolidayPackPromoDismissed(corrupt, 2026))
        }
        // Padding is tolerated; it is still plainly the year.
        assertTrue(isHolidayPackPromoDismissed(" 2026 ", 2026))
    }

    // ── ElmTrackr Orbit ───────────────────────────────────────────────────────

    @Test
    fun `Orbit is shown when it has a card and nothing above it does`() {
        for (state in listOf(OrbitDashboardState.FIRST_APPEARANCE, OrbitDashboardState.COMPACT)) {
            assertEquals("for $state", DashboardPromo.ORBIT, activeDashboardPromo(inputs(orbitState = state)))
        }
        assertNull(activeDashboardPromo(inputs(orbitState = OrbitDashboardState.NONE)))
    }

    /** The whole ranking, with every nudge that can coexist asking at once. */
    @Test
    fun `the full ranking is recap, refund, Orbit, checklist, project summary, holiday pack`() {
        val everything = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            shiftRecapAvailable = true,
            holidayPackPromoEligible = true,
            orbitState = OrbitDashboardState.FIRST_APPEARANCE,
        )

        assertEquals(
            listOf(
                DashboardPromo.SHIFT_RECAP,
                DashboardPromo.REFUND_REMINDER,
                DashboardPromo.ORBIT,
                DashboardPromo.SETUP_CHECKLIST,
                DashboardPromo.PROJECT_SUMMARY,
                DashboardPromo.HOLIDAY_PACK,
            ),
            resolveDashboardPromos(everything),
        )
    }

    /** The welcome card and the checklist exclude each other, so it gets its own pass. */
    @Test
    fun `Orbit ranks above the welcome card`() {
        val both = inputs(hasNoShifts = true, orbitState = OrbitDashboardState.FIRST_APPEARANCE)
        assertEquals(
            listOf(DashboardPromo.ORBIT, DashboardPromo.FIRST_RUN_WELCOME),
            resolveDashboardPromos(both),
        )
    }

    @Test
    fun `the recap and the refund reminder each outrank Orbit`() {
        val orbit = OrbitDashboardState.COMPACT
        assertEquals(
            DashboardPromo.SHIFT_RECAP,
            activeDashboardPromo(inputs(shiftRecapAvailable = true, orbitState = orbit)),
        )
        assertEquals(
            DashboardPromo.REFUND_REMINDER,
            activeDashboardPromo(inputs(unresolvedRefundCount = 2, isRefundWindow = true, orbitState = orbit)),
        )
    }

    @Test
    fun `Orbit outranks the checklist, the project summary and the holiday pack`() {
        val orbit = OrbitDashboardState.FIRST_APPEARANCE
        val below = listOf(
            inputs(setupChecklistAvailable = true, orbitState = orbit),
            inputs(projectSummaryAvailable = true, orbitState = orbit),
            inputs(holidayPackPromoEligible = true, orbitState = orbit),
        )
        for (given in below) assertEquals(DashboardPromo.ORBIT, activeDashboardPromo(given))
    }

    /**
     * December for an eligible user who has not added the Holiday pack: both ask,
     * Orbit is shown, and the pack's turn comes when Orbit's compact card is dismissed.
     */
    @Test
    fun `the holiday pack waits behind Orbit and takes the slot once Orbit is gone`() {
        val both = inputs(holidayPackPromoEligible = true, orbitState = OrbitDashboardState.COMPACT)
        assertEquals(listOf(DashboardPromo.ORBIT, DashboardPromo.HOLIDAY_PACK), resolveDashboardPromos(both))

        val dismissed = both.copy(orbitState = OrbitDashboardState.NONE)
        assertEquals(DashboardPromo.HOLIDAY_PACK, activeDashboardPromo(dismissed))
    }

    @Test
    fun `Orbit is hidden while a shift is running, and back when it ends`() {
        val running = inputs(orbitState = OrbitDashboardState.FIRST_APPEARANCE, shiftRunning = true)
        assertNull(activeDashboardPromo(running))
        assertEquals(DashboardPromo.ORBIT, activeDashboardPromo(running.copy(shiftRunning = false)))
    }

    /** `shiftRunning` is Orbit's condition alone: it must not silence what ranks around it. */
    @Test
    fun `a running shift hides Orbit and nothing else`() {
        val running = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            orbitState = OrbitDashboardState.COMPACT,
            shiftRunning = true,
        )
        assertEquals(
            listOf(
                DashboardPromo.REFUND_REMINDER,
                DashboardPromo.SETUP_CHECKLIST,
                DashboardPromo.PROJECT_SUMMARY,
            ),
            resolveDashboardPromos(running),
        )
    }

    // ── "What's new" ──────────────────────────────────────────────────────────

    /** A dialog over the dashboard, like the update wizard, and handled exactly like it. */
    @Test
    fun `nothing competes with the What's new sequence`() {
        val everything = inputs(
            unresolvedRefundCount = 5,
            isRefundWindow = true,
            setupChecklistAvailable = true,
            projectSummaryAvailable = true,
            shiftRecapAvailable = true,
            holidayPackPromoEligible = true,
            orbitState = OrbitDashboardState.FIRST_APPEARANCE,
            whatsNewVisible = true,
        )

        assertTrue(resolveDashboardPromos(everything).isEmpty())
        assertNull(activeDashboardPromo(everything))
    }

    @Test
    fun `each nudge on its own is hidden under the What's new sequence`() {
        val alone = listOf(
            inputs(shiftRecapAvailable = true),
            inputs(unresolvedRefundCount = 2, isRefundWindow = true),
            inputs(orbitState = OrbitDashboardState.COMPACT),
            inputs(hasNoShifts = true),
            inputs(setupChecklistAvailable = true),
            inputs(projectSummaryAvailable = true),
            inputs(holidayPackPromoEligible = true),
        )
        for (given in alone) {
            assertTrue("shown without the sequence", resolveDashboardPromos(given).isNotEmpty())
            assertTrue(resolveDashboardPromos(given.copy(whatsNewVisible = true)).isEmpty())
        }
    }

    @Test
    fun `when the sequence closes the slot is as it would have been`() {
        val under = inputs(
            unresolvedRefundCount = 1,
            isRefundWindow = true,
            orbitState = OrbitDashboardState.FIRST_APPEARANCE,
            holidayPackPromoEligible = true,
            whatsNewVisible = true,
        )
        assertEquals(
            listOf(DashboardPromo.REFUND_REMINDER, DashboardPromo.ORBIT, DashboardPromo.HOLIDAY_PACK),
            resolveDashboardPromos(under.copy(whatsNewVisible = false)),
        )
    }

    @Test
    fun `Orbit does not appear under the update wizard`() {
        assertNull(
            activeDashboardPromo(
                inputs(orbitState = OrbitDashboardState.FIRST_APPEARANCE, updateWizardVisible = true),
            ),
        )
    }
}
