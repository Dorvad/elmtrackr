package com.elmtrackr.app.navigation

object AppRoute {
    const val LOADING = "loading"
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"

    // Declared before the route that is built from them.
    const val ORBIT_ARG_YEAR = "year"
    const val ORBIT_ARG_START = "start"

    /**
     * ElmTrackr Orbit, the year in review. In the outer graph, beside [MAIN] and not
     * inside it, so the viewer covers the bottom bar and the tablet's side navigation
     * without either having to know about it.
     *
     * `{year}` is a calendar year or [ORBIT_CURRENT_YEAR]; `start` is the card to
     * open on, or absent to resume where the user left off.
     */
    const val ORBIT = "orbit/{$ORBIT_ARG_YEAR}?$ORBIT_ARG_START={$ORBIT_ARG_START}"

    /** Stands for "the season's year": this December's, or last year's from 1 January. */
    const val ORBIT_CURRENT_YEAR = "current"

    /** No card named: resume, or begin at the first. */
    const val ORBIT_NO_START = -1

    fun orbit(year: Int? = null, startCard: Int? = null): String {
        val path = "orbit/${year ?: ORBIT_CURRENT_YEAR}"
        return if (startCard == null) path else "$path?$ORBIT_ARG_START=$startCard"
    }
}
