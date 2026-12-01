package com.elmtrackr.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.seasonal.SeasonalTheme
import com.elmtrackr.app.domain.text.BidiText
import com.elmtrackr.app.ui.design.ElmGradientButton
import com.elmtrackr.app.ui.design.auroraHeading
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.SeasonalPineContainer
import com.elmtrackr.app.ui.theme.SeasonalPineInk
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.auroraSemantics
import java.time.LocalDate

/**
 * Which pack, if any, the store and the dashboard put forward.
 *
 * One rule today: the Holiday pack, through December, until it has been added.
 */
object ClockFaceFeaturing {

    /**
     * Whether the calendar says it is the Holiday pack's season.
     *
     * The date alone. `BuildConfig.SEASONAL_ENABLED` is the kill switch for the
     * seasonal *touches* — the snow, the lights, the sprig — and it must not hide
     * the pack, which is ordinary catalogue content that a build without the decor
     * still ships. Asked of [SeasonalTheme] with the switch held on, so the window
     * is defined in one place and moves with it if the season's dates change.
     */
    fun isHolidaySeason(today: LocalDate): Boolean =
        SeasonalTheme.seasonInProgress(today, enabledByBuild = true) != null

    /**
     * The pack to lead the store with, or null.
     *
     * @param availablePacks what the user can already pick from. A pack that is
     *   there has nothing left to feature, which is what makes the card collapse
     *   into the ordinary "Your faces" row the moment it is added.
     */
    fun featuredPack(holidaySeason: Boolean, availablePacks: Set<ClockFaceGroup>): ClockFaceGroup? =
        ClockFaceGroup.HOLIDAY.takeIf { holidaySeason && it !in availablePacks }
}

/**
 * The store's one featured card: a free pack, shown whole, with a single button.
 *
 * Unlike a shelf card it has no pager and no thumbnails — four faces fit in a
 * two-by-two, so all of the pack is on screen at once, each face running live
 * under its name. And unlike a shelf card it sits on Your faces, the tab the user
 * lands on: a featured pack that waited behind the Shop tab would be featured to
 * nobody.
 *
 * @param showFreeBadge true when other packs carry prices. Where every pack is
 *   free, "Free" on one card would suggest the others cost money, so the ordinary
 *   "New" ribbon is worn instead — and only while the pack is new.
 */
@Composable
internal fun FeaturedPackCard(
    group: ClockFaceGroup,
    showFreeBadge: Boolean,
    isNew: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = clockFaceGroupName(group)
    val description = clockFaceGroupDescription(group)
    val note = stringResource(R.string.settings_pack_featured_note)
    val badge = when {
        showFreeBadge -> stringResource(R.string.settings_pack_free)
        isNew -> stringResource(R.string.settings_pack_new)
        else -> null
    }
    val addLabel = stringResource(R.string.settings_pack_add_named, BidiText.isolate(name))

    PackCardSurface(modifier = modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                // One node for what the card says — the pack, its pitch, that it is
                // free and what is in it — so a screen reader hears the offer, not
                // fragments. The button below keeps its own action.
                .semantics(mergeDescendants = true) {
                    contentDescription = listOfNotNull(name, description, badge, note).joinToString(", ")
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .auroraHeading(),
                )
                when {
                    showFreeBadge -> PackBadge(
                        text = stringResource(R.string.settings_pack_free),
                        container = SeasonalPineContainer,
                        contentColor = SeasonalPineInk,
                    )
                    isNew -> PackBadge(
                        text = stringResource(R.string.settings_pack_new),
                        container = auroraSemantics.infoContainer,
                        contentColor = auroraSemantics.infoInk,
                    )
                }
            }
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.s2),
            )
        }

        FeaturedFaceGrid(
            faces = group.faces,
            modifier = Modifier.padding(top = Layout.rowGap + Spacing.s4),
        )

        ElmGradientButton(
            onClick = onAdd,
            modifier = Modifier.padding(top = Layout.rowGap + Spacing.s6),
            accessibilityLabel = addLabel,
        ) {
            Text(addLabel, fontWeight = FontWeight.SemiBold)
        }
        Text(
            note,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.s8)
                // Already part of the card's description above.
                .clearAndSetSemantics { },
        )
    }
}

/**
 * The pack's faces two to a row, each a live preview with its name beneath.
 *
 * The drawings and their sample readings say nothing a screen reader can use, so
 * each tile is read as its face's name alone.
 */
@Composable
private fun FeaturedFaceGrid(faces: List<ClockStyle>, modifier: Modifier = Modifier) {
    val tileShape = RoundedCornerShape(CornerRadius.Small)
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Layout.rowGap),
    ) {
        faces.chunked(FEATURED_COLUMNS).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Layout.rowGap),
            ) {
                row.forEach { face ->
                    val faceName = clockStyleDisplayName(face)
                    Column(
                        Modifier
                            .weight(1f)
                            .clearAndSetSemantics { contentDescription = faceName },
                        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
                    ) {
                        WatchFacePreview(
                            style = face,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ClockFaceAspect),
                            shape = tileShape,
                            plate = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Text(
                            faceName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = Spacing.s2),
                        )
                    }
                }
                repeat(FEATURED_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val FEATURED_COLUMNS = 2
