package com.elmtrackr.app.domain.dashboard

import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import java.time.YearMonth

/**
 * Which nudge, if any, the dashboard shows.
 *
 * Four promotional surfaces had been added independently — a first-run welcome
 * card, an end-of-month refund reminder, the setup checklist and the
 * post-project-shift summary — each gated only on its own condition. Nothing
 * arbitrated between them, so in the worst case all four stacked above the
 * month summary, all using the same card treatment and all competing with the
 * clock for attention.
 *
 * One slot, one occupant, decided here rather than by whichever `if` happened to
 * come first in the layout.
 */
enum class DashboardPromo {
    /** Recap of the hourly shift the user just clocked out of on this screen. */
    SHIFT_RECAP,

    /** Unresolved travel refunds, shown only in the last days of the month. */
    REFUND_REMINDER,

    /** ElmTrackr Orbit, the year in review: its large card, then its one-line replay. */
    ORBIT,

    /** Shown until the first shift exists. */
    FIRST_RUN_WELCOME,

    /** The guided getting-started checklist. */
    SETUP_CHECKLIST,

    /** Recap of the project shift that just ended. */
    PROJECT_SUMMARY,

    /** The free Holiday clock face pack, offered through December. */
    HOLIDAY_PACK,
}

data class DashboardPromoInputs(
    val unresolvedRefundCount: Int,
    val isRefundWindow: Boolean,
    val refundReminderDismissed: Boolean,
    val hasNoShifts: Boolean,
    val setupChecklistAvailable: Boolean,
    val projectSummaryAvailable: Boolean,
    /** The update wizard is a full-screen dialog; nothing should stack under it. */
    val updateWizardVisible: Boolean = false,
    /** The "What's new" sequence is a dialog over the dashboard; the same rule applies. */
    val whatsNewVisible: Boolean = false,
    val shiftRecapAvailable: Boolean = false,
    /**
     * Whether the Holiday-pack nudge has anything to say: see
     * [isHolidayPackPromoEligible]. Also true for the rest of the session in which
     * the pack was added from the nudge, so its confirmation has somewhere to show.
     */
    val holidayPackPromoEligible: Boolean = false,
    /**
     * What Orbit has for the dashboard today — `OrbitAvailabilityResult.dashboardState`.
     * The season, the user's eligibility, the Insights setting and the build's kill
     * switch are all decided there; here it is either something or nothing.
     */
    val orbitState: OrbitDashboardState = OrbitDashboardState.NONE,
    /** A shift is on the clock. Orbit stands down until it ends. */
    val shiftRunning: Boolean = false,
)

/**
 * Returns the eligible nudges in priority order. The dashboard renders the
 * first, if any.
 *
 * The ordering is by how time-bounded each one is, not by importance:
 *
 * 0. [DashboardPromo.SHIFT_RECAP] — not a nudge at all but the answer to the tap the
 *    user just made. It is dismissed with a tap and never returns, so anything it
 *    displaces is back a moment later; displacing *it* would leave a clock-out with
 *    no feedback.
 * 1. [DashboardPromo.REFUND_REMINDER] — only appears in a few days each month
 *    and expires on its own, so a later slot may never come round.
 * 2. [DashboardPromo.ORBIT] — below the two above because both of them expire within
 *    days and Orbit has two months; above everything below because those are for
 *    someone setting the app up, and Orbit needs a year of shifts. In practice the
 *    welcome card and the checklist never meet it. Never shown while a shift is
 *    running: the dashboard is then a clock, and a year in review can wait for it.
 * 3. [DashboardPromo.FIRST_RUN_WELCOME] — only meaningful before the first
 *    shift exists, which is a window of minutes for an engaged user. Suppressed
 *    entirely while the checklist is available, since they ask for the same tap.
 * 4. [DashboardPromo.SETUP_CHECKLIST] — persistent and dismissible; it can wait.
 * 5. [DashboardPromo.PROJECT_SUMMARY] — the shift it recaps is already saved and
 *    visible in the list, so this is the most redundant of the four.
 * 6. [DashboardPromo.HOLIDAY_PACK] — last, and by design. It is the only one here
 *    that sells nothing the user asked about: every slot above answers something
 *    they did or have to do, and this one is an offer. It has all of December to
 *    be seen, the store features the same pack, and the "What's new" sequence
 *    introduces it first; the dashboard is the fallback for someone who skipped
 *    that.
 *
 * The full list is returned rather than a single value so callers can express
 * "show the top one" while tests can assert the whole ranking.
 */
fun resolveDashboardPromos(inputs: DashboardPromoInputs): List<DashboardPromo> {
    if (inputs.updateWizardVisible || inputs.whatsNewVisible) return emptyList()

    return buildList {
        if (inputs.shiftRecapAvailable) add(DashboardPromo.SHIFT_RECAP)
        if (inputs.unresolvedRefundCount > 0 &&
            inputs.isRefundWindow &&
            !inputs.refundReminderDismissed
        ) {
            add(DashboardPromo.REFUND_REMINDER)
        }
        if (inputs.orbitState != OrbitDashboardState.NONE && !inputs.shiftRunning) {
            add(DashboardPromo.ORBIT)
        }
        // The welcome card yields to the checklist rather than outranking it. Both
        // carry the same "clock in once" call to action — the checklist's FIRST_SHIFT
        // step is the same tap — so a brand-new dashboard showing the card would
        // duplicate the prompt, and the checklist is the richer surface.
        //
        // Carried over from the first-run journey work, which expressed it as
        // `setupChecklist == null` at the call site. Encoded here instead so the
        // ranking stays in one tested place, and so the refund reminder keeps its
        // position above both.
        if (inputs.hasNoShifts && !inputs.setupChecklistAvailable) {
            add(DashboardPromo.FIRST_RUN_WELCOME)
        }
        if (inputs.setupChecklistAvailable) add(DashboardPromo.SETUP_CHECKLIST)
        if (inputs.projectSummaryAvailable) add(DashboardPromo.PROJECT_SUMMARY)
        if (inputs.holidayPackPromoEligible) add(DashboardPromo.HOLIDAY_PACK)
    }
}

/** The nudge to render, or null when the dashboard should show none. */
fun activeDashboardPromo(inputs: DashboardPromoInputs): DashboardPromo? =
    resolveDashboardPromos(inputs).firstOrNull()

/**
 * Whether the refund reminder counts as dismissed for [month].
 *
 * The dismissal is stored as the month it was made in, not as a flag. Refund
 * claims are settled per month, so "not now" means "not for this month" — a flag
 * would silence every future month too, which is what the previous in-memory
 * version effectively did each time the process survived.
 *
 * Parsing is tolerant for the same reason the clock-face history is: the stored
 * value is a device-local hint, and a value written by another version, or left
 * behind by a corrupted store, must degrade to "not dismissed" rather than throw
 * on the dashboard's hot path. Showing the nudge once too often is recoverable;
 * crashing the main screen is not.
 */
fun isRefundReminderDismissed(storedMonth: String?, month: YearMonth): Boolean {
    val stored = storedMonth?.trim().orEmpty()
    if (stored.isEmpty()) return false
    return runCatching { YearMonth.parse(stored) }.getOrNull() == month
}

/**
 * Whether the dashboard should offer the Holiday pack.
 *
 * Three conditions, each of which retires the nudge on its own: the calendar has
 * left December, the pack is on this device already, or the user said "not now"
 * this December.
 *
 * @param holidaySeason whether the calendar says December. The date only — the
 *   build's seasonal kill switch hides the decor, not the pack, which is ordinary
 *   catalogue content.
 * @param storedDismissedYear the raw stored value; see
 *   [isHolidayPackPromoDismissed].
 */
fun isHolidayPackPromoEligible(
    holidaySeason: Boolean,
    holidayPackInstalled: Boolean,
    storedDismissedYear: String?,
    currentYear: Int,
): Boolean =
    holidaySeason &&
        !holidayPackInstalled &&
        !isHolidayPackPromoDismissed(storedDismissedYear, currentYear)

/**
 * Whether the Holiday-pack nudge counts as dismissed for [year].
 *
 * Stored as the year it was dismissed in, so next December's offer returns on its
 * own. Tolerant for the reason [isRefundReminderDismissed] is: a value that will
 * not parse must degrade to "not dismissed", never throw on the dashboard's hot
 * path. Showing the nudge once too often is recoverable; crashing the main screen
 * is not.
 */
fun isHolidayPackPromoDismissed(storedYear: String?, year: Int): Boolean =
    storedYear?.trim()?.toIntOrNull() == year
