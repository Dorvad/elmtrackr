package com.elmtrackr.app.navigation

/**
 * `elmtrackr://orbit` and `elmtrackr://orbit/2026`.
 *
 * The first opens the season's year — this December's until 31 December, last
 * year's from 1 January — and the second a year by name, which is how a year in the
 * Reports archive or a notification says which one it means.
 *
 * Parsed here, as text, and not by the navigation library: the link arrives in
 * `MainActivity` before the graph exists, is parked in [DeepLinkRouter], and is
 * turned into a route only once the main screen is up. Anything that is not exactly
 * one of the two shapes is not an Orbit link, so a malformed year cannot become a
 * route argument.
 */
object OrbitDeepLink {

    /** Scheme + host handled as an Orbit deep link (see AndroidManifest). */
    const val PREFIX = "elmtrackr://orbit"

    /**
     * Internal only, never in the manifest: asks the main screen to show the Reports
     * tab. Card 11's "See your full year in Reports" closes the viewer and submits
     * this, so the tab change happens in the scaffold that owns the tabs.
     */
    const val REPORTS = "elmtrackr-internal://reports"

    /**
     * What an Orbit link asks for. A null [year] means "the season's year"; a null
     * [startCard] means "resume, or begin at the first card".
     */
    data class Target(val year: Int?, val startCard: Int? = null)

    fun isOrbitDeepLink(uri: String?): Boolean = parse(uri) != null

    fun parse(uri: String?): Target? {
        val value = uri?.trim()?.lowercase() ?: return null
        if (!value.startsWith(PREFIX)) return null
        val afterHost = value.removePrefix(PREFIX).substringBefore('#')
        val rest = afterHost.substringBefore('?')
        // `?start=0` names a card: the notification uses it to open on the first card
        // even if the user stopped halfway this morning. Anything else in the query is
        // ignored, and a start that is not a small number is no start at all.
        val startCard = afterHost.substringAfter('?', "")
            .split('&')
            .firstOrNull { it.startsWith("$START_PARAMETER=") }
            ?.removePrefix("$START_PARAMETER=")
            ?.takeIf { it.length in 1..2 && it.all { c -> c in '0'..'9' } }
            ?.toInt()
        return when {
            rest.isEmpty() || rest == "/" -> Target(year = null, startCard = startCard)
            !rest.startsWith("/") -> null // "elmtrackr://orbital" is not ours
            else -> rest.trim('/').toYearOrNull()?.let { Target(it, startCard) }
        }
    }

    /**
     * The route [uri] opens, or null when it opens nothing: it is not an Orbit link,
     * or Orbit is switched off in this build.
     */
    fun routeFor(uri: String?, orbitEnabled: Boolean): String? {
        val target = parse(uri) ?: return null
        if (!orbitEnabled) return null
        return AppRoute.orbit(target.year, target.startCard)
    }

    /**
     * The link that opens [year] — or the season's year when null — on [startCard],
     * or wherever the viewer would resume when that is null. What [parse] reads back.
     *
     * For the entry points that leave the app and come back through an intent: the
     * notification and the launcher shortcut.
     */
    fun uriFor(year: Int? = null, startCard: Int? = null): String {
        val path = if (year == null) PREFIX else "$PREFIX/$year"
        return if (startCard == null) path else "$path?$START_PARAMETER=$startCard"
    }

    private const val START_PARAMETER = "start"

    /** Four ASCII digits in a range the app could have data for. */
    private fun String.toYearOrNull(): Int? =
        takeIf { it.length == 4 && it.all { c -> c in '0'..'9' } }?.toInt()?.takeIf { it in PLAUSIBLE_YEARS }

    val PLAUSIBLE_YEARS = 2000..2999
}
