package com.elmtrackr.app.ui.orbit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elmtrackr.app.data.local.preferences.OrbitPreferences
import com.elmtrackr.app.data.local.preferences.OrbitResume
import com.elmtrackr.app.data.orbit.OrbitFeatureFlag
import com.elmtrackr.app.data.orbit.OrbitRepository
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.domain.CurrentUserProvider
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.domain.repository.SettingsRepository
import com.elmtrackr.app.domain.time.WorkTimezone
import com.elmtrackr.app.navigation.AppRoute
import com.elmtrackr.app.navigation.OrbitDeepLink
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What the Orbit viewer is showing. */
sealed interface OrbitUiState {

    /**
     * The year is being worked out.
     *
     * A real state, not a formality: pricing a year of shifts runs off the main
     * thread and, on a phone, can take longer than a frame or several. The viewer
     * draws its own dark page while it waits so the dashboard does not show through
     * and then get replaced.
     */
    data object Loading : OrbitUiState

    /**
     * @property cards the cards this viewing shows, in order. It is `year.cards`
     *   narrowed to the ones this build can draw, so the progress bar never has a
     *   segment for a card that would come up blank.
     * @property hidePay whether the share image leaves the pay figure out. On every
     *   time card 11 comes up; never remembered.
     */
    data class Ready(
        val year: OrbitYear,
        val cards: List<OrbitCardId>,
        val index: Int,
        val hidePay: Boolean = true,
    ) : OrbitUiState {
        val card: OrbitCardId get() = cards[index]
        val isFirst: Boolean get() = index == 0
        val isLast: Boolean get() = index == cards.lastIndex
    }

    /**
     * There is nothing to show, or the user is done: the screen leaves.
     *
     * One state for both. A year with too few shifts, a year that was never
     * recorded, a build with Orbit switched off and a tap on the close button all
     * end the same way — back where the user came from, with no empty viewer in
     * between.
     */
    data object Closed : OrbitUiState
}

@HiltViewModel
class OrbitViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val currentUserProvider: CurrentUserProvider,
    private val settingsRepository: SettingsRepository,
    private val orbitRepository: OrbitRepository,
    private val orbitPreferences: OrbitPreferences,
    private val featureFlag: OrbitFeatureFlag,
    @CalendarClock private val calendarClock: Clock,
) : ViewModel() {

    private val requestedYear: String? = savedStateHandle[AppRoute.ORBIT_ARG_YEAR]
    private val requestedStart: Int =
        savedStateHandle.get<Int>(AppRoute.ORBIT_ARG_START) ?: AppRoute.ORBIT_NO_START

    private val _state = MutableStateFlow<OrbitUiState>(OrbitUiState.Loading)
    val state: StateFlow<OrbitUiState> = _state.asStateFlow()

    /** The work time zone, once known. "The same day" for resuming is a day there. */
    private var zone: ZoneId = ZoneId.systemDefault()
    private var loadJob: Job? = null

    init {
        load()
    }

    private fun load() {
        loadJob = viewModelScope.launch {
            _state.value = resolve()
        }
    }

    private suspend fun resolve(): OrbitUiState {
        if (!featureFlag.enabled) return OrbitUiState.Closed
        val userId = currentUserProvider.currentUserId() ?: return OrbitUiState.Closed
        val settings = settingsRepository.getSettings(userId) ?: return OrbitUiState.Closed
        zone = WorkTimezone.zoneFor(settings)
        val today = today()

        val year = when (requestedYear) {
            null, AppRoute.ORBIT_CURRENT_YEAR -> OrbitAvailability.seasonYear(today)
            // A route argument is text from outside: a year that is not a year closes
            // the viewer instead of reaching the repository.
            else -> requestedYear.toIntOrNull()?.takeIf { it in OrbitDeepLink.PLAUSIBLE_YEARS }
                ?: return OrbitUiState.Closed
        }
        val orbit = orbitRepository.year(userId, year) ?: return OrbitUiState.Closed
        val cards = orbit.cards.filter { it in ORBIT_DRAWN_CARDS }
        if (cards.isEmpty()) return OrbitUiState.Closed

        val stored = orbitPreferences.snapshot()
        val resumeIndex = stored.resume
            ?.takeIf { it.year == year && it.epochDay == today.toEpochDay() }
            ?.cardIndex
        val index = when {
            // A caller that names a card means it: the notification opens on card 1
            // even if the user stopped at card 6 this morning.
            requestedStart >= 0 -> requestedStart
            resumeIndex != null -> resumeIndex
            else -> 0
        }.coerceIn(0, cards.lastIndex)

        // What turns the dashboard's large card into the compact one. Once per year.
        if (year !in stored.openedYears) orbitPreferences.markOpened(year)

        return OrbitUiState.Ready(year = orbit, cards = cards, index = index)
    }

    fun next() = move { it.index + 1 }

    fun previous() = move { it.index - 1 }

    /** Back to the first card, from the last one's Replay button. */
    fun replay() = move { 0 }

    private fun move(target: (OrbitUiState.Ready) -> Int) {
        _state.update { current ->
            val ready = current as? OrbitUiState.Ready ?: return@update current
            val index = target(ready).coerceIn(0, ready.cards.lastIndex)
            if (index == ready.index) return@update ready
            ready.copy(
                index = index,
                // Arriving at the share card always starts with pay hidden, whatever
                // was chosen the last time it was on screen. Sharing a salary must be
                // something the user does on purpose, each time.
                hidePay = if (ready.cards[index] == OrbitCardId.PERSONA) true else ready.hidePay,
            )
        }
    }

    fun setHidePay(hide: Boolean) {
        _state.update { (it as? OrbitUiState.Ready)?.copy(hidePay = hide) ?: it }
    }

    /**
     * Leaves the viewer, remembering where.
     *
     * Midway through, the card is saved so that reopening today picks up there. On
     * the last card there is nothing left to pick up: the point is cleared and the
     * next opening starts from the top.
     */
    fun close() {
        val ready = _state.value as? OrbitUiState.Ready
        loadJob?.cancel()
        _state.value = OrbitUiState.Closed
        if (ready == null) return
        viewModelScope.launch {
            // The screen leaves as soon as it sees Closed, and takes this scope with
            // it. The write is a few bytes and has to outlive that.
            withContext(NonCancellable) {
                if (ready.isLast) {
                    orbitPreferences.clearResume()
                } else {
                    orbitPreferences.setResume(
                        OrbitResume(year = ready.year.year, cardIndex = ready.index, epochDay = today().toEpochDay()),
                    )
                }
            }
        }
    }

    private fun today(): LocalDate = LocalDate.now(calendarClock.withZone(zone))
}
