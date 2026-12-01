package com.elmtrackr.app.domain.orbit

/**
 * The everyday yardstick card 1 holds a year of work up against.
 *
 * Kinds, not sentences: the card's copy is written per language, so the model
 * says only *which* comparison and *how many*.
 *
 * Ordered as they are tried. The first whose count lands in a range a person can
 * picture wins, which is why the long unit comes first: 1,600 hours reads better
 * as 133 flights than as 800 films.
 */
enum class OrbitComparisonKind(val durationHours: Int) {
    /**
     * A non-stop flight from Tel Aviv to New York.
     *
     * 12 hours is a round figure, not a schedule: published times run from about
     * 11 to 12.5 hours depending on direction and season. The card's copy has to
     * say "about".
     */
    FLIGHT_TEL_AVIV_NEW_YORK(12),

    /** A full season of a TV drama. Generic on purpose — no title is named. */
    TV_DRAMA_SEASON(10),

    /** A feature film. The fallback for a low total. */
    FEATURE_FILM(2),
}

data class OrbitComparison(
    val kind: OrbitComparisonKind,
    val count: Int,
)

object OrbitComparisons {

    /** Below this a comparison is not worth making; above [MAX_COUNT] nobody can picture it. */
    const val MIN_COUNT = 3
    const val MAX_COUNT = 999

    /**
     * The first comparison whose `hours ÷ duration`, rounded down, is between
     * [MIN_COUNT] and [MAX_COUNT]. Null when none fits — under six hours in the
     * year — and the card then shows the hours on their own.
     */
    fun pick(hours: Int): OrbitComparison? =
        OrbitComparisonKind.entries.firstNotNullOfOrNull { kind ->
            val count = hours / kind.durationHours
            if (count in MIN_COUNT..MAX_COUNT) OrbitComparison(kind, count) else null
        }
}
