package com.elmtrackr.app.ui.dashboard

import com.elmtrackr.app.R
import com.elmtrackr.app.ui.common.UserFacingError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elmtrackr.app.data.local.preferences.FeatureDiscoveryPreferences
import com.elmtrackr.app.data.local.preferences.SetupChecklistPreferences
import com.elmtrackr.app.data.repository.CompensationProfilesRepository
import com.elmtrackr.app.data.repository.PremiumProfilesRepository
import com.elmtrackr.app.domain.MonthlyReportBuilder
import com.elmtrackr.app.domain.employeePaidOnly
import com.elmtrackr.app.domain.PayrollCalculator
import com.elmtrackr.app.domain.compensation.ShiftCompensationHelper
import com.elmtrackr.app.domain.dashboard.isRefundReminderDismissed
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.MonthlyReport
import com.elmtrackr.app.domain.model.Project
import com.elmtrackr.app.domain.model.Shift
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.model.UserSettings
import com.elmtrackr.app.domain.projects.PaidProjectsDiscovery
import com.elmtrackr.app.domain.projects.ProjectClockInOptions
import com.elmtrackr.app.domain.projects.ProjectDashboardSummary
import com.elmtrackr.app.domain.projects.ProjectDashboardSummaryBuilder
import com.elmtrackr.app.domain.repository.ProjectsRepository
import com.elmtrackr.app.domain.setup.SetupChecklist
import com.elmtrackr.app.domain.setup.SetupChecklistInputs
import com.elmtrackr.app.domain.setup.SetupStep
import com.elmtrackr.app.domain.RefundPolicy
import com.elmtrackr.app.review.ReviewPromptRecorder
import com.elmtrackr.app.widget.WidgetPinInspector
import com.elmtrackr.app.domain.repository.AuthRepository
import com.elmtrackr.app.domain.repository.ReportsRepository
import com.elmtrackr.app.domain.repository.SettingsRepository
import com.elmtrackr.app.domain.repository.ShiftsRepository
import com.elmtrackr.app.domain.repository.TasksRepository
import com.elmtrackr.app.domain.tasks.TaskClockInHelper
import com.elmtrackr.app.domain.tasks.TaskHabitSuggestionBuilder
import com.elmtrackr.app.domain.tasks.TaskSuggestionReason
import com.elmtrackr.app.domain.tasks.TaskSorting
import com.elmtrackr.app.domain.time.WorkTimezone
import com.elmtrackr.app.data.clockfaces.ClockFacePackInstallResult
import com.elmtrackr.app.data.clockfaces.ClockFacePackInstaller
import com.elmtrackr.app.data.orbit.OrbitEntryPointState
import com.elmtrackr.app.data.orbit.OrbitEntryPoints
import com.elmtrackr.app.data.seasonal.SeasonalFeatureFlag
import com.elmtrackr.app.domain.seasonal.SeasonalTheme
import com.elmtrackr.app.domain.whatsnew.WHATS_NEW_RELEASE
import com.elmtrackr.app.domain.whatsnew.WhatsNewInputs
import com.elmtrackr.app.domain.whatsnew.resolveWhatsNew
import com.elmtrackr.app.domain.whatsnew.shouldRetireSilently
import com.elmtrackr.app.ui.settings.ClockFacePacks
import com.elmtrackr.app.ui.whatsnew.WhatsNewDetails
import com.elmtrackr.app.ui.whatsnew.WhatsNewSession
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import com.elmtrackr.app.ui.orbit.OrbitDashboardCardUi
import com.elmtrackr.app.ui.orbit.orbitDashboardCard
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.di.ComputationDispatcher
import com.elmtrackr.app.ui.seasonal.deviceToday
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val shiftsRepository: ShiftsRepository,
    private val settingsRepository: SettingsRepository,
    private val reportsRepository: ReportsRepository,
    private val authRepository: AuthRepository,
    private val compensationProfilesRepository: CompensationProfilesRepository,
    private val tasksRepository: TasksRepository,
    private val appPreferences: com.elmtrackr.app.data.local.preferences.AppPreferencesStore,
    private val premiumProfilesRepository: PremiumProfilesRepository,
    private val setupPreferences: SetupChecklistPreferences,
    private val widgetPinInspector: WidgetPinInspector,
    private val projectsRepository: ProjectsRepository,
    private val featureDiscoveryPreferences: FeatureDiscoveryPreferences,
    private val reviewPromptRecorder: ReviewPromptRecorder,
    // Injected so tests can run the payroll transform on their own test dispatcher;
    // production keeps it off the main thread (see flowOn below).
    @ComputationDispatcher
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    // Nullable with a default only so tests that do not exercise sync need not build
    // one; Hilt always provides it.
    private val syncRepository: com.elmtrackr.app.data.sync.SyncRepository? = null,
    // Nullable with a default for the same reason. Without one the Holiday-pack
    // nudge is simply never offered.
    private val clockFacePackInstaller: ClockFacePackInstaller? = null,
    /**
     * The calendar, for "is it December?" — see [CalendarClock]. Exposed so the
     * screen can re-read the date each time it is resumed, as the season does.
     */
    @CalendarClock val calendarClock: Clock = Clock.systemUTC(),
    // Nullable with a default like the installer above. Without it the dashboard
    // never offers Orbit.
    private val orbitEntryPoints: OrbitEntryPoints? = null,
    // Nullable with a default for the tests that are not about "What's new". Without
    // it no launch is ever "for an action" and nothing is told to the activity.
    private val whatsNewSession: WhatsNewSession? = null,
    private val seasonalFlag: SeasonalFeatureFlag = SeasonalFeatureFlag(),
) : ViewModel() {

    /**
     * A sync problem the user needs to act on, or null — which includes every
     * ordinary offline moment. See [SyncAttention].
     */
    val syncAttention: StateFlow<SyncAttention?> =
        authRepository.observeCurrentProfile()
            .flatMapLatest { profile ->
                val repo = syncRepository
                if (profile == null || repo == null) return@flatMapLatest flowOf(null)
                combine(repo.observeSyncHealth(profile.id), repo.observeLastSyncStatus()) { health, status ->
                    SyncAttention.of(health, status)
                }
            }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _refreshNonce = MutableStateFlow(0)
    private val _showFirstClockInCelebration = MutableStateFlow(false)
    private val _selectedTaskId = MutableStateFlow<String?>(null)

    /**
     * The work profile the next clock-in books to. Null means "the default one",
     * which is what a single-job user always gets and never has to choose.
     */
    private val _selectedWorkProfileId = MutableStateFlow<String?>(null)
    private val _suggestedTaskId = MutableStateFlow<String?>(null)
    private val _showSuggestedNow = MutableStateFlow(false)
    private val _suggestionReason = MutableStateFlow<TaskSuggestionReason?>(null)
    private val _selectedCompensationSource = MutableStateFlow(CompensationSource.EMPLOYEE)
    private val _selectedProjectId = MutableStateFlow<String?>(null)
    private val _projectClockInNote = MutableStateFlow("")

    val showFirstClockInCelebration: StateFlow<Boolean> = _showFirstClockInCelebration

    /**
     * Clockable projects, or empty when Paid Projects is off. Projects stay stored
     * while the feature is disabled, so this gates on the flag rather than on
     * whether any project exists.
     */
    private val clockableProjects: StateFlow<List<Project>> =
        authRepository.observeCurrentProfile()
            .flatMapLatest { profile ->
                if (profile == null) return@flatMapLatest flowOf(emptyList())
                settingsRepository.observeSettings(profile.id).flatMapLatest { settings ->
                    if (settings?.featuresPaidProjects != true) {
                        flowOf(emptyList())
                    } else {
                        projectsRepository.observeProjects(profile.id)
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The project an active project shift belongs to, together with that project's
     * other shifts. Null for hourly work, which is what keeps the project panel
     * off the dashboard for an ordinary punch.
     *
     * Deliberately *not* projected here. The projected rate and budget move with
     * the clock, and a ticking flow in a ViewModel never reaches quiescence; the
     * card owns its own tick, next to the elapsed-time timer that already exists
     * for the same reason.
     */
    private val activeProjectState: StateFlow<ActiveProjectState?> =
        authRepository.observeCurrentProfile()
            .flatMapLatest { profile ->
                if (profile == null) return@flatMapLatest flowOf(null)
                shiftsRepository.observeActiveShift(profile.id).flatMapLatest { activeShift ->
                    val projectId = activeShift?.takeIf { it.isProjectTime }?.projectId
                        ?: return@flatMapLatest flowOf(null)
                    combine(
                        projectsRepository.observeProject(projectId),
                        shiftsRepository.observeShiftsForProject(profile.id, projectId),
                    ) { project, projectShifts ->
                        project?.let { ActiveProjectState(it, projectShifts) }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private data class ActiveProjectState(
        val project: Project,
        val projectShifts: List<Shift>,
    )

    /**
     * The dashboard's project block, or null while Paid Projects is off — which is
     * what leaves the existing dashboard exactly as it was.
     *
     * Nothing here is combined with the hourly pay summary. They are different
     * accounting bases and the card labels them separately.
     */
    private val projectDashboardSummary: StateFlow<ProjectDashboardSummary?> =
        authRepository.observeCurrentProfile()
            .flatMapLatest { profile ->
                if (profile == null) return@flatMapLatest flowOf(null)
                settingsRepository.observeSettings(profile.id).flatMapLatest { settings ->
                    if (settings?.featuresPaidProjects != true) {
                        flowOf(null)
                    } else {
                        val zone = WorkTimezone.zoneFor(settings)
                        combine(
                            projectsRepository.observeProjects(profile.id),
                            projectsRepository.observeAllBillingRecords(profile.id),
                            projectsRepository.observeAllPayments(profile.id),
                            shiftsRepository.observeShifts(profile.id),
                        ) { projects, records, payments, shifts ->
                            val today = LocalDate.now(zone)
                            val timeByProject = com.elmtrackr.app.domain.projects.ProjectMetrics
                                .timeSummaries(shifts.filter { it.isProjectTime })
                            ProjectDashboardSummaryBuilder.build(
                                summaries = projects.map { project ->
                                    com.elmtrackr.app.domain.projects.ProjectMetrics.summarize(
                                        project = project,
                                        shifts = emptyList(),
                                        billingRecords = records,
                                        payments = payments,
                                        today = today,
                                        timeSummary = timeByProject[project.id]
                                            ?: com.elmtrackr.app.domain.projects.ProjectTimeSummary(),
                                    )
                                },
                                billingRecords = records,
                                payments = payments,
                                today = today,
                            )
                        }
                    }
                }
            }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val paidProjectsWizardDismissed = featureDiscoveryPreferences.preferences
        .map { it.paidProjectsDiscoveryDismissed }
        .distinctUntilChanged()

    private val refundReminderDismissedMonth = featureDiscoveryPreferences.preferences
        .map { it.refundReminderDismissedMonth }
        .distinctUntilChanged()

    // ── Holiday-pack nudge ────────────────────────────────────────────────────

    /** Where the nudge stands in this session. Not persisted: see [HolidayPackPromo]. */
    enum class HolidayPackPromoStatus { OFFER, FAILED, ADDED }

    /**
     * What the dashboard knows about the Holiday pack, short of the two things it
     * reads at the point of use: today's date and the selected face.
     *
     * @property storedPacks the packs stored as installed on this device.
     * @property dismissedYear the raw stored year the nudge was dismissed in.
     * @property sellsPacks whether any pack still carries a price for this user.
     *   Decides whether the card may say "Free".
     * @property status held in memory only. "Added" is a confirmation for the rest
     *   of this session, and a failed write is worth one retry now, not a warning
     *   that greets the user tomorrow.
     */
    data class HolidayPackPromo(
        val storedPacks: Set<ClockFaceGroup>,
        val dismissedYear: String?,
        val sellsPacks: Boolean,
        val status: HolidayPackPromoStatus,
    )

    private val holidayPackPromoStatus = MutableStateFlow(HolidayPackPromoStatus.OFFER)

    /**
     * Null until the stored packs have been read, and for good when there is no
     * installer. An offer that flashed up for a pack the user already has would be
     * worse than one that arrived a frame late.
     */
    val holidayPackPromo: StateFlow<HolidayPackPromo?> = holidayPackPromoSource()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun holidayPackPromoSource(): Flow<HolidayPackPromo?> {
        val installer = clockFacePackInstaller ?: return flowOf(null)
        return combine(
            installer.storedPacks,
            featureDiscoveryPreferences.preferences
                .map { it.holidayPackPromoDismissedYear }
                .distinctUntilChanged(),
            flow { emit(installer.sellsPacks()) },
            holidayPackPromoStatus,
        ) { stored, dismissedYear, sellsPacks, status ->
            HolidayPackPromo(stored, dismissedYear, sellsPacks, status)
        }
    }

    /**
     * Adds the Holiday pack from the dashboard, through the same installer the
     * store uses. The selected face is left alone.
     */
    fun addHolidayPack() {
        val installer = clockFacePackInstaller ?: return
        viewModelScope.launch {
            holidayPackPromoStatus.value = when (installer.install(ClockFaceGroup.HOLIDAY)) {
                ClockFacePackInstallResult.INSTALLED -> HolidayPackPromoStatus.ADDED
                // A free pack is always entitled, so NOT_ENTITLED should not happen;
                // if it ever does the honest outcome is the same as a failed write.
                ClockFacePackInstallResult.NOT_ENTITLED,
                ClockFacePackInstallResult.FAILED -> HolidayPackPromoStatus.FAILED
            }
        }
    }

    /**
     * Closes the nudge. Before the pack is added that means "not this December",
     * which is stored; after, it only puts the confirmation away.
     */
    fun dismissHolidayPackPromo() {
        if (holidayPackPromoStatus.value == HolidayPackPromoStatus.ADDED) {
            holidayPackPromoStatus.value = HolidayPackPromoStatus.OFFER
            return
        }
        viewModelScope.launch {
            // The device's calendar year, the one the season itself turns on.
            featureDiscoveryPreferences.setHolidayPackPromoDismissedYear(
                deviceToday(calendarClock).year.toString(),
            )
        }
    }

    // ── ElmTrackr Orbit ───────────────────────────────────────────────────────

    private val orbitRefresh = MutableStateFlow(0)

    /**
     * Orbit's card for the promo slot, or null for none. Everything that decides it —
     * the season, eligibility, the Insights setting, the kill switch, what this
     * device remembers — is [OrbitEntryPoints]'; this only turns the answer into
     * what the card prints.
     *
     * Its own flow, like the Holiday pack's: [uiState] would otherwise wait for a
     * year of shifts to be priced before showing the clock.
     */
    val orbitCard: StateFlow<OrbitDashboardCardUi?> = orbitCardSource()
        // Never the reason the dashboard fails: a year that cannot be read is a card
        // that is not shown.
        .catch { emit(null) }
        // Reading the year's inputs maps a year of rows before the build moves to
        // the computation dispatcher itself; none of it belongs on the main thread
        // of the home screen.
        .flowOn(computationDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun orbitCardSource(): Flow<OrbitDashboardCardUi?> {
        val entryPoints = orbitEntryPoints ?: return flowOf(null)
        return authRepository.observeCurrentProfile().flatMapLatest { profile ->
            if (profile == null) {
                flowOf(null)
            } else {
                entryPoints.observe(profile.id, orbitRefresh).map(::orbitDashboardCard)
            }
        }
    }

    /**
     * Reads Orbit's state again. Called when the dashboard is resumed: the date may
     * have moved into or out of the season while the app was away.
     */
    fun refreshOrbit() {
        orbitRefresh.value++
    }

    /** The × on the compact card: put away for the rest of this year's season. */
    fun dismissOrbitCard() {
        val entryPoints = orbitEntryPoints ?: return
        val year = orbitCard.value?.year ?: return
        viewModelScope.launch { entryPoints.dismissDashboardCard(year) }
    }

    // ── "What's new" ──────────────────────────────────────────────────────────

    /**
     * Whether this visit to the app began with, or was joined by, a launch that was
     * for an action.
     *
     * Taken over from [WhatsNewSession] and kept until the app next leaves the
     * foreground. Someone who opened the app from a shortcut is still doing what
     * they came to do well after the dashboard first composed, so the answer must
     * not lapse just because the hand-over has been cleared; and it must lapse when
     * they leave, because coming back from the icon usually resumes this same view
     * model rather than creating another.
     */
    private val launchedForAction = MutableStateFlow(false)

    /** The sequence was closed in this showing; the stored value follows a moment later. */
    private val whatsNewClosed = MutableStateFlow(false)
    private val whatsNewPackAdding = MutableStateFlow(false)
    private val whatsNewPackAdded = MutableStateFlow(false)
    private val whatsNewPackFailed = Channel<Unit>(Channel.CONFLATED)

    /** Emits each time adding the Holiday pack from card 2 did not work. */
    val whatsNewPackFailures: Flow<Unit> = whatsNewPackFailed.receiveAsFlow()

    /**
     * Set once the Paid Projects wizard has been up in this visit. If both are due
     * the wizard goes first and "What's new" follows on the next launch — not the
     * moment the wizard is dismissed. Like [launchedForAction], it is let go when the
     * app leaves the foreground: the next launch usually resumes this view model.
     */
    private val paidProjectsWizardShown = MutableStateFlow(false)

    /** Whether Orbit can be introduced, once that has been worked out. */
    private class OrbitAnswer(val state: OrbitEntryPointState?)

    /**
     * Asked only while the sequence is still due. Finding out prices the year, and
     * there is no reason to do that on every dashboard for the rest of time for a
     * card that will never be shown again.
     */
    private val whatsNewOrbit: StateFlow<OrbitAnswer?> = featureDiscoveryPreferences.preferences
        .map { it.whatsNewSeenRelease != WHATS_NEW_RELEASE }
        .distinctUntilChanged()
        .mapLatest { due ->
            val state = if (due) {
                // A year that cannot be read is a year that cannot be introduced.
                runCatching { orbitEntryPoints?.current(always = true) }.getOrNull()
            } else {
                null
            }
            OrbitAnswer(state)
        }
        .flowOn(computationDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** What the sequence depends on that the dashboard's own state does not carry. */
    private data class WhatsNewFacts(
        val seenRelease: String?,
        val seasonalTouchesEnabled: Boolean,
        /** Null when there is no installer, and so no pack to offer. */
        val storedPacks: Set<ClockFaceGroup>?,
        val orbitIntroducible: Boolean,
        val launchedForAction: Boolean,
        val wizardShown: Boolean,
        val closed: Boolean,
        /** Card 2's Add was tapped in this showing; the card stays while it is answered. */
        val packPinned: Boolean,
    )

    /**
     * Null until everything is known, and null again if any of it cannot be read.
     * Deciding on half an answer would either flash the sequence at someone who has
     * the pack already or, worse, retire it for good without having shown it.
     */
    private val whatsNewFacts: Flow<WhatsNewFacts?> = combine(
        featureDiscoveryPreferences.preferences
            .map { it.whatsNewSeenRelease to it.seasonalTouchesEnabled }
            .distinctUntilChanged(),
        clockFacePackInstaller?.storedPacks ?: flowOf(null),
        whatsNewOrbit.filterNotNull(),
        combine(launchedForAction, paidProjectsWizardShown) { forAction, wizardShown -> forAction to wizardShown },
        combine(whatsNewClosed, whatsNewPackAdding, whatsNewPackAdded) { closed, adding, added ->
            closed to (adding || added)
        },
    ) { (seenRelease, seasonalTouches), storedPacks, orbit, (forAction, wizardShown), (closed, packPinned) ->
        WhatsNewFacts(
            seenRelease = seenRelease,
            seasonalTouchesEnabled = seasonalTouches,
            storedPacks = storedPacks,
            orbitIntroducible = orbit.state?.introducible == true,
            launchedForAction = forAction,
            wizardShown = wizardShown,
            closed = closed,
            packPinned = packPinned,
        ) as WhatsNewFacts?
    }
        // The dashboard does not wait for this: it is Ready with no sequence until
        // the facts are in.
        .onStart { emit(null) }
        .catch { emit(null) }

    /** What the dialog shows beyond which cards: see [WhatsNewDetails]. */
    val whatsNewDetails: StateFlow<WhatsNewDetails> = combine(
        whatsNewOrbit,
        whatsNewPackAdded,
        whatsNewPackAdding,
        flow { emit(clockFacePackInstaller?.sellsPacks() == true) }.catch { emit(false) },
    ) { orbit, added, adding, sellsPacks ->
        WhatsNewDetails(
            orbitYear = orbit?.state?.seasonYear,
            packAdded = added,
            packAdding = adding,
            showFreeBadge = sellsPacks,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WhatsNewDetails())

    private fun withWhatsNew(state: DashboardUiState, facts: WhatsNewFacts?): DashboardUiState {
        if (state !is DashboardUiState.Ready) return state
        // Remembered from the moment the wizard is up, whether or not the facts are
        // in yet. Setting it re-runs this with the value set, which is the point.
        if (state.showPaidProjectsWizard) paidProjectsWizardShown.value = true
        if (facts == null) return state

        val installed = facts.storedPacks == null ||
            ClockFaceGroup.HOLIDAY in ClockFacePacks.available(facts.storedPacks, state.settings.clockStyle)
        val inputs = WhatsNewInputs(
            // Closing takes effect at once; the stored value catches up.
            seenRelease = if (facts.closed) WHATS_NEW_RELEASE else facts.seenRelease,
            onboardingCompleted = state.settings.onboardingCompleted,
            shiftRunning = state.activeShift != null,
            launchedForAction = facts.launchedForAction,
            otherDialogVisible = state.showPaidProjectsWizard || facts.wizardShown,
            // The device's date and the build's switch, as the decor itself reads them.
            seasonInProgress = SeasonalTheme.seasonInProgress(deviceToday(calendarClock), seasonalFlag.enabled) != null,
            seasonalTouchesEnabled = facts.seasonalTouchesEnabled,
            // A pack added from card 2 is installed by the time the card says so.
            // That must not take the card away from under "Added to your faces".
            holidayPackInstalled = installed && !facts.packPinned,
            orbitAvailable = facts.orbitIntroducible,
        )
        // Nothing in this release applies to this user: there is nothing to show
        // them, now or later.
        if (shouldRetireSilently(inputs)) markWhatsNewSeen()
        return state.copy(whatsNewCards = resolveWhatsNew(inputs))
    }

    /**
     * Records the release as seen on this device. Every way out of the sequence
     * ends here — Skip, Close, Later, Open my Orbit, the last card's button, Back on
     * the first card — and so does having nothing to show.
     */
    fun markWhatsNewSeen() {
        whatsNewClosed.value = true
        viewModelScope.launch {
            // A write that fails leaves the release unrecorded, and the sequence
            // comes back on a later launch: once too often, never lost.
            runCatching { featureDiscoveryPreferences.setWhatsNewSeenRelease(WHATS_NEW_RELEASE) }
        }
    }

    /**
     * Card 2's "Add Holiday pack": the same installer the store and the dashboard
     * nudge use, which never changes the selected face.
     */
    fun addWhatsNewPack() {
        val installer = clockFacePackInstaller ?: return
        if (whatsNewPackAdding.value || whatsNewPackAdded.value) return
        whatsNewPackAdding.value = true
        viewModelScope.launch {
            when (installer.install(ClockFaceGroup.HOLIDAY)) {
                ClockFacePackInstallResult.INSTALLED -> whatsNewPackAdded.value = true
                // A free pack is always entitled; if it ever is not, the honest
                // outcome is the same as a write that failed.
                ClockFacePackInstallResult.NOT_ENTITLED,
                ClockFacePackInstallResult.FAILED -> whatsNewPackFailed.trySend(Unit)
            }
            whatsNewPackAdding.value = false
        }
    }

    /**
     * The sequence came up, or went away. The activity holds its update prompt back
     * while it is up, and no review is asked for in a session that showed it.
     */
    fun onWhatsNewVisibilityChanged(visible: Boolean) {
        whatsNewSession?.setDialogVisible(visible)
        if (visible) reviewPromptRecorder.noteWhatsNewShown()
    }

    private data class RawData(
        val activeShift: Shift?,
        val report: MonthlyReport?,
        val settings: UserSettings?,
        /** The reported month, and only it. */
        val monthShifts: List<Shift>,
        val recentShifts: List<Shift>,
        val profiles: List<com.elmtrackr.app.domain.model.CompensationProfile>,
        val activeTasks: List<Task>,
        val premiumProfiles: List<com.elmtrackr.app.domain.model.PremiumProfile> = emptyList(),
        /**
         * The month plus the tail of the pay week containing the 1st. Used only to
         * accumulate prior minutes toward the weekly overtime threshold — never
         * reported, counted or displayed.
         */
        val payContextShifts: List<Shift> = emptyList(),
    )

    val uiState: StateFlow<DashboardUiState> = _refreshNonce
        .flatMapLatest {
            authRepository.observeCurrentProfile().flatMapLatest { profile ->
            if (profile == null) return@flatMapLatest flowOf(DashboardUiState.Loading)
            combine(
                combine(
                    shiftsRepository.observeActiveShift(profile.id),
                    settingsRepository.observeSettings(profile.id),
                ) { activeShift, settings -> activeShift to settings }
                    .flatMapLatest { (activeShift, settings) ->
                        if (settings == null) {
                            flowOf(RawData(null, null, null, emptyList(), emptyList(), emptyList(), emptyList()))
                        } else {
                            val zone = WorkTimezone.zoneFor(settings)
                            val today = LocalDate.now(zone)
                            // The month plus the tail of the pay week containing the
                            // 1st. One query, a handful of extra rows, and the weekly
                            // overtime allowance no longer restarts at zero mid-week.
                            // RawData.monthShifts is filtered back to the month below.
                            shiftsRepository.observeShiftsForPayContext(
                                    profile.id,
                                    today.year,
                                    today.monthValue,
                                    zone,
                                    MonthlyReportBuilder.defaultWeekStartDay(settings),
                                ).map { contextShifts ->
                                // The report is built further down, once the profile list
                                // has arrived. Building it here resolved overtime
                                // thresholds against the legacy settings fields because
                                // profiles are combined in a later stage — the report's
                                // hours then disagreed with the pay figure beside them.
                                RawData(
                                    activeShift = activeShift,
                                    report = null,
                                    settings = settings,
                                    monthShifts = MonthlyReportBuilder.filterByMonth(
                                        contextShifts, today.year, today.monthValue, settings,
                                    ),
                                    recentShifts = emptyList(),
                                    profiles = emptyList(),
                                    activeTasks = emptyList(),
                                    payContextShifts = contextShifts,
                                )
                            }
                        }
                    },
                compensationProfilesRepository.observeProfiles(profile.id),
            ) { raw, profiles ->
                raw.copy(profiles = profiles)
            }.combine(shiftsRepository.observeRecentCompletedShifts(profile.id, 5)) { raw, recentShifts ->
                raw.copy(recentShifts = recentShifts)
            }.combine(tasksRepository.observeActiveTasks(profile.id)) { raw, activeTasks ->
                raw.copy(activeTasks = activeTasks)
            }.combine(premiumProfilesRepository.observeProfiles(profile.id)) { raw, premiumProfiles ->
                raw.copy(premiumProfiles = premiumProfiles)
            }.combine(flowOf(profile)) { raw, currentProfile ->
                if (raw.settings == null) {
                    DashboardUiState.Loading
                } else {
                val completedMonthShifts = raw.monthShifts.filter { it.isCompleted }
                val workZone = WorkTimezone.zoneFor(raw.settings)
                // Same day-total definition as the widget/Wear surfaces, so the
                // dashboard progress ring agrees with them on multi-shift days —
                // except that project time is excluded here. The ring turns over at
                // the daily overtime threshold, and an overtime state is a pay
                // classification, so project hours must not trip it; the widget and
                // Wear surfaces show raw tracked hours and are unaffected.
                val todayCompletedMinutes = completedMonthShifts
                    .employeePaidOnly()
                    .filter { it.startTime.atZone(workZone).toLocalDate() == LocalDate.now(workZone) }
                    .sumOf { com.elmtrackr.app.domain.ShiftDurationCalculator.netMinutes(it) ?: 0 }
                val paySummary = raw.settings
                    .takeIf { settings ->
                        (settings.hourlyRate ?: 0.0) > 0.0 ||
                            raw.profiles.any { (it.baseHourlyRate ?: 0.0) > 0.0 }
                    }
                    ?.let {
                        PayrollCalculator.sumMonthlyPay(
                            completedMonthShifts, it, raw.profiles, raw.premiumProfiles,
                            contextShifts = raw.payContextShifts,
                        )
                    }
                // Built here, beside the pay summary, so both read the same profiles and
                // the same pay-week context; the card's hours and money cannot describe
                // different thresholds.
                val monthToday = LocalDate.now(workZone)
                val monthlyReport = MonthlyReportBuilder.buildMonthlyReport(
                    year = monthToday.year,
                    month = monthToday.monthValue,
                    shifts = raw.monthShifts,
                    settings = raw.settings,
                    profiles = raw.profiles,
                    premiumProfiles = raw.premiumProfiles,
                    contextShifts = raw.payContextShifts,
                )
                DashboardUiState.Ready(
                    activeShift = raw.activeShift,
                    monthlyReport = monthlyReport,
                    settings = raw.settings,
                    profiles = raw.profiles,
                    activeTasks = raw.activeTasks,
                    selectedWorkProfileId = resolveWorkProfileId(raw.profiles, raw.settings),
                    selectedTaskId = _selectedTaskId.value,
                    suggestedTaskId = _suggestedTaskId.value,
                    showSuggestedNow = _showSuggestedNow.value,
                    suggestionReason = _suggestionReason.value,
                    recentShifts = raw.recentShifts,
                    displayName = currentProfile.fullName,
                    todayCompletedMinutes = todayCompletedMinutes,
                    unresolvedRefundCount = if (raw.settings.featuresTravelRefunds == true) {
                        val zone = WorkTimezone.zoneFor(raw.settings)
                        RefundPolicy.countUnresolved(raw.monthShifts, zone)
                    } else 0,
                    paySummary = paySummary,
                    premiumProfiles = raw.premiumProfiles,
                ) as DashboardUiState
                }
            }
        }
        }
        // The transform above runs the month's payroll: sumMonthlyPay plus
        // MonthlyReportBuilder over every completed shift of the month, which in the
        // Israeli engine walks each shift minute by minute and re-classifies every
        // prior shift of the week for every shift. Without flowOn that ran in the
        // stateIn coroutine — viewModelScope, so Dispatchers.Main.immediate — on the
        // app's home screen, at startup and again on every shift, settings or sync
        // emission. ReportsViewModel already moved the same computation off the main
        // thread for the same reason; this is the other caller of it.
        //
        // Placed here so only the payroll transform moves: the state combines below
        // are field copies, and they keep collecting wherever stateIn puts them.
        .flowOn(computationDispatcher)
        .combine(_selectedWorkProfileId) { state, requested ->
            when (state) {
                is DashboardUiState.Ready -> {
                    val profileId = resolveWorkProfileId(state.profiles, state.settings, requested)
                    state.copy(
                        selectedWorkProfileId = profileId,
                        activeTasks = tasksForProfile(state.activeTasks, profileId, state.profiles),
                    )
                }
                else -> state
            }
        }
        .combine(_selectedTaskId) { state, selectedTaskId ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(
                    // A task belongs to one job, so a selection that is not in the
                    // narrowed list is dropped rather than carried into a clock-in
                    // against the wrong profile.
                    selectedTaskId = selectedTaskId?.takeIf { id -> state.activeTasks.any { it.id == id } },
                )
                else -> state
            }
        }
        .combine(_suggestedTaskId) { state, suggestedTaskId ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(suggestedTaskId = suggestedTaskId)
                else -> state
            }
        }
        .combine(_showSuggestedNow) { state, showSuggestedNow ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(showSuggestedNow = showSuggestedNow)
                else -> state
            }
        }
        .combine(_suggestionReason) { state, reason ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(suggestionReason = reason)
                else -> state
            }
        }
        .combine(clockableProjects) { state, projects ->
            when (state) {
                is DashboardUiState.Ready ->
                    state.copy(projectOptions = ProjectClockInOptions.options(projects))
                else -> state
            }
        }
        .combine(
            combine(
                _selectedCompensationSource,
                _selectedProjectId,
                _projectClockInNote,
            ) { source, projectId, note -> Triple(source, projectId, note) },
        ) { state, (source, projectId, note) ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(
                    // A selection the user can no longer act on is not shown as
                    // chosen: the selector falls back to hourly work.
                    selectedCompensationSource = if (state.canSelectProjectTime) {
                        source
                    } else {
                        CompensationSource.EMPLOYEE
                    },
                    selectedProjectId = projectId?.takeIf { id ->
                        state.projectOptions.any { it.projectId == id }
                    },
                    projectClockInNote = note,
                )
                else -> state
            }
        }
        .combine(activeProjectState) { state, active ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(
                    activeProject = active?.project,
                    activeProjectShifts = active?.projectShifts.orEmpty(),
                )
                else -> state
            }
        }
        .combine(projectDashboardSummary) { state, projectSummary ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(projectSummary = projectSummary)
                else -> state
            }
        }
        .combine(paidProjectsWizardDismissed) { state, dismissed ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(
                    showPaidProjectsWizard = PaidProjectsDiscovery.shouldShow(
                        onboardingCompleted = state.settings.onboardingCompleted,
                        paidProjectsEnabled = state.settings.featuresPaidProjects,
                        dismissed = dismissed,
                    ),
                )
                else -> state
            }
        }
        // Compared in the work zone, like the refund count itself: a user whose
        // work month has already turned over should see the next month's reminder,
        // not the previous one's dismissal.
        .combine(refundReminderDismissedMonth) { state, dismissedMonth ->
            when (state) {
                is DashboardUiState.Ready -> state.copy(
                    refundReminderDismissed = isRefundReminderDismissed(
                        storedMonth = dismissedMonth,
                        month = YearMonth.now(WorkTimezone.zoneFor(state.settings)),
                    ),
                )
                else -> state
            }
        }
        // After the wizard's own flag, which this reads: the two must never be up
        // together.
        .combine(whatsNewFacts) { state, facts -> withWhatsNew(state, facts) }
        .catch { e ->
        emit(DashboardUiState.Error(UserFacingError.message(e, R.string.error_generic)))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState.Loading,
    )

    /**
     * What today has earned so far, priced by the payroll engine.
     *
     * Exists for the Stats-for-nerds faces, which are the only faces that print an
     * amount. A separate flow from [uiState] on purpose: the sole time-varying input is
     * the running shift's end time, so this reprices one shift a minute instead of
     * rebuilding the whole dashboard state on a ticker.
     *
     * **A minute, not a second.** These faces print `HH:MM` beside the money, so minute
     * cadence is the resolution the reader actually sees. Repricing per second would put
     * a payroll walk on the frame budget sixty times a minute to move a digit nobody
     * reads that closely.
     *
     * **The running shift is priced as if it ended now.** `PayrollCalculator` will not
     * price an open shift — correctly, since it has no duration yet — so a copy is closed
     * at the current instant. That is the only way to get a live figure that still
     * respects rounding, auto-deducted breaks, the minimum-shift floor, overtime tiers
     * and night premiums. `hours × rate` would be quicker and would print a different
     * number on the clock face than the pay card directly beneath it shows, which is
     * exactly the divergence Waves B–E existed to remove.
     *
     * Null means "no rate configured", which the faces render as an absent figure rather
     * than as zero earnings. It is also null on a day worked at two jobs paid in two
     * currencies: a clock face has room for one figure, and there is no honest single
     * figure to give it.
     *
     * The currency travels with the amount. It used to be taken from the month summary,
     * which is null for a month worked in two currencies, and the face then fell back to
     * the account currency — dollars earned today printed with a shekel sign.
     */
    val todayEarnings: StateFlow<TodayEarnings?> = combine(
        uiState,
        minuteTicks(),
    ) { state, _ -> state }
        .map { state ->
            val ready = state as? DashboardUiState.Ready ?: return@map null
            val settings = ready.settings
            val hasRate = (settings.hourlyRate ?: 0.0) > 0.0 ||
                ready.profiles.any { (it.baseHourlyRate ?: 0.0) > 0.0 }
            if (!hasRate) return@map null
            val zone = WorkTimezone.zoneFor(settings)
            val today = LocalDate.now(zone)
            val closedNow = ready.activeShift
                ?.takeIf { it.isEmployeePaid }
                ?.takeIf { it.startTime.atZone(zone).toLocalDate() == today }
                ?.copy(endTime = Instant.now())
            val completedToday = ready.recentShifts
                .filter { it.isEmployeePaid && it.endTime != null }
                .filter { it.startTime.atZone(zone).toLocalDate() == today }
            val priced = completedToday + listOfNotNull(closedNow)
            if (priced.isEmpty()) return@map TodayEarnings(0.0, settings.displayCurrencyCode())
            val todayPay = PayrollCalculator.sumMonthlyPay(
                priced, settings, ready.profiles, ready.premiumProfiles,
                // Today is its own context. A weekly tier needs the week, but this figure
                // answers "what has today earned"; folding the week in would attribute
                // earlier days' overtime to today.
                contextShifts = priced,
            )
            val paid = todayPay.paidByCurrency
            when (paid.size) {
                // Nothing earned yet (the first minutes of a shift): still a zero in the
                // currency the day is being priced in.
                0 -> TodayEarnings(
                    0.0,
                    todayPay.byCurrency.singleOrNull()?.currencyCode ?: settings.displayCurrencyCode(),
                )
                1 -> TodayEarnings(paid.single().totalGross, paid.single().currencyCode)
                else -> null
            }
        }
        .catch { emit(null) }
        .flowOn(computationDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Today's engine-priced earnings and the one currency they are in. See [todayEarnings]. */
    data class TodayEarnings(val amount: Double, val currencyCode: String)

    /** Emits at once, then every minute. See [todayEarnings]. */
    private fun minuteTicks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(60_000)
        }
    }

    init {
        whatsNewSession?.let { session ->
            viewModelScope.launch {
                // The visit ends when the app leaves the foreground, and with it what
                // was holding the sequence back for the visit's sake.
                // drop(1): the count as it stands is not a departure.
                session.visit.drop(1).collect {
                    launchedForAction.value = false
                    paidProjectsWizardShown.value = false
                }
            }
            viewModelScope.launch {
                // Taken over from the activity and cleared there: see launchedForAction.
                // Collected rather than read once, so an action that arrives while
                // this dashboard is alive — a notification tapped with the app in
                // the background — counts as well. Launched after the collector
                // above, so that a departure and a new action are applied in the
                // order they happened.
                session.launchedForAction.collect { forAction ->
                    if (forAction) {
                        launchedForAction.value = true
                        session.consumeLaunchedForAction()
                    }
                }
            }
        }
        viewModelScope.launch {
            val userId = authRepository.getCurrentProfile()?.id ?: return@launch
            val settings = settingsRepository.getSettings(userId) ?: return@launch
            if (settings.onboardingCompleted) {
                compensationProfilesRepository.ensureMigrated(userId)
            }
        }
        viewModelScope.launch {
            // A first-ever punch from the widget or watch can't show the
            // celebration; it leaves a pending marker for this visit instead.
            val prefs = appPreferences.currentPreferences()
            if (prefs.firstClockInCelebrationPending && !prefs.firstClockInCelebrated) {
                appPreferences.setFirstClockInCelebrated(true)
                appPreferences.setFirstClockInCelebrationPending(false)
                _showFirstClockInCelebration.value = true
            }
        }
        viewModelScope.launch {
            authRepository.observeCurrentProfile().flatMapLatest { profile ->
                if (profile == null) return@flatMapLatest flowOf(emptyList<Task>() to emptyList<Shift>())
                combine(
                    tasksRepository.observeActiveTasks(profile.id),
                    shiftsRepository.observeRecentCompletedShifts(profile.id, 60),
                ) { tasks, shifts -> tasks to shifts }
            }.collect { (tasks, shifts) ->
                if (tasks.isEmpty()) {
                    _selectedTaskId.value = null
                    _suggestedTaskId.value = null
                    _showSuggestedNow.value = false
                    _suggestionReason.value = null
                    return@collect
                }
                val current = _selectedTaskId.value
                if (current == null || tasks.none { it.id == current }) {
                    val suggestion = TaskHabitSuggestionBuilder.suggest(tasks, shifts)
                    _selectedTaskId.value = suggestion?.task?.id
                        ?: TaskSorting.byRecency(tasks).firstOrNull()?.id
                    _suggestedTaskId.value = suggestion?.task?.id
                    _showSuggestedNow.value = suggestion?.showSuggestedNow == true
                    _suggestionReason.value = suggestion?.reason
                }
            }
        }
    }

    fun selectTask(taskId: String) {
        _selectedTaskId.value = taskId
        _showSuggestedNow.value = false
        _suggestionReason.value = null
    }

    fun clockIn() {
        viewModelScope.launch {
            val userId = authRepository.getCurrentProfile()?.id ?: return@launch
            val settings = settingsRepository.getSettings(userId) ?: return@launch
            val isFirstClockIn = !shiftsRepository.hasAnyShifts(userId) &&
                !appPreferences.currentPreferences().firstClockInCelebrated
            val defaultProfile = compensationProfilesRepository.ensureMigrated(userId)
            // Read before the tasks: the profile decides which tasks are on offer.
            val profiles = compensationProfilesRepository.getProfiles(userId)
            val workProfileId = resolveWorkProfileId(profiles, settings, _selectedWorkProfileId.value)
                ?: defaultProfile?.id
            val allTasks = tasksRepository.getActiveTasks(userId)
            val tasks = tasksForProfile(allTasks, workProfileId, profiles)
            val selected = tasks.firstOrNull { it.id == _selectedTaskId.value }
                ?: TaskSorting.byRecency(tasks).firstOrNull()
            val taskParams = TaskClockInHelper.paramsFromTask(selected)
            // Falls back to employee-paid work if the feature is off or the picked
            // project is no longer clockable, so a punch is never lost and never
            // becomes project time with no project attached.
            val selection = ProjectClockInOptions.resolve(
                paidProjectsEnabled = settings.featuresPaidProjects == true,
                requested = _selectedCompensationSource.value,
                selectedProjectId = _selectedProjectId.value,
                projects = clockableProjects.value,
            )
            // A new shift makes the previous recap old news.
            _shiftRecap.value = null
            val shift = shiftsRepository.clockIn(
                userId = userId,
                compensationProfileId = workProfileId,
                taskId = taskParams.taskId,
                taskNameSnapshot = taskParams.taskNameSnapshot,
                taskIconSnapshot = taskParams.taskIconSnapshot,
                taskHourlyRateSnapshot = taskParams.taskHourlyRateSnapshot,
                compensationSource = selection.compensationSource,
                projectId = selection.projectId,
                projectNameSnapshot = selection.projectNameSnapshot,
            )
            _projectClockInNote.value.trim().takeIf { it.isNotEmpty() }?.let { note ->
                shiftsRepository.updateShift(shift.copy(notes = note))
            }
            _projectClockInNote.value = ""
            reviewPromptRecorder.noteClockIn()
            selected?.let { tasksRepository.markTaskUsed(userId, it.id) }
            if (isFirstClockIn) {
                appPreferences.setFirstClockInCelebrated(true)
                appPreferences.setFirstClockInCelebrationPending(false)
                _showFirstClockInCelebration.value = true
            }
        }
    }

    /**
     * Picks the work profile the next clock-in books to.
     *
     * The task selection is cleared with it: tasks belong to a job, so keeping one
     * across a switch would offer a task from the profile the user just left.
     */
    fun selectWorkProfile(profileId: String) {
        if (_selectedWorkProfileId.value == profileId) return
        _selectedWorkProfileId.value = profileId
        _selectedTaskId.value = null
    }

    /**
     * The profile in force: the explicit choice while it still exists, then the
     * user's default, then the first profile.
     *
     * Falling through rather than holding a stale id matters after a profile is
     * deleted on another device — the punch lands on a real profile instead of
     * silently carrying no rate.
     */
    private fun resolveWorkProfileId(
        profiles: List<com.elmtrackr.app.domain.model.CompensationProfile>,
        settings: UserSettings?,
        requested: String? = _selectedWorkProfileId.value,
    ): String? = requested?.takeIf { id -> profiles.any { it.id == id } }
        ?: settings?.defaultCompensationProfileId?.takeIf { id -> profiles.any { it.id == id } }
        ?: profiles.firstOrNull { it.isDefault }?.id
        ?: profiles.firstOrNull()?.id

    /**
     * The tasks belonging to [profileId].
     *
     * A task with no profile is shown under the default one rather than hidden:
     * every task created before tasks were scoped to a job has none, and taking
     * an upgrading user's list away would be a worse answer than showing it where
     * they have always seen it.
     */
    private fun tasksForProfile(
        tasks: List<Task>,
        profileId: String?,
        profiles: List<com.elmtrackr.app.domain.model.CompensationProfile>,
    ): List<Task> {
        if (profileId == null) return tasks
        val isDefaultProfile = profiles.firstOrNull { it.id == profileId }?.isDefault == true ||
            profiles.size <= 1
        return tasks.filter { task ->
            task.compensationProfileId == profileId ||
                (task.compensationProfileId == null && isDefaultProfile)
        }
    }

    fun dismissFirstClockInCelebration() {
        _showFirstClockInCelebration.value = false
    }

    /**
     * Retires the v1.2 update wizard for good without touching the feature
     * flag — Paid Projects stays available from Settings → Features.
     */
    fun dismissPaidProjectsWizard() {
        viewModelScope.launch {
            featureDiscoveryPreferences.setPaidProjectsDiscoveryDismissed(true)
        }
    }

    /**
     * Turns Paid Projects on straight from the update wizard and stops the
     * wizard coming back. Only this flag changes: every other setting, and all
     * existing hours and pay data, is left exactly as it was.
     */
    fun enablePaidProjectsFromWizard() {
        viewModelScope.launch {
            val userId = authRepository.getCurrentProfile()?.id ?: return@launch
            val existing = settingsRepository.getSettings(userId) ?: return@launch
            if (!existing.featuresPaidProjects) {
                settingsRepository.saveSettings(
                    existing.copy(featuresPaidProjects = true, updatedAt = Instant.now()),
                )
            }
            featureDiscoveryPreferences.setPaidProjectsDiscoveryDismissed(true)
        }
    }

    /**
     * Silences the refund reminder for the current work month only. Next month's
     * unresolved claims raise it again without the user having to re-enable
     * anything — the alternative, a permanent dismissal, quietly turns a recurring
     * reminder into a one-off.
     */
    fun dismissRefundReminder() {
        viewModelScope.launch {
            val zone = authRepository.getCurrentProfile()?.id
                ?.let { settingsRepository.getSettings(it) }
                ?.let { WorkTimezone.zoneFor(it) }
                ?: ZoneId.systemDefault()
            featureDiscoveryPreferences.setRefundReminderDismissedMonth(
                YearMonth.now(zone).toString(),
            )
        }
    }

    fun clockOut(shiftId: String) {
        viewModelScope.launch {
            val userId = authRepository.getCurrentProfile()?.id ?: return@launch
            val shift = shiftsRepository.getShiftById(shiftId) ?: return@launch
            val settings = settingsRepository.getSettings(userId) ?: return@launch
            val profiles = compensationProfilesRepository.getProfiles(userId)
            // A project shift is paid by the project's fee, so it takes no wage
            // snapshot — one would record rules no calculation will ever read.
            val snapshot = if (shift.isEmployeePaid) {
                ShiftCompensationHelper.buildClockOutSnapshot(shift, settings, profiles)
            } else {
                null
            }
            // Same guard as the notification/Wear paths: the shift can vanish
            // (deleted on another device) between lookup and clock-out.
            val clockedOut = runCatching {
                shiftsRepository.clockOut(shiftId, compensationSnapshot = snapshot)
            }.getOrNull()
            if (clockedOut != null) {
                reviewPromptRecorder.noteShiftCompleted()
            } else {
                reviewPromptRecorder.noteDiscouragingEvent()
            }
            if (clockedOut != null && clockedOut.isProjectTime) {
                _projectShiftSummary.value = buildProjectShiftSummary(userId, clockedOut)
            }
            if (clockedOut != null && clockedOut.isEmployeePaid) {
                // Never let the recap cost the punch: it is computed after the shift is
                // saved, and a failure here leaves the clock-out exactly as it was.
                _shiftRecap.value = runCatching {
                    buildShiftRecap(userId, clockedOut, settings, profiles)
                }.getOrNull()
            }
        }
    }

    /**
     * What the shift that just ended worked and is estimated to earn, shown once on
     * the dashboard after a clock-out from this screen.
     *
     * Not a second calculation. The time comes from the walk both engines price from
     * ([PayrollCalculator.shiftTime]) and the money from
     * [PayrollCalculator.calculateShiftPayInContext] over the same pay-week window the
     * month summary uses — the call Reports makes for the same shift's row — so the
     * recap, the month total and the report cannot tell the user three different
     * things about one shift.
     *
     * Held in memory only. It answers "what did I just do?", and a figure that
     * reappeared after a restart would be answering a question nobody asked.
     */
    private val _shiftRecap = MutableStateFlow<ShiftRecap?>(null)
    val shiftRecap: StateFlow<ShiftRecap?> = _shiftRecap

    fun dismissShiftRecap() {
        _shiftRecap.value = null
    }

    private suspend fun buildShiftRecap(
        userId: String,
        shift: Shift,
        settings: UserSettings,
        profiles: List<com.elmtrackr.app.domain.model.CompensationProfile>,
    ): ShiftRecap? {
        val end = shift.endTime ?: return null
        val zone = WorkTimezone.zoneFor(settings)
        val startDate = shift.startTime.atZone(zone).toLocalDate()
        val premiumProfiles = premiumProfilesRepository.getProfiles(userId)
        val context = shiftsRepository.observeShiftsForPayContext(
            userId,
            startDate.year,
            startDate.monthValue,
            zone,
            MonthlyReportBuilder.defaultWeekStartDay(settings),
        ).first().filter { it.isCompleted }
        // The saved row, as the month summary will read it — including the
        // compensation snapshot taken at clock-out.
        val saved = context.firstOrNull { it.id == shift.id } ?: shift
        return ShiftRecap(
            shiftId = saved.id,
            startTime = saved.startTime,
            endTime = saved.endTime ?: end,
            time = PayrollCalculator.shiftTime(saved, settings, profiles),
            pay = PayrollCalculator.calculateShiftPayInContext(
                saved,
                context.ifEmpty { listOf(saved) },
                settings,
                profiles,
                premiumProfiles,
            ),
        )
    }

    /** See [shiftRecap]. [pay] is null when the shift's profile has no hourly rate. */
    data class ShiftRecap(
        val shiftId: String,
        val startTime: Instant,
        val endTime: Instant,
        val time: com.elmtrackr.app.domain.model.PaidTime?,
        val pay: com.elmtrackr.app.domain.model.ShiftPayBreakdown?,
    )

    /**
     * Non-blocking summary shown after a project shift ends: how much time was
     * added and what the project's effective rate is now. Null when there is
     * nothing to say — no project, or a project whose fee is not set yet.
     */
    private val _projectShiftSummary = MutableStateFlow<ProjectShiftSummary?>(null)
    val projectShiftSummary: StateFlow<ProjectShiftSummary?> = _projectShiftSummary

    fun dismissProjectShiftSummary() {
        _projectShiftSummary.value = null
    }

    private suspend fun buildProjectShiftSummary(userId: String, shift: Shift): ProjectShiftSummary? {
        val projectId = shift.projectId ?: return null
        val project = projectsRepository.getProject(userId, projectId) ?: return null
        val projectShifts = shiftsRepository.observeShiftsForProject(userId, projectId).first()
        val time = com.elmtrackr.app.domain.projects.ProjectMetrics.timeSummary(projectShifts, projectId)
        return ProjectShiftSummary(
            projectId = projectId,
            projectName = project.name,
            addedMinutes = com.elmtrackr.app.domain.ShiftDurationCalculator.netMinutes(shift) ?: 0,
            effectiveHourlyRate = com.elmtrackr.app.domain.projects.ProjectMetrics.effectiveHourlyRate(
                project.fee,
                time.trackedMinutes,
            ),
        )
    }

    data class ProjectShiftSummary(
        val projectId: String,
        val projectName: String,
        val addedMinutes: Int,
        val effectiveHourlyRate: com.elmtrackr.app.domain.money.Money?,
    )

    fun editActiveShiftStartTime(shiftId: String, newStartTime: Instant) {
        viewModelScope.launch {
            // A future start would run the elapsed timer backwards.
            if (newStartTime.isAfter(Instant.now())) return@launch
            val shift = shiftsRepository.getShiftById(shiftId) ?: return@launch
            if (!shift.isActive) return@launch
            shiftsRepository.updateShift(shift.copy(startTime = newStartTime, updatedAt = Instant.now()))
        }
    }

    fun retry() {
        _refreshNonce.value++
    }

    // ── Getting-started checklist ────────────────────────────────────────────

    private val _widgetPinned = MutableStateFlow(widgetPinInspector.hasPinnedWidget())

    /** Re-reads widget placement; called on dashboard resume so a freshly pinned widget completes the step. */
    fun refreshWidgetPinState() {
        _widgetPinned.value = widgetPinInspector.hasPinnedWidget()
    }

    val setupChecklist: StateFlow<SetupChecklistUiState?> =
        authRepository.observeCurrentProfile().flatMapLatest { profile ->
            if (profile == null) return@flatMapLatest flowOf(null)
            combine(
                settingsRepository.observeSettings(profile.id),
                shiftsRepository.observeRecentCompletedShifts(profile.id, 1),
                premiumProfilesRepository.observeProfiles(profile.id),
                compensationProfilesRepository.observeProfiles(profile.id),
                tasksRepository.observeActiveTasks(profile.id),
            ) { settings, completedShifts, premiumProfiles, compensationProfiles, tasks ->
                if (settings == null) return@combine null
                ChecklistSignals(
                    clockStyleCustomized = settings.clockStyle != ClockStyle.CLASSIC,
                    hasCompletedShift = completedShifts.isNotEmpty(),
                    hasCustomPremiumProfile = premiumProfiles.any { !it.isDefault },
                    compensationProfileCount = compensationProfiles.size,
                    hasWorkProfileRate = compensationProfiles.any { (it.baseHourlyRate ?: 0.0) > 0.0 },
                    hasAnyTask = tasks.isNotEmpty(),
                    hasDisplayName = !profile.fullName.isNullOrBlank(),
                    // The opt-ins only. featuresInsights ships on, so counting it
                    // would tick this step for every brand-new user before they
                    // had chosen anything.
                    hasEnabledFeature = settings.featuresTravelRefunds ||
                        settings.featuresPaidProjects,
                )
            }.combine(setupPreferences.preferences) { signals, prefs ->
                signals?.let { it to prefs }
            }.combine(_widgetPinned) { pair, widgetPinned ->
                val (signals, prefs) = pair ?: return@combine null
                SetupChecklist.build(
                    SetupChecklistInputs(
                        hasCompletedShift = signals.hasCompletedShift,
                        clockStyleCustomized = signals.clockStyleCustomized,
                        compensationProfileCount = signals.compensationProfileCount,
                        hasWorkProfileRate = signals.hasWorkProfileRate,
                        hasCustomPremiumProfile = signals.hasCustomPremiumProfile,
                        hasAnyTask = signals.hasAnyTask,
                        hasDisplayName = signals.hasDisplayName,
                        hasEnabledFeature = signals.hasEnabledFeature,
                        appLockConfigured = prefs.appLockEnabled,
                        hasPinnedWidget = widgetPinned,
                        widgetPinSupported = widgetPinInspector.isPinSupported(),
                        visitedStepKeys = prefs.setupChecklistVisitedSteps,
                        dismissed = prefs.setupChecklistDismissed,
                        celebrated = prefs.setupChecklistCelebrated,
                    ),
                )?.let { checklist ->
                    SetupChecklistUiState(
                        steps = checklist.steps,
                        completedCount = checklist.completedCount,
                        totalCount = checklist.totalCount,
                        showCelebration = checklist.showCelebration,
                    )
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private data class ChecklistSignals(
        val clockStyleCustomized: Boolean,
        val hasCompletedShift: Boolean,
        val hasCustomPremiumProfile: Boolean,
        val compensationProfileCount: Int,
        val hasWorkProfileRate: Boolean,
        val hasAnyTask: Boolean,
        val hasDisplayName: Boolean,
        val hasEnabledFeature: Boolean,
    )

    /** Marks a teach-by-visiting step as seen when the user follows its call to action. */
    fun markSetupStepVisited(step: SetupStep) {
        viewModelScope.launch { setupPreferences.markSetupStepVisited(step.key) }
    }

    fun dismissSetupChecklist() {
        viewModelScope.launch { setupPreferences.setSetupChecklistDismissed(true) }
    }

    fun markSetupChecklistCelebrated() {
        viewModelScope.launch { setupPreferences.setSetupChecklistCelebrated(true) }
    }

    /** Asks the launcher to pin the main clock in/out widget. */
    fun requestPinWidget() {
        widgetPinInspector.requestPinWidget()
    }

    // ── Project time selection ────────────────────────────────────────────────

    /**
     * Chooses what the next clock-in records. Switching back to hourly work drops
     * the project selection and note, so a stale project cannot leak into an
     * employee-paid shift.
     */
    fun selectCompensationSource(source: CompensationSource) {
        _selectedCompensationSource.value = source
        if (source.isEmployeePaid) {
            _selectedProjectId.value = null
            _projectClockInNote.value = ""
        } else if (_selectedProjectId.value == null) {
            _selectedProjectId.value = ProjectClockInOptions.options(clockableProjects.value)
                .firstOrNull()
                ?.projectId
        }
    }

    fun selectClockInProject(projectId: String) {
        _selectedProjectId.value = projectId
        _selectedCompensationSource.value = CompensationSource.PROJECT
    }

    fun setProjectClockInNote(note: String) {
        _projectClockInNote.value = note
    }

    override fun onCleared() {
        // The dialog went with the screen; the activity must not go on waiting for it.
        whatsNewSession?.setDialogVisible(false)
        super.onCleared()
    }
}
