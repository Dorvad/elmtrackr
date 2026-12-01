package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.ui.dashboard.EVOLUTION_FINAL_STAGE
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Card 10: the clock face the user worked the most hours with. */
class OrbitFavouriteClockTest {

    private fun hours(id: String, hours: Int) = fact(id, "2026-03-02", minutes = hours * 60)

    private fun favourite(
        facts: List<OrbitShiftFacts>,
        log: Map<String, ClockStyle>,
        current: ClockStyle = ClockStyle.CLASSIC,
        recent: List<ClockStyle> = emptyList(),
        enabled: Boolean = true,
    ) = OrbitMetrics.favouriteClock(facts, log, current, recent, enabled)

    // ── From the log ──────────────────────────────────────────────────────────

    @Test
    fun `the favourite is the face with the most logged time`() {
        val facts = listOf(hours("a", 30), hours("b", 50), hours("c", 12), hours("d", 4))
        val log = mapOf(
            "a" to ClockStyle.VINYL,
            "b" to ClockStyle.AURORA,
            "c" to ClockStyle.RETRO,
            "d" to ClockStyle.MINIMAL,
        )

        val card = favourite(facts, log)!!

        assertEquals(ClockStyle.AURORA, card.face)
        assertEquals(50, card.loggedHours)
        assertFalse(card.approximate)
        assertEquals(
            "runner-ups need ten hours each; Minimal's four do not make it",
            listOf(OrbitClockRunnerUp(ClockStyle.VINYL, 1800), OrbitClockRunnerUp(ClockStyle.RETRO, 720)),
            card.runnerUps,
        )
        assertNull("not an Evolution face", card.evolutionGrowths)
    }

    @Test
    fun `at most two runner-ups are listed`() {
        val facts = listOf(hours("a", 40), hours("b", 30), hours("c", 20), hours("d", 15))
        val log = mapOf(
            "a" to ClockStyle.AURORA, "b" to ClockStyle.VINYL, "c" to ClockStyle.RETRO, "d" to ClockStyle.BOLD,
        )

        assertEquals(listOf(ClockStyle.VINYL, ClockStyle.RETRO), favourite(facts, log)!!.runnerUps.map { it.face })
    }

    @Test
    fun `half the year logged is enough to trust the log`() {
        val facts = listOf(hours("logged", 50), hours("unlogged", 50))

        val card = favourite(facts, mapOf("logged" to ClockStyle.VINYL), current = ClockStyle.CLASSIC)!!

        assertFalse(card.approximate)
        assertEquals(ClockStyle.VINYL, card.face)
        assertEquals("only the logged hours are quoted", 50, card.loggedHours)
    }

    // ── The first-year fallback ───────────────────────────────────────────────

    @Test
    fun `with under half the year logged the favourite is inferred and no hours are quoted`() {
        // The 2026 case: logging starts in December, so almost nothing is logged.
        val facts = listOf(hours("jan", 300), hours("dec", 20))

        val card = favourite(
            facts,
            log = mapOf("dec" to ClockStyle.VINYL),
            current = ClockStyle.AURORA,
            recent = listOf(ClockStyle.AURORA, ClockStyle.RETRO, ClockStyle.VINYL),
        )!!

        assertEquals("the unlogged time goes to today's face", ClockStyle.AURORA, card.face)
        assertTrue(card.approximate)
        assertNull("no figure: 'your go-to face', not 'N hours together'", card.loggedMinutes)
        assertEquals(
            "logged faces first, then the recency list",
            listOf(OrbitClockRunnerUp(ClockStyle.VINYL, 1200), OrbitClockRunnerUp(ClockStyle.RETRO, null)),
            card.runnerUps,
        )
    }

    @Test
    fun `nothing logged at all still names today's face`() {
        val card = favourite(
            listOf(hours("a", 100)),
            log = emptyMap(),
            current = ClockStyle.SPROUT,
            recent = listOf(ClockStyle.SPROUT, ClockStyle.METRO),
        )!!

        assertEquals(ClockStyle.SPROUT, card.face)
        assertTrue(card.approximate)
        assertEquals(listOf(OrbitClockRunnerUp(ClockStyle.METRO, null)), card.runnerUps)
    }

    @Test
    fun `in the fallback today's face is always the favourite`() {
        // 45 of 100 hours logged, all on Vinyl. The other 55 are unlogged and go
        // to Classic, and 55 is more than any logged face can have: under half
        // the year is logged in total.
        val facts = listOf(hours("v", 45), hours("rest", 55))

        val card = favourite(facts, mapOf("v" to ClockStyle.VINYL), current = ClockStyle.CLASSIC)!!

        assertTrue(card.approximate)
        assertEquals(ClockStyle.CLASSIC, card.face)
        assertEquals(listOf(OrbitClockRunnerUp(ClockStyle.VINYL, 2700)), card.runnerUps)
    }

    // ── Evolution faces ───────────────────────────────────────────────────────

    @Test
    fun `an Evolution face grew a stage for each whole hour, to its final form`() {
        val facts = listOf(
            fact("short", "2026-03-02", minutes = 150),
            fact("day", "2026-03-03", minutes = 480),
            fact("long", "2026-03-04", minutes = 660),
            fact("other", "2026-03-05", minutes = 300),
        )
        val log = mapOf(
            "short" to ClockStyle.FERN, "day" to ClockStyle.FERN, "long" to ClockStyle.FERN,
            "other" to ClockStyle.CLASSIC,
        )

        val card = favourite(facts, log)!!

        assertEquals(ClockStyle.FERN, card.face)
        assertEquals("2 + 8 + 8: eleven hours still ends at the final form", 18, card.evolutionGrowths)
    }

    @Test
    fun `the domain's Evolution constants match the faces the app draws`() {
        // The domain layer does not import UI code, so it keeps its own copy of
        // these two facts. This is what stops them drifting.
        assertEquals(ClockFaceGroup.EVOLUTION.faces.toSet(), OrbitMetrics.EVOLUTION_FACES)
        assertEquals(EVOLUTION_FINAL_STAGE, OrbitMetrics.EVOLUTION_FINAL_STAGE)
    }

    // ── Conditions ────────────────────────────────────────────────────────────

    @Test
    fun `with clock styles switched off there is no card`() {
        assertNull(favourite(listOf(hours("a", 30)), mapOf("a" to ClockStyle.VINYL), enabled = false))
    }

    @Test
    fun `log rows for shifts outside the year are ignored`() {
        val card = favourite(
            listOf(hours("a", 30)),
            mapOf("a" to ClockStyle.VINYL, "last-year" to ClockStyle.RETRO),
        )!!

        assertEquals(ClockStyle.VINYL, card.face)
        assertEquals(emptyList<OrbitClockRunnerUp>(), card.runnerUps)
    }

    // ── Reading the stored log ────────────────────────────────────────────────

    @Test
    fun `stored names are read tolerantly and unknown ones are dropped`() {
        val log = OrbitClockFaceLog.fromPersisted(
            listOf(
                "a" to "VINYL",
                "b" to " aurora ",
                "c" to "HOLOGRAM",
                "d" to null,
                "e" to "",
            ),
        )

        assertEquals(
            "an unknown face must not become Classic and win the year",
            mapOf("a" to ClockStyle.VINYL, "b" to ClockStyle.AURORA),
            log,
        )
    }
}
