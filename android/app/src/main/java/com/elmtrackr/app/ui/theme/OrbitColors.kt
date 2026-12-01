package com.elmtrackr.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The palette of ElmTrackr Orbit, the year in review.
 *
 * Orbit is dark in both themes: it is a full-screen story the user chose to open,
 * and its cards are designed as one sequence, so they do not follow the app's
 * light/dark setting. The base and the inks are the dark scheme's own
 * ([AuroraDarkBg], [AuroraDarkInk], [AuroraDarkInk2]); what is added here is the
 * soft colour behind each card and the handful of tones the charts need.
 *
 * Every text colour is held to 4.5:1 against the *lightest* thing it can sit on —
 * a card's glow at full strength, not the base — by `OrbitColorsContrastTest`.
 */

/** The page every card is drawn on. */
val OrbitBackground = AuroraDarkBg

/** Headlines and figures. */
val OrbitInk = AuroraDarkInk

/** Sub-lines, axis labels, the header. */
val OrbitInkSoft = AuroraDarkInk2

/** The small-capitals label above a headline, and chart highlights, in the cool cards. */
val OrbitAquaInk = Color(0xFF8DEAF2)

/** The same, in the warm cards. */
val OrbitPeachInk = AuroraDarkOvertimeInk

/** A raised panel on the page: a footer note, a toggle row, a secondary button. */
val OrbitPanel = Color(0x1AFFFFFF) // white at 10 %

/** The close button's disc and the unfilled part of the progress bar. */
val OrbitTrack = Color(0x33FFFFFF) // white at 20 %

/** The filled part of the progress bar. */
val OrbitProgress = Color(0xFFFFFFFF)

// ── Charts ────────────────────────────────────────────────────────────────────

/** An hour of the week nobody worked. */
val OrbitHeatEmpty = Color(0x12FFFFFF) // white at 7 %

/** The heatmap's hue. Its five levels are this colour at rising strength. */
val OrbitHeat = AuroraAqua

/** Strength of [OrbitHeat] for levels 1 to 5. */
val OrbitHeatLevelAlphas: List<Float> = listOf(0.22f, 0.40f, 0.60f, 0.80f, 1.00f)

/** A month's bar, and a day chip, that is not the one being pointed at. */
val OrbitBarQuiet = Color(0x38FFFFFF) // white at 22 %

/** The bar and the chips the card is about. Carries [OrbitOnHighlight]. */
val OrbitHighlight = AuroraPeach

/** Text on [OrbitHighlight]. */
val OrbitOnHighlight = AuroraNavy

/**
 * A rung of the pay ladder above the base rate that is not the one being pointed at.
 *
 * A colour of its own, so those rungs are told from the base rate's quiet bar below
 * them as well as from the highlighted one. Light, like every mark on these pages: a
 * mid violet nearer the brand's would sink into the plum glow behind it.
 */
val OrbitRung = AuroraDarkWeekendInk

// ── Card glows ────────────────────────────────────────────────────────────────

/**
 * The three soft lights behind one card.
 *
 * Painted as radial fades over [OrbitBackground], each at [OrbitGlow.MAX_ALPHA] in
 * its centre. The colours are deep on purpose: a glow is the lightest thing text can
 * end up over, so each is dark enough to hold white, the soft ink and both accent
 * inks at full strength.
 */
@Immutable
data class OrbitGlow(val start: Color, val end: Color, val low: Color) {
    val colors: List<Color> get() = listOf(start, end, low)

    companion object {
        const val MAX_ALPHA = 0.60f
    }
}

private val OrbitIndigo = Color(0xFF3A2F9E)
private val OrbitPlum = Color(0xFF53379A)
private val OrbitTeal = Color(0xFF0F5F6B)
private val OrbitEmber = Color(0xFF6B3B33)

/** Cool: the opening card and the work clock. */
val OrbitGlowCool = OrbitGlow(start = OrbitPlum, end = OrbitTeal, low = OrbitIndigo)

/** Cool, turned the other way, so two cool cards in a row are not the same picture. */
val OrbitGlowCoolAlt = OrbitGlow(start = OrbitIndigo, end = OrbitPlum, low = OrbitTeal)

/** Warm: streaks, and the persona. */
val OrbitGlowWarm = OrbitGlow(start = OrbitPlum, end = OrbitEmber, low = OrbitIndigo)

/** Warm, turned the other way: top tasks and time off, which sit beside other warm cards. */
val OrbitGlowWarmAlt = OrbitGlow(start = OrbitEmber, end = OrbitIndigo, low = OrbitPlum)

/** Every glow, for the contrast test. */
val OrbitGlows: List<OrbitGlow> = listOf(OrbitGlowCool, OrbitGlowCoolAlt, OrbitGlowWarm, OrbitGlowWarmAlt)

// ── Entry points ──────────────────────────────────────────────────────────────

/**
 * The sweep behind the dashboard's "your year is ready" card and the Reports
 * archive's lead card, from the top start corner to the bottom end.
 *
 * Both stops hold white text at 4.5:1 or better, and 90 % white too (the cards'
 * second lines); `OrbitColorsContrastTest` checks it.
 */
val OrbitPromoStops: List<Color> = listOf(AuroraVioletInk, AuroraIndigoDeep)

/**
 * The warm light in those cards' bottom end corner, painted over the sweep's second
 * stop and never above [OrbitPromoGlowAlpha].
 *
 * At full strength peach cannot hold white, and a card's text is not confined to one
 * corner: at the largest font size, or in a longer language, a line can reach it.
 * So the light is capped at a strength at which white, and the 90 % white of a
 * second line, still clear 4.5:1 over it.
 */
val OrbitPromoGlow = AuroraPeach
const val OrbitPromoGlowAlpha = 0.35f

/** Titles and the play glyph on the promo sweep. */
val OrbitPromoInk = AuroraWhite

/** Second lines on the promo sweep: white at 90 %. */
val OrbitPromoInkSoft = Color(0xE6FFFFFF)

/** A chip on the promo sweep — "New", a persona's name — under [OrbitPromoInk]: white at 15 %. */
val OrbitPromoChip = Color(0x26FFFFFF)

/** The clock drawn faintly into the large card: white at 30 %. Decoration only. */
val OrbitPromoWatermark = Color(0x4DFFFFFF)

/** The white button on the promo sweep, and the text on it. */
val OrbitPromoButtonFill = AuroraWhite
val OrbitPromoButtonInk = AuroraNavy

// ── Share image ───────────────────────────────────────────────────────────────

/** The share card's body, and the text on it. Light, like a printed ticket. */
val OrbitShareSurface = AuroraLavender
val OrbitShareInk = AuroraNavy
val OrbitShareInkSoft = AuroraInk2
val OrbitShareBrand = AuroraIndigoDeep

/** The share card's header band, under white text. */
val OrbitShareBandStops: List<Color> = listOf(AuroraVioletInk, AuroraIndigoDeep)
