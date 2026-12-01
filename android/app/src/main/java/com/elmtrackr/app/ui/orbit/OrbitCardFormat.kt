package com.elmtrackr.app.ui.orbit

import com.elmtrackr.app.domain.orbit.OrbitOffHours
import com.elmtrackr.app.domain.orbit.OrbitPayLadderRow
import com.elmtrackr.app.domain.orbit.OrbitRankedEntry
import com.elmtrackr.app.domain.orbit.OrbitRateStep
import com.elmtrackr.app.domain.orbit.OrbitTimeOff
import com.elmtrackr.app.ui.common.parseIdentityColor
import com.elmtrackr.app.ui.tasks.TASK_COLOR_OPTIONS
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

// The small decisions cards 3 to 10 make between a model and its drawing: how long a
// bar is, which colour stands in for one the user never chose, how many dots fit.
// Plain functions with no composition in them, so each is checked by a unit test
// instead of by looking at a picture.

/** A rate as the locale writes it: "150%", or "150 %" where a space belongs. */
internal fun orbitPercent(percent: Int, locale: Locale): String =
    NumberFormat.getPercentInstance(locale).format(percent / 100.0)

// ── Card 3 ────────────────────────────────────────────────────────────────────

/** What a stretch of time is quoted in. */
internal enum class OrbitSpanUnit { HOURS, MINUTES }

/** [value] whole [unit]s. */
internal data class OrbitSpan(val value: Int, val unit: OrbitSpanUnit)

/**
 * How the pay-ladder headline quotes its rung.
 *
 * In whole hours, rounded down, like every other hour on Orbit. The card appears
 * from one hour above the base rate *in total*, so the busiest rung alone can hold
 * less than that — forty minutes at 125% and thirty at 150% — and "0 hours in the
 * 125% club" would be both true and absurd. Under an hour the rung is quoted in
 * minutes.
 */
internal fun orbitLadderSpan(minutes: Int): OrbitSpan =
    if (minutes >= 60) {
        OrbitSpan(minutes / 60, OrbitSpanUnit.HOURS)
    } else {
        OrbitSpan(minutes.coerceAtLeast(0), OrbitSpanUnit.MINUTES)
    }

/**
 * How much of its track each rung's bar fills, in the order of [rows].
 *
 * Two scales, on purpose. The rungs above 100% are measured against the longest of
 * *themselves*: they are what the card is about, and on one scale with the base rate
 * — a thousand hours against thirty-seven — every one of them would be a sliver of
 * the same length. The base rungs are measured against the longest base rung, which
 * for nearly everyone is the only one and so fills its track: it is drawn as the
 * ground the ladder stands on, in its own quiet colour, and is not a length to
 * compare with the bars above it. The number beside each bar is the figure; the
 * bars rank the premium rates among themselves.
 */
internal fun orbitLadderFractions(rows: List<OrbitPayLadderRow>): List<Float> {
    val longestAbove = rows.filter { it.isAboveBase }.maxOfOrNull { it.minutes } ?: 0
    val longestBase = rows.filterNot { it.isAboveBase }.maxOfOrNull { it.minutes } ?: 0
    return rows.map { row ->
        orbitBarFraction(row.minutes, if (row.isAboveBase) longestAbove else longestBase)
    }
}

/** The merged "other" rung gathers rates above 100%, so it is above the base too. */
internal val OrbitPayLadderRow.isAboveBase: Boolean
    get() = percent == null || percent > 100

/** [value] as a share of [longest], held to 0..1. Nothing against nothing is nothing. */
internal fun orbitBarFraction(value: Int, longest: Int): Float =
    if (longest <= 0 || value <= 0) 0f else (value.toFloat() / longest).coerceIn(0f, 1f)

// ── Card 4 ────────────────────────────────────────────────────────────────────

/**
 * Whether the off-hours card has any money on it, which is what decides whether it
 * ends with the estimate caveat.
 *
 * With no hourly rate set every tile is a count and nothing else, and a line saying
 * "estimated from your pay rules" under three counts would caveat figures that are
 * not there.
 */
internal val OrbitOffHours.showsMoney: Boolean
    get() = listOfNotNull(restDays, holidays, nights).any { it.premium != null }

// ── Card 5 ────────────────────────────────────────────────────────────────────

/**
 * The colour of each ranked entry, as `#RRGGBB`, in the order of [entries].
 *
 * An entry keeps the colour the user gave it. One that has none — or one whose
 * stored value is not a colour — takes the first colour of the task palette that no
 * entry on the card is already wearing, so two unstyled tasks are told apart and
 * neither is mistaken for a styled one beside it. Should the palette run out, it
 * starts again.
 */
internal fun orbitEntryColors(
    entries: List<OrbitRankedEntry>,
    palette: List<String> = TASK_COLOR_OPTIONS,
): List<String> {
    val own = entries.map { entry -> entry.color?.trim()?.takeIf { parseIdentityColor(it) != null } }
    val taken = own.filterNotNull().map { it.uppercase() }.toMutableSet()
    val spare = palette.filter { it.uppercase() !in taken }.ifEmpty { palette }
    var next = 0
    return own.map { colour -> colour ?: spare[next++ % spare.size] }
}

/**
 * What stands on an entry's tile when it has no emoji: its first letter, as the
 * design's own placeholder tiles have. A name with no letter or digit in it gives
 * nothing, and the tile is left as plain colour.
 */
internal fun orbitEntryInitial(name: String?, locale: Locale): String {
    val text = name?.trim().orEmpty()
    val index = text.indexOfFirst { it.isLetterOrDigit() }
    if (index < 0) return ""
    val codePoint = text.codePointAt(index)
    return String(Character.toChars(codePoint)).uppercase(locale)
}

// ── Card 6 ────────────────────────────────────────────────────────────────────

/**
 * One level stretch of the rate chart.
 *
 * @property start where along the year it begins, 0 for 1 January and 1 for the
 *   year's end.
 * @property end where the next rate takes over, or 1 for the last.
 * @property level how high it is drawn: 0 for the year's lowest rate, 1 for its
 *   highest.
 */
internal data class OrbitRateSegment(val start: Float, val end: Float, val level: Float, val rate: Double)

/**
 * The year's rates as stretches of a step chart, earliest first.
 *
 * Each rate holds from the day it was first paid until the next one; the last holds
 * to the end of the year. Nothing is drawn before the first recorded rate: what the
 * job paid before the year's first shift is not known.
 *
 * The levels run from the lowest rate to the highest, not from zero. A raise of five
 * percent on a scale from zero is a step of a few pixels; the chart is there to show
 * *when* the rate changed, and the figures printed on it say by how much.
 */
internal fun orbitRateSegments(steps: List<OrbitRateStep>): List<OrbitRateSegment> {
    val ordered = steps.sortedBy { it.date }
    return ordered.mapIndexed { index, step ->
        val start = orbitYearFraction(step.date)
        val end = ordered.getOrNull(index + 1)?.let { orbitYearFraction(it.date) } ?: 1f
        OrbitRateSegment(start, end.coerceAtLeast(start), orbitRateLevel(step.rate, steps), step.rate)
    }
}

/** Where [rate] sits between the lowest and highest of [steps], 0..1. Halfway when they are all one rate. */
internal fun orbitRateLevel(rate: Double, steps: List<OrbitRateStep>): Float {
    val lowest = steps.minOfOrNull { it.rate } ?: return 0.5f
    val highest = steps.maxOfOrNull { it.rate } ?: return 0.5f
    if (highest <= lowest) return 0.5f
    return ((rate - lowest) / (highest - lowest)).toFloat().coerceIn(0f, 1f)
}

/** How far through its year [date] is: 0 on 1 January, just under 1 on 31 December. */
internal fun orbitYearFraction(date: LocalDate): Float =
    (date.dayOfYear - 1).toFloat() / date.lengthOfYear()

// ── Card 8 ────────────────────────────────────────────────────────────────────

/**
 * The days the headline counts: every date with leave on it, once.
 *
 * A date recorded both as vacation and as sick — a holiday cut short — is one day
 * off, not two.
 */
internal fun orbitDaysOff(timeOff: OrbitTimeOff): Int =
    (timeOff.vacationDates + timeOff.sickDates).distinct().size

/**
 * How the day dots are laid out.
 *
 * @property columns dots per row.
 * @property vacation filled dots drawn.
 * @property sick ringed dots drawn, after the filled ones.
 * @property hidden days the card had no room for, shown as "+N".
 */
internal data class OrbitDotGrid(val columns: Int, val vacation: Int, val sick: Int, val hidden: Int) {
    val shown: Int get() = vacation + sick
    val rows: Int get() = if (shown == 0) 0 else (shown + columns - 1) / columns
}

/**
 * A grid for [vacation] filled and [sick] ringed dots.
 *
 * Six to a row for a dozen days, as designed; more to a row, and so smaller, as the
 * year's leave grows, so the picture stays about the same height. Past
 * [ORBIT_MAX_DAY_DOTS] the rest are counted, not drawn. Sick days are the ones that
 * stay visible when something has to give: they are the smaller number for almost
 * everyone, and a card with no ring on it would say there were none.
 */
internal fun orbitDotGrid(vacation: Int, sick: Int): OrbitDotGrid {
    val v = vacation.coerceAtLeast(0)
    val s = sick.coerceAtLeast(0)
    val total = v + s
    val columns = when {
        total <= 12 -> 6
        total <= 24 -> 8
        total <= 40 -> 10
        else -> 12
    }
    if (total <= ORBIT_MAX_DAY_DOTS) return OrbitDotGrid(columns, v, s, hidden = 0)
    val sickShown = minOf(s, ORBIT_MAX_DAY_DOTS / 2)
    val vacationShown = minOf(v, ORBIT_MAX_DAY_DOTS - sickShown)
    val sickFilled = minOf(s, ORBIT_MAX_DAY_DOTS - vacationShown)
    return OrbitDotGrid(columns, vacationShown, sickFilled, hidden = total - vacationShown - sickFilled)
}

/** Five rows of twelve: the most dots the time-off card draws. */
internal const val ORBIT_MAX_DAY_DOTS = 60

// ── Card 10 ───────────────────────────────────────────────────────────────────

/**
 * A count rounded for a sentence that says "about".
 *
 * When the favourite face is inferred from the current setting, how often its
 * creature grew is inferred with it. "About 1,034 times" would put four exact digits
 * after a word that disowns them, so the figure keeps two: 1,034 is about 1,000 and
 * 487 is about 490. Below twenty nothing is rounded — "about 7" is already honest.
 */
internal fun orbitAboutCount(count: Int): Int {
    if (count < 20) return count.coerceAtLeast(0)
    val digits = count.toString().length
    val step = 10.0.pow(digits - 2)
    return ((count / step).roundToInt() * step).roundToInt()
}
