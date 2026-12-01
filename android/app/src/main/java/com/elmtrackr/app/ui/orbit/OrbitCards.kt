package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.orbit.OrbitBigNumber
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitComparison
import com.elmtrackr.app.domain.orbit.OrbitComparisonKind
import com.elmtrackr.app.domain.orbit.OrbitDayRun
import com.elmtrackr.app.domain.orbit.OrbitHeatmap
import com.elmtrackr.app.domain.orbit.OrbitPersona
import com.elmtrackr.app.domain.orbit.OrbitPersonaCard
import com.elmtrackr.app.domain.orbit.OrbitStreaks
import com.elmtrackr.app.domain.orbit.OrbitStreaksHeadline
import com.elmtrackr.app.domain.orbit.OrbitWorkClock
import com.elmtrackr.app.domain.orbit.OrbitYear
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitBackground
import com.elmtrackr.app.ui.theme.OrbitBarQuiet
import com.elmtrackr.app.ui.theme.OrbitGlow
import com.elmtrackr.app.ui.theme.OrbitGlowCool
import com.elmtrackr.app.ui.theme.OrbitGlowCoolAlt
import com.elmtrackr.app.ui.theme.OrbitGlowWarm
import com.elmtrackr.app.ui.theme.OrbitGlowWarmAlt
import com.elmtrackr.app.ui.theme.OrbitHighlight
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitOnHighlight
import com.elmtrackr.app.ui.theme.OrbitPanel
import com.elmtrackr.app.ui.theme.OrbitPeachInk
import com.elmtrackr.app.ui.theme.OrbitProgress
import com.elmtrackr.app.ui.theme.OrbitTrack
import com.elmtrackr.app.ui.theme.Spacing
import java.text.NumberFormat
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.format.TextStyle as DateTextStyle

// ─────────────────────────────────────────────────────────────────────────────
// THE CARDS THIS BUILD DRAWS
//
// One place, two lists. A card is added by putting it in ORBIT_DRAWN_CARDS and giving
// it a branch in OrbitCard and orbitGlowFor. Until a card is in the set the viewer
// leaves it out of the sequence and the progress bar, so a year that qualifies for a
// card this build cannot draw never shows a blank page. Every card has a drawing now.
// The raise (card 6) has one too, but it reaches the sequence only in a build with the
// ORBIT_RAISE_CARD flag on: that is decided where the year is built, not here.
// ─────────────────────────────────────────────────────────────────────────────

/** The cards this build has a composable for, which is the sequence the viewer shows. */
internal val ORBIT_DRAWN_CARDS: Set<OrbitCardId> = setOf(
    OrbitCardId.BIG_NUMBER,
    OrbitCardId.WORK_CLOCK,
    OrbitCardId.PAY_LADDER,
    OrbitCardId.OFF_HOURS,
    OrbitCardId.TOP_TASKS,
    OrbitCardId.RAISE,
    OrbitCardId.STREAKS,
    OrbitCardId.TIME_OFF,
    OrbitCardId.COMMUTE,
    OrbitCardId.FAVOURITE_CLOCK,
    OrbitCardId.PERSONA,
)

/**
 * The soft colour behind [card]. Neighbouring cards differ, so the sequence moves.
 *
 * Laid out so that cards that follow one another do not share a picture, in the full
 * sequence and in the common shorter ones. There are four pictures and eleven cards, so
 * a few rare sequences repeat one — and the shortest of all does: streaks is followed
 * directly by the persona, and both are warm.
 * The glow also decides the accent ink a card may use: aqua on the cool ones, peach on
 * the warm, which is what the contrast test holds each to.
 */
internal fun orbitGlowFor(card: OrbitCardId): OrbitGlow = when (card) {
    OrbitCardId.BIG_NUMBER -> OrbitGlowCool
    OrbitCardId.WORK_CLOCK -> OrbitGlowCoolAlt
    OrbitCardId.PAY_LADDER -> OrbitGlowWarm
    OrbitCardId.OFF_HOURS -> OrbitGlowCool
    OrbitCardId.TOP_TASKS -> OrbitGlowWarmAlt
    OrbitCardId.RAISE -> OrbitGlowCoolAlt
    OrbitCardId.STREAKS -> OrbitGlowWarm
    OrbitCardId.TIME_OFF -> OrbitGlowWarmAlt
    OrbitCardId.COMMUTE -> OrbitGlowCool
    OrbitCardId.FAVOURITE_CLOCK -> OrbitGlowCoolAlt
    OrbitCardId.PERSONA -> OrbitGlowWarm
}

/** What card 11's controls do. Grouped so the viewer passes one thing down. */
internal class OrbitPersonaActions(
    val onHidePayChange: (Boolean) -> Unit = {},
    val onShare: () -> Unit = {},
    val onReplay: () -> Unit = {},
    val onOpenReports: () -> Unit = {},
)

/**
 * Draws [card] from [year]. A card not in [ORBIT_DRAWN_CARDS] draws nothing, and
 * neither does one whose model is missing — the builder decides which cards a year
 * has, and a card asked for without its model has nothing to say.
 *
 * @param onHold a card calls this with true while it has something open over itself
 *   (the pay ladder's explanation), so the viewer does not move on behind it.
 */
@Composable
internal fun OrbitCard(
    card: OrbitCardId,
    year: OrbitYear,
    hidePay: Boolean,
    personaActions: OrbitPersonaActions,
    modifier: Modifier = Modifier,
    onHold: (Boolean) -> Unit = {},
) {
    when (card) {
        OrbitCardId.BIG_NUMBER -> OrbitBigNumberCard(year.bigNumber, modifier)
        OrbitCardId.WORK_CLOCK -> OrbitWorkClockCard(year.workClock, modifier)
        OrbitCardId.PAY_LADDER -> year.payLadder?.let { OrbitPayLadderCard(it, onHold, modifier) }
        OrbitCardId.OFF_HOURS -> year.offHours?.let { OrbitOffHoursCard(it, modifier) }
        OrbitCardId.TOP_TASKS -> year.topTasks?.let { OrbitTopTasksCard(it, modifier) }
        OrbitCardId.RAISE -> year.raise?.let { OrbitRaiseCard(it, modifier) }
        OrbitCardId.STREAKS -> OrbitStreaksCard(year.streaks, modifier)
        OrbitCardId.TIME_OFF -> year.timeOff?.let { OrbitTimeOffCard(it, modifier) }
        OrbitCardId.COMMUTE -> year.commute?.let { OrbitCommuteCard(it, modifier) }
        OrbitCardId.FAVOURITE_CLOCK -> year.favouriteClock?.let { OrbitFavouriteClockCard(it, modifier) }
        OrbitCardId.PERSONA -> OrbitPersonaCardContent(year, hidePay, personaActions, modifier)
    }
}

// ── Card 1: the big number ───────────────────────────────────────────────────

@Composable
internal fun OrbitBigNumberCard(card: OrbitBigNumber, modifier: Modifier = Modifier) {
    val locale = appLocale()
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_big_number_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s6))
            OrbitFigure(orbitCount(card.hours, locale))
            Text(
                pluralStringResource(R.plurals.orbit_big_number_unit, card.hours),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = OrbitInk,
            )
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(pluralStringResource(R.plurals.orbit_big_number_shifts, card.shiftCount, card.shiftCount))
        },
        bottom = {
            card.comparison?.let { comparison ->
                OrbitPanelBox {
                    if (comparison.kind == OrbitComparisonKind.FLIGHT_TEL_AVIV_NEW_YORK) {
                        OrbitFlightArc(
                            from = stringResource(R.string.orbit_comparison_airport_from),
                            to = stringResource(R.string.orbit_comparison_airport_to),
                        )
                        Spacer(Modifier.height(Spacing.s14))
                    }
                    Text(
                        orbitComparisonText(comparison),
                        style = MaterialTheme.typography.titleLarge,
                        color = OrbitInk,
                    )
                }
            }
        },
    )
}

@Composable
private fun orbitComparisonText(comparison: OrbitComparison): String = pluralStringResource(
    when (comparison.kind) {
        OrbitComparisonKind.FLIGHT_TEL_AVIV_NEW_YORK -> R.plurals.orbit_comparison_flights
        OrbitComparisonKind.TV_DRAMA_SEASON -> R.plurals.orbit_comparison_tv
        OrbitComparisonKind.FEATURE_FILM -> R.plurals.orbit_comparison_films
    },
    comparison.count,
    comparison.count,
)

// ── Card 2: the work clock ───────────────────────────────────────────────────

@Composable
internal fun OrbitWorkClockCard(card: OrbitWorkClock, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val time = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }
    val dayLabels = card.heatmap.days.map { it.getDisplayName(DateTextStyle.SHORT_STANDALONE, locale) }
    val hourLabels = listOf(0, 6, 12, 18, 24).map { String.format(locale, "%02d", it) }
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_work_clock_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(stringResource(R.string.orbit_work_clock_headline, card.usualClockIn.format(time)))
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(stringResource(R.string.orbit_work_clock_sub))
        },
        bottom = {
            OrbitHeatmapChart(
                heatmap = card.heatmap,
                dayLabels = dayLabels,
                hourLabels = hourLabels,
                description = orbitHeatmapDescription(card.heatmap, locale, time),
            )
            Spacer(Modifier.height(Spacing.s20))
            OrbitNote(
                icon = Icons.Filled.Schedule,
                tint = OrbitAquaInk,
                text = stringResource(
                    R.string.orbit_work_clock_footer,
                    LocalTime.of(card.busiestStartWindow.startHour, 0).format(time),
                    LocalTime.of(card.busiestStartWindow.endHour % 24, 0).format(time),
                ),
            )
        },
    )
}

/** The heatmap in a sentence: the weekday and hour with the most time in it. */
@Composable
private fun orbitHeatmapDescription(heatmap: OrbitHeatmap, locale: Locale, time: DateTimeFormatter): String {
    var bestRow = 0
    var bestHour = 0
    var best = -1
    heatmap.minutes.forEachIndexed { row, hours ->
        hours.forEachIndexed { hour, minutes ->
            if (minutes > best) {
                best = minutes
                bestRow = row
                bestHour = hour
            }
        }
    }
    return stringResource(
        R.string.orbit_heatmap_description,
        heatmap.days[bestRow].getDisplayName(DateTextStyle.FULL_STANDALONE, locale),
        LocalTime.of(bestHour, 0).format(time),
    )
}

// ── Card 7: streaks and breaks ───────────────────────────────────────────────

/** Day chips the card has room for. A longer run ends in a "+N" chip. */
private const val STREAK_CHIPS = 12
private const val STREAK_CHIPS_PER_ROW = 6

@Composable
internal fun OrbitStreaksCard(card: OrbitStreaks, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val dayMonth = remember(locale) { orbitDayMonthFormatter(locale) }
    val busiest = orbitMonthName(card.busiestMonth, locale)
    val streakLeads = card.headline == OrbitStreaksHeadline.STREAK
    val monthLabels = Month.entries.map { it.getDisplayName(DateTextStyle.NARROW_STANDALONE, locale) }
    val monthDescription = Month.entries.mapIndexed { index, month ->
        val hours = card.monthlyWorkedMinutes.getOrElse(index) { 0 } / 60
        pluralStringResource(R.plurals.orbit_month_hours, hours, hours, orbitMonthName(month, locale))
    }.joinToString(", ")
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_streaks_eyebrow), OrbitPeachInk)
            Spacer(Modifier.height(Spacing.s8))
            if (streakLeads) {
                val run = card.longestStreak
                OrbitHeadline(pluralStringResource(R.plurals.orbit_streaks_headline, run.days, run.days))
                Spacer(Modifier.height(Spacing.s10))
                OrbitSubline(
                    stringResource(R.string.orbit_streaks_sub, run.start.format(dayMonth), run.end.format(dayMonth)),
                )
                Spacer(Modifier.height(Spacing.s18))
                OrbitStreakChips(run, locale)
            } else {
                // A one-day "streak" is not a streak; the card leads with the month.
                OrbitHeadline(stringResource(R.string.orbit_streaks_headline_month, busiest))
            }
        },
        bottom = {
            if (streakLeads) {
                Text(
                    stringResource(R.string.orbit_streaks_busiest, busiest),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = OrbitInk,
                )
                Spacer(Modifier.height(Spacing.s12))
            }
            OrbitMonthBars(
                minutes = card.monthlyWorkedMinutes,
                highlightIndex = card.busiestMonth.ordinal,
                labels = monthLabels,
                description = monthDescription,
            )
            card.longestBreak?.let { gap ->
                Spacer(Modifier.height(Spacing.s16))
                OrbitNote(
                    icon = null,
                    tint = OrbitPeachInk,
                    text = pluralStringResource(
                        R.plurals.orbit_streaks_break,
                        gap.days,
                        gap.days,
                        orbitMonthName(orbitBreakMonth(gap), locale),
                    ),
                )
            }
        },
    )
}

/**
 * The month a break is said to be "in": the one that holds most of its days.
 *
 * A break is named by one month because that is how a person remembers it — "I was
 * off in September" — and its first day is the wrong month to name whenever the
 * break starts at the end of one: six weeks off from 28 August are not a break "in
 * August". On a tie the earlier month is named.
 */
internal fun orbitBreakMonth(gap: OrbitDayRun): Month =
    generateSequence(gap.start) { it.plusDays(1) }
        .takeWhile { !it.isAfter(gap.end) }
        .groupingBy { it.month to it.year }
        .eachCount()
        .entries
        // Insertion order is calendar order, and maxByOrNull keeps the first of equals.
        .maxByOrNull { it.value }
        ?.key?.first
        ?: gap.start.month

/** The days of the run as chips, the day of the month on each, six to a row. */
@Composable
private fun OrbitStreakChips(run: OrbitDayRun, locale: Locale) {
    val days = generateSequence(run.start) { it.plusDays(1) }.take(run.days).toList()
    val shown = if (days.size > STREAK_CHIPS) days.take(STREAK_CHIPS - 1) else days
    val hidden = days.size - shown.size
    val labels: List<String> = shown.map { String.format(locale, "%d", it.dayOfMonth) } +
        if (hidden > 0) listOf(stringResource(R.string.orbit_streaks_more_days, hidden)) else emptyList()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        labels.chunked(STREAK_CHIPS_PER_ROW).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                row.forEachIndexed { index, label ->
                    val isMore = hidden > 0 && rowIndex * STREAK_CHIPS_PER_ROW + index == labels.lastIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(Spacing.s14))
                            .background(if (isMore) OrbitBarQuiet else OrbitHighlight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isMore) OrbitInk else OrbitOnHighlight,
                            maxLines = 1,
                        )
                    }
                }
                // Keep a short last row's chips the same width as the rows above.
                repeat(STREAK_CHIPS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ── Card 11: persona and share ───────────────────────────────────────────────

@Composable
internal fun OrbitPersonaCardContent(
    year: OrbitYear,
    hidePay: Boolean,
    actions: OrbitPersonaActions,
    modifier: Modifier = Modifier,
) {
    val share = rememberOrbitShareModel(year, hidePay)
    OrbitCardLayout(
        modifier = modifier,
        top = {
            Column(Modifier.semantics(mergeDescendants = true) { }) {
                OrbitEyebrow(stringResource(R.string.orbit_persona_eyebrow, year.year), OrbitPeachInk)
                Spacer(Modifier.height(Spacing.s4))
                OrbitHeadline(
                    orbitPersonaName(year.persona.persona),
                    maxSize = 52.sp,
                    maxLines = 2,
                )
                Spacer(Modifier.height(Spacing.s8))
                OrbitSubline(orbitPersonaDescription(year.persona))
            }
            Spacer(Modifier.height(Spacing.s24))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val previewLabel = stringResource(R.string.orbit_share_preview_description)
                // A picture of the picture: the shared image is drawn at one fixed
                // text size whatever the phone's font setting, so its preview is
                // too. At the largest font size the card's own text would otherwise
                // outgrow the card and show "1…" where the hours are.
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
                ) {
                    OrbitShareCard(
                        model = share,
                        modifier = Modifier
                            .width(236.dp)
                            .semantics(mergeDescendants = true) { contentDescription = previewLabel },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s24))
        },
        bottom = {
            // Offered only when there is a figure to hide. With no rate set there is
            // nothing the image could give away, and a switch that changes nothing
            // would be a question with no answer.
            if (year.persona.estimatedGross != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(CornerRadius.Button))
                        .background(OrbitPanel)
                        .toggleable(value = hidePay, role = Role.Switch, onValueChange = actions.onHidePayChange)
                        .padding(horizontal = Spacing.s16, vertical = Spacing.s8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.orbit_hide_pay),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = OrbitInk,
                    )
                    Switch(
                        checked = hidePay,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OrbitOnHighlight,
                            checkedTrackColor = OrbitHighlight,
                            uncheckedThumbColor = OrbitInkSoft,
                            uncheckedTrackColor = OrbitTrack,
                            uncheckedBorderColor = OrbitInkSoft,
                        ),
                    )
                }
                if (!hidePay) {
                    Spacer(Modifier.height(Spacing.s8))
                    OrbitDisclaimer()
                }
                Spacer(Modifier.height(Spacing.s12))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s10)) {
                OrbitButton(
                    text = stringResource(R.string.orbit_share),
                    icon = Icons.Filled.Share,
                    container = OrbitProgress,
                    content = OrbitBackground,
                    onClick = actions.onShare,
                    modifier = Modifier.weight(1f),
                )
                OrbitButton(
                    text = stringResource(R.string.orbit_replay),
                    icon = Icons.Filled.Refresh,
                    container = OrbitPanel,
                    content = OrbitInk,
                    onClick = actions.onReplay,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Layout.minTouchTarget)
                    .clip(RoundedCornerShape(Spacing.s14))
                    .clickable(role = Role.Button, onClick = actions.onOpenReports),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.orbit_see_reports),
                    style = MaterialTheme.typography.titleMedium,
                    color = OrbitInk,
                    textDecoration = TextDecoration.Underline,
                    textAlign = TextAlign.Center,
                )
            }
        },
    )
}

@Composable
internal fun orbitPersonaName(persona: OrbitPersona): String = stringResource(
    when (persona) {
        OrbitPersona.JUGGLER -> R.string.orbit_persona_juggler
        OrbitPersona.NIGHT_OWL -> R.string.orbit_persona_night_owl
        OrbitPersona.WEEKEND_WARRIOR -> R.string.orbit_persona_weekend_warrior
        OrbitPersona.OVERTIME_CLIMBER -> R.string.orbit_persona_overtime_climber
        OrbitPersona.EARLY_BIRD -> R.string.orbit_persona_early_bird
        OrbitPersona.METRONOME -> R.string.orbit_persona_metronome
        OrbitPersona.STEADY_HAND -> R.string.orbit_persona_steady_hand
    },
)

/** The persona's one line, with the figure it quotes. What [OrbitPersonaCard.value] is depends on the persona. */
@Composable
private fun orbitPersonaDescription(card: OrbitPersonaCard): String {
    val locale = appLocale()
    val value = card.value
    fun hour() = LocalTime.of(value.coerceIn(0, 23), 0).format(DateTimeFormatter.ofPattern("HH:mm", locale))
    return when (card.persona) {
        OrbitPersona.JUGGLER -> pluralStringResource(R.plurals.orbit_persona_juggler_desc, value, value)
        OrbitPersona.NIGHT_OWL -> stringResource(R.string.orbit_persona_night_owl_desc, hour())
        OrbitPersona.WEEKEND_WARRIOR -> stringResource(R.string.orbit_persona_weekend_warrior_desc, value)
        OrbitPersona.OVERTIME_CLIMBER ->
            pluralStringResource(R.plurals.orbit_persona_overtime_climber_desc, value, value)
        OrbitPersona.EARLY_BIRD -> stringResource(R.string.orbit_persona_early_bird_desc, hour())
        // Half the year's clock-ins to the same minute is a spread of nothing, and
        // "within 0 minutes" is not a sentence.
        OrbitPersona.METRONOME -> if (value <= 0) {
            stringResource(R.string.orbit_persona_metronome_desc_exact)
        } else {
            pluralStringResource(R.plurals.orbit_persona_metronome_desc, value, value)
        }
        OrbitPersona.STEADY_HAND -> pluralStringResource(R.plurals.orbit_persona_steady_hand_desc, value, value)
    }
}

// ── Shared pieces ────────────────────────────────────────────────────────────

/**
 * A card's two halves: what it says at the top, what it shows at the bottom.
 *
 * When both fit, the bottom half sits at the foot of the page, as drawn. When they
 * do not — a small phone, a long translation, the largest font size — the card
 * scrolls instead of clipping or shrinking its text below what the user asked for.
 */
@Composable
internal fun OrbitCardLayout(
    modifier: Modifier = Modifier,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(top = Spacing.s20, bottom = Spacing.s20),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth(), content = top)
            Column(Modifier.fillMaxWidth().padding(top = Spacing.s20), content = bottom)
        }
    }
}

/** The small-capitals label above a headline. */
@Composable
internal fun OrbitEyebrow(text: String, color: Color) {
    Text(
        text.uppercase(appLocale()),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp,
        color = color,
    )
}

/**
 * A card's headline: up to four lines at full size, and smaller only when even that
 * is not enough — a long word in a narrow column, or the largest font setting.
 */
@Composable
internal fun OrbitHeadline(text: String, maxSize: TextUnit = 38.sp, maxLines: Int = 4) {
    BasicText(
        text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            // Relative, because the size is chosen at layout time: a fixed line
            // height set for one size crowds the lines at a larger one.
            lineHeight = 1.12.em,
            color = OrbitInk,
        ),
        maxLines = maxLines,
        autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = maxSize, stepSize = 2.sp),
    )
}

/** Card 1's figure: one line, as large as the width allows. */
@Composable
private fun OrbitFigure(text: String) {
    BasicText(
        text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.displayLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1).sp,
            color = OrbitInk,
        ),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = 88.sp, stepSize = 4.sp),
    )
}

@Composable
internal fun OrbitSubline(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = OrbitInkSoft)
}

/** Closes every card that shows money. */
@Composable
internal fun OrbitDisclaimer(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.orbit_money_disclaimer),
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = OrbitInkSoft,
    )
}

@Composable
internal fun OrbitPanelBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadius.Large))
            .background(OrbitPanel)
            .padding(Spacing.s20),
        content = content,
    )
}

/** A one-line remark at the foot of a card. */
@Composable
internal fun OrbitNote(icon: ImageVector?, tint: Color, text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Spacing.s20))
            .background(OrbitPanel)
            .padding(horizontal = Spacing.s16, vertical = Spacing.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Spacing.s20))
            Spacer(Modifier.width(Spacing.s12))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = OrbitInk)
    }
}

@Composable
private fun OrbitButton(
    text: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(CornerRadius.Button))
            .background(container)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s12, vertical = Spacing.s8),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(Spacing.s20))
        Spacer(Modifier.width(Spacing.s8))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = content)
    }
}

// ── Formatting ───────────────────────────────────────────────────────────────

/** A whole number with the locale's grouping and digits: 1,348 or ١٬٣٤٨. */
internal fun orbitCount(value: Int, locale: Locale): String =
    NumberFormat.getIntegerInstance(locale).format(value)

/** "4 August", in the order and words the locale uses. */
internal fun orbitDayMonthFormatter(locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale)

internal fun orbitMonthName(month: Month, locale: Locale): String =
    month.getDisplayName(DateTextStyle.FULL_STANDALONE, locale)
