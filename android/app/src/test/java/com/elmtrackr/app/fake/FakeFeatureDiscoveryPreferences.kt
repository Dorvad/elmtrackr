package com.elmtrackr.app.fake

import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.data.local.preferences.FeatureDiscoveryPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeFeatureDiscoveryPreferences(
    initial: AppPreferenceValues = AppPreferenceValues(),
) : FeatureDiscoveryPreferences {

    private val state = MutableStateFlow(initial)

    override val preferences: Flow<AppPreferenceValues> = state.asStateFlow()

    val paidProjectsDiscoveryDismissed: Boolean
        get() = state.value.paidProjectsDiscoveryDismissed

    override suspend fun setPaidProjectsDiscoveryDismissed(dismissed: Boolean) {
        state.value = state.value.copy(paidProjectsDiscoveryDismissed = dismissed)
    }

    val projectsGuideSeen: Boolean
        get() = state.value.projectsGuideSeen

    override suspend fun setProjectsGuideSeen(seen: Boolean) {
        state.value = state.value.copy(projectsGuideSeen = seen)
    }

    val seasonalRowSeen: Boolean
        get() = state.value.seasonalRowSeen

    override suspend fun setSeasonalRowSeen(seen: Boolean) {
        state.value = state.value.copy(seasonalRowSeen = seen)
    }

    val refundReminderDismissedMonth: String?
        get() = state.value.refundReminderDismissedMonth

    override suspend fun setRefundReminderDismissedMonth(month: String) {
        state.value = state.value.copy(refundReminderDismissedMonth = month)
    }

    val holidayPackPromoDismissedYear: String?
        get() = state.value.holidayPackPromoDismissedYear

    override suspend fun setHolidayPackPromoDismissedYear(year: String) {
        state.value = state.value.copy(holidayPackPromoDismissedYear = year)
    }

    val whatsNewSeenRelease: String?
        get() = state.value.whatsNewSeenRelease

    /** How often the release was recorded: once is the contract, and a loop would show here. */
    var whatsNewSeenWrites = 0
        private set

    override suspend fun setWhatsNewSeenRelease(release: String) {
        whatsNewSeenWrites++
        state.value = state.value.copy(whatsNewSeenRelease = release)
    }
}
