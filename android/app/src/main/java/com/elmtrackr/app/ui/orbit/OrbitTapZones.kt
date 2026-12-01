package com.elmtrackr.app.ui.orbit

/** What a tap on a card asks for. */
internal enum class OrbitTapAction { PREVIOUS, NEXT }

/**
 * Which way a tap moves, from where on the screen it landed.
 *
 * The leading 30% goes back and the rest goes on, "leading" being the side reading
 * starts from: the left in English and Russian, the right in Hebrew and Arabic. So
 * the forward zone is always under the thumb that just finished a line, and the two
 * zones swap sides together with the text.
 *
 * A pure function of numbers, so that rule is a test and not something to check by
 * tapping a phone set to Hebrew.
 *
 * @param x where the tap landed, in the same unit as [width], from the left edge.
 */
internal fun orbitTapAction(x: Float, width: Float, rtl: Boolean): OrbitTapAction {
    if (width <= 0f) return OrbitTapAction.NEXT
    // Distance from the leading edge, as a share of the width.
    val fromLeading = (if (rtl) width - x else x) / width
    return if (fromLeading < ORBIT_PREVIOUS_ZONE) OrbitTapAction.PREVIOUS else OrbitTapAction.NEXT
}

/** The share of the width, from the leading edge, that goes back a card. */
internal const val ORBIT_PREVIOUS_ZONE = 0.30f
