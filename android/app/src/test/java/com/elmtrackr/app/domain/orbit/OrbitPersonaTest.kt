package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.PayCategory
import com.elmtrackr.app.domain.orbit.OrbitFixtures.bracket
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.flatProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Card 11: the rules that name the year, and the order they are tried in. */
class OrbitPersonaTest {

    /** An unremarkable year: nothing in it matches any rule but the fallback. */
    private val plain = OrbitPersonaStats(
        shiftCount = 200,
        workedMinutes = 96_000,
        payableMinutes = 96_000,
        startTimeIqrMinutes = 90.0,
    )

    private fun personaOf(stats: OrbitPersonaStats) = OrbitPersonas.assign(stats)

    // ── One fixture per persona ───────────────────────────────────────────────

    @Test
    fun `three jobs make a Juggler`() {
        val result = personaOf(plain.copy(jobShares = listOf(0.80, 0.10, 0.10)))

        assertEquals(OrbitPersonaResult(OrbitPersona.JUGGLER, 3), result)
    }

    @Test
    fun `two jobs make a Juggler only when neither dominates`() {
        assertEquals(OrbitPersona.JUGGLER, personaOf(plain.copy(jobShares = listOf(0.70, 0.30))).persona)
        assertEquals(
            "at 71% the second job is a side job, not a juggle",
            OrbitPersona.STEADY_HAND,
            personaOf(plain.copy(jobShares = listOf(0.71, 0.29))).persona,
        )
    }

    @Test
    fun `forty percent of the hours from evening starts makes a Night Owl`() {
        assertEquals(
            OrbitPersonaResult(OrbitPersona.NIGHT_OWL, 18),
            personaOf(plain.copy(eveningStartMinutes = 38_400)),
        )
        assertEquals(OrbitPersona.STEADY_HAND, personaOf(plain.copy(eveningStartMinutes = 38_399)).persona)
    }

    @Test
    fun `a quarter of the hours on rest days makes a Weekend Warrior`() {
        assertEquals(
            OrbitPersonaResult(OrbitPersona.WEEKEND_WARRIOR, 25),
            personaOf(plain.copy(weekendMinutes = 24_000)),
        )
        assertEquals(OrbitPersona.STEADY_HAND, personaOf(plain.copy(weekendMinutes = 23_999)).persona)
        assertEquals(31, personaOf(plain.copy(weekendMinutes = 29_760)).value)
    }

    @Test
    fun `twelve percent of paid time above the base rate makes an Overtime Climber`() {
        assertEquals(
            "the value is the hours above 100%",
            OrbitPersonaResult(OrbitPersona.OVERTIME_CLIMBER, 192),
            personaOf(plain.copy(premiumRateMinutes = 11_520)),
        )
        assertEquals(OrbitPersona.STEADY_HAND, personaOf(plain.copy(premiumRateMinutes = 11_519)).persona)
    }

    @Test
    fun `half the shifts starting before eight makes an Early Bird`() {
        assertEquals(
            OrbitPersonaResult(OrbitPersona.EARLY_BIRD, 8),
            personaOf(plain.copy(earlyStartShifts = 100)),
        )
        assertEquals(OrbitPersona.STEADY_HAND, personaOf(plain.copy(earlyStartShifts = 99)).persona)
    }

    @Test
    fun `thirty shifts clocked in within twenty minutes makes a Metronome`() {
        assertEquals(
            "rounded up, so 'within 12 minutes' stays true",
            OrbitPersonaResult(OrbitPersona.METRONOME, 12),
            personaOf(plain.copy(startTimeIqrMinutes = 11.5)),
        )
        assertEquals(OrbitPersona.METRONOME, personaOf(plain.copy(startTimeIqrMinutes = 20.0)).persona)
        assertEquals(OrbitPersona.STEADY_HAND, personaOf(plain.copy(startTimeIqrMinutes = 20.5)).persona)
        assertEquals(
            "twenty-nine shifts are too few to call it a habit",
            OrbitPersona.STEADY_HAND,
            personaOf(plain.copy(shiftCount = 29, startTimeIqrMinutes = 5.0)).persona,
        )
    }

    @Test
    fun `everyone else is a Steady Hand`() {
        assertEquals(OrbitPersonaResult(OrbitPersona.STEADY_HAND, 200), personaOf(plain))
    }

    // ── Order ─────────────────────────────────────────────────────────────────

    @Test
    fun `when several rules match the earliest in the list wins`() {
        val everything = plain.copy(
            jobShares = listOf(0.5, 0.3, 0.2),
            eveningStartMinutes = 96_000,
            weekendMinutes = 96_000,
            premiumRateMinutes = 96_000,
            earlyStartShifts = 200,
            startTimeIqrMinutes = 1.0,
        )

        assertEquals(OrbitPersona.JUGGLER, personaOf(everything).persona)
        assertEquals(OrbitPersona.NIGHT_OWL, personaOf(everything.copy(jobShares = emptyList())).persona)
        assertEquals(
            OrbitPersona.WEEKEND_WARRIOR,
            personaOf(everything.copy(jobShares = emptyList(), eveningStartMinutes = 0)).persona,
        )
        assertEquals(
            OrbitPersona.OVERTIME_CLIMBER,
            personaOf(everything.copy(jobShares = emptyList(), eveningStartMinutes = 0, weekendMinutes = 0)).persona,
        )
        assertEquals(
            OrbitPersona.EARLY_BIRD,
            personaOf(
                everything.copy(
                    jobShares = emptyList(), eveningStartMinutes = 0, weekendMinutes = 0, premiumRateMinutes = 0,
                ),
            ).persona,
        )
        assertEquals(
            OrbitPersona.METRONOME,
            personaOf(
                everything.copy(
                    jobShares = emptyList(), eveningStartMinutes = 0, weekendMinutes = 0, premiumRateMinutes = 0,
                    earlyStartShifts = 0,
                ),
            ).persona,
        )
    }

    @Test
    fun `the declared order is the rule order`() {
        assertEquals(
            listOf(
                OrbitPersona.JUGGLER,
                OrbitPersona.NIGHT_OWL,
                OrbitPersona.WEEKEND_WARRIOR,
                OrbitPersona.OVERTIME_CLIMBER,
                OrbitPersona.EARLY_BIRD,
                OrbitPersona.METRONOME,
                OrbitPersona.STEADY_HAND,
            ),
            OrbitPersona.entries.toList(),
        )
    }

    @Test
    fun `an account with no paid time matches no share rule`() {
        // Project time only: no payable minutes, so there is nothing for overtime
        // to be a share of. Zero of zero is not "at least 12%".
        val projectOnly = OrbitPersonaStats(shiftCount = 12, workedMinutes = 5_000)

        assertEquals(OrbitPersona.STEADY_HAND, personaOf(projectOnly).persona)
    }

    // ── Reading the stats off shifts ──────────────────────────────────────────

    @Test
    fun `evening starts run from 18 until 04 and early ones from 04 until 08`() {
        val facts = listOf(
            fact("a", "2026-03-02", "17:59", minutes = 100),
            fact("b", "2026-03-03", "18:00", minutes = 200),
            fact("c", "2026-03-05", "03:59", minutes = 300),
            fact("d", "2026-03-06", "04:00", minutes = 400),
            fact("e", "2026-03-08", "07:59", minutes = 500),
            fact("f", "2026-03-09", "08:00", minutes = 600),
        )

        val stats = OrbitPersonas.statsOf(facts, jobs = emptyList())

        assertEquals(500, stats.eveningStartMinutes)
        assertEquals("04:00 and 07:59", 2, stats.earlyStartShifts)
        assertEquals(6, stats.shiftCount)
        assertEquals(2100, stats.workedMinutes)
    }

    @Test
    fun `weekend and premium minutes come from the pay classification`() {
        val facts = listOf(
            fact(
                "sat", "2026-03-07", minutes = 300, payable = 300,
                categories = mapOf(PayCategory.WEEKLY_REST to 240, PayCategory.WEEKLY_REST_OVERTIME to 60),
                brackets = listOf(
                    bracket(240, 1.5, PayCategory.WEEKLY_REST),
                    bracket(60, 1.75, PayCategory.WEEKLY_REST_OVERTIME),
                ),
            ),
            fact(
                "mon", "2026-03-02", minutes = 600, payable = 600,
                categories = mapOf(PayCategory.REGULAR to 516, PayCategory.DAILY_OVERTIME to 84),
                brackets = listOf(bracket(516, 1.0), bracket(84, 1.25)),
            ),
        )

        val stats = OrbitPersonas.statsOf(facts, jobs = emptyList())

        assertEquals("rest overtime is booked to overtime, not to the weekend", 240, stats.weekendMinutes)
        assertEquals(900, stats.payableMinutes)
        assertEquals(384, stats.premiumRateMinutes)
    }

    @Test
    fun `jobs count toward the Juggler only when the card is ranking jobs`() {
        val cafe = israeliProfile("cafe")
        val bar = flatProfile("bar")
        val studio = flatProfile("studio")
        fun at(profileId: String, minutes: Int) = fact(profileId, "2026-03-02", minutes = minutes, profileId = profileId)

        val oneRealJob = listOf(at("cafe", 950), at("bar", 50))
        val three = listOf(at("cafe", 695), at("bar", 200), at("studio", 100), at("tiny", 5))

        assertEquals(
            emptyList<Double>(),
            OrbitPersonas.statsOf(oneRealJob, OrbitMetrics.jobs(oneRealJob, listOf(cafe, bar))).jobShares,
        )
        assertEquals(
            "the half-percent job is not one of the three",
            listOf(0.695, 0.2, 0.1),
            OrbitPersonas.statsOf(three, OrbitMetrics.jobs(three, listOf(cafe, bar, studio))).jobShares,
        )
    }

    @Test
    fun `the spread of start times is the interquartile range`() {
        // Starts at 09:00, 09:10, 09:20, 09:30, 09:40: the quartiles fall on 09:10
        // and 09:30.
        assertEquals(20.0, OrbitMath.interquartileRange(listOf(540, 550, 560, 570, 580))!!, 1e-9)
        assertNull("three shifts have no quartiles worth the name", OrbitMath.interquartileRange(listOf(540, 550, 560)))
    }

    @Test
    fun `a night worker's start times are not spread across midnight`() {
        // 23:50, 23:55, 00:00, 00:05, 00:10 — ten minutes apart in the middle, not
        // twenty-four hours.
        val facts = listOf("23:50", "23:55").mapIndexed { index, time -> fact("a$index", "2026-03-02", time) } +
            listOf("00:00", "00:05", "00:10").mapIndexed { index, time -> fact("b$index", "2026-03-04", time) }

        assertEquals(10.0, OrbitPersonas.statsOf(facts, emptyList()).startTimeIqrMinutes!!, 1e-9)
    }
}
