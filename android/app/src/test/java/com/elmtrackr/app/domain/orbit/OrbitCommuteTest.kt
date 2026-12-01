package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.RefundClaim
import com.elmtrackr.app.domain.model.RefundDirection
import com.elmtrackr.app.domain.model.RefundProvider
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Card 9: money claimed back for the commute, by provider and direction. */
class OrbitCommuteTest {

    private val window = OrbitYearWindow.of(2026, OrbitFixtures.ZONE)

    private fun claim(
        id: String,
        date: String,
        amount: Double,
        provider: RefundProvider = RefundProvider.LIME,
        direction: RefundDirection = RefundDirection.TO_WORK,
        time: String = "08:00",
    ) = RefundClaim(
        id = id, shiftId = "s-$id", userId = OrbitFixtures.USER,
        direction = direction, provider = provider, amount = amount, rideAt = at(date, time),
    )

    private fun commute(claims: List<RefundClaim>, enabled: Boolean = true) =
        OrbitMetrics.commute(claims, enabled, "ILS", window.from, window.to)

    @Test
    fun `claims are totalled and split by provider and direction`() {
        val claims = listOf(
            claim("a", "2026-03-02", 12.5, RefundProvider.LIME, RefundDirection.TO_WORK),
            claim("b", "2026-03-02", 14.0, RefundProvider.LIME, RefundDirection.FROM_WORK),
            claim("c", "2026-03-03", 40.0, RefundProvider.TAXI, RefundDirection.FROM_WORK),
            claim("d", "2026-03-04", 9.0, RefundProvider.LIME, RefundDirection.TO_WORK),
        )

        val card = commute(claims)!!

        assertEquals(75.5, card.totalAmount, 1e-9)
        assertEquals("ILS", card.currencyCode)
        assertEquals(4, card.rideCount)
        assertEquals(
            "most rides first, and providers never used are absent",
            listOf(OrbitProviderRides(RefundProvider.LIME, 3), OrbitProviderRides(RefundProvider.TAXI, 1)),
            card.byProvider,
        )
        assertEquals(2, card.toWork)
        assertEquals(2, card.fromWork)
    }

    @Test
    fun `only rides inside the year count, in the work time zone`() {
        val claims = listOf(
            // 23:30 on 31 December 2025 in Jerusalem is still last year, though it
            // is already 21:30 UTC on a date that a UTC year would also exclude;
            // 00:30 on 1 January is 22:30 UTC on 31 December and must be included.
            claim("old", "2025-12-31", 10.0, time = "23:30"),
            claim("first", "2026-01-01", 20.0, time = "00:30"),
            claim("last", "2026-12-31", 30.0, time = "23:30"),
            claim("next", "2027-01-01", 40.0, time = "00:30"),
        )

        val card = commute(claims)!!

        assertEquals(2, card.rideCount)
        assertEquals(50.0, card.totalAmount, 1e-9)
    }

    @Test
    fun `with travel refunds switched off there is no card, whatever was claimed`() {
        assertNull(commute(listOf(claim("a", "2026-03-02", 12.5)), enabled = false))
    }

    @Test
    fun `no claim in the year is no card`() {
        assertNull(commute(emptyList()))
        assertNull(commute(listOf(claim("old", "2025-06-01", 10.0))))
    }

    @Test
    fun `providers with the same number of rides keep a fixed order`() {
        val claims = listOf(
            claim("a", "2026-03-02", 1.0, RefundProvider.TAXI),
            claim("b", "2026-03-03", 1.0, RefundProvider.BIRD),
            claim("c", "2026-03-04", 1.0, RefundProvider.DOTT),
        )

        assertEquals(
            listOf(RefundProvider.DOTT, RefundProvider.BIRD, RefundProvider.TAXI),
            commute(claims)!!.byProvider.map { it.provider },
        )
    }
}
