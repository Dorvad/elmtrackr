package com.elmtrackr.app.data.clockfaces

import com.elmtrackr.app.billing.ClockFacePackEntitlements
import com.elmtrackr.app.data.local.preferences.ClockFacePreferences
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.monitoring.CrashReporting
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.ClockFacePacks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** What became of a request to add a clock face pack. */
enum class ClockFacePackInstallResult {
    /** The pack is on this device now — or already was, which is the same answer. */
    INSTALLED,

    /** The user may not add this pack: it is for sale and they have not bought it. */
    NOT_ENTITLED,

    /** The preference could not be written. Nothing changed; asking again is safe. */
    FAILED,
}

/**
 * Adds and removes clock face packs. The one path every surface takes.
 *
 * This was the body of two `SettingsViewModel` functions while the store was the
 * only place a pack could be added. The Holiday pack can also be added from the
 * dashboard and from the "What's new" sequence, and three copies of "check the
 * entitlement, write the installed set, retract the removed record" would have been
 * three places for the fourth step to be forgotten.
 *
 * Adding never changes the selected face, here or anywhere: the user gained four
 * faces and choosing one for them would undo the choice they came to make.
 */
@Singleton
class ClockFacePackInstaller @Inject constructor(
    private val entitlements: ClockFacePackEntitlements,
    private val preferences: ClockFacePreferences,
) {

    /**
     * The packs stored as installed on this device.
     *
     * The *stored* set, not the available one: bundled packs and the pack holding
     * the selected face are always available as well, and adding those needs the
     * selection — see [ClockFacePacks.available].
     */
    val storedPacks: Flow<Set<ClockFaceGroup>> = preferences.preferences
        .map { ClockFacePacks.resolve(it.installedClockFacePacks) }
        .distinctUntilChanged()

    /**
     * Whether any pack still requires a purchase from this user.
     *
     * For surfaces that offer a free pack and need to know whether calling it
     * "Free" is informative or misleading: where nothing is for sale, the word
     * suggests the other packs cost money.
     */
    suspend fun sellsPacks(): Boolean = entitlements.anyPackRequiresPurchase()

    /**
     * Adds [pack], if the user is entitled to it.
     *
     * The entitlement check is here rather than in any screen so a paid pack cannot
     * be added by a caller that forgot to ask. A free pack
     * ([ClockFaceGroup.isFree]) is entitled in every billing mode.
     */
    suspend fun install(pack: ClockFaceGroup): ClockFacePackInstallResult {
        return try {
            if (!entitlements.isEntitled(pack)) return ClockFacePackInstallResult.NOT_ENTITLED
            val prefs = preferences.preferences.first()
            val stored = ClockFacePacks.resolve(prefs.installedClockFacePacks)
            preferences.setInstalledClockFacePacks((stored + pack).map { it.name }.toSet())
            // Adding a pack retracts the decision to remove it. Leaving the record
            // behind would be harmless today and wrong the moment the user removes
            // it again from a different screen: the record has to describe the last
            // thing they did, not every thing they have ever done.
            val removed = ClockFacePacks.resolve(prefs.removedClockFacePacks)
            if (pack in removed) {
                preferences.setRemovedClockFacePacks(
                    (removed - pack).mapTo(mutableSetOf()) { it.name },
                )
            }
            ClockFacePackInstallResult.INSTALLED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A preference write that failed. Reported, and answered rather than
            // thrown: the callers are a button on the dashboard and a card in a
            // dialog, and each has something better to do with "it did not work"
            // than crash the screen it is on.
            CrashReporting.report(e)
            ClockFacePackInstallResult.FAILED
        }
    }

    /**
     * Removes [pack].
     *
     * @return the face the selection has to move to, when the removed pack held
     *   [selected] — the caller owns the unsaved selection and moves it. Null when
     *   the selection can stay where it is, and for a bundled pack, which cannot
     *   be removed and is left alone.
     */
    suspend fun remove(pack: ClockFaceGroup, selected: ClockStyle): ClockStyle? {
        if (pack.isBundled) return null
        val prefs = preferences.preferences.first()
        val stored = ClockFacePacks.resolve(prefs.installedClockFacePacks)
        preferences.setInstalledClockFacePacks((stored - pack).map { it.name }.toSet())
        // Recorded, because a pack the user owns is otherwise put back the next
        // time ownership and installation are reconciled. Absence alone cannot
        // say whether they removed it or never had it.
        val removed = ClockFacePacks.resolve(prefs.removedClockFacePacks)
        preferences.setRemovedClockFacePacks(
            (removed + pack).mapTo(mutableSetOf()) { it.name },
        )
        return ClockFacePacks.fallbackAfterRemoving(pack, selected)
    }
}
