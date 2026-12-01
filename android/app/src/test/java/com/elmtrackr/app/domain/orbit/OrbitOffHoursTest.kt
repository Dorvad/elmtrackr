package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.PayBracket
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.PayCategory
import com.elmtrackr.app.domain.model.PremiumProfile
import com.elmtrackr.app.domain.model.PremiumType
import com.elmtrackr.app.domain.orbit.OrbitFixtures.bracket
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.factsOf
import com.elmtrackr.app.domain.orbit.OrbitFixtures.inputs
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Card 4: rest days, holidays and nights, each with the premium it added. */
class OrbitOffHoursTest {

    private fun rest(minutes: Int, multiplier: Double = 1.5) =
        bracket(minutes, multiplier, PayCategory.WEEKLY_REST)

    // ── Counts ────────────────────────────────────────────────────────────────

    @Test
    fun `a rest-day shift is one with rest minutes in it`() {
        val facts = listOf(
            fact("sat", "2026-03-07", categories = mapOf(PayCategory.WEEKLY_REST to 240), brackets = listOf(rest(240))),
            fact("mon", "2026-03-02", categories = mapOf(PayCategory.REGULAR to 480), brackets = listOf(bracket(480, 1.0))),
        )

        val card = OrbitMetrics.offHours(facts)!!

        assertEquals(1, card.restDays!!.shiftCount)
        assertNull(card.holidays)
        assertNull(card.nights)
    }

    @Test
    fun `nothing off-hours at all is no card`() {
        val facts = listOf(
            fact("mon", "2026-03-02", categories = mapOf(PayCategory.REGULAR to 480), brackets = listOf(bracket(480, 1.0))),
        )

        assertNull(OrbitMetrics.offHours(facts))
    }

    @Test
    fun `counts need no hourly rate but premiums do`() {
        val facts = listOf(
            fact("sat", "2026-03-07", categories = mapOf(PayCategory.WEEKLY_REST to 240)),
            fact("night", "2026-03-03", "22:00", night = true),
        )

        val card = OrbitMetrics.offHours(facts)!!

        assertEquals(OrbitOffHoursTile(shiftCount = 1, premium = null), card.restDays)
        assertEquals(OrbitOffHoursTile(shiftCount = 1, premium = null), card.nights)
    }

    @Test
    fun `project time is never an off-hours shift`() {
        val project = shift("p", "2026-03-07", source = com.elmtrackr.app.domain.model.CompensationSource.PROJECT)
        val facts = listOf(
            fact("p", "2026-03-07", categories = mapOf(PayCategory.WEEKLY_REST to 240), night = true, shift = project),
        )

        assertNull(OrbitMetrics.offHours(facts))
    }

    // ── Premiums ──────────────────────────────────────────────────────────────

    @Test
    fun `the premium is the money above what the same minutes earn at 100 percent`() {
        // Four hours at 150% of 60 an hour: 360 earned, 240 of it base, 120 uplift.
        val facts = listOf(
            fact("sat", "2026-03-07", categories = mapOf(PayCategory.WEEKLY_REST to 240), brackets = listOf(rest(240))),
        )

        val premium = OrbitMetrics.offHours(facts)!!.restDays!!.premium!!

        assertEquals(120.0, premium["ILS"], 1e-9)
    }

    @Test
    fun `overtime worked during rest counts the shift but its money stays with overtime`() {
        // Eight hours of rest at 150%, then two of rest overtime at 175%. The
        // engine books the second bracket to overtime, so only the first is a
        // rest-day premium: 480 min × 60/h × 0.5 = 240.
        val facts = listOf(
            fact(
                "sat", "2026-03-07",
                categories = mapOf(PayCategory.WEEKLY_REST to 480, PayCategory.WEEKLY_REST_OVERTIME to 120),
                brackets = listOf(rest(480), bracket(120, 1.75, PayCategory.WEEKLY_REST_OVERTIME)),
            ),
            fact(
                "late", "2026-03-06", "20:00",
                categories = mapOf(PayCategory.WEEKLY_REST_OVERTIME to 60),
                brackets = listOf(bracket(60, 1.75, PayCategory.WEEKLY_REST_OVERTIME)),
            ),
        )

        val tile = OrbitMetrics.offHours(facts)!!.restDays!!

        assertEquals("both shifts were worked during rest", 2, tile.shiftCount)
        assertEquals(240.0, tile.premium!!["ILS"], 1e-9)
    }

    @Test
    fun `a night share blended into a bracket is not counted as rest-day premium too`() {
        // 150% rest with a night uplift blended to 165%. The 15 points are night
        // money and are reported as nightGross; the rest premium is still 50%.
        val blended = PayBracket(
            label = "",
            minutes = 240,
            rate = 1.65,
            amount = 240 / 60.0 * 60.0 * 1.65,
            category = PayCategory.WEEKLY_REST,
            multiplier = 1.5,
        )
        val facts = listOf(
            fact(
                "sat", "2026-03-07", "22:00",
                categories = mapOf(PayCategory.WEEKLY_REST to 240),
                brackets = listOf(blended),
                nightGross = 36.0,
                night = true,
            ),
        )

        val card = OrbitMetrics.offHours(facts)!!

        assertEquals(120.0, card.restDays!!.premium!!["ILS"], 1e-9)
        assertEquals(36.0, card.nights!!.premium!!["ILS"], 1e-9)
    }

    @Test
    fun `two currencies give two figures and three give none`() {
        fun saturday(id: String, date: String, currency: String) = fact(
            id, date,
            categories = mapOf(PayCategory.WEEKLY_REST to 240),
            brackets = listOf(rest(240)),
            currency = currency,
        )
        val two = listOf(saturday("a", "2026-03-07", "ILS"), saturday("b", "2026-03-14", "USD"))
        val three = two + saturday("c", "2026-03-21", "EUR")

        assertEquals(
            PayByCurrency.from(listOf("ILS" to 120.0, "USD" to 120.0)),
            OrbitMetrics.offHours(two)!!.restDays!!.premium,
        )
        val tile = OrbitMetrics.offHours(three)!!.restDays!!
        assertEquals("the shifts are still counted", 3, tile.shiftCount)
        assertNull("but there is no honest single line to print", tile.premium)
    }

    // ── Through the engine ────────────────────────────────────────────────────

    @Test
    fun `a Saturday shift on the Israeli preset is a rest-day shift at 150 percent`() {
        // Saturday 7 March 2026, 10:00–14:00 at 50 an hour: 200 base, 100 premium.
        val input = inputs(listOf(shift("sat", "2026-03-07", "10:00", minutes = 240)))

        val card = OrbitMetrics.offHours(factsOf(input))!!

        assertEquals(1, card.restDays!!.shiftCount)
        assertEquals(100.0, card.restDays.premium!!["ILS"], 1e-9)
        assertNull(card.holidays)
    }

    @Test
    fun `a Friday morning is not rest but a Friday night is`() {
        // Rest begins at 17:00 on Friday on this preset.
        val morning = inputs(listOf(shift("fri", "2026-03-06", "08:00", minutes = 300)))
        val night = inputs(listOf(shift("fri", "2026-03-06", "18:00", minutes = 300)))

        assertNull(OrbitMetrics.offHours(factsOf(morning)))
        assertEquals(1, OrbitMetrics.offHours(factsOf(night))!!.restDays!!.shiftCount)
    }

    @Test
    fun `a day marked special is a holiday shift, not a rest-day one`() {
        // The Israeli engine prices a marked day as weekly rest. Going by category
        // it would land on the rest-day tile and leave the holiday tile empty.
        val input = inputs(listOf(shift("hol", "2026-03-03", "09:00", minutes = 240, special = true)))

        val card = OrbitMetrics.offHours(factsOf(input))!!

        assertNull(card.restDays)
        assertEquals(1, card.holidays!!.shiftCount)
        assertEquals("four hours at 150% of 50", 100.0, card.holidays.premium!!["ILS"], 1e-9)
    }

    @Test
    fun `a shift on a premium profile is a holiday shift`() {
        val double = PremiumProfile(
            id = "double", userId = OrbitFixtures.USER, name = "Festival", multiplier = 2.0,
            premiumType = PremiumType.HIGHEST_ONLY,
        )
        val input = inputs(listOf(shift("fest", "2026-03-03", "09:00", minutes = 240, premiumProfileId = "double")))
            .copy(premiumProfiles = listOf(double))

        val card = OrbitMetrics.offHours(factsOf(input))!!

        assertEquals(1, card.holidays!!.shiftCount)
        assertEquals("four hours at 200% of 50 is 200 above base", 200.0, card.holidays.premium!!["ILS"], 1e-9)
    }

    @Test
    fun `a night shift is the engine's own definition of one`() {
        // 22:00–06:00 has eight hours inside the night window; 18:00–23:00 has one.
        val input = inputs(
            listOf(
                shift("night", "2026-03-02", "22:00", minutes = 480),
                shift("evening", "2026-03-04", "18:00", minutes = 300),
            ),
        )

        val card = OrbitMetrics.offHours(factsOf(input))!!

        assertEquals(1, card.nights!!.shiftCount)
        // The preset's night multiplier is 1.0: night work shortens the day, it
        // does not pay more, so there is no premium to show.
        assertNull(card.nights.premium)
        assertNotNull(factsOf(input).first { it.shift.id == "night" }.pay)
    }

    @Test
    fun `a counted tile with no rate hides the money`() {
        val input = inputs(
            listOf(shift("sat", "2026-03-07", "10:00", minutes = 240)),
            profiles = listOf(israeliProfile(rate = null)),
        )

        assertEquals(OrbitOffHoursTile(1, null), OrbitMetrics.offHours(factsOf(input))!!.restDays)
    }
}
