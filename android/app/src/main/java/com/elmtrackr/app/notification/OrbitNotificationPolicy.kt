package com.elmtrackr.app.notification

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * When the "your Orbit is ready" notification is sent, and whether.
 *
 * Pure, like [OvertimeReminderPolicy]: the worker reads the facts and posts; what to
 * do with them is decided here, where every case is a test.
 *
 * The rule is deliberately quiet. One notification a year at most; only to someone
 * who has not opened that year's Orbit; in the evening, three days after it became
 * available, so it reaches people the dashboard card did not; never over a running
 * shift; and never a second one.
 */
object OrbitNotificationPolicy {

    /** Days between the launch that schedules the notification and the evening it is sent. */
    const val DELAY_DAYS = 3L

    /** 19:00 where the phone is: after most working days, before most evenings are over. */
    val EVENING: LocalTime = LocalTime.of(19, 0)

    enum class Decision {
        /** Send it, and record the year so there is never another. */
        POST,

        /**
         * Send nothing and record nothing. If the reason passes — the shift ends, the
         * permission is granted — a later launch schedules another evening; if the
         * user has opened Orbit by then, nothing is scheduled at all.
         */
        SKIP,
    }

    /**
     * What the worker does when its evening comes. Everything is read again at that
     * moment: three days is long enough for all of it to have changed.
     *
     * @param notificationApplies `OrbitAvailabilityResult.notificationApplies`, which
     *   already holds the season, eligibility, the Insights setting, the kill switch,
     *   "not opened yet" and "not notified yet".
     * @param shiftRunning a notification about the year gone by has no business
     *   arriving in the middle of a shift.
     * @param permissionGranted the app may post, and the Highlights channel is not
     *   muted. With either withheld the notification would be dropped silently, and
     *   recording it as sent would use up the one chance on nothing.
     */
    fun decide(
        notificationApplies: Boolean,
        shiftRunning: Boolean,
        permissionGranted: Boolean,
    ): Decision =
        if (notificationApplies && !shiftRunning && permissionGranted) Decision.POST else Decision.SKIP

    /**
     * The evening the notification is due: [DELAY_DAYS] days after [now], at
     * [EVENING], in the zone [now] is in.
     *
     * By calendar day, not by 72 hours: someone who updates at 23:00 and someone who
     * updates at 07:00 the same day both hear on the same evening.
     */
    fun sendAt(now: ZonedDateTime): ZonedDateTime =
        now.toLocalDate().plusDays(DELAY_DAYS).atTime(EVENING).atZone(now.zone)

    /** How long to wait from [now]. Always positive: the evening is at least two days off. */
    fun delayFrom(now: ZonedDateTime): Duration = Duration.between(now, sendAt(now))
}
