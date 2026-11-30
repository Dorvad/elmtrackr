package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.MonthlyReportBuilder
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.compensation.RegionPresets
import com.elmtrackr.app.domain.model.CompensationProfile
import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.PremiumProfile
import com.elmtrackr.app.domain.model.PremiumType
import com.elmtrackr.app.domain.model.RegionCode
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.orbit.OrbitFixtures.ZONE
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.time.WorkTimezone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import kotlin.random.Random

/**
 * Orbit and Reports must never disagree about the same month.
 *
 * This is the test that protects that. A year is seeded with the awkward things a
 * real one contains — two jobs under two pay engines in two currencies, a job with
 * no rate, project time, overnight and Friday-night shifts, marked holidays,
 * premium shifts, breaks, and pay weeks that straddle every month boundary
 * including New Year — and each month of Orbit is then held against what the
 * Reports screen computes for that month, *the way Reports computes it*:
 *
 *  - hours as `LocalReportsRepository.observeMonthlyReport` does, with the context
 *    widened back to the start of the pay week containing the 1st;
 *  - pay as `ReportsViewModel` does, with the month and the whole previous month
 *    as context.
 *
 * Orbit does neither literally. It classifies the year in one pass and hands each
 * shift the eight days before it. If that shortcut ever stops being equivalent,
 * this fails.
 */
class OrbitReportsParityTest {

    private val cafe = israeliProfile("cafe", rate = 52.0, currency = "ILS")

    /** US federal rules — weekly overtime only, on the generic engine — in dollars. */
    private val agency: CompensationProfile = RegionPresets.forRegion(RegionCode.US).let { preset ->
        CompensationProfile(
            id = "agency",
            userId = OrbitFixtures.USER,
            name = "Agency",
            regionCode = RegionCode.US,
            currencyCode = "USD",
            timezone = ZONE.id,
            baseHourlyRate = 31.0,
            rules = preset.rules,
            stackingPolicy = preset.stackingPolicy,
        )
    }

    /** A job the user tracks hours for without ever having entered a rate. */
    private val volunteer = israeliProfile("volunteer", rate = null, name = "Volunteering")

    private val profiles = listOf(cafe, agency, volunteer)

    private val festival = PremiumProfile(
        id = "festival", userId = OrbitFixtures.USER, name = "Festival", multiplier = 2.0,
        premiumType = PremiumType.HIGHEST_ONLY,
    )

    private val settings: UserSettings = OrbitFixtures.settings("cafe")

    /**
     * A year and a bit of shifts, the same on every run.
     *
     * From 1 December 2025, so that January has both a previous month and a pay
     * week reaching back across New Year, to 31 December 2026.
     */
    private val shifts: List<Shift> = buildList {
        val random = Random(20261201)
        val startHours = listOf(6, 7, 8, 8, 9, 9, 14, 18, 22)
        var day = LocalDate.of(2025, 12, 1)
        val last = LocalDate.of(2026, 12, 31)
        while (!day.isAfter(last)) {
            if (random.nextInt(100) < 72) {
                val roll = random.nextInt(100)
                val project = roll >= 92
                val profile = when {
                    project -> null
                    roll < 55 -> cafe
                    roll < 85 -> agency
                    else -> volunteer
                }
                add(
                    OrbitFixtures.shift(
                        id = "p-$day",
                        date = day.toString(),
                        time = "%02d:%02d".format(startHours[random.nextInt(startHours.size)], random.nextInt(4) * 15),
                        minutes = 240 + random.nextInt(470),
                        profileId = profile?.id,
                        breakMinutes = if (random.nextInt(3) == 0) 30 else 0,
                        special = !project && random.nextInt(100) < 4,
                        premiumProfileId = if (!project && random.nextInt(100) < 3) festival.id else null,
                        source = if (project) CompensationSource.PROJECT else CompensationSource.EMPLOYEE,
                    ),
                )
            }
            day = day.plusDays(1)
        }
    }

    private val orbit: OrbitYear = OrbitBuilder.build(
        OrbitInputs(
            year = 2026,
            settings = settings,
            shifts = shifts,
            profiles = profiles,
            premiumProfiles = listOf(festival),
        ),
        today = LocalDate.of(2027, 1, 10),
    )!!

    private fun shiftsIn(month: YearMonth): List<Shift> {
        val (from, to) = WorkTimezone.monthRangeEpochMillis(month.year, month.monthValue, ZONE)
        return shifts.filter { it.isCompleted && it.startTime.toEpochMilli() in from until to }
    }

    /** The month's report exactly as `LocalReportsRepository.observeMonthlyReport` builds it. */
    private fun reportFor(month: Month) = run {
        val zone = WorkTimezone.zoneFor(settings)
        val (from, to) = WorkTimezone.monthRangeEpochMillis(2026, month.value, zone)
        val (contextFrom, _) = WorkTimezone.payContextRangeEpochMillis(
            2026, month.value, zone, MonthlyReportBuilder.defaultWeekStartDay(settings),
        )
        val context = shifts.filter { it.startTime.toEpochMilli() in contextFrom until to }
        MonthlyReportBuilder.buildMonthlyReport(
            year = 2026,
            month = month.value,
            shifts = context.filter { it.startTime.toEpochMilli() in from until to },
            settings = settings,
            profiles = profiles,
            premiumProfiles = listOf(festival),
            contextShifts = context,
        )
    }

    /** The month's pay exactly as `ReportsViewModel` sums it. */
    private fun payFor(month: Month) = run {
        val thisMonth = YearMonth.of(2026, month)
        val monthCompleted = shiftsIn(thisMonth)
        PayrollCalculator.sumMonthlyPay(
            monthCompleted, settings, profiles, listOf(festival),
            contextShifts = monthCompleted + shiftsIn(thisMonth.minusMonths(1)),
        )
    }

    @Test
    fun `the fixture is the awkward year it claims to be`() {
        val year = shifts.filter { it.startTime.atZone(ZONE).year == 2026 }

        assertTrue("several hundred shifts", year.size > 200)
        assertTrue(year.any { it.isProjectTime })
        assertTrue(year.any { it.isSpecialDay })
        assertTrue(year.any { it.premiumProfileId != null })
        assertTrue(year.any { it.breakMinutes > 0 })
        assertTrue(year.any { it.compensationProfileId == volunteer.id })
        assertTrue("overnight", year.any { it.endTime!!.atZone(ZONE).toLocalDate() != it.startTime.atZone(ZONE).toLocalDate() })
        assertTrue("December 2025 is there as context", shifts.any { it.startTime.atZone(ZONE).year == 2025 })
        assertEquals(year.size, orbit.shiftCount)
    }

    @Test
    fun `the fixture has months whose pay depends on the week before them`() {
        // Otherwise the comparisons below would pass with no pay context at all,
        // and would not notice it going missing.
        val sensitive = Month.entries.filter { month ->
            val alone = shiftsIn(YearMonth.of(2026, month))
            val withoutContext = PayrollCalculator.sumMonthlyPay(alone, settings, profiles, listOf(festival))
            withoutContext.grossByCurrency != payFor(month).grossByCurrency
        }

        assertTrue("months that straddle a pay week: $sensitive", sensitive.size >= 2)
        assertTrue("New Year is one of them", Month.JANUARY in sensitive)
    }

    @Test
    fun `every month's worked and payable minutes are the monthly report's`() {
        Month.entries.forEach { month ->
            val report = reportFor(month)
            val ours = orbit.months[month.ordinal]

            assertEquals("worked minutes in $month", report.workedMinutes, ours.employeeWorkedMinutes)
            assertEquals("payable minutes in $month", report.totalMinutes, ours.employeePayableMinutes)
        }
    }

    @Test
    fun `every month's pay per currency is the monthly pay summary's`() {
        Month.entries.forEach { month ->
            val reported = payFor(month).grossByCurrency
            val ours = orbit.months[month.ordinal].pay

            assertEquals("currencies in $month", reported.keys.sorted(), ours.currencies)
            reported.forEach { (currency, gross) ->
                assertEquals("$currency gross in $month", gross, ours[currency], 1e-6)
            }
        }
    }

    @Test
    fun `the year's pay per currency is the twelve summaries added up`() {
        val twelve = Month.entries.map { payFor(it).grossByCurrency }
        val ours = orbit.persona.estimatedGross!!

        assertEquals(listOf("ILS", "USD"), ours.currencies)
        ours.currencies.forEach { currency ->
            assertEquals(
                "$currency gross for the year",
                twelve.sumOf { it[currency] ?: 0.0 },
                ours[currency],
                1e-6,
            )
        }
    }

    @Test
    fun `the year's hours are the twelve reports plus the project time they leave out`() {
        val reports = Month.entries.map { reportFor(it) }
        val projectMinutes = shifts
            .filter { it.isProjectTime && it.startTime.atZone(ZONE).year == 2026 }
            .sumOf { com.elmtrackr.app.domain.ShiftDurationCalculator.netMinutes(it) ?: 0 }

        assertEquals(
            reports.sumOf { it.workedMinutes } + projectMinutes,
            orbit.bigNumber.workedMinutes,
        )
        assertEquals(
            "Reports counts employee shifts only",
            reports.sumOf { it.shiftCount },
            orbit.shiftCount - shifts.count { it.isProjectTime && it.startTime.atZone(ZONE).year == 2026 },
        )
    }

    @Test
    fun `the ladder's minutes are the payable minutes of the priced shifts`() {
        // Every payable minute of a shift that has a rate sits on exactly one rung.
        val priced = OrbitFixtures.factsOf(
            OrbitInputs(2026, settings, shifts, profiles, listOf(festival)),
        ).filter { it.pay != null }

        assertEquals(
            priced.sumOf { it.payableMinutes },
            orbit.payLadder!!.rows.sumOf { it.minutes },
        )
    }
}
