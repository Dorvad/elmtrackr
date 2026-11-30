package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.MonthlyReportBuilder
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.ShiftDurationCalculator
import com.elmtrackr.app.domain.compensation.CompensationResolver
import com.elmtrackr.app.domain.compensation.ShiftClassifier
import com.elmtrackr.app.domain.employeePaidOnly
import com.elmtrackr.app.domain.model.AbsenceAllocation
import com.elmtrackr.app.domain.model.AbsenceEvent
import com.elmtrackr.app.domain.model.AbsenceType
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CompensationProfile
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.PremiumProfile
import com.elmtrackr.app.domain.model.RefundClaim
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.time.WorkTimezone
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

/**
 * Everything one year of Orbit is calculated from.
 *
 * Plain values, read once: nothing here observes anything. Whoever loads it is
 * responsible for the range — [shifts] must reach back to
 * [OrbitYearWindow.contextFrom], a week before the year begins, or weekly
 * overtime in the first days of January is under-counted for want of the hours
 * already worked that week. Shifts outside the window, and shifts still running,
 * may be passed and are ignored.
 */
data class OrbitInputs(
    val year: Int,
    val settings: UserSettings,
    val shifts: List<Shift>,
    val profiles: List<CompensationProfile> = emptyList(),
    val premiumProfiles: List<PremiumProfile> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val leaveDays: List<OrbitLeaveDay> = emptyList(),
    val refundClaims: List<RefundClaim> = emptyList(),
    /** The face that was on the clock for each shift, by shift id. See [OrbitClockFaceLog]. */
    val clockFaceLog: Map<String, ClockStyle> = emptyMap(),
    /** The user's recently used faces, newest first. */
    val recentClockFaces: List<ClockStyle> = emptyList(),
)

/** A leave date, already resolved to the kind of absence it belongs to. */
data class OrbitLeaveDay(
    val date: LocalDate,
    val type: AbsenceType,
) {
    companion object {
        /**
         * One entry per allocated date.
         *
         * An allocation is the per-workplace half of an absence and does not say
         * what kind it is; its event does. When the event is not on this device
         * the allocation's own calculation snapshot is asked, and an allocation
         * that cannot be typed either way is left out rather than guessed at —
         * the same refusal `AbsenceType.fromPersisted` makes.
         *
         * A date allocated at two workplaces appears twice; card 8 counts
         * distinct dates.
         */
        fun from(allocations: List<AbsenceAllocation>, events: List<AbsenceEvent>): List<OrbitLeaveDay> {
            val typeByEvent = HashMap<String, AbsenceType>()
            events.forEach { event ->
                typeByEvent[event.id] = event.type
                event.remoteId?.let { typeByEvent[it] = event.type }
            }
            return allocations.mapNotNull { allocation ->
                val type = typeByEvent[allocation.absenceEventId]
                    ?: allocation.calculationSnapshot?.absenceType
                    ?: return@mapNotNull null
                OrbitLeaveDay(allocation.affectedDate, type)
            }
        }
    }
}

/** Reads the clock-face log from its stored form. */
object OrbitClockFaceLog {

    /**
     * @param rows shift id to the persisted name of a `ClockStyle`.
     *
     * A name this version does not know is dropped, not mapped to a default.
     * `ClockStyle.fromPersisted` falls back to Classic, which is right for "which
     * face do I draw" and wrong here: it would credit Classic with hours spent on
     * a face from a newer version, and Classic could then win the year.
     */
    fun fromPersisted(rows: Iterable<Pair<String, String?>>): Map<String, ClockStyle> =
        buildMap {
            for ((shiftId, raw) in rows) {
                val normalized = raw?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: continue
                val face = ClockStyle.entries.find { it.name == normalized } ?: continue
                put(shiftId, face)
            }
        }
}

/**
 * The instants one Orbit year is bounded by, in the work time zone.
 *
 * @property from 1 January 00:00, inclusive.
 * @property to 1 January of the next year 00:00, exclusive.
 * @property contextFrom seven days before [from]. Shifts from here on are needed
 *   as pay context, though only those from [from] are reported.
 */
data class OrbitYearWindow(
    val contextFrom: Instant,
    val from: Instant,
    val to: Instant,
) {
    operator fun contains(instant: Instant): Boolean = !instant.isBefore(from) && instant.isBefore(to)

    companion object {
        const val CONTEXT_DAYS = 7L

        fun of(year: Int, zone: ZoneId): OrbitYearWindow {
            val first = LocalDate.of(year, Month.JANUARY, 1)
            return OrbitYearWindow(
                contextFrom = first.minusDays(CONTEXT_DAYS).atStartOfDay(zone).toInstant(),
                from = first.atStartOfDay(zone).toInstant(),
                to = first.plusYears(1).atStartOfDay(zone).toInstant(),
            )
        }
    }
}

data class OrbitBuildOptions(
    /**
     * Whether card 6 may appear.
     *
     * Off by default. The raise is read from compensation snapshots, which an
     * edit in the shift editor rewrites, so the date it reports has to be checked
     * against real histories before the card is trusted. Until that check is
     * done the card stays out, and the sequence is complete without it.
     */
    val includeRaise: Boolean = false,
)

/**
 * Turns a year of data into [OrbitYear].
 *
 * A pure function of its inputs: no clock, no storage, no Android. Money and the
 * split of paid time come from the same calls Reports makes —
 * [PayrollCalculator.calculateShiftPayInContext], [ShiftClassifier] and
 * [MonthlyReportBuilder.buildShiftBreakdown] — and nothing here multiplies hours
 * by a rate, so the two screens cannot disagree about the same month.
 */
object OrbitBuilder {

    /**
     * @param today the date in the work time zone; it decides the edition only.
     * @return null when the year has too few shifts for an Orbit to exist.
     */
    fun build(
        inputs: OrbitInputs,
        today: LocalDate,
        options: OrbitBuildOptions = OrbitBuildOptions(),
    ): OrbitYear? {
        val settings = inputs.settings
        val zone = WorkTimezone.zoneFor(settings)
        val window = OrbitYearWindow.of(inputs.year, zone)
        val facts = facts(inputs, window, zone)
        if (!OrbitAvailability.isEligible(facts.size)) return null

        val rules = CompensationResolver.defaultRules(settings, inputs.profiles)
        val jobs = OrbitMetrics.jobs(facts, inputs.profiles)
        val persona = OrbitPersonas.assign(OrbitPersonas.statsOf(facts, jobs))

        return OrbitYear(
            year = inputs.year,
            edition = OrbitAvailability.editionOf(inputs.year, today),
            shiftCount = facts.size,
            bigNumber = OrbitMetrics.bigNumber(facts),
            workClock = OrbitMetrics.workClock(
                facts,
                OrbitMetrics.firstDayOfWeek(rules.weekendDays, rules.weekStartDay),
            ),
            payLadder = OrbitMetrics.payLadder(facts),
            offHours = OrbitMetrics.offHours(facts),
            topTasks = OrbitMetrics.topTasks(facts, inputs.tasks, jobs),
            raise = if (options.includeRaise) OrbitMetrics.raise(facts) else null,
            streaks = OrbitMetrics.streaks(facts),
            timeOff = OrbitMetrics.timeOff(inputs.leaveDays, inputs.year),
            commute = OrbitMetrics.commute(
                claims = inputs.refundClaims,
                refundsEnabled = settings.featuresTravelRefunds,
                currencyCode = settings.displayCurrencyCode(),
                from = window.from,
                to = window.to,
            ),
            favouriteClock = OrbitMetrics.favouriteClock(
                facts = facts,
                log = inputs.clockFaceLog,
                currentFace = settings.clockStyle,
                recentFaces = inputs.recentClockFaces,
                clockStylesEnabled = settings.featuresClockStyles,
            ),
            persona = OrbitPersonaCard(
                persona = persona.persona,
                value = persona.value,
                estimatedGross = PayByCurrency.ofShifts(facts.mapNotNull { it.pay }).forOrbitDisplay(),
            ),
            months = months(facts),
        )
    }

    /**
     * Eligibility and card count, for the dashboard card and the "What's new"
     * sequence.
     *
     * The count of a year's shifts is checked first, so an account that is not
     * eligible costs a filter and nothing else. One that is eligible is built in
     * full: which cards appear depends on the same pay classification the cards
     * themselves are drawn from, and a second, cheaper rule for that would be a
     * second answer to the same question.
     */
    fun summary(
        inputs: OrbitInputs,
        today: LocalDate,
        options: OrbitBuildOptions = OrbitBuildOptions(),
    ): OrbitSummary =
        build(inputs, today, options)?.summary()
            ?: OrbitSummary(
                year = inputs.year,
                edition = OrbitAvailability.editionOf(inputs.year, today),
                shiftCount = yearShiftCount(inputs),
                eligible = false,
                cardCount = 0,
            )

    /** Completed shifts that started inside the year. The figure eligibility is decided on. */
    fun yearShiftCount(inputs: OrbitInputs): Int {
        val window = OrbitYearWindow.of(inputs.year, WorkTimezone.zoneFor(inputs.settings))
        return yearShifts(inputs.shifts, window).size
    }

    private fun yearShifts(shifts: List<Shift>, window: OrbitYearWindow): List<Shift> =
        shifts
            .asSequence()
            // A shift that runs past midnight on 31 December belongs to the year
            // it started in, which is how the monthly reports assign shifts.
            .filter { it.isCompleted && it.startTime in window }
            .distinctBy { it.id }
            .sortedBy { it.startTime }
            .toList()

    /** One [OrbitShiftFacts] per year shift, in start order. */
    internal fun facts(
        inputs: OrbitInputs,
        window: OrbitYearWindow,
        zone: ZoneId,
    ): List<OrbitShiftFacts> {
        val settings = inputs.settings
        val profiles = inputs.profiles
        val premiumProfiles = inputs.premiumProfiles
        val yearShifts = yearShifts(inputs.shifts, window)
        if (yearShifts.isEmpty()) return emptyList()

        // The pay context: the year's employee shifts plus the week before it.
        val context = inputs.shifts
            .asSequence()
            .filter { it.isCompleted && !it.startTime.isBefore(window.contextFrom) && it.startTime.isBefore(window.to) }
            .distinctBy { it.id }
            .sortedBy { it.startTime }
            .toList()
            .employeePaidOnly()
        val weekOf = PayWeekContext(context)

        // One pass over the year, as the monthly report makes over a month: the
        // Israeli engine walks each pay week once instead of once per shift in it.
        val classifications = ShiftClassifier.classifyMonth(
            yearShifts.employeePaidOnly(), context, settings, profiles, premiumProfiles,
        )

        return yearShifts.map { shift ->
            val start = shift.startTime.atZone(zone)
            if (!shift.isEmployeePaid) {
                // Project time is tracked, not paid as wages. Its hours count on
                // card 1 and in the rankings; no pay card reads it.
                return@map OrbitShiftFacts(
                    shift = shift,
                    start = start,
                    workedMinutes = ShiftDurationCalculator.netMinutes(shift) ?: 0,
                )
            }
            val week = weekOf(shift)
            val resolved = CompensationResolver.resolveShiftCompensation(shift, settings, profiles)
            val classification = classifications[shift.id]
            val breakdown = MonthlyReportBuilder.buildShiftBreakdown(
                shift, settings, profiles, premiumProfiles, week, classification,
            )
            OrbitShiftFacts(
                shift = shift,
                start = start,
                workedMinutes = breakdown.workedMinutes,
                payableMinutes = breakdown.totalMinutes,
                categories = classification?.byCategory.orEmpty(),
                pay = PayrollCalculator.calculateShiftPayInContext(
                    shift, week, settings, profiles, premiumProfiles,
                ),
                profileId = resolved.profileId,
                profileName = resolved.profileName.takeIf { resolved.profileId != null },
                isNightShift = PayrollCalculator.isNightWorkShift(
                    shift, resolved.rules, WorkTimezone.zoneFor(resolved, settings),
                ),
            )
        }
    }

    private fun months(facts: List<OrbitShiftFacts>): List<OrbitMonthTotals> {
        val byMonth = facts.groupBy { it.date.month }
        return Month.entries.map { month ->
            val inMonth = byMonth[month].orEmpty()
            val employee = inMonth.filter { it.isEmployee }
            OrbitMonthTotals(
                month = month,
                shiftCount = inMonth.size,
                workedMinutes = inMonth.sumOf { it.workedMinutes },
                employeeWorkedMinutes = employee.sumOf { it.workedMinutes },
                employeePayableMinutes = employee.sumOf { it.payableMinutes },
                pay = PayByCurrency.ofShifts(employee.mapNotNull { it.pay }),
            )
        }
    }

    /**
     * Hands each shift the slice of the pay context its pay week can lie in.
     *
     * The engines read context for one thing: the shifts of the same pay week
     * that started earlier. A pay week is seven days, so those shifts all started
     * within the eight days before this one — eight, not seven, because a
     * profile's time zone may put its week boundary up to a day away from the
     * work zone's. Passing that slice instead of the whole year gives the same
     * answer and keeps a 400-shift year from being scanned 400 times.
     */
    private class PayWeekContext(private val sorted: List<Shift>) {
        private val starts = LongArray(sorted.size) { sorted[it].startTime.toEpochMilli() }

        operator fun invoke(shift: Shift): List<Shift> {
            val at = shift.startTime.toEpochMilli()
            val from = lowerBound(at - LOOKBACK_MILLIS)
            val to = lowerBound(at + 1)
            val slice = sorted.subList(from, to)
            // A shift the caller left out of the context still prices: alone, as
            // "no prior context known".
            return if (slice.any { it.id == shift.id }) slice else slice + shift
        }

        /** Index of the first start at or after [millis]. */
        private fun lowerBound(millis: Long): Int {
            var low = 0
            var high = starts.size
            while (low < high) {
                val mid = (low + high) ushr 1
                if (starts[mid] < millis) low = mid + 1 else high = mid
            }
            return low
        }

        private companion object {
            val LOOKBACK_MILLIS: Long = Duration.ofDays(8).toMillis()
        }
    }
}
