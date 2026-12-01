package com.elmtrackr.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Which clock face was on the dashboard for a shift.
 *
 * The app has always known the *current* face (`user_settings.clockStyle`) and the
 * recently used ones, but not which face was in use for which hours — and Orbit's
 * "favourite clock" card is exactly that question. One row per shift, written at
 * clock-in and refreshed at clock-out, so a face changed mid-shift is credited to the
 * one the user ended on.
 *
 * **Local only, on purpose.** There is no `remoteId`, no `syncStatus` and no entry in
 * `supabase-contract.md`: this is a convenience for one card, and syncing it would
 * mean a migration, a contract change and an RLS policy for it. The cost is that a
 * new phone starts the log again; Orbit falls back to an approximate answer when the
 * log covers too little of the year.
 *
 * Keyed by the shift's local id with no SQL foreign key, matching how shifts
 * reference tasks: rows for a soft-deleted shift are simply never joined.
 */
@Entity(
    tableName = "clock_face_usage",
    indices = [
        // Orbit loads a user's whole log once per calculation, and sign-out deletes it.
        Index(value = ["userId"]),
    ],
)
data class ClockFaceUsageEntity(
    /** `ShiftEntity.localId`. */
    @PrimaryKey val shiftId: String,
    val userId: String,
    /**
     * The persisted name of a `ClockStyle`, upper-cased, exactly as the settings row
     * held it. Text rather than the enum so that a face this build has never heard of
     * (written by a newer version, then downgraded) survives in the table; readers
     * ignore names they cannot resolve instead of mapping them to Classic.
     */
    val clockStyle: String,
    /** Epoch millis of the last write: clock-in, or clock-out if the face changed. */
    val recordedAt: Long,
)
