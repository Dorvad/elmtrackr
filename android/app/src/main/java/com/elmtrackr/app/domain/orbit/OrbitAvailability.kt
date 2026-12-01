package com.elmtrackr.app.domain.orbit

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

/**
 * What this device remembers about Orbit.
 *
 * Device-local and never synced, so it is passed in as plain values: whichever
 * store holds it, a value that could not be read arrives here as "not opened",
 * "not dismissed", "not notified" — the direction in which being wrong costs a
 * repeated card rather than a missing one.
 */
data class OrbitLocalState(
    /** Years the user has opened at least once. */
    val openedYears: Set<Int> = emptySet(),
    /** The year whose compact dashboard card was dismissed. */
    val dashboardDismissedYear: Int? = null,
    /** The year a notification was already sent for. */
    val notifiedYear: Int? = null,
)

/** What the dashboard's promo slot shows for Orbit. */
enum class OrbitDashboardState {
    NONE,

    /** The large card. Cannot be dismissed; opening Orbit is what retires it. */
    FIRST_APPEARANCE,

    /** One line, with replay and dismiss, for the rest of the season. */
    COMPACT,
}

/**
 * Where Orbit stands on a given day.
 *
 * [seasonYear] is always set: outside the season it is the most recent completed
 * year, which is the one the Reports archive leads with. Everything else is a
 * yes or no for one surface.
 */
data class OrbitAvailabilityResult(
    val seasonYear: Int,
    /** December and January. */
    val inSeason: Boolean,
    val edition: OrbitEdition,
    val dashboardState: OrbitDashboardState,
    /** Whether the one notification of the year may still be sent. */
    val notificationApplies: Boolean,
    /** Whether the "Replay your year" launcher shortcut should exist. */
    val shortcutApplies: Boolean,
    /** Whether the Reports tab lists Orbit years at all. */
    val archiveVisible: Boolean,
    /**
     * Whether [seasonYear] can be opened — by any route, including the deep link,
     * which stays open when the entry points are hidden.
     */
    val viewerAvailable: Boolean,
)

/**
 * Decides, from the date alone, what Orbit shows where.
 *
 * | Period | Year | Edition | Dashboard |
 * |---|---|---|---|
 * | December | this year | so far | first appearance, then compact |
 * | January | last year | final | first appearance, then compact |
 * | February – November | last year | final | nothing; archive only |
 *
 * Pure, and handed the date, so every row above is a test rather than something
 * to wait for.
 */
object OrbitAvailability {

    /**
     * @param today the date in the user's work time zone.
     * @param eligible whether [seasonYear]'s shifts reach the eligibility
     *   threshold. A user who is not eligible has no entry point of any kind.
     * @param enabled the build's kill switch. Off hides every entry point and
     *   the viewer with them.
     * @param entryPointsHidden true when the user has turned Insights off.
     *   Someone who switched insights off has said they do not want this kind of
     *   content pushed at them, so the dashboard card, the notification, the
     *   shortcut and the Reports section all stand down. The deep link still
     *   opens it: that is the user asking.
     */
    fun resolve(
        today: LocalDate,
        eligible: Boolean,
        state: OrbitLocalState,
        enabled: Boolean = true,
        entryPointsHidden: Boolean = false,
    ): OrbitAvailabilityResult {
        val seasonYear = seasonYear(today)
        val inSeason = inSeason(today)
        val available = enabled && eligible
        val promoted = available && inSeason && !entryPointsHidden
        val opened = seasonYear in state.openedYears

        return OrbitAvailabilityResult(
            seasonYear = seasonYear,
            inSeason = inSeason,
            edition = editionOf(seasonYear, today),
            dashboardState = when {
                !promoted -> OrbitDashboardState.NONE
                !opened -> OrbitDashboardState.FIRST_APPEARANCE
                state.dashboardDismissedYear == seasonYear -> OrbitDashboardState.NONE
                else -> OrbitDashboardState.COMPACT
            },
            // At most one a year, and only to someone who has not looked yet.
            notificationApplies = promoted && !opened && state.notifiedYear != seasonYear,
            shortcutApplies = promoted,
            archiveVisible = enabled && !entryPointsHidden,
            viewerAvailable = available,
        )
    }

    /** [resolve] for a moment in time, read as a date in [zone] — the work time zone. */
    fun resolve(
        now: Instant,
        zone: ZoneId,
        eligible: Boolean,
        state: OrbitLocalState,
        enabled: Boolean = true,
        entryPointsHidden: Boolean = false,
    ): OrbitAvailabilityResult =
        resolve(now.atZone(zone).toLocalDate(), eligible, state, enabled, entryPointsHidden)

    /**
     * The year Orbit is about on [today]: the current year through December, and
     * the year just ended from 1 January on.
     */
    fun seasonYear(today: LocalDate): Int =
        if (today.month == Month.DECEMBER) today.year else today.year - 1

    /** December and January: the two months the dashboard promotes Orbit. */
    fun inSeason(today: LocalDate): Boolean =
        today.month == Month.DECEMBER || today.month == Month.JANUARY

    /** "So far" until 31 December of [year] itself; "final" from 1 January. */
    fun editionOf(year: Int, today: LocalDate): OrbitEdition =
        if (today.year <= year) OrbitEdition.SO_FAR else OrbitEdition.FINAL

    /** The eligibility rule, for callers that have only a count. */
    fun isEligible(yearShiftCount: Int): Boolean =
        yearShiftCount >= OrbitThresholds.ELIGIBLE_MIN_SHIFTS
}
