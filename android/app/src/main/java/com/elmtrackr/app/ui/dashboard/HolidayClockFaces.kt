package com.elmtrackr.app.ui.dashboard

import androidx.compose.ui.geometry.CornerRadius as GeometryCornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.SeasonalCranberry
import com.elmtrackr.app.ui.theme.SeasonalCranberryInk
import com.elmtrackr.app.ui.theme.SeasonalDarkCranberry
import com.elmtrackr.app.ui.theme.SeasonalDarkGold
import com.elmtrackr.app.ui.theme.SeasonalDarkPineLight
import com.elmtrackr.app.ui.theme.SeasonalDarkWire
import com.elmtrackr.app.ui.theme.SeasonalGold
import com.elmtrackr.app.ui.theme.SeasonalGoldDeep
import com.elmtrackr.app.ui.theme.SeasonalNightInk
import com.elmtrackr.app.ui.theme.SeasonalPine
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The Holiday faces: Snowfall, Lights, Evergreen and Ribbon. December on the
 * clock, free for everyone.
 *
 * Each draws inside the shared 176dp face box on the single 1800ms pulse, like
 * every pack before it: x positions stretch with the card width, everything else
 * is in dp, and every face renders a complete still at `pulse = 0` — idle and
 * reduce-motion are the same frame. Nothing here starts an animation of its own,
 * so "reduce motion" stops the falling snow and the twinkle by holding the pulse
 * at zero, with no second switch to forget.
 *
 * None of the four prints money, and none draws its own reading: the dashboard
 * composes the elapsed time over them. That is why three of the drawings measure
 * the reading's height before they place anything — a white drift under white
 * digits, or a bulb behind them, would be a legibility bug that only appears at a
 * large font size. The reading scales with the user's font setting, so the
 * clearance is worked out in `sp`.
 *
 * Colour comes from the seasonal tokens. The few pigments below are artwork that
 * belongs to one face and to no theme role.
 */

/** Settled snow: the Snowfall drift, and the ground that face's card stands on. */
internal val HolidaySnow = Color.White

/** The fourth bulb on the string. The other three are seasonal tokens. */
private val LightsLavender = Color(0xFFAFA8FF)

/** The tree's trunk. */
private val EvergreenTrunk = Color(0xFF8A5A3B)

/**
 * Half the height of the composed reading (`displaySmall`, 44sp line), which is
 * centred in the box on Snowfall and Lights. In `sp` because the reading grows
 * with the font-size setting and the drawings have to make room for it.
 */
private val CentredReadingHalfHeight = 22.sp

/**
 * Where Snowfall's reading sits: high in the box, so the drift below it has most of
 * the box to rise through. The card places the reading by the same bias.
 */
internal const val SNOWFALL_READING_BIAS = -.58f

/** The reading's full line height on this face (`displaySmall`), in `sp` so it follows the font scale. */
private val SnowfallReadingHeight = 44.sp

// ── Snowfall ──────────────────────────────────────────────────────────────────

/** One column of falling flakes: where it is, and what its flakes look like. */
private class FlakeColumn(
    val x: Float,
    val offset: Float,
    val radius: Float,
    val alpha: Float,
    val sixArmed: Boolean = false,
)

/**
 * Fixed, not random: the same sky on every frame, in every snapshot and in the
 * store's preview. The columns nearest the middle are the faintest, because the
 * reading sits there.
 */
private val SnowColumns = listOf(
    FlakeColumn(x = .04f, offset = 12f, radius = 4.6f, alpha = .70f, sixArmed = true),
    FlakeColumn(x = .13f, offset = 48f, radius = 1.5f, alpha = .60f),
    FlakeColumn(x = .22f, offset = 26f, radius = 2.0f, alpha = .75f),
    FlakeColumn(x = .33f, offset = 60f, radius = 1.3f, alpha = .40f),
    FlakeColumn(x = .47f, offset = 6f, radius = 1.2f, alpha = .35f),
    FlakeColumn(x = .60f, offset = 40f, radius = 1.4f, alpha = .40f),
    FlakeColumn(x = .72f, offset = 18f, radius = 1.8f, alpha = .70f),
    FlakeColumn(x = .81f, offset = 54f, radius = 4.2f, alpha = .70f, sixArmed = true),
    FlakeColumn(x = .90f, offset = 30f, radius = 1.6f, alpha = .60f),
    FlakeColumn(x = .97f, offset = 0f, radius = 2.2f, alpha = .80f),
)

/** Where the flakes that settle during overtime come to rest, as fractions of the width. */
private val SettledFlakes = listOf(.18f, .58f, .36f, .80f)

/**
 * Snowfall face: the day as snow settling. A drift rises from the bottom of the
 * plate with whole-day progress and stops under the reading at the target; flakes
 * fall only while a shift runs.
 *
 * **The fall is one flake-spacing per pulse.** Each column's flakes sit exactly
 * [FLAKE_SPACING] apart and move down by that much over one 1.8s loop, so when
 * the pulse wraps every flake is where the one below it started and the loop has
 * no seam. Clocked out, or with motion reduced, the pulse is zero and the sky is
 * simply still.
 *
 * **The drift reads [dayProgress], not the running-gated value.** Snow that has
 * settled stays settled when the user clocks out for lunch; only the falling
 * stops. In overtime the drift holds at the target line and a few flakes come to
 * rest on top of it.
 *
 * [bleed] lets the drift run to the edges of the dashboard card and down behind
 * the button — see [ClockFaceBleed]. With none, as in a preview tile, the drift
 * simply ends at the box.
 */
internal fun DrawScope.drawSnowfallFace(
    dayProgress: Float,
    overtime: Boolean,
    overtimeProgress: Float,
    pulse: Float,
    bleed: ClockFaceBleed,
) {
    val width = size.width
    val height = size.height
    val left = -bleed.sides.toPx()
    val right = width + bleed.sides.toPx()
    val floorY = height + bleed.below.toPx()

    // The drift's resting line. A dusting is always there, so the face has ground
    // to stand on at the start of the day and the card's snow joins up with it.
    val dusting = 9.dp.toPx()
    val frontWave = 6.dp.toPx()
    val backLift = 7.dp.toPx()
    // The reading stands in the upper part of the box (SNOWFALL_READING_BIAS), which is
    // what gives the drift somewhere to go: with a centred reading the snow had 38dp
    // to climb in a whole day, and 65% and 100% were hard to tell apart.
    val readingBottom =
        (height - SnowfallReadingHeight.toPx()) * (1f + SNOWFALL_READING_BIAS) / 2f + SnowfallReadingHeight.toPx()
    val highest = (height - readingBottom - frontWave - backLift - 4.dp.toPx()).coerceAtLeast(dusting)
    val rise = dusting + (highest - dusting) * dayProgress.coerceIn(0f, 1f)
    val surface = height - rise

    fun crest(x: Float, phase: Float, amplitude: Float): Float =
        surface - amplitude * (.5f + .5f * sin(x / width * TWO_PI * 1.15f + phase))

    fun frontCrest(x: Float): Float = crest(x, 0f, frontWave)

    fun drift(lift: Float, phase: Float, amplitude: Float): Path = Path().apply {
        val step = 6.dp.toPx()
        var x = left
        moveTo(x, crest(x, phase, amplitude) - lift)
        while (x < right) {
            x = (x + step).coerceAtMost(right)
            lineTo(x, crest(x, phase, amplitude) - lift)
        }
        lineTo(right, floorY)
        lineTo(left, floorY)
        close()
    }

    // Flakes first, so the drift covers any that have reached it.
    val spacing = FLAKE_SPACING.dp.toPx()
    val rows = ceil(height / spacing).toInt()
    SnowColumns.forEachIndexed { index, column ->
        val sway = sin((pulse + index * .31f) * TWO_PI) * 3.dp.toPx()
        val x = column.x * width + sway
        val radius = column.radius.dp.toPx()
        for (row in -1..rows) {
            val y = column.offset.dp.toPx() + (row + pulse) * spacing
            if (y < -radius || y > frontCrest(x) - radius) continue
            if (column.sixArmed) {
                drawSixArmedFlake(Offset(x, y), radius, HolidaySnow.copy(alpha = column.alpha))
            } else {
                drawCircle(HolidaySnow.copy(alpha = column.alpha), radius, Offset(x, y))
            }
        }
    }

    drawPath(drift(lift = backLift, phase = 1.9f, amplitude = frontWave), HolidaySnow.copy(alpha = .18f))
    drawPath(drift(lift = 0f, phase = 0f, amplitude = frontWave), HolidaySnow)

    if (overtime) {
        // Two to begin with, the rest over the two-hour extension.
        val settled = (2 + (overtimeProgress.coerceIn(0f, 1f) * 2f).roundToInt())
            .coerceAtMost(SettledFlakes.size)
        SettledFlakes.take(settled).forEach { fraction ->
            val x = fraction * width
            drawSixArmedFlake(
                center = Offset(x, frontCrest(x) - 5.dp.toPx()),
                radius = 4.5.dp.toPx(),
                color = SeasonalNightInk,
            )
        }
    }
}

private fun DrawScope.drawSixArmedFlake(center: Offset, radius: Float, color: Color) {
    repeat(3) { arm ->
        rotate(arm * 60f, center) {
            drawLine(
                color,
                Offset(center.x, center.y - radius),
                Offset(center.x, center.y + radius),
                1.1.dp.toPx(),
                StrokeCap.Round,
            )
        }
    }
}

// ── Lights ────────────────────────────────────────────────────────────────────

/** The string's bulbs, in order. Always the dark-theme arms: the plate is dark in both themes. */
private val BulbColors = listOf(SeasonalDarkCranberry, SeasonalDarkGold, SeasonalDarkPineLight, LightsLavender)

/**
 * Lights face: a string of eight bulbs across the top of the plate, lit one by
 * one as the day goes. The share lit is the day progress × 8, rounded down, so
 * the whole string is on at the target — and because it reads the running-gated
 * progress, every bulb goes dark the moment the user clocks out. That is the
 * "lights off" the caption names.
 *
 * In overtime all eight are lit and twinkle on the shared pulse, each on its own
 * phase so the string shimmers rather than blinks. With motion reduced the pulse
 * is zero and the bulbs hold still.
 *
 * Mirrored in RTL: the string lights from the reading-start side, like a
 * progress bar.
 */
internal fun DrawScope.drawLightsFace(
    progress: Float,
    overtime: Boolean,
    pulse: Float,
) {
    if (layoutDirection == LayoutDirection.Rtl) {
        scale(scaleX = -1f, scaleY = 1f, pivot = Offset(size.width / 2f, size.height / 2f)) {
            drawLightsString(progress, overtime, pulse)
        }
    } else {
        drawLightsString(progress, overtime, pulse)
    }
}

private fun DrawScope.drawLightsString(progress: Float, overtime: Boolean, pulse: Float) {
    val width = size.width
    val top = 8.dp.toPx()
    val capHeight = 4.dp.toPx()
    val bulbHalfWidth = 5.5.dp.toPx()
    val bulbHalfHeight = 8.dp.toPx()
    // The string sags as far as the reading allows and no further, so the lowest
    // bulb never hangs behind the digits when the font is large.
    val room = size.height / 2f - CentredReadingHalfHeight.toPx() - top -
        capHeight - bulbHalfHeight * 2f - 5.dp.toPx()
    val sag = room.coerceIn(6.dp.toPx(), 26.dp.toPx())
    val startX = width * .02f
    val endX = width * .98f

    val wire = Path().apply {
        moveTo(startX, top)
        quadraticTo(width / 2f, top + sag * 2f, endX, top)
    }
    drawPath(wire, SeasonalDarkWire, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))

    val lit = floor(progress.coerceIn(0f, 1f) * BULB_COUNT).toInt()
    repeat(BULB_COUNT) { index ->
        val t = .075f + index * (.85f / (BULB_COUNT - 1))
        val x = startX + (endX - startX) * t
        // A quadratic's height at t, for a control point twice the sag below the ends.
        val wireY = top + 4f * sag * t * (1f - t)
        drawRoundRect(
            color = SeasonalDarkWire,
            topLeft = Offset(x - 3.dp.toPx(), wireY),
            size = Size(6.dp.toPx(), capHeight),
            cornerRadius = GeometryCornerRadius(1.dp.toPx()),
        )
        val center = Offset(x, wireY + capHeight + bulbHalfHeight)
        val bulbTopLeft = Offset(center.x - bulbHalfWidth, center.y - bulbHalfHeight)
        val bulbSize = Size(bulbHalfWidth * 2f, bulbHalfHeight * 2f)
        if (index < lit) {
            val color = BulbColors[index % BulbColors.size]
            val twinkle = if (overtime) .5f + .5f * sin((pulse + index * .37f) * TWO_PI) else 0f
            drawCircle(color.copy(alpha = .22f + twinkle * .2f), 13.dp.toPx(), center)
            drawOval(color.copy(alpha = if (overtime) .8f + twinkle * .2f else 1f), bulbTopLeft, bulbSize)
            drawCircle(
                HolidaySnow.copy(alpha = .35f),
                1.5.dp.toPx(),
                Offset(center.x - 2.dp.toPx(), center.y - 3.dp.toPx()),
            )
        } else {
            drawOval(SeasonalDarkWire, bulbTopLeft, bulbSize, style = Stroke(1.4.dp.toPx()))
        }
    }
}

// ── Evergreen ─────────────────────────────────────────────────────────────────

/**
 * Where the dashboard hangs the reading on the Evergreen face: low in the box,
 * under the tree. Shared with the drawing, which sizes the tree to whatever the
 * reading leaves above it.
 */
internal const val EVERGREEN_READING_BIAS = .86f

/**
 * Evergreen's caption.
 *
 * The tree keeps the day's ornaments between shifts, so "clocked out" does not mean
 * "bare": the first render showed BARE BRANCHES printed over a tree with five
 * ornaments on it. The caption follows the picture — bare only until the first
 * ornament is hung, which is one worked hour, exactly as the drawing counts them.
 */
@androidx.annotation.StringRes
internal fun evergreenCaption(running: Boolean, daySeconds: Long): Int = when {
    running -> com.elmtrackr.app.R.string.dashboard_clock_decorating
    daySeconds >= SECONDS_PER_ORNAMENT -> com.elmtrackr.app.R.string.dashboard_clock_decorated_so_far
    else -> com.elmtrackr.app.R.string.dashboard_clock_bare_branches
}

/** One ornament an hour. */
private const val SECONDS_PER_ORNAMENT = 3600L

/** The reading's full line height on this face (`displaySmall`), in `sp` for the same reason as above. */
private val EvergreenReadingHeight = 44.sp

/** An ornament's place on the tree, in the tree's own 170×204 design space. */
private class Ornament(val x: Float, val y: Float, val color: Color)

/** Hung in this order, one an hour. Spread over the tiers so the tree fills in evenly. */
private val Ornaments = listOf(
    Ornament(80f, 58f, SeasonalCranberry),
    Ornament(100f, 94f, SeasonalGold),
    Ornament(66f, 108f, AuroraIndigo),
    Ornament(116f, 146f, SeasonalCranberry),
    Ornament(52f, 160f, SeasonalGold),
    Ornament(92f, 128f, AuroraIndigo),
    Ornament(72f, 78f, SeasonalGold),
    Ornament(134f, 166f, SeasonalCranberry),
)

/**
 * Evergreen face: a tree decorated through the day. One ornament an hour, read
 * from the whole-day `growthHours` Sprout and the Evolution creatures use, so the
 * tree keeps what it has earned between shifts. The places still to fill show as
 * faint rings.
 *
 * The star is a dashed outline until [starEarned] — the day's target, or eight
 * hours when no target is set — and solid gold from then on. Nothing changes
 * after the star: overtime is the card's peach accent, as on every face, and the
 * tree is already finished.
 *
 * Drawn in a 170×204 design space and scaled to the room the reading leaves, so
 * a larger font makes a smaller tree rather than a tree behind the digits.
 */
internal fun DrawScope.drawEvergreenFace(growthHours: Float, starEarned: Boolean) {
    val top = 2.dp.toPx()
    val readingTop = (size.height - EvergreenReadingHeight.toPx()) * (1f + EVERGREEN_READING_BIAS) / 2f
    val available = readingTop - top - 4.dp.toPx()
    if (available <= 0f) return
    val unit = available / TREE_DESIGN_HEIGHT
    val hung = floor(growthHours).toInt().coerceIn(0, Ornaments.size)

    withTransform({
        translate(left = size.width / 2f - TREE_DESIGN_WIDTH / 2f * unit, top = top)
        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero)
    }) {
        val tree = Path().apply {
            moveTo(85f, 18f)
            lineTo(128f, 78f); lineTo(110f, 78f)
            lineTo(146f, 136f); lineTo(118f, 136f)
            lineTo(158f, 178f); lineTo(12f, 178f)
            lineTo(52f, 136f); lineTo(24f, 136f)
            lineTo(60f, 78f); lineTo(42f, 78f)
            close()
        }
        drawRect(EvergreenTrunk, topLeft = Offset(76f, 178f), size = Size(18f, 22f))
        drawPath(tree, SeasonalPine)

        Ornaments.forEachIndexed { index, ornament ->
            val at = Offset(ornament.x, ornament.y)
            if (index < hung) {
                drawCircle(ornament.color, 6.5f, at)
                drawCircle(HolidaySnow.copy(alpha = .45f), 1.6f, Offset(at.x - 2.1f, at.y - 2.1f))
            } else {
                drawCircle(HolidaySnow.copy(alpha = .55f), 6f, at, style = Stroke(1.6f))
            }
        }

        val star = Path().apply {
            moveTo(85f, 0f)
            lineTo(89.5f, 10.5f); lineTo(101f, 11.5f); lineTo(92f, 19f); lineTo(95f, 30f)
            lineTo(85f, 24f); lineTo(75f, 30f); lineTo(78f, 19f); lineTo(69f, 11.5f); lineTo(80.5f, 10.5f)
            close()
        }
        if (starEarned) {
            drawPath(star, SeasonalGold)
            drawPath(star, SeasonalGoldDeep, style = Stroke(1.6f, join = StrokeJoin.Round))
        } else {
            drawPath(
                star,
                SeasonalGoldDeep,
                style = Stroke(
                    width = 2f,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                ),
            )
        }
    }
}

// ── Ribbon ────────────────────────────────────────────────────────────────────

/**
 * The largest reading that fits inside Ribbon's ring, eight tabular characters
 * across. In dp, because the ring is: see `ribbonReadingStyle` on the dashboard.
 */
internal val RibbonReadingMaxSize = 28.dp

/**
 * Ribbon face: Classic's progress ring, dressed for December. A cranberry ribbon
 * winds round the reading with the running-gated progress, as Classic's ring
 * does, and the bow at the top is a dashed outline until the ring closes at the
 * target, where it ties.
 *
 * Overtime grows a second, gold ring outside the first over the two-hour
 * extension — the same reading of `overtimeExtension` Classic's outer ring makes.
 *
 * The ring is as large as the box allows, and the dashboard sets this face's
 * reading one size down from the other faces', so the digits sit inside the
 * ribbon rather than across it.
 */
internal fun DrawScope.drawRibbonFace(
    progress: Float,
    overtime: Boolean,
    overtimeProgress: Float,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = 70.dp.toPx()
    val band = 10.dp.toPx()
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    val sweep = progress.coerceIn(0f, 1f) * 360f

    drawCircle(SeasonalCranberry.copy(alpha = .16f), radius, center, style = Stroke(band))
    if (sweep > 0f) {
        drawArc(SeasonalCranberry, -90f, sweep, false, topLeft, arcSize, style = Stroke(band, cap = StrokeCap.Round))
        // The sheen down the middle of the ribbon, which is what makes it satin
        // rather than a red progress bar.
        drawArc(
            HolidaySnow.copy(alpha = .45f),
            -90f,
            sweep,
            false,
            topLeft,
            arcSize,
            style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    if (overtime && overtimeProgress > 0f) {
        val outer = 81.dp.toPx()
        drawArc(
            color = SeasonalGold,
            startAngle = -90f,
            sweepAngle = overtimeProgress.coerceIn(0f, 1f) * 360f,
            useCenter = false,
            topLeft = Offset(center.x - outer, center.y - outer),
            size = Size(outer * 2f, outer * 2f),
            style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    drawRibbonBow(at = Offset(center.x, center.y - radius), tied = progress >= 1f)
}

private fun DrawScope.drawRibbonBow(at: Offset, tied: Boolean) {
    val unit = .85.dp.toPx()
    fun loop(direction: Float): Path = Path().apply {
        moveTo(0f, 0f)
        cubicTo(direction * 8f * unit, -12f * unit, direction * 26f * unit, -12f * unit, direction * 24f * unit, -2f * unit)
        cubicTo(direction * 22f * unit, 6f * unit, direction * 8f * unit, 4f * unit, 0f, 0f)
        close()
    }
    translate(left = at.x, top = at.y) {
        val loops = listOf(loop(-1f), loop(1f))
        if (tied) {
            // The tails first, so the knot sits over where they leave it.
            listOf(-1f, 1f).forEach { direction ->
                drawLine(
                    SeasonalCranberry,
                    Offset.Zero,
                    Offset(direction * 8f * unit, 13f * unit),
                    4.dp.toPx(),
                    StrokeCap.Round,
                )
            }
            loops.forEach { path ->
                drawPath(path, SeasonalCranberry)
                drawPath(path, SeasonalCranberryInk, style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round))
            }
            drawCircle(SeasonalCranberryInk, 3.4.dp.toPx(), Offset.Zero)
        } else {
            val dashed = Stroke(
                width = 1.6.dp.toPx(),
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            )
            loops.forEach { path -> drawPath(path, SeasonalGoldDeep, style = dashed) }
        }
    }
}

private const val TWO_PI = (2.0 * PI).toFloat()

/** Vertical distance between a column's flakes, in dp, and how far they fall per pulse. */
private const val FLAKE_SPACING = 64f

private const val BULB_COUNT = 8

private const val TREE_DESIGN_WIDTH = 170f
private const val TREE_DESIGN_HEIGHT = 204f
