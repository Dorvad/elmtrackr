package com.elmtrackr.app.data.local

import com.elmtrackr.app.data.local.dao.AbsenceAllocationDao
import com.elmtrackr.app.data.local.dao.ClockFaceUsageDao
import com.elmtrackr.app.data.local.dao.AbsenceEventDao
import com.elmtrackr.app.data.local.dao.CompensationProfileDao
import com.elmtrackr.app.data.local.dao.LeaveBalanceSnapshotDao
import com.elmtrackr.app.data.local.dao.LeavePolicyDao
import com.elmtrackr.app.data.local.dao.WorkplaceDao
import com.elmtrackr.app.data.local.dao.PremiumProfileDao
import com.elmtrackr.app.data.local.dao.ProfileDao
import com.elmtrackr.app.data.local.dao.ProjectBillingRecordDao
import com.elmtrackr.app.data.local.dao.ProjectDao
import com.elmtrackr.app.data.local.dao.ProjectPaymentDao
import com.elmtrackr.app.data.local.dao.RefundClaimDao
import com.elmtrackr.app.data.local.dao.SettingsDao
import com.elmtrackr.app.data.local.dao.ShiftDao
import com.elmtrackr.app.data.local.dao.TaskDao
import com.elmtrackr.app.data.local.preferences.OrbitPreferences
import androidx.room.withTransaction
import com.elmtrackr.app.domain.repository.ReceiptsRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Removes all Room rows for a user after account deletion or local wipe. */
@Singleton
class LocalUserDataCleaner @Inject constructor(
    private val database: ElmTrackrDatabase,
    private val shiftDao: ShiftDao,
    private val clockFaceUsageDao: ClockFaceUsageDao,
    private val settingsDao: SettingsDao,
    private val profileDao: ProfileDao,
    private val refundClaimDao: RefundClaimDao,
    private val receiptsRepository: ReceiptsRepository,
    private val compensationProfileDao: CompensationProfileDao,
    private val premiumProfileDao: PremiumProfileDao,
    private val taskDao: TaskDao,
    private val projectDao: ProjectDao,
    private val projectBillingRecordDao: ProjectBillingRecordDao,
    private val projectPaymentDao: ProjectPaymentDao,
    private val workplaceDao: WorkplaceDao,
    private val leavePolicyDao: LeavePolicyDao,
    private val absenceEventDao: AbsenceEventDao,
    private val absenceAllocationDao: AbsenceAllocationDao,
    private val leaveBalanceSnapshotDao: LeaveBalanceSnapshotDao,
    private val orbitPreferences: OrbitPreferences,
) {
    suspend fun clearUserData(userId: String) {
        // Receipt images are files, so they cannot participate in the transaction;
        // clearing them first means a failure leaves rows pointing at deleted files
        // rather than files with no rows to find them by.
        receiptsRepository.deleteAllForUser(userId)
        // One transaction for the row deletes: process death midway through the old
        // eight independent calls left an account half-deleted (shifts gone, profile
        // and settings intact) with nothing to resume it.
        database.withTransaction {
            shiftDao.deleteAllForUser(userId)
            // The clock-face log is keyed by shift and never leaves the device, so
            // nothing else would ever remove it.
            clockFaceUsageDao.deleteAllForUser(userId)
            refundClaimDao.deleteAllForUser(userId)
            settingsDao.deleteAllForUser(userId)
            compensationProfileDao.deleteAllForUser(userId)
            premiumProfileDao.deleteAllForUser(userId)
            taskDao.deleteAllForUser(userId)
            // Children before parents: payments, then billing records, then
            // projects, so a failure can never leave money rows pointing at a
            // project that is already gone.
            projectPaymentDao.deleteAllForUser(userId)
            projectBillingRecordDao.deleteAllForUser(userId)
            projectDao.deleteAllForUser(userId)
            // Same order for leave: allocations reference events and workplaces,
            // policies and balances reference workplaces. Sick-leave records are the
            // most sensitive rows here, so "delete my data" has to actually remove
            // them rather than leave orphans behind.
            absenceAllocationDao.deleteAllForUser(userId)
            absenceEventDao.deleteAllForUser(userId)
            leaveBalanceSnapshotDao.deleteAllForUser(userId)
            leavePolicyDao.deleteAllForUser(userId)
            workplaceDao.deleteAllForUser(userId)
            profileDao.deleteAllForUser(userId)
        }
        // Not rows, so not in the transaction: which years of Orbit this device has
        // shown, dismissed and notified about. It describes the account that was just
        // removed, and the next account here must not inherit "already opened".
        orbitPreferences.clear()
    }
}
