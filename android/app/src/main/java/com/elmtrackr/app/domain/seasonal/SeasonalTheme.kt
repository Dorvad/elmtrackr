package com.elmtrackr.app.domain.seasonal

import java.time.LocalDate
import java.time.Month

/** A stretch of the year with its own light visual treatment. */
enum class Season { DECEMBER }

/**
 * Decides whether a season is on.
 *
 * Pure on purpose: the window is a product decision that has already moved once in
 * discussion (1–31 December, or through 6 January), and every seasonal surface —
 * the dashboard decor, the Appearance row, the first "What's new" card, the store's
 * featured pack — has to agree on the answer. Each of them asks here, so changing the
 * window is a change to this file and its test and nowhere else.
 *
 * The date is the **device's** local date, not the work time zone's. The theme is
 * visual: it should turn with the calendar the user sees on their lock screen, and a
 * shift worker whose pay rules live in another zone would otherwise watch the snow
 * arrive or leave at an hour that means nothing to them.
 *
 * Never keyed on locale or region. Who celebrates what cannot be read from a
 * language setting, so the touches are on for everyone and off with one switch.
 */
object SeasonalTheme {

    /**
     * The season to draw now, or null for the ordinary look.
     *
     * @param enabledByUser the device-local "Seasonal touches" switch.
     * @param enabledByBuild `BuildConfig.SEASONAL_ENABLED`, the kill switch.
     */
    fun activeSeason(today: LocalDate, enabledByUser: Boolean, enabledByBuild: Boolean): Season? =
        if (enabledByUser) seasonInProgress(today, enabledByBuild) else null

    /**
     * The season the calendar is in, whatever the user's switch says.
     *
     * This is what decides whether the switch is offered at all: a user who turned
     * the touches off still needs the row to turn them back on, and outside the
     * window a switch that does nothing visible should not be on the screen.
     */
    fun seasonInProgress(today: LocalDate, enabledByBuild: Boolean): Season? =
        if (enabledByBuild && today.month == Month.DECEMBER) Season.DECEMBER else null
}
