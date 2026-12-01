package com.elmtrackr.app.fake

import com.elmtrackr.app.data.orbit.OrbitRepository
import com.elmtrackr.app.domain.orbit.OrbitAvailability
import com.elmtrackr.app.domain.orbit.OrbitSummary
import com.elmtrackr.app.domain.orbit.OrbitYear
import kotlinx.coroutines.CompletableDeferred
import java.time.LocalDate

/** Answers from a map of years, and counts how often it was asked. */
class FakeOrbitRepository(
    private val years: Map<Int, OrbitYear> = emptyMap(),
) : OrbitRepository {

    /** The years asked for, in order. */
    val requests = mutableListOf<Int>()

    /** When set, [year] waits for it — for holding the viewer in its loading state. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun year(userId: String, year: Int): OrbitYear? {
        requests += year
        gate?.await()
        return years[year]
    }

    override suspend fun summary(userId: String, year: Int): OrbitSummary =
        years[year]?.summary() ?: OrbitSummary(
            year = year,
            edition = OrbitAvailability.editionOf(year, LocalDate.MAX),
            shiftCount = 0,
            eligible = false,
            cardCount = 0,
        )
}
