package com.elmtrackr.app.debug

import android.content.Context
import com.elmtrackr.app.di.CalendarClockOverride
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The debug build's "pretend it is this date" switch.
 *
 * It moves the **calendar** clock only (`@CalendarClock`): the season, Orbit's
 * availability and edition, the "What's new" window. The clock that stamps rows is
 * out of reach on purpose — shifts created while an override is on are still stamped
 * with the real time, so nothing written during a QA walk-through wins a sync
 * conflict it should lose.
 *
 * What is stored is the target date, not the offset. Every process start pins "today"
 * back to that date, so a phone left overnight with the override on still says
 * 31 December the next morning; within a running process the clock keeps ticking, so
 * midnight still rolls over and can be tested.
 */
object DateOverride {
    private const val PREFS = "debug_date_override"
    private const val KEY_DATE = "date"

    /** The pinned date, or null when the real calendar is in use. Unparseable is null. */
    fun stored(context: Context): LocalDate? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DATE, null)
            ?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }

    /** Pins the calendar to [date], or returns to the real one when null. Takes effect at once. */
    fun set(context: Context, date: LocalDate?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (date == null) remove(KEY_DATE) else putString(KEY_DATE, date.toString())
        }.apply()
        CalendarClockOverride.offset = offsetFor(realToday(), date)
    }

    /** Applies whatever is stored. Called once when the process starts. */
    fun applyStored(context: Context) {
        CalendarClockOverride.offset = offsetFor(realToday(), stored(context))
    }

    /**
     * Whole days between the real date and the target, so the time of day is left
     * alone: 09:30 on the real 30 November becomes 09:30 on the pinned 31 December.
     */
    internal fun offsetFor(realToday: LocalDate, target: LocalDate?): Duration =
        if (target == null) Duration.ZERO else Duration.ofDays(ChronoUnit.DAYS.between(realToday, target))

    private fun realToday(): LocalDate = LocalDate.now(ZoneId.systemDefault())
}
