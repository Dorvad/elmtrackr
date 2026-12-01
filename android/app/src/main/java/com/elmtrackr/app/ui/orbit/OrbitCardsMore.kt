package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.MoneyFormatter
import com.elmtrackr.app.domain.orbit.OrbitCommute
import com.elmtrackr.app.domain.orbit.OrbitFavouriteClock
import com.elmtrackr.app.domain.orbit.OrbitOffHours
import com.elmtrackr.app.domain.orbit.OrbitOffHoursTile
import com.elmtrackr.app.domain.orbit.OrbitPayLadder
import com.elmtrackr.app.domain.orbit.OrbitRankingMode
import com.elmtrackr.app.domain.orbit.OrbitTimeOff
import com.elmtrackr.app.domain.orbit.OrbitTopTasks
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.common.formattedEach
import com.elmtrackr.app.ui.common.parseIdentityColor
import com.elmtrackr.app.ui.common.refundProviderLabel
import com.elmtrackr.app.ui.dashboard.evolutionSpeciesOf
import com.elmtrackr.app.ui.dashboard.toSupportedOrDefault
import com.elmtrackr.app.ui.design.ElmGradientButton
import com.elmtrackr.app.ui.settings.ClockFaceAspect
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.WatchFacePreview
import com.elmtrackr.app.ui.settings.clockFaceGroupName
import com.elmtrackr.app.ui.settings.clockStyleDisplayName
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitBarQuiet
import com.elmtrackr.app.ui.theme.OrbitHeat
import com.elmtrackr.app.ui.theme.OrbitHighlight
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitOnHighlight
import com.elmtrackr.app.ui.theme.OrbitPanel
import com.elmtrackr.app.ui.theme.OrbitPeachInk
import com.elmtrackr.app.ui.theme.Spacing
import kotlinx.coroutines.launch

// Cards 3, 4, 5, 8, 9 and 10. Each is drawn from its own model and nothing else, and
// is registered in the marked block at the top of OrbitCards.kt. The drawings are in
// OrbitCharts.kt; the arithmetic between a model and its drawing is in
// OrbitCardFormat.kt, where it is tested.

/**
 * Past this font scale, things that sit side by side — two figure tiles, a count and
 * its premium — are stacked instead. Two large numbers do not fit in half a phone
 * each, and a figure cut off at the edge is worse than a taller card that scrolls.
 */
private const val SIDE_BY_SIDE_MAX_SCALE = 1.3f

@Composable
private fun sideBySide(): Boolean = LocalDensity.current.fontScale <= SIDE_BY_SIDE_MAX_SCALE

// ── Card 3: the pay ladder ───────────────────────────────────────────────────

/**
 * @param onHold called with true while the explanation is open, so the viewer does
 *   not move on to the next card behind it, and with false when it closes.
 */
@Composable
internal fun OrbitPayLadderCard(
    card: OrbitPayLadder,
    onHold: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = appLocale()
    var explaining by rememberSaveable { mutableStateOf(false) }
    val headlineRate = orbitPercent(card.headline.percent ?: 100, locale)
    val span = orbitLadderSpan(card.headline.minutes)
    val fractions = remember(card) { orbitLadderFractions(card.rows) }
    val rungs = card.rows.mapIndexed { index, row ->
        val hours = orbitCount(row.hours, locale)
        val percent = row.percent
        OrbitLadderRung(
            label = if (percent == null) stringResource(R.string.orbit_pay_ladder_other) else orbitPercent(percent, locale),
            value = stringResource(R.string.orbit_hours_short, hours),
            description = if (percent == null) {
                pluralStringResource(R.plurals.orbit_pay_ladder_other_description, row.hours, hours)
            } else {
                pluralStringResource(
                    R.plurals.orbit_pay_ladder_row_description,
                    row.hours,
                    hours,
                    orbitPercent(percent, locale),
                )
            },
            fraction = fractions[index],
            kind = when {
                row == card.headline -> OrbitRungKind.HEADLINE
                row.isAboveBase -> OrbitRungKind.PREMIUM
                else -> OrbitRungKind.BASE
            },
        )
    }
    OrbitCardLayout(
        modifier = modifier,
        top = {
            // Merged on its own, not with the whole card: the explanation button
            // below has to stay a control a screen reader can land on.
            Column(Modifier.semantics(mergeDescendants = true) { }) {
                OrbitEyebrow(stringResource(R.string.orbit_pay_ladder_eyebrow), OrbitPeachInk)
                Spacer(Modifier.height(Spacing.s8))
                OrbitHeadline(
                    pluralStringResource(
                        when (span.unit) {
                            OrbitSpanUnit.HOURS -> R.plurals.orbit_pay_ladder_headline
                            OrbitSpanUnit.MINUTES -> R.plurals.orbit_pay_ladder_headline_minutes
                        },
                        span.value,
                        orbitCount(span.value, locale),
                        headlineRate,
                    ),
                )
                Spacer(Modifier.height(Spacing.s10))
                OrbitSubline(stringResource(R.string.orbit_pay_ladder_sub))
            }
        },
        bottom = {
            OrbitLadderChart(rungs)
            Spacer(Modifier.height(Spacing.s20))
            Row(
                Modifier
                    .heightIn(min = Layout.minTouchTarget)
                    .clip(RoundedCornerShape(CornerRadius.Button))
                    .background(OrbitPanel)
                    .clickable(role = Role.Button) {
                        explaining = true
                        onHold(true)
                    }
                    .padding(horizontal = Spacing.s16, vertical = Spacing.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = OrbitInk, modifier = Modifier.size(Spacing.s20))
                Spacer(Modifier.width(Spacing.s10))
                Text(
                    stringResource(R.string.orbit_pay_ladder_explain),
                    style = MaterialTheme.typography.titleMedium,
                    color = OrbitInk,
                )
            }
            Spacer(Modifier.height(Spacing.s12))
            OrbitDisclaimer()
        },
    )
    if (explaining) {
        OrbitRatesSheet(
            hasOther = card.rows.any { it.isOther },
            onDismiss = {
                explaining = false
                onHold(false)
            },
        )
    }
}

/**
 * The explanation, as a sheet over the card.
 *
 * Dark whatever the app's theme is, like the page it opens over: a white sheet
 * rising over Orbit would be the one bright thing in the whole sequence.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrbitRatesSheet(hasOther: Boolean, onDismiss: () -> Unit) {
    ElmTrackrTheme(darkTheme = true) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
            OrbitRatesExplanation(
                hasOther = hasOther,
                onClose = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
            )
        }
    }
}

/**
 * What the sheet says. On its own so it can be looked at without a sheet around it.
 *
 * @param hasOther whether this user's ladder has the merged rung, which is the only
 *   time the word needs explaining.
 */
@Composable
internal fun OrbitRatesExplanation(hasOther: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenH)
            .padding(bottom = Spacing.s32),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Text(
            stringResource(R.string.orbit_rates_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val paragraphs = listOfNotNull(
            R.string.orbit_rates_base,
            R.string.orbit_rates_premium,
            R.string.orbit_rates_source,
            R.string.orbit_rates_other.takeIf { hasOther },
        )
        paragraphs.forEach { paragraph ->
            Text(
                stringResource(paragraph),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.orbit_money_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ElmGradientButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.orbit_rates_close))
        }
    }
}

// ── Card 4: while everyone else was off ──────────────────────────────────────

@Composable
internal fun OrbitOffHoursCard(card: OrbitOffHours, modifier: Modifier = Modifier) {
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_off_hours_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(stringResource(R.string.orbit_off_hours_headline))
        },
        bottom = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
                // A tile with nothing to count is not drawn: "0 holidays" is not news.
                card.restDays?.let {
                    OrbitOffHoursRow(Icons.Outlined.WbTwilight, stringResource(R.string.orbit_off_hours_rest), it)
                }
                card.holidays?.let {
                    OrbitOffHoursRow(Icons.Outlined.Celebration, stringResource(R.string.orbit_off_hours_holidays), it)
                }
                card.nights?.let {
                    OrbitOffHoursRow(Icons.Outlined.Bedtime, stringResource(R.string.orbit_off_hours_nights), it)
                }
            }
            // The caveat belongs to the money. With no rate set there is none on the
            // card, and nothing to caveat.
            if (card.showsMoney) {
                Spacer(Modifier.height(Spacing.s16))
                OrbitDisclaimer()
            }
        },
    )
}

@Composable
private fun OrbitOffHoursRow(icon: ImageVector, label: String, tile: OrbitOffHoursTile) {
    val locale = appLocale()
    // One line per currency, never added together. Null — no rate, or nothing earned
    // above the base — leaves the count on its own.
    val premium = tile.premium?.formattedEach(separator = "\n")?.lines()
    val beside = sideBySide()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadius.Large))
            .background(OrbitPanel)
            .padding(Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(Spacing.s48).clip(RoundedCornerShape(CornerRadius.Medium)).background(OrbitPanel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = OrbitAquaInk, modifier = Modifier.size(Spacing.s24))
        }
        Spacer(Modifier.width(Spacing.s14))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = OrbitInkSoft)
            Text(
                pluralStringResource(
                    R.plurals.orbit_off_hours_shifts,
                    tile.shiftCount,
                    orbitCount(tile.shiftCount, locale),
                ),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = OrbitInk,
            )
            if (premium != null && !beside) {
                Spacer(Modifier.height(Spacing.s4))
                OrbitPremium(premium, Alignment.Start)
            }
        }
        if (premium != null && beside) {
            Spacer(Modifier.width(Spacing.s12))
            OrbitPremium(premium, Alignment.End)
        }
    }
}

/** The premium, a line per currency, with the word that says it is an estimate. */
@Composable
private fun OrbitPremium(lines: List<String>, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        lines.forEach { amount ->
            Text(
                stringResource(R.string.orbit_off_hours_premium, amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = OrbitAquaInk,
                maxLines = 1,
            )
        }
        Text(
            stringResource(R.string.orbit_off_hours_premium_label),
            style = MaterialTheme.typography.labelSmall,
            color = OrbitInkSoft,
        )
    }
}

// ── Card 5: top tasks ────────────────────────────────────────────────────────

@Composable
internal fun OrbitTopTasksCard(card: OrbitTopTasks, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val jobs = card.mode == OrbitRankingMode.JOBS
    val unnamed = stringResource(R.string.orbit_top_unnamed_job)
    val names = card.entries.map { entry -> entry.name?.takeIf { it.isNotBlank() } ?: unnamed }
    val colours = remember(card) {
        orbitEntryColors(card.entries).map { parseIdentityColor(it) ?: OrbitHighlight }
    }
    val longest = card.entries.maxOfOrNull { it.workedMinutes } ?: 0
    val count = card.entries.size
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(
                stringResource(if (jobs) R.string.orbit_top_jobs_eyebrow else R.string.orbit_top_tasks_eyebrow),
                OrbitPeachInk,
            )
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(
                stringResource(
                    if (jobs) R.string.orbit_top_jobs_headline else R.string.orbit_top_tasks_headline,
                    names.firstOrNull().orEmpty(),
                ),
            )
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(
                pluralStringResource(
                    if (jobs) R.plurals.orbit_top_jobs_sub else R.plurals.orbit_top_tasks_sub,
                    count,
                    orbitCount(count, locale),
                ),
            )
        },
        bottom = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                card.entries.forEachIndexed { index, entry ->
                    val rank = orbitCount(index + 1, locale)
                    val hours = orbitCount(entry.hours, locale)
                    OrbitRankedRow(
                        rank = rank,
                        name = names[index],
                        // A task's own emoji; without one, its first letter.
                        glyph = entry.icon?.takeIf { it.isNotBlank() } ?: orbitEntryInitial(names[index], locale),
                        colour = colours[index],
                        // A job is a rounded square and a task a circle, as on every
                        // other screen that shows both.
                        square = jobs,
                        value = stringResource(R.string.orbit_hours_short, hours),
                        fraction = orbitBarFraction(entry.workedMinutes, longest),
                        first = index == 0,
                        description = pluralStringResource(
                            R.plurals.orbit_top_entry_description,
                            entry.hours,
                            rank,
                            names[index],
                            hours,
                        ),
                    )
                }
            }
        },
    )
}

@Composable
private fun OrbitRankedRow(
    rank: String,
    name: String,
    glyph: String,
    colour: Color,
    square: Boolean,
    value: String,
    fraction: Float,
    first: Boolean,
    description: String,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadius.Large))
            .background(if (first) OrbitBarQuiet else OrbitPanel)
            .padding(horizontal = Spacing.s14, vertical = Spacing.s10)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank,
            modifier = Modifier.width(Spacing.s24),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = OrbitInk,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(Spacing.s8))
        Box(
            Modifier
                .size(Spacing.s48)
                .clip(if (square) RoundedCornerShape(CornerRadius.Small) else CircleShape)
                .background(colour),
            contentAlignment = Alignment.Center,
        ) {
            // The glyph is the tile's picture, not a line of text: it stays the size
            // of the tile whatever the font setting, or a large emoji is cut in half.
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                Text(
                    glyph,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (colour.luminance() > 0.4f) OrbitOnHighlight else OrbitInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(Spacing.s12))
        // At ordinary sizes the hours sit at the end of the row. At large ones they
        // would take half of it and break the name mid-word, so they go under the bar.
        val beside = sideBySide()
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = OrbitInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Spacing.s6))
            OrbitBar(fraction, colour, Modifier.fillMaxWidth(), thickness = Spacing.s4)
            if (!beside) {
                Spacer(Modifier.height(Spacing.s4))
                Text(value, style = MaterialTheme.typography.titleMedium, color = OrbitInk, maxLines = 1)
            }
        }
        if (beside) {
            Spacer(Modifier.width(Spacing.s12))
            Text(
                value,
                // Wide enough for any year's hours, so every row's bar ends at the same place.
                modifier = Modifier.widthIn(min = Spacing.s64),
                style = MaterialTheme.typography.titleMedium,
                color = OrbitInk,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// ── Card 8: time for you ─────────────────────────────────────────────────────

@Composable
internal fun OrbitTimeOffCard(card: OrbitTimeOff, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val vacation = card.vacationDates.size
    val sick = card.sickDates.size
    val total = orbitDaysOff(card)
    val grid = remember(vacation, sick) { orbitDotGrid(vacation, sick) }
    val dotsDescription = listOfNotNull(
        if (vacation > 0) {
            pluralStringResource(R.plurals.orbit_time_off_vacation_description, vacation, orbitCount(vacation, locale))
        } else {
            null
        },
        if (sick > 0) {
            pluralStringResource(R.plurals.orbit_time_off_sick_description, sick, orbitCount(sick, locale))
        } else {
            null
        },
    ).joinToString(", ")
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_time_off_eyebrow), OrbitPeachInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(
                pluralStringResource(R.plurals.orbit_time_off_headline, total, orbitCount(total, locale)),
            )
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(stringResource(R.string.orbit_time_off_sub))
        },
        bottom = {
            OrbitDayDots(grid, dotsDescription)
            if (grid.hidden > 0) {
                Spacer(Modifier.height(Spacing.s6))
                Text(
                    stringResource(R.string.orbit_time_off_more, orbitCount(grid.hidden, locale)),
                    style = MaterialTheme.typography.titleMedium,
                    color = OrbitInkSoft,
                )
            }
            Spacer(Modifier.height(Spacing.s16))
            // The two kinds side by side, in the same words and the same weight: a
            // sick day is a day off like the other, not a mark against the year.
            OrbitStatTiles(
                listOfNotNull(
                    if (vacation > 0) {
                        OrbitStat(
                            label = stringResource(R.string.orbit_time_off_vacation),
                            value = pluralStringResource(
                                R.plurals.orbit_time_off_days,
                                vacation,
                                orbitCount(vacation, locale),
                            ),
                            mark = { OrbitDayDotMark(filled = true) },
                        )
                    } else {
                        null
                    },
                    if (sick > 0) {
                        OrbitStat(
                            label = stringResource(R.string.orbit_time_off_sick),
                            value = pluralStringResource(R.plurals.orbit_time_off_days, sick, orbitCount(sick, locale)),
                            mark = { OrbitDayDotMark(filled = false) },
                        )
                    } else {
                        null
                    },
                ),
            )
            card.longestGetaway?.let { getaway ->
                Spacer(Modifier.height(Spacing.s16))
                OrbitNote(
                    icon = Icons.Outlined.WbTwilight,
                    tint = OrbitPeachInk,
                    text = pluralStringResource(
                        R.plurals.orbit_time_off_getaway,
                        getaway.days,
                        orbitCount(getaway.days, locale),
                        // Named by the month most of it fell in, as a break is on card 7.
                        orbitMonthName(orbitBreakMonth(getaway), locale),
                    ),
                )
            }
        },
    )
}

// ── Card 9: the commute ──────────────────────────────────────────────────────

@Composable
internal fun OrbitCommuteCard(card: OrbitCommute, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val mostRides = card.byProvider.maxOfOrNull { it.rides } ?: 0
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_commute_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(
                stringResource(
                    R.string.orbit_commute_headline,
                    MoneyFormatter.format(card.totalAmount, card.currencyCode, locale),
                ),
            )
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(
                pluralStringResource(R.plurals.orbit_commute_sub, card.rideCount, orbitCount(card.rideCount, locale)),
            )
        },
        bottom = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s14)) {
                // Providers never used are not in the list at all.
                card.byProvider.filter { it.rides > 0 }.forEach { entry ->
                    val name = refundProviderLabel(entry.provider)
                    val rides = orbitCount(entry.rides, locale)
                    val description = pluralStringResource(
                        R.plurals.orbit_commute_provider_description,
                        entry.rides,
                        rides,
                        name,
                    )
                    Column(Modifier.clearAndSetSemantics { contentDescription = description }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = OrbitInk,
                            )
                            Text(
                                pluralStringResource(R.plurals.orbit_commute_rides, entry.rides, rides),
                                style = MaterialTheme.typography.bodyLarge,
                                color = OrbitInkSoft,
                            )
                        }
                        Spacer(Modifier.height(Spacing.s6))
                        // One colour for every provider: the name is on the row, and a
                        // bar is here to be compared with its neighbours, not identified.
                        OrbitBar(
                            orbitBarFraction(entry.rides, mostRides),
                            OrbitHeat,
                            Modifier.fillMaxWidth(),
                            thickness = Spacing.s10,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.s20))
            OrbitStatTiles(
                listOfNotNull(
                    if (card.toWork > 0) {
                        OrbitStat(
                            label = stringResource(R.string.orbit_commute_to_work),
                            value = pluralStringResource(
                                R.plurals.orbit_commute_rides,
                                card.toWork,
                                orbitCount(card.toWork, locale),
                            ),
                        )
                    } else {
                        null
                    },
                    if (card.fromWork > 0) {
                        OrbitStat(
                            label = stringResource(R.string.orbit_commute_from_work),
                            value = pluralStringResource(
                                R.plurals.orbit_commute_rides,
                                card.fromWork,
                                orbitCount(card.fromWork, locale),
                            ),
                        )
                    } else {
                        null
                    },
                ),
            )
            Spacer(Modifier.height(Spacing.s12))
            // Not the pay disclaimer. This total is not estimated from pay rules — it
            // is the sum of the claims the user entered — so it says that instead.
            Text(
                stringResource(R.string.orbit_commute_source),
                style = MaterialTheme.typography.bodySmall,
                color = OrbitInkSoft,
            )
        },
    )
}

// ── Card 10: the favourite clock ─────────────────────────────────────────────

@Composable
internal fun OrbitFavouriteClockCard(card: OrbitFavouriteClock, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val name = clockStyleDisplayName(card.face)
    val hours = card.loggedHours
    val species = evolutionSpeciesOf(card.face.toSupportedOrDefault())
    val pack = ClockFaceGroup.entries.firstOrNull { card.face in it.faces }?.takeIf { !it.isBundled }
    val faceDescription = stringResource(R.string.orbit_clock_face_description, name)
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_clock_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(
                // Hours are quoted only when they were counted. An inferred favourite
                // — the face on the clock today, credited with a year nobody logged —
                // gets a sentence with no figure in it.
                if (!card.approximate && hours != null && hours >= 1) {
                    pluralStringResource(R.plurals.orbit_clock_headline, hours, orbitCount(hours, locale), name)
                } else {
                    stringResource(R.string.orbit_clock_headline_approx, name)
                },
            )
        },
        bottom = {
            OrbitPanelBox {
                if (species != null) {
                    OrbitCreaturePortrait(
                        species = species,
                        description = faceDescription,
                        modifier = Modifier.fillMaxWidth().height(Layout.guideDemoHeight),
                    )
                } else {
                    // The face itself, drawn by the dashboard's own renderer through the
                    // store's still preview. On the dark surface in both themes, because
                    // the page around it is dark in both.
                    Box(Modifier.clearAndSetSemantics { contentDescription = faceDescription }) {
                        ElmTrackrTheme(darkTheme = true) {
                            WatchFacePreview(
                                style = card.face,
                                modifier = Modifier.aspectRatio(ClockFaceAspect),
                                animate = false,
                            )
                        }
                    }
                    // The preview is the picker's: a face part-way through a staged
                    // shift. Every other figure on these cards is the user's own, so
                    // the one picture that is not says so.
                    Spacer(Modifier.height(Spacing.s8))
                    Text(
                        stringResource(R.string.orbit_clock_sample),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = OrbitInkSoft,
                        textAlign = TextAlign.Center,
                    )
                }
                val growths = card.evolutionGrowths
                if (species != null && growths != null && growths > 0) {
                    Spacer(Modifier.height(Spacing.s14))
                    val about = orbitAboutCount(growths)
                    Text(
                        if (card.approximate) {
                            pluralStringResource(R.plurals.orbit_clock_grew_about, about, orbitCount(about, locale), name)
                        } else {
                            pluralStringResource(R.plurals.orbit_clock_grew, growths, orbitCount(growths, locale), name)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleMedium,
                        color = OrbitInk,
                        textAlign = TextAlign.Center,
                    )
                }
                if (pack != null) {
                    Spacer(Modifier.height(Spacing.s12))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.orbit_clock_pack, clockFaceGroupName(pack)).uppercase(locale),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadius.Chip))
                                .background(OrbitPanel)
                                .padding(horizontal = Spacing.s12, vertical = Spacing.s6),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = OrbitAquaInk,
                        )
                    }
                }
            }
            if (card.runnerUps.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.s12))
                val others = card.runnerUps.map { clockStyleDisplayName(it.face) }.joinToString(" · ")
                val row = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Spacing.s20))
                    .background(OrbitPanel)
                    .padding(horizontal = Spacing.s16, vertical = Spacing.s14)
                val label: @Composable () -> Unit = {
                    Text(
                        stringResource(R.string.orbit_clock_also),
                        style = MaterialTheme.typography.bodyLarge,
                        color = OrbitInkSoft,
                    )
                }
                if (sideBySide()) {
                    Row(row, verticalAlignment = Alignment.CenterVertically) {
                        label()
                        Spacer(Modifier.width(Spacing.s12))
                        Text(
                            others,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = OrbitInk,
                            textAlign = TextAlign.End,
                        )
                    }
                } else {
                    Column(row) {
                        label()
                        Text(
                            others,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = OrbitInk,
                        )
                    }
                }
            }
        },
    )
}

// ── Shared by these cards ────────────────────────────────────────────────────

/** A labelled figure: "Vacation / 9 days". [mark] is an optional legend mark before the label. */
private class OrbitStat(
    val label: String,
    val value: String,
    val mark: (@Composable () -> Unit)? = null,
)

/** One or two figures as tiles: side by side when they fit, stacked at large font sizes. */
@Composable
private fun OrbitStatTiles(stats: List<OrbitStat>) {
    if (stats.isEmpty()) return
    if (sideBySide()) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s10),
        ) {
            stats.forEach { OrbitStatTile(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s10)) {
            stats.forEach { OrbitStatTile(it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun OrbitStatTile(stat: OrbitStat, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(CornerRadius.Large))
            .background(OrbitPanel)
            .padding(Spacing.s16),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            stat.mark?.let { mark ->
                mark()
                Spacer(Modifier.width(Spacing.s8))
            }
            Text(stat.label, style = MaterialTheme.typography.bodyMedium, color = OrbitInkSoft)
        }
        Spacer(Modifier.height(Spacing.s4))
        Text(
            stat.value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = OrbitInk,
        )
    }
}
