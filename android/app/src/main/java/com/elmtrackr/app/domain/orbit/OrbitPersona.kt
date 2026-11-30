package com.elmtrackr.app.domain.orbit

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The one-word summary card 11 gives the year.
 *
 * Declared in the order the rules are tried: the first that matches is the
 * persona, so the order *is* the tie-break. [STEADY_HAND] matches everything and
 * is last.
 */
enum class OrbitPersona {
    /** Several jobs, none of them dominant. */
    JUGGLER,

    /** Much of the year's time came from shifts that began in the evening or at night. */
    NIGHT_OWL,

    /** A large share of the year was worked on rest days. */
    WEEKEND_WARRIOR,

    /** A large share of the paid time was above the base rate. */
    OVERTIME_CLIMBER,

    /** Most shifts started before the morning was properly under way. */
    EARLY_BIRD,

    /** Clocked in at almost the same minute, every time. */
    METRONOME,

    /** The fallback, and a compliment in its own right. */
    STEADY_HAND,
}

/**
 * The few totals the persona rules read.
 *
 * Plain numbers on purpose: each rule can then be tested by stating the numbers
 * it is about, without building a year of shifts that happens to produce them.
 */
internal data class OrbitPersonaStats(
    val shiftCount: Int,
    /** Worked minutes over every year shift. */
    val workedMinutes: Int,
    /**
     * Each job's share of employee hours, for the jobs that carry enough of the
     * year to count. Empty unless card 5 is ranking jobs.
     */
    val jobShares: List<Double> = emptyList(),
    /** Worked minutes of shifts that started between 18:00 and 04:00. */
    val eveningStartMinutes: Int = 0,
    /** Minutes the pay rules classed as weekend or weekly rest. */
    val weekendMinutes: Int = 0,
    /** Payable minutes over employee shifts. */
    val payableMinutes: Int = 0,
    /** The part of [payableMinutes] paid above the base rate. */
    val premiumRateMinutes: Int = 0,
    /** Shifts that started in the morning before 08:00. */
    val earlyStartShifts: Int = 0,
    /** Spread of the middle half of start times, in minutes. Null with too few shifts to say. */
    val startTimeIqrMinutes: Double? = null,
)

internal data class OrbitPersonaResult(
    val persona: OrbitPersona,
    val value: Int,
)

internal object OrbitPersonas {

    /** Shifts starting from this hour, or before [NIGHT_OWL_UNTIL_HOUR], count as evening starts. */
    const val NIGHT_OWL_FROM_HOUR = 18
    const val NIGHT_OWL_UNTIL_HOUR = 4

    /** A start before this hour (and not in the small hours) is an early one. */
    const val EARLY_BIRD_BEFORE_HOUR = 8

    fun assign(stats: OrbitPersonaStats): OrbitPersonaResult {
        val rule = OrbitPersona.entries.first { matches(it, stats) }
        return OrbitPersonaResult(rule, valueFor(rule, stats))
    }

    private fun matches(persona: OrbitPersona, stats: OrbitPersonaStats): Boolean = when (persona) {
        OrbitPersona.JUGGLER ->
            stats.jobShares.size >= OrbitThresholds.JUGGLER_MIN_JOBS ||
                (
                    stats.jobShares.size == 2 &&
                        stats.jobShares.none { it > OrbitThresholds.JUGGLER_MAX_DOMINANT_SHARE }
                    )

        OrbitPersona.NIGHT_OWL ->
            share(stats.eveningStartMinutes, stats.workedMinutes) >= OrbitThresholds.NIGHT_OWL_MIN_SHARE

        OrbitPersona.WEEKEND_WARRIOR ->
            share(stats.weekendMinutes, stats.workedMinutes) >= OrbitThresholds.WEEKEND_WARRIOR_MIN_SHARE

        OrbitPersona.OVERTIME_CLIMBER ->
            share(stats.premiumRateMinutes, stats.payableMinutes) >= OrbitThresholds.OVERTIME_CLIMBER_MIN_SHARE

        OrbitPersona.EARLY_BIRD ->
            share(stats.earlyStartShifts, stats.shiftCount) >= OrbitThresholds.EARLY_BIRD_MIN_SHARE

        OrbitPersona.METRONOME ->
            stats.shiftCount >= OrbitThresholds.METRONOME_MIN_SHIFTS &&
                stats.startTimeIqrMinutes != null &&
                stats.startTimeIqrMinutes <= OrbitThresholds.METRONOME_MAX_IQR_MINUTES

        OrbitPersona.STEADY_HAND -> true
    }

    private fun valueFor(persona: OrbitPersona, stats: OrbitPersonaStats): Int = when (persona) {
        OrbitPersona.JUGGLER -> stats.jobShares.size
        OrbitPersona.NIGHT_OWL -> NIGHT_OWL_FROM_HOUR
        OrbitPersona.WEEKEND_WARRIOR ->
            (share(stats.weekendMinutes, stats.workedMinutes) * 100).roundToInt()
        OrbitPersona.OVERTIME_CLIMBER -> stats.premiumRateMinutes / 60
        OrbitPersona.EARLY_BIRD -> EARLY_BIRD_BEFORE_HOUR
        // Rounded up: "within 12 minutes" must stay true of a 11.5-minute spread.
        OrbitPersona.METRONOME -> ceil(stats.startTimeIqrMinutes ?: 0.0).toInt()
        OrbitPersona.STEADY_HAND -> stats.shiftCount
    }

    /** Zero when there is nothing to take a share of, so an empty denominator matches no rule. */
    private fun share(part: Int, whole: Int): Double =
        if (whole <= 0) 0.0 else part.toDouble() / whole

    /** Reads the rule inputs off a year of shifts. */
    fun statsOf(facts: List<OrbitShiftFacts>, jobs: List<OrbitJob>): OrbitPersonaStats {
        val startMinutes = facts.map { it.lateNightStartMinute }
        return OrbitPersonaStats(
            shiftCount = facts.size,
            workedMinutes = facts.sumOf { it.workedMinutes },
            jobShares = if (OrbitMetrics.jobsModeActive(jobs)) {
                jobs.filter { it.share >= OrbitThresholds.JOBS_MODE_MIN_SHARE }.map { it.share }
            } else {
                emptyList()
            },
            eveningStartMinutes = facts
                .filter {
                    val hour = it.start.hour
                    hour >= NIGHT_OWL_FROM_HOUR || hour < NIGHT_OWL_UNTIL_HOUR
                }
                .sumOf { it.workedMinutes },
            weekendMinutes = facts.sumOf { it.weekendBucketMinutes },
            payableMinutes = facts.sumOf { it.payableMinutes },
            premiumRateMinutes = facts.sumOf { it.premiumRateMinutes },
            earlyStartShifts = facts.count {
                val hour = it.start.hour
                hour in NIGHT_OWL_UNTIL_HOUR until EARLY_BIRD_BEFORE_HOUR
            },
            startTimeIqrMinutes = OrbitMath.interquartileRange(startMinutes),
        )
    }
}
