package com.elmtrackr.app.data.clockfaces

import com.elmtrackr.app.data.local.entity.SyncStatus
import com.elmtrackr.app.data.local.entity.UserSettingsEntity
import com.elmtrackr.app.data.local.mapper.clockStyleOrNull
import com.elmtrackr.app.data.repository.LocalShiftsRepository
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.fake.FakeClockFaceUsageDao
import com.elmtrackr.app.fake.FakeCompensationProfileDao
import com.elmtrackr.app.fake.FakeRefundsRepository
import com.elmtrackr.app.fake.FakeSettingsDao
import com.elmtrackr.app.fake.FakeShiftDao
import com.elmtrackr.app.fake.FakeSyncTrigger
import com.elmtrackr.app.data.local.DirectTransactionRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * The clock-face log, from the punch down to the row.
 *
 * The recorder is exercised through `LocalShiftsRepository` wherever the claim is
 * about punches ("every clock-in writes a row"), because that claim is only true if
 * the repository actually calls it; the recorder's own rules are tested on it
 * directly.
 */
class ClockFaceUsageRecorderTest {

    private val usageDao = FakeClockFaceUsageDao()
    private val settingsDao = FakeSettingsDao()
    private val shiftDao = FakeShiftDao()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000), ZoneOffset.UTC)
    private val recorder = RoomClockFaceUsageRecorder(usageDao, settingsDao, clock)
    private val repository = LocalShiftsRepository(
        shiftDao,
        FakeRefundsRepository(),
        FakeSyncTrigger(),
        FakeCompensationProfileDao(),
        DirectTransactionRunner,
        recorder,
    )

    // ── The recorder ──────────────────────────────────────────────────────────

    @Test
    fun `records the face in the user's settings against the shift`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "FERN"))

        recorder.record(USER, "shift-1")

        val row = usageDao.rows.single()
        assertEquals("shift-1", row.shiftId)
        assertEquals(USER, row.userId)
        assertEquals("FERN", row.clockStyle)
        assertEquals(1_700_000_000_000, row.recordedAt)
        assertEquals(ClockStyle.FERN, row.clockStyleOrNull())
    }

    @Test
    fun `the stored name is normalised the way the enum is named`() = runTest {
        // Synced settings can arrive in the wire's lower case.
        settingsDao.insertSettings(settings(clockStyle = "  vinyl "))

        recorder.record(USER, "shift-1")

        assertEquals("VINYL", usageDao.rows.single().clockStyle)
    }

    @Test
    fun `a second record for the same shift replaces the first`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        recorder.record(USER, "shift-1")
        settingsDao.upsertSettings(settings(clockStyle = "SPROUT"))
        recorder.record(USER, "shift-1")

        assertEquals("SPROUT", usageDao.rows.single().clockStyle)
    }

    @Test
    fun `nothing is recorded when the user has no settings row`() = runTest {
        recorder.record(USER, "shift-1")
        assertTrue(usageDao.rows.isEmpty())
    }

    @Test
    fun `a blank face is not recorded`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "   "))
        recorder.record(USER, "shift-1")
        assertTrue(usageDao.rows.isEmpty())
    }

    @Test
    fun `a face this build does not know is kept as written and read back as unknown`() = runTest {
        // Written by a newer version, then the app was downgraded. fromPersisted
        // would call this Classic; the log must not hand Classic those hours.
        settingsDao.insertSettings(settings(clockStyle = "HOLOGRAM"))

        recorder.record(USER, "shift-1")

        val row = usageDao.rows.single()
        assertEquals("HOLOGRAM", row.clockStyle)
        assertNull(row.clockStyleOrNull())
    }

    @Test
    fun `a failed write is swallowed`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        usageDao.failWrites = IOException("disk full")

        recorder.record(USER, "shift-1") // must not throw
    }

    @Test
    fun `cancellation is not swallowed`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        usageDao.failWrites = CancellationException("scope cancelled")

        try {
            recorder.record(USER, "shift-1")
            fail("cancellation must propagate")
        } catch (expected: CancellationException) {
            // Structured concurrency depends on it.
        }
    }

    // ── Through the punch ─────────────────────────────────────────────────────

    @Test
    fun `clocking in writes one row for the new shift`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "AURORA"))

        val shift = repository.clockIn(userId = USER)

        val row = usageDao.rows.single()
        assertEquals(shift.id, row.shiftId)
        assertEquals("AURORA", row.clockStyle)
    }

    @Test
    fun `clocking in while a shift is running does not add or change a row`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "AURORA"))
        val first = repository.clockIn(userId = USER)
        settingsDao.upsertSettings(settings(clockStyle = "RETRO"))

        val second = repository.clockIn(userId = USER)

        assertEquals(first.id, second.id)
        assertEquals("AURORA", usageDao.rows.single().clockStyle)
    }

    @Test
    fun `a replayed punch for a shift that already ended does not rewrite its row`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "AURORA"))
        val start = System.currentTimeMillis() - 60_000
        val shift = repository.clockIn(userId = USER, startTimeMillis = start)
        repository.clockOut(shift.id, breakMinutes = null, notes = null, compensationSnapshot = null, endTimeMillis = null)
        settingsDao.upsertSettings(settings(clockStyle = "RETRO"))

        // The watch draining its offline queue again.
        val replay = repository.clockIn(userId = USER, startTimeMillis = start)

        assertEquals(shift.id, replay.id)
        assertEquals("AURORA", usageDao.rows.single().clockStyle)
    }

    @Test
    fun `the face on screen at clock-out wins`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        val shift = repository.clockIn(userId = USER)
        // The user opens Appearance mid-shift and picks another face.
        settingsDao.upsertSettings(settings(clockStyle = "FERN"))

        repository.clockOut(shift.id, breakMinutes = null, notes = null, compensationSnapshot = null, endTimeMillis = null)

        val row = usageDao.rows.single()
        assertEquals(shift.id, row.shiftId)
        assertEquals("FERN", row.clockStyle)
    }

    @Test
    fun `a failing log never fails the punch`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        usageDao.failWrites = IOException("disk full")

        val shift = repository.clockIn(userId = USER)
        val ended = repository.clockOut(
            shift.id, breakMinutes = null, notes = null, compensationSnapshot = null, endTimeMillis = null,
        )

        assertNotNull(shiftDao.getShiftById(shift.id))
        assertNotNull(ended.endTime)
        assertTrue(usageDao.rows.isEmpty())
    }

    // ── Clean-up and adoption ─────────────────────────────────────────────────

    @Test
    fun `deleting a user's log leaves other users' rows`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC"))
        settingsDao.insertSettings(settings(clockStyle = "FERN", userId = "other", localId = "s-other"))
        recorder.record(USER, "shift-1")
        recorder.record("other", "shift-2")

        usageDao.deleteAllForUser(USER)

        assertEquals(listOf("shift-2"), usageDao.rows.map { it.shiftId })
    }

    @Test
    fun `rows logged before sign-in follow their shifts to the account`() = runTest {
        settingsDao.insertSettings(settings(clockStyle = "CLASSIC", userId = "local-user"))
        recorder.record("local-user", "shift-1")

        usageDao.adoptLegacyUser(USER)

        assertEquals(listOf("shift-1"), usageDao.getAllForUser(USER).map { it.shiftId })
    }

    private fun settings(
        clockStyle: String,
        userId: String = USER,
        localId: String = "settings-$userId",
    ) = UserSettingsEntity(
        localId = localId,
        remoteId = null,
        userId = userId,
        timezone = "Asia/Jerusalem",
        dailyOvertimeThresholdMinutes = 480,
        weeklyOvertimeThresholdMinutes = 2520,
        weekendDays = "5,6",
        hourlyRate = null,
        onboardingCompleted = true,
        onboardingCompletedAt = null,
        featuresTravelRefunds = false,
        featuresPaidProjects = false,
        featuresInsights = true,
        featuresClockStyles = true,
        featuresOvertimeReminders = false,
        clockStyle = clockStyle,
        createdAt = 0,
        updatedAt = 0,
        deletedAt = null,
        syncStatus = SyncStatus.SYNCED,
        lastSyncError = null,
        lastSyncedAt = null,
    )

    private companion object {
        const val USER = "u1"
    }
}
