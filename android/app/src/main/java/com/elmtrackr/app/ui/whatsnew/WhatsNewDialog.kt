package com.elmtrackr.app.ui.whatsnew

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout as MeasuredLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.whatsnew.WhatsNewCard
import com.elmtrackr.app.ui.design.AuroraEaseOut
import com.elmtrackr.app.ui.design.ElmGradientButton
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.orbit.OrbitMeshBackground
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitAquaInk
import com.elmtrackr.app.ui.theme.OrbitBackground
import com.elmtrackr.app.ui.theme.OrbitGlowCool
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitProgress
import com.elmtrackr.app.ui.theme.OrbitTrack
import com.elmtrackr.app.ui.theme.SeasonalPineContainer
import com.elmtrackr.app.ui.theme.SeasonalPineInk
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.ui.theme.WhatsNewScrim
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What the sequence needs beyond which cards to show.
 *
 * @property orbitYear the year card 3 introduces and opens.
 * @property packAdded the Holiday pack was added from card 2 in this showing. The
 *   card then says so and offers Next.
 * @property packAdding an Add is in flight; the button waits for its answer.
 * @property showFreeBadge whether card 2's badge may say "Free" — only when other
 *   packs carry prices; otherwise it says "New".
 */
data class WhatsNewDetails(
    val orbitYear: Int? = null,
    val packAdded: Boolean = false,
    val packAdding: Boolean = false,
    val showFreeBadge: Boolean = false,
)

/**
 * The one-time "What's new" sequence, as a dialog over the dashboard.
 *
 * Every way out — Skip, Close, Later, the last card's button, Back on the first
 * card — goes through [onFinished], which records the release as seen. A tap on the
 * scrim is not a way out: nothing that retires the sequence for good should happen
 * by accident.
 *
 * @param packFailures emits each time adding the pack failed, for the snackbar. A
 *   dialog is its own window, drawn over the app's snackbar host, so the message is
 *   shown by a host inside it.
 * @param onOpenOrbit "Open my Orbit". The caller records the release, closes the
 *   sequence and opens the viewer.
 */
@Composable
internal fun WhatsNewDialog(
    cards: List<WhatsNewCard>,
    details: WhatsNewDetails,
    onAddPack: () -> Unit,
    onOpenOrbit: () -> Unit,
    onFinished: () -> Unit,
    packFailures: Flow<Unit> = emptyFlow(),
) {
    if (cards.isEmpty()) return
    // Survives rotation and process death; a fresh process starts from the first
    // card, because the release is only recorded on an explicit exit.
    var index by rememberSaveable { mutableIntStateOf(0) }
    // The list can only get shorter under the dialog (a card's condition lapsing),
    // and the saved index has to stay inside it.
    val shown = index.coerceIn(0, cards.lastIndex)

    Dialog(
        onDismissRequest = onFinished,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            // The card is anchored to the bottom edge and keeps clear of the system
            // bars itself, so the window is given the whole screen to do it in.
            decorFitsSystemWindows = false,
        ),
    ) {
        // The scrim is drawn here, in the spec's colour; the window's own dimming
        // on top of it would be a second, darker one.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }

        // Back steps back a card. On the first card it is left to reach
        // onDismissRequest, which closes the sequence and records it as seen.
        val previous = whatsNewCardBefore(shown)
        BackHandler(enabled = previous != null) { previous?.let { index = it } }

        WhatsNewContent(
            cards = cards,
            index = shown,
            details = details,
            onNext = { whatsNewCardAfter(shown, cards.size)?.let { index = it } ?: onFinished() },
            onAddPack = onAddPack,
            onOpenOrbit = onOpenOrbit,
            onFinished = onFinished,
            packFailures = packFailures,
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

/**
 * Where a card's forward button leads: the next card's index, or null when the card
 * is the last and going on means finishing — which records the release as seen.
 */
internal fun whatsNewCardAfter(index: Int, count: Int): Int? = (index + 1).takeIf { it < count }

/**
 * Where system Back leads: the previous card's index, or null on the first card,
 * where Back closes the sequence — which also records the release as seen.
 */
internal fun whatsNewCardBefore(index: Int): Int? = (index - 1).takeIf { it >= 0 }

/**
 * The scrim and the card, without the dialog window around them: what
 * [WhatsNewDialog] shows, and what a snapshot test can draw.
 */
@Composable
internal fun WhatsNewContent(
    cards: List<WhatsNewCard>,
    index: Int,
    details: WhatsNewDetails,
    onNext: () -> Unit,
    onAddPack: () -> Unit,
    onOpenOrbit: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    packFailures: Flow<Unit> = emptyFlow(),
) {
    val snackbar = remember { SnackbarHostState() }
    val failedMessage = stringResource(R.string.whats_new_pack_failed)
    LaunchedEffect(packFailures, failedMessage) {
        packFailures.collect { snackbar.showSnackbar(failedMessage) }
    }

    val motion = auroraMotionEnabled()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(Layout.whatsNewCardRadius)

    Box(
        Modifier
            .fillMaxSize()
            .background(WhatsNewScrim),
    ) {
        Box(
            modifier
                .align(Alignment.BottomCenter)
                .padding(Spacing.s14)
                .widthIn(max = Layout.whatsNewCardMaxWidth)
                .fillMaxWidth()
                // As tall as the spec where there is room, and whatever there is on
                // a short screen — where the card's body scrolls instead.
                .heightIn(max = Layout.whatsNewCardMaxHeight)
                .fillMaxHeight()
                .clip(shape),
        ) {
            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    if (!motion) {
                        fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS))
                    } else {
                        // Forward brings the next card in from the end side, which is
                        // the left in a right-to-left layout.
                        val forward = (targetState > initialState) != rtl
                        val spec = tween<IntOffset>(SLIDE_MILLIS, easing = AuroraEaseOut)
                        (slideInHorizontally(spec) { if (forward) it else -it } + fadeIn(tween(SLIDE_MILLIS))) togetherWith
                            (slideOutHorizontally(spec) { if (forward) -it else it } + fadeOut(tween(SLIDE_MILLIS)))
                    }
                },
                label = "whats-new-card",
            ) { position ->
                val card = cards.getOrNull(position) ?: return@AnimatedContent
                WhatsNewCardPage(
                    card = card,
                    step = position + 1,
                    stepCount = cards.size,
                    details = details,
                    onNext = onNext,
                    onAddPack = onAddPack,
                    onOpenOrbit = onOpenOrbit,
                    onFinished = onFinished,
                )
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(Spacing.s14),
        )
    }
}

/** How a card is inked: the app's own surface for the first two, Orbit's dark page for the third. */
private class WhatsNewInk(
    val title: Color,
    val body: Color,
    val quiet: Color,
    val progress: Color,
    val track: Color,
    val closeDisc: Color,
)

@Composable
private fun whatsNewInk(orbit: Boolean): WhatsNewInk = if (orbit) {
    WhatsNewInk(
        title = OrbitInk,
        body = OrbitInkSoft,
        quiet = OrbitInk,
        progress = OrbitProgress,
        track = OrbitTrack,
        closeDisc = OrbitTrack,
    )
} else {
    WhatsNewInk(
        title = MaterialTheme.colorScheme.onSurface,
        body = auroraSecondaryText(),
        quiet = auroraSecondaryText(),
        progress = MaterialTheme.colorScheme.primary,
        track = MaterialTheme.colorScheme.outlineVariant,
        closeDisc = MaterialTheme.colorScheme.surfaceVariant,
    )
}

@Composable
private fun WhatsNewCardPage(
    card: WhatsNewCard,
    step: Int,
    stepCount: Int,
    details: WhatsNewDetails,
    onNext: () -> Unit,
    onAddPack: () -> Unit,
    onOpenOrbit: () -> Unit,
    onFinished: () -> Unit,
) {
    val orbit = card == WhatsNewCard.ORBIT
    val ink = whatsNewInk(orbit)
    val last = step == stepCount

    // Focus goes to the title of each card as it arrives, so a screen reader starts
    // from what the card is about and not from wherever focus was left.
    val titleFocus = remember { FocusRequester() }
    LaunchedEffect(card) { runCatching { titleFocus.requestFocus() } }

    Box(Modifier.fillMaxSize()) {
        if (orbit) {
            OrbitMeshBackground(OrbitGlowCool, Modifier.fillMaxSize())
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = Spacing.s20, end = Spacing.s20, top = Spacing.s16, bottom = Spacing.s20),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
            ) {
                WhatsNewProgress(step, stepCount, ink, Modifier.weight(1f))
                if (last) {
                    WhatsNewCloseButton(ink, onFinished)
                } else {
                    WhatsNewTextButton(stringResource(R.string.whats_new_skip), ink.quiet, onFinished)
                }
            }

            WhatsNewBody(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                art = {
                    when (card) {
                        WhatsNewCard.SEASONAL_THEME -> WhatsNewThemeArt()
                        WhatsNewCard.HOLIDAY_PACK ->
                            // Room above for the badge, which straddles the frame's edge.
                            WhatsNewPackArt(details.showFreeBadge, Modifier.padding(top = Spacing.s10))
                        WhatsNewCard.ORBIT -> WhatsNewOrbitArt()
                    }
                },
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.s2),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s8),
                ) {
                    if (orbit && details.orbitYear != null) {
                        Text(
                            stringResource(R.string.whats_new_orbit_eyebrow, details.orbitYear),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = EYEBROW_TRACKING,
                            color = OrbitAquaInk,
                        )
                    }
                    Text(
                        stringResource(
                            when (card) {
                                WhatsNewCard.SEASONAL_THEME -> R.string.whats_new_theme_title
                                WhatsNewCard.HOLIDAY_PACK -> R.string.whats_new_pack_title
                                WhatsNewCard.ORBIT -> R.string.whats_new_orbit_title
                            },
                        ),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (orbit) ORBIT_TITLE_SIZE else TITLE_SIZE,
                            lineHeight = TITLE_LINE_HEIGHT,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = ink.title,
                        modifier = Modifier
                            .focusRequester(titleFocus)
                            .focusable()
                            .semantics { heading() },
                    )
                    Text(
                        stringResource(
                            when (card) {
                                WhatsNewCard.SEASONAL_THEME -> R.string.whats_new_theme_body
                                WhatsNewCard.HOLIDAY_PACK -> R.string.whats_new_pack_body
                                WhatsNewCard.ORBIT -> R.string.whats_new_orbit_body
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = BODY_LINE_HEIGHT),
                        color = ink.body,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s6)) {
                when (card) {
                    WhatsNewCard.SEASONAL_THEME -> WhatsNewPrimaryButton(
                        text = stringResource(if (last) R.string.whats_new_close else R.string.whats_new_next),
                        onClick = onNext,
                    )
                    WhatsNewCard.HOLIDAY_PACK -> PackButtons(details, last, ink, onAddPack, onNext)
                    WhatsNewCard.ORBIT -> {
                        WhatsNewSolidButton(
                            text = stringResource(R.string.whats_new_orbit_open),
                            container = OrbitProgress,
                            content = OrbitBackground,
                            onClick = onOpenOrbit,
                        )
                        WhatsNewTextButton(
                            stringResource(R.string.whats_new_orbit_later),
                            ink.quiet,
                            onFinished,
                            Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A card between its progress bar and its buttons: the illustration, then the words.
 *
 * The words are measured first and get what they need. The illustration takes what
 * is left, up to its full height; on a small phone that is a little less, and the
 * pictures are drawn to shrink. Only when even the smallest illustration leaves the
 * words short of room — a short screen, the largest font size — do the words scroll,
 * and the buttons below this stay where they are either way.
 */
@Composable
private fun WhatsNewBody(
    modifier: Modifier = Modifier,
    art: @Composable () -> Unit,
    text: @Composable () -> Unit,
) {
    MeasuredLayout(
        content = {
            Box { art() }
            Box { text() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = Spacing.s16.roundToPx()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val artMin = Layout.whatsNewArtMinHeight.roundToPx().coerceAtMost((height - gap).coerceAtLeast(0))
        val words = measurables[1].measure(
            Constraints(minWidth = width, maxWidth = width, maxHeight = (height - gap - artMin).coerceAtLeast(0)),
        )
        val artHeight = (height - gap - words.height)
            .coerceIn(artMin, Layout.whatsNewArtHeight.roundToPx().coerceAtLeast(artMin))
        val picture = measurables[0].measure(
            Constraints(minWidth = width, maxWidth = width, maxHeight = artHeight),
        )
        layout(width, height) {
            picture.place(0, 0)
            words.place(0, picture.height + gap)
        }
    }
}

/**
 * Card 2's buttons: the offer, or what replaces it once the pack has been added.
 *
 * "Not now" and "Next" do the same thing — go on — under two names, because they
 * answer two different questions.
 */
@Composable
private fun ColumnScope.PackButtons(
    details: WhatsNewDetails,
    last: Boolean,
    ink: WhatsNewInk,
    onAddPack: () -> Unit,
    onNext: () -> Unit,
) {
    if (details.packAdded) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Layout.whatsNewPrimaryButtonHeight)
                .background(SeasonalPineContainer, RoundedCornerShape(CornerRadius.Button))
                .padding(horizontal = Spacing.s16, vertical = Spacing.s8)
                // The button changed under the user's finger; say what it became.
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = SeasonalPineInk,
                modifier = Modifier.size(Spacing.s18),
            )
            Spacer(Modifier.width(Spacing.s8))
            Text(
                stringResource(R.string.whats_new_pack_added),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = SeasonalPineInk,
            )
        }
        WhatsNewTextButton(
            stringResource(if (last) R.string.whats_new_close else R.string.whats_new_next),
            MaterialTheme.colorScheme.primary,
            onNext,
            Modifier.fillMaxWidth(),
        )
    } else {
        WhatsNewPrimaryButton(
            text = stringResource(R.string.whats_new_pack_add),
            onClick = onAddPack,
            enabled = !details.packAdding,
        )
        WhatsNewTextButton(
            stringResource(R.string.whats_new_pack_not_now),
            MaterialTheme.colorScheme.primary,
            onNext,
            Modifier.fillMaxWidth(),
        )
    }
}

/**
 * One segment per card, filled up to the current one. Read by a screen reader as
 * "Step 2 of 3"; the segments themselves say nothing. A `Row`, so it fills from the
 * right in a right-to-left layout.
 */
@Composable
private fun WhatsNewProgress(step: Int, stepCount: Int, ink: WhatsNewInk, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.whats_new_step, step, stepCount)
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Layout.whatsNewProgressGap),
    ) {
        repeat(stepCount) { position ->
            Box(
                Modifier
                    .weight(1f)
                    .height(Spacing.s4)
                    .background(if (position < step) ink.progress else ink.track, CircleShape),
            )
        }
    }
}

/** The card's main button, in the brand sweep. */
@Composable
private fun WhatsNewPrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    ElmGradientButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Layout.whatsNewPrimaryButtonHeight),
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

/** Card 3's main button: solid white on Orbit's dark page. */
@Composable
private fun WhatsNewSolidButton(text: String, container: Color, content: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Layout.whatsNewPrimaryButtonHeight)
            .clip(RoundedCornerShape(CornerRadius.Button))
            .background(container)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s16, vertical = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = content,
            textAlign = TextAlign.Center,
        )
    }
}

/** Skip, Not now, Next, Later: a word, with a full-size target around it. */
@Composable
private fun WhatsNewTextButton(text: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = Layout.minTouchTarget)
            .clip(RoundedCornerShape(CornerRadius.Small))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}

/** The last card has nothing left to skip, so the corner closes instead. */
@Composable
private fun WhatsNewCloseButton(ink: WhatsNewInk, onClick: () -> Unit) {
    val label = stringResource(R.string.whats_new_close)
    Box(
        Modifier
            .size(Layout.minTouchTarget)
            .clip(CircleShape)
            .background(ink.closeDisc)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Close, contentDescription = null, tint = ink.title, modifier = Modifier.size(Spacing.s18))
    }
}

private val TITLE_SIZE = 26.sp
private val ORBIT_TITLE_SIZE = 30.sp
private val TITLE_LINE_HEIGHT = 1.15.em
private val BODY_LINE_HEIGHT = 1.45.em
private val EYEBROW_TRACKING = 1.6.sp

/** The slide between cards. */
private const val SLIDE_MILLIS = 250

/** The cross-fade that replaces it under reduce motion. */
private const val FADE_MILLIS = 150
