package com.elmtrackr.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The December palette: seasonal touches on the dashboard and the Holiday clock
 * face pack.
 *
 * These sit beside Aurora rather than inside it. Nothing here replaces a brand or
 * data colour — regular, overtime and weekend keep their Aurora colours in every
 * season — so the tokens are only ever reached for by seasonal drawing code.
 *
 * As with the semantic roles, each hue is split by job. The mid-tones are
 * **graphic only**: [SeasonalCranberry] is 4.6:1 on white and [SeasonalGold]
 * 1.8:1, so neither may carry text. Anything the user reads uses an `Ink`, and a
 * fill that sits under white text is one of [SeasonalPine], [SeasonalCranberryInk]
 * or [SeasonalNightTop]. `SeasonalColorsContrastTest` holds those pairs to AA.
 */

// ── Pine ──────────────────────────────────────────────────────────────────────
/** Leaves, the tree, and button fills under white text (6.4:1). */
val SeasonalPine = Color(0xFF1E6B52)
/** Second leaf and highlights. Graphic only. */
val SeasonalPineLight = Color(0xFF2A8566)
/** Text and badges on light surfaces, and the end of the seasonal Total sweep. */
val SeasonalPineInk = Color(0xFF17583F)
/** Badge background behind [SeasonalPineInk]. */
val SeasonalPineContainer = Color(0xFFE3F3EC)
/** The Evergreen face's plate: a paler step of the same container. */
val SeasonalEvergreenPlate = Color(0xFFEEF6F2)

val SeasonalDarkPine = Color(0xFF3FA37E)
val SeasonalDarkPineLight = Color(0xFF56B892)

// ── Cranberry ─────────────────────────────────────────────────────────────────
/** Berries, bulbs and the Ribbon ring. Graphic only — use the ink for text. */
val SeasonalCranberry = Color(0xFFD0405A)
/** The Ribbon face's button fill and time text. */
val SeasonalCranberryInk = Color(0xFFA3283F)
/** The Ribbon face's plate. */
val SeasonalCranberryContainer = Color(0xFFFBEDEF)

val SeasonalDarkCranberry = Color(0xFFF0607A)

// ── Gold ──────────────────────────────────────────────────────────────────────
/** Bulbs and ornaments. Graphic only. */
val SeasonalGold = Color(0xFFE9B949)
/** The dashed outline of a star or bow that has not been earned yet. Graphic only. */
val SeasonalGoldDeep = Color(0xFFC9A13A)

val SeasonalDarkGold = Color(0xFFF2C55C)

// ── Night ─────────────────────────────────────────────────────────────────────
/** Top of the Snowfall plate, and that face's button fill under white text. */
val SeasonalNightTop = Color(0xFF1B2A4A)
val SeasonalNightBottom = Color(0xFF2C3F66)
/** Secondary text on the Snowfall plate: 10.5:1 at the top, 7.7:1 at the bottom. */
val SeasonalNightInk = Color(0xFFD6DEEF)

/** The Snowfall plate. The same in both themes — it is a night sky either way. */
val SeasonalNightGradient: Brush
    get() = Brush.verticalGradient(listOf(SeasonalNightTop, SeasonalNightBottom))

// ── Wire ──────────────────────────────────────────────────────────────────────
/** The string of lights' wire and unlit bulbs. Graphic only. */
val SeasonalWire = Color(0x59615C8A) // AuroraInk2 at 35 %
val SeasonalDarkWire = Color(0xFF5A6683)

/**
 * The seasonal hues that change with the theme, resolved once per composition.
 *
 * The inks, containers and the night plate are deliberately absent: they are
 * drawn on a surface the season brings with it (a face plate, a badge), so they
 * do not follow the app theme.
 */
@Immutable
data class SeasonalPalette(
    val pine: Color,
    val pineLight: Color,
    val cranberry: Color,
    val gold: Color,
    val wire: Color,
)

val LightSeasonalPalette = SeasonalPalette(
    pine = SeasonalPine,
    pineLight = SeasonalPineLight,
    cranberry = SeasonalCranberry,
    gold = SeasonalGold,
    wire = SeasonalWire,
)

val DarkSeasonalPalette = SeasonalPalette(
    pine = SeasonalDarkPine,
    pineLight = SeasonalDarkPineLight,
    cranberry = SeasonalDarkCranberry,
    gold = SeasonalDarkGold,
    wire = SeasonalDarkWire,
)

@Composable
fun seasonalPalette(): SeasonalPalette =
    if (isAuroraDarkTheme()) DarkSeasonalPalette else LightSeasonalPalette
