package com.elmtrackr.app.ui.orbit

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elmtrackr.app.R
import com.elmtrackr.app.domain.orbit.OrbitCardId
import com.elmtrackr.app.domain.orbit.OrbitEdition
import com.elmtrackr.app.domain.orbit.OrbitThresholds
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.theme.CornerRadius
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.OrbitBackground
import com.elmtrackr.app.ui.theme.OrbitInk
import com.elmtrackr.app.ui.theme.OrbitInkSoft
import com.elmtrackr.app.ui.theme.OrbitPanel
import com.elmtrackr.app.ui.theme.OrbitProgress
import com.elmtrackr.app.ui.theme.OrbitTrack
import com.elmtrackr.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * ElmTrackr Orbit: a year at work, a card at a time.
 *
 * Full screen and dark, with no bottom bar. A tap on the trailing part of the
 * screen goes on and a tap on the leading part goes back; holding a finger down
 * pauses; Back and the close button leave, and the viewer remembers where.
 *
 * @param onClose leave, back to wherever the user came from.
 * @param onOpenReports leave, and land on the Reports tab.
 */
@Composable
fun OrbitViewerScreen(
    onClose: () -> Unit,
    onOpenReports: () -> Unit,
    viewModel: OrbitViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareRecorder = rememberOrbitShareRecorder()
    val touchExploration = rememberTouchExploration()
    var leaveForReports by remember { mutableStateOf(false) }
    var shareFailed by remember { mutableStateOf(false) }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnOpenReports by rememberUpdatedState(onOpenReports)

    // Every way out goes through the view model, so the resume point is saved
    // whichever one it was; the screen leaves when the state says so.
    LaunchedEffect(state) {
        if (state is OrbitUiState.Closed) {
            if (leaveForReports) currentOnOpenReports() else currentOnClose()
        }
    }
    BackHandler(enabled = state !is OrbitUiState.Closed) { viewModel.close() }
    OrbitSystemBars()

    val chooserTitle = (state as? OrbitUiState.Ready)
        ?.let { stringResource(R.string.orbit_share_chooser, it.year.year) }
        .orEmpty()
    OrbitViewerContent(
        state = state,
        // TalkBack reads a card at its own pace; a card that left after eight
        // seconds would leave mid-sentence. Reduce motion turns it off as well.
        autoAdvance = auroraMotionEnabled() && !touchExploration,
        explicitControls = touchExploration,
        shareRecorder = shareRecorder,
        shareFailed = shareFailed,
        onShareFailureShown = { shareFailed = false },
        onNext = viewModel::next,
        onPrevious = viewModel::previous,
        onClose = viewModel::close,
        personaActions = OrbitPersonaActions(
            onHidePayChange = viewModel::setHidePay,
            onShare = {
                val ready = state as? OrbitUiState.Ready ?: return@OrbitPersonaActions
                scope.launch {
                    try {
                        val image = checkNotNull(shareRecorder.toBitmap()) { "share image not drawn yet" }
                        OrbitShareExporter.share(context, image, ready.year.year, chooserTitle)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Nothing was shared and nothing is lost; say so and let the
                        // user try again.
                        shareFailed = true
                    }
                }
            },
            onReplay = viewModel::replay,
            onOpenReports = {
                leaveForReports = true
                viewModel.close()
            },
        ),
    )
}

/**
 * The viewer for a given state, with everything that comes from the device passed
 * in — which is what lets a screenshot test hold it still.
 *
 * @param autoAdvance whether a card moves on by itself after eight seconds.
 * @param explicitControls whether Previous and Next are shown as buttons. They are
 *   when a screen reader is exploring by touch: the tap zones are invisible, and an
 *   invisible control is not one a screen-reader user can find.
 * @param shareRecorder where the share image is recorded, or null to leave it out.
 */
@Composable
internal fun OrbitViewerContent(
    state: OrbitUiState,
    autoAdvance: Boolean,
    explicitControls: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
    personaActions: OrbitPersonaActions,
    modifier: Modifier = Modifier,
    shareRecorder: OrbitShareRecorder? = null,
    shareFailed: Boolean = false,
    onShareFailureShown: () -> Unit = {},
) {
    Box(modifier.fillMaxSize().background(OrbitBackground)) {
        when (state) {
            OrbitUiState.Loading -> OrbitLoading()
            // Leaving: the dark page for the frame it takes to go.
            OrbitUiState.Closed -> Unit
            is OrbitUiState.Ready -> OrbitReady(
                state = state,
                autoAdvance = autoAdvance,
                explicitControls = explicitControls,
                onNext = onNext,
                onPrevious = onPrevious,
                onClose = onClose,
                personaActions = personaActions,
                shareRecorder = shareRecorder,
            )
        }
        val failure = stringResource(R.string.orbit_share_failed)
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(shareFailed) {
            if (shareFailed) {
                snackbar.showSnackbar(failure)
                onShareFailureShown()
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
        )
    }
}

@Composable
private fun OrbitLoading() {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = OrbitInk, trackColor = OrbitTrack)
        Spacer(Modifier.height(Spacing.s20))
        Text(stringResource(R.string.orbit_loading), style = MaterialTheme.typography.bodyLarge, color = OrbitInkSoft)
    }
}

@Composable
private fun OrbitReady(
    state: OrbitUiState.Ready,
    autoAdvance: Boolean,
    explicitControls: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
    personaActions: OrbitPersonaActions,
    shareRecorder: OrbitShareRecorder?,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motion = auroraMotionEnabled()
    var paused by remember { mutableStateOf(false) }
    // A card with something open over itself holds the sequence still. Kept per
    // card, so nothing a card left behind can hold the one after it.
    var held by remember(state.index) { mutableStateOf(false) }
    val waiting = paused || held
    val currentOnNext by rememberUpdatedState(onNext)

    // How far through its eight seconds the card on screen is. Kept per card, so a
    // pause resumes where it stopped and a new card starts from nothing.
    val elapsed = remember(state.index) { Animatable(0f) }
    LaunchedEffect(state.index, waiting, autoAdvance, state.isLast) {
        if (!autoAdvance || state.isLast) {
            // Nothing is counting down, so the segment is simply the current one.
            elapsed.snapTo(1f)
            return@LaunchedEffect
        }
        if (waiting) return@LaunchedEffect
        val remaining = ((1f - elapsed.value) * CARD_MILLIS).toInt().coerceAtLeast(0)
        elapsed.animateTo(1f, tween(remaining, easing = LinearEasing))
        currentOnNext()
    }

    val previousLabel = stringResource(R.string.orbit_previous)
    val nextLabel = stringResource(R.string.orbit_next)

    OrbitMeshBackground(orbitGlowFor(state.card), Modifier.fillMaxSize())
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(rtl, state.cards.size) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                    // Declared so that a long hold is a pause and nothing more: without
                    // it, lifting the finger after a hold would count as a tap and move on.
                    onLongPress = { },
                    onTap = { offset ->
                        when (orbitTapAction(offset.x, size.width.toFloat(), rtl)) {
                            OrbitTapAction.PREVIOUS -> onPrevious()
                            OrbitTapAction.NEXT -> onNext()
                        }
                    },
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = Spacing.s20),
    ) {
        Spacer(Modifier.height(Spacing.s12))
        OrbitProgressBar(count = state.cards.size, index = state.index, fraction = { elapsed.value })
        Spacer(Modifier.height(Spacing.s8))
        OrbitHeader(year = state.year.year, edition = state.year.edition, onClose = onClose)
        AnimatedContent(
            targetState = state.index,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics {
                    customActions = buildList {
                        if (!state.isLast) add(CustomAccessibilityAction(nextLabel) { onNext(); true })
                        if (!state.isFirst) add(CustomAccessibilityAction(previousLabel) { onPrevious(); true })
                    }
                },
            transitionSpec = {
                if (!motion) {
                    // Reduce motion: a plain cross-fade.
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                } else {
                    // Forward comes in from the trailing side, back from the leading.
                    val forward = targetState > initialState
                    val sign = if (forward != rtl) 1 else -1
                    (slideInHorizontally(tween(260)) { sign * it / 6 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -sign * it / 6 } + fadeOut(tween(160)))
                }
            },
            label = "orbit-card",
        ) { index ->
            OrbitCard(
                card = state.cards[index.coerceIn(0, state.cards.lastIndex)],
                year = state.year,
                hidePay = state.hidePay,
                personaActions = personaActions,
                onHold = { held = it },
            )
        }
        if (explicitControls) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = Spacing.s12),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s10),
            ) {
                OrbitStepButton(previousLabel, enabled = !state.isFirst, onClick = onPrevious, Modifier.weight(1f))
                OrbitStepButton(nextLabel, enabled = !state.isLast, onClick = onNext, Modifier.weight(1f))
            }
        }
    }
    if (shareRecorder != null && state.card == OrbitCardId.PERSONA) {
        OrbitShareCapture(shareRecorder, rememberOrbitShareModel(state.year, state.hidePay))
    }
}

/**
 * One segment per card this user sees; the past ones full, the current one filling.
 *
 * Each segment fills from its start edge, so in Hebrew and Arabic the bar runs from
 * the right, with the reading.
 */
@Composable
private fun OrbitProgressBar(count: Int, index: Int, fraction: () -> Float) {
    val description = stringResource(R.string.orbit_progress, index + 1, count)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        repeat(count) { segment ->
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(Spacing.s2))
                    .background(OrbitTrack),
            ) {
                val filled = when {
                    segment < index -> 1f
                    segment == index -> fraction().coerceIn(0f, 1f)
                    else -> 0f
                }
                if (filled > 0f) {
                    Box(Modifier.fillMaxWidth(filled).height(3.dp).background(OrbitProgress))
                }
            }
        }
    }
}

@Composable
private fun OrbitHeader(year: Int, edition: OrbitEdition, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Layout.minTouchTarget), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(
                if (edition == OrbitEdition.SO_FAR) R.string.orbit_header_so_far else R.string.orbit_header,
                year,
            ),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = OrbitInkSoft,
        )
        val close = stringResource(R.string.orbit_close)
        Box(
            Modifier
                .size(Layout.minTouchTarget)
                .clip(CircleShape)
                .background(OrbitTrack)
                .clickable(role = Role.Button, onClickLabel = close, onClick = onClose)
                .semantics { contentDescription = close },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = OrbitInk, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun OrbitStepButton(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = Layout.minTouchTarget)
            .clip(RoundedCornerShape(CornerRadius.Medium))
            .background(OrbitPanel)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s12, vertical = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) OrbitInk else OrbitInkSoft,
        )
    }
}

/** How long a card stays up before moving on by itself. */
private const val CARD_MILLIS = OrbitThresholds.SECONDS_PER_CARD * 1000

/**
 * Whether a screen reader is exploring by touch, kept current while the viewer is up.
 *
 * Asked of the system, not of the app's own settings: TalkBack can be switched on
 * from a volume-key shortcut with the viewer already open.
 */
@Composable
private fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) {
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/**
 * Light status- and navigation-bar icons while the viewer is up.
 *
 * Orbit is dark in both themes. In the light theme the activity asks for dark bar
 * icons, which would leave the clock and battery invisible on this page; the
 * previous setting is put back on the way out.
 */
@Composable
private fun OrbitSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightStatus = controller?.isAppearanceLightStatusBars
        val lightNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            lightStatus?.let { controller.isAppearanceLightStatusBars = it }
            lightNavigation?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
