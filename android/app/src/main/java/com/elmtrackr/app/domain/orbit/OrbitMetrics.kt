package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.AbsenceType
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CompensationProfile
import com.elmtrackr.app.domain.model.PayBracket
import com.elmtrackr.app.domain.model.PayBucket
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.PayCategory
import com.elmtrackr.app.domain.model.RefundClaim
import com.elmtrackr.app.domain.model.RefundDirection
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.ShiftPayBreakdown
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.toJsDay
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Every number Orbit decides by, in one place.
 *
 * All of them are proposals to be tuned against real histories from internal
 * testers before release. None is a rule of pay: changing one changes which card
 * or persona a person sees, never an amount.
 */
object OrbitThresholds {
    /** Year shifts needed for Orbit to exist at all. Below it there is no entry point. */
    const val ELIGIBLE_MIN_SHIFTS = 10

    /** Seconds a card stays up before auto-advancing; also the viewing-time estimate. */
    const val SECONDS_PER_CARD = 8

    /** Money lines a card has room for. With more currencies the line is left out. */
    const val MAX_CURRENCY_LINES = 2

    /** Card 3: minutes above the base rate before a ladder is worth drawing. */
    const val PAY_LADDER_MIN_PREMIUM_MINUTES = 60
    const val PAY_LADDER_MAX_ROWS = 5

    /** Cards 5 and 10: how many entries a ranking shows. */
    const val TOP_ENTRIES = 5

    /** Card 5: a job counts once it carries this share of the year's employee hours. */
    const val JOBS_MODE_MIN_SHARE = 0.10

    /** Card 6: the smallest rate change that reads as a raise rather than as rounding. */
    const val RAISE_MIN_INCREASE = 0.01

    /** Card 10: below this share of the year logged, the favourite is only inferred. */
    const val CLOCK_LOG_MIN_COVERAGE = 0.50

    /** Card 10: a runner-up needs ten hours on the clock. */
    const val RUNNER_UP_MIN_MINUTES = 600
    const val RUNNER_UP_COUNT = 2

    // Card 11, in rule order.
    const val JUGGLER_MIN_JOBS = 3
    const val JUGGLER_MAX_DOMINANT_SHARE = 0.70
    const val NIGHT_OWL_MIN_SHARE = 0.40
    const val WEEKEND_WARRIOR_MIN_SHARE = 0.25
    const val OVERTIME_CLIMBER_MIN_SHARE = 0.12
    const val EARLY_BIRD_MIN_SHARE = 0.50
    const val METRONOME_MIN_SHIFTS = 30
    const val METRONOME_MAX_IQR_MINUTES = 20.0
}

/**
 * One year shift with everything Orbit knows about it.
 *
 * Built once by [OrbitBuilder] so each card reads a list of these rather than
 * going back to the pay engine. The pay fields are the engine's own output,
 * untouched; nothing downstream re-derives them.
 *
 * The defaults are what a project shift has — time, and nothing on the pay side —
 * which is also what lets a card that only reads dates and minutes be tested with
 * three-line fixtures.
 */
internal data class OrbitShiftFacts(
    val shift: Shift,
    /** Clock-in, in the work time zone. Every calendar question is asked of this. */
    val start: ZonedDateTime,
    /** Clock time less breaks, before rounding or a minimum-shift floor. */
    val workedMinutes: Int,
    /** What pay is derived from. Zero for project time. */
    val payableMinutes: Int = 0,
    /** The pay rules' classification of [payableMinutes]. Needs no hourly rate. */
    val categories: Map<PayCategory, Int> = emptyMap(),
    /** Null for project time, and for employee time with no rate set. */
    val pay: ShiftPayBreakdown? = null,
    /** The job the shift resolved to. Null for project time and for the legacy single-job set-up. */
    val profileId: String? = null,
    val profileName: String? = null,
    val isNightShift: Boolean = false,
) {
    val date: LocalDate get() = start.toLocalDate()
    val isEmployee: Boolean get() = shift.isEmployeePaid

    /**
     * Minute of the day the shift started, with the small hours counted as the
     * end of the previous evening (24:00–28:00). Without that a night worker's
     * starts straddle midnight and their median lands in the afternoon.
     */
    val lateNightStartMinute: Int
        get() {
            val minute = start.hour * 60 + start.minute
            return if (minute < OrbitMath.LATE_NIGHT_END_MINUTE) minute + OrbitMath.MINUTES_PER_DAY else minute
        }

    val weekendBucketMinutes: Int
        get() = categories.entries.sumOf { if (it.key.bucket == PayBucket.WEEKEND) it.value else 0 }

    /**
     * Payable minutes above the base rate.
     *
     * Read from the priced brackets when there are any. With no rate there are
     * none, and the classification stands in: every category but REGULAR is one
     * the rules pay a premium for.
     */
    val premiumRateMinutes: Int
        get() = pay?.brackets
            ?.sumOf { if (OrbitMath.percentOf(it.multiplier) > 100) it.minutes else 0 }
            ?: categories.entries.sumOf { if (it.key != PayCategory.REGULAR) it.value else 0 }
}

/** A job and the share of the year's employee hours it carried. */
internal data class OrbitJob(
    val entry: OrbitRankedEntry,
    val share: Double,
)

/**
 * One function per card.
 *
 * Each takes plain lists and returns that card's model, or null when the card's
 * condition fails. None of them prices anything: money arrives inside
 * [OrbitShiftFacts.pay], already calculated by the engine Reports uses.
 */
internal object OrbitMetrics {

    /** The Evolution pack. Its faces grow a stage an hour; see card 10. */
    val EVOLUTION_FACES: Set<ClockStyle> =
        setOf(ClockStyle.FERN, ClockStyle.EMBER, ClockStyle.DROPLET, ClockStyle.SPARK)

    /** Hours of work the final form takes: `EVOLUTION_FINAL_STAGE` in the UI layer. */
    const val EVOLUTION_FINAL_STAGE = 8

    // ── Card 1 ────────────────────────────────────────────────────────────────

    fun bigNumber(facts: List<OrbitShiftFacts>): OrbitBigNumber {
        val worked = facts.sumOf { it.workedMinutes }
        return OrbitBigNumber(
            workedMinutes = worked,
            shiftCount = facts.size,
            comparison = OrbitComparisons.pick(worked / 60),
        )
    }

    // ── Card 2 ────────────────────────────────────────────────────────────────

    /** @param firstDay the row the heatmap starts on; see [firstDayOfWeek]. */
    fun workClock(facts: List<OrbitShiftFacts>, firstDay: DayOfWeek): OrbitWorkClock {
        val median = OrbitMath.median(facts.map { it.lateNightStartMinute })
        val usual = LocalTime.ofSecondOfDay(
            (Math.floorMod(median.roundToInt(), OrbitMath.MINUTES_PER_DAY) * 60).toLong(),
        )
        return OrbitWorkClock(
            usualClockIn = usual,
            heatmap = heatmap(facts, firstDay),
            busiestStartWindow = busiestStartWindow(facts),
        )
    }

    /**
     * The week by hour.
     *
     * Counts clock time: a break is recorded as a length, not as a time of day,
     * so there is no hour to take it out of. The grid therefore sums to elapsed
     * minutes rather than to worked minutes, which is the right reading for a
     * picture of *when* the person was at work.
     */
    fun heatmap(facts: List<OrbitShiftFacts>, firstDay: DayOfWeek): OrbitHeatmap {
        val days = (0L until 7L).map { firstDay.plus(it) }
        val row = days.withIndex().associate { (index, day) -> day to index }
        val grid = Array(7) { IntArray(OrbitHeatmap.HOURS) }
        for (fact in facts) {
            val end = fact.shift.endTime?.atZone(fact.start.zone) ?: continue
            var cursor = fact.start
            while (cursor.isBefore(end)) {
                val nextHour = cursor.truncatedTo(ChronoUnit.HOURS).plusHours(1)
                val chunkEnd = if (nextHour.isBefore(end)) nextHour else end
                grid[row.getValue(cursor.dayOfWeek)][cursor.hour] +=
                    Duration.between(cursor, chunkEnd).toMinutes().toInt()
                cursor = chunkEnd
            }
        }

        // The 0th, 25th, 50th, 75th and 90th percentiles of the hours that were
        // worked at all. A cell's level is how many of them it reaches, so the
        // quietest worked hour is level 1 and an empty one is the only level 0.
        val nonEmpty = grid.flatMap { hours -> hours.filter { it > 0 } }.sorted()
        val cuts = LEVEL_PERCENTILES.map { OrbitMath.percentile(nonEmpty, it) }
        return OrbitHeatmap(
            days = days,
            minutes = grid.map { it.toList() },
            levels = grid.map { hours ->
                hours.map { value -> if (value <= 0) 0 else cuts.count { cut -> value >= cut } }
            },
        )
    }

    private val LEVEL_PERCENTILES = listOf(0.0, 0.25, 0.50, 0.75, 0.90)

    /** The two-hour window with the most clock-ins. On a tie, the earlier one. */
    fun busiestStartWindow(facts: List<OrbitShiftFacts>): OrbitHourWindow {
        val perHour = IntArray(OrbitHeatmap.HOURS)
        facts.forEach { perHour[it.start.hour]++ }
        val best = (0 until OrbitHeatmap.HOURS).maxByOrNull { hour ->
            perHour[hour] + perHour[(hour + 1) % OrbitHeatmap.HOURS]
        } ?: 0
        return OrbitHourWindow(
            startHour = best,
            endHour = (best + 2) % OrbitHeatmap.HOURS,
            shiftCount = perHour[best] + perHour[(best + 1) % OrbitHeatmap.HOURS],
        )
    }

    /**
     * The day the heatmap's first row shows: the first working day after the
     * weekend.
     *
     * For Israel's Friday–Saturday weekend that is Sunday, so the rows run Sunday
     * to Saturday; for a Saturday–Sunday weekend it is Monday. With no weekend
     * configured there is nothing to follow, and the pay week's own first day is
     * used.
     *
     * @param weekendDays and [weekStartDay] in the JS encoding the rules use, 0=Sun … 6=Sat.
     */
    fun firstDayOfWeek(weekendDays: List<Int>, weekStartDay: Int): DayOfWeek {
        val weekend = weekendDays.filter { it in 0..6 }.toSet()
        val anchor = weekStartDay.coerceIn(0, 6)
        val afterWeekend = (0 until 7)
            .map { (anchor + it) % 7 }
            .firstOrNull { day -> day !in weekend && Math.floorMod(day - 1, 7) in weekend }
        val jsDay = afterWeekend ?: anchor
        return DayOfWeek.entries.first { it.toJsDay() == jsDay }
    }

    // ── Card 3 ────────────────────────────────────────────────────────────────

    fun payLadder(facts: List<OrbitShiftFacts>): OrbitPayLadder? {
        val byPercent = sortedMapOf<Int, Int>()
        for (fact in facts) {
            for (bracket in fact.pay?.brackets.orEmpty()) {
                // The tier's own multiplier, never `rate`: `rate` can carry a share
                // of the night premium, which would print a percentage no rule in
                // the profile names.
                val percent = OrbitMath.percentOf(bracket.multiplier)
                byPercent[percent] = (byPercent[percent] ?: 0) + bracket.minutes
            }
        }
        val above = byPercent.entries
            .filter { it.key > 100 && it.value > 0 }
            .map { OrbitPayLadderRow(it.key, it.value) }
        if (above.sumOf { it.minutes } < OrbitThresholds.PAY_LADDER_MIN_PREMIUM_MINUTES) return null
        val base = byPercent.entries
            .filter { it.key <= 100 && it.value > 0 }
            .map { OrbitPayLadderRow(it.key, it.value) }

        val byVolume = above.sortedWith(
            compareByDescending<OrbitPayLadderRow> { it.minutes }.thenByDescending { it.percent },
        )
        val headline = byVolume.first()
        val highestFirst = compareByDescending<OrbitPayLadderRow> { it.percent }

        val rows = if (above.size + base.size <= OrbitThresholds.PAY_LADDER_MAX_ROWS) {
            (above + base).sortedWith(highestFirst)
        } else {
            // One rung is given up to "other", and it takes the least-used rates
            // above 100% — the headline rate is the most used, so it always stays.
            val named = maxOf(1, OrbitThresholds.PAY_LADDER_MAX_ROWS - base.size - 1)
            val kept = byVolume.take(named).sortedWith(highestFirst)
            val other = OrbitPayLadderRow(percent = null, minutes = byVolume.drop(named).sumOf { it.minutes })
            kept + other + base.sortedWith(highestFirst)
        }
        return OrbitPayLadder(rows = rows, headline = headline)
    }

    // ── Card 4 ────────────────────────────────────────────────────────────────

    private val REST_CATEGORIES =
        setOf(PayCategory.WEEKEND, PayCategory.WEEKLY_REST, PayCategory.WEEKLY_REST_OVERTIME)
    private val HOLIDAY_CATEGORIES =
        setOf(PayCategory.HOLIDAY, PayCategory.PREMIUM, PayCategory.HOLIDAY_OVERTIME)

    fun offHours(facts: List<OrbitShiftFacts>): OrbitOffHours? {
        val employee = facts.filter { it.isEmployee }
        // A shift the user marked as a special day is a holiday shift, whatever the
        // engine calls its minutes. The Israeli engine prices a marked day as weekly
        // rest, so going by category alone would count it on the rest-day tile, put
        // its premium there, and leave the holiday tile with a count and no money.
        val holidays = employee.filter { it.isMarkedHoliday || it.hasMinutesIn(HOLIDAY_CATEGORIES) }
        val rest = employee.filter { !it.isMarkedHoliday && it.hasMinutesIn(REST_CATEGORIES) }
        val nights = employee.filter { it.isNightShift }

        // Uplift is taken from the bucket's own brackets only. Overtime worked
        // during weekly rest is booked to overtime by the engine: the shift is a
        // rest-day shift, but that bracket's money is overtime money and showing
        // it here as well would show it twice.
        val restTile = tile(rest.size, rest.upliftIn(PayBucket.WEEKEND))
        val holidayTile = tile(
            holidays.size,
            holidays.upliftIn(PayBucket.HOLIDAY) +
                holidays.filter { it.isMarkedHoliday }.upliftIn(PayBucket.WEEKEND),
        )
        val nightTile = tile(
            nights.size,
            PayByCurrency.from(nights.mapNotNull { fact -> fact.pay?.let { it.currencyCode to it.nightGross } }),
        )
        if (restTile == null && holidayTile == null && nightTile == null) return null
        return OrbitOffHours(restDays = restTile, holidays = holidayTile, nights = nightTile)
    }

    private val OrbitShiftFacts.isMarkedHoliday: Boolean
        get() = shift.isSpecialDay && !shift.forceRegularRate

    private fun tile(count: Int, premium: PayByCurrency): OrbitOffHoursTile? =
        if (count == 0) null else OrbitOffHoursTile(count, premium.forOrbitDisplay())

    private fun OrbitShiftFacts.hasMinutesIn(set: Set<PayCategory>): Boolean =
        categories.any { (category, minutes) -> minutes > 0 && category in set }

    private fun List<OrbitShiftFacts>.upliftIn(bucket: PayBucket): PayByCurrency =
        PayByCurrency.from(
            mapNotNull { fact ->
                val pay = fact.pay ?: return@mapNotNull null
                pay.currencyCode to pay.brackets
                    .filter { it.category.bucket == bucket }
                    .sumOf { uplift(it) }
            },
        )

    /**
     * The money a bracket earned above what the same minutes earn at 100%.
     *
     * Taken as the tier's share of the bracket's own amount, `(multiplier − 1) ÷
     * rate`, rather than by pricing the minutes again at the base rate. The two
     * agree when no night premium is blended in; when one is, this leaves it out,
     * because the night tile reports that money as `nightGross`.
     */
    fun uplift(bracket: PayBracket): Double {
        if (bracket.rate <= 0.0 || bracket.multiplier <= 1.0) return 0.0
        return bracket.amount * (bracket.multiplier - 1.0) / bracket.rate
    }

    // ── Card 5 ────────────────────────────────────────────────────────────────

    fun topTasks(
        facts: List<OrbitShiftFacts>,
        tasks: List<Task>,
        jobs: List<OrbitJob>,
    ): OrbitTopTasks? {
        val (mode, ranked) = if (jobsModeActive(jobs)) {
            OrbitRankingMode.JOBS to jobs.map { it.entry }
        } else {
            OrbitRankingMode.TASKS to rankedTasks(facts, tasks)
        }
        if (ranked.size < 2) return null
        return OrbitTopTasks(mode, ranked.take(OrbitThresholds.TOP_ENTRIES))
    }

    /**
     * Worked minutes per task, most first.
     *
     * Keyed the way the monthly task report keys them: by id, or by the name
     * snapshot when the shift has no id. A shift with neither is left out.
     */
    fun rankedTasks(facts: List<OrbitShiftFacts>, tasks: List<Task>): List<OrbitRankedEntry> {
        val live = tasks.associateBy { it.id }
        return facts
            .groupBy { fact ->
                fact.shift.taskId?.let { "id:$it" }
                    ?: fact.shift.taskNameSnapshot?.trim()?.takeIf { it.isNotEmpty() }
                        ?.let { "name:${it.lowercase()}" }
            }
            .mapNotNull { (key, group) ->
                if (key == null) return@mapNotNull null
                val taskId = group.first().shift.taskId
                val task = taskId?.let { live[it] }
                // The task as it is now when it still exists; otherwise as the most
                // recent shift remembered it.
                val latest = group.sortedByDescending { it.shift.startTime }
                val name = task?.name
                    ?: latest.firstNotNullOfOrNull { it.shift.taskNameSnapshot?.trim()?.takeIf(String::isNotEmpty) }
                    ?: return@mapNotNull null
                OrbitRankedEntry(
                    id = taskId,
                    name = name,
                    icon = task?.icon ?: latest.firstNotNullOfOrNull { it.shift.taskIconSnapshot },
                    color = task?.color,
                    workedMinutes = group.sumOf { it.workedMinutes },
                    shiftCount = group.size,
                )
            }
            .filter { it.workedMinutes > 0 }
            .sortedWith(ranking)
    }

    /**
     * The year's jobs, most hours first, each with its share of employee hours.
     *
     * Project time is not a job: it has no compensation profile behind it, so it
     * is counted neither in a job's hours nor in the total the shares are of.
     */
    fun jobs(facts: List<OrbitShiftFacts>, profiles: List<CompensationProfile>): List<OrbitJob> {
        val employee = facts.filter { it.isEmployee }
        val total = employee.sumOf { it.workedMinutes }
        if (total <= 0) return emptyList()
        return employee
            .groupBy { it.profileId }
            .map { (profileId, group) ->
                val profile = profileId?.let { id -> profiles.firstOrNull { it.id == id || it.remoteId == id } }
                OrbitRankedEntry(
                    id = profileId,
                    // The profile as it is now, else as the shifts remember it. A
                    // job with no profile at all has no name of its own.
                    name = profile?.name ?: profileId?.let { group.firstNotNullOfOrNull { it.profileName } },
                    icon = profile?.icon,
                    color = profile?.color,
                    workedMinutes = group.sumOf { it.workedMinutes },
                    shiftCount = group.size,
                )
            }
            .filter { it.workedMinutes > 0 }
            .sortedWith(ranking)
            .map { OrbitJob(it, it.workedMinutes.toDouble() / total) }
    }

    /** True when at least two jobs each carry a real share of the year. */
    fun jobsModeActive(jobs: List<OrbitJob>): Boolean =
        jobs.count { it.share >= OrbitThresholds.JOBS_MODE_MIN_SHARE } >= 2

    /** Most minutes first; then by name, so a tie does not reorder between openings. */
    private val ranking = compareByDescending<OrbitRankedEntry> { it.workedMinutes }
        .thenBy { it.name?.lowercase().orEmpty() }
        .thenBy { it.id.orEmpty() }

    // ── Card 6 ────────────────────────────────────────────────────────────────

    /**
     * The first rate increase of the year, on the profile where it was worth most.
     *
     * Rates are read from each shift's compensation snapshot, which is the only
     * record of what a profile paid on a given day — the profile itself holds
     * today's rate only. That is also the card's weakness: a snapshot is rebuilt
     * when a shift is saved in the editor, so a February shift corrected in May,
     * after a March raise, carries the new rate and would date the raise to
     * February. Shifts edited after the next shift of the same job began are
     * therefore left out of the search for the date. They still count toward the
     * value once a raise is found.
     *
     * A profile with no snapshot on either side of a change shows nothing: with
     * only today's rate to go on there is no "before".
     */
    fun raise(facts: List<OrbitShiftFacts>): OrbitRaise? =
        facts
            .filter { it.isEmployee }
            .groupBy { it.shift.compensationProfileId ?: it.shift.compensationSnapshot?.profileId }
            .mapNotNull { (profileId, group) -> profileId?.let { raiseFor(it, group) } }
            .maxByOrNull { it.valueSince }

    private const val RATE_EPSILON = 1e-9

    private fun raiseFor(profileId: String, group: List<OrbitShiftFacts>): OrbitRaise? {
        val ordered = group.sortedBy { it.shift.startTime }
        val rated = ordered.filter { (it.shift.compensationSnapshot?.baseHourlyRate ?: 0.0) > 0.0 }
        val untouched = rated.filterIndexed { index, fact ->
            val next = rated.getOrNull(index + 1) ?: return@filterIndexed true
            !fact.shift.updatedAt.isAfter(next.shift.startTime)
        }

        var raiseAt: OrbitShiftFacts? = null
        var oldRate = 0.0
        var newRate = 0.0
        val steps = mutableListOf<OrbitRateStep>()
        var previous: OrbitShiftFacts? = null
        for (fact in untouched) {
            val snapshot = fact.shift.compensationSnapshot ?: continue
            val rate = snapshot.baseHourlyRate ?: continue
            val before = previous?.shift?.compensationSnapshot
            val beforeRate = before?.baseHourlyRate
            if (before == null || beforeRate == null) {
                steps += OrbitRateStep(fact.date, rate)
            } else if (before.currencyCode != snapshot.currencyCode) {
                // A change of currency is a change of job terms, not a raise, and
                // the two rates cannot be compared. The chart starts again.
                steps += OrbitRateStep(fact.date, rate)
            } else {
                if (rate != beforeRate) steps += OrbitRateStep(fact.date, rate)
                // As a ratio, with a hair of slack: `50.0 * 1.01` is not exactly 50.5,
                // and a raise of exactly one percent has to count.
                val increase = (rate - beforeRate) / beforeRate
                if (raiseAt == null && increase >= OrbitThresholds.RAISE_MIN_INCREASE - RATE_EPSILON) {
                    raiseAt = fact
                    oldRate = beforeRate
                    newRate = rate
                }
            }
            previous = fact
        }
        val raised = raiseAt ?: return null
        val snapshot = raised.shift.compensationSnapshot ?: return null

        val difference = newRate - oldRate
        val valueSince = ordered
            .filter { !it.shift.startTime.isBefore(raised.shift.startTime) }
            .sumOf { fact ->
                fact.pay?.brackets.orEmpty().sumOf { it.minutes / 60.0 * it.multiplier * difference }
            }
        return OrbitRaise(
            profileId = profileId,
            profileName = raised.profileName ?: snapshot.profileName,
            date = raised.date,
            oldRate = oldRate,
            newRate = newRate,
            currencyCode = snapshot.currencyCode,
            valueSince = valueSince,
            steps = steps,
        )
    }

    // ── Card 7 ────────────────────────────────────────────────────────────────

    /** @throws NoSuchElementException with no shifts; the builder never calls it so. */
    fun streaks(facts: List<OrbitShiftFacts>): OrbitStreaks {
        val days = facts.map { it.date }.distinct().sorted()

        // Runs of consecutive worked days. `>=` on the comparison is what makes a
        // tie go to the later run.
        var best = OrbitDayRun(1, days.first(), days.first())
        var runStart = days.first()
        var longestBreak: OrbitDayRun? = null
        for (index in 1 until days.size) {
            val previous = days[index - 1]
            val day = days[index]
            val gap = ChronoUnit.DAYS.between(previous, day).toInt() - 1
            if (gap > 0) {
                runStart = day
                // Days with recorded leave are still part of a break: the question
                // is how long the person was away from the clock.
                if (longestBreak == null || gap >= longestBreak.days) {
                    longestBreak = OrbitDayRun(gap, previous.plusDays(1), day.minusDays(1))
                }
            }
            val length = ChronoUnit.DAYS.between(runStart, day).toInt() + 1
            if (length >= best.days) best = OrbitDayRun(length, runStart, day)
        }

        val perMonth = IntArray(12)
        facts.forEach { perMonth[it.date.monthValue - 1] += it.workedMinutes }
        val busiest = Month.of((0 until 12).maxByOrNull { perMonth[it] }!! + 1)
        return OrbitStreaks(
            longestStreak = best,
            busiestMonth = busiest,
            monthlyWorkedMinutes = perMonth.toList(),
            longestBreak = longestBreak,
        )
    }

    // ── Card 8 ────────────────────────────────────────────────────────────────

    fun timeOff(leaveDays: List<OrbitLeaveDay>, year: Int): OrbitTimeOff? {
        val inYear = leaveDays.filter { it.date.year == year }
        fun datesOf(type: AbsenceType) =
            inYear.filter { it.type == type }.map { it.date }.distinct().sorted()

        val vacation = datesOf(AbsenceType.VACATION)
        val sick = datesOf(AbsenceType.SICK)
        if (vacation.isEmpty() && sick.isEmpty()) return null
        return OrbitTimeOff(
            vacationDates = vacation,
            sickDates = sick,
            longestGetaway = longestRun(vacation),
        )
    }

    /** The longest run of consecutive dates in a sorted, distinct list. Earliest on a tie. */
    fun longestRun(dates: List<LocalDate>): OrbitDayRun? {
        if (dates.isEmpty()) return null
        var best = OrbitDayRun(1, dates.first(), dates.first())
        var runStart = dates.first()
        for (index in 1 until dates.size) {
            if (ChronoUnit.DAYS.between(dates[index - 1], dates[index]) != 1L) runStart = dates[index]
            val length = ChronoUnit.DAYS.between(runStart, dates[index]).toInt() + 1
            if (length > best.days) best = OrbitDayRun(length, runStart, dates[index])
        }
        return best
    }

    // ── Card 9 ────────────────────────────────────────────────────────────────

    /** @param from inclusive, [to] exclusive: the year in the work time zone. */
    fun commute(
        claims: List<RefundClaim>,
        refundsEnabled: Boolean,
        currencyCode: String,
        from: Instant,
        to: Instant,
    ): OrbitCommute? {
        if (!refundsEnabled) return null
        val inYear = claims.filter { !it.rideAt.isBefore(from) && it.rideAt.isBefore(to) }
        if (inYear.isEmpty()) return null
        return OrbitCommute(
            totalAmount = inYear.sumOf { it.amount },
            currencyCode = currencyCode,
            rideCount = inYear.size,
            byProvider = inYear
                .groupingBy { it.provider }
                .eachCount()
                .map { (provider, rides) -> OrbitProviderRides(provider, rides) }
                .sortedWith(compareByDescending<OrbitProviderRides> { it.rides }.thenBy { it.provider.ordinal }),
            toWork = inYear.count { it.direction == RefundDirection.TO_WORK },
            fromWork = inYear.count { it.direction == RefundDirection.FROM_WORK },
        )
    }

    // ── Card 10 ───────────────────────────────────────────────────────────────

    /**
     * @param log which face was on the clock for which shift, by shift id.
     * @param currentFace the face selected now, which unlogged time is credited to
     *   when the log covers too little of the year.
     * @param recentFaces the user's recency list, newest first; it fills the
     *   runner-up places the log cannot.
     */
    fun favouriteClock(
        facts: List<OrbitShiftFacts>,
        log: Map<String, ClockStyle>,
        currentFace: ClockStyle,
        recentFaces: List<ClockStyle>,
        clockStylesEnabled: Boolean,
    ): OrbitFavouriteClock? {
        if (!clockStylesEnabled) return null
        val total = facts.sumOf { it.workedMinutes }
        val logged = facts.filter { it.shift.id in log }
        val loggedMinutes = logged.sumOf { it.workedMinutes }
        val byFace: Map<ClockStyle, Int> = logged
            .groupBy { log.getValue(it.shift.id) }
            .mapValues { (_, group) -> group.sumOf { it.workedMinutes } }
        val mostFirst = compareByDescending<Map.Entry<ClockStyle, Int>> { it.value }.thenBy { it.key.ordinal }

        val approximate =
            total <= 0 || loggedMinutes < total * OrbitThresholds.CLOCK_LOG_MIN_COVERAGE
        if (!approximate) {
            val ranked = byFace.entries.sortedWith(mostFirst)
            val favourite = ranked.first().key
            return OrbitFavouriteClock(
                face = favourite,
                loggedMinutes = ranked.first().value,
                approximate = false,
                runnerUps = ranked.drop(1)
                    .filter { it.value >= OrbitThresholds.RUNNER_UP_MIN_MINUTES }
                    .take(OrbitThresholds.RUNNER_UP_COUNT)
                    .map { OrbitClockRunnerUp(it.key, it.value) },
                evolutionGrowths = growths(favourite, logged.filter { log[it.shift.id] == favourite }),
            )
        }

        // Too little of the year is logged to rank faces by hours — true of every
        // user in the first year, because logging starts with this release. The
        // unlogged time goes to the face on the clock today, which makes it the
        // favourite outright: under half the year is logged, so no logged face can
        // hold more than the unlogged remainder. No figure is quoted for it.
        val favourite = currentFace
        val fromLog = byFace.entries
            .filter { it.key != favourite && it.value >= OrbitThresholds.RUNNER_UP_MIN_MINUTES }
            .sortedWith(mostFirst)
            .map { OrbitClockRunnerUp(it.key, it.value) }
        val fromRecents = (listOf(currentFace) + recentFaces)
            .distinct()
            .filter { face -> face != favourite && fromLog.none { it.face == face } }
            .map { OrbitClockRunnerUp(it, loggedMinutes = null) }
        return OrbitFavouriteClock(
            face = favourite,
            loggedMinutes = null,
            approximate = true,
            runnerUps = (fromLog + fromRecents).take(OrbitThresholds.RUNNER_UP_COUNT),
            evolutionGrowths = growths(
                favourite,
                facts.filter { (log[it.shift.id] ?: currentFace) == favourite },
            ),
        )
    }

    /**
     * How many times an Evolution creature grew: a stage per whole hour of each
     * shift, to the final form. Null for any other face.
     */
    private fun growths(face: ClockStyle, shifts: List<OrbitShiftFacts>): Int? {
        if (face !in EVOLUTION_FACES) return null
        return shifts.sumOf { minOf(it.workedMinutes / 60, EVOLUTION_FINAL_STAGE) }
    }
}

/**
 * The currency rule, applied where a figure becomes showable.
 *
 * Money is never added across currencies. A card has room for two lines, so a
 * figure in one or two currencies is shown per currency; with three or more — or
 * with nothing earned — the line is left out, which null says.
 */
internal fun PayByCurrency.forOrbitDisplay(): PayByCurrency? =
    takeIf { it.isNotEmpty && it.currencies.size <= OrbitThresholds.MAX_CURRENCY_LINES }

/** The small amount of arithmetic the cards share. */
internal object OrbitMath {
    const val MINUTES_PER_DAY = 24 * 60

    /** Starts before 04:00 belong to the night before. */
    const val LATE_NIGHT_END_MINUTE = 4 * 60

    /**
     * A multiplier as the percentage a person reads, to the nearest 5.
     *
     * Grouping to 0.05 folds together tiers that differ only by floating-point
     * noise or by a stacked premium of a fraction of a percent.
     */
    fun percentOf(multiplier: Double): Int = (multiplier * 20).roundToInt() * 5

    /** The middle value; the mean of the two middle values for an even count. */
    fun median(values: List<Int>): Double {
        require(values.isNotEmpty()) { "median of nothing" }
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle].toDouble() else (sorted[middle - 1] + sorted[middle]) / 2.0
    }

    /** Nearest-rank percentile of an ascending list. Zero for an empty one. */
    fun percentile(sorted: List<Int>, fraction: Double): Int {
        if (sorted.isEmpty()) return 0
        val rank = ceil(fraction * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    /**
     * Q3 − Q1, with the quartiles interpolated linearly between neighbours.
     * Null with fewer than four values, where a quartile means nothing.
     */
    fun interquartileRange(values: List<Int>): Double? {
        if (values.size < 4) return null
        val sorted = values.sorted()
        return quantile(sorted, 0.75) - quantile(sorted, 0.25)
    }

    private fun quantile(sorted: List<Int>, fraction: Double): Double {
        val position = fraction * (sorted.size - 1)
        val lower = floor(position).toInt()
        val upper = minOf(lower + 1, sorted.size - 1)
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower)
    }
}
