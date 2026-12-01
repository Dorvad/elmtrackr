package com.elmtrackr.app.data.repository

import com.elmtrackr.app.data.local.DirectTransactionRunner
import com.elmtrackr.app.data.local.dao.ShiftDao
import com.elmtrackr.app.data.local.entity.ShiftEntity
import com.elmtrackr.app.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import com.elmtrackr.app.fake.FakeCompensationProfileDao
import com.elmtrackr.app.fake.FakeRefundsRepository
import com.elmtrackr.app.fake.FakeSyncTrigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalShiftsRepositoryTest {

    @Test
    fun `clockIn returns existing active shift instead of creating duplicate`() = runTest {
        val dao = InMemoryShiftDao()
        dao.insertShift(shiftEntity(localId = "active-1", startTime = 1_000L))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val shift = repository.clockIn(
            userId = "u1",
            compensationProfileId = "new-profile",
            taskId = null,
            taskNameSnapshot = null,
            taskIconSnapshot = null,
            taskHourlyRateSnapshot = null,
        )

        assertEquals("active-1", shift.id)
        assertEquals(1, dao.currentShifts.size)
    }

    @Test
    fun `clockIn returns the canonical earliest active shift when duplicates exist`() = runTest {
        val dao = InMemoryShiftDao()
        dao.insertShift(shiftEntity(localId = "late", startTime = 2_000L))
        dao.insertShift(shiftEntity(localId = "early", startTime = 1_000L))
        val repository = LocalShiftsRepository(
            dao,
            FakeRefundsRepository(),
            FakeSyncTrigger(),
            FakeCompensationProfileDao(),
            DirectTransactionRunner,
        )

        val shift = repository.clockIn(userId = "u1")

        assertEquals("early", shift.id)
        assertEquals(2, dao.currentShifts.size)
    }

    @Test
    fun `clockIn creates shift with compensation profile when no active shift exists`() = runTest {
        val dao = InMemoryShiftDao()
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val shift = repository.clockIn(
            userId = "u1",
            compensationProfileId = "profile-1",
            taskId = null,
            taskNameSnapshot = null,
            taskIconSnapshot = null,
            taskHourlyRateSnapshot = null,
        )

        assertEquals("profile-1", shift.compensationProfileId)
        assertEquals(1, dao.currentShifts.size)
        assertEquals(SyncStatus.PENDING_CREATE, dao.currentShifts.first().syncStatus)
    }

    /**
     * The workplace is stamped from the profile here rather than by the caller, so
     * every punch path gets it — the widget, the watch, a shortcut and the headless
     * receiver all reach this one function.
     *
     * Without it a shift written after the first workplace exists kept
     * `workplaceId` NULL for good: `adoptShifts` runs once, when that workplace is
     * created, and never again. Harmless with one workplace, and a silent
     * misattribution of pay history the moment there are two.
     */
    @Test
    fun `clockIn stamps the shift with the profile's workplace`() = runTest {
        val dao = InMemoryShiftDao()
        val profileDao = FakeCompensationProfileDao()
        profileDao.insert(compensationProfileEntity(localId = "profile-1", workplaceId = "wp-1"))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), profileDao, DirectTransactionRunner)

        repository.clockIn(userId = "u1", compensationProfileId = "profile-1")

        assertEquals("wp-1", dao.currentShifts.single().workplaceId)
    }

    /** A punch with no profile has no workplace to inherit, and says so. */
    @Test
    fun `clockIn without a profile leaves the workplace unset`() = runTest {
        val dao = InMemoryShiftDao()
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        repository.clockIn(userId = "u1", compensationProfileId = null)

        assertNull(dao.currentShifts.single().workplaceId)
    }

    @Test
    fun `clockIn uses the watch's original start time when one is supplied`() = runTest {
        val dao = InMemoryShiftDao()
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)
        val punchedAt = System.currentTimeMillis() - 3_600_000L

        val shift = repository.clockIn(userId = "u1", startTimeMillis = punchedAt)

        assertEquals(punchedAt, shift.startTime.toEpochMilli())
        assertEquals(punchedAt, dao.currentShifts.single().startTime)
    }

    @Test
    fun `clockOut uses the watch's original end time when one is supplied`() = runTest {
        val dao = InMemoryShiftDao()
        val start = System.currentTimeMillis() - 7_200_000L
        dao.insertShift(shiftEntity(localId = "active-1", startTime = start))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)
        val punchedOutAt = start + 3_600_000L

        val shift = repository.clockOut("active-1", endTimeMillis = punchedOutAt)

        assertEquals(punchedOutAt, shift.endTime?.toEpochMilli())
        assertEquals(punchedOutAt, dao.currentShifts.single().endTime)
    }

    /**
     * A watch replaying its offline queue sends the same punch-in twice. If the shift
     * it started has been clocked out in between, the replay must not replace it.
     */
    @Test
    fun `a replayed watch punch-in does not overwrite the shift it already started`() = runTest {
        val dao = InMemoryShiftDao()
        val start = System.currentTimeMillis() - 7_200_000L
        val end = start + 3_600_000L
        dao.insertShift(
            shiftEntity(localId = "done-1", startTime = start, endTime = end)
                .copy(breakMinutes = 15, notes = "kept", remoteId = "remote-1"),
        )
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val result = repository.clockIn(userId = "u1", startTimeMillis = start)

        assertEquals("done-1", result.id)
        val stored = dao.currentShifts.single()
        assertEquals(end, stored.endTime)
        assertEquals(15, stored.breakMinutes)
        assertEquals("kept", stored.notes)
        assertEquals("remote-1", stored.remoteId)
    }

    /**
     * Every caller ends a shift without passing a break or notes, and the repository
     * used to write `0` and `null` regardless — erasing a break recorded on the running
     * shift, or the note Paid Projects stores at clock-in.
     */
    @Test
    fun `clockOut keeps the break and notes recorded on the running shift`() = runTest {
        val dao = InMemoryShiftDao()
        val start = System.currentTimeMillis() - 7_200_000L
        dao.insertShift(
            shiftEntity(localId = "active-1", startTime = start)
                .copy(breakMinutes = 30, notes = "Client site visit"),
        )
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val shift = repository.clockOut("active-1")

        assertEquals(30, shift.breakMinutes)
        assertEquals("Client site visit", shift.notes)
        assertEquals(30, dao.currentShifts.single().breakMinutes)
    }

    @Test
    fun `clockOut still replaces the break and notes when they are given`() = runTest {
        val dao = InMemoryShiftDao()
        val start = System.currentTimeMillis() - 7_200_000L
        dao.insertShift(shiftEntity(localId = "active-1", startTime = start).copy(breakMinutes = 30))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val shift = repository.clockOut("active-1", breakMinutes = 45, notes = "Long lunch")

        assertEquals(45, shift.breakMinutes)
        assertEquals("Long lunch", shift.notes)
    }

    private fun compensationProfileEntity(
        localId: String,
        userId: String = "u1",
        workplaceId: String?,
    ) = com.elmtrackr.app.data.local.entity.CompensationProfileEntity(
        localId = localId,
        remoteId = null,
        userId = userId,
        name = "Main job",
        regionCode = "IL",
        currencyCode = "ILS",
        timezone = "UTC",
        baseHourlyRate = 50.0,
        rulesJson = "{}",
        stackingPolicy = "HIGHEST_ONLY",
        effectiveFrom = 0L,
        effectiveUntil = null,
        isDefault = true,
        isArchived = false,
        workplaceId = workplaceId,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = null,
        syncStatus = SyncStatus.SYNCED,
        lastSyncError = null,
        lastSyncedAt = null,
    )

    private fun shiftEntity(
        localId: String,
        userId: String = "u1",
        startTime: Long,
        endTime: Long? = null,
        deletedAt: Long? = null,
    ) = ShiftEntity(
        localId = localId,
        remoteId = null,
        userId = userId,
        startTime = startTime,
        endTime = endTime,
        breakMinutes = 0,
        notes = null,
        isSpecialDay = false,
        refundAction = null,
        compensationProfileId = "existing-profile",
        compensationSnapshotJson = null,
        taskId = null,
        taskNameSnapshot = null,
        taskIconSnapshot = null,
        taskHourlyRateSnapshot = null,
        workplaceId = null,
        createdAt = startTime,
        updatedAt = startTime,
        deletedAt = deletedAt,
        syncStatus = SyncStatus.SYNCED,
        lastSyncError = null,
        lastSyncedAt = null,
    )

    @Test
    fun `getShiftById hides soft-deleted shifts from the domain layer`() = runTest {
        val dao = InMemoryShiftDao()
        dao.insertShift(shiftEntity(localId = "gone", startTime = 1_000L, deletedAt = 2_000L))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        assertEquals(null, repository.getShiftById("gone"))
    }

    @Test
    fun `clockOut refuses a soft-deleted shift instead of resurrecting it`() = runTest {
        val dao = InMemoryShiftDao()
        dao.insertShift(shiftEntity(localId = "gone", startTime = 1_000L, deletedAt = 2_000L))
        val repository = LocalShiftsRepository(dao, FakeRefundsRepository(), FakeSyncTrigger(), FakeCompensationProfileDao(), DirectTransactionRunner)

        val result = runCatching { repository.clockOut("gone") }

        assertEquals(true, result.isFailure)
        val stored = dao.currentShifts.single()
        assertEquals(null, stored.endTime)
        assertEquals(2_000L, stored.deletedAt)
        assertEquals(SyncStatus.SYNCED, stored.syncStatus)
    }

    private class InMemoryShiftDao : ShiftDao {
        private val shifts = MutableStateFlow<List<ShiftEntity>>(emptyList())

        val currentShifts: List<ShiftEntity>
            get() = shifts.value

        override suspend fun adoptLegacyUser(userId: String) {
            shifts.value = shifts.value.map { if (it.userId == "local-user") it.copy(userId = userId) else it }
        }

        override fun observeShifts(userId: String): Flow<List<ShiftEntity>> =
            shifts.map { list -> list.filter { it.userId == userId && it.deletedAt == null }.sortedByDescending { it.startTime } }

        override fun observeActiveShift(userId: String): Flow<ShiftEntity?> =
            shifts.map { list ->
                list.filter { it.userId == userId && it.endTime == null && it.deletedAt == null }
                    .minByOrNull { it.startTime }
            }

        override suspend fun getShiftById(localId: String): ShiftEntity? =
            shifts.value.firstOrNull { it.localId == localId }

        override suspend fun getShiftByStartTime(userId: String, startTime: Long): ShiftEntity? =
            shifts.value.firstOrNull { it.userId == userId && it.startTime == startTime && it.deletedAt == null }

        override suspend fun getShiftByStartTimeIncludingDeleted(userId: String, startTime: Long): ShiftEntity? =
            shifts.value.firstOrNull { it.userId == userId && it.startTime == startTime }

        // REPLACE, as Room does: a clash on the primary key *or* on the unique
        // (userId, startTime) index deletes the existing row first.
        override suspend fun insertShift(shift: ShiftEntity) {
            shifts.value = shifts.value.filterNot {
                it.localId == shift.localId || (it.userId == shift.userId && it.startTime == shift.startTime)
            } + shift
        }

        override suspend fun updateShift(shift: ShiftEntity) {
            insertShift(shift)
        }

        override suspend fun upsertShift(shift: ShiftEntity) {
            insertShift(shift)
        }

        override suspend fun detachTaskFromShifts(userId: String, taskId: String) {
            shifts.value = shifts.value.map {
                if (it.userId == userId && it.taskId == taskId) it.copy(taskId = null) else it
            }
        }

        override suspend fun softDeleteShift(
            localId: String,
            deletedAt: Long,
            syncStatus: SyncStatus,
            updatedAt: Long,
        ) {
            shifts.value = shifts.value.map {
                if (it.localId == localId) {
                    it.copy(deletedAt = deletedAt, syncStatus = syncStatus, updatedAt = updatedAt)
                } else {
                    it
                }
            }
        }

        override fun observePendingSyncShifts(userId: String): Flow<List<ShiftEntity>> =
            shifts.map { list -> list.filter { it.userId == userId && it.syncStatus in pendingStatuses } }

        override suspend fun getPendingSyncShifts(userId: String): List<ShiftEntity> =
            shifts.value.filter { it.userId == userId && it.syncStatus in pendingStatuses }

        override suspend fun updateSyncState(
            localId: String,
            syncStatus: SyncStatus,
            remoteId: String?,
            lastSyncedAt: Long?,
            lastSyncError: String?,
        ) {
            shifts.value = shifts.value.map {
                if (it.localId == localId) {
                    it.copy(
                        syncStatus = syncStatus,
                        remoteId = remoteId,
                        lastSyncedAt = lastSyncedAt,
                        lastSyncError = lastSyncError,
                    )
                } else {
                    it
                }
            }
        }

        override suspend fun markSyncedIfUnchanged(
            localId: String,
            remoteId: String?,
            lastSyncedAt: Long?,
            expectedUpdatedAt: Long,
        ): Int {
            var updatedRows = 0
            shifts.value = shifts.value.map {
                if (it.localId == localId && it.updatedAt == expectedUpdatedAt) {
                    updatedRows = 1
                    it.copy(
                        syncStatus = SyncStatus.SYNCED,
                        remoteId = remoteId,
                        lastSyncedAt = lastSyncedAt,
                        lastSyncError = null,
                    )
                } else {
                    it
                }
            }
            return updatedRows
        }

        override suspend fun attachRemoteId(localId: String, remoteId: String?, lastSyncedAt: Long?) {
            shifts.value = shifts.value.map {
                if (it.localId == localId) it.copy(remoteId = remoteId, lastSyncedAt = lastSyncedAt) else it
            }
        }

        override suspend fun markNeverSyncedPendingCreate(userId: String) {
            shifts.value = shifts.value.map {
                if (it.userId == userId && it.remoteId == null &&
                    it.syncStatus == SyncStatus.SYNCED && it.deletedAt == null
                ) {
                    it.copy(syncStatus = SyncStatus.PENDING_CREATE)
                } else {
                    it
                }
            }
        }

        override suspend fun getAllShiftsForUser(userId: String): List<ShiftEntity> =
            shifts.value.filter { it.userId == userId && it.deletedAt == null }

        override suspend fun getCompletedShiftStartTimes(userId: String): List<Long> = shifts.value
            .filter { it.userId == userId && it.deletedAt == null && it.endTime != null }
            .map { it.startTime }

        override suspend fun getCompletedShiftsInRange(
            userId: String,
            fromEpoch: Long,
            toEpoch: Long,
        ): List<ShiftEntity> = shifts.value
            .filter {
                it.userId == userId &&
                    it.deletedAt == null &&
                    it.endTime != null &&
                    it.startTime >= fromEpoch &&
                    it.startTime < toEpoch
            }
            .sortedBy { it.startTime }

        override suspend fun hasAnyShifts(userId: String): Boolean =
            shifts.value.any { it.userId == userId && it.deletedAt == null }

        override suspend fun hasPendingSyncShifts(userId: String): Boolean =
            shifts.value.any { it.userId == userId && it.syncStatus in pendingStatuses }

        override suspend fun deleteAllForUser(userId: String) {
            shifts.value = shifts.value.filterNot { it.userId == userId }
        }

        override suspend fun getActiveShifts(userId: String): List<ShiftEntity> =
            shifts.value.filter { it.userId == userId && it.endTime == null && it.deletedAt == null }

        override suspend fun getShiftByRemoteId(remoteId: String): ShiftEntity? =
            shifts.value.firstOrNull { it.remoteId == remoteId }

        override fun observeRecentCompletedShifts(userId: String, limit: Int): Flow<List<ShiftEntity>> =
            shifts.map { list ->
                list.filter { it.userId == userId && it.endTime != null && it.deletedAt == null }
                    .sortedByDescending { it.startTime }
                    .take(limit)
            }

        override fun observeShiftsByDateRange(
            userId: String,
            fromEpoch: Long,
            toEpoch: Long,
        ): Flow<List<ShiftEntity>> =
            shifts.map { list ->
                list.filter {
                    it.userId == userId &&
                        it.startTime >= fromEpoch &&
                        it.startTime < toEpoch &&
                        it.deletedAt == null
                }.sortedBy { it.startTime }
            }

        override fun observeShiftsForDay(
            userId: String,
            fromEpoch: Long,
            toEpoch: Long,
        ): Flow<List<ShiftEntity>> = observeShiftsByDateRange(userId, fromEpoch, toEpoch)

        override fun observeShiftsForProject(
            userId: String,
            projectId: String,
        ): Flow<List<ShiftEntity>> = shifts.map { list ->
            list.filter { it.userId == userId && it.projectId == projectId && it.deletedAt == null }
        }

    /** Faithful rather than a stub, for the same reason as the other fakes. */
        override suspend fun unlinkProject(userId: String, projectId: String, updatedAt: Long): Int {
            val affected = shifts.value.filter {
                it.userId == userId && it.projectId == projectId && it.deletedAt == null
            }
            shifts.value = shifts.value.map { shift ->
                if (shift in affected) {
                    shift.copy(
                        projectId = null,
                        projectNameSnapshot = null,
                        compensationSource = "EMPLOYEE",
                        compensationSnapshotJson = null,
                        syncStatus = if (shift.syncStatus == SyncStatus.PENDING_CREATE) {
                            SyncStatus.PENDING_CREATE
                        } else {
                            SyncStatus.PENDING_UPDATE
                        },
                        updatedAt = updatedAt,
                    )
                } else {
                    shift
                }
            }
            return affected.size
        }

        private companion object {
            val pendingStatuses = setOf(
                SyncStatus.PENDING_CREATE,
                SyncStatus.PENDING_UPDATE,
                SyncStatus.PENDING_DELETE,
                SyncStatus.FAILED,
            )
        }
    }
}
