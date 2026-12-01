package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.design.ElmCard
import com.elmtrackr.app.ui.design.auroraEnter
import com.elmtrackr.app.ui.design.auroraHeading
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Elevation
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitPromoInk
import com.elmtrackr.app.ui.theme.OrbitPromoInkSoft
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import com.elmtrackr.app.ui.theme.auroraShadow
import java.util.Locale

/**
 * The Orbit archive as Reports hosts it: its own view model, read again each time
 * the Hours tab comes up.
 *
 * Draws nothing — not even its heading — until there is a year to list, so a user
 * who is not eligible, or who has Insights off, sees Reports exactly as before.
 */
@Composable
fun OrbitReportsArchive(
    onOpenYear: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrbitReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // On resume, which a newly added observer is also told about: so once when the
    // tab is entered, and again when the app or the viewer returns to it.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OrbitReportsSection(state = state, onOpenYear = onOpenYear, modifier = modifier)
}

/**
 * "ElmTrackr Orbit" in Reports: the newest year as a large card with its persona,
 * earlier years as rows.
 */
@Composable
internal fun OrbitReportsSection(
    state: OrbitArchiveUiState,
    onOpenYear: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lead = state.lead ?: return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .auroraEnter(index = 1),
        verticalArrangement = Arrangement.spacedBy(Spacing.s10),
    ) {
        Text(
            stringResource(R.string.orbit_archive_title).uppercase(appLocale()),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.auroraHeading(),
        )
        OrbitArchiveLeadCard(lead, onReplay = { onOpenYear(lead.year) })
        state.earlier.forEach { year ->
            OrbitArchiveRow(year, onReplay = { onOpenYear(year.year) })
        }
    }
}

@Composable
private fun OrbitArchiveLeadCard(year: OrbitArchiveYear, onReplay: () -> Unit) {
    // Side by side at ordinary sizes: figures at the start, Replay at the end. At
    // large sizes each needs the full width, so the button drops under the figures.
    val stacked = LocalDensity.current.fontScale > STACK_ABOVE_FONT_SCALE
    val shape = RoundedCornerShape(CornerRadius.Large)
    val locale = appLocale()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .auroraShadow(Elevation.CardAccent, shape)
            .clip(shape)
            .orbitPromoBackground()
            .padding(Spacing.s18),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    orbitYearLabel(year.year, locale),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = OrbitPromoInk,
                )
                Text(
                    if (year.edition == OrbitEdition.SO_FAR) {
                        stringResource(R.string.orbit_archive_so_far)
                    } else {
                        orbitEditionLabel(year.edition)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = OrbitPromoInkSoft,
                )
            }
            year.persona?.let { persona ->
                OrbitPromoChipLabel(orbitPersonaName(persona), Modifier.padding(start = Spacing.s8))
            }
        }
        if (stacked) {
            Text(orbitArchiveFigures(year, locale), style = MaterialTheme.typography.bodyLarge, color = OrbitPromoInk)
            OrbitPromoButton(stringResource(R.string.orbit_replay), onClick = onReplay)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    orbitArchiveFigures(year, locale),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = OrbitPromoInk,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Spacing.s8),
                )
                OrbitPromoButton(stringResource(R.string.orbit_replay), onClick = onReplay)
            }
        }
    }
}

@Composable
private fun OrbitArchiveRow(year: OrbitArchiveYear, onReplay: () -> Unit) {
    val locale = appLocale()
    val replay = stringResource(R.string.orbit_archive_replay_year, year.year)
    ElmCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The whole row plays the year: one target, named for what it does.
                .clickable(role = Role.Button, onClickLabel = replay, onClick = onReplay)
                .padding(horizontal = Layout.cardPadding, vertical = Spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            Text(
                orbitYearLabel(year.year, locale),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                year.persona?.let { persona ->
                    Text(
                        orbitPersonaName(persona),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    orbitArchiveFigures(year, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = auroraSecondaryText(),
                )
            }
            Box(
                modifier = Modifier
                    .size(Layout.minTouchTarget)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * "1,348 h · 214 shifts", or the shifts alone for a year whose hours have not been
 * worked out.
 */
@Composable
private fun orbitArchiveFigures(year: OrbitArchiveYear, locale: Locale): String {
    val shifts = pluralStringResource(
        R.plurals.orbit_archive_shifts,
        year.shiftCount,
        orbitCount(year.shiftCount, locale),
    )
    val hours = year.workedHours ?: return shifts
    return stringResource(
        R.string.orbit_dashboard_meta,
        stringResource(R.string.orbit_share_hours_value, orbitCount(hours, locale)),
        shifts,
    )
}

/** The year in the locale's digits and without a grouping separator: 2026, ٢٠٢٦. */
private fun orbitYearLabel(year: Int, locale: Locale): String = String.format(locale, "%d", year)

/** The font scale past which the large card's button no longer fits beside its figures. */
private const val STACK_ABOVE_FONT_SCALE = 1.3f
