package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.compensation.RegionPresets
import com.elmtrackr.app.domain.model.CompensationProfile
import com.elmtrackr.app.domain.model.CompensationRules
import com.elmtrackr.app.domain.model.CompensationSnapshot
import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.PayBracket
import com.elmtrackr.app.domain.model.PayCategory
import com.elmtrackr.app.domain.model.RegionCode
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.ShiftPayBreakdown
import com.elmtrackr.app.domain.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Shared building blocks for the Orbit tests.
 *
 * 2026 throughout, in Jerusalem time, because the dates then mean something:
 * 1 January 2026 is a Thursday, so Sundays fall on 4, 11, 18 … January, Fridays on
 * 2, 9, 16 … and the pay week that contains New Year's Day runs from Sunday
 * 28 December 2025.
 */
internal object OrbitFixtures {

    const val YEAR = 2026
    const val USER = "u1"
    val ZONE: ZoneId = ZoneId.of("Asia/Jerusalem")

    fun at(date: String, time: String, zone: ZoneId = ZONE): Instant =
        LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(zone).toInstant()

    /** The Israeli preset: 8 h 36 min day, 125% then 150% overtime, rest from Friday 17:00. */
    fun israeliProfile(
        id: String = "job-il",
        rate: Double? = 50.0,
        name: String = "Café",
        currency: String = "ILS",
        color: String? = null,
        icon: String? = null,
    ): CompensationProfile {
        val preset = RegionPresets.forRegion(RegionCode.IL)
        return CompensationProfile(
            id = id,
            userId = USER,
            name = name,
            regionCode = RegionCode.IL,
            currencyCode = currency,
            timezone = ZONE.id,
            baseHourlyRate = rate,
            rules = preset.rules,
            stackingPolicy = preset.stackingPolicy,
            color = color,
            icon = icon,
        )
    }

    /** Plain hours at the base rate: no overtime, no weekend, no night. */
    fun flatProfile(
        id: String,
        rate: Double? = 40.0,
        name: String = id,
        currency: String = "ILS",
        rules: CompensationRules = FLAT_RULES,
    ): CompensationProfile = CompensationProfile(
        id = id,
        userId = USER,
        name = name,
        regionCode = RegionCode.CUSTOM,
        currencyCode = currency,
        timezone = ZONE.id,
        baseHourlyRate = rate,
        rules = rules,
        stackingPolicy = RegionPresets.forRegion(RegionCode.CUSTOM).stackingPolicy,
    )

    val FLAT_RULES: CompensationRules = RegionPresets.forRegion(RegionCode.CUSTOM).rules.copy(
        overtimeEnabled = false,
        dailyOvertimeTiers = emptyList(),
        weekendEnabled = false,
        holidayEnabled = false,
        holidayManualSpecialDayEnabled = false,
    )

    fun settings(
        defaultProfileId: String? = "job-il",
        refunds: Boolean = false,
        clockStyles: Boolean = true,
    ): UserSettings = UserSettings(
        id = "cfg",
        userId = USER,
        timezone = ZONE.id,
        regionCode = RegionCode.IL,
        currencyCode = "ILS",
        defaultCompensationProfileId = defaultProfileId,
        featuresTravelRefunds = refunds,
        featuresClockStyles = clockStyles,
    )

    /** A completed shift of [minutes], starting at [time] on [date] in Jerusalem. */
    fun shift(
        id: String,
        date: String,
        time: String = "09:00",
        minutes: Int = 480,
        profileId: String? = "job-il",
        breakMinutes: Int = 0,
        special: Boolean = false,
        premiumProfileId: String? = null,
        taskId: String? = null,
        taskName: String? = null,
        taskIcon: String? = null,
        source: CompensationSource = CompensationSource.EMPLOYEE,
        snapshot: CompensationSnapshot? = null,
        updatedAt: Instant? = null,
    ): Shift {
        val start = at(date, time)
        val end = start.plusSeconds(minutes * 60L)
        return Shift(
            id = id,
            userId = USER,
            startTime = start,
            endTime = end,
            breakMinutes = breakMinutes,
            isSpecialDay = special,
            premiumProfileId = premiumProfileId,
            compensationProfileId = profileId,
            compensationSnapshot = snapshot,
            taskId = taskId,
            taskNameSnapshot = taskName,
            taskIconSnapshot = taskIcon,
            compensationSource = source,
            // Clock-out is when a shift is last written unless a test says otherwise.
            updatedAt = updatedAt ?: end,
        )
    }

    fun snapshot(profile: CompensationProfile, rate: Double?, at: Instant = Instant.EPOCH) = CompensationSnapshot(
        profileId = profile.id,
        profileName = profile.name,
        regionCode = profile.regionCode,
        currencyCode = profile.currencyCode,
        timezone = profile.timezone,
        baseHourlyRate = rate,
        rules = profile.rules,
        stackingPolicy = profile.stackingPolicy,
        calculatedAt = at,
    )

    /**
     * A hand-built fact, for the cards that read only dates and minutes.
     *
     * Where a card reads pay, pass [brackets]: they are wrapped in a breakdown as
     * the engine would return one.
     */
    fun fact(
        id: String,
        date: String,
        time: String = "09:00",
        minutes: Int = 480,
        payable: Int = minutes,
        categories: Map<PayCategory, Int> = emptyMap(),
        brackets: List<PayBracket>? = null,
        currency: String = "ILS",
        nightGross: Double = 0.0,
        profileId: String? = "job-il",
        profileName: String? = "Café",
        night: Boolean = false,
        shift: Shift = shift(id, date, time, minutes, profileId),
    ): OrbitShiftFacts = OrbitShiftFacts(
        shift = shift,
        start = shift.startTime.atZone(ZONE),
        workedMinutes = minutes,
        payableMinutes = if (shift.isEmployeePaid) payable else 0,
        categories = categories,
        pay = brackets?.let {
            ShiftPayBreakdown(
                brackets = it,
                totalGross = it.sumOf { bracket -> bracket.amount },
                nightGross = nightGross,
                isSpecial = false,
                currencyCode = currency,
            )
        },
        profileId = if (shift.isEmployeePaid) profileId else null,
        profileName = if (shift.isEmployeePaid) profileName else null,
        isNightShift = night,
    )

    /** A bracket as the engine prices it: `minutes × rate ÷ 60 × multiplier`, no night share. */
    fun bracket(
        minutes: Int,
        multiplier: Double,
        category: PayCategory = if (multiplier > 1.0) PayCategory.DAILY_OVERTIME else PayCategory.REGULAR,
        hourlyRate: Double = 60.0,
    ) = PayBracket(
        label = "",
        minutes = minutes,
        rate = multiplier,
        amount = minutes / 60.0 * hourlyRate * multiplier,
        category = category,
        multiplier = multiplier,
    )

    /** [count] ordinary weekday shifts from [firstDate], one a day, skipping Fridays and Saturdays. */
    fun weekdayShifts(
        count: Int,
        firstDate: String = "2026-03-01",
        time: String = "09:00",
        minutes: Int = 480,
        profileId: String? = "job-il",
        prefix: String = "s",
    ): List<Shift> {
        val out = mutableListOf<Shift>()
        var day = LocalDate.parse(firstDate)
        while (out.size < count) {
            if (day.dayOfWeek != java.time.DayOfWeek.FRIDAY && day.dayOfWeek != java.time.DayOfWeek.SATURDAY) {
                out += shift("$prefix${out.size}", day.toString(), time, minutes, profileId)
            }
            day = day.plusDays(1)
        }
        return out
    }

    fun inputs(
        shifts: List<Shift>,
        settings: UserSettings = settings(),
        profiles: List<CompensationProfile> = listOf(israeliProfile()),
        year: Int = YEAR,
    ) = OrbitInputs(year = year, settings = settings, shifts = shifts, profiles = profiles)

    /** The facts the builder derives, for tests that want the real pipeline under a card. */
    fun factsOf(inputs: OrbitInputs): List<OrbitShiftFacts> =
        OrbitBuilder.facts(inputs, OrbitYearWindow.of(inputs.year, ZONE), ZONE)
}
