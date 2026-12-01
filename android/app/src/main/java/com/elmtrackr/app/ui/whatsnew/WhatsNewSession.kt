package com.elmtrackr.app.ui.whatsnew

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the "What's new" sequence and the activity have to tell each other. Held for
 * the life of the process and never stored.
 *
 * Three facts, two from the activity to the dashboard and one the other way:
 *
 * - **[launchedForAction]**: the activity sees the launch intent; the dashboard
 *   decides whether to show the sequence, and must not when the app was opened to
 *   do something.
 * - **[visit]**: the activity knows when the app leaves the foreground, which is
 *   when that "something" is over.
 * - **[dialogVisible]**: the activity hosts the in-app update prompt and has to hold
 *   it back while the sequence is up.
 */
@Singleton
class WhatsNewSession @Inject constructor() {

    private val _launchedForAction = MutableStateFlow(false)

    /**
     * True from an action launch until the dashboard has taken note of it.
     *
     * A hand-over, not a state: the dashboard's view model reads it, keeps its own
     * copy, and calls [consumeLaunchedForAction]. It has to be cleared here because
     * this object outlives the activity — left set, one launch from a shortcut would
     * keep the sequence away from every later launch in the same process. It has to
     * be kept there because the user is still doing what they came to do long after
     * the dashboard first composed.
     */
    val launchedForAction: StateFlow<Boolean> = _launchedForAction.asStateFlow()

    private val _visit = MutableStateFlow(0)

    /**
     * Counts the times the app has left the foreground. A change means the visit an
     * action launch began is over, and the dashboard may let its copy of
     * [launchedForAction] go: coming back without a new action is the "next ordinary
     * launch" the sequence was waiting for.
     *
     * Needed because that next launch is usually not a new activity. Since Android
     * 12, Back on the main screen only sends the task to the background; tapping the
     * icon afterwards resumes the same activity, with the same view model, and no
     * intent to say so.
     */
    val visit: StateFlow<Int> = _visit.asStateFlow()

    private val _dialogVisible = MutableStateFlow(false)

    /** Whether the sequence is on screen right now. */
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    /**
     * A launch intent arrived: the one that started the activity, or one delivered
     * to it while it was running.
     *
     * @param fresh the intent started a new activity, as opposed to reaching one
     *   that was already there. A fresh ordinary launch clears whatever an earlier
     *   activity left behind unread; an ordinary intent reaching a running activity
     *   is not evidence that an action already under way is over, and changes
     *   nothing.
     */
    fun onLaunch(forAction: Boolean, fresh: Boolean) {
        if (forAction) {
            _launchedForAction.value = true
        } else if (fresh) {
            _launchedForAction.value = false
        }
    }

    /** The dashboard has read [launchedForAction] and keeps its own copy from here. */
    fun consumeLaunchedForAction() {
        _launchedForAction.value = false
    }

    /** The app left the foreground. See [visit]. */
    fun onBackgrounded() {
        _visit.value++
    }

    fun setDialogVisible(visible: Boolean) {
        _dialogVisible.value = visible
    }
}
