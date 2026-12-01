package com.elmtrackr.app.domain.whatsnew

import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.HOLIDAY_PACK
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.ORBIT
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard.SEASONAL_THEME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The "What's new" sequence: who sees it, when, and which of its cards.
 *
 * Table-driven on purpose. The four rules are short, and what goes wrong with rules
 * like these is the combination nobody wrote down — so every input is varied, on
 * its own and against the others.
 */
class WhatsNewReleaseTest {

    /** An existing user, in December, with nothing in the way and everything to see. */
    private fun inputs(
        seenRelease: String? = null,
        onboardingCompleted: Boolean = true,
        shiftRunning: Boolean = false,
        launchedForAction: Boolean = false,
        otherDialogVisible: Boolean = false,
        seasonInProgress: Boolean = true,
        seasonalTouchesEnabled: Boolean = true,
        holidayPackInstalled: Boolean = false,
        orbitAvailable: Boolean = true,
    ) = WhatsNewInputs(
        seenRelease = seenRelease,
        onboardingCompleted = onboardingCompleted,
        shiftRunning = shiftRunning,
        launchedForAction = launchedForAction,
        otherDialogVisible = otherDialogVisible,
        seasonInProgress = seasonInProgress,
        seasonalTouchesEnabled = seasonalTouchesEnabled,
        holidayPackInstalled = holidayPackInstalled,
        orbitAvailable = orbitAvailable,
    )

    private val allThree = listOf(SEASONAL_THEME, HOLIDAY_PACK, ORBIT)

    @Test
    fun `the release id is the December 2026 one`() {
        assertEquals("2026-12", WHATS_NEW_RELEASE)
    }

    @Test
    fun `an existing user with nothing in the way sees all three cards, in order`() {
        assertEquals(allThree, resolveWhatsNew(inputs()))
        assertFalse(shouldRetireSilently(inputs()))
    }

    // ── Rule 1: seen, or not yet a user ───────────────────────────────────────

    @Test
    fun `once seen it is never shown again, and there is nothing left to record`() {
        val seen = inputs(seenRelease = WHATS_NEW_RELEASE)
        assertTrue(resolveWhatsNew(seen).isEmpty())
        assertFalse(shouldRetireSilently(seen))
    }

    /** Device-local and tolerant: a value this version does not recognise is "not this release". */
    @Test
    fun `anything stored that is not this release counts as not seen`() {
        for (stored in listOf(null, "", "   ", "2025-12", "2026-11", "2026-12 ", " 2026-12", "2026-12-01", "true", "garbage")) {
            assertEquals("for '$stored'", allThree, resolveWhatsNew(inputs(seenRelease = stored)))
        }
    }

    /** Decision D6: onboarding is the introduction; completing it records the release. */
    @Test
    fun `someone who has not finished onboarding sees nothing, and nothing is recorded for them`() {
        val newUser = inputs(onboardingCompleted = false)
        assertTrue(resolveWhatsNew(newUser).isEmpty())
        assertFalse(shouldRetireSilently(newUser))

        // Not even when no card would apply: recording is onboarding's to do.
        val nothingApplies = newUser.copy(seasonInProgress = false, holidayPackInstalled = true, orbitAvailable = false)
        assertFalse(shouldRetireSilently(nothingApplies))
    }

    // ── Rule 2: not now ───────────────────────────────────────────────────────

    @Test
    fun `it waits while a shift runs, after an action launch and behind another dialog`() {
        val waiting = mapOf(
            "a shift is running" to inputs(shiftRunning = true),
            "the app was opened for an action" to inputs(launchedForAction = true),
            "the Paid Projects wizard is up" to inputs(otherDialogVisible = true),
            "all three at once" to inputs(shiftRunning = true, launchedForAction = true, otherDialogVisible = true),
        )
        for ((why, given) in waiting) {
            assertTrue(why, resolveWhatsNew(given).isEmpty())
            assertFalse("$why: waiting is not seeing", shouldRetireSilently(given))
        }
    }

    @Test
    fun `when what it waited for is over, the same cards are due`() {
        val deferred = inputs(shiftRunning = true, launchedForAction = true, otherDialogVisible = true)
        val released = deferred.copy(shiftRunning = false, launchedForAction = false, otherDialogVisible = false)
        assertEquals(allThree, resolveWhatsNew(released))
    }

    /** What applies is decided when the sequence could be shown, not while it waits. */
    @Test
    fun `a waiting sequence with no applicable card is not retired while it waits`() {
        val nothingApplies = inputs(seasonInProgress = false, holidayPackInstalled = true, orbitAvailable = false)
        assertTrue(shouldRetireSilently(nothingApplies))
        assertFalse(shouldRetireSilently(nothingApplies.copy(shiftRunning = true)))
        assertFalse(shouldRetireSilently(nothingApplies.copy(launchedForAction = true)))
        assertFalse(shouldRetireSilently(nothingApplies.copy(otherDialogVisible = true)))
    }

    // ── Rule 3: each card's own condition ─────────────────────────────────────

    /** All eight combinations of the three cards. */
    @Test
    fun `each card is shown exactly when its own condition holds`() {
        for (theme in listOf(true, false)) {
            for (pack in listOf(true, false)) {
                for (orbit in listOf(true, false)) {
                    val given = inputs(
                        seasonInProgress = theme,
                        holidayPackInstalled = !pack,
                        orbitAvailable = orbit,
                    )
                    val expected = buildList {
                        if (theme) add(SEASONAL_THEME)
                        if (pack) add(HOLIDAY_PACK)
                        if (orbit) add(ORBIT)
                    }
                    assertEquals("theme=$theme pack=$pack orbit=$orbit", expected, resolveWhatsNew(given))
                    assertEquals(
                        "theme=$theme pack=$pack orbit=$orbit",
                        expected.isEmpty(),
                        shouldRetireSilently(given),
                    )
                }
            }
        }
    }

    @Test
    fun `the seasonal card needs the season and the user's switch, both`() {
        val cases = mapOf(
            (true to true) to true,
            (true to false) to false, // switched off, perhaps on another device's advice
            (false to true) to false, // January, or the look is off in the build
            (false to false) to false,
        )
        for ((given, shown) in cases) {
            val (season, touches) = given
            val cards = resolveWhatsNew(inputs(seasonInProgress = season, seasonalTouchesEnabled = touches))
            assertEquals("season=$season touches=$touches", shown, SEASONAL_THEME in cards)
            // The other two are not its business.
            assertEquals(listOf(HOLIDAY_PACK, ORBIT), cards - SEASONAL_THEME)
        }
    }

    @Test
    fun `a user not eligible for Orbit gets the two-card sequence`() {
        assertEquals(listOf(SEASONAL_THEME, HOLIDAY_PACK), resolveWhatsNew(inputs(orbitAvailable = false)))
    }

    @Test
    fun `a release that slipped into January drops the seasonal card and keeps the rest`() {
        assertEquals(listOf(HOLIDAY_PACK, ORBIT), resolveWhatsNew(inputs(seasonInProgress = false)))
    }

    @Test
    fun `a one-card sequence is still a sequence`() {
        assertEquals(
            listOf(ORBIT),
            resolveWhatsNew(inputs(seasonInProgress = false, holidayPackInstalled = true)),
        )
        assertEquals(
            listOf(SEASONAL_THEME),
            resolveWhatsNew(inputs(holidayPackInstalled = true, orbitAvailable = false)),
        )
    }

    // ── Rule 4: nothing to say ────────────────────────────────────────────────

    @Test
    fun `with no card to show the release is retired without showing anything`() {
        val nothingApplies = inputs(seasonInProgress = false, holidayPackInstalled = true, orbitAvailable = false)
        assertTrue(resolveWhatsNew(nothingApplies).isEmpty())
        assertTrue(shouldRetireSilently(nothingApplies))

        // The touches switched off has the same effect as the season being over.
        val touchesOff = inputs(seasonalTouchesEnabled = false, holidayPackInstalled = true, orbitAvailable = false)
        assertTrue(shouldRetireSilently(touchesOff))
    }

    @Test
    fun `showing and retiring silently never both hold`() {
        for (bits in 0 until 256) {
            fun bit(n: Int) = bits shr n and 1 == 1
            val given = inputs(
                seenRelease = if (bit(0)) WHATS_NEW_RELEASE else null,
                onboardingCompleted = bit(1),
                shiftRunning = bit(2),
                launchedForAction = bit(3),
                otherDialogVisible = bit(4),
                seasonInProgress = bit(5),
                holidayPackInstalled = bit(6),
                orbitAvailable = bit(7),
            )
            assertFalse(
                "for $given",
                resolveWhatsNew(given).isNotEmpty() && shouldRetireSilently(given),
            )
        }
    }

    // ── What counts as a launch for an action ─────────────────────────────────

    private val main = "android.intent.action.MAIN"
    private val view = "android.intent.action.VIEW"

    @Test
    fun `a tap on the launcher icon is the one ordinary launch`() {
        assertFalse(isLaunchForAction(action = main, hasLauncherCategory = true, hasData = false, fromHistory = false))
    }

    @Test
    fun `shortcuts, widgets, notifications and links are launches for an action`() {
        val actions = mapOf(
            "the New shift shortcut" to Triple(view, false, false),
            "a widget or a notification, which name the activity and nothing else" to Triple(null, false, false),
            "a deep link" to Triple(view, false, true),
            "the Orbit shortcut and the Orbit notification" to Triple(view, false, true),
            "MAIN without the launcher category" to Triple(main, false, false),
            "a launcher intent that somehow carries a link" to Triple(main, true, true),
        )
        for ((what, shape) in actions) {
            val (action, launcher, data) = shape
            assertTrue(what, isLaunchForAction(action, launcher, data, fromHistory = false))
        }
    }

    /** Recents re-delivers the intent that first started the task; that is not the action again. */
    @Test
    fun `coming back from the recents list is an ordinary return, whatever started the task`() {
        assertFalse(isLaunchForAction(view, hasLauncherCategory = false, hasData = true, fromHistory = true))
        assertFalse(isLaunchForAction(null, hasLauncherCategory = false, hasData = false, fromHistory = true))
        assertFalse(isLaunchForAction(main, hasLauncherCategory = true, hasData = false, fromHistory = true))
    }
}
