package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.elmtrackr.app.R
import com.elmtrackr.app.data.orbit.OrbitEntryPointState
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.design.ElmCard
import com.elmtrackr.app.ui.design.auroraHeading
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Elevation
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitPromoButtonFill
import com.elmtrackr.app.ui.theme.OrbitPromoChip
import com.elmtrackr.app.ui.theme.OrbitPromoGlow
import com.elmtrackr.app.ui.theme.OrbitPromoGlowAlpha
import com.elmtrackr.app.ui.theme.OrbitPromoInk
import com.elmtrackr.app.ui.theme.OrbitPromoInkSoft
import com.elmtrackr.app.ui.theme.OrbitPromoButtonInk
import com.elmtrackr.app.ui.theme.OrbitPromoStops
import com.elmtrackr.app.ui.theme.OrbitPromoWatermark
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import com.elmtrackr.app.ui.theme.auroraShadow

/**
 * What the dashboard's Orbit card shows.
 *
 * @property state [OrbitDashboardState.FIRST_APPEARANCE] or
 *   [OrbitDashboardState.COMPACT]; there is no value of this class for "nothing".
 * @property cardCount the cards the viewer will show for this user — counted over
 *   the cards this build draws, so the number promised is the number played.
 */
data class OrbitDashboardCardUi(
    val state: OrbitDashboardState,
    val year: Int,
    val edition: OrbitEdition,
    val cardCount: Int,
    val viewingMinutes: Int,
)

/**
 * The dashboard card for [state], or null for none.
 *
 * Out of the composable so that it is a test: nothing while the entry points are
 * hidden, the large card until the year has been opened, the compact one after,
 * and nothing again once that has been dismissed.
 */
internal fun orbitDashboardCard(state: OrbitEntryPointState?): OrbitDashboardCardUi? {
    if (state == null || state.dashboardState == OrbitDashboardState.NONE) return null
    val shown = state.summary?.drawing(ORBIT_DRAWN_CARDS) ?: return null
    // A year with nothing this build can draw has nothing to announce.
    if (shown.cardCount == 0) return null
    return OrbitDashboardCardUi(
        state = state.dashboardState,
        year = state.seasonYear,
        edition = state.edition,
        cardCount = shown.cardCount,
        viewingMinutes = shown.viewingMinutes,
    )
}

/**
 * Orbit's place in the dashboard's promo slot: the large card until the year has been
 * opened once, the one-line replay card for the rest of the season.
 *
 * @param onDismiss only the compact card can be dismissed. The large one goes away by
 *   being used: opening Orbit is what retires it.
 */
@Composable
internal fun OrbitDashboardCard(
    card: OrbitDashboardCardUi,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (card.state == OrbitDashboardState.FIRST_APPEARANCE) {
        OrbitFirstAppearanceCard(card, onPlay, modifier)
    } else {
        OrbitCompactCard(card, onPlay, onDismiss, modifier)
    }
}

/** "Your 2026 is ready": the year, how long it is, and one button. */
@Composable
internal fun OrbitFirstAppearanceCard(
    card: OrbitDashboardCardUi,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The clock drawn into the card's end side needs the title to stay clear of it.
    // At large font sizes the title needs that width more than the card needs a
    // drawing, so the drawing goes.
    val roomy = LocalDensity.current.fontScale <= WATERMARK_UP_TO_FONT_SCALE
    val shape = RoundedCornerShape(CornerRadius.Large)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .auroraShadow(Elevation.CardAccent, shape)
            .clip(shape)
            .orbitPromoBackground()
            .then(if (roomy) Modifier.drawBehind { drawClockWatermark() } else Modifier)
            .padding(Spacing.s20),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    if (card.edition == OrbitEdition.SO_FAR) {
                        R.string.orbit_dashboard_eyebrow_so_far
                    } else {
                        R.string.orbit_dashboard_eyebrow_final
                    },
                ).uppercase(appLocale()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = EYEBROW_TRACKING,
                color = OrbitPromoInkSoft,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Spacing.s8),
            )
            OrbitPromoChipLabel(stringResource(R.string.orbit_dashboard_new))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.s12, end = if (roomy) Spacing.s64 else Spacing.s2),
            verticalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            Text(
                stringResource(R.string.orbit_dashboard_ready, card.year),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = OrbitPromoInk,
                modifier = Modifier.auroraHeading(),
            )
            Text(
                stringResource(
                    R.string.orbit_dashboard_meta,
                    pluralStringResource(R.plurals.orbit_dashboard_cards, card.cardCount, card.cardCount),
                    pluralStringResource(R.plurals.orbit_dashboard_minutes, card.viewingMinutes, card.viewingMinutes),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = OrbitPromoInkSoft,
            )
        }
        OrbitPromoButton(
            text = stringResource(R.string.orbit_dashboard_play),
            onClick = onPlay,
            modifier = Modifier.padding(top = Spacing.s16),
        )
    }
}

/** "Replay your 2026 Orbit", in one line, with a way to put it away. */
@Composable
internal fun OrbitCompactCard(
    card: OrbitDashboardCardUi,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElmCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The tile and the words are one button: both say "replay", and two
            // targets for one action is one too many for a screen reader.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onPlay)
                    .padding(start = Spacing.s8, top = Spacing.s8, bottom = Spacing.s8)
                    .semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(Layout.minTouchTarget)
                        .clip(RoundedCornerShape(CornerRadius.Small))
                        .orbitPromoBackground(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = OrbitPromoInk)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = Spacing.s12),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s2),
                ) {
                    Text(
                        stringResource(R.string.orbit_dashboard_replay, card.year),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(
                            R.string.orbit_dashboard_meta,
                            orbitEditionLabel(card.edition),
                            pluralStringResource(R.plurals.orbit_dashboard_cards, card.cardCount, card.cardCount),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = auroraSecondaryText(),
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.orbit_dashboard_dismiss),
                    tint = auroraSecondaryText(),
                    modifier = Modifier.size(Spacing.s16),
                )
            }
        }
    }
}

/** "So far" until 31 December of the year itself, "Final" from 1 January. */
@Composable
internal fun orbitEditionLabel(edition: OrbitEdition): String = stringResource(
    if (edition == OrbitEdition.SO_FAR) R.string.orbit_edition_so_far else R.string.orbit_edition_final,
)

// ── Shared with the Reports archive ──────────────────────────────────────────

/**
 * The violet-to-indigo sweep with a warm light in the bottom end corner: what marks a
 * surface as Orbit's outside the viewer.
 *
 * The sweep reaches its second stop by the middle, so the light is always painted
 * over that one colour — which is what its strength is capped against.
 */
internal fun Modifier.orbitPromoBackground(): Modifier = drawBehind {
    val rtl = layoutDirection == LayoutDirection.Rtl
    val start = Offset(if (rtl) size.width else 0f, 0f)
    val end = Offset(if (rtl) 0f else size.width, size.height)
    drawRect(
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to OrbitPromoStops.first(),
                PROMO_SWEEP_END to OrbitPromoStops.last(),
                1f to OrbitPromoStops.last(),
            ),
            start = start,
            end = end,
        ),
    )
    val radius = size.maxDimension * PROMO_GLOW_RADIUS
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(OrbitPromoGlow.copy(alpha = OrbitPromoGlowAlpha), Color.Transparent),
            center = end,
            radius = radius,
        ),
        radius = radius,
        center = end,
    )
}

/** A small label on the sweep: "New" on the dashboard, the persona in Reports. */
@Composable
internal fun OrbitPromoChipLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = OrbitPromoInk,
        modifier = modifier
            .background(OrbitPromoChip, RoundedCornerShape(CornerRadius.Chip))
            .padding(horizontal = Spacing.s10, vertical = Spacing.s4),
    )
}

/** The white button on the sweep: a play glyph and a word. */
@Composable
internal fun OrbitPromoButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = Layout.minTouchTarget)
            .clip(RoundedCornerShape(CornerRadius.Button))
            .background(OrbitPromoButtonFill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s20, vertical = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Not mirrored in right-to-left layouts: a play triangle points the way the
        // tape runs, not the way the text does.
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = OrbitPromoButtonInk,
            modifier = Modifier.size(Spacing.s20),
        )
        Spacer(Modifier.width(Spacing.s6))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = OrbitPromoButtonInk,
        )
    }
}

/**
 * A clock face in outline, half off the card's end edge. Decoration: it says "time"
 * before a word is read, and carries no information of its own.
 */
private fun DrawScope.drawClockWatermark() {
    val rtl = layoutDirection == LayoutDirection.Rtl
    val radius = size.width * WATERMARK_RADIUS
    val centre = Offset(
        x = if (rtl) radius * WATERMARK_INSET else size.width - radius * WATERMARK_INSET,
        y = size.height * WATERMARK_CENTRE_Y,
    )
    val stroke = Stroke(width = Spacing.s2.toPx())
    drawCircle(OrbitPromoWatermark, radius, centre, style = stroke)
    drawCircle(OrbitPromoWatermark, radius * WATERMARK_INNER, centre, style = stroke)
    // Twelve o'clock and four: a clock that reads as a clock at a glance.
    val hand = radius * WATERMARK_INNER
    drawLine(
        OrbitPromoWatermark,
        start = centre,
        end = Offset(centre.x, centre.y - hand * WATERMARK_LONG_HAND),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    drawLine(
        OrbitPromoWatermark,
        start = centre,
        end = Offset(centre.x + hand * WATERMARK_SHORT_HAND_X, centre.y + hand * WATERMARK_SHORT_HAND_Y),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

private val EYEBROW_TRACKING = 1.4.sp

/** Where along the diagonal the sweep reaches its second stop. */
private const val PROMO_SWEEP_END = 0.5f

/** The warm light's reach, as a share of the surface's longer side. */
private const val PROMO_GLOW_RADIUS = 0.62f

/** The font scale past which the large card gives the clock drawing's width to its title. */
private const val WATERMARK_UP_TO_FONT_SCALE = 1.3f

// The clock drawing: its radius as a share of the card's width, how much of that
// radius is inside the end edge, how far down the card its centre sits, and the inner
// ring and the hands as shares of the radius. The width, not the height, sets its
// size: the title's end padding is a width too, and has to clear it.
private const val WATERMARK_RADIUS = 0.135f
private const val WATERMARK_INSET = 0.85f
private const val WATERMARK_CENTRE_Y = 0.42f
private const val WATERMARK_INNER = 0.68f
private const val WATERMARK_LONG_HAND = 0.86f
private const val WATERMARK_SHORT_HAND_X = 0.55f
private const val WATERMARK_SHORT_HAND_Y = 0.36f
