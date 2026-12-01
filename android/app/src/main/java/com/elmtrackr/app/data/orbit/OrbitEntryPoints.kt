package com.elmtrackr.app.data.orbit

import com.elmtrackr.app.data.local.preferences.OrbitPreferenceValues
import com.elmtrackr.app.data.local.preferences.OrbitPreferences
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.domain.CurrentUserProvider
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitLocalState
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.repository.SettingsRepository
import com.elmtrackr.app.domain.repository.ShiftsRepository
import com.elmtrackr.app.domain.time.WorkTimezone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where this season's Orbit stands for the surfaces that lead to it.
 *
 * @property seasonYear the year those surfaces are about.
 * @property summary that year's size, or null when no surface could use it — see
 *   [OrbitEntryPoints] for when the year is priced at all.
 */
data class OrbitEntryPointState(
    val seasonYear: Int,
    val edition: OrbitEdition,
    val dashboardState: OrbitDashboardState,
    /** Whether the one notification of the year may still be sent. */
    val notificationApplies: Boolean,
    /** Whether the "Replay your year" launcher shortcut should exist. */
    val shortcutApplies: Boolean,
    /**
     * Whether Orbit can be put in front of this user at all: the year has enough
     * shifts and Insights is on. The season is not part of it — that is what the
     * three fields above add — so this is the question the "What's new" card asks,
     * which introduces Orbit whenever the update happens to be installed.
     *
     * Only as good as [summary]: false when the year was not priced.
     */
    val introducible: Boolean,
    val summary: OrbitSummary?,
)

/**
 * One answer for every way into Orbit that is not the viewer itself: the dashboard
 * card, the notification, the launcher shortcut and the "What's new" card.
 *
 * Each of those needs the same five facts — the build's kill switch, the Insights
 * setting, the date in the work time zone, whether the year has enough shifts, and
 * what this device remembers — and [OrbitAvailability] turns them into a decision.
 * Gathering them in four places would be four chances to gather them differently;
 * a dashboard card for a year whose notification thinks it is hidden is the kind of
 * disagreement that produces.
 *
 * **When the year is priced.** Eligibility comes from [OrbitRepository.summary],
 * which builds the year. That is only worth doing when a surface could show the
 * result, so it is skipped with the kill switch off, with Insights off and outside
 * December and January — the three cases in which every entry point is hidden
 * whatever the answer. The dashboard is the app's hot path and this is read from
 * it on every return.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OrbitEntryPoints @Inject constructor(
    private val currentUserProvider: CurrentUserProvider,
    private val settingsRepository: SettingsRepository,
    private val shiftsRepository: ShiftsRepository,
    private val orbitRepository: OrbitRepository,
    private val orbitPreferences: OrbitPreferences,
    private val featureFlag: OrbitFeatureFlag,
    @CalendarClock private val calendarClock: Clock,
) {

    /**
     * The state right now, for the callers that act once: the notification worker,
     * the shortcut refresh, the "What's new" sequence.
     *
     * Null when there is nothing to decide — nobody is signed in, the user has no
     * settings yet, or Orbit is switched off in the build.
     *
     * @param always price the year outside December and January too. "What's new"
     *   asks this way: its card opens the viewer, which does not wait for the season.
     *   With Insights off the year is still not priced — that card is hidden as well.
     */
    suspend fun current(always: Boolean = false): OrbitEntryPointState? {
        val userId = currentUserProvider.currentUserId() ?: return null
        val season = season(userId, always) ?: return null
        return resolve(season, orbitPreferences.snapshot())
    }

    /**
     * The state as it changes, for the dashboard.
     *
     * Re-read when the Insights setting or the work time zone changes, when a shift
     * starts or ends, and whenever [refresh] emits — the screen does that each time
     * it is resumed, which is how a date that changed in the background is noticed.
     * What this device remembers (opened, dismissed) is applied without pricing
     * anything again.
     *
     * Null while a shift is running. Orbit is hidden beside a running clock, and
     * the year is not priced for a card that will not be shown; ending the shift
     * re-reads it, which is also when a tenth shift makes the year eligible.
     */
    fun observe(userId: String, refresh: Flow<*>): Flow<OrbitEntryPointState?> =
        combine(
            settingsRepository.observeSettings(userId)
                .map { it?.featuresInsights to it?.timezone }
                .distinctUntilChanged(),
            shiftsRepository.observeActiveShift(userId).map { it != null }.distinctUntilChanged(),
            refresh,
        ) { _, shiftRunning, _ -> shiftRunning }
            .mapLatest { shiftRunning -> if (shiftRunning) null else season(userId, always = false) }
            .combine(orbitPreferences.values) { season, stored -> season?.let { resolve(it, stored) } }

    /** Whether a shift is on the clock right now. The notification waits for it to end. */
    suspend fun isShiftRunning(): Boolean {
        val userId = currentUserProvider.currentUserId() ?: return false
        return shiftsRepository.observeActiveShift(userId).first() != null
    }

    /** The × on the compact dashboard card. It stays dismissed for [year]. */
    suspend fun dismissDashboardCard(year: Int) = orbitPreferences.setDashboardDismissedYear(year)

    /** The notification for [year] went out. There is never a second. */
    suspend fun markNotified(year: Int) = orbitPreferences.setNotifiedYear(year)

    /** What does not depend on this device's memory: the date, the setting, the year's size. */
    private data class Season(val today: LocalDate, val hidden: Boolean, val summary: OrbitSummary?)

    private suspend fun season(userId: String, always: Boolean): Season? {
        if (!featureFlag.enabled) return null
        val settings = settingsRepository.getSettings(userId) ?: return null
        // The work zone's date, as the repository and the viewer read it: the season
        // turns over where the user's working calendar does.
        val today = LocalDate.now(calendarClock.withZone(WorkTimezone.zoneFor(settings)))
        // Decision D7: someone who switched insights off does not want this kind of
        // content put in front of them.
        val hidden = !settings.featuresInsights
        val wanted = !hidden && (always || OrbitAvailability.inSeason(today))
        val summary = if (wanted) orbitRepository.summary(userId, OrbitAvailability.seasonYear(today)) else null
        return Season(today, hidden, summary)
    }

    private fun resolve(season: Season, stored: OrbitPreferenceValues): OrbitEntryPointState {
        val availability = OrbitAvailability.resolve(
            today = season.today,
            eligible = season.summary?.eligible == true,
            state = OrbitLocalState(
                openedYears = stored.openedYears,
                dashboardDismissedYear = stored.dashboardDismissedYear,
                notifiedYear = stored.notifiedYear,
            ),
            enabled = true,
            entryPointsHidden = season.hidden,
        )
        return OrbitEntryPointState(
            seasonYear = availability.seasonYear,
            edition = availability.edition,
            dashboardState = availability.dashboardState,
            notificationApplies = availability.notificationApplies,
            shortcutApplies = availability.shortcutApplies,
            // What `resolve` calls "promoted", without the season.
            introducible = availability.viewerAvailable && availability.archiveVisible,
            summary = season.summary,
        )
    }
}
