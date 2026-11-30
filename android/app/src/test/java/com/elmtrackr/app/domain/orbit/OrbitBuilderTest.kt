package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.RefundClaim
import com.elmtrackr.app.domain.model.RefundDirection
import com.elmtrackr.app.domain.model.RefundProvider
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.orbit.OrbitFixtures.at
import com.elmtrackr.app.domain.orbit.OrbitFixtures.flatProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.inputs
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.settings
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

/** The whole year put together: who gets an Orbit, which cards, and where the year's edges are. */
class OrbitBuilderTest {

    private val december = LocalDate.of(2026, 12, 10)
    private val flat = flatProfile("flat")

    /** Ten plain shifts at a job with no premiums of any kind. */
    private fun plainYear(count: Int = 10): OrbitInputs = inputs(
        shifts = weekdayShifts(count, profileId = "flat"),
        settings = settings("flat", clockStyles = false),
        profiles = listOf(flat),
    )

    // ── Eligibility ───────────────────────────────────────────────────────────

    @Test
    fun `nine shifts are not an Orbit`() {
        val input = plainYear(count = 9)

        assertNull(OrbitBuilder.build(input, december))
        assertEquals(
            OrbitSummary(2026, OrbitEdition.SO_FAR, shiftCount = 9, eligible = false, cardCount = 0),
            OrbitBuilder.summary(input, december),
        )
    }

    @Test
    fun `ten are, and the thinnest year is four cards`() {
        val year = OrbitBuilder.build(plainYear(), december)!!

        assertEquals(
            listOf(OrbitCardId.BIG_NUMBER, OrbitCardId.WORK_CLOCK, OrbitCardId.STREAKS, OrbitCardId.PERSONA),
            year.cards,
        )
        assertEquals(10, year.shiftCount)
        assertEquals(80, year.bigNumber.hours)
        assertEquals(OrbitPersona.STEADY_HAND, year.persona.persona)

        val summary = OrbitBuilder.summary(plainYear(), december)
        assertTrue(summary.eligible)
        assertEquals(4, summary.cardCount)
        assertEquals("32 seconds rounds up to a minute", 1, summary.viewingMinutes)
    }

    @Test
    fun `the viewing estimate is eight seconds a card, rounded up to a minute`() {
        fun minutesFor(cards: Int) =
            OrbitSummary(2026, OrbitEdition.FINAL, shiftCount = 50, eligible = true, cardCount = cards).viewingMinutes

        assertEquals(1, minutesFor(7))
        assertEquals("64 seconds", 2, minutesFor(8))
        assertEquals("88 seconds", 2, minutesFor(11))
        assertEquals(0, minutesFor(0))
    }

    @Test
    fun `shifts still running and shifts listed twice are not counted`() {
        val nine = weekdayShifts(9, profileId = "flat")
        val running = Shift(
            id = "running", userId = OrbitFixtures.USER,
            startTime = at("2026-04-01", "09:00"), endTime = null, compensationProfileId = "flat",
        )
        val input = plainYear().copy(shifts = nine + nine.first() + running)

        assertEquals(9, OrbitBuilder.yearShiftCount(input))
        assertNull(OrbitBuilder.build(input, december))
    }

    // ── Card order ────────────────────────────────────────────────────────────

    @Test
    fun `a full year shows all eleven cards in their fixed order`() {
        val cafe = israeliProfile("cafe", name = "Café")
        val shifts = buildList {
            // Sunday to Thursday, with two hours of overtime on each day.
            addAll(
                weekdayShifts(8, "2026-03-01", time = "08:00", minutes = 636, profileId = "cafe")
                    .mapIndexed { index, s ->
                        s.copy(
                            taskId = if (index % 2 == 0) "bar" else "floor",
                            compensationSnapshot = OrbitFixtures.snapshot(cafe, 50.0),
                        )
                    },
            )
            // A Saturday, and two more weekdays after a raise.
            add(shift("sat", "2026-03-14", "10:00", minutes = 240, profileId = "cafe", taskId = "bar"))
            addAll(
                weekdayShifts(2, "2026-06-01", profileId = "cafe", prefix = "raised").map {
                    it.copy(taskId = "floor", compensationSnapshot = OrbitFixtures.snapshot(cafe, 55.0))
                },
            )
        }
        val input = OrbitInputs(
            year = 2026,
            settings = settings("cafe", refunds = true),
            shifts = shifts,
            profiles = listOf(cafe),
            tasks = listOf(
                Task(id = "bar", userId = OrbitFixtures.USER, name = "Bar", icon = "🍸", hourlyRate = 0.0),
                Task(id = "floor", userId = OrbitFixtures.USER, name = "Floor", icon = "🧹", hourlyRate = 0.0),
            ),
            leaveDays = listOf(OrbitLeaveDay(LocalDate.of(2026, 8, 3), com.elmtrackr.app.domain.model.AbsenceType.VACATION)),
            refundClaims = listOf(
                RefundClaim(
                    id = "r", shiftId = "sat", userId = OrbitFixtures.USER, direction = RefundDirection.TO_WORK,
                    provider = RefundProvider.LIME, amount = 12.0, rideAt = at("2026-03-14", "09:30"),
                ),
            ),
            clockFaceLog = shifts.associate { it.id to ClockStyle.FERN },
        )

        val year = OrbitBuilder.build(input, december, OrbitBuildOptions(includeRaise = true))!!

        assertEquals(OrbitCardId.entries.toList(), year.cards)
        assertEquals(11, year.summary().cardCount)
        assertEquals(DayOfWeek.SUNDAY, year.workClock.heatmap.days.first())
        assertEquals(OrbitRankingMode.TASKS, year.topTasks!!.mode)
        assertEquals(LocalDate.of(2026, 6, 1), year.raise!!.date)
        assertEquals(ClockStyle.FERN, year.favouriteClock!!.face)
    }

    // ── The edges of the year ─────────────────────────────────────────────────

    @Test
    fun `a shift that runs past midnight on 31 December belongs to the year it started in`() {
        val overnight = shift("nye", "2026-12-31", "22:00", minutes = 480, profileId = "flat")
        val nextYear = shift("jan", "2027-01-01", "00:30", minutes = 480, profileId = "flat")
        val lastYear = shift("old", "2025-12-31", "23:00", minutes = 480, profileId = "flat")
        val input = plainYear(count = 9).let { it.copy(shifts = it.shifts + overnight + nextYear + lastYear) }

        val year = OrbitBuilder.build(input, LocalDate.of(2027, 1, 5))!!

        assertEquals("nine, and the New Year's Eve shift", 10, year.shiftCount)
        assertEquals("all eight of its hours, including the six after midnight", 80, year.bigNumber.hours)
        assertEquals(480, year.months[Month.DECEMBER.ordinal].workedMinutes)
        assertEquals(OrbitEdition.FINAL, year.edition)
        assertEquals(
            "the same shift is nobody's in 2027's count but its own",
            1,
            OrbitBuilder.yearShiftCount(input.copy(year = 2027)),
        )
    }

    @Test
    fun `the year is the work time zone's year`() {
        // 22:30 UTC on 31 December 2025 is 00:30 on 1 January 2026 in Jerusalem.
        val firstMinutes = Shift(
            id = "first", userId = OrbitFixtures.USER,
            startTime = java.time.Instant.parse("2025-12-31T22:30:00Z"),
            endTime = java.time.Instant.parse("2026-01-01T06:30:00Z"),
            compensationProfileId = "flat",
        )
        val input = plainYear(count = 9).let { it.copy(shifts = it.shifts + firstMinutes) }

        val year = OrbitBuilder.build(input, december)!!

        assertEquals(10, year.shiftCount)
        assertEquals(480, year.months[Month.JANUARY.ordinal].workedMinutes)
    }

    @Test
    fun `the week before the year supplies the hours that decide January's overtime`() {
        // The pay week of New Year's Day 2026 began on Sunday 28 December. Four
        // full days were worked in it before the year turned, so by Thursday
        // 1 January only 7 h 36 min of the 42-hour week were left: the last hour
        // of that shift is weekly overtime at 125%.
        val cafe = israeliProfile("cafe")
        val december2025 = listOf("2025-12-28", "2025-12-29", "2025-12-30", "2025-12-31")
            .map { shift("d$it", it, "08:00", minutes = 516, profileId = "cafe") }
        val newYearsDay = shift("jan1", "2026-01-01", "08:00", minutes = 516, profileId = "cafe")
        val rest = weekdayShifts(9, "2026-03-01", profileId = "cafe")
        fun build(shifts: List<Shift>) =
            OrbitBuilder.build(inputs(shifts, settings("cafe"), listOf(cafe)), december)!!

        val withContext = build(december2025 + newYearsDay + rest)
        val without = build(listOf(newYearsDay) + rest)

        assertEquals(OrbitPayLadderRow(125, 60), withContext.payLadder!!.headline)
        assertNull("with no week behind it the whole day is ordinary time", without.payLadder)
        assertEquals("the December shifts are context only", 10, withContext.shiftCount)
        assertEquals(withContext.bigNumber, without.bigNumber)
        // 60 minutes at 50 an hour, a quarter more.
        assertEquals(
            12.5,
            withContext.persona.estimatedGross!!["ILS"] - without.persona.estimatedGross!!["ILS"],
            1e-9,
        )
    }

    @Test
    fun `the edition follows the date, not the data`() {
        val input = plainYear()

        assertEquals(OrbitEdition.SO_FAR, OrbitBuilder.build(input, LocalDate.of(2026, 12, 31))!!.edition)
        assertEquals(OrbitEdition.FINAL, OrbitBuilder.build(input, LocalDate.of(2027, 1, 1))!!.edition)
    }

    // ── Money ─────────────────────────────────────────────────────────────────

    @Test
    fun `two currencies are kept apart and three are not shown`() {
        val shekels = flatProfile("ils", rate = 50.0, currency = "ILS")
        val dollars = flatProfile("usd", rate = 20.0, currency = "USD")
        val euros = flatProfile("eur", rate = 10.0, currency = "EUR")
        val two = weekdayShifts(6, profileId = "ils", prefix = "a") +
            weekdayShifts(6, "2026-05-03", profileId = "usd", prefix = "b")
        val three = two + weekdayShifts(2, "2026-07-05", profileId = "eur", prefix = "c")
        fun gross(shifts: List<Shift>) = OrbitBuilder.build(
            inputs(shifts, settings("ils"), listOf(shekels, dollars, euros)),
            december,
        )!!.persona.estimatedGross

        assertEquals(
            "6 × 8 h at 50, and 6 × 8 h at 20 — never 3,360 of anything",
            PayByCurrency.from(listOf("ILS" to 2400.0, "USD" to 960.0)),
            gross(two),
        )
        assertNull(gross(three))
    }

    @Test
    fun `project time adds hours and nothing on the pay side`() {
        val cafe = israeliProfile("cafe")
        val employee = weekdayShifts(10, time = "08:00", minutes = 636, profileId = "cafe")
        val project = shift(
            "proj", "2026-05-09", "08:00", minutes = 900, profileId = null, source = CompensationSource.PROJECT,
        )
        fun build(shifts: List<Shift>) = OrbitBuilder.build(inputs(shifts, settings("cafe"), listOf(cafe)), december)!!

        val with = build(employee + project)
        val without = build(employee)

        assertEquals(11, with.shiftCount)
        assertEquals(without.bigNumber.workedMinutes + 900, with.bigNumber.workedMinutes)
        // A 15-hour Saturday would be rest-day work and seven hours of overtime
        // if it were wages. It is neither.
        assertEquals(without.payLadder, with.payLadder)
        assertEquals(without.offHours, with.offHours)
        assertEquals(without.persona.estimatedGross, with.persona.estimatedGross)

        val may = with.months[Month.MAY.ordinal]
        assertEquals(900, may.workedMinutes)
        assertEquals(0, may.employeeWorkedMinutes)
        assertEquals(0, may.employeePayableMinutes)
        assertTrue(may.pay.isEmpty)
    }

    @Test
    fun `with no hourly rate the year still has its hours but no money`() {
        val unpriced = israeliProfile("cafe", rate = null)
        val shifts = weekdayShifts(9, time = "08:00", minutes = 636, profileId = "cafe") +
            shift("sat", "2026-03-14", "10:00", minutes = 240, profileId = "cafe")

        val year = OrbitBuilder.build(inputs(shifts, settings("cafe"), listOf(unpriced)), december)!!

        assertNull("the ladder needs priced brackets", year.payLadder)
        assertEquals(OrbitOffHoursTile(shiftCount = 1, premium = null), year.offHours!!.restDays)
        assertNull(year.persona.estimatedGross)
        assertTrue(year.months.all { it.pay.isEmpty })
        assertEquals(
            "payable minutes need no rate",
            year.bigNumber.workedMinutes,
            year.months.sumOf { it.employeePayableMinutes },
        )
        // 9 × 2 h of daily overtime and 4 h of rest in 99.4 h is well over 12%.
        assertEquals(OrbitPersona.OVERTIME_CLIMBER, year.persona.persona)
    }

    // ── Odds and ends ─────────────────────────────────────────────────────────

    @Test
    fun `the months add up to the year`() {
        val cafe = israeliProfile("cafe")
        val shifts = weekdayShifts(40, "2026-01-04", time = "08:00", minutes = 560, profileId = "cafe")

        val year = OrbitBuilder.build(inputs(shifts, settings("cafe"), listOf(cafe)), december)!!

        assertEquals(12, year.months.size)
        assertEquals(Month.JANUARY, year.months.first().month)
        assertEquals(year.shiftCount, year.months.sumOf { it.shiftCount })
        assertEquals(year.bigNumber.workedMinutes, year.months.sumOf { it.workedMinutes })
        assertEquals(year.streaks.monthlyWorkedMinutes, year.months.map { it.workedMinutes })
    }

    @Test
    fun `cards that depend on a setting follow it`() {
        val claim = RefundClaim(
            id = "r", shiftId = "s0", userId = OrbitFixtures.USER, direction = RefundDirection.TO_WORK,
            provider = RefundProvider.TAXI, amount = 30.0, rideAt = at("2026-03-02", "08:30"),
        )
        fun build(refunds: Boolean, clockStyles: Boolean) = OrbitBuilder.build(
            plainYear().copy(
                settings = settings("flat", refunds = refunds, clockStyles = clockStyles),
                refundClaims = listOf(claim),
            ),
            december,
        )!!

        val on = build(refunds = true, clockStyles = true)
        val off = build(refunds = false, clockStyles = false)

        assertNotNull(on.commute)
        assertNotNull(on.favouriteClock)
        assertEquals("ILS", on.commute!!.currencyCode)
        assertNull(off.commute)
        assertNull(off.favouriteClock)
        assertFalse(OrbitCardId.COMMUTE in off.cards)
    }
}
