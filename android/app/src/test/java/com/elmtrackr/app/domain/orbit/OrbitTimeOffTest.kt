package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.AbsenceAllocation
import com.elmtrackr.app.domain.model.AbsenceEvent
import com.elmtrackr.app.domain.model.AbsenceType
import com.elmtrackr.app.domain.model.LeaveBalanceUnit
import com.elmtrackr.app.domain.model.LeaveCalculationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Card 8: vacation and sick days, and the longest getaway. */
class OrbitTimeOffTest {

    private fun date(text: String) = LocalDate.parse(text)
    private fun vacation(text: String) = OrbitLeaveDay(date(text), AbsenceType.VACATION)
    private fun sick(text: String) = OrbitLeaveDay(date(text), AbsenceType.SICK)

    @Test
    fun `dates are counted once each, by kind`() {
        val days = listOf(
            vacation("2026-08-03"), vacation("2026-08-04"),
            // The same day allocated at a second workplace.
            vacation("2026-08-04"),
            sick("2026-02-10"),
        )

        val card = OrbitMetrics.timeOff(days, 2026)!!

        assertEquals(listOf(date("2026-08-03"), date("2026-08-04")), card.vacationDates)
        assertEquals(listOf(date("2026-02-10")), card.sickDates)
    }

    @Test
    fun `the longest getaway is the longest run of consecutive vacation dates`() {
        val days = listOf(
            vacation("2026-04-01"), vacation("2026-04-02"),
            vacation("2026-08-03"), vacation("2026-08-04"), vacation("2026-08-05"), vacation("2026-08-06"),
            // Sick days next to a holiday do not lengthen it.
            sick("2026-08-07"),
        )

        assertEquals(
            OrbitDayRun(4, date("2026-08-03"), date("2026-08-06")),
            OrbitMetrics.timeOff(days, 2026)!!.longestGetaway,
        )
    }

    @Test
    fun `leave that crosses the year end counts only the dates inside the year`() {
        val days = listOf(
            vacation("2025-12-30"), vacation("2025-12-31"),
            vacation("2026-01-01"), vacation("2026-01-02"),
            vacation("2026-12-30"), vacation("2026-12-31"), vacation("2027-01-01"),
        )

        val card = OrbitMetrics.timeOff(days, 2026)!!

        assertEquals(4, card.vacationDates.size)
        assertEquals("a tie goes to the earlier getaway", date("2026-01-01"), card.longestGetaway!!.start)
        assertEquals(2, card.longestGetaway.days)
    }

    @Test
    fun `only sick days is still a card, with no getaway`() {
        val card = OrbitMetrics.timeOff(listOf(sick("2026-02-10")), 2026)!!

        assertEquals(emptyList<LocalDate>(), card.vacationDates)
        assertNull(card.longestGetaway)
    }

    @Test
    fun `no leave in the year is no card`() {
        assertNull(OrbitMetrics.timeOff(emptyList(), 2026))
        assertNull(OrbitMetrics.timeOff(listOf(vacation("2025-08-03")), 2026))
    }

    // ── Reading allocations ───────────────────────────────────────────────────

    private fun allocation(id: String, eventId: String, text: String, snapshotType: AbsenceType? = null) =
        AbsenceAllocation(
            id = id,
            userId = OrbitFixtures.USER,
            absenceEventId = eventId,
            workplaceId = "w1",
            affectedDate = date(text),
            entitlementUnits = 1.0,
            unit = LeaveBalanceUnit.DAYS,
            calculationSnapshot = snapshotType?.let {
                LeaveCalculationSnapshot(
                    calculatedAt = Instant.EPOCH,
                    absenceType = it,
                    workplaceId = "w1",
                    payBasis = "",
                    currencyCode = "ILS",
                )
            },
        )

    private fun event(id: String, type: AbsenceType, remoteId: String? = null) = AbsenceEvent(
        id = id, userId = OrbitFixtures.USER, type = type,
        startDate = date("2026-08-03"), endDate = date("2026-08-04"), remoteId = remoteId,
    )

    @Test
    fun `an allocation takes its kind from its event`() {
        val days = OrbitLeaveDay.from(
            allocations = listOf(
                allocation("a1", "holiday", "2026-08-03"),
                allocation("a2", "remote-flu", "2026-02-10"),
            ),
            events = listOf(event("holiday", AbsenceType.VACATION), event("flu", AbsenceType.SICK, remoteId = "remote-flu")),
        )

        assertEquals(listOf(vacation("2026-08-03"), sick("2026-02-10")), days)
    }

    @Test
    fun `without its event an allocation is typed by its own snapshot, or left out`() {
        val days = OrbitLeaveDay.from(
            allocations = listOf(
                allocation("a1", "missing", "2026-08-03", snapshotType = AbsenceType.VACATION),
                allocation("a2", "missing", "2026-08-04"),
            ),
            events = emptyList(),
        )

        assertEquals("the second cannot be told apart, so it is not guessed", listOf(vacation("2026-08-03")), days)
    }
}
