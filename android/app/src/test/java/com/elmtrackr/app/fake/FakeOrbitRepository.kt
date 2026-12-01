package com.elmtrackr.app.fake

import com.elmtrackr.app.data.orbit.OrbitRepository
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.orbit.OrbitYear
import kotlinx.coroutines.CompletableDeferred
import java.time.LocalDate

/**
 * Answers from a map of years, and counts how often it was asked.
 *
 * @param thinYears years with shifts but no Orbit: the year and its shift count.
 *   They appear in [shiftCountsByYear] and their summary is not eligible.
 */
class FakeOrbitRepository(
    private val years: Map<Int, OrbitYear> = emptyMap(),
    private val thinYears: Map<Int, Int> = emptyMap(),
) : OrbitRepository {

    /** The years asked for through [year], in order. */
    val requests = mutableListOf<Int>()

    /** The years asked for through [summary], in order. */
    val summaryRequests = mutableListOf<Int>()

    /** How often [shiftCountsByYear] was asked. */
    var countRequests = 0

    /** When set, [year] waits for it — for holding the viewer in its loading state. */
    var gate: CompletableDeferred<Unit>? = null

    /** When set, [summary] waits for it — for looking at a list before its details arrive. */
    var summaryGate: CompletableDeferred<Unit>? = null

    /** Stands in for a cheap count that disagrees with the build. */
    var countOverrides: Map<Int, Int> = emptyMap()

    override suspend fun year(userId: String, year: Int): OrbitYear? {
        requests += year
        gate?.await()
        return years[year]
    }

    override suspend fun summary(userId: String, year: Int): OrbitSummary {
        summaryRequests += year
        summaryGate?.await()
        return years[year]?.summary() ?: OrbitSummary(
            year = year,
            edition = OrbitAvailability.editionOf(year, LocalDate.MAX),
            shiftCount = thinYears[year] ?: 0,
            eligible = false,
            cardCount = 0,
        )
    }

    override suspend fun shiftCountsByYear(userId: String): Map<Int, Int> {
        countRequests++
        return years.mapValues { it.value.shiftCount } + thinYears + countOverrides
    }
}
