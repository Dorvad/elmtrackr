package com.elmtrackr.app.ui.orbit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.data.orbit.OrbitRepository
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.domain.CurrentUserProvider
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitLocalState
import com.elmtrackr.app.domain.orbit.OrbitPersona
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.repository.SettingsRepository
import com.elmtrackr.app.domain.time.WorkTimezone
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * One year in the Reports archive.
 *
 * @property shiftCount known at once, from the cheap count.
 * @property persona null until the year's summary has arrived — and for good on a
 *   row past the detailed ones, which is never asked for one.
 * @property workedHours the same.
 */
data class OrbitArchiveYear(
    val year: Int,
    val edition: OrbitEdition,
    val shiftCount: Int,
    val persona: OrbitPersona? = null,
    val workedHours: Int? = null,
)

/**
 * The Orbit years Reports lists, newest first. Empty means no section at all.
 *
 * The first is the large card — this season's year, or the most recent one that has
 * an Orbit — and the rest are the compact rows under it.
 */
data class OrbitArchiveUiState(val years: List<OrbitArchiveYear> = emptyList()) {
    val lead: OrbitArchiveYear? get() = years.firstOrNull()
    val earlier: List<OrbitArchiveYear> get() = years.drop(1)
}

/**
 * Which years the Reports archive lists, and what it says about each.
 *
 * **Finding the years costs nothing; describing them is rationed.** A year belongs in
 * the archive when it had enough shifts, and [OrbitRepository.shiftCountsByYear]
 * answers that for every year at once from start times alone. What a row says beyond
 * its year — the persona, the hours — needs the year built, so that is asked for one
 * year at a time, newest first, and only for the first [DETAILED_YEARS]: as many as
 * the repository keeps. Asked for again on the next visit, those are answered from
 * its cache, which is keyed on the year's own data and so is never stale. A fourth
 * year would be priced on every visit and would push this season's year out of the
 * cache the dashboard relies on; an older row therefore shows its year and shift
 * count and plays just the same.
 */
@HiltViewModel
class OrbitReportsViewModel @Inject constructor(
    private val currentUserProvider: CurrentUserProvider,
    private val settingsRepository: SettingsRepository,
    private val orbitRepository: OrbitRepository,
    private val featureFlag: OrbitFeatureFlag,
    @CalendarClock private val calendarClock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(OrbitArchiveUiState())
    val state: StateFlow<OrbitArchiveUiState> = _state.asStateFlow()

    private var job: Job? = null

    /**
     * Reads the archive again. Called each time the Hours tab comes up: a shift
     * logged since the last visit can make a year eligible, and midnight on
     * 31 December turns "so far" into "final".
     *
     * What is on screen stays there until the new answer is ready, so a return to
     * the tab does not blink.
     */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val userId = currentUserProvider.currentUserId()
        val settings = userId?.let { settingsRepository.getSettings(it) }
        if (userId == null || settings == null) {
            _state.value = OrbitArchiveUiState()
            return
        }
        val today = LocalDate.now(calendarClock.withZone(WorkTimezone.zoneFor(settings)))
        // Eligibility is per year here, so it is not this call's to decide; what it
        // decides is whether the archive shows at all — the kill switch and the
        // Insights setting (decision D7) — and which year is the newest it may list.
        val availability = OrbitAvailability.resolve(
            today = today,
            eligible = false,
            state = OrbitLocalState(),
            enabled = featureFlag.enabled,
            entryPointsHidden = !settings.featuresInsights,
        )
        if (!availability.archiveVisible) {
            _state.value = OrbitArchiveUiState()
            return
        }

        val counts = orbitRepository.shiftCountsByYear(userId)
        var years = counts
            // Not the year in progress before its December: that Orbit has not opened.
            .filter { (year, count) -> year <= availability.seasonYear && OrbitAvailability.isEligible(count) }
            .keys
            .sortedDescending()
            .map { year ->
                OrbitArchiveYear(year, OrbitAvailability.editionOf(year, today), shiftCount = counts.getValue(year))
            }

        val detailed = years.take(DETAILED_YEARS).map { it.year }
        for (year in detailed) {
            val summary = orbitRepository.summary(userId, year)
            years = if (summary.eligible) {
                years.map { if (it.year == year) it.with(summary) else it }
            } else {
                // The count and the build disagree. The build is the one the viewer
                // would go by, and it would open nothing.
                years.filterNot { it.year == year }
            }
            // The large card is drawn with its persona or not yet at all; the rows
            // under it may fill in after.
            if (years.firstOrNull()?.persona != null) _state.value = OrbitArchiveUiState(years)
        }
        _state.value = OrbitArchiveUiState(years)
    }

    private fun OrbitArchiveYear.with(summary: OrbitSummary) = copy(
        edition = summary.edition,
        shiftCount = summary.shiftCount,
        persona = summary.persona,
        workedHours = summary.workedHours,
    )

    companion object {
        /** How many years, from the newest, are described in full. See the class comment. */
        const val DETAILED_YEARS = OrbitRepository.CACHED_YEARS
    }
}
