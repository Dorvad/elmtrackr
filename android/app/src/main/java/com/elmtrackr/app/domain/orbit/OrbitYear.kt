package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.RefundProvider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month

/**
 * One year at work, as ElmTrackr Orbit tells it.
 *
 * A value, not a screen: every field is a number, a date, an enum or the user's
 * own data (a task name, a job name). No sentence lives here — the viewer writes
 * the copy per language from these.
 *
 * Cards 1, 2, 7 and 11 are always present; the others are null when their
 * condition fails, and [cards] is the sequence a person actually sees. The
 * progress bar has one segment per entry of [cards], so a skipped card never
 * leaves a gap.
 *
 * Built by [OrbitBuilder] and never stored. It is recalculated on every opening,
 * so a corrected shift shows up at once and "so far" keeps filling in through
 * December.
 */
data class OrbitYear(
    val year: Int,
    val edition: OrbitEdition,
    /** Year shifts: completed, started inside the year, employee and project alike. */
    val shiftCount: Int,
    val bigNumber: OrbitBigNumber,
    val workClock: OrbitWorkClock,
    val payLadder: OrbitPayLadder?,
    val offHours: OrbitOffHours?,
    val topTasks: OrbitTopTasks?,
    val raise: OrbitRaise?,
    val streaks: OrbitStreaks,
    val timeOff: OrbitTimeOff?,
    val commute: OrbitCommute?,
    val favouriteClock: OrbitFavouriteClock?,
    val persona: OrbitPersonaCard,
    /**
     * The year month by month, January first.
     *
     * Not drawn by any card as it stands — card 7 has its own series. It is here
     * so Orbit can be checked against Reports: the employee figures in each entry
     * are the ones the Reports screen shows for that month, and a test holds the
     * two together.
     */
    val months: List<OrbitMonthTotals>,
) {
    /** The cards this user sees, in their fixed order. */
    val cards: List<OrbitCardId>
        get() = buildList {
            add(OrbitCardId.BIG_NUMBER)
            add(OrbitCardId.WORK_CLOCK)
            if (payLadder != null) add(OrbitCardId.PAY_LADDER)
            if (offHours != null) add(OrbitCardId.OFF_HOURS)
            if (topTasks != null) add(OrbitCardId.TOP_TASKS)
            if (raise != null) add(OrbitCardId.RAISE)
            add(OrbitCardId.STREAKS)
            if (timeOff != null) add(OrbitCardId.TIME_OFF)
            if (commute != null) add(OrbitCardId.COMMUTE)
            if (favouriteClock != null) add(OrbitCardId.FAVOURITE_CLOCK)
            add(OrbitCardId.PERSONA)
        }

    /** What the dashboard card and the Reports archive need, without the cards themselves. */
    fun summary(): OrbitSummary = OrbitSummary(
        year = year,
        edition = edition,
        shiftCount = shiftCount,
        eligible = true,
        cardCount = cards.size,
        cards = cards,
        persona = persona.persona,
        workedMinutes = bigNumber.workedMinutes,
    )
}

/** The cards in the order they are shown. The order never changes; cards only drop out. */
enum class OrbitCardId {
    BIG_NUMBER,
    WORK_CLOCK,
    PAY_LADDER,
    OFF_HOURS,
    TOP_TASKS,
    RAISE,
    STREAKS,
    TIME_OFF,
    COMMUTE,
    FAVOURITE_CLOCK,
    PERSONA,
}

/**
 * Whether the year is still being written.
 *
 * [SO_FAR] until 31 December of the year itself, [FINAL] from 1 January.
 */
enum class OrbitEdition { SO_FAR, FINAL }

/**
 * Eligibility and size, for the entry points that do not draw a card.
 *
 * [cardCount] is zero when the user is not [eligible]: there is no sequence to
 * count, and [cards] is empty and [persona] null for the same reason.
 */
data class OrbitSummary(
    val year: Int,
    val edition: OrbitEdition,
    val shiftCount: Int,
    val eligible: Boolean,
    val cardCount: Int,
    /**
     * Which cards [cardCount] counts. An entry point promises "11 cards" and the
     * viewer then has to show eleven, so a surface that announces the number narrows
     * this to the cards its build draws and counts those ([drawing]).
     */
    val cards: List<OrbitCardId> = emptyList(),
    /** Card 11's persona, which the Reports archive names beside the year. */
    val persona: OrbitPersona? = null,
    /** Card 1's total: worked minutes over every year shift. */
    val workedMinutes: Int = 0,
) {
    /** `cards × 8 seconds`, rounded up to a whole minute. */
    val viewingMinutes: Int
        get() = (cardCount * OrbitThresholds.SECONDS_PER_CARD + 59) / 60

    /** Rounded down, as card 1 shows it. */
    val workedHours: Int get() = workedMinutes / 60

    /** This summary counted over [drawn] only: the cards a viewer will actually show. */
    fun drawing(drawn: Set<OrbitCardId>): OrbitSummary {
        val shown = cards.filter { it in drawn }
        return copy(cards = shown, cardCount = shown.size)
    }
}

/**
 * One calendar month of the year.
 *
 * [workedMinutes] counts every year shift, as card 1 does. The `employee` figures
 * and [pay] leave project time out, exactly as Reports does: project hours are
 * paid by the project's fee and are not wages.
 */
data class OrbitMonthTotals(
    val month: Month,
    val shiftCount: Int,
    val workedMinutes: Int,
    val employeeWorkedMinutes: Int,
    /** `MonthlyReport.totalMinutes` for the same month. */
    val employeePayableMinutes: Int,
    /** `sumMonthlyPay(...).grossByCurrency` for the same month. */
    val pay: PayByCurrency,
)

// ── Card 1 ────────────────────────────────────────────────────────────────────

data class OrbitBigNumber(
    /** Worked minutes over every year shift, employee and project. */
    val workedMinutes: Int,
    val shiftCount: Int,
    /** Null when the total is too small for any comparison to read well. */
    val comparison: OrbitComparison?,
) {
    /** Rounded down: the card never credits an hour that was not finished. */
    val hours: Int get() = workedMinutes / 60
}

// ── Card 2 ────────────────────────────────────────────────────────────────────

data class OrbitWorkClock(
    /** Median start time of day, in the work time zone. */
    val usualClockIn: LocalTime,
    val heatmap: OrbitHeatmap,
    /** The two-hour stretch in which the most shifts started. */
    val busiestStartWindow: OrbitHourWindow,
)

/**
 * The week by hour.
 *
 * [minutes] and [levels] are `[row][hour]`, the row being an index into [days].
 * A level is 0 for an hour never worked and 1–5 otherwise.
 */
data class OrbitHeatmap(
    /** Row order: the first day of the user's working week first. */
    val days: List<DayOfWeek>,
    val minutes: List<List<Int>>,
    val levels: List<List<Int>>,
) {
    companion object {
        const val HOURS = 24
        const val MAX_LEVEL = 5
    }
}

/** [startHour] inclusive to [endHour] exclusive, on a 24-hour clock. May wrap midnight. */
data class OrbitHourWindow(
    val startHour: Int,
    val endHour: Int,
    val shiftCount: Int,
)

// ── Card 3 ────────────────────────────────────────────────────────────────────

data class OrbitPayLadder(
    /** Highest rate first. At most five. */
    val rows: List<OrbitPayLadderRow>,
    /** The rate above 100% with the most time, which the headline names. */
    val headline: OrbitPayLadderRow,
)

/**
 * One rung: the minutes paid at [percent] of the base rate.
 *
 * [percent] is null on the merged "other" rung, which gathers the least-used
 * rates above 100% when there are more rates than rungs.
 */
data class OrbitPayLadderRow(
    val percent: Int?,
    val minutes: Int,
) {
    val isOther: Boolean get() = percent == null
    val hours: Int get() = minutes / 60
}

// ── Card 4 ────────────────────────────────────────────────────────────────────

/** A tile is null when its count is zero; the card is absent when all three are. */
data class OrbitOffHours(
    val restDays: OrbitOffHoursTile?,
    val holidays: OrbitOffHoursTile?,
    val nights: OrbitOffHoursTile?,
)

data class OrbitOffHoursTile(
    val shiftCount: Int,
    /**
     * The estimated money those shifts earned above the base rate.
     *
     * Null when it cannot be shown: no rate is set, nothing was earned above the
     * base, or the year spans more currencies than the card has lines for.
     */
    val premium: PayByCurrency?,
)

// ── Card 5 ────────────────────────────────────────────────────────────────────

enum class OrbitRankingMode { TASKS, JOBS }

data class OrbitTopTasks(
    val mode: OrbitRankingMode,
    /** Most hours first. At most five, never fewer than two. */
    val entries: List<OrbitRankedEntry>,
)

/**
 * A task or a job, with the look it has everywhere else in the app.
 *
 * [name] is the user's own text. It is null only for a job with no profile behind
 * it — the legacy single-job set-up — which the UI names with its usual fallback.
 * [color] is null when none was ever chosen, and the UI falls back there too.
 */
data class OrbitRankedEntry(
    val id: String?,
    val name: String?,
    val icon: String?,
    val color: String?,
    val workedMinutes: Int,
    val shiftCount: Int,
) {
    val hours: Int get() = workedMinutes / 60
}

// ── Card 6 ────────────────────────────────────────────────────────────────────

data class OrbitRaise(
    val profileId: String,
    val profileName: String,
    /** The date of the first shift at the new rate. */
    val date: LocalDate,
    val oldRate: Double,
    val newRate: Double,
    val currencyCode: String,
    /** What the difference has been worth across every shift since [date]. */
    val valueSince: Double,
    /** The profile's rate through the year, one entry per change, for the step chart. */
    val steps: List<OrbitRateStep>,
)

data class OrbitRateStep(
    val date: LocalDate,
    val rate: Double,
)

// ── Card 7 ────────────────────────────────────────────────────────────────────

data class OrbitStreaks(
    val longestStreak: OrbitDayRun,
    val busiestMonth: Month,
    /** Worked minutes per month, January first, for the 12-month chart. */
    val monthlyWorkedMinutes: List<Int>,
    /** Null when the user never went a day without a shift between first and last. */
    val longestBreak: OrbitDayRun?,
) {
    /**
     * A one-day "streak" is not a streak, so the card leads with the busiest
     * month instead.
     */
    val headline: OrbitStreaksHeadline
        get() = if (longestStreak.days > 1) OrbitStreaksHeadline.STREAK else OrbitStreaksHeadline.BUSIEST_MONTH
}

enum class OrbitStreaksHeadline { STREAK, BUSIEST_MONTH }

/** [days] consecutive calendar days, [start] and [end] inclusive. */
data class OrbitDayRun(
    val days: Int,
    val start: LocalDate,
    val end: LocalDate,
)

// ── Card 8 ────────────────────────────────────────────────────────────────────

data class OrbitTimeOff(
    /** Distinct dates, earliest first. */
    val vacationDates: List<LocalDate>,
    val sickDates: List<LocalDate>,
    /** The longest run of consecutive vacation dates. Null with no vacation at all. */
    val longestGetaway: OrbitDayRun?,
)

// ── Card 9 ────────────────────────────────────────────────────────────────────

data class OrbitCommute(
    val totalAmount: Double,
    /**
     * A refund claim carries no currency of its own, so this is the settings
     * currency — the one the refunds form labels the same amounts with.
     */
    val currencyCode: String,
    val rideCount: Int,
    /** Most rides first. Providers never used are absent. */
    val byProvider: List<OrbitProviderRides>,
    val toWork: Int,
    val fromWork: Int,
)

data class OrbitProviderRides(
    val provider: RefundProvider,
    val rides: Int,
)

// ── Card 10 ───────────────────────────────────────────────────────────────────

data class OrbitFavouriteClock(
    val face: ClockStyle,
    /**
     * Minutes worked with [face] on the clock, from the log. Null when
     * [approximate]: the log covers too little of the year to quote a figure.
     */
    val loggedMinutes: Int?,
    /**
     * True when the favourite was inferred from the current setting rather than
     * read from the log. The copy must not claim a number of hours then.
     */
    val approximate: Boolean,
    /** Up to two. */
    val runnerUps: List<OrbitClockRunnerUp>,
    /** Evolution faces only: how many stages the creature reached across the year. */
    val evolutionGrowths: Int?,
) {
    val loggedHours: Int? get() = loggedMinutes?.let { it / 60 }
}

/** [loggedMinutes] is null for a runner-up taken from the recent-faces list rather than the log. */
data class OrbitClockRunnerUp(
    val face: ClockStyle,
    val loggedMinutes: Int?,
)

// ── Card 11 ───────────────────────────────────────────────────────────────────

data class OrbitPersonaCard(
    val persona: OrbitPersona,
    /**
     * The figure the persona's one-line description quotes: a percentage for
     * [OrbitPersona.WEEKEND_WARRIOR], hours for [OrbitPersona.OVERTIME_CLIMBER], a
     * job count for [OrbitPersona.JUGGLER], minutes for [OrbitPersona.METRONOME], an
     * hour of day for [OrbitPersona.NIGHT_OWL] and [OrbitPersona.EARLY_BIRD], and
     * the shift count for [OrbitPersona.STEADY_HAND].
     */
    val value: Int,
    /**
     * Estimated gross for the year, for the share image when the user turns
     * "Hide pay amounts" off. Null when there is nothing that may be shown.
     */
    val estimatedGross: PayByCurrency?,
)
