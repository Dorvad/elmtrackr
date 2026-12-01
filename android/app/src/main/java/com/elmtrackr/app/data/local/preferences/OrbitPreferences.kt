package com.elmtrackr.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What this device remembers about the user's ElmTrackr Orbit: which years they have
 * opened, whether they dismissed the dashboard card, whether the one notification
 * went out, and where they stopped watching.
 *
 * Device-local on purpose, like [com.elmtrackr.app.review.ReviewPromptStore]: none of
 * it is user data. Whether *this phone* already showed a card is not something a
 * second phone should inherit, and nothing about Orbit syncs (see
 * `android/docs/supabase-contract.md` — Orbit adds no table, column or value to it).
 */
interface OrbitPreferences {
    val values: Flow<OrbitPreferenceValues>

    suspend fun snapshot(): OrbitPreferenceValues = values.first()

    /** The user opened [year]'s Orbit. Turns the first-appearance card into the compact one. */
    suspend fun markOpened(year: Int)

    /** The user dismissed the compact dashboard card for [year]. It stays dismissed for that year. */
    suspend fun setDashboardDismissedYear(year: Int)

    /** The "your Orbit is ready" notification was sent for [year]. At most one per year. */
    suspend fun setNotifiedYear(year: Int)

    /** Where the user closed the viewer, so reopening the same day resumes there. */
    suspend fun setResume(resume: OrbitResume)

    suspend fun clearResume()

    /** Forgets everything. Called when the account is signed out or deleted. */
    suspend fun clear()
}

data class OrbitPreferenceValues(
    /** Years the user has opened at least once. */
    val openedYears: Set<Int> = emptySet(),
    /** The year whose compact dashboard card was dismissed, if any. */
    val dashboardDismissedYear: Int? = null,
    /** The year a notification was sent for, if any. */
    val notifiedYear: Int? = null,
    val resume: OrbitResume? = null,
)

/**
 * Where a viewing was interrupted.
 *
 * @param epochDay the day it was interrupted, in the work time zone. The viewer
 *   resumes only on that same day; after that it starts from the first card.
 */
data class OrbitResume(val year: Int, val cardIndex: Int, val epochDay: Long)

/**
 * Turns whatever is on disk into values the dashboard can trust.
 *
 * Tolerant in the way `isRefundReminderDismissed` is, and for the same reason: these
 * values are read on the dashboard's hot path. A year that will not parse, a negative
 * card index or half of a resume point must degrade to "never opened", "not
 * dismissed", "start from card 1" — showing a card once too often is recoverable,
 * crashing the main screen is not. Everything is stored as text so that a value of
 * the wrong shape is something this function sees and discards, rather than a
 * `ClassCastException` thrown from inside the preferences read.
 */
internal fun parseOrbitPreferences(
    openedYears: Set<String>?,
    dashboardDismissedYear: String?,
    notifiedYear: String?,
    resumeYear: String?,
    resumeCardIndex: String?,
    resumeEpochDay: String?,
): OrbitPreferenceValues {
    val year = resumeYear.toYearOrNull()
    val cardIndex = resumeCardIndex?.trim()?.toIntOrNull()?.takeIf { it >= 0 }
    val epochDay = resumeEpochDay?.trim()?.toLongOrNull()
    return OrbitPreferenceValues(
        openedYears = openedYears.orEmpty().mapNotNull { it.toYearOrNull() }.toSet(),
        dashboardDismissedYear = dashboardDismissedYear.toYearOrNull(),
        notifiedYear = notifiedYear.toYearOrNull(),
        resume = if (year != null && cardIndex != null && epochDay != null) {
            OrbitResume(year, cardIndex, epochDay)
        } else {
            null
        },
    )
}

/** A calendar year the app could plausibly have data for; anything else is noise. */
private fun String?.toYearOrNull(): Int? =
    this?.trim()?.toIntOrNull()?.takeIf { it in PLAUSIBLE_YEARS }

private val PLAUSIBLE_YEARS = 2000..2999

private val Context.orbitDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "orbit",
    // Same reasoning as appPreferencesDataStore: none of this is user
    // data, so a corrupt file should reset rather than crash the app.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class DataStoreOrbitPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) : OrbitPreferences {

    override val values: Flow<OrbitPreferenceValues> =
        context.orbitDataStore.data
            // A read failure answers "nothing remembered" for this collection instead
            // of ending the dashboard's flow. Nothing is written back, so whatever is
            // on disk is still there for the next read.
            .catch { cause ->
                if (cause !is IOException) throw cause
                emit(emptyPreferences())
            }
            .map { prefs ->
                parseOrbitPreferences(
                    openedYears = prefs[KEY_OPENED_YEARS],
                    dashboardDismissedYear = prefs[KEY_DASHBOARD_DISMISSED_YEAR],
                    notifiedYear = prefs[KEY_NOTIFIED_YEAR],
                    resumeYear = prefs[KEY_RESUME_YEAR],
                    resumeCardIndex = prefs[KEY_RESUME_CARD_INDEX],
                    resumeEpochDay = prefs[KEY_RESUME_EPOCH_DAY],
                )
            }

    override suspend fun markOpened(year: Int) {
        context.orbitDataStore.edit { prefs ->
            prefs[KEY_OPENED_YEARS] = prefs[KEY_OPENED_YEARS].orEmpty() + year.toString()
        }
    }

    override suspend fun setDashboardDismissedYear(year: Int) {
        context.orbitDataStore.edit { it[KEY_DASHBOARD_DISMISSED_YEAR] = year.toString() }
    }

    override suspend fun setNotifiedYear(year: Int) {
        context.orbitDataStore.edit { it[KEY_NOTIFIED_YEAR] = year.toString() }
    }

    override suspend fun setResume(resume: OrbitResume) {
        context.orbitDataStore.edit { prefs ->
            prefs[KEY_RESUME_YEAR] = resume.year.toString()
            prefs[KEY_RESUME_CARD_INDEX] = resume.cardIndex.toString()
            prefs[KEY_RESUME_EPOCH_DAY] = resume.epochDay.toString()
        }
    }

    override suspend fun clearResume() {
        context.orbitDataStore.edit { prefs ->
            prefs.remove(KEY_RESUME_YEAR)
            prefs.remove(KEY_RESUME_CARD_INDEX)
            prefs.remove(KEY_RESUME_EPOCH_DAY)
        }
    }

    override suspend fun clear() {
        context.orbitDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_OPENED_YEARS = stringSetPreferencesKey("opened_years")
        val KEY_DASHBOARD_DISMISSED_YEAR = stringPreferencesKey("dashboard_dismissed_year")
        val KEY_NOTIFIED_YEAR = stringPreferencesKey("notified_year")
        val KEY_RESUME_YEAR = stringPreferencesKey("resume_year")
        val KEY_RESUME_CARD_INDEX = stringPreferencesKey("resume_card_index")
        val KEY_RESUME_EPOCH_DAY = stringPreferencesKey("resume_epoch_day")
    }
}
