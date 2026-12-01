package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.ui.design.auroraAnimationSpec
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import com.elmtrackr.app.ui.common.asString
import androidx.compose.ui.graphics.compositeOver
import com.elmtrackr.app.ui.theme.labelOnFill
import com.elmtrackr.app.ui.seasonal.rememberDeviceToday
import com.elmtrackr.app.ui.theme.contrastRatio
import com.elmtrackr.app.ui.theme.readableInk
import com.elmtrackr.app.ui.seasonal.GarlandGround
import com.elmtrackr.app.ui.seasonal.MinimalGarlandLift
import com.elmtrackr.app.ui.seasonal.SeasonalLogoAccent
import com.elmtrackr.app.ui.seasonal.SnowLayer
import com.elmtrackr.app.ui.seasonal.seasonalLights
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.elmtrackr.app.ui.theme.auroraOvertimeInk
import com.elmtrackr.app.ui.theme.CornerRadius
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.activity.ComponentActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.elmtrackr.app.MainActivity
import com.elmtrackr.app.R
import com.elmtrackr.app.ui.common.durationText
import com.elmtrackr.app.notification.NotificationPermissionCoordinator
import com.elmtrackr.app.ui.common.AppTimePickerDialog
import com.elmtrackr.app.ui.common.LocalWorkZone
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import com.elmtrackr.app.domain.ShiftDurationCalculator
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.dashboard.DashboardPromo
import com.elmtrackr.app.domain.dashboard.DashboardPromoInputs
import com.elmtrackr.app.domain.dashboard.activeDashboardPromo
import com.elmtrackr.app.domain.orbit.OrbitDashboardState
import com.elmtrackr.app.ui.orbit.OrbitDashboardCard
import com.elmtrackr.app.ui.orbit.OrbitDashboardCardUi
import com.elmtrackr.app.ui.whatsnew.WhatsNewDetails
import com.elmtrackr.app.ui.whatsnew.WhatsNewDialog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.elmtrackr.app.domain.dashboard.LongShiftNotice
import androidx.compose.foundation.clickable
import com.elmtrackr.app.ui.common.appLocale
import com.elmtrackr.app.ui.common.moneyWithCode
import com.elmtrackr.app.ui.common.paidTimeNote
import com.elmtrackr.app.ui.design.AuroraFigurePair
import com.elmtrackr.app.ui.design.ElmDistributionBar
import com.elmtrackr.app.ui.design.ElmDistributionLegend
import com.elmtrackr.app.ui.design.mirrorInRtl
import com.elmtrackr.app.ui.theme.Layout
import com.elmtrackr.app.ui.theme.Spacing
import com.elmtrackr.app.domain.HoursFormatter
import com.elmtrackr.app.domain.MoneyFormatter
import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.setup.SetupStep
import com.elmtrackr.app.domain.time.WorkTimezone
import com.elmtrackr.app.ui.settings.SettingsLaunchRequest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.elmtrackr.app.ui.components.motion.HOUR_MILLIS
import com.elmtrackr.app.ui.components.motion.MINUTE_MILLIS
import com.elmtrackr.app.ui.components.motion.rememberCurrentInstant
import com.elmtrackr.app.ui.components.motion.rememberElapsedUnits
import com.elmtrackr.app.ui.components.motion.ShiftElapsedDisplay
import com.elmtrackr.app.ui.components.motion.activeShiftPulse
import com.elmtrackr.app.ui.components.motion.FirstClockInCelebrationDialog
import com.elmtrackr.app.ui.components.states.ErrorState
import com.elmtrackr.app.ui.design.AuroraEaseOut
import com.elmtrackr.app.ui.design.AuroraHaptics
import com.elmtrackr.app.ui.design.AuroraScreen
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.layout.isTabletLayout
import com.elmtrackr.app.ui.design.ElmGradientButton
import com.elmtrackr.app.ui.design.ElmCard
import com.elmtrackr.app.ui.design.ElmCardPadded
import com.elmtrackr.app.ui.design.ElmSectionHeader
import com.elmtrackr.app.ui.design.AuroraStateCrossfade
import com.elmtrackr.app.ui.design.auroraEnter
import com.elmtrackr.app.ui.design.auroraSubScreenTransition
import com.elmtrackr.app.ui.theme.AuroraAqua
import com.elmtrackr.app.ui.theme.auroraSecondaryText
import com.elmtrackr.app.ui.theme.auroraWeekendBackground
import com.elmtrackr.app.ui.theme.auroraWeekendInk
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.AuroraPeach
import com.elmtrackr.app.ui.theme.AuroraPlum
import com.elmtrackr.app.ui.theme.AuroraWhite
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Locale-keyed formatters, remembered per composition.
 *
 * These were process-scoped vals frozen at class load with whatever
 * `Locale.getDefault()` held at the time — the reason recent-shift dates kept
 * their old weekday and month names after the in-app language changed. A
 * language switch is applied by recreating the activity, and a recreate cannot
 * re-run a top-level initializer; a `remember` keyed on the composition's
 * locale re-evaluates exactly when the language does.
 */
@Composable
private fun rememberShiftDateFormatter(): DateTimeFormatter {
    val locale = appLocale()
    return remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d", locale) }
}

@Composable
private fun rememberWallTimeFormatter(): DateTimeFormatter {
    val locale = appLocale()
    return remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }
}

private val headerGradient = Brush.linearGradient(
    colorStops = arrayOf(0f to AuroraIndigo, 0.5f to AuroraPlum, 1f to AuroraAqua),
)

/** "Open my Orbit" starts the year from its first card, wherever it was last left. */
private const val WHATS_NEW_ORBIT_START_CARD = 0

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
    onNavigateToReports: () -> Unit = {},
    // Separate from onNavigateToReports because the two land in different places:
    // the month summary opens the hours report, the refund reminder opens the tab
    // holding the claims it is counting.
    onReviewRefunds: () -> Unit = onNavigateToReports,
    onNavigateToSettings: (SettingsLaunchRequest) -> Unit = {},
    onNavigateToProjects: () -> Unit = {},
    /** Opens one shift's form in the Shifts tab — the recap's "Review or edit". */
    onOpenShift: (String) -> Unit = {},
    /**
     * Opens ElmTrackr Orbit for a year: from the Orbit card, which leaves the card
     * to the viewer, and from the "What's new" sequence, which asks for the first.
     */
    onOpenOrbit: (year: Int, startCard: Int?) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val shiftRecap by viewModel.shiftRecap.collectAsStateWithLifecycle()
    val syncAttention by viewModel.syncAttention.collectAsStateWithLifecycle()
    val showCelebration by viewModel.showFirstClockInCelebration.collectAsStateWithLifecycle()
    val projectShiftSummary by viewModel.projectShiftSummary.collectAsStateWithLifecycle()
    val setupChecklist by viewModel.setupChecklist.collectAsStateWithLifecycle()
    val todayEarnings by viewModel.todayEarnings.collectAsStateWithLifecycle()
    val holidayPack by viewModel.holidayPackPromo.collectAsStateWithLifecycle()
    val orbitCard by viewModel.orbitCard.collectAsStateWithLifecycle()
    val whatsNewDetails by viewModel.whatsNewDetails.collectAsStateWithLifecycle()
    // The device's calendar date, re-read on resume as the season is.
    val calendarToday = rememberDeviceToday(viewModel.calendarClock)
    // Plain remember: restoring the overlay after a tab switch stranded users
    // inside task management when they came back to the dashboard.
    var showTasks by remember { mutableStateOf(false) }
    val motionEnabled = auroraMotionEnabled()

    BackHandler(enabled = showTasks) { showTasks = false }

    // A freshly pinned widget only becomes visible to AppWidgetManager once the
    // launcher confirms it, so re-check whenever the dashboard comes back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWidgetPinState()
                // The date may have moved into or out of Orbit's season meanwhile.
                viewModel.refreshOrbit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AnimatedContent(
        targetState = showTasks,
        transitionSpec = {
            auroraSubScreenTransition(targetState, motionEnabled)
        },
        modifier = Modifier.fillMaxSize(),
        label = "dashboard-tasks",
    ) { tasksOpen ->
        if (tasksOpen) {
            com.elmtrackr.app.ui.tasks.TaskManagementScreen(onBack = { showTasks = false })
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Transparent,
            ) {
                AuroraStateCrossfade(
                    targetState = uiState,
                    modifier = Modifier.fillMaxSize(),
                    contentKey = { state ->
                        when (state) {
                            is DashboardUiState.Loading -> "loading"
                            is DashboardUiState.Ready -> "ready"
                            is DashboardUiState.Error -> "error"
                        }
                    },
                ) { state ->
                    when (state) {
                        is DashboardUiState.Loading -> DashboardSkeleton()
                        is DashboardUiState.Ready -> DashboardReady(
                            todayEarnings = todayEarnings?.amount,
                            todayEarningsCurrency = todayEarnings?.currencyCode,
                            state = state,
                            onClockIn = viewModel::clockIn,
                            onClockOut = viewModel::clockOut,
                            onEditStartTime = viewModel::editActiveShiftStartTime,
                            onNavigateToReports = onNavigateToReports,
                            onReviewRefunds = onReviewRefunds,
                            onSelectTask = viewModel::selectTask,
                            onSelectWorkProfile = viewModel::selectWorkProfile,
                            onManageTasks = { showTasks = true },
                            onSelectCompensationSource = viewModel::selectCompensationSource,
                            onSelectClockInProject = viewModel::selectClockInProject,
                            onProjectNoteChange = viewModel::setProjectClockInNote,
                            projectShiftSummary = projectShiftSummary,
                            onDismissProjectShiftSummary = viewModel::dismissProjectShiftSummary,
                            shiftRecap = shiftRecap,
                            onDismissShiftRecap = viewModel::dismissShiftRecap,
                            onOpenShift = { shiftId ->
                                viewModel.dismissShiftRecap()
                                onOpenShift(shiftId)
                            },
                            onSetRate = { onNavigateToSettings(SettingsLaunchRequest.COMPENSATION) },
                            syncAttention = syncAttention,
                            onReviewSync = { onNavigateToSettings(SettingsLaunchRequest.SYNC_DETAILS) },
                            onViewProject = {
                                viewModel.dismissProjectShiftSummary()
                                onNavigateToProjects()
                            },
                            showFirstClockInCelebration = showCelebration,
                            onDismissFirstClockInCelebration = viewModel::dismissFirstClockInCelebration,
                            onEnablePaidProjects = viewModel::enablePaidProjectsFromWizard,
                            onDismissPaidProjectsWizard = viewModel::dismissPaidProjectsWizard,
                            onDismissRefundReminder = viewModel::dismissRefundReminder,
                            holidayPackPromo = resolveHolidayPackPromo(
                                promo = holidayPack,
                                today = calendarToday,
                                selected = state.settings?.clockStyle,
                                shiftRunning = state.activeShift != null,
                            ),
                            holidayPackShowsFree = holidayPack?.sellsPacks == true,
                            onAddHolidayPack = viewModel::addHolidayPack,
                            onDismissHolidayPackPromo = viewModel::dismissHolidayPackPromo,
                            orbitCard = orbitCard,
                            onPlayOrbit = { year -> onOpenOrbit(year, null) },
                            onDismissOrbitCard = viewModel::dismissOrbitCard,
                            whatsNewDetails = whatsNewDetails,
                            whatsNewPackFailures = viewModel.whatsNewPackFailures,
                            onAddWhatsNewPack = viewModel::addWhatsNewPack,
                            onWhatsNewFinished = viewModel::markWhatsNewSeen,
                            onOpenOrbitFromWhatsNew = { year ->
                                // Recorded and closed first: the viewer opens over a
                                // dashboard that is already done with the sequence.
                                viewModel.markWhatsNewSeen()
                                onOpenOrbit(year, WHATS_NEW_ORBIT_START_CARD)
                            },
                            onWhatsNewVisibilityChanged = viewModel::onWhatsNewVisibilityChanged,
                            setupChecklist = setupChecklist,
                            onSetupNavigate = { step ->
                                viewModel.markSetupStepVisited(step)
                                onNavigateToSettings(
                                    when (step) {
                                        SetupStep.CLOCK_STYLE -> SettingsLaunchRequest.APPEARANCE
                                        SetupStep.COMPENSATION -> SettingsLaunchRequest.COMPENSATION
                                        SetupStep.PROFILE_NAME -> SettingsLaunchRequest.PROFILE
                                        SetupStep.FEATURES -> SettingsLaunchRequest.FEATURES
                                        SetupStep.APP_LOCK -> SettingsLaunchRequest.SECURITY
                                        else -> SettingsLaunchRequest.PREMIUM
                                    },
                                )
                            },
                            onRequestPinWidget = viewModel::requestPinWidget,
                            onDismissSetupChecklist = viewModel::dismissSetupChecklist,
                            onSetupChecklistCelebrated = viewModel::markSetupChecklistCelebrated,
                        )
                        is DashboardUiState.Error -> ErrorState(
                            message = state.message.asString(),
                            onRetry = viewModel::retry,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardReady(
    state: DashboardUiState.Ready,
    onClockIn: () -> Unit,
    onClockOut: (String) -> Unit,
    onEditStartTime: (shiftId: String, newStartTime: Instant) -> Unit,
    onNavigateToReports: () -> Unit,
    onReviewRefunds: () -> Unit = onNavigateToReports,
    onSelectTask: (String) -> Unit,
    onSelectWorkProfile: (String) -> Unit,
    onManageTasks: () -> Unit,
    onSelectCompensationSource: (CompensationSource) -> Unit = {},
    onSelectClockInProject: (String) -> Unit = {},
    onProjectNoteChange: (String) -> Unit = {},
    projectShiftSummary: DashboardViewModel.ProjectShiftSummary? = null,
    /**
     * Engine-priced earnings for today, for the Stats-for-nerds faces.
     *
     * A parameter rather than a second `collectAsState` in here, so the preview and the
     * render tests can drive it directly and the minute-cadence flow is collected once.
     */
    todayEarnings: Double? = null,
    /** The currency [todayEarnings] is in — its own, never the month's or a fallback. */
    todayEarningsCurrency: String? = null,
    onDismissProjectShiftSummary: () -> Unit = {},
    onViewProject: () -> Unit = {},
    shiftRecap: DashboardViewModel.ShiftRecap? = null,
    onDismissShiftRecap: () -> Unit = {},
    onOpenShift: (String) -> Unit = {},
    onSetRate: () -> Unit = {},
    syncAttention: SyncAttention? = null,
    onReviewSync: () -> Unit = {},
    showFirstClockInCelebration: Boolean,
    onDismissFirstClockInCelebration: () -> Unit,
    onEnablePaidProjects: () -> Unit = {},
    onDismissPaidProjectsWizard: () -> Unit = {},
    onDismissRefundReminder: () -> Unit = {},
    /** What the Holiday-pack nudge shows, or null for nothing. See [resolveHolidayPackPromo]. */
    holidayPackPromo: HolidayPackPromoUi? = null,
    holidayPackShowsFree: Boolean = false,
    onAddHolidayPack: () -> Unit = {},
    onDismissHolidayPackPromo: () -> Unit = {},
    /** ElmTrackr Orbit's card, or null for none. See `orbitDashboardCard`. */
    orbitCard: OrbitDashboardCardUi? = null,
    onPlayOrbit: (year: Int) -> Unit = {},
    onDismissOrbitCard: () -> Unit = {},
    /** What the "What's new" sequence shows beyond `state.whatsNewCards`. */
    whatsNewDetails: WhatsNewDetails = WhatsNewDetails(),
    whatsNewPackFailures: Flow<Unit> = emptyFlow(),
    onAddWhatsNewPack: () -> Unit = {},
    onWhatsNewFinished: () -> Unit = {},
    onOpenOrbitFromWhatsNew: (year: Int) -> Unit = {},
    onWhatsNewVisibilityChanged: (Boolean) -> Unit = {},
    setupChecklist: SetupChecklistUiState? = null,
    onSetupNavigate: (SetupStep) -> Unit = {},
    onRequestPinWidget: () -> Unit = {},
    onDismissSetupChecklist: () -> Unit = {},
    onSetupChecklistCelebrated: () -> Unit = {},
) {
    val activeShift = state.activeShift
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    // Shift dates/times below must render in the work zone, like Reports and the shift
    // list. Provided once here so nested cards cannot fall back to the device zone.
    val workZone = state.settings?.let { WorkTimezone.zoneFor(it) } ?: ZoneId.systemDefault()
    val scope = rememberCoroutineScope()
    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }
    var pendingClockIn by rememberSaveable { mutableStateOf(false) }

    fun performClockIn() {
        AuroraHaptics.clockIn(haptic)
        onClockIn()
    }

    fun requestNotificationsThenClockIn() {
        val host = activity as? MainActivity
        if (host == null || NotificationPermissionCoordinator.hasPermission(host)) {
            performClockIn()
            return
        }
        scope.launch {
            if (NotificationPermissionCoordinator.shouldShowEducationalPrompt(host)) {
                showNotificationRationale = true
                pendingClockIn = true
            } else {
                host.requestNotificationPermission { performClockIn() }
            }
        }
    }

    val handleClockIn = { requestNotificationsThenClockIn() }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }

    if (showNotificationRationale && activity is MainActivity) {
        AlertDialog(
            onDismissRequest = {
                showNotificationRationale = false
                pendingClockIn = false
            },
            title = { Text(stringResource(R.string.dashboard_notif_rationale_title)) },
            text = {
                Text(
                    stringResource(R.string.dashboard_notif_rationale_text),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationRationale = false
                        scope.launch { NotificationPermissionCoordinator.markPromptShown(activity) }
                        activity.requestNotificationPermission {
                            if (pendingClockIn) performClockIn()
                            pendingClockIn = false
                        }
                    },
                ) { Text(stringResource(R.string.dashboard_notif_rationale_continue)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationRationale = false
                        if (pendingClockIn) performClockIn()
                        pendingClockIn = false
                    },
                ) { Text(stringResource(R.string.dashboard_notif_rationale_not_now)) }
            },
        )
    }

    val handleClockOut: () -> Unit = {
        val shift = activeShift
        if (shift != null) {
            AuroraHaptics.clockOut(haptic)
            onClockOut(shift.id)
        }
    }

    if (showEditDialog && activeShift != null) {
        EditStartTimeDialog(
            currentStartTime = activeShift.startTime,
            zone = state.settings?.let { WorkTimezone.zoneFor(it) } ?: ZoneId.systemDefault(),
            onConfirm = { newTime ->
                onEditStartTime(activeShift.id, newTime)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false },
        )
    }

    if (showFirstClockInCelebration) {
        FirstClockInCelebrationDialog(onDismiss = onDismissFirstClockInCelebration)
    }

    // The one-time v1.2 announcement for existing users pops over the main
    // screen — the surface every user reaches — rather than hiding in Settings.
    if (state.showPaidProjectsWizard) {
        PaidProjectsUpdateWizard(
            onEnable = onEnablePaidProjects,
            onDismiss = onDismissPaidProjectsWizard,
        )
    } else if (state.whatsNewCards.isNotEmpty()) {
        // The December sequence, in the wizard's place and never beside it: the
        // `else` is the guarantee, whatever the state says. If both are due the
        // wizard goes first and this waits for the next launch.
        DisposableEffect(Unit) {
            onWhatsNewVisibilityChanged(true)
            onDispose { onWhatsNewVisibilityChanged(false) }
        }
        WhatsNewDialog(
            cards = state.whatsNewCards,
            details = whatsNewDetails,
            onAddPack = onAddWhatsNewPack,
            onOpenOrbit = {
                val year = whatsNewDetails.orbitYear
                if (year != null) onOpenOrbitFromWhatsNew(year) else onWhatsNewFinished()
            },
            onFinished = onWhatsNewFinished,
            packFailures = whatsNewPackFailures,
        )
    }

    // "Clock faces" is a feature toggle. When it is off, the home-screen clock
    // falls back to the default face regardless of the saved style; the saved
    // choice is preserved and reapplied when the feature is turned back on.
    val clockStyle = if (state.settings?.featuresClockStyles == false) {
        SupportedClockStyle.CLASSIC
    } else {
        state.settings?.clockStyle?.toSupportedOrDefault() ?: SupportedClockStyle.CLASSIC
    }

    val isTablet = isTabletLayout()

    CompositionLocalProvider(LocalWorkZone provides workZone) {
    AuroraScreen(backdrop = { SnowLayer(Modifier.matchParentSize()) }) {
            DashboardHeader(displayName = state.displayName)

            syncAttention?.let { attention ->
                SyncAttentionNotice(
                    attention = attention,
                    onReview = onReviewSync,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.s8)
                        .auroraEnter(index = 1),
                )
            }

            // One nudge at a time. These four used to be gated independently,
            // so in the worst case all of them stacked above the month summary
            // in identical cards, competing with the clock. The ranking lives in
            // DashboardPromoSlot with its own tests.
            // The work zone, read once. Two separate device-zone reads on a screen
            // that already provides LocalWorkZone could straddle midnight between
            // them, and could disagree with the refund count beside it.
            val today = LocalDate.now(workZone)
            val promo = activeDashboardPromo(
                DashboardPromoInputs(
                    unresolvedRefundCount = state.unresolvedRefundCount,
                    isRefundWindow = today.dayOfMonth >= today.lengthOfMonth() - 4,
                    // Persisted per month by the ViewModel, not held here: as
                    // rememberSaveable this returned on the next launch, so
                    // "not now" lasted until the user left the screen.
                    refundReminderDismissed = state.refundReminderDismissed,
                    hasNoShifts = state.recentShifts.isEmpty() && activeShift == null,
                    setupChecklistAvailable = setupChecklist != null,
                    projectSummaryAvailable = projectShiftSummary != null,
                    updateWizardVisible = state.showPaidProjectsWizard,
                    whatsNewVisible = state.whatsNewCards.isNotEmpty(),
                    shiftRecapAvailable = shiftRecap != null,
                    // Already null while a shift runs (see resolveHolidayPackPromo);
                    // checked again here so no caller can put an offer beside a
                    // running clock.
                    holidayPackPromoEligible = holidayPackPromo != null && activeShift == null,
                    orbitState = orbitCard?.state ?: OrbitDashboardState.NONE,
                    shiftRunning = activeShift != null,
                ),
            )

            if (promo == DashboardPromo.FIRST_RUN_WELCOME) {
                FirstRunWelcomeCard(onClockIn = handleClockIn)
            }

            if (promo == DashboardPromo.REFUND_REMINDER) {
                RefundReminderBanner(
                    count = state.unresolvedRefundCount,
                    onDismiss = onDismissRefundReminder,
                    onReviewRefunds = onReviewRefunds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraEnter(index = 1),
                )
            }

            // At the top, where the welcome card and the refund reminder go: it is the
            // one thing on the dashboard that is about more than today.
            orbitCard?.takeIf { promo == DashboardPromo.ORBIT }?.let { card ->
                OrbitDashboardCard(
                    card = card,
                    onPlay = { onPlayOrbit(card.year) },
                    onDismiss = onDismissOrbitCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraEnter(index = 1),
                )
            }

            val dailyOtMinutes = state.settings?.dailyOvertimeThresholdMinutes ?: (8 * 60)

            // Hourly tasks and paid projects are separate features. The mode
            // toggle decides which picker is on screen: task chips only while
            // "Hourly work" is selected, project chips only while "Project time"
            // is — never both at once.
            val projectModeSelected = state.canSelectProjectTime &&
                state.selectedCompensationSource.isProjectTime

            if (activeShift == null && state.canSelectProjectTime) {
                ProjectTimeSelector(
                    options = state.projectOptions,
                    selectedSource = state.selectedCompensationSource,
                    selectedProjectId = state.selectedProjectId,
                    note = state.projectClockInNote,
                    onSelectSource = onSelectCompensationSource,
                    onSelectProject = onSelectClockInProject,
                    onNoteChange = onProjectNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .auroraEnter(index = 1),
                )
            }

            // Which job, then what at that job — one narrowing question, so the
            // profile bar sits directly above the task bar. Renders nothing while
            // there is only one profile.
            if (activeShift == null && !projectModeSelected) {
                WorkProfileSelectorBar(
                    profiles = state.profiles,
                    selectedProfileId = state.selectedWorkProfileId,
                    onSelectProfile = onSelectWorkProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .auroraEnter(index = 1),
                )
            }

            if (activeShift == null && state.activeTasks.isNotEmpty() && !projectModeSelected) {
                com.elmtrackr.app.ui.tasks.TaskSelectorBar(
                    tasks = state.activeTasks,
                    selectedTaskId = state.selectedTaskId,
                    suggestedTaskId = state.suggestedTaskId,
                    showSuggestedNow = state.showSuggestedNow,
                    suggestionReason = state.suggestionReason,
                    onSelectTask = onSelectTask,
                    onManageTasks = onManageTasks,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .auroraEnter(index = 1),
                )
            }

            // Non-blocking: sits above the clock and is dismissed with a tap, so
            // it never stands between the user and their next punch.
            projectShiftSummary?.takeIf { promo == DashboardPromo.PROJECT_SUMMARY }?.let { summary ->
                ProjectShiftSummaryCard(
                    summary = summary,
                    onDismiss = onDismissProjectShiftSummary,
                    onViewProject = onViewProject,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .auroraEnter(index = 1),
                )
            }

            shiftRecap?.takeIf { promo == DashboardPromo.SHIFT_RECAP }?.let { recap ->
                ShiftRecapCard(
                    recap = recap,
                    onReview = { onOpenShift(recap.shiftId) },
                    onDismiss = onDismissShiftRecap,
                    onSetRate = onSetRate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Spacing.s12)
                        .auroraEnter(index = 1),
                )
            }

            // Ticked by the minute, and only read while a shift runs.
            if (activeShift != null) {
                val now = rememberCurrentInstant(MINUTE_MILLIS)
                if (LongShiftNotice.shouldShow(activeShift, now)) {
                    LongShiftNoticeCard(
                        elapsedMinutes = ShiftDurationCalculator.elapsedMinutes(activeShift, now) ?: 0,
                        onFixEndTime = { onOpenShift(activeShift.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = Spacing.s12)
                            .auroraEnter(index = 1),
                    )
                }
            }

            if (activeShift?.isProjectTime == true) {
                val activeProject = state.activeProject
                if (activeProject != null) {
                    ActiveProjectShiftCard(
                        project = activeProject,
                        activeShift = activeShift,
                        projectShifts = state.activeProjectShifts,
                        // Switched off mid-shift: the shift is kept as project
                        // time and can still be clocked out.
                        featureDisabled = state.settings?.featuresPaidProjects != true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .auroraEnter(index = 1),
                    )
                } else {
                    // The project row could not be read — deleted, or the feature
                    // was switched off. Either way the shift stays project time.
                    DisabledProjectShiftNotice(
                        projectName = activeShift.projectNameSnapshot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .auroraEnter(index = 1),
                    )
                }
            }

            if (activeShift != null && !activeShift.taskNameSnapshot.isNullOrBlank()) {
                val taskColor = state.activeTasks.firstOrNull { it.id == activeShift.taskId }?.color
                com.elmtrackr.app.ui.tasks.ActiveShiftTaskBadge(
                    icon = activeShift.taskIconSnapshot,
                    name = activeShift.taskNameSnapshot,
                    rate = activeShift.taskHourlyRateSnapshot,
                    colorHex = taskColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .auroraEnter(index = 1),
                )
            }

            val clockCard = @Composable {
                DashboardClockSection(
                    clockStyle = clockStyle,
                    activeShift = activeShift,
                    dailyOtMinutes = dailyOtMinutes,
                    todayBaseMinutes = state.todayCompletedMinutes,
                    activeStartedToday = run {
                        val workZone = state.settings?.let { WorkTimezone.zoneFor(it) } ?: ZoneId.systemDefault()
                        // A running project shift is excluded for the same reason
                        // as completed ones: its hours must not drive the ring past
                        // the overtime threshold.
                        activeShift?.isEmployeePaid == true &&
                            activeShift.startTime.atZone(workZone).toLocalDate() == LocalDate.now(workZone)
                    },
                    onClockIn = handleClockIn,
                    onClockOut = handleClockOut,
                    onEditStartTime = { showEditDialog = true },
                    // Only the Stats-for-nerds faces read these; every other face
                    // ignores them. Collected here rather than inside the section so
                    // the minute-cadence reprice does not re-run per face change.
                    todayEarnings = todayEarnings,
                    hourlyRate = state.settings?.let { settings ->
                        // The profile's rate when the selected profile sets one, the
                        // account rate otherwise — the same precedence the pay engine
                        // resolves, so the label names the rate the money was priced at.
                        // Among profiles in today's currency first, so the rate and the
                        // earnings beside it are in the same money.
                        val inCurrency = state.profiles.filter {
                            todayEarningsCurrency == null || it.currencyCode == todayEarningsCurrency
                        }.ifEmpty { state.profiles }
                        val profile = inCurrency.firstOrNull { it.isDefault }
                            ?: inCurrency.firstOrNull()
                        profile?.baseHourlyRate?.takeIf { it > 0.0 } ?: settings.hourlyRate
                    },
                    currencyCode = todayEarningsCurrency
                        ?: state.settings?.displayCurrencyCode().orEmpty(),
                )
            }

            // The paid-projects section sits directly under the clock, as in the
            // Aurora reference. Added alongside the existing hourly content,
            // never replacing it, and only when Paid Projects is on.
            val projectCard: (@Composable () -> Unit)? = state.projectSummary?.let { projectSummary ->
                @Composable {
                    ProjectDashboardCard(
                        summary = projectSummary,
                        onOpenProjects = onViewProject,
                        modifier = Modifier
                            .fillMaxWidth()
                            .auroraEnter(index = 2),
                    )
                }
            }

            val setupCard: (@Composable () -> Unit)? = setupChecklist
                ?.takeIf { promo == DashboardPromo.SETUP_CHECKLIST }
                ?.let { checklist ->
                @Composable {
                    SetupChecklistCard(
                        state = checklist,
                        onStepAction = { step ->
                            when (step) {
                                SetupStep.FIRST_SHIFT -> handleClockIn()
                                SetupStep.CLOCK_STYLE,
                                SetupStep.COMPENSATION,
                                SetupStep.PROFILE_NAME,
                                SetupStep.FEATURES,
                                SetupStep.APP_LOCK,
                                SetupStep.PREMIUM -> onSetupNavigate(step)
                                SetupStep.TASKS -> onManageTasks()
                                SetupStep.WIDGET -> onRequestPinWidget()
                            }
                        },
                        onDismiss = onDismissSetupChecklist,
                        onCelebrationDismissed = onSetupChecklistCelebrated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .auroraEnter(index = 2),
                    )
                }
            }

            // Under the clock, where the checklist goes and never beside it: the
            // slot holds one occupant, and this one ranks last.
            val holidayCard: (@Composable () -> Unit)? = holidayPackPromo
                ?.takeIf { promo == DashboardPromo.HOLIDAY_PACK }
                ?.let { holidayState ->
                @Composable {
                    HolidayPackPromoCard(
                        state = holidayState,
                        showFreeBadge = holidayPackShowsFree,
                        onAdd = onAddHolidayPack,
                        onDismiss = onDismissHolidayPackPromo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .auroraEnter(index = 2),
                    )
                }
            }

            if (isTablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(0.42f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        clockCard()
                        projectCard?.invoke()
                        setupCard?.invoke()
                        holidayCard?.invoke()
                    }
                    Column(
                        modifier = Modifier.weight(0.58f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MonthSummaryCard(
                            report = state.monthlyReport,
                            paySummary = state.paySummary,
                            onOpenReport = onNavigateToReports,
                            modifier = Modifier.auroraEnter(index = 2),
                            onSetRate = onSetRate,
                            coversSeveralJobs = state.profiles.size > 1,
                        )
                        RecentShiftsSection(
                            recentShifts = state.recentShifts,
                            modifier = Modifier.auroraEnter(index = 4),
                        )
                    }
                }
            } else {
                clockCard()

                projectCard?.invoke()

                setupCard?.invoke()

                holidayCard?.invoke()

                MonthSummaryCard(
                    report       = state.monthlyReport,
                    paySummary   = state.paySummary,
                    onOpenReport = onNavigateToReports,
                    modifier     = Modifier.auroraEnter(index = 2),
                    onSetRate    = onSetRate,
                    coversSeveralJobs = state.profiles.size > 1,
                )

                RecentShiftsSection(
                    recentShifts = state.recentShifts,
                    modifier = Modifier.auroraEnter(index = 3),
                )
            }
    }
    }
}

// â”€â”€ Header â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun DashboardHeader(
    displayName: String?,
) {
    // Ticked hourly so the greeting follows the day. A direct read left a
    // dashboard opened before noon saying "Good morning" until something else
    // happened to recompose it.
    val hour = rememberCurrentInstant(HOUR_MILLIS).atZone(LocalWorkZone.current).hour
    val greetingBase = stringResource(
        when (hour) {
            in 0..11 -> R.string.dashboard_greeting_morning
            in 12..17 -> R.string.dashboard_greeting_afternoon
            else     -> R.string.dashboard_greeting_evening
        },
    )
    val firstName = displayName?.trim()?.split(" ")?.firstOrNull()
    val greeting  = if (firstName != null)
        stringResource(R.string.dashboard_greeting_with_name, greetingBase.uppercase(), firstName.uppercase())
    else
        greetingBase.uppercase()

    Row(
        modifier              = Modifier.fillMaxWidth().auroraEnter(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = greeting,
                style      = MaterialTheme.typography.labelSmall,
                color      = auroraSecondaryText(),
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeasonalLogoAccent {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(7.dp),
                            ambientColor = AuroraIndigo.copy(alpha = 0.15f),
                            spotColor = AuroraIndigo.copy(alpha = 0.7f),
                        )
                        .background(headerGradient, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector        = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint               = AuroraWhite,
                        modifier           = Modifier.size(14.dp),
                    )
                }
                }
                Text(
                    text       = stringResource(R.string.dashboard_wordmark),
                    style      = MaterialTheme.typography.headlineMedium,
                    color      = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun RefundReminderBanner(
    count: Int,
    onDismiss: () -> Unit,
    onReviewRefunds: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElmCard(
        modifier = modifier,
        cornerRadius = CornerRadius.Large,
        containerColor = auroraWeekendBackground(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(
                        if (count == 1) R.string.dashboard_refund_pending_one else R.string.dashboard_refund_pending_other,
                        count,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = auroraWeekendInk(),
                )
                Text(
                    stringResource(R.string.dashboard_refund_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = auroraSecondaryText(),
                    modifier = Modifier.padding(top = 2.dp),
                )
                TextButton(
                    onClick = onReviewRefunds,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        stringResource(R.string.dashboard_refund_banner_review),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = auroraWeekendInk(),
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dashboard_refund_banner_dismiss), tint = AuroraPlum, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun FirstRunWelcomeCard(onClockIn: () -> Unit) {
    ElmCard(
        modifier = Modifier.fillMaxWidth().auroraEnter(index = 1),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.dashboard_welcome_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.dashboard_welcome_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            ElmGradientButton(
                onClick = onClockIn,
                accessibilityLabel = stringResource(R.string.dashboard_clock_in_accessibility),
            ) {
                Text(stringResource(R.string.dashboard_welcome_button), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Classic clock card ────────────────────────────────────────────────────────

@Composable
private fun DashboardClockSection(
    clockStyle: SupportedClockStyle,
    activeShift: Shift?,
    dailyOtMinutes: Int,
    todayBaseMinutes: Int = 0,
    activeStartedToday: Boolean = true,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onEditStartTime: () -> Unit,
    /** Engine-priced earnings for today, or null when no rate is configured. */
    todayEarnings: Double? = null,
    /** The hourly rate the Readout and Sparkline label their figures with. */
    hourlyRate: Double? = null,
    currencyCode: String = "",
) {
    val elapsedSeconds = rememberElapsedUnits(activeShift?.startTime)
    val locale = appLocale()
    val goalMinutes = dailyOtMinutes.takeIf { it > 0 } ?: DEFAULT_FACE_GOAL_MINUTES
    val elapsedMinutes = (
        todayBaseMinutes + if (activeStartedToday) (elapsedSeconds / 60).toInt() else 0
        ).coerceAtLeast(0)

    // Built only for the faces that print figures. Every string is formatted here and
    // the renderer only measures and draws it — see ClockFaceTelemetry for why the money
    // must not be worked out further down.
    val clockFaceTelemetry = if (!clockStyle.drawsOwnReading() || todayEarnings == null) {
        null
    } else {
        val rate = hourlyRate ?: 0.0
        // The rate is the earned-per-hour figure the face labels its curve with. Shown
        // as configured rather than derived from the earnings, because a shift with a
        // minimum-shift floor or a rounding rule has an effective rate that is not the
        // contracted one, and the label names the contract.
        val targetEarned = rate * (goalMinutes / 60.0)
        ClockFaceTelemetry(
            elapsedMinutes = elapsedMinutes,
            goalMinutes = goalMinutes,
            earnedText = MoneyFormatter.format(todayEarnings, currencyCode, locale),
            rateText = stringResource(
                R.string.dashboard_face_rate_per_hour,
                MoneyFormatter.format(rate, currencyCode, locale),
            ),
            targetEarnedText = stringResource(
                R.string.dashboard_face_target_amount,
                MoneyFormatter.format(targetEarned, currencyCode, locale),
            ),
            earned = todayEarnings,
            targetEarned = targetEarned,
        )
    }

    // Read here because transitionSpec is not composable: with motion reduced the
    // face swaps in place instead of fading and scaling.
    val faceChangeMotion = auroraMotionEnabled()
    Box(modifier = Modifier.fillMaxWidth().auroraEnter(index = 1)) {
        AnimatedContent(
            targetState = clockStyle,
            transitionSpec = {
                if (faceChangeMotion) {
                    (fadeIn(tween(300)) + scaleIn(tween(350), initialScale = .96f)) togetherWith
                        (fadeOut(tween(160)) + scaleOut(tween(160), targetScale = .98f))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "watch-face-change",
        ) { renderStyle ->
            when (renderStyle) {
                SupportedClockStyle.CLASSIC -> ClassicClockCard(
                    activeShift = activeShift,
                    elapsedSeconds = elapsedSeconds,
                    dailyOtMinutes = dailyOtMinutes,
                    todayBaseMinutes = todayBaseMinutes,
                    activeStartedToday = activeStartedToday,
                    onClockIn = onClockIn,
                    onClockOut = onClockOut,
                    onEditStartTime = onEditStartTime,
                )
                SupportedClockStyle.MINIMAL -> MinimalClockCard(
                    activeShift = activeShift,
                    elapsedSeconds = elapsedSeconds,
                    onClockIn = onClockIn,
                    onClockOut = onClockOut,
                    onEditStartTime = onEditStartTime,
                )
                SupportedClockStyle.AURORA -> AuroraClockCard(
                    activeShift = activeShift,
                    elapsedSeconds = elapsedSeconds,
                    onClockIn = onClockIn,
                    onClockOut = onClockOut,
                    onEditStartTime = onEditStartTime,
                )
                SupportedClockStyle.FOCUS,
                SupportedClockStyle.BOLD,
                SupportedClockStyle.NIGHT,
                SupportedClockStyle.RETRO,
                SupportedClockStyle.PULSE,
                SupportedClockStyle.DIAL,
                SupportedClockStyle.STRAND,
                SupportedClockStyle.PRISM,
                SupportedClockStyle.SAND,
                SupportedClockStyle.BLOCKS,
                SupportedClockStyle.ORBIT,
                SupportedClockStyle.TIDE,
                SupportedClockStyle.SPROUT,
                SupportedClockStyle.METRO,
                SupportedClockStyle.VINYL,
                SupportedClockStyle.LUNA,
                SupportedClockStyle.SUMMIT,
                SupportedClockStyle.METER,
                SupportedClockStyle.STACKS,
                SupportedClockStyle.JAR,
                SupportedClockStyle.TICKER,
                SupportedClockStyle.READOUT,
                SupportedClockStyle.SPARKLINE,
                SupportedClockStyle.GAUGE,
                SupportedClockStyle.MATRIX,
                SupportedClockStyle.FERN,
                SupportedClockStyle.EMBER,
                SupportedClockStyle.DROPLET,
                SupportedClockStyle.SPARK,
                SupportedClockStyle.SNOWFALL,
                SupportedClockStyle.LIGHTS,
                SupportedClockStyle.EVERGREEN,
                SupportedClockStyle.RIBBON -> ExpressiveClockCard(
                    style = renderStyle,
                    activeShift = activeShift,
                    elapsedSeconds = elapsedSeconds,
                    dailyOtMinutes = dailyOtMinutes,
                    todayBaseMinutes = todayBaseMinutes,
                    activeStartedToday = activeStartedToday,
                    onClockIn = onClockIn,
                    onClockOut = onClockOut,
                    onEditStartTime = onEditStartTime,
                    telemetry = clockFaceTelemetry,
                )
            }
        }
    }
}

@Composable
private fun ClassicClockCard(
    activeShift: Shift?,
    elapsedSeconds: Long,
    dailyOtMinutes: Int,
    todayBaseMinutes: Int = 0,
    activeStartedToday: Boolean = true,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onEditStartTime: () -> Unit,
) {
    val elapsedMinutes = elapsedSeconds / 60f
    // Whole-day progress (completed shifts today + current shift), matching the
    // widget and Wear surfaces; an overnight shift started yesterday counts 0.
    val dayMinutes = todayBaseMinutes + if (activeStartedToday) elapsedMinutes else 0f
    val progress = if (dailyOtMinutes > 0) (dayMinutes / dailyOtMinutes).coerceIn(0f, 1f) else 0f
    val isOvertime = activeShift != null && dayMinutes > dailyOtMinutes
    val clockOutContentDescription = stringResource(R.string.dashboard_clock_out_accessibility)

    val progressColor = if (isOvertime) AuroraPeach else AuroraIndigo
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    ElmCard(modifier = Modifier.fillMaxWidth().seasonalLights()) {
        Column(
            modifier            = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (activeShift != null) {
                // Progress ring with elapsed time in the centre
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(148.dp)) {
                    Canvas(modifier = Modifier.size(148.dp)) {
                        val strokeWidth = 10.dp.toPx()
                        val inset = strokeWidth / 2f
                        val diameter = size.minDimension - strokeWidth
                        // track
                        drawArc(
                            color      = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter  = false,
                            style      = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            topLeft    = Offset(inset, inset),
                            size       = Size(diameter, diameter),
                        )
                        // progress arc
                        if (progress > 0f) {
                            drawArc(
                                color      = progressColor,
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter  = false,
                                style      = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                topLeft    = Offset(inset, inset),
                                size       = Size(diameter, diameter),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ShiftElapsedDisplay(
                            elapsedSeconds = elapsedSeconds,
                            running = true,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isOvertime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                        if (isOvertime) {
                            Text(
                                text  = stringResource(R.string.dashboard_overtime_label),
                                style = MaterialTheme.typography.labelSmall,
                                // The readable end of the peach ramp; AuroraPeach itself is a graphic
                                // accent, 2.0:1 as text on a light card.
                                color = auroraOvertimeInk(),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text  = stringResource(R.string.dashboard_since_time, formatInstantTime(activeShift.startTime)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = onEditStartTime, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector     = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.dashboard_edit_start_time),
                            modifier        = Modifier.size(18.dp),
                            tint            = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onClockOut,
                    shape   = RoundedCornerShape(CornerRadius.Medium),
                    colors  = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor   = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .activeShiftPulse(true)
                        .semantics { contentDescription = clockOutContentDescription },
                ) {
                    Text(stringResource(R.string.dashboard_clock_out), fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    text       = stringResource(R.string.dashboard_ready_to_clock_in),
                    style      = MaterialTheme.typography.titleMedium,
                    color      = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign  = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                ElmGradientButton(
                    onClick = onClockIn,
                    accessibilityLabel = stringResource(R.string.dashboard_clock_in_accessibility),
                ) {
                    Text(stringResource(R.string.dashboard_clock_in), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// â”€â”€ Minimal clock card â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun MinimalClockCard(
    activeShift: Shift?,
    elapsedSeconds: Long,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onEditStartTime: () -> Unit,
) {
    val clockInContentDescription = stringResource(R.string.dashboard_clock_in_accessibility)
    val clockOutContentDescription = stringResource(R.string.dashboard_clock_out_accessibility)
    Column(
        modifier            = Modifier.fillMaxWidth().seasonalLights(lift = MinimalGarlandLift),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShiftElapsedDisplay(
            elapsedSeconds = elapsedSeconds,
            running = activeShift != null,
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Thin),
            color = if (activeShift != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (activeShift != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text  = formatInstantTime(activeShift.startTime),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onEditStartTime, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector        = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.dashboard_edit_start_time),
                        modifier           = Modifier.size(18.dp),
                        tint               = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick  = if (activeShift != null) onClockOut else onClockIn,
            shape    = CircleShape,
            colors   = if (activeShift != null)
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
            else
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .size(120.dp)
                .activeShiftPulse(activeShift != null)
                .semantics {
                    contentDescription = if (activeShift != null) {
                        clockOutContentDescription
                    } else {
                        clockInContentDescription
                    }
                },
        ) {
            Text(
                text       = stringResource(if (activeShift != null) R.string.dashboard_clock_out_short else R.string.dashboard_clock_in_short),
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// â”€â”€ Aurora clock card â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun AuroraClockCard(
    activeShift: Shift?,
    elapsedSeconds: Long,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onEditStartTime: () -> Unit,
) {
    val clockInContentDescription = stringResource(R.string.dashboard_clock_in_accessibility)
    val clockOutContentDescription = stringResource(R.string.dashboard_clock_out_accessibility)
    val brush = Brush.linearGradient(
        colorStops = arrayOf(0f to AuroraIndigo, 0.42f to AuroraPlum, 1f to AuroraAqua),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .seasonalLights(GarlandGround.GRADIENT)
            .background(brush = brush, shape = RoundedCornerShape(CornerRadius.Large))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (activeShift != null) {
                ShiftElapsedDisplay(
                    elapsedSeconds = elapsedSeconds,
                    running = true,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text  = stringResource(R.string.dashboard_since_time, formatInstantTime(activeShift.startTime)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    IconButton(onClick = onEditStartTime, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector        = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.dashboard_edit_start_time),
                            modifier           = Modifier.size(18.dp),
                            tint               = Color.White.copy(alpha = 0.7f),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onClockOut,
                    shape   = RoundedCornerShape(CornerRadius.Medium),
                    colors  = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.22f),
                        contentColor   = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .activeShiftPulse(true)
                        .semantics { contentDescription = clockOutContentDescription },
                ) {
                    Text(stringResource(R.string.dashboard_clock_out), fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text       = stringResource(R.string.dashboard_ready),
                    style      = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Light,
                    color      = Color.White,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onClockIn,
                    shape   = RoundedCornerShape(CornerRadius.Medium),
                    colors  = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.22f),
                        contentColor   = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = clockInContentDescription },
                ) {
                    Text(stringResource(R.string.dashboard_clock_in), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// â”€â”€ Month summary â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

/**
 * Ribbon's reading: one size down from the other faces, and no larger than the ring
 * can hold.
 *
 * The ring is drawn at a fixed size in dp, and the reading sits inside it. A type
 * size in sp grows with the system font scale and the ring does not, so at 200% the
 * digits ran across the ribbon on both sides. The size is therefore capped in dp at
 * what fits the ring's inner width; at the default font scale that is the style's
 * own size, so nothing changes there. The "since" line and the button below still
 * follow the font scale.
 */
@Composable
private fun ribbonReadingStyle(): androidx.compose.ui.text.TextStyle {
    val base = MaterialTheme.typography.headlineMedium
    val cap = with(LocalDensity.current) { RibbonReadingMaxSize.toSp() }
    if (base.fontSize.value <= cap.value) return base
    return base.copy(fontSize = cap, lineHeight = cap * (base.lineHeight.value / base.fontSize.value))
}

@Composable
internal fun ExpressiveClockCard(
    style: SupportedClockStyle,
    activeShift: Shift?,
    elapsedSeconds: Long,
    dailyOtMinutes: Int,
    todayBaseMinutes: Int = 0,
    activeStartedToday: Boolean = true,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onEditStartTime: () -> Unit,
    /**
     * The figures the Stats-for-nerds faces print, or null for every other face.
     *
     * Null is not "no earnings": a face that draws its own readout and receives no
     * figures draws its frame and omits them, which is the honest rendering of "this
     * device has no rate configured".
     */
    telemetry: ClockFaceTelemetry? = null,
    /**
     * The reading to show while clocked out, in place of the wall clock.
     *
     * Null everywhere in the app: an idle face shows the current time in the work
     * zone. Screenshot tests pass a fixed string, because a golden image that
     * contains the minute it was recorded in cannot match on any later run.
     */
    idleReading: String? = null,
) {
    val running = activeShift != null
    // Only the faces that draw text need one, and it can only be obtained in
    // composition — so it is acquired here and handed to the renderer through the
    // palette rather than created per frame inside the Canvas.
    val textMeasurer = rememberTextMeasurer()
    val clockInContentDescription = stringResource(R.string.dashboard_clock_in_accessibility)
    val clockOutContentDescription = stringResource(R.string.dashboard_clock_out_accessibility)
    val daySeconds = todayBaseMinutes * 60L + if (activeStartedToday) elapsedSeconds else 0L
    val progress = if (running && dailyOtMinutes > 0) {
        (daySeconds / (dailyOtMinutes * 60f)).coerceIn(0f, 1f)
    } else 0f
    val overtime = running && daySeconds > dailyOtMinutes * 60L
    // The v1.2 faces (Metro, Vinyl, Luna) stay glanceable while clocked out,
    // so they read whole-day progress rather than the running-gated value.
    val dayProgress = if (dailyOtMinutes > 0) {
        (daySeconds / (dailyOtMinutes * 60f)).coerceIn(0f, 1f)
    } else 0f
    val dayOvertime = dailyOtMinutes > 0 && daySeconds > dailyOtMinutes * 60L
    // Two further hours fill the whole overtime extension, per the reference.
    val overtimeExtension = if (dayOvertime) {
        ((daySeconds - dailyOtMinutes * 60L) / 7200f).coerceIn(0f, 1f)
    } else 0f
    val vinylSpin = vinylSpinDegrees(active = style == SupportedClockStyle.VINYL && running)
    // Needle-drop: the tonearm sweeps to position instead of teleporting when
    // the day total jumps (clock-in after a break, edited start time).
    val vinylProgress by animateFloatAsState(
        targetValue = dayProgress,
        animationSpec = auroraAnimationSpec(900, AuroraEaseOut),
        label = "vinyl-needle-drop",
    )
    ExpressiveClockPulse(running = running) { pulse ->
    val background = clockFacePlate(style, MaterialTheme.colorScheme.surface)
    val plateBrush = clockFacePlateBrush(style)
    val foreground = clockFaceForeground(style, MaterialTheme.colorScheme.onSurface)
    val faceTrack = MaterialTheme.colorScheme.surfaceVariant
    val accent = clockFaceAccent(style, overtime)
    // What the "since" line and the button stand on. The plate for every face but
    // Snowfall, whose drift runs down behind them — so their inks are worked out
    // against the snow, not against the night sky above it.
    val ground = clockFaceGround(style, background)
    val groundForeground = clockFaceGroundForeground(style, foreground)
    // Worked out per face rather than fixed. White on the raw accent measured 1.5:1 on
    // gold and about 2:1 on aqua and peach — half the faces — and while a shift ran the
    // accent label on a 12% tint of itself fell to 1.9:1. The fill is what the button
    // actually paints over this plate, so the label is checked against that.
    val runningFill = accent.copy(alpha = if (style.hasDarkGround()) .25f else .12f)
    val buttonLabel = if (running) {
        readableInk(accent, runningFill.compositeOver(ground))
    } else {
        labelOnFill(accent)
    }
    val captionInk = if (running) {
        readableInk(accent, background)
    } else {
        readableInk(foreground.copy(alpha = .55f).compositeOver(background), background)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(containerColor = background),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // A gradient plate is painted over the card's flat one.
                .then(if (plateBrush != null) Modifier.background(plateBrush) else Modifier)
                .padding(ClockFaceCardInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                when (style) {
                    SupportedClockStyle.FOCUS -> stringResource(if (running) R.string.dashboard_clock_focus_session else R.string.dashboard_clock_ready_to_focus)
                    SupportedClockStyle.BOLD -> stringResource(if (running) R.string.dashboard_clock_on_the_clock else R.string.dashboard_clock_make_it_count)
                    SupportedClockStyle.NIGHT -> stringResource(if (running) R.string.dashboard_clock_night_shift else R.string.dashboard_clock_standby)
                    SupportedClockStyle.RETRO -> stringResource(if (running) R.string.dashboard_clock_shift_active else R.string.dashboard_clock_system_ready)
                    SupportedClockStyle.PULSE -> stringResource(if (running) R.string.dashboard_clock_shift_active else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.DIAL, SupportedClockStyle.PRISM -> stringResource(if (running) R.string.dashboard_clock_elapsed else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.STRAND -> stringResource(if (running) R.string.dashboard_clock_workday else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.SAND -> stringResource(if (running) R.string.dashboard_clock_time_flowing else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.BLOCKS -> stringResource(if (running) R.string.dashboard_clock_workday else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.ORBIT -> stringResource(if (running) R.string.dashboard_clock_in_orbit else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.TIDE -> stringResource(if (running) R.string.dashboard_clock_tide_rising else R.string.dashboard_clock_ready_caps)
                    SupportedClockStyle.SPROUT -> stringResource(if (running) R.string.dashboard_clock_growing else R.string.dashboard_clock_ready_to_grow)
                    SupportedClockStyle.METRO -> stringResource(if (running) R.string.dashboard_clock_in_transit else R.string.dashboard_clock_on_platform)
                    SupportedClockStyle.VINYL -> stringResource(if (running) R.string.dashboard_clock_now_playing else R.string.dashboard_clock_drop_needle)
                    SupportedClockStyle.LUNA -> stringResource(if (running) R.string.dashboard_clock_waxing else R.string.dashboard_clock_new_moon)
                    SupportedClockStyle.SUMMIT -> stringResource(if (running) R.string.dashboard_clock_climbing else R.string.dashboard_clock_base_camp)
                    SupportedClockStyle.METER -> stringResource(if (running) R.string.dashboard_clock_on_the_meter else R.string.dashboard_clock_meter_parked)
                    SupportedClockStyle.STACKS -> stringResource(if (running) R.string.dashboard_clock_stacking_up else R.string.dashboard_clock_ready_to_stack)
                    SupportedClockStyle.JAR -> stringResource(if (running) R.string.dashboard_clock_jar_filling else R.string.dashboard_clock_jar_open)
                    SupportedClockStyle.TICKER -> stringResource(if (running) R.string.dashboard_clock_trending_up else R.string.dashboard_clock_market_closed)
                    // The Evolution four share a caption: the creature says which one it
                    // is, and four near-identical strings to translate would say nothing
                    // the picture does not.
                    SupportedClockStyle.FERN, SupportedClockStyle.EMBER,
                    SupportedClockStyle.DROPLET, SupportedClockStyle.SPARK ->
                        stringResource(if (running) R.string.dashboard_clock_evolving else R.string.dashboard_clock_napping)
                    SupportedClockStyle.SNOWFALL -> stringResource(if (running) R.string.dashboard_clock_snow_falling else R.string.dashboard_clock_still_night)
                    SupportedClockStyle.LIGHTS -> stringResource(if (running) R.string.dashboard_clock_lights_on else R.string.dashboard_clock_lights_off)
                    SupportedClockStyle.EVERGREEN -> stringResource(if (running) R.string.dashboard_clock_decorating else R.string.dashboard_clock_bare_branches)
                    SupportedClockStyle.RIBBON -> stringResource(if (running) R.string.dashboard_clock_wrapping else R.string.dashboard_clock_ready_to_wrap)
                    else -> ""
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = captionInk,
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(Layout.clockFaceBoxHeight), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawClockFace(
                        style = style,
                        scene = ClockFaceScene(
                            progress = progress,
                            dayProgress = dayProgress,
                            dayOvertime = dayOvertime,
                            overtimeExtension = overtimeExtension,
                            running = running,
                            growthHours = (daySeconds / 3600f).coerceIn(0f, 8f),
                            vinylProgress = vinylProgress,
                            vinylSpinDegrees = vinylSpin,
                            telemetry = telemetry,
                        ),
                        palette = ClockFacePalette(
                            accent = accent,
                            foreground = foreground,
                            track = faceTrack,
                            plate = background,
                            textMeasurer = textMeasurer,
                        ),
                        pulse = pulse(),
                        bleed = ClockFaceCardBleed,
                    )
                }
                if (style.drawsOwnReading()) {
                    // Nothing drawn: this face printed its own figures inside the
                    // canvas. Compositing the shared display over it would draw the
                    // elapsed time twice, in two type scales, overlapping.
                    //
                    // But a Canvas says nothing to TalkBack, so on these four faces the
                    // reading every other face exposes as text was simply absent. The
                    // same reading, as semantics only — read on focus, like the shared
                    // display, and deliberately not a live region (see LiveClockTimer).
                    val reading = if (running) {
                        elapsedReadingText(elapsedSeconds)
                    } else {
                        rememberCurrentInstant(MINUTE_MILLIS)
                            .atZone(LocalWorkZone.current)
                            .format(rememberWallTimeFormatter())
                    }
                    Box(Modifier.matchParentSize().semantics { contentDescription = reading })
                } else if (style == SupportedClockStyle.RETRO) {
                    // The split-flap board is this face's readout, in both
                    // states the text branches below cover: elapsed time on a
                    // running shift, the wall clock while idle.
                    RetroFlipBoard(
                        text = if (running) {
                            flipElapsedText(elapsedSeconds)
                        } else {
                            rememberCurrentInstant(MINUTE_MILLIS)
                                .atZone(LocalWorkZone.current)
                                .format(rememberWallTimeFormatter())
                        },
                        digitColor = accent,
                        surface = background,
                    )
                } else if (running) {
                    ShiftElapsedDisplay(
                        // Where the face wants its reading: centred for all but the
                        // Evolution creatures, which stand where a centred one would
                        // print the time across their faces.
                        modifier = Modifier.align(style.readingAlignment()),
                        elapsedSeconds = elapsedSeconds,
                        running = true,
                        style = when (style) {
                            SupportedClockStyle.BOLD -> MaterialTheme.typography.displayLarge
                            SupportedClockStyle.FOCUS -> MaterialTheme.typography.displayMedium
                            SupportedClockStyle.RIBBON -> ribbonReadingStyle()
                            else -> MaterialTheme.typography.displaySmall
                        }.let { base ->
                            base.copy(
                                fontWeight = if (style == SupportedClockStyle.FOCUS) FontWeight.Light else FontWeight.Bold,
                            )
                        },
                        color = foreground,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        // rememberCurrentInstant, not LocalTime.now(): with no
                        // shift running nothing else on this screen recomposes,
                        // so a direct read froze at the minute the dashboard was
                        // opened. The work zone, not the device's, for the same
                        // reason every other time on this screen uses it.
                        idleReading ?: rememberCurrentInstant(MINUTE_MILLIS)
                            .atZone(LocalWorkZone.current)
                            .format(rememberWallTimeFormatter()),
                        style = if (style == SupportedClockStyle.BOLD) MaterialTheme.typography.displayLarge else if (style == SupportedClockStyle.FOCUS) MaterialTheme.typography.displayMedium else if (style == SupportedClockStyle.RIBBON) ribbonReadingStyle() else MaterialTheme.typography.displaySmall,
                        fontWeight = if (style == SupportedClockStyle.FOCUS) FontWeight.Light else FontWeight.Bold,
                        color = foreground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(style.readingAlignment()),
                    )
                }
            }
            if (activeShift != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.dashboard_since_time, formatInstantTime(activeShift.startTime)), style = MaterialTheme.typography.bodySmall, color = groundForeground.copy(alpha = .65f))
                    IconButton(onClick = onEditStartTime, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, stringResource(R.string.dashboard_edit_start_time), tint = groundForeground.copy(alpha = .6f), modifier = Modifier.size(18.dp))
                    }
                }
            } else Text(
                stringResource(R.string.dashboard_tap_to_start),
                style = MaterialTheme.typography.bodySmall,
                // 60% of the ink, exactly as before, wherever that reads — which is
                // every face that existed before the Holiday pack, so their pixels do
                // not move. On a tinted plate the theme did not choose (Ribbon's) 60%
                // lands a hair under AA, and only there is the ink strengthened.
                color = groundForeground.copy(alpha = .6f).let { soft ->
                    val drawn = soft.compositeOver(ground)
                    if (contrastRatio(drawn, ground) >= 4.5f) soft else readableInk(drawn, ground)
                },
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = if (running) onClockOut else onClockIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .activeShiftPulse(running)
                    .semantics {
                        contentDescription = if (running) {
                            clockOutContentDescription
                        } else {
                            clockInContentDescription
                        }
                    },
                shape = RoundedCornerShape(CornerRadius.Medium),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (running) runningFill else accent,
                    contentColor = buttonLabel,
                ),
            ) { Text(stringResource(if (running) R.string.dashboard_clock_out else R.string.dashboard_clock_in), fontWeight = FontWeight.Bold) }
        }
    }
    }
}


/**
 * Continuous rotation for the Vinyl face — the record turns only while a shift
 * runs and motion is allowed; with reduced motion the disc freezes in place
 * while the tonearm keeps showing progress.
 */
@Composable
private fun vinylSpinDegrees(active: Boolean): Float {
    if (!auroraMotionEnabled() || !active) return 0f
    val transition = rememberInfiniteTransition(label = "vinyl-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5400, easing = LinearEasing), RepeatMode.Restart),
        label = "vinyl-spin-angle",
    )
    return angle
}

/**
 * Supplies the clock faces' 1.8s animation phase.
 *
 * The value is handed over as a reader, not a `Float`, and every caller invokes
 * it inside the `Canvas` draw lambda. That is the whole point: passing the
 * `Float` meant this composable read the animation in its own scope and the
 * animation invalidated `content` — which is the entire clock card, a 16-branch
 * `when`, a dozen `stringResource` lookups, a 176dp `Canvas`, the elapsed
 * display and a button. On a 120Hz panel that is a full recomposition 120 times
 * a second for as long as a shift is running and the dashboard is on screen.
 * Reading it during draw invalidates only the draw phase. Same pattern as
 * `LiveClockTimer`, which reads its animated value inside `graphicsLayer`.
 */
@Composable
private fun ExpressiveClockPulse(
    running: Boolean,
    content: @Composable (pulse: () -> Float) -> Unit,
) {
    if (!auroraMotionEnabled() || !running) {
        content { 0f }
        return
    }
    val transition = rememberInfiniteTransition(label = "expressive-clock-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "clock-motion",
    )
    content { pulse }
}

@Composable
internal fun MonthSummaryCard(
    report: MonthlyReport?,
    paySummary: PayrollCalculator.MonthlyPaySummary?,
    onOpenReport: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether any rate is configured. Without one there is no pay to show, and the
     * card says how to get an estimate rather than leaving the space silently empty.
     */
    hasRate: Boolean = paySummary != null,
    onSetRate: () -> Unit = {},
    /** More than one job: say the figures cover all of them. */
    coversSeveralJobs: Boolean = false,
) {
    // Keyed on the current month, so the heading follows the calendar over a
    // month boundary instead of naming the month the screen was opened in. The
    // remember still holds: recomposing does not repeat the locale lookup or the
    // display-name allocation unless the month or the locale actually changed.
    val locale = appLocale()
    val month = YearMonth.from(rememberCurrentInstant(MINUTE_MILLIS).atZone(LocalWorkZone.current))
    val monthName = remember(locale, month) {
        month.month.getDisplayName(TextStyle.FULL, locale)
    }
    val shiftCount = report?.shiftCount ?: 0
    val openReportLabel = stringResource(R.string.dashboard_month_summary_open_report)
    val shiftCountText = stringResource(
        if (shiftCount == 1) R.string.dashboard_shift_count_one else R.string.dashboard_shift_count_other,
        shiftCount,
    )

    ElmCardPadded(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = openReportLabel, onClick = onOpenReport),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ElmSectionHeader(
                title = stringResource(R.string.dashboard_month_summary_title, monthName),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (coversSeveralJobs) {
                    "${stringResource(R.string.dashboard_all_jobs)} · $shiftCountText"
                } else {
                    shiftCountText
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(Modifier.height(Layout.rowGap))

        // Hours and pay on one line: the two numbers a user opens the app to
        // check. Everything behind them lives one tap away in Reports.
        //
        // The hours are the hours *worked*. They used to be the payable figure
        // under the label "Total", so a profile that rounds or guarantees a minimum
        // shift showed time nobody physically worked. Paid time now appears only
        // where it differs, on its own line, with the rule that made it differ.
        // One figure per currency the month was paid in. Each comes with its own
        // currency, so a month at a dollar job is never shown under the account's
        // shekel sign, and two jobs in two currencies are two lines, never a sum.
        val paid = paySummary?.paidByCurrency.orEmpty()
        // Side by side when both fit, stacked when they do not — see
        // AuroraFigurePair for what a weighted Row did to the hours at large fonts.
        AuroraFigurePair(
            modifier = Modifier.fillMaxWidth(),
            start = {
                Column {
                    Text(
                        text = stringResource(
                            R.string.dashboard_hours_value,
                            HoursFormatter.decimal(report?.workedMinutes ?: 0, locale),
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.dashboard_stat_worked),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            end = if (paid.isEmpty()) {
                null
            } else {
                {
                    Column(horizontalAlignment = Alignment.End) {
                        paid.forEach { totals ->
                            Text(
                                text = if (paid.size == 1) {
                                    MoneyFormatter.format(totals.totalGross, totals.currencyCode, locale)
                                } else {
                                    moneyWithCode(totals.totalGross, totals.currencyCode)
                                },
                                style = if (paid.size == 1) {
                                    MaterialTheme.typography.headlineSmall
                                } else {
                                    MaterialTheme.typography.titleMedium
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = stringResource(R.string.dashboard_gross_before_tax),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        )

        report?.takeIf { it.payableDiffersFromWorked }?.let { r ->
            paidTimeNote(
                stringResource(R.string.dashboard_hours_value, HoursFormatter.decimal(r.totalMinutes, locale)),
                r.paidTimeReasons,
            )?.let { note ->
                Spacer(Modifier.height(Layout.inlineGap))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(Layout.rowGap))

        if (shiftCount == 0) {
            // A bar and three "0.0h" rows describe nothing; one sentence does.
            Text(
                text = stringResource(R.string.dashboard_month_no_shifts),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ElmDistributionBar(
                regularMinutes = report?.regularMinutes ?: 0,
                overtimeMinutes = report?.overtimeMinutes ?: 0,
                weekendMinutes = report?.weekendMinutes ?: 0,
            )

            Spacer(Modifier.height(Layout.inlineGap))

            ElmDistributionLegend(
                regularMinutes = report?.regularMinutes ?: 0,
                overtimeMinutes = report?.overtimeMinutes ?: 0,
                weekendMinutes = report?.weekendMinutes ?: 0,
            )
        }

        if (!hasRate) {
            Spacer(Modifier.height(Layout.rowGap))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.dashboard_no_rate_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSetRate) {
                    Text(
                        stringResource(R.string.dashboard_no_rate_action),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(Layout.rowGap))

        // Its own row, below the legend.
        //
        // It used to sit beside the legend in a SpaceBetween row, which put it in
        // the wrong place twice over: centred against a three-row legend it landed
        // level with the middle row and read as part of "Overtime", and because
        // every legend row is itself full-width SpaceBetween, the row's hours were
        // pushed right up against it — "0.0hView full report" with no gap at all.
        //
        // This is the whole card's action (the card is clickable; the label is what
        // TalkBack announces for it), so it belongs at the end of the card, not
        // inside its contents. End-aligned with a chevron to match the right-hand
        // column the header count, the pay figure and every legend row already form.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = openReportLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(Spacing.s2))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Spacing.s18).mirrorInRtl(),
            )
        }
    }
}




// â”€â”€ Recent shifts â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun RecentShiftsSection(
    recentShifts: List<Shift>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ElmSectionHeader(title = stringResource(R.string.dashboard_recent_shifts))
        Spacer(Modifier.height(10.dp))
        if (recentShifts.isEmpty()) {
            Text(
                text  = stringResource(R.string.dashboard_no_completed_shifts),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ElmCard {
                recentShifts.forEachIndexed { index, shift ->
                    RecentShiftRow(
                        shift = shift,
                        showDivider = index < recentShifts.lastIndex,
                        modifier = Modifier.auroraEnter(index = index),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentShiftRow(
    shift: Shift,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
) {
    val zone          = LocalWorkZone.current
    val dateFormatter = rememberShiftDateFormatter()
    val timeFormatter = rememberWallTimeFormatter()
    val dateText      = shift.startTime.atZone(zone).format(dateFormatter)
    val startText     = shift.startTime.atZone(zone).format(timeFormatter)
    val endText       = shift.endTime?.atZone(zone)?.format(timeFormatter) ?: "-"
    val durationText = ShiftDurationCalculator.netMinutes(shift)
        ?.let { durationText(it) } ?: "-"

    val stripeColor = if (shift.isSpecialDay) AuroraPlum else AuroraIndigo.copy(alpha = 0.35f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier              = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(stripeColor))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text       = dateText,
                        style      = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color      = MaterialTheme.colorScheme.onSurface,
                    )
                    if (shift.isSpecialDay) {
                        Text(
                            text  = stringResource(R.string.dashboard_special_day_suffix),
                            style = MaterialTheme.typography.labelSmall,
                            color = auroraWeekendInk(),
                        )
                    }
                }
                Text(
                    text  = stringResource(R.string.dashboard_shift_time_range, startText, endText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text       = durationText,
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.primary,
            )
        }
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        }
    }
}

// â”€â”€ Edit start time dialog â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun EditStartTimeDialog(
    currentStartTime: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
    onConfirm: (Instant) -> Unit,
    onDismiss: () -> Unit,
) {
    // Work timezone, not device timezone: an entered wall-clock time must land
    // on the same work-day the rest of the app groups this shift into.
    val zonedStart = currentStartTime.atZone(zone)

    fun candidateFor(hour: Int, minute: Int): Instant =
        LocalDateTime.of(zonedStart.toLocalDate(), LocalTime.of(hour, minute))
            .atZone(zone).toInstant()

    AppTimePickerDialog(
        initialHour = zonedStart.hour,
        initialMinute = zonedStart.minute,
        title = stringResource(R.string.dashboard_edit_start_time),
        confirmLabel = stringResource(R.string.dashboard_save),
        cancelLabel = stringResource(R.string.dashboard_cancel),
        onConfirm = { hour, minute -> onConfirm(candidateFor(hour, minute)) },
        onDismiss = onDismiss,
        confirmEnabled = { hour, minute -> !candidateFor(hour, minute).isAfter(Instant.now()) },
        supportingContent = { hour, minute ->
            if (candidateFor(hour, minute).isAfter(Instant.now())) {
                Text(
                    stringResource(R.string.dashboard_start_time_future_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
    )
}

// â”€â”€ Helpers â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

@Composable
private fun formatInstantTime(instant: Instant): String =
    instant.atZone(LocalWorkZone.current).format(rememberWallTimeFormatter())

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun DashboardScreenPreview() {
    ElmTrackrTheme {
        DashboardError("preview only")
    }
}

/** Renders the dashboard ready state for screenshot / UI tests. */
@Composable
internal fun DashboardReadyPreview(
    state: DashboardUiState.Ready,
    modifier: Modifier = Modifier,
    onNavigateToReports: () -> Unit = {},
    shiftRecap: DashboardViewModel.ShiftRecap? = null,
    onOpenShift: (String) -> Unit = {},
    onSetRate: () -> Unit = {},
    holidayPackPromo: HolidayPackPromoUi? = null,
    holidayPackShowsFree: Boolean = false,
    orbitCard: OrbitDashboardCardUi? = null,
) {
    DashboardReady(
        state = state,
        shiftRecap = shiftRecap,
        onOpenShift = onOpenShift,
        onSetRate = onSetRate,
        holidayPackPromo = holidayPackPromo,
        holidayPackShowsFree = holidayPackShowsFree,
        orbitCard = orbitCard,
        onClockIn = {},
        onClockOut = {},
        onEditStartTime = { _, _ -> },
        onNavigateToReports = onNavigateToReports,
        onSelectTask = {},
        onSelectWorkProfile = {},
        onManageTasks = {},
        showFirstClockInCelebration = false,
        onDismissFirstClockInCelebration = {},
    )
}

@Composable
private fun DashboardError(message: String) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Text(
            stringResource(R.string.dashboard_error_message, message),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/**
 * The goal a Stats-for-nerds face scales against when none is configured.
 *
 * Eight hours, matching `UserSettings.DEFAULT_DAILY_OT_MINUTES`. A face needs a
 * denominator to draw a gauge or a grid against, and zero would render an empty
 * instrument rather than an eight-hour one.
 */
private const val DEFAULT_FACE_GOAL_MINUTES = 480

/** "HH:MM:SS", the format the shared elapsed display shows. */
private fun elapsedReadingText(elapsedSeconds: Long): String {
    val seconds = elapsedSeconds.coerceAtLeast(0)
    return "%02d:%02d:%02d".format(java.util.Locale.ROOT, seconds / 3600, (seconds / 60) % 60, seconds % 60)
}
