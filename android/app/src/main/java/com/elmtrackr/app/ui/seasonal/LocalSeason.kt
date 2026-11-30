package com.elmtrackr.app.ui.seasonal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.elmtrackr.app.domain.seasonal.Season
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/**
 * The season to draw, or null for the ordinary look.
 *
 * Null by default so that anything composed outside `MainActivity` — previews,
 * screenshot tests, a widget configuration screen — gets the app as it looks for
 * eleven months of the year unless it asks for a season explicitly. Seasonal
 * components read this and draw nothing when it is null; none of them takes a
 * "seasonal" parameter of its own.
 */
val LocalSeason = compositionLocalOf<Season?> { null }

/**
 * The season the calendar is in, regardless of the user's switch.
 *
 * Separate from [LocalSeason] because the two answer different questions. The
 * Appearance row and the store's featured pack depend on the date alone: a user who
 * switched the touches off must still be offered the switch.
 */
val LocalSeasonInProgress = compositionLocalOf<Season?> { null }

/**
 * Today on the device's calendar, re-read each time the host is resumed.
 *
 * Resume is the granularity that matters. A phone left open on the dashboard across
 * midnight on 31 December keeps its snow until the user next comes back to the app,
 * which is a far smaller surprise than a ticking timer in the activity for the sake
 * of one minute a year; a restart is never needed.
 *
 * [clock] is the injected calendar clock (`@CalendarClock`), so a test or the debug
 * date override moves the season with it. The zone is the device's, read on every
 * resume because the user may have travelled or changed it in system settings while
 * the app was away.
 */
@Composable
fun rememberDeviceToday(clock: Clock): LocalDate {
    var today by remember(clock) { mutableStateOf(deviceToday(clock)) }
    LifecycleResumeEffect(clock) {
        today = deviceToday(clock)
        onPauseOrDispose { }
    }
    return today
}

/** The device-local date at [clock]'s instant. */
fun deviceToday(clock: Clock, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    LocalDate.now(clock.withZone(zone))
