package com.elmtrackr.app.startup

import android.content.Context
import com.elmtrackr.app.data.orbit.OrbitEntryPoints
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.notification.OrbitAvailableWorker
import com.elmtrackr.app.shortcuts.OrbitShortcut
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orbit's two entry points that live outside the app: the launcher shortcut and the
 * notification.
 *
 * Brought up to date each time the app comes to the foreground, beside the Clock Out
 * shortcut (see [DynamicShortcutsRefresher]). That is often enough for both: the
 * shortcut only has to appear in season and be gone after it, and the notification
 * only has to be scheduled once, on the first launch on which it applies — which for
 * an existing user is the first launch after the update.
 */
@Singleton
class OrbitSystemEntryPoints @Inject constructor(
    @ApplicationContext private val context: Context,
    private val entryPoints: OrbitEntryPoints,
    @CalendarClock private val calendarClock: Clock,
) {
    suspend fun refresh() {
        // Null when signed out or with Orbit switched off in the build: no shortcut.
        val state = entryPoints.current()
        OrbitShortcut.update(context, present = state?.shortcutApplies == true)

        // Scheduling is idempotent (the work is unique and kept), so asking on every
        // resume leaves the first evening in place. Once the notification has been
        // sent, or Orbit opened, this stops being true and nothing is scheduled.
        if (state?.notificationApplies == true) {
            // The evening where the phone is, not in the work time zone: it is the
            // user's own evening the notification should arrive in.
            OrbitAvailableWorker.schedule(context, ZonedDateTime.now(calendarClock.withZone(ZoneId.systemDefault())))
        }
    }
}
