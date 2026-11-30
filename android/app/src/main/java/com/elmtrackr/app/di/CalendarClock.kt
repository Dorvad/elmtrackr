package com.elmtrackr.app.di

import com.elmtrackr.app.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * The clock for "what day is it?" — the season, Orbit's availability and edition,
 * the "What's new" window.
 *
 * A second binding beside the plain [Clock] from [TimeModule], and the split is the
 * point. That clock stamps rows: `updatedAt` locally, `client_updated_at` on the
 * wire, and those timestamps decide which of two edits wins a sync conflict. QA needs
 * to walk December, January and February in one sitting, and moving *that* clock to
 * do it would write shifts stamped weeks in the future — rows that then beat every
 * later, real edit from another device until the calendar catches up.
 *
 * So calendar-driven features ask this clock, and only this clock can be moved (see
 * [CalendarClockOverride]). Anything that persists or syncs a timestamp keeps
 * injecting the unqualified [Clock].
 *
 * Like the base clock it is UTC: resolve the zone at the point of use — the device
 * zone for the visual season, `WorkTimezone` for anything about the working year.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class CalendarClock

/**
 * How far [CalendarClock] is shifted from the real time. Zero unless a debug build's
 * date override has set it.
 *
 * Process-wide rather than injected because the only writer lives in the `debug`
 * source set, which the main graph cannot name. Release builds have no writer at all,
 * and the setter refuses a value there regardless, so a stray caller cannot move a
 * production calendar.
 */
object CalendarClockOverride {
    @Volatile
    var offset: Duration = Duration.ZERO
        set(value) {
            field = if (BuildConfig.DEBUG) value else Duration.ZERO
        }
}

@Module
@InstallIn(SingletonComponent::class)
object CalendarClockModule {

    @Provides
    @Singleton
    @CalendarClock
    fun provideCalendarClock(clock: Clock): Clock =
        OffsetCalendarClock(clock) { CalendarClockOverride.offset }
}

/**
 * [base] shifted by whatever [offset] answers at the moment of asking.
 *
 * Read on every call instead of captured once: the override can change while the
 * app is running, and the season re-reads the date on each resume.
 */
internal class OffsetCalendarClock(
    private val base: Clock,
    private val offset: () -> Duration,
) : Clock() {
    override fun getZone(): ZoneId = base.zone
    override fun withZone(zone: ZoneId): Clock = OffsetCalendarClock(base.withZone(zone), offset)
    override fun instant(): Instant = base.instant().plus(offset())
}
