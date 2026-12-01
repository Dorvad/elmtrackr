package com.elmtrackr.app.ui.orbit

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elmtrackr.app.domain.model.AbsenceType
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.PayByCurrency
import com.elmtrackr.app.domain.model.RefundClaim
import com.elmtrackr.app.domain.model.RefundDirection
import com.elmtrackr.app.domain.model.RefundProvider
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.orbit.OrbitBuildOptions
import com.elmtrackr.app.domain.orbit.OrbitBuilder
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitClockRunnerUp
import com.elmtrackr.app.domain.orbit.OrbitFavouriteClock
import com.elmtrackr.app.domain.orbit.OrbitFixtures
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import com.elmtrackr.app.domain.orbit.OrbitFixtures.weekdayShifts
import com.elmtrackr.app.domain.orbit.OrbitInputs
import com.elmtrackr.app.domain.orbit.OrbitLeaveDay
import com.elmtrackr.app.domain.orbit.OrbitOffHours
import com.elmtrackr.app.domain.orbit.OrbitOffHoursTile
import com.elmtrackr.app.domain.orbit.OrbitPayLadder
import com.elmtrackr.app.domain.orbit.OrbitPayLadderRow
import com.elmtrackr.app.domain.orbit.OrbitRaise
import com.elmtrackr.app.domain.orbit.OrbitRankedEntry
import com.elmtrackr.app.domain.orbit.OrbitRateStep
import com.elmtrackr.app.domain.orbit.OrbitRankingMode
import com.elmtrackr.app.domain.orbit.OrbitTopTasks
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/**
 * The Orbit viewer, a card at a time: every card in English, in Hebrew and at the
 * largest font size, and the plural-led cards in Arabic and Russian; the loading
 * state; the buttons a screen reader gets; and the image that is shared, with pay
 * hidden and shown.
 *
 * The years are real ones, built by `OrbitBuilder` from fixtures, so what is drawn is
 * what the calculation layer actually produces and not a hand-filled model. The
 * variants of a single card — a favourite clock that was only inferred, a ladder with
 * an "other" rung — replace that one card's model on a built year, because steering
 * the builder into each would take a fixture apiece and show nothing more.
 *
 * Cards 1, 2, 7 and 11 are drawn from [sampleYear], a plain year with few optional
 * cards; the optional cards from [fullYear], which has all of them. Card 6, the raise,
 * is in a year only when the build's flag is on, so its cases build their year the way
 * such a build would.
 *
 * No golden images are committed for these cases yet. They are recorded with the
 * Paparazzi record task, like every other golden in this module.
 */
class OrbitViewerScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = BASE_DEVICE)

    @Before
    fun disableAnimations() {
        Settings.Global.putFloat(paparazzi.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val year: OrbitYear = sampleYear()
    private val cards = year.cards.filter { it in ORBIT_DRAWN_CARDS }

    // ── English ───────────────────────────────────────────────────────────────

    @Test fun bigNumber() = card("orbit-01-big-number", OrbitCardId.BIG_NUMBER)

    @Test fun workClock() = card("orbit-02-work-clock", OrbitCardId.WORK_CLOCK)

    @Test fun streaks() = card("orbit-07-streaks", OrbitCardId.STREAKS)

    @Test fun persona() = card("orbit-11-persona", OrbitCardId.PERSONA)

    @Test fun personaPayShown() = card("orbit-11-persona-pay-shown", OrbitCardId.PERSONA, hidePay = false)

    /** A year whose longest run is one day leads card 7 with its busiest month. */
    @Test fun streaksMonthLed() = card("orbit-07-streaks-month-led", OrbitCardId.STREAKS, year = sparseYear())

    // ── Hebrew: right to left ─────────────────────────────────────────────────

    @Test fun bigNumberHebrew() = card("orbit-01-big-number-he", OrbitCardId.BIG_NUMBER, locale = "iw")

    @Test fun workClockHebrew() = card("orbit-02-work-clock-he", OrbitCardId.WORK_CLOCK, locale = "iw")

    @Test fun streaksHebrew() = card("orbit-07-streaks-he", OrbitCardId.STREAKS, locale = "iw")

    @Test fun personaHebrew() = card("orbit-11-persona-he", OrbitCardId.PERSONA, locale = "iw")

    // ── The largest font size ─────────────────────────────────────────────────

    @Test fun bigNumberLargestFont() = card("orbit-01-big-number-font-200", OrbitCardId.BIG_NUMBER, fontScale = 2f)

    @Test fun workClockLargestFont() = card("orbit-02-work-clock-font-200", OrbitCardId.WORK_CLOCK, fontScale = 2f)

    @Test fun streaksLargestFont() = card("orbit-07-streaks-font-200", OrbitCardId.STREAKS, fontScale = 2f)

    @Test fun personaLargestFont() = card("orbit-11-persona-font-200", OrbitCardId.PERSONA, fontScale = 2f)

    // ── States ────────────────────────────────────────────────────────────────

    @Test fun loading() = capture("orbit-loading") { Viewer(OrbitUiState.Loading) }

    /** With a screen reader exploring by touch, Previous and Next are real buttons. */
    @Test fun explicitControls() = capture("orbit-02-work-clock-talkback") {
        Viewer(OrbitUiState.Ready(year, cards, index = cards.indexOf(OrbitCardId.WORK_CLOCK)), explicitControls = true)
    }

    // ── The share image ───────────────────────────────────────────────────────

    @Test fun shareImagePayHidden() = shareImage("orbit-share-pay-hidden", hidePay = true)

    @Test fun shareImagePayShown() = shareImage("orbit-share-pay-shown", hidePay = false)

    @Test fun shareImageHebrew() = shareImage("orbit-share-he", hidePay = true, locale = "iw")

    // ── Cards 3, 4, 5, 8, 9 and 10 ────────────────────────────────────────────

    private val full: OrbitYear = fullYear()

    @Test fun payLadder() = card("orbit-03-pay-ladder", OrbitCardId.PAY_LADDER, year = full)

    @Test fun payLadderHebrew() = card("orbit-03-pay-ladder-he", OrbitCardId.PAY_LADDER, locale = "iw", year = full)

    @Test fun payLadderLargestFont() =
        card("orbit-03-pay-ladder-font-200", OrbitCardId.PAY_LADDER, fontScale = 2f, year = full)

    /** More rates than rungs: the least used merge into "Other". */
    @Test fun payLadderOtherRung() = card(
        "orbit-03-pay-ladder-other",
        OrbitCardId.PAY_LADDER,
        year = full.copy(
            payLadder = OrbitPayLadderRow(150, 37 * 60 + 20).let { headline ->
                OrbitPayLadder(
                    rows = listOf(
                        OrbitPayLadderRow(200, 9 * 60),
                        OrbitPayLadderRow(175, 22 * 60),
                        headline,
                        OrbitPayLadderRow(null, 6 * 60),
                        OrbitPayLadderRow(100, 1184 * 60),
                    ),
                    headline = headline,
                )
            },
        ),
    )

    /** What the "What do these rates mean?" sheet says, without the sheet around it. */
    @Test fun ratesExplained() = capture("orbit-03-rates-explained") {
        ElmTrackrTheme(darkTheme = true) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.size(360.dp, 800.dp)) { OrbitRatesExplanation(hasOther = true, onClose = {}) }
            }
        }
    }

    @Test fun offHours() = card("orbit-04-off-hours", OrbitCardId.OFF_HOURS, year = full)

    @Test fun offHoursHebrew() = card("orbit-04-off-hours-he", OrbitCardId.OFF_HOURS, locale = "iw", year = full)

    @Test fun offHoursLargestFont() =
        card("orbit-04-off-hours-font-200", OrbitCardId.OFF_HOURS, fontScale = 2f, year = full)

    /** Only nights were worked: one tile, and the other two are not drawn at all. */
    @Test fun offHoursSingleTile() = card(
        "orbit-04-off-hours-single",
        OrbitCardId.OFF_HOURS,
        year = full.copy(
            offHours = OrbitOffHours(
                restDays = null,
                holidays = null,
                nights = OrbitOffHoursTile(18, PayByCurrency.of("ILS", 470.0)),
            ),
        ),
    )

    /** Two jobs paid in two currencies: a line for each, and no total. */
    @Test fun offHoursTwoCurrencies() = card(
        "orbit-04-off-hours-two-currencies",
        OrbitCardId.OFF_HOURS,
        year = full.copy(
            offHours = OrbitOffHours(
                restDays = OrbitOffHoursTile(31, PayByCurrency.from(listOf("ILS" to 2140.0, "USD" to 310.0))),
                holidays = OrbitOffHoursTile(4, PayByCurrency.of("ILS", 610.0)),
                nights = null,
            ),
        ),
    )

    /** The same year with no hourly rate set: the counts stay, the money and its caveat go. */
    @Test fun offHoursNoRate() = noRateYear().let { unpriced ->
        card("orbit-04-off-hours-no-rate", OrbitCardId.OFF_HOURS, year = unpriced)
    }

    @Test fun topTasks() = card("orbit-05-top-tasks", OrbitCardId.TOP_TASKS, year = full)

    @Test fun topTasksHebrew() = card("orbit-05-top-tasks-he", OrbitCardId.TOP_TASKS, locale = "iw", year = full)

    @Test fun topTasksLargestFont() =
        card("orbit-05-top-tasks-font-200", OrbitCardId.TOP_TASKS, fontScale = 2f, year = full)

    /** Someone with more than one job sees the jobs ranked, one of them never named or styled. */
    @Test fun topJobs() = card(
        "orbit-05-top-jobs",
        OrbitCardId.TOP_TASKS,
        year = full.copy(
            topTasks = OrbitTopTasks(
                mode = OrbitRankingMode.JOBS,
                entries = listOf(
                    OrbitRankedEntry("cafe", "Café Nordau", "☕", "#F59E0B", 51_000, 120),
                    OrbitRankedEntry("bar", "The Night Shift Bar", null, null, 22_500, 61),
                    OrbitRankedEntry(null, null, null, null, 7_300, 19),
                ),
            ),
        ),
    )

    // ── Card 6: the raise, as a build with ORBIT_RAISE_CARD on shows it ───────

    private val raised: OrbitYear by lazy { fullYear(includeRaise = true) }

    /** Also the longest sequence there is: eleven segments. */
    @Test fun raise() = card("orbit-06-raise", OrbitCardId.RAISE, year = raised)

    @Test fun raiseHebrew() = card("orbit-06-raise-he", OrbitCardId.RAISE, locale = "iw", year = raised)

    @Test fun raiseLargestFont() = card("orbit-06-raise-font-200", OrbitCardId.RAISE, fontScale = 2f, year = raised)

    /** A raise in the first week of January, after a cut: no room for the old rate's label. */
    @Test fun raiseEarlyInTheYear() = card(
        "orbit-06-raise-early",
        OrbitCardId.RAISE,
        year = raised.copy(
            raise = OrbitRaise(
                profileId = "job-il",
                profileName = "",
                date = LocalDate.of(2026, 1, 6),
                oldRate = 40.0,
                newRate = 46.5,
                currencyCode = "USD",
                valueSince = 0.0,
                steps = listOf(
                    OrbitRateStep(LocalDate.of(2026, 1, 1), 44.0),
                    OrbitRateStep(LocalDate.of(2026, 1, 4), 40.0),
                    OrbitRateStep(LocalDate.of(2026, 1, 6), 46.5),
                ),
            ),
        ),
    )

    @Test fun timeOff() = card("orbit-08-time-off", OrbitCardId.TIME_OFF, year = full)

    @Test fun timeOffHebrew() = card("orbit-08-time-off-he", OrbitCardId.TIME_OFF, locale = "iw", year = full)

    @Test fun timeOffLargestFont() =
        card("orbit-08-time-off-font-200", OrbitCardId.TIME_OFF, fontScale = 2f, year = full)

    @Test fun commute() = card("orbit-09-commute", OrbitCardId.COMMUTE, year = full)

    @Test fun commuteHebrew() = card("orbit-09-commute-he", OrbitCardId.COMMUTE, locale = "iw", year = full)

    @Test fun commuteLargestFont() =
        card("orbit-09-commute-font-200", OrbitCardId.COMMUTE, fontScale = 2f, year = full)

    /** An Evolution face, read from the log: the creature, its hours and how often it grew. */
    @Test fun favouriteClock() = card("orbit-10-clock", OrbitCardId.FAVOURITE_CLOCK, year = full)

    @Test fun favouriteClockHebrew() =
        card("orbit-10-clock-he", OrbitCardId.FAVOURITE_CLOCK, locale = "iw", year = full)

    @Test fun favouriteClockLargestFont() =
        card("orbit-10-clock-font-200", OrbitCardId.FAVOURITE_CLOCK, fontScale = 2f, year = full)

    /** Too little of the year logged: the face on the clock today, and no hours claimed. */
    @Test fun favouriteClockApproximate() = card(
        "orbit-10-clock-approx",
        OrbitCardId.FAVOURITE_CLOCK,
        year = full.copy(
            favouriteClock = OrbitFavouriteClock(
                face = ClockStyle.AURORA,
                loggedMinutes = null,
                approximate = true,
                runnerUps = listOf(OrbitClockRunnerUp(ClockStyle.VINYL, null)),
                evolutionGrowths = null,
            ),
        ),
    )

    /** An inferred Evolution favourite: the creature, and a rounded "about" for its growth. */
    @Test fun favouriteClockApproximateEvolution() = card(
        "orbit-10-clock-approx-evolution",
        OrbitCardId.FAVOURITE_CLOCK,
        year = full.copy(
            favouriteClock = OrbitFavouriteClock(
                face = ClockStyle.EMBER,
                loggedMinutes = null,
                approximate = true,
                runnerUps = emptyList(),
                evolutionGrowths = 1034,
            ),
        ),
    )

    /** A face from the bundled set, with its hours: a light-plated face on Orbit's dark page. */
    @Test fun favouriteClockPlainFace() = card(
        "orbit-10-clock-face",
        OrbitCardId.FAVOURITE_CLOCK,
        year = full.copy(
            favouriteClock = OrbitFavouriteClock(
                face = ClockStyle.CLASSIC,
                loggedMinutes = 640 * 60,
                approximate = false,
                runnerUps = listOf(
                    OrbitClockRunnerUp(ClockStyle.RETRO, 4_000),
                    OrbitClockRunnerUp(ClockStyle.SPROUT, 900),
                ),
                evolutionGrowths = null,
            ),
        ),
    )

    /** A face that prints its own figures: the picker's sample ones, and labelled as such. */
    @Test fun favouriteClockOwnReading() = card(
        "orbit-10-clock-face-own-reading",
        OrbitCardId.FAVOURITE_CLOCK,
        year = full.copy(
            favouriteClock = OrbitFavouriteClock(
                face = ClockStyle.READOUT,
                loggedMinutes = 212 * 60,
                approximate = false,
                runnerUps = emptyList(),
                evolutionGrowths = null,
            ),
        ),
    )

    /**
     * A Holiday face as the favourite. The card draws any face that is not a creature
     * through the clock-face canvas, so the pack's faces arrive here with no code of
     * their own; this is the case that would show it if one of them did not. The
     * second runner-up is the face stored as ORBIT, under the name it has had since
     * the year in review took that one.
     */
    @Test fun favouriteClockHolidayFace() = card(
        "orbit-10-clock-holiday-face",
        OrbitCardId.FAVOURITE_CLOCK,
        year = full.copy(
            favouriteClock = OrbitFavouriteClock(
                face = ClockStyle.EVERGREEN,
                loggedMinutes = 96 * 60,
                approximate = false,
                runnerUps = listOf(
                    OrbitClockRunnerUp(ClockStyle.SNOWFALL, 2_400),
                    OrbitClockRunnerUp(ClockStyle.ORBIT, 1_100),
                ),
                evolutionGrowths = null,
            ),
        ),
    )

    // ── Arabic and Russian ────────────────────────────────────────────────────
    // Not every card again: the ones where these two languages differ most from
    // English and from each other. Cards 7 and 3 lead with a plural — nineteen days,
    // and hours beside a percentage each language writes its own way; card 5 opens a
    // line with a name the user typed, in Latin letters; and card 11 holds the
    // longest labels in the narrowest columns.

    @Test fun streaksArabic() = card("orbit-07-streaks-ar", OrbitCardId.STREAKS, locale = "ar")

    @Test fun streaksRussian() = card("orbit-07-streaks-ru", OrbitCardId.STREAKS, locale = "ru")

    @Test fun payLadderArabic() = card("orbit-03-pay-ladder-ar", OrbitCardId.PAY_LADDER, locale = "ar", year = full)

    @Test fun payLadderRussian() = card("orbit-03-pay-ladder-ru", OrbitCardId.PAY_LADDER, locale = "ru", year = full)

    @Test fun topTasksArabic() = card("orbit-05-top-tasks-ar", OrbitCardId.TOP_TASKS, locale = "ar", year = full)

    @Test fun topTasksRussian() = card("orbit-05-top-tasks-ru", OrbitCardId.TOP_TASKS, locale = "ru", year = full)

    /**
     * Pay shown, in all three: the amount is the widest value the share preview has
     * to fit beside a label, and the preview is narrower than the image it previews.
     */
    @Test fun personaPayShownHebrew() =
        card("orbit-11-persona-pay-shown-he", OrbitCardId.PERSONA, locale = "iw", hidePay = false)

    @Test fun personaPayShownArabic() =
        card("orbit-11-persona-pay-shown-ar", OrbitCardId.PERSONA, locale = "ar", hidePay = false)

    @Test fun personaPayShownRussian() =
        card("orbit-11-persona-pay-shown-ru", OrbitCardId.PERSONA, locale = "ru", hidePay = false)

    /** The last card of the longest sequence a default build shows: ten segments, all filled. */
    @Test fun fullSequenceProgress() = card("orbit-11-persona-full-sequence", OrbitCardId.PERSONA, year = full)

    private fun card(
        name: String,
        card: OrbitCardId,
        locale: String? = null,
        fontScale: Float = 1f,
        hidePay: Boolean = true,
        year: OrbitYear = this.year,
    ) = capture(name, locale, fontScale) {
        val shown = year.cards.filter { it in ORBIT_DRAWN_CARDS }
        Viewer(OrbitUiState.Ready(year, shown, index = shown.indexOf(card), hidePay = hidePay))
    }

    @Composable
    private fun Viewer(state: OrbitUiState, explicitControls: Boolean = false) {
        OrbitViewerContent(
            state = state,
            // Held still: no countdown, so the progress bar is the same on every run.
            autoAdvance = false,
            explicitControls = explicitControls,
            onNext = {},
            onPrevious = {},
            onClose = {},
            personaActions = OrbitPersonaActions(),
        )
    }

    /** The share picture on its own 9:16 canvas, at the proportions it is exported in. */
    private fun shareImage(name: String, hidePay: Boolean, locale: String? = null) =
        capture(name, locale) {
            Box(Modifier.size(360.dp, 640.dp)) {
                OrbitShareImage(rememberOrbitShareModel(year, hidePay))
            }
        }

    private fun capture(
        name: String,
        locale: String? = null,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        val rtl = locale in RTL_LOCALES
        if (locale != null) {
            paparazzi.unsafeUpdateConfig(
                deviceConfig = BASE_DEVICE.copy(
                    locale = locale,
                    layoutDirection = if (rtl) {
                        com.android.resources.LayoutDirection.RTL
                    } else {
                        com.android.resources.LayoutDirection.LTR
                    },
                ),
            )
        }
        paparazzi.snapshot(name = name) {
            CompositionLocalProvider(
                LocalDensity provides Density(2f, fontScale),
                LocalReduceMotion provides true,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current,
            ) {
                // The light theme on purpose: Orbit is dark in both, and this is the
                // one that would show it if a colour were taken from the theme.
                ElmTrackrTheme(darkTheme = false) {
                    Surface(
                        modifier = Modifier.size(360.dp, 800.dp),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Box(Modifier.size(360.dp, 800.dp)) { content() }
                    }
                }
            }
        }
    }

    private companion object {
        val BASE_DEVICE = DeviceConfig.PIXEL_5.copy(screenWidth = 720, screenHeight = 1600)
        val RTL_LOCALES = setOf("iw", "ar")
        val TODAY: LocalDate = LocalDate.of(2026, 12, 10)

        /**
         * A full year: weekdays from January to late August, with the Fridays and
         * Saturdays of mid-August worked as well — a nineteen-day run, longer than
         * the card has chips for — then a six-week gap and an autumn of shifts.
         */
        fun sampleYear(): OrbitYear {
            val spring = weekdayShifts(170, firstDate = "2026-01-04", time = "08:30", minutes = 540)
            val weekends = listOf("2026-08-07", "2026-08-08", "2026-08-14", "2026-08-15")
                .mapIndexed { i, date -> shift("w$i", date, time = "09:00", minutes = 420) }
            val autumn = weekdayShifts(40, firstDate = "2026-10-11", time = "08:30", minutes = 540, prefix = "a")
            return OrbitBuilder.build(OrbitFixtures.inputs(spring + weekends + autumn), TODAY)!!
        }

        /**
         * A year with every optional card in it, on the Israeli preset at ₪50 an hour.
         *
         * Ordinary weekdays from January to July; in August long days, Saturdays —
         * two of them long — a week and a half of nights, and two Fridays marked as
         * holidays; leave in September; an autumn of weekdays. Five tasks with their
         * own emoji, one of them never given a colour. Rides with four providers.
         * Most of the year on Fern, with enough on Aurora and Ember to be runner-ups.
         */
        fun fullYear(profileRate: Double? = 50.0, includeRaise: Boolean = false): OrbitYear {
            val job = israeliProfile(rate = profileRate)
            // For the raise: every shift carries the rate it was clocked out at, 48 an
            // hour until 3 March and 52 from then on.
            val raiseDay = OrbitFixtures.at("2026-03-03", "00:00")
            val shifts = fullYearShifts().map { s ->
                if (!includeRaise) return@map s
                s.copy(
                    compensationSnapshot = OrbitFixtures.snapshot(job, if (s.startTime.isBefore(raiseDay)) 48.0 else 52.0),
                )
            }
            val faces = shifts.mapIndexed { index, s ->
                s.id to when {
                    index % 10 == 3 -> ClockStyle.AURORA
                    index % 25 == 7 -> ClockStyle.EMBER
                    else -> ClockStyle.FERN
                }
            }.toMap()
            return OrbitBuilder.build(
                OrbitInputs(
                    year = OrbitFixtures.YEAR,
                    settings = OrbitFixtures.settings(refunds = true),
                    shifts = shifts,
                    profiles = listOf(job),
                    tasks = TASKS,
                    leaveDays = LEAVE,
                    refundClaims = rides(shifts),
                    clockFaceLog = faces,
                ),
                TODAY,
                OrbitBuildOptions(includeRaise = includeRaise),
            )!!
        }

        /** [fullYear] for someone who never entered an hourly rate. */
        fun noRateYear(): OrbitYear = fullYear(profileRate = null)

        private val TASKS = listOf(
            Task(id = "kitchen", userId = OrbitFixtures.USER, name = "Kitchen", icon = "🍳", color = "#F43F5E", hourlyRate = 0.0),
            Task(id = "bar", userId = OrbitFixtures.USER, name = "Bar", icon = "🍸", color = "#0EA5E9", hourlyRate = 0.0),
            Task(id = "events", userId = OrbitFixtures.USER, name = "Events", icon = "🎉", color = "#7C3AED", hourlyRate = 0.0),
            // Never given a colour: the card finds it one nobody else is wearing.
            Task(id = "inventory", userId = OrbitFixtures.USER, name = "Inventory", icon = "📦", hourlyRate = 0.0),
            Task(id = "training", userId = OrbitFixtures.USER, name = "Training", icon = "📚", color = "#F59E0B", hourlyRate = 0.0),
        )

        /** Twenty slots: nine of kitchen, five of bar, three of events, two of inventory, one of training. */
        private val TASK_ROTA = listOf(
            "kitchen", "bar", "kitchen", "events", "kitchen", "bar", "kitchen", "inventory", "kitchen", "bar",
            "kitchen", "events", "kitchen", "bar", "kitchen", "training", "kitchen", "bar", "events", "inventory",
        )

        private fun fullYearShifts(): List<Shift> {
            val spring = weekdayShifts(150, firstDate = "2026-01-04", time = "08:30", minutes = 540)
            val longDays = weekdayShifts(12, firstDate = "2026-08-02", time = "08:00", minutes = 690, prefix = "l")
            val saturdays = listOf("2026-08-08" to 420, "2026-08-15" to 420, "2026-08-22" to 660, "2026-08-29" to 660)
                .mapIndexed { i, (date, minutes) -> shift("w$i", date, time = "09:00", minutes = minutes) }
            val nights = weekdayShifts(8, firstDate = "2026-08-23", time = "22:00", minutes = 480, prefix = "n")
            val holidays = listOf("2026-04-03", "2026-09-11")
                .mapIndexed { i, date -> shift("h$i", date, time = "08:00", minutes = 360, special = true) }
            val autumn = weekdayShifts(40, firstDate = "2026-10-11", time = "08:30", minutes = 540, prefix = "a")
            return (spring + longDays + saturdays + nights + holidays + autumn)
                .mapIndexed { index, s -> s.copy(taskId = TASK_ROTA[index % TASK_ROTA.size]) }
        }

        /** Nine vacation days, five of them in a row, and three sick days. */
        private val LEAVE: List<OrbitLeaveDay> =
            listOf("09-06", "09-07", "09-08", "09-09", "09-10", "09-20", "09-21", "10-04", "10-05")
                .map { OrbitLeaveDay(LocalDate.parse("2026-$it"), AbsenceType.VACATION) } +
                listOf("09-14", "09-15", "10-06")
                    .map { OrbitLeaveDay(LocalDate.parse("2026-$it"), AbsenceType.SICK) }

        /** Sixty-nine rides: 38 Lime, 21 Dott, 6 Bird and 4 taxis; 41 of them to work. */
        private fun rides(shifts: List<Shift>): List<RefundClaim> {
            val providers = List(38) { RefundProvider.LIME } + List(21) { RefundProvider.DOTT } +
                List(6) { RefundProvider.BIRD } + List(4) { RefundProvider.TAXI }
            return providers.mapIndexed { index, provider ->
                val ridden = shifts[index]
                RefundClaim(
                    id = "ride$index",
                    shiftId = ridden.id,
                    userId = OrbitFixtures.USER,
                    direction = if (index < 41) RefundDirection.TO_WORK else RefundDirection.FROM_WORK,
                    provider = provider,
                    amount = if (provider == RefundProvider.TAXI) 34.0 else 8.0,
                    rideAt = ridden.startTime,
                )
            }
        }

        /** Every other working day: no two days in a row, so no streak to speak of. */
        fun sparseYear(): OrbitYear {
            val shifts = (0 until 30).map { i ->
                shift("p$i", LocalDate.of(2026, 3, 1).plusDays(i * 2L).toString(), minutes = 480)
            }
            return OrbitBuilder.build(OrbitFixtures.inputs(shifts), TODAY)!!
        }
    }
}
