package com.elmtrackr.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elmtrackr.app.data.local.preferences.FeatureDiscoveryPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Whether the "Seasonal touches" row on the Appearance screen still wears its "New"
 * badge.
 *
 * Its own small view model rather than two more fields on `SettingsViewModel`. The
 * badge is a one-time nudge, stored with the other one-time nudges behind
 * [FeatureDiscoveryPreferences]; the settings view model does not hold that store and
 * has no other use for it, and the switch the badge sits beside is a setting, which
 * it does own.
 */
@HiltViewModel
class SeasonalRowDiscoveryViewModel @Inject constructor(
    private val featureDiscoveryPreferences: FeatureDiscoveryPreferences,
) : ViewModel() {

    /**
     * Null until the stored value has been read. The screen must be able to tell
     * "not seen" from "not known yet": a badge that appears for a frame and then
     * goes away is worse than one that is a frame late.
     */
    val rowSeen: StateFlow<Boolean?> = featureDiscoveryPreferences.preferences
        .map<_, Boolean?> { it.seasonalRowSeen }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markRowSeen() {
        viewModelScope.launch { featureDiscoveryPreferences.setSeasonalRowSeen(true) }
    }
}
