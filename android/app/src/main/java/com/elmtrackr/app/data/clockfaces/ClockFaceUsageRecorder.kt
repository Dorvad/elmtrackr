package com.elmtrackr.app.data.clockfaces

import com.elmtrackr.app.data.local.dao.ClockFaceUsageDao
import com.elmtrackr.app.data.local.dao.SettingsDao
import com.elmtrackr.app.data.local.entity.ClockFaceUsageEntity
import com.elmtrackr.app.data.local.mapper.normalizeLoggedClockStyle
import com.elmtrackr.app.monitoring.CrashReporting
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Notes which clock face is on the dashboard for a shift.
 *
 * Called from `LocalShiftsRepository`, the one place every punch passes through —
 * the dashboard, the widget, the watch, a launcher shortcut and the notification
 * action — so no path has to remember to do it.
 */
fun interface ClockFaceUsageRecorder {

    /** Records the user's current face against [shiftId], replacing any earlier record. */
    suspend fun record(userId: String, shiftId: String)

    companion object {
        /** Records nothing. The default for tests that are not about the log. */
        val None = ClockFaceUsageRecorder { _, _ -> }
    }
}

@Singleton
class RoomClockFaceUsageRecorder @Inject constructor(
    private val clockFaceUsageDao: ClockFaceUsageDao,
    // The DAO rather than the settings repository, for the reason the shifts
    // repository reads compensation profiles the same way: one row is needed, and a
    // repository-to-repository dependency is a lot of coupling for one lookup.
    private val settingsDao: SettingsDao,
    private val clock: Clock,
) : ClockFaceUsageRecorder {

    /**
     * Never throws. The log exists for one card in a year-in-review; a failed write to
     * it must not turn a clock-in or a clock-out into an error, so anything but
     * cancellation is reported and swallowed.
     */
    override suspend fun record(userId: String, shiftId: String) {
        try {
            // No settings row means there is no face to speak of yet. Skipping leaves
            // the shift unlogged, which the reader already has to handle for every
            // shift recorded before the log existed.
            val style = normalizeLoggedClockStyle(settingsDao.getSettings(userId)?.clockStyle) ?: return
            clockFaceUsageDao.upsert(
                ClockFaceUsageEntity(
                    shiftId = shiftId,
                    userId = userId,
                    clockStyle = style,
                    recordedAt = clock.millis(),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CrashReporting.report(e)
        }
    }
}
