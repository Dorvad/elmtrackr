package com.elmtrackr.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.elmtrackr.app.data.local.entity.ClockFaceUsageEntity

@Dao
interface ClockFaceUsageDao {

    /** One row per shift: a second write for the same shift replaces the first. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(usage: ClockFaceUsageEntity)

    @Query("SELECT * FROM clock_face_usage WHERE shiftId = :shiftId")
    suspend fun getForShift(shiftId: String): ClockFaceUsageEntity?

    /**
     * The user's whole log. A row per shift, so a heavy year is a few hundred rows;
     * the caller joins it to the shifts it is looking at.
     */
    @Query("SELECT * FROM clock_face_usage WHERE userId = :userId")
    suspend fun getAllForUser(userId: String): List<ClockFaceUsageEntity>

    @Query("UPDATE clock_face_usage SET userId = :userId WHERE userId = 'local-user'")
    suspend fun adoptLegacyUser(userId: String)

    @Query("DELETE FROM clock_face_usage WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
