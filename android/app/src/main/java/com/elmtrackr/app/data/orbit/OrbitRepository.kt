package com.elmtrackr.app.data.orbit

import com.elmtrackr.app.data.local.dao.ClockFaceUsageDao
import com.elmtrackr.app.data.local.dao.ShiftDao
import com.elmtrackr.app.data.local.mapper.toDomain
import com.elmtrackr.app.data.local.preferences.ClockFacePreferences
import com.elmtrackr.app.data.repository.CompensationProfilesRepository
import com.elmtrackr.app.data.repository.PremiumProfilesRepository
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.di.ComputationDispatcher
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitBuildOptions
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitClockFaceLog
import com.elmtrackr.app.domain.orbit.OrbitInputs
import com.elmtrackr.app.domain.orbit.OrbitLeaveDay
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.domain.orbit.OrbitYearWindow
import com.elmtrackr.app.domain.repository.LeaveRepository
import com.elmtrackr.app.domain.repository.RefundsRepository
import com.elmtrackr.app.domain.repository.SettingsRepository
import com.elmtrackr.app.domain.repository.TasksRepository
import com.elmtrackr.app.domain.time.WorkTimezone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A year of ElmTrackr Orbit for one user, calculated on the device from what is
 * already stored.
 *
 * Read on demand, never observed. Orbit is something the user opens; nothing about
 * it needs to tick while the dashboard is on screen, and a long-lived flow over a
 * whole year of shifts would recalculate the year on every punch.
 */
interface OrbitRepository {

    /**
     * [year]'s Orbit as it stands now, or null when there is none to show: the user
     * has no settings yet, or the year has too few shifts.
     *
     * Recalculated from current data on every call, so a shift corrected a moment
     * ago is already counted. Nothing is stored as a snapshot.
     */
    suspend fun year(userId: String, year: Int): OrbitYear?

    /**
     * Whether [year] has an Orbit and how many cards it has, for the surfaces that
     * announce it without drawing it: the dashboard card, the Reports archive, the
     * "What's new" sequence.
     */
    suspend fun summary(userId: String, year: Int): OrbitSummary

    /**
     * How many completed shifts started in each calendar year, counted in the work
     * time zone — the figure eligibility is decided on, for every year at once.
     *
     * Cheap on purpose: start times only, nothing priced and no year built. It is how
     * the Reports archive finds the years worth a [summary] without asking for one per
     * year the user has ever worked. Years with no shifts are absent; empty when the
     * user has no settings yet.
     */
    suspend fun shiftCountsByYear(userId: String): Map<Int, Int>

    companion object {
        /**
         * How many years' results are kept: this season's and a couple from the
         * archive. A surface that lists more years than this should not ask for all
         * of their summaries on every visit — each one past the limit is a year
         * priced again, and it pushes out the season's year the dashboard needs next.
         */
        const val CACHED_YEARS = 3
    }
}

@Singleton
class LocalOrbitRepository @Inject constructor(
    // The DAO, for its ranged one-shot read of completed shifts. The shifts
    // repository only offers flows, and "every shift the user ever recorded" is not a
    // list to load for one year's figures.
    private val shiftDao: ShiftDao,
    private val settingsRepository: SettingsRepository,
    private val compensationProfilesRepository: CompensationProfilesRepository,
    private val premiumProfilesRepository: PremiumProfilesRepository,
    private val tasksRepository: TasksRepository,
    private val leaveRepository: LeaveRepository,
    private val refundsRepository: RefundsRepository,
    private val clockFaceUsageDao: ClockFaceUsageDao,
    private val clockFacePreferences: ClockFacePreferences,
    private val featureFlag: OrbitFeatureFlag,
    @CalendarClock private val calendarClock: Clock,
    @ComputationDispatcher private val computation: CoroutineDispatcher,
) : OrbitRepository {

    /**
     * What the builder is allowed to put in a year. The raise card is in only when
     * the build's flag says so; it is off by default, and a year built without it is
     * a complete sequence.
     *
     * Read once: the flag is a build constant, and the cache below holds answers
     * that depend on it.
     */
    private val options = OrbitBuildOptions(includeRaise = featureFlag.raiseCard)

    /**
     * The last few results, keyed by exactly what they were calculated from.
     *
     * The plan keyed this on the year and the newest `updatedAt` among its shifts.
     * That misses every change that is not a shift: a corrected hourly rate, a
     * renamed task, a new leave day, a refund claim. Each of those changes a card,
     * and a cache that kept serving the old year until the next punch would break the
     * one promise this feature makes about its numbers — that they are the ones
     * Reports shows.
     *
     * So the inputs themselves are the key. Reading them is a handful of indexed
     * queries; it is pricing the year that costs, and that is what is skipped when
     * nothing has changed. Opening the viewer after the dashboard card asked for the
     * summary reuses the same build.
     */
    private val cache = object : LinkedHashMap<CacheKey, OrbitYear?>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, OrbitYear?>?): Boolean =
            size > CACHE_SIZE
    }

    /** One build at a time: the dashboard and the viewer must not price the same year twice. */
    private val mutex = Mutex()

    override suspend fun year(userId: String, year: Int): OrbitYear? = resolve(userId, year)?.second

    override suspend fun summary(userId: String, year: Int): OrbitSummary {
        val resolved = resolve(userId, year)
        resolved?.second?.let { return it.summary() }
        val today = resolved?.first?.today ?: LocalDate.now(calendarClock)
        return OrbitSummary(
            year = year,
            edition = OrbitAvailability.editionOf(year, today),
            shiftCount = resolved?.first?.inputs?.let(OrbitBuilder::yearShiftCount) ?: 0,
            eligible = false,
            cardCount = 0,
        )
    }

    /** The inputs the answer came from and the answer, or null when the user has no settings. */
    private suspend fun resolve(userId: String, year: Int): Pair<CacheKey, OrbitYear?>? {
        val key = load(userId, year) ?: return null
        return mutex.withLock {
            if (cache.containsKey(key)) return@withLock key to cache[key]
            val built = withContext(computation) { OrbitBuilder.build(key.inputs, key.today, options) }
            cache[key] = built
            key to built
        }
    }

    override suspend fun shiftCountsByYear(userId: String): Map<Int, Int> {
        val settings = settingsRepository.getSettings(userId) ?: return emptyMap()
        val zone = WorkTimezone.zoneFor(settings)
        // The same rule as OrbitBuilder.yearShiftCount: a completed shift belongs to
        // the year it started in, on the user's working calendar.
        return shiftDao.getCompletedShiftStartTimes(userId)
            .groupingBy { Instant.ofEpochMilli(it).atZone(zone).year }
            .eachCount()
    }

    private suspend fun load(userId: String, year: Int): CacheKey? {
        val settings = settingsRepository.getSettings(userId) ?: return null
        val zone = WorkTimezone.zoneFor(settings)
        val window = OrbitYearWindow.of(year, zone)

        // From a week before the year, not from 1 January: weekly overtime in the
        // first days of January depends on the hours already worked that week.
        val shifts = shiftDao
            .getCompletedShiftsInRange(userId, window.contextFrom.toEpochMilli(), window.to.toEpochMilli())
            .map { it.toDomain() }
        val inputs = OrbitInputs(
            year = year,
            settings = settings,
            shifts = shifts,
            profiles = compensationProfilesRepository.getProfiles(userId),
            premiumProfiles = premiumProfilesRepository.getProfiles(userId),
            // Archived tasks too: a task retired in June still names its hours.
            tasks = tasksRepository.observeAllTasks(userId).first(),
            leaveDays = OrbitLeaveDay.from(
                allocations = leaveRepository.observeAllocations(userId).first()
                    .filter { it.affectedDate.year == year },
                events = leaveRepository.observeEvents(userId).first(),
            ),
            refundClaims = refundsRepository.observeClaimsForUser(userId).first()
                .filter { it.rideAt in window },
            clockFaceLog = OrbitClockFaceLog.fromPersisted(
                clockFaceUsageDao.getAllForUser(userId).map { it.shiftId to it.clockStyle },
            ),
            recentClockFaces = clockFacePreferences.preferences.first().recentClockFaces
                .mapNotNull { name -> ClockStyle.entries.find { it.name == name.trim().uppercase() } },
        )
        // The work zone's date: it decides "so far" against "final", and a year ends
        // where the user's working calendar says it does.
        return CacheKey(userId, inputs, LocalDate.now(calendarClock.withZone(zone)))
    }

    /**
     * Everything an answer depends on. [today] is here because the edition is part
     * of the answer: the same shifts are "so far" on 31 December and "final" the
     * morning after.
     */
    private data class CacheKey(val userId: String, val inputs: OrbitInputs, val today: LocalDate)

    private companion object {
        /** This season's year and a couple from the archive. */
        const val CACHE_SIZE = OrbitRepository.CACHED_YEARS
    }
}
