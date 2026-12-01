package com.elmtrackr.app.domain.whatsnew

/**
 * The release the "What's new" sequence is about.
 *
 * Stored, device-locally, as the last release whose sequence this device has seen.
 * A text id rather than a version code on purpose: the next sequence is for the next
 * release that has something to introduce, not the next build, and comparing for
 * equality means a value that cannot be read — an older format, a corrupted store —
 * is simply "not this one", which shows the sequence once more instead of hiding it.
 */
const val WHATS_NEW_RELEASE = "2026-12"

/** The cards of the December 2026 sequence, in the order they are shown. */
enum class WhatsNewCard {
    /** "December, lightly": the snow, the lights and the sprig, and where to turn them off. */
    SEASONAL_THEME,

    /** "A holiday pack, on us": the four free faces, with a button that adds them. */
    HOLIDAY_PACK,

    /** "ElmTrackr Orbit": the year in review, with a button that opens it. */
    ORBIT,
}

/**
 * Everything the sequence depends on. Plain values, so every rule is a test.
 *
 * @property seenRelease the raw stored value; anything but [WHATS_NEW_RELEASE] means
 *   this release's sequence has not been seen here.
 * @property onboardingCompleted false for someone still setting the app up. They are
 *   new, and the sequence is for people who knew the app before this release
 *   (decision D6); completing onboarding records the release as seen.
 * @property shiftRunning a shift is on the clock.
 * @property launchedForAction the app was opened to do something — from a launcher
 *   shortcut, a widget, a notification or a link — and not from its icon.
 * @property otherDialogVisible the Paid Projects update wizard is up, or was earlier
 *   in this visit.
 * @property seasonInProgress `SeasonalTheme.seasonInProgress`: December, and the
 *   seasonal look not switched off in the build.
 * @property seasonalTouchesEnabled the user's own switch for it.
 * @property holidayPackInstalled the Holiday pack is already among the user's faces.
 * @property orbitAvailable Orbit is in the build, the user has a year to show and
 *   has not switched Insights off (decision D7).
 */
data class WhatsNewInputs(
    val seenRelease: String?,
    val onboardingCompleted: Boolean,
    val shiftRunning: Boolean,
    val launchedForAction: Boolean,
    val otherDialogVisible: Boolean,
    val seasonInProgress: Boolean,
    val seasonalTouchesEnabled: Boolean,
    val holidayPackInstalled: Boolean,
    val orbitAvailable: Boolean,
)

/**
 * The cards to show now, in order. Empty when nothing should show now.
 *
 * Four rules, in this order:
 *
 * 1. Nothing, for good, once this release has been seen; and nothing for a user who
 *    has not finished onboarding.
 * 2. Nothing *for now* while a shift is running, when the app was opened for an
 *    action, or while another one-time dialog has the screen. The sequence waits; it
 *    is not recorded as seen. Someone who opened the app to clock in must not find
 *    three cards between them and the button.
 * 3. Otherwise each card whose own condition holds: the seasonal look while the
 *    season is on and the user has not switched it off, the Holiday pack while it is
 *    not installed, Orbit while it is available.
 * 4. When rule 3 leaves no card there is nothing to say — see
 *    [shouldRetireSilently].
 */
fun resolveWhatsNew(inputs: WhatsNewInputs): List<WhatsNewCard> =
    if (isDue(inputs) && !isDeferred(inputs)) applicableCards(inputs) else emptyList()

/**
 * True when the release should be recorded as seen without showing anything: the
 * sequence is due, nothing is holding it back, and not one of its cards applies to
 * this user. Leaving it unrecorded would have it turn up weeks later, when a
 * condition happens to change, announcing as news something long since released.
 *
 * False while the sequence is merely waiting (rule 2): what applies is decided at
 * the moment it could be shown, not before.
 */
fun shouldRetireSilently(inputs: WhatsNewInputs): Boolean =
    isDue(inputs) && !isDeferred(inputs) && applicableCards(inputs).isEmpty()

/** Rule 1. */
private fun isDue(inputs: WhatsNewInputs): Boolean =
    inputs.seenRelease != WHATS_NEW_RELEASE && inputs.onboardingCompleted

/** Rule 2. */
private fun isDeferred(inputs: WhatsNewInputs): Boolean =
    inputs.shiftRunning || inputs.launchedForAction || inputs.otherDialogVisible

/** Rule 3. */
private fun applicableCards(inputs: WhatsNewInputs): List<WhatsNewCard> = buildList {
    if (inputs.seasonInProgress && inputs.seasonalTouchesEnabled) add(WhatsNewCard.SEASONAL_THEME)
    if (!inputs.holidayPackInstalled) add(WhatsNewCard.HOLIDAY_PACK)
    if (inputs.orbitAvailable) add(WhatsNewCard.ORBIT)
}

/**
 * Whether a launch intent means the app was opened to do something, as opposed to
 * from its launcher icon.
 *
 * The ordinary launch is the one shape that is certain: `ACTION_MAIN` with the
 * launcher category and no data. Everything else is an action — the static "New
 * shift" shortcut and the Orbit shortcut (`ACTION_VIEW`), a widget tap and a
 * notification tap (an explicit intent with no action at all), and every deep link.
 * Deciding by what a launch is *not* means a new entry point is treated as an action
 * until someone says otherwise, which is the safe way round: the cost of being wrong
 * is that the sequence waits for the next launch.
 *
 * @param fromHistory the task was brought back from the recents list. Android
 *   re-delivers the intent that first started the task, whatever it was; reopening
 *   the app from recents is an ordinary return, not that action again.
 */
fun isLaunchForAction(
    action: String?,
    hasLauncherCategory: Boolean,
    hasData: Boolean,
    fromHistory: Boolean,
): Boolean {
    if (fromHistory) return false
    val ordinary = action == ACTION_MAIN && hasLauncherCategory && !hasData
    return !ordinary
}

/** `Intent.ACTION_MAIN`, spelled out so this file needs nothing from Android. */
private const val ACTION_MAIN = "android.intent.action.MAIN"
