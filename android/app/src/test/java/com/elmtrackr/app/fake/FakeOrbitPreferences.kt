package com.elmtrackr.app.fake

import com.elmtrackr.app.data.local.preferences.OrbitPreferenceValues
import com.elmtrackr.app.data.local.preferences.OrbitPreferences
import com.elmtrackr.app.data.local.preferences.OrbitResume
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeOrbitPreferences(
    initial: OrbitPreferenceValues = OrbitPreferenceValues(),
) : OrbitPreferences {

    private val state = MutableStateFlow(initial)

    override val values: Flow<OrbitPreferenceValues> = state.asStateFlow()

    val current: OrbitPreferenceValues get() = state.value

    override suspend fun markOpened(year: Int) {
        state.value = state.value.copy(openedYears = state.value.openedYears + year)
    }

    override suspend fun setDashboardDismissedYear(year: Int) {
        state.value = state.value.copy(dashboardDismissedYear = year)
    }

    override suspend fun setNotifiedYear(year: Int) {
        state.value = state.value.copy(notifiedYear = year)
    }

    override suspend fun setResume(resume: OrbitResume) {
        state.value = state.value.copy(resume = resume)
    }

    override suspend fun clearResume() {
        state.value = state.value.copy(resume = null)
    }

    override suspend fun clear() {
        state.value = OrbitPreferenceValues()
    }
}
