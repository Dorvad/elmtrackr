package com.elmtrackr.app.ui.seasonal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.withFrameNanos
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.theme.AuroraDarkInk
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.AuroraVioletInk
import com.elmtrackr.app.ui.theme.AuroraWhite
import com.elmtrackr.app.ui.theme.SeasonalCranberry
import com.elmtrackr.app.ui.theme.SeasonalGold
import com.elmtrackr.app.ui.theme.SeasonalPine
import com.elmtrackr.app.ui.theme.SeasonalPineInk
import com.elmtrackr.app.ui.theme.isAuroraDarkTheme
import com.elmtrackr.app.ui.theme.seasonalPalette
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The seasonal touches: a sprig of holly on the logo, a little snow at the edges of
 * the dashboard, a string of lights along the top of the plain clock cards.
 *
 * Everything in this file is a drawing, and every one of them draws nothing unless
 * [LocalSeason] says a season is on — which is false outside December, when the user
 * has switched the touches off, when the build flag is off, and anywhere composed
 * outside `MainActivity` that does not ask for a season. None of them changes the
 * size of what it decorates, covers a control, or carries meaning: they are cleared
 * from the accessibility tree, and a screen reader hears the dashboard exactly as it
 * does in July.
 *
 * Data colours are not touched. Regular, overtime and weekend keep their Aurora
 * colours in every season; the tints here are the December tokens in
 * `ui/theme/SeasonalColors.kt` and are never used for text.
 */

// ── Holly sprig ───────────────────────────────────────────────────────────────

/**
 * [content] with a sprig of holly on its top-right corner while a season is on.
 *
 * Wraps the dashboard's logo badge. The badge clips to its own rounded shape, so a
 * sprig drawn inside it would be cut off at the corner it is meant to hang over; the
 * sprig is a sibling laid over the badge instead. Out of season [content] is emitted
 * on its own, with no wrapper, so the header is the same tree it always was.
 *
 * Top-*right* in both reading directions, and not mirrored: it is an illustration,
 * not a control, and it sits on the side of the badge away from the wordmark only in
 * left-to-right layouts by coincidence.
 */
@Composable
fun SeasonalLogoAccent(content: @Composable () -> Unit) {
    if (LocalSeason.current == null) {
        content()
        return
    }
    Box {
        content()
        HollySprig(
            Modifier
                .align(AbsoluteAlignment.TopRight)
                .absoluteOffset(x = SprigOverhangX, y = -SprigOverhangY),
        )
    }
}

/**
 * Two leaves and a berry. Static: it never moves, so reduce motion has nothing to
 * stop. Draws nothing out of season.
 */
@Composable
fun HollySprig(modifier: Modifier = Modifier) {
    if (LocalSeason.current == null) return
    val palette = seasonalPalette()
    Canvas(
        modifier
            .size(SprigWidth, SprigHeight)
            .clearAndSetSemantics { },
    ) {
        // Authored on an 18 × 14 grid.
        val sx = size.width / 18f
        val sy = size.height / 14f
        val backLeaf = Path().apply {
            moveTo(8f * sx, 8f * sy)
            cubicTo(5f * sx, 8f * sy, 2f * sx, 6f * sy, 1f * sx, 3f * sy)
            cubicTo(4f * sx, 3f * sy, 6f * sx, 4f * sy, 8f * sx, 8f * sy)
            close()
        }
        val frontLeaf = Path().apply {
            moveTo(9f * sx, 8f * sy)
            cubicTo(10f * sx, 4f * sy, 13f * sx, 2f * sy, 17f * sx, 2f * sy)
            cubicTo(16f * sx, 5f * sy, 13f * sx, 8f * sy, 9f * sx, 8f * sy)
            close()
        }
        drawPath(backLeaf, palette.pine)
        drawPath(frontLeaf, palette.pineLight)
        drawCircle(palette.cranberry, radius = 2.4f * sx, center = Offset(8.6f * sx, 9.2f * sy))
    }
}

private val SprigWidth = 18.dp
private val SprigHeight = 14.dp
private val SprigOverhangX = 8.dp
private val SprigOverhangY = 6.dp

// ── Snow ──────────────────────────────────────────────────────────────────────

/**
 * A dusting of snow for the dashboard's background: twelve dots and three six-armed
 * flakes, all within the screen's side margins so that none ever sits behind a card
 * or a line of text.
 *
 * The positions are a fixed table, not random. They must not jump when the screen
 * recomposes, and a screenshot test has to draw the same picture twice.
 *
 * While the dashboard is on screen and motion is allowed the flakes drift down, one
 * screen height in about forty seconds, and wrap. They stand still when the user has
 * asked for reduced motion, when system animations are off, in previews and
 * screenshot tests ([auroraMotionEnabled] covers all four), and the moment the
 * dashboard is no longer resumed — nothing is animated for a screen nobody is
 * looking at. Only the draw phase reads the drift, so a frame costs one small canvas
 * and no recomposition.
 */
@Composable
fun SnowLayer(modifier: Modifier = Modifier) {
    if (LocalSeason.current == null) return
    val dark = isAuroraDarkTheme()
    val dotColor = if (dark) AuroraDarkInk.copy(alpha = SNOW_ALPHA_DARK) else AuroraIndigo.copy(alpha = SNOW_DOT_ALPHA)
    val flakeColor = if (dark) AuroraDarkInk.copy(alpha = SNOW_ALPHA_DARK) else AuroraIndigo.copy(alpha = SNOW_FLAKE_ALPHA)

    val drift = remember { mutableFloatStateOf(0f) }
    if (auroraMotionEnabled()) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = withFrameNanos { it }
                while (true) {
                    // About thirty frames a second is plenty for something this slow,
                    // and it halves how often the dashboard is woken to draw it.
                    delay(SNOW_FRAME_MILLIS)
                    val now = withFrameNanos { it }
                    val seconds = (now - last) / 1_000_000_000f
                    last = now
                    drift.floatValue = (drift.floatValue + seconds / SNOW_FALL_SECONDS) % 1f
                }
            }
        }
    }

    Canvas(modifier.clearAndSetSemantics { }) {
        val fall = drift.floatValue
        for (flake in SnowFlakes) {
            val inset = flake.inset.toPx()
            val x = if (flake.onRight) size.width - inset else inset
            val y = ((flake.y + fall) % 1f) * size.height
            val radius = flake.radius.toPx()
            if (flake.arms) {
                drawFlake(Offset(x, y), radius, flakeColor)
            } else {
                drawCircle(dotColor, radius, Offset(x, y))
            }
        }
    }
}

/** Three strokes through the centre: a six-armed flake. */
private fun DrawScope.drawFlake(center: Offset, radius: Float, color: Color) {
    val stroke = SnowFlakeStroke.toPx()
    for (arm in 0 until 3) {
        val angle = (PI / 2 + arm * PI / 3).toFloat()
        val dx = cos(angle) * radius
        val dy = sin(angle) * radius
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * @param inset distance of the centre from the nearer side edge. With the radius it
 *   stays inside the 20dp screen margin, clear of every card.
 * @param y where down the screen it starts, as a fraction of the height.
 */
private class SnowFlake(
    val onRight: Boolean,
    val inset: Dp,
    val y: Float,
    val radius: Dp,
    val arms: Boolean = false,
)

private val SnowFlakes = listOf(
    SnowFlake(onRight = false, inset = 10.dp, y = 0.14f, radius = 2.0.dp),
    SnowFlake(onRight = true, inset = 12.dp, y = 0.07f, radius = 1.6.dp),
    SnowFlake(onRight = true, inset = 8.dp, y = 0.23f, radius = 2.2.dp),
    SnowFlake(onRight = false, inset = 6.dp, y = 0.50f, radius = 1.8.dp),
    SnowFlake(onRight = true, inset = 7.dp, y = 0.56f, radius = 1.6.dp),
    SnowFlake(onRight = false, inset = 14.dp, y = 0.03f, radius = 1.4.dp),
    SnowFlake(onRight = true, inset = 8.dp, y = 0.76f, radius = 2.0.dp),
    SnowFlake(onRight = false, inset = 5.dp, y = 0.83f, radius = 1.6.dp),
    SnowFlake(onRight = true, inset = 14.dp, y = 0.40f, radius = 1.4.dp),
    SnowFlake(onRight = false, inset = 12.dp, y = 0.66f, radius = 1.5.dp),
    SnowFlake(onRight = false, inset = 8.dp, y = 0.33f, radius = 1.3.dp),
    SnowFlake(onRight = true, inset = 5.dp, y = 0.92f, radius = 1.7.dp),
    SnowFlake(onRight = true, inset = 11.dp, y = 0.13f, radius = 6.dp, arms = true),
    SnowFlake(onRight = false, inset = 10.dp, y = 0.42f, radius = 4.5.dp, arms = true),
    SnowFlake(onRight = true, inset = 10.dp, y = 0.66f, radius = 5.dp, arms = true),
)

private val SnowFlakeStroke = 1.2.dp

// Indigo at 10–13% on the light background; ink at 16% on the dark one.
private const val SNOW_DOT_ALPHA = 0.10f
private const val SNOW_FLAKE_ALPHA = 0.13f
private const val SNOW_ALPHA_DARK = 0.16f

/** One screen height in this many seconds. */
private const val SNOW_FALL_SECONDS = 40f
private const val SNOW_FRAME_MILLIS = 33L

// ── String of lights ──────────────────────────────────────────────────────────

/** What the lights hang over, which decides the colour of the wire. */
enum class GarlandGround {
    /** A card in the theme's surface colour, or the bare background. */
    SURFACE,

    /** The Aurora card's brand gradient, where the usual wire and an indigo bulb would vanish. */
    GRADIENT,
}

/**
 * A string of lights along the top edge of whatever this is applied to: a thin wire
 * in three swags with seven small bulbs.
 *
 * Drawn over the content inside its own bounds, so it never changes the measured size
 * of a card. For the plain clock cards only — Classic, Minimal and Aurora. The
 * Expressive faces have artwork of their own, and a Holiday face with a second string
 * of lights across it would be one too many.
 *
 * Static, always: nothing here twinkles. Returns the modifier untouched out of
 * season.
 *
 * @param lift how far above the top edge to hang the wire, for content that has no
 *   card around it and starts straight in with a line of text.
 */
@Composable
fun Modifier.seasonalLights(
    ground: GarlandGround = GarlandGround.SURFACE,
    lift: Dp = 0.dp,
): Modifier {
    if (LocalSeason.current == null) return this
    val wire = when (ground) {
        GarlandGround.SURFACE -> seasonalPalette().wire
        GarlandGround.GRADIENT -> AuroraWhite.copy(alpha = GARLAND_WIRE_ON_GRADIENT_ALPHA)
    }
    // The same four bulb colours in both themes. On the gradient the indigo one is
    // white instead: indigo on indigo is a bulb that is not there.
    val bulbs = listOf(
        SeasonalCranberry,
        SeasonalGold,
        SeasonalPine,
        if (ground == GarlandGround.GRADIENT) AuroraWhite else AuroraIndigo,
    )
    return drawWithContent {
        drawContent()
        drawGarland(wire, bulbs, lift.toPx())
    }
}

/**
 * The string of lights as a composable of its own, for a preview that has nothing to
 * hang it on: give it a width and a little height. Decorative, and empty out of
 * season.
 */
@Composable
fun LightsGarland(modifier: Modifier = Modifier, ground: GarlandGround = GarlandGround.SURFACE) {
    if (LocalSeason.current == null) return
    Box(modifier.seasonalLights(ground).clearAndSetSemantics { })
}

private fun DrawScope.drawGarland(wire: Color, bulbs: List<Color>, lift: Float) {
    val inset = GarlandInset.toPx()
    val span = size.width - inset * 2f
    if (span <= 0f) return
    val top = GarlandTop.toPx() - lift
    val sag = GarlandSag.toPx()
    val swag = span / GARLAND_SWAGS

    // Each swag is one quadratic curve between two pins; the control point hangs
    // below them, so the lowest point of the wire is half the sag.
    val path = Path().apply { moveTo(inset, top) }
    for (i in 0 until GARLAND_SWAGS) {
        val x0 = inset + swag * i
        path.quadraticTo(x0 + swag / 2f, top + sag, x0 + swag, top)
    }
    drawPath(path, wire, style = Stroke(width = GarlandWire.toPx(), cap = StrokeCap.Round))

    val socket = Size(GarlandSocketWidth.toPx(), GarlandSocketHeight.toPx())
    val bulb = Size(GarlandBulbWidth.toPx(), GarlandBulbHeight.toPx())
    val bulbRadius = CornerRadius(bulb.width / 2f)
    var index = 0
    for (i in 0 until GARLAND_SWAGS) {
        val x0 = inset + swag * i
        for (t in GarlandBulbStops[i]) {
            // The point on this swag's curve at t.
            val x = x0 + swag * t
            val y = top + sag * 2f * t * (1f - t)
            drawRect(wire, Offset(x - socket.width / 2f, y), socket)
            drawRoundRect(
                color = bulbs[index % bulbs.size],
                topLeft = Offset(x - bulb.width / 2f, y + socket.height),
                size = bulb,
                cornerRadius = bulbRadius,
            )
            index++
        }
    }
}

private const val GARLAND_SWAGS = 3

/** Where along each swag its bulbs hang: two, three, two — seven in all. */
private val GarlandBulbStops = listOf(
    floatArrayOf(0.30f, 0.72f),
    floatArrayOf(0.22f, 0.50f, 0.78f),
    floatArrayOf(0.28f, 0.70f),
)

/**
 * How far above itself the Minimal clock hangs its lights. Minimal has no card: its
 * first line is the reading, and a wire across the top of the digits would be drawn
 * through them. Lifted, it hangs in the gap above.
 */
val MinimalGarlandLift = 14.dp

private val GarlandInset = 22.dp
private val GarlandTop = 1.dp
private val GarlandSag = 18.dp
private val GarlandWire = 1.dp
private val GarlandSocketWidth = 3.dp
private val GarlandSocketHeight = 2.dp
private val GarlandBulbWidth = 5.dp
private val GarlandBulbHeight = 8.dp
private const val GARLAND_WIRE_ON_GRADIENT_ALPHA = 0.55f

// ── The Total card's sweep ────────────────────────────────────────────────────

/**
 * The brand sweep with its last stop in pine instead of teal: indigo, violet ink,
 * pine ink.
 *
 * The same shape as `AuroraLegibleGradientStops` and held to the same rule — white
 * text clears 4.5:1 anywhere a label can sit, 10% to 90% along the sweep
 * (`SeasonalTotalGradientContrastTest`).
 */
val SeasonalTotalGradientStops: Array<Pair<Float, Color>> = arrayOf(
    0.00f to AuroraIndigo,
    0.45f to AuroraVioletInk,
    1.00f to SeasonalPineInk,
)

/**
 * The seasonal sweep while a season is on, [fallback] otherwise.
 *
 * Written for the gradient "Total" stat card in the dashboard mock-up. The dashboard
 * as built has no such card — its month summary is a single plain card, and the
 * gradient stat card lives on Reports, which the season is not to touch — so nothing
 * calls this yet. It is here, tested, for whichever surface is chosen for it.
 */
@Composable
fun seasonalTotalBrush(fallback: Brush): Brush =
    if (LocalSeason.current != null) Brush.linearGradient(colorStops = SeasonalTotalGradientStops) else fallback
