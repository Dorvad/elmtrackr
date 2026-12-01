package com.elmtrackr.app.fake

import com.elmtrackr.app.data.local.dao.ClockFaceUsageDao
import com.elmtrackr.app.data.local.entity.ClockFaceUsageEntity

class FakeClockFaceUsageDao : ClockFaceUsageDao {
    private val store = linkedMapOf<String, ClockFaceUsageEntity>()

    /** Set to make every write fail, for the "a failed log write never fails a punch" cases. */
    var failWrites: Throwable? = null

    val rows: List<ClockFaceUsageEntity> get() = store.values.toList()

    override suspend fun upsert(usage: ClockFaceUsageEntity) {
        failWrites?.let { throw it }
        store[usage.shiftId] = usage
    }

    override suspend fun getForShift(shiftId: String): ClockFaceUsageEntity? = store[shiftId]

    override suspend fun getAllForUser(userId: String): List<ClockFaceUsageEntity> =
        store.values.filter { it.userId == userId }

    override suspend fun adoptLegacyUser(userId: String) {
        store.replaceAll { _, value -> if (value.userId == "local-user") value.copy(userId = userId) else value }
    }

    override suspend fun deleteAllForUser(userId: String) {
        store.values.removeAll { it.userId == userId }
    }
}
