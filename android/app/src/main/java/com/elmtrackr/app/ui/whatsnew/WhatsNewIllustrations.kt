package com.elmtrackr.app.ui.whatsnew

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.elmtrackr.app.R
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.seasonal.SeasonalLogoAccent
import com.elmtrackr.app.ui.seasonal.SnowLayer
import com.elmtrackr.app.ui.seasonal.seasonalLights
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.PackBadge
import com.elmtrackr.app.ui.settings.WatchFacePreview
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.AuroraLegibleGradient
import com.elmtrackr.app.ui.theme.AuroraPlum
import com.elmtrackr.app.ui.theme.AuroraWhite
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitHeat
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.SeasonalPineContainer
import com.elmtrackr.app.ui.theme.SeasonalPineInk
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import com.elmtrackr.app.ui.theme.auroraSemantics
import java.time.Month
import java.time.format.TextStyle as DateTextStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The pictures at the head of the three "What's new" cards.
 *
 * Each shows the real thing rather than a drawing of it: the first is the app's own
 * seasonal decor (`SeasonalDecor`) on a small dashboard, the second is the Holiday
 * pack's four faces drawn by the face renderer, and the third is Orbit's year as one
 * lap around the sun in Orbit's own palette. So a card cannot promise a look the app
 * does not have.
 *
 * None of them is mirrored in a right-to-left layout — they are pictures, not
 * controls — and the first two are hidden from screen readers: the title and the
 * body beside them say everything they show.
 */

/**
 * A frame for an illustration: as tall as it is given, up to the spec's height, and
 * never mirrored. Each picture is drawn to fit whatever height that turns out to be,
 * because the card gives the text what it needs first.
 */
@Composable
private fun ArtFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier
                .fillMaxWidth()
                .heightIn(max = Layout.whatsNewArtHeight)
                .fillMaxHeight(),
            content = content,
        )
    }
}

// ── Card 1: December, lightly ────────────────────────────────────────────────

/**
 * The dashboard in small, wearing the season: the logo with its sprig of holly, a
 * clock card with the string of lights, and snow at the edges.
 *
 * The decor composables draw only while `LocalSeason` says a season is on. This card
 * is shown only then, so here they always do; hosted anywhere else they would draw
 * the plain dashboard, which is the honest picture for that moment too.
 */
@Composable
internal fun WhatsNewThemeArt(modifier: Modifier = Modifier) {
    ArtFrame(modifier.clearAndSetSemantics { }) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(Layout.whatsNewArtRadius))
                .background(MaterialTheme.colorScheme.background),
        ) {
            SnowLayer(Modifier.fillMaxSize())
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.s20, vertical = Spacing.s20),
                verticalArrangement = Arrangement.spacedBy(Spacing.s16),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s10),
                ) {
                    // The dashboard's own wrapper: it hangs the sprig on the badge's
                    // top right corner, where the header has it.
                    SeasonalLogoAccent {
                        Box(
                            Modifier
                                .size(Spacing.s32)
                                .background(
                                    Brush.linearGradient(listOf(AuroraIndigo, AuroraPlum)),
                                    RoundedCornerShape(Spacing.s10),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = AuroraWhite,
                                modifier = Modifier.size(Spacing.s18),
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.dashboard_wordmark),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(Layout.whatsNewArtRadius))
                        .seasonalLights()
                        .padding(horizontal = Spacing.s18, vertical = Spacing.s16),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s14, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.dashboard_ready_to_clock_in),
                        style = MaterialTheme.typography.bodyMedium,
                        color = auroraSecondaryText(),
                        maxLines = 1,
                        modifier = Modifier.padding(top = Spacing.s6),
                    )
                    // The Clock In button, as a shape: a picture of the dashboard,
                    // not a second button on this card.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(Spacing.s48 - Spacing.s4)
                            .background(AuroraLegibleGradient, RoundedCornerShape(Spacing.s14)),
                    )
                }
            }
        }
    }
}

// ── Card 2: a holiday pack, on us ────────────────────────────────────────────

/**
 * The pack's four faces, two by two, drawn by the renderer that draws them on the
 * dashboard, with the badge on the frame's top corner.
 *
 * @param showFreeBadge true when other packs carry prices; "Free" then says
 *   something. Where every pack is free it would suggest the others cost money, so
 *   the badge reads "New" — the rule the store's featured card and the dashboard
 *   nudge follow.
 */
@Composable
internal fun WhatsNewPackArt(showFreeBadge: Boolean, modifier: Modifier = Modifier) {
    ArtFrame(modifier.clearAndSetSemantics { }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Each face prints a sample reading at the user's font size. In a frame
            // that has been squeezed — a short screen, the largest font — the reading
            // no longer fits its tile and lands on the drawing, so the drawings go
            // alone.
            val showReadings = maxHeight >= Layout.whatsNewArtHeight * READINGS_FROM_SHARE_OF_FULL_HEIGHT
            Column(
                Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(Layout.whatsNewArtRadius),
                    )
                    .padding(Spacing.s14),
                verticalArrangement = Arrangement.spacedBy(Spacing.s10),
            ) {
                ClockFaceGroup.HOLIDAY.faces.chunked(PACK_COLUMNS).forEach { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s10),
                    ) {
                        row.forEach { face ->
                            WatchFacePreview(
                                style = face,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                showReading = showReadings,
                                shape = RoundedCornerShape(Spacing.s14),
                                plate = MaterialTheme.colorScheme.surface,
                            )
                        }
                    }
                }
            }
        }
        // Straddling the frame's top edge, as a tag would.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = -Spacing.s14, y = -Spacing.s10),
        ) {
            if (showFreeBadge) {
                PackBadge(
                    text = stringResource(R.string.settings_pack_free),
                    container = SeasonalPineContainer,
                    contentColor = SeasonalPineInk,
                )
            } else {
                PackBadge(
                    text = stringResource(R.string.settings_pack_new),
                    container = auroraSemantics.infoContainer,
                    contentColor = auroraSemantics.infoInk,
                )
            }
        }
    }
}

private const val PACK_COLUMNS = 2

/** Below this share of the frame's full height the faces are drawn without their readings. */
private const val READINGS_FROM_SHARE_OF_FULL_HEIGHT = 0.85f

// ── Card 3: ElmTrackr Orbit ──────────────────────────────────────────────────

/**
 * The year as one orbit around the sun: twelve months on a dashed ellipse, January
 * at the top, and the planet at December — where the year is now.
 *
 * The one illustration a screen reader is told about, because it is the card's
 * idea rather than a picture of something the text also names.
 */
@Composable
internal fun WhatsNewOrbitArt(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.whats_new_orbit_art_desc)
    val locale = appLocale()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    // Month names in the app's language, as short as that language makes them.
    val january = remember(locale) { Month.JANUARY.getDisplayName(DateTextStyle.SHORT, locale).uppercase(locale) }
    val december = remember(locale) { Month.DECEMBER.getDisplayName(DateTextStyle.SHORT, locale).uppercase(locale) }
    ArtFrame(
        modifier.semantics {
            contentDescription = description
            role = Role.Image
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawOrbit(measurer, labelStyle, january, december)
        }
    }
}

/**
 * Drawn on a 310 × 220 grid, as designed, and scaled to fit whatever it is given:
 * the sun in the middle, the ellipse 140 by 70 around it.
 */
private fun DrawScope.drawOrbit(
    measurer: TextMeasurer,
    labelStyle: TextStyle,
    january: String,
    december: String,
) {
    val unit = minOf(size.width / ORBIT_GRID_WIDTH, size.height / ORBIT_GRID_HEIGHT)
    val centre = Offset(size.width / 2f, size.height / 2f)
    val rx = ORBIT_RADIUS_X * unit
    val ry = ORBIT_RADIUS_Y * unit

    // The sun, and the glow around it.
    drawCircle(OrbitHeat.copy(alpha = SUN_HALO_ALPHA), SUN_HALO_RADIUS * unit, centre)
    val sunRadius = SUN_RADIUS * unit
    drawCircle(
        Brush.radialGradient(
            colorStops = arrayOf(0f to OrbitInk, SUN_MID_STOP to OrbitAquaInk, 1f to OrbitHeat),
            center = centre,
            radius = sunRadius,
        ),
        sunRadius,
        centre,
    )

    // The year's path.
    drawOval(
        color = OrbitAquaInk.copy(alpha = PATH_ALPHA),
        topLeft = Offset(centre.x - rx, centre.y - ry),
        size = Size(rx * 2, ry * 2),
        style = Stroke(
            width = PATH_WIDTH * unit,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(PATH_DASH * unit, PATH_GAP * unit)),
        ),
    )

    // Twelve months, January at twelve o'clock and on round the clock. December is
    // the planet; the other eleven are dots.
    fun monthAt(index: Int): Offset {
        val angle = -PI / 2 + index * (2 * PI / MONTHS)
        return Offset(centre.x + rx * cos(angle).toFloat(), centre.y + ry * sin(angle).toFloat())
    }
    for (index in 0 until MONTHS - 1) {
        val radius = (if (index == 0) JANUARY_DOT_RADIUS else MONTH_DOT_RADIUS) * unit
        drawCircle(OrbitInkSoft, radius, monthAt(index))
    }
    val planet = monthAt(MONTHS - 1)
    drawCircle(
        OrbitInk.copy(alpha = PLANET_RING_ALPHA),
        PLANET_RING_RADIUS * unit,
        planet,
        style = Stroke(width = PLANET_RING_WIDTH * unit),
    )
    drawCircle(OrbitInk, PLANET_RADIUS * unit, planet)

    // The two months that are named: where the year is, and where it began. The
    // labels are text at the user's font size over a drawing that may have been
    // squeezed; when the two would run into each other, December — the point of the
    // picture — is the one that stays.
    fun label(text: String, above: Offset, gap: Float, color: Color): Pair<TextLayoutResult, Offset> {
        val layout = measurer.measure(text, labelStyle.copy(color = color), maxLines = 1)
        val topLeft = Offset(
            x = (above.x - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f)),
            y = (above.y - gap * unit - layout.size.height).coerceAtLeast(0f),
        )
        return layout to topLeft
    }
    val (decemberText, decemberAt) = label(december, planet, PLANET_RING_RADIUS + LABEL_GAP / 2, OrbitInk)
    val (januaryText, januaryAt) = label(january, monthAt(0), LABEL_GAP, OrbitInkSoft)
    drawText(decemberText, topLeft = decemberAt)
    val clear = januaryAt.x >= decemberAt.x + decemberText.size.width + LABEL_GAP * unit
    if (clear) drawText(januaryText, topLeft = januaryAt)
}

// The orbit, in the units of its 310 × 220 design grid.
private const val ORBIT_GRID_WIDTH = 310f
private const val ORBIT_GRID_HEIGHT = 220f
private const val ORBIT_RADIUS_X = 140f
private const val ORBIT_RADIUS_Y = 70f
private const val MONTHS = 12

private const val SUN_RADIUS = 22f
private const val SUN_HALO_RADIUS = 44f
private const val SUN_HALO_ALPHA = 0.16f
private const val SUN_MID_STOP = 0.55f

private const val PATH_WIDTH = 1.6f
private const val PATH_DASH = 2f
private const val PATH_GAP = 6f
private const val PATH_ALPHA = 0.75f

private const val MONTH_DOT_RADIUS = 3f
private const val JANUARY_DOT_RADIUS = 3.4f
private const val PLANET_RADIUS = 8f
private const val PLANET_RING_RADIUS = 14f
private const val PLANET_RING_WIDTH = 1.2f
private const val PLANET_RING_ALPHA = 0.35f
private const val LABEL_GAP = 8f
