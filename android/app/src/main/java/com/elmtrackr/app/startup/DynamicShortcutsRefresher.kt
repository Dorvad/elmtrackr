package com.elmtrackr.app.startup

import com.elmtrackr.app.domain.CurrentUserProvider
import com.elmtrackr.app.domain.repository.ShiftsRepository
import com.elmtrackr.app.di.ApplicationScope
import com.elmtrackr.app.sideeffects.ActiveShiftSideEffectsCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DynamicShortcutsRefresher @Inject constructor(
    private val currentUserProvider: CurrentUserProvider,
    private val shiftsRepository: ShiftsRepository,
    private val activeShiftSideEffects: ActiveShiftSideEffectsCoordinator,
    private val orbitSystemEntryPoints: OrbitSystemEntryPoints,
    @ApplicationScope private val applicationScope: CoroutineScope,
) {
    fun refresh() {
        applicationScope.launch {
            val userId = currentUserProvider.currentUserId()
            val activeShift = userId?.let { shiftsRepository.observeActiveShift(it).first() }
            activeShiftSideEffects.refreshShortcuts(activeShift != null)
            // The seasonal "Replay your year" shortcut, and the notification that goes
            // with the same season. After Clock Out, so a failure here cannot cost it.
            runCatching { orbitSystemEntryPoints.refresh() }
        }
    }
}
