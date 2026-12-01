package com.elmtrackr.app.ui.orbit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.elmtrackr.app.domain.orbit.OrbitHeatmap
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitBarQuiet
import com.elmtrackr.app.ui.theme.OrbitHeat
import com.elmtrackr.app.ui.theme.OrbitHeatEmpty
import com.elmtrackr.app.ui.theme.OrbitHeatLevelAlphas
import com.elmtrackr.app.ui.theme.OrbitHighlight
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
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
