package com.elmtrackr.app.ui.whatsnew

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the activity and the dashboard tell each other about the "What's new"
 * sequence, and the two small rules for moving between its cards.
 */
class WhatsNewSessionTest {

    private val session = WhatsNewSession()

    @Test
    fun `nothing is set to begin with`() {
        assertFalse(session.launchedForAction.value)
        assertFalse(session.dialogVisible.value)
    }

    @Test
    fun `an action launch is held until the dashboard takes it`() {
        session.onLaunch(forAction = true, fresh = true)
        assertTrue(session.launchedForAction.value)

        session.consumeLaunchedForAction()
        assertFalse(session.launchedForAction.value)
    }

    /** This object outlives the activity; an unread flag must not leak into the next launch. */
    @Test
    fun `a fresh ordinary launch clears what an earlier activity left unread`() {
        session.onLaunch(forAction = true, fresh = true)

        session.onLaunch(forAction = false, fresh = true)

        assertFalse(session.launchedForAction.value)
    }

    @Test
    fun `an ordinary intent reaching a running activity does not end an action under way`() {
        session.onLaunch(forAction = true, fresh = true)

        session.onLaunch(forAction = false, fresh = false)

        assertTrue(session.launchedForAction.value)
    }

    @Test
    fun `an action that reaches a running activity counts`() {
        session.onLaunch(forAction = false, fresh = true)

        session.onLaunch(forAction = true, fresh = false)

        assertTrue(session.launchedForAction.value)
    }

    @Test
    fun `each time the app leaves the foreground is a new visit`() {
        val before = session.visit.value

        session.onBackgrounded()
        session.onBackgrounded()

        assertEquals(before + 2, session.visit.value)
        // Leaving does not touch a hand-over nobody has read yet.
        session.onLaunch(forAction = true, fresh = false)
        session.onBackgrounded()
        assertTrue(session.launchedForAction.value)
    }

    @Test
    fun `the dialog's visibility is whatever it was last told`() {
        session.setDialogVisible(true)
        assertTrue(session.dialogVisible.value)
        session.setDialogVisible(false)
        assertFalse(session.dialogVisible.value)
    }

    // ── Moving between cards ──────────────────────────────────────────────────

    @Test
    fun `forward goes to the next card, and off the last one finishes`() {
        assertEquals(1, whatsNewCardAfter(index = 0, count = 3))
        assertEquals(2, whatsNewCardAfter(index = 1, count = 3))
        assertNull("the last card's button finishes", whatsNewCardAfter(index = 2, count = 3))
        assertNull("a one-card sequence finishes at once", whatsNewCardAfter(index = 0, count = 1))
    }

    @Test
    fun `Back goes to the previous card, and on the first one closes`() {
        assertEquals(1, whatsNewCardBefore(2))
        assertEquals(0, whatsNewCardBefore(1))
        assertNull("Back on the first card closes the sequence", whatsNewCardBefore(0))
    }
}
