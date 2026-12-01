package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.MoneyFormatter
import com.elmtrackr.app.domain.orbit.OrbitRaise
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.Spacing
import java.time.Month
import java.time.format.TextStyle as DateTextStyle

/**
 * Card 6: the day the hourly rate went up, and what that has been worth since.
 *
 * In the sequence only when the build's `ORBIT_RAISE_CARD` flag is on, which it is
 * not by default: the builder leaves the raise out of the year unless told to
 * include it, and a card with no model is never drawn. Nothing here reads the flag.
 *
 * Every figure on it is an estimate from the pay rules and is worded as one — the
 * value "about", the caveat at the foot — because the date itself is inferred from
 * what each shift recorded, not from a record of the raise.
 */
@Composable
internal fun OrbitRaiseCard(card: OrbitRaise, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val dayMonth = remember(locale) { orbitDayMonthFormatter(locale) }
    fun money(amount: Double) = MoneyFormatter.format(amount, card.currencyCode, locale)
    val oldRate = money(card.oldRate)
    val newRate = money(card.newRate)
    val job = card.profileName.trim()
    val segments = remember(card) { orbitRateSegments(card.steps) }
    val steps = card.steps.sortedBy { it.date }.map { step ->
        stringResource(R.string.orbit_raise_step_description, money(step.rate), step.date.format(dayMonth))
    }
    OrbitCardLayout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        top = {
            OrbitEyebrow(stringResource(R.string.orbit_raise_eyebrow), OrbitAquaInk)
            Spacer(Modifier.height(Spacing.s8))
            OrbitHeadline(stringResource(R.string.orbit_raise_headline, card.date.format(dayMonth)))
            Spacer(Modifier.height(Spacing.s10))
            OrbitSubline(
                // The job is named when it has a name: with more than one job, "your
                // rate" does not say whose.
                if (job.isEmpty()) {
                    stringResource(R.string.orbit_raise_sub, oldRate, newRate)
                } else {
                    stringResource(R.string.orbit_raise_sub_job, oldRate, newRate, job)
                },
            )
        },
        bottom = {
            OrbitRateSteps(
                segments = segments,
                raiseAt = orbitYearFraction(card.date),
                oldLevel = orbitRateLevel(card.oldRate, card.steps),
                newLevel = orbitRateLevel(card.newRate, card.steps),
                oldLabel = stringResource(R.string.dashboard_face_rate_per_hour, oldRate),
                newLabel = stringResource(R.string.dashboard_face_rate_per_hour, newRate),
                monthLabels = Month.entries.map { it.getDisplayName(DateTextStyle.NARROW_STANDALONE, locale) },
                raiseMonth = card.date.monthValue - 1,
                description = stringResource(R.string.orbit_raise_chart_description, steps.joinToString(", ")),
            )
            // A raise on the year's last shift has earned nothing yet, and "worth
            // about nothing" is not a figure to print.
            if (card.valueSince > 0.0) {
                Spacer(Modifier.height(Spacing.s20))
                OrbitPanelBox {
                    Text(
                        stringResource(R.string.orbit_raise_value_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = OrbitInkSoft,
                    )
                    Spacer(Modifier.height(Spacing.s4))
                    Text(
                        money(card.valueSince),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = OrbitInk,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s12))
            OrbitDisclaimer()
        },
    )
}
