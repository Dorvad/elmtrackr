package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.elmtrackr.app.domain.orbit.OrbitHeatmap
import com.elmtrackr.app.ui.dashboard.EvolutionSpecies
import com.elmtrackr.app.ui.dashboard.drawEvolutionPortrait
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitBackground
import com.elmtrackr.app.ui.theme.OrbitBarQuiet
import com.elmtrackr.app.ui.theme.OrbitHeat
import com.elmtrackr.app.ui.theme.OrbitHeatEmpty
import com.elmtrackr.app.ui.theme.OrbitHeatLevelAlphas
import com.elmtrackr.app.ui.theme.OrbitHighlight
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitPanel
import com.elmtrackr.app.ui.theme.OrbitPeachInk
import com.elmtrackr.app.ui.theme.OrbitProgress
import com.elmtrackr.app.ui.theme.OrbitRung
import kotlin.math.floor
import kotlin.math.max

// The charts of the Orbit cards. All are drawn on a Canvas, and each takes its text
// alternative as a plain string: a chart is a picture, and a screen reader is given
// the sentence the picture stands for instead of 168 unlabelled rectangles.

private val HeatRowHeight = 22.dp
private val HeatRowGap = 5.dp
private val HeatCellGap = 2.dp
private val HeatLabelWidth = 40.dp

/** The fill for a heatmap [level]: 0 is an hour never worked, 1 to 5 rise in strength. */
internal fun orbitHeatColor(level: Int): Color =
    if (level <= 0) {
        OrbitHeatEmpty
    } else {
        OrbitHeat.copy(alpha = OrbitHeatLevelAlphas[(level - 1).coerceIn(0, OrbitHeatLevelAlphas.lastIndex)])
    }

/**
 * The week by hour: seven rows, twenty-four columns.
 *
 * Hours run from the start side of the reading direction — midnight is on the left
 * in English and on the right in Hebrew — so the chart reads in the same direction
 * as the sentence above it.
 *
 * @param dayLabels one short weekday name per row, in the heatmap's own row order.
 * @param hourLabels the axis marks, start to end: 00, 06, 12, 18, 24.
 */
@Composable
internal fun OrbitHeatmapChart(
    heatmap: OrbitHeatmap,
    dayLabels: List<String>,
    hourLabels: List<String>,
    description: String,
    modifier: Modifier = Modifier,
) {
    OrbitChartLabels { HeatmapChartBody(heatmap, dayLabels, hourLabels, description, modifier) }
}

@Composable
private fun HeatmapChartBody(
    heatmap: OrbitHeatmap,
    dayLabels: List<String>,
    hourLabels: List<String>,
    description: String,
    modifier: Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Row(Modifier.fillMaxWidth()) {
            Column(
                Modifier.width(HeatLabelWidth).clearAndSetSemantics { },
                verticalArrangement = Arrangement.spacedBy(HeatRowGap),
            ) {
                dayLabels.forEach { label ->
                    Box(Modifier.height(HeatRowHeight), contentAlignment = Alignment.CenterStart) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = OrbitInkSoft,
                            maxLines = 1,
                        )
                    }
                }
            }
            val rows = heatmap.levels.size
            Canvas(
                Modifier
                    .weight(1f)
                    .height(HeatRowHeight * rows + HeatRowGap * (rows - 1).coerceAtLeast(0)),
            ) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                val gap = HeatCellGap.toPx()
                val cellWidth = (size.width - gap * (OrbitHeatmap.HOURS - 1)) / OrbitHeatmap.HOURS
                val cellHeight = HeatRowHeight.toPx()
                val corner = CornerRadius(3.dp.toPx())
                heatmap.levels.forEachIndexed { row, hours ->
                    val top = row * (cellHeight + HeatRowGap.toPx())
                    hours.forEachIndexed { hour, level ->
                        val column = if (rtl) OrbitHeatmap.HOURS - 1 - hour else hour
                        drawRoundRect(
                            color = orbitHeatColor(level),
                            topLeft = Offset(column * (cellWidth + gap), top),
                            size = Size(max(cellWidth, 0f), cellHeight),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(start = HeatLabelWidth).clearAndSetSemantics { }) {
            // Five marks across four equal gaps: each label owns the stretch that
            // starts at its mark, and the last is pinned to the end.
            hourLabels.dropLast(1).forEach { label ->
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = OrbitInkSoft,
                    maxLines = 1,
                )
            }
            hourLabels.lastOrNull()?.let { label ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = OrbitInkSoft, maxLines = 1)
            }
        }
    }
}

/**
 * Holds a chart's axis labels to a font scale the chart can carry.
 *
 * A chart's rows and columns are drawn in dp and do not grow with the system font
 * size, so labels that did would outgrow them: at 200% the weekday names ran into
 * one another and lost their last letter. Up to [MAX_CHART_LABEL_SCALE] the labels
 * follow the setting; past it they stop. Nothing is withheld from a reader who needs
 * large text — the chart's sentence, which is what a screen reader is given, and
 * every figure on the card outside the chart still scale in full.
 */
@Composable
private fun OrbitChartLabels(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= MAX_CHART_LABEL_SCALE) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, MAX_CHART_LABEL_SCALE),
            content = content,
        )
    }
}

private const val MAX_CHART_LABEL_SCALE = 1.3f

private val MonthChartHeight = 132.dp

/**
 * Twelve bars, January at the start side, the busiest month picked out.
 *
 * @param minutes worked minutes per month, January first.
 * @param labels one narrow month name per bar.
 */
@Composable
internal fun OrbitMonthBars(
    minutes: List<Int>,
    highlightIndex: Int,
    labels: List<String>,
    description: String,
    modifier: Modifier = Modifier,
) {
    val peak = (minutes.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Row(
            Modifier.fillMaxWidth().height(MonthChartHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            minutes.forEachIndexed { index, value ->
                Canvas(Modifier.weight(1f).height(MonthChartHeight)) {
                    // A month with any work at all keeps a visible stub, so "a quiet
                    // month" and "no shifts that month" do not look the same.
                    val floor = if (value > 0) 6.dp.toPx() else 2.dp.toPx()
                    val barHeight = max(size.height * value / peak, floor)
                    drawRoundRect(
                        color = if (index == highlightIndex) OrbitHighlight else OrbitBarQuiet,
                        topLeft = Offset(0f, size.height - barHeight),
                        size = Size(size.width, barHeight),
                        cornerRadius = CornerRadius(5.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            labels.forEachIndexed { index, label ->
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (index == highlightIndex) FontWeight.Bold else FontWeight.Medium,
                    color = if (index == highlightIndex) OrbitInk else OrbitInkSoft,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Card 1's drawing for the flight comparison: a dotted arc between two airports.
 *
 * Decorative — the sentence under it says everything it shows — so it has no
 * semantics of its own. The arc leaves from the start side, as a journey reads.
 */
@Composable
internal fun OrbitFlightArc(from: String, to: String, modifier: Modifier = Modifier) {
    Column(modifier.clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            val rtl = layoutDirection == LayoutDirection.Rtl
            val inset = 12.dp.toPx()
            val startX = if (rtl) size.width - inset else inset
            val endX = if (rtl) inset else size.width - inset
            val baseY = size.height - 8.dp.toPx()
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(startX, baseY)
                quadraticTo((startX + endX) / 2f, -size.height * 0.75f, endX, baseY)
            }
            drawPath(
                path,
                color = OrbitAquaInk,
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx())),
                ),
            )
            drawCircle(OrbitHeat, radius = 5.dp.toPx(), center = Offset(startX, baseY))
            drawCircle(OrbitHeat, radius = 5.dp.toPx(), center = Offset(endX, baseY))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(from, style = MaterialTheme.typography.labelSmall, color = OrbitInkSoft)
            Text(to, style = MaterialTheme.typography.labelSmall, color = OrbitInkSoft)
        }
    }
}

// ── Bars ─────────────────────────────────────────────────────────────────────

/**
 * One horizontal bar: a quiet track with [fraction] of it filled from the start side.
 *
 * Anything above zero keeps a visible stub, so "very little" and "none" do not look
 * the same. Decorative on its own — the row it sits in carries the sentence.
 *
 * @param track the unfilled part, or null for a bar that has none.
 */
@Composable
internal fun OrbitBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    thickness: Dp = 8.dp,
    track: Color? = OrbitHeatEmpty,
) {
    Canvas(modifier.height(thickness).clearAndSetSemantics { }) {
        val corner = CornerRadius(size.height / 2f)
        if (track != null) drawRoundRect(track, cornerRadius = corner)
        if (fraction <= 0f) return@Canvas
        val filled = max(size.width * fraction.coerceIn(0f, 1f), size.height)
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - filled else 0f
        drawRoundRect(color, topLeft = Offset(left, 0f), size = Size(filled, size.height), cornerRadius = corner)
    }
}

/** What a rung of the pay ladder is, which decides how it is drawn. */
internal enum class OrbitRungKind {
    /** The rate the headline names. */
    HEADLINE,

    /** Any other rate above 100%. */
    PREMIUM,

    /** The base rate: the ground the ladder stands on. */
    BASE,
}

/**
 * One rung, as finished text.
 *
 * @property label the rate: "150%".
 * @property value the time at it: "37 h".
 * @property description the rung in words, for a screen reader: "Hours at 150%: 37".
 * @property fraction how much of its track the bar fills; see `orbitLadderFractions`.
 */
internal class OrbitLadderRung(
    val label: String,
    val value: String,
    val description: String,
    val fraction: Float,
    val kind: OrbitRungKind,
)

private val LadderLabelWidth = 60.dp
private val LadderValueWidth = 76.dp

/** Past this font scale a rung's rate and hours move above its bar instead of beside it. */
private const val LADDER_INLINE_MAX_SCALE = 1.15f

/**
 * The pay ladder: one rung per rate, the highest at the top.
 *
 * The rate and the hours are figures, not axis marks, so they follow the system font
 * size in full. At ordinary sizes they sit either side of the bar; when they are too
 * large for that they move onto a line of their own above it, and the bar takes the
 * full width.
 */
@Composable
internal fun OrbitLadderChart(rungs: List<OrbitLadderRung>, modifier: Modifier = Modifier) {
    val inline = LocalDensity.current.fontScale <= LADDER_INLINE_MAX_SCALE
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rungs.forEach { rung ->
            val headline = rung.kind == OrbitRungKind.HEADLINE
            val ink = if (headline) OrbitPeachInk else OrbitInk
            val fill = when (rung.kind) {
                OrbitRungKind.HEADLINE -> OrbitHighlight
                OrbitRungKind.PREMIUM -> OrbitRung
                OrbitRungKind.BASE -> OrbitBarQuiet
            }
            // The base rung has no track: it is the ground, not a length on the scale
            // the rungs above it share.
            val track = if (rung.kind == OrbitRungKind.BASE) null else OrbitHeatEmpty
            val row = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (headline) OrbitPanel else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clearAndSetSemantics { contentDescription = rung.description }
            if (inline) {
                Row(row, verticalAlignment = Alignment.CenterVertically) {
                    LadderText(rung.label, ink, Modifier.width(LadderLabelWidth), TextAlign.Start)
                    OrbitBar(rung.fraction, fill, Modifier.weight(1f), thickness = 26.dp, track = track)
                    LadderText(rung.value, ink, Modifier.width(LadderValueWidth), TextAlign.End)
                }
            } else {
                Column(row) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LadderText(rung.label, ink, Modifier, TextAlign.Start)
                        LadderText(rung.value, ink, Modifier, TextAlign.End)
                    }
                    Spacer(Modifier.height(6.dp))
                    OrbitBar(rung.fraction, fill, Modifier.fillMaxWidth(), thickness = 14.dp, track = track)
                }
            }
        }
    }
}

@Composable
private fun LadderText(text: String, color: Color, modifier: Modifier, align: TextAlign) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = align,
        maxLines = 1,
        softWrap = false,
    )
}

// ── Day dots ─────────────────────────────────────────────────────────────────

private val DayDotGap = 10.dp
private val DayDotMax = 46.dp

/**
 * A dot for every day off: filled for vacation, a ring for sick.
 *
 * Two shapes as well as two colours, so the kinds are told apart without relying on
 * colour, and neither reads as the "bad" one — a ring is not a warning. The dots run
 * from the start side, vacation first.
 */
@Composable
internal fun OrbitDayDots(grid: OrbitDotGrid, description: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        val columns = grid.columns.coerceAtLeast(1)
        val dot = min((maxWidth - DayDotGap * (columns - 1)) / columns, DayDotMax)
        val rows = grid.rows
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(dot * rows + DayDotGap * (rows - 1).coerceAtLeast(0)),
        ) {
            val rtl = layoutDirection == LayoutDirection.Rtl
            val d = dot.toPx()
            val pitch = d + DayDotGap.toPx()
            val ring = 2.5.dp.toPx()
            repeat(grid.shown) { index ->
                val column = index % columns
                val x = column * pitch + d / 2f
                val centre = Offset(if (rtl) size.width - x else x, (index / columns) * pitch + d / 2f)
                if (index < grid.vacation) {
                    drawCircle(OrbitHighlight, radius = d / 2f, center = centre)
                } else {
                    drawCircle(OrbitAquaInk, radius = d / 2f - ring / 2f, center = centre, style = Stroke(ring))
                }
            }
        }
    }
}

/** The mark beside a legend entry: the same dot or ring the chart draws. */
@Composable
internal fun OrbitDayDotMark(filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(12.dp).clearAndSetSemantics { }) {
        if (filled) {
            drawCircle(OrbitHighlight)
        } else {
            val ring = 2.dp.toPx()
            drawCircle(OrbitAquaInk, radius = size.minDimension / 2f - ring / 2f, style = Stroke(ring))
        }
    }
}

// ── The favourite clock's creature ───────────────────────────────────────────

/**
 * An Evolution creature in its final form, standing on a line.
 *
 * The drawing is the clock face's own: the sprite and its colours come from the
 * Evolution renderer, fitted to this canvas in whole pixels so the pixel art stays
 * crisp at a size four times the one it has on the dashboard.
 */
@Composable
internal fun OrbitCreaturePortrait(species: EvolutionSpecies, description: String, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = description }) {
        val ground = 14.dp.toPx()
        inset(left = 0f, top = 0f, right = 0f, bottom = ground) { drawEvolutionPortrait(species) }
        val y = floor(size.height - ground / 2f)
        drawLine(
            OrbitBarQuiet,
            start = Offset(size.width * 0.2f, y),
            end = Offset(size.width * 0.8f, y),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

// ── The raise ────────────────────────────────────────────────────────────────

private val RateChartHeight = 184.dp

/** Room kept above the highest level for the label that names it. */
private val RateLabelRoom = 52.dp

/**
 * How far the lowest level sits above the chart's floor: enough to read as a line and
 * not as the axis, and to carry the old rate's label under it.
 */
private val RateFloorGap = 46.dp

/**
 * The hourly rate through the year as a step line, the raise marked.
 *
 * A line with no fill under it. The levels are scaled between the year's lowest and
 * highest rate (see `orbitRateSegments`), and a filled area on a scale that does not
 * start at zero would show the raise as several times its size. The line says when;
 * the two labels say how much.
 *
 * January is at the start side, so the year runs with the reading direction.
 *
 * @param raiseAt where along the year the raise falls, 0..1.
 * @param oldLevel the level the rate stood at before the raise, and [newLevel] after.
 * @param monthLabels twelve narrow month names, January first.
 * @param raiseMonth the index of the month to pick out among them.
 */
@Composable
internal fun OrbitRateSteps(
    segments: List<OrbitRateSegment>,
    raiseAt: Float,
    oldLevel: Float,
    newLevel: Float,
    oldLabel: String,
    newLabel: String,
    monthLabels: List<String>,
    raiseMonth: Int,
    description: String,
    modifier: Modifier = Modifier,
) {
    OrbitChartLabels {
        val measurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
            Canvas(Modifier.fillMaxWidth().height(RateChartHeight)) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                fun x(fraction: Float) = size.width * (if (rtl) 1f - fraction else fraction).coerceIn(0f, 1f)
                val floor = size.height - 1.dp.toPx()
                val span = (floor - RateFloorGap.toPx() - RateLabelRoom.toPx()).coerceAtLeast(0f)
                fun y(level: Float) = floor - RateFloorGap.toPx() - level.coerceIn(0f, 1f) * span

                drawLine(OrbitBarQuiet, Offset(0f, floor), Offset(size.width, floor), strokeWidth = 1.dp.toPx())

                val path = Path()
                segments.forEachIndexed { index, segment ->
                    val from = Offset(x(segment.start), y(segment.level))
                    // The first stretch starts the line; each later one is reached by
                    // the riser from the level before it.
                    if (index == 0) path.moveTo(from.x, from.y) else path.lineTo(from.x, from.y)
                    path.lineTo(x(segment.end), from.y)
                }
                drawPath(
                    path,
                    color = OrbitHeat,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // The raise: a ring on the corner where the new rate begins.
                val corner = Offset(x(raiseAt), y(newLevel))
                drawCircle(OrbitInk, radius = 7.dp.toPx(), center = corner)
                drawCircle(OrbitBackground, radius = 4.dp.toPx(), center = corner)

                // The new rate, above the line it names and just after the corner.
                val gap = 12.dp.toPx()
                val newText = measurer.measure(newLabel, labelStyle.copy(color = OrbitBackground), maxLines = 1)
                val newWidth = pillWidth(newText)
                val newLeft = if (rtl) corner.x - gap - newWidth else corner.x + gap
                drawPill(newText, OrbitProgress, newLeft.coerceIn(0f, max(size.width - newWidth, 0f)), corner.y - gap)

                // The old rate, under the stretch it names and starting where that
                // stretch does. Under, because the stretch before a raise is often
                // shorter than its own label — a raise in March leaves two months of
                // line — and the space below the lower level is the one place the line
                // never goes. It is left out only if a still lower rate later in the
                // year runs through that space; the sentence above has both rates.
                val before = segments.lastOrNull { it.start < raiseAt }
                if (before != null) {
                    val oldText = measurer.measure(oldLabel, labelStyle.copy(color = OrbitInk), maxLines = 1)
                    val oldWidth = pillWidth(oldText)
                    val wanted = if (rtl) x(before.start) - oldWidth else x(before.start)
                    val left = wanted.coerceIn(0f, max(size.width - oldWidth, 0f))
                    val crossed = segments.any { other ->
                        other.level < before.level &&
                            max(x(other.start), x(other.end)) > left &&
                            minOf(x(other.start), x(other.end)) < left + oldWidth
                    }
                    if (!crossed) {
                        val top = y(oldLevel) + 8.dp.toPx()
                        drawPill(oldText, OrbitPanel, left, top + pillHeight(oldText))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
                monthLabels.forEachIndexed { index, label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (index == raiseMonth) FontWeight.Bold else FontWeight.Medium,
                        color = if (index == raiseMonth) OrbitInk else OrbitInkSoft,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val PillPaddingH = 10.dp
private val PillPaddingV = 5.dp

private fun DrawScope.pillWidth(text: TextLayoutResult): Float = text.size.width + PillPaddingH.toPx() * 2f

private fun DrawScope.pillHeight(text: TextLayoutResult): Float = text.size.height + PillPaddingV.toPx() * 2f

/** A rounded label whose bottom edge is at [bottom] and whose left edge is at [left]. */
private fun DrawScope.drawPill(text: TextLayoutResult, fill: Color, left: Float, bottom: Float) {
    val height = pillHeight(text)
    val top = (bottom - height).coerceAtLeast(0f)
    drawRoundRect(
        fill,
        topLeft = Offset(left, top),
        size = Size(pillWidth(text), height),
        cornerRadius = CornerRadius(height / 2f),
    )
    drawText(text, topLeft = Offset(left + PillPaddingH.toPx(), top + PillPaddingV.toPx()))
}
