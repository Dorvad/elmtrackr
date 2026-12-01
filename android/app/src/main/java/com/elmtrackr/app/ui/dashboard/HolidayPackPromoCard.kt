package com.elmtrackr.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.dashboard.isHolidayPackPromoEligible
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.ui.design.ElmCard
import com.elmtrackr.app.ui.design.auroraHeading
import com.elmtrackr.app.ui.settings.ClockFaceFeaturing
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.ClockFacePacks
import com.elmtrackr.app.ui.settings.WatchFacePreview
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.SeasonalPineContainer
import com.elmtrackr.app.ui.theme.SeasonalPineInk
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import com.elmtrackr.app.ui.theme.auroraSemantics
import java.time.LocalDate

/** What the Holiday-pack nudge is showing. */
internal enum class HolidayPackPromoUi {
    /** The offer: the pack, and an Add button. */
    OFFER,

    /** The offer again, after an Add that could not be written. */
    OFFER_FAILED,

    /** The pack was added from this card. Stays for the rest of the session. */
    ADDED,
}

/**
 * Decides what the nudge shows now, or null for nothing.
 *
 * Kept out of the composable so every branch is a test: the date, the stored
 * packs, the selected face and the stored dismissal each retire the offer on their
 * own.
 *
 * @param promo what the view model knows, or null until the preferences have
 *   loaded — an offer that flashed up for a pack the user already has would be
 *   worse than one that arrived a frame late.
 * @param today the device's calendar date, as the season uses.
 * @param selected the face on the dashboard. Its pack is always available, so a
 *   user whose synced selection is a Holiday face already has the pack here.
 * @param shiftRunning nothing is shown while a shift runs — the offer and its
 *   confirmation alike. An offer has no business beside a running clock, and both
 *   are back when the shift ends.
 */
internal fun resolveHolidayPackPromo(
    promo: DashboardViewModel.HolidayPackPromo?,
    today: LocalDate,
    selected: ClockStyle?,
    shiftRunning: Boolean = false,
): HolidayPackPromoUi? {
    if (promo == null || shiftRunning) return null
    // The confirmation outlives the offer's own conditions: the pack is installed
    // now, which is exactly what would otherwise take the card away before the
    // user had read what happened.
    if (promo.status == DashboardViewModel.HolidayPackPromoStatus.ADDED) return HolidayPackPromoUi.ADDED
    val available = if (selected != null) {
        ClockFacePacks.available(promo.storedPacks, selected)
    } else {
        promo.storedPacks
    }
    val eligible = isHolidayPackPromoEligible(
        holidaySeason = ClockFaceFeaturing.isHolidaySeason(today),
        holidayPackInstalled = ClockFaceGroup.HOLIDAY in available,
        storedDismissedYear = promo.dismissedYear,
        currentYear = today.year,
    )
    return when {
        !eligible -> null
        promo.status == DashboardViewModel.HolidayPackPromoStatus.FAILED -> HolidayPackPromoUi.OFFER_FAILED
        else -> HolidayPackPromoUi.OFFER
    }
}

/**
 * The dashboard's offer of the free Holiday pack, and the line that replaces it
 * once the pack has been added.
 *
 * "Add" adds the pack where the user is. It does not open the store and it does
 * not change the face on the clock above: they gained four faces, and picking one
 * is theirs to do, in Appearance, when they want to.
 *
 * @param showFreeBadge true when other packs carry prices. Where every pack is
 *   free, "Free" on this one would suggest the others cost money.
 */
@Composable
internal fun HolidayPackPromoCard(
    state: HolidayPackPromoUi,
    showFreeBadge: Boolean,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElmCard(modifier = modifier) {
        if (state == HolidayPackPromoUi.ADDED) {
            AddedLine(onDismiss = onDismiss)
        } else {
            Offer(
                failed = state == HolidayPackPromoUi.OFFER_FAILED,
                showFreeBadge = showFreeBadge,
                onAdd = onAdd,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun Offer(
    failed: Boolean,
    showFreeBadge: Boolean,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    // One row at ordinary text sizes: faces, words, Add, close. At large sizes the
    // words need the width the button was taking — at 200% the title had under a
    // word's width left and broke letter by letter — so Add moves to a row of its
    // own beneath them.
    val stacked = LocalDensity.current.fontScale > STACK_ABOVE_FONT_SCALE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Layout.cardPadding, top = Spacing.s8, bottom = Spacing.s8),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HolidayFaceThumbs()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Spacing.s12, end = Spacing.s8),
                verticalArrangement = Arrangement.spacedBy(Spacing.s2),
            ) {
                // Flows, so a badge that does not fit beside the title drops under
                // it instead of squeezing it.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s2),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.dashboard_holiday_pack_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.auroraHeading(),
                    )
                    if (showFreeBadge) {
                        Text(
                            stringResource(R.string.settings_pack_free),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SeasonalPineInk,
                            maxLines = 1,
                            modifier = Modifier
                                .background(SeasonalPineContainer, RoundedCornerShape(CornerRadius.Chip))
                                .padding(horizontal = Spacing.s6, vertical = Spacing.s2),
                        )
                    }
                }
                if (failed) {
                    Text(
                        stringResource(R.string.dashboard_holiday_pack_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        // Said aloud when it appears: the tap that caused it has no
                        // other visible result.
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                } else {
                    Text(
                        stringResource(R.string.dashboard_holiday_pack_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = auroraSecondaryText(),
                    )
                }
            }
            if (!stacked) AddButton(onAdd)
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.dashboard_holiday_pack_dismiss),
                    tint = auroraSecondaryText(),
                    modifier = Modifier.size(Spacing.s16),
                )
            }
        }
        if (stacked) {
            AddButton(
                onAdd,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = Spacing.s4, end = Layout.cardPadding),
            )
        }
    }
}

@Composable
private fun AddButton(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    // Tighter than the stock button's 24dp sides: the row also has to hold the
    // title, the badge and the close button at phone width.
    FilledTonalButton(
        onClick = onAdd,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.s16, vertical = Spacing.s8),
    ) {
        Text(stringResource(R.string.dashboard_holiday_pack_add), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddedLine(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Layout.cardPadding, top = Spacing.s4, bottom = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = auroraSemantics.successInk,
            modifier = Modifier.size(Spacing.s20),
        )
        Text(
            stringResource(R.string.dashboard_holiday_pack_added),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                // The card changed under the user's finger; say what it became.
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(onClick = onDismiss) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.dashboard_holiday_pack_dismiss),
                tint = auroraSecondaryText(),
                modifier = Modifier.size(Spacing.s16),
            )
        }
    }
}

/**
 * The pack's four faces as a two-by-two of stills.
 *
 * Decorative: the title beside it names the pack, and four unlabelled thumbnails
 * are four things for a screen reader to stop on and learn nothing from.
 */
@Composable
private fun HolidayFaceThumbs() {
    // Tighter than any card radius: at this size a 12dp corner would round a tile
    // into a lozenge.
    val shape = RoundedCornerShape(Spacing.s6)
    Column(
        modifier = Modifier
            .width(Spacing.s48)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        ClockFaceGroup.HOLIDAY.faces.chunked(THUMB_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                row.forEach { face ->
                    WatchFacePreview(
                        style = face,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(THUMB_TILE_ASPECT),
                        animate = false,
                        showReading = false,
                        shape = shape,
                    )
                }
            }
        }
    }
}

private const val THUMB_COLUMNS = 2

/** The font scale past which the offer's button no longer fits beside its words. */
private const val STACK_ABOVE_FONT_SCALE = 1.3f

/** A little wider than tall, so two rows make a block about as tall as the two lines of text beside it. */
private const val THUMB_TILE_ASPECT = 1.3f
