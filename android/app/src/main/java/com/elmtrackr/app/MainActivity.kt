package com.elmtrackr.app

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import android.content.res.Configuration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.data.local.preferences.AppPreferencesRepository
import com.elmtrackr.app.data.sync.SyncTrigger
import com.elmtrackr.app.di.CalendarClock
import com.elmtrackr.app.di.entrypoint.AppEntryPoints
import com.elmtrackr.app.domain.repository.AuthRepository
import com.elmtrackr.app.domain.seasonal.SeasonalTheme
import com.elmtrackr.app.domain.whatsnew.isLaunchForAction
import com.elmtrackr.app.billing.ClockFacePackBillingCoordinator
import com.elmtrackr.app.navigation.AppNavGraph
import com.elmtrackr.app.navigation.DeepLinkRouter
import com.elmtrackr.app.navigation.OrbitDeepLink
import com.elmtrackr.app.navigation.PaidProjectsNavGuard
import com.elmtrackr.app.notification.ActiveShiftRestorer
import com.elmtrackr.app.notification.NotificationPermissionCoordinator
import com.elmtrackr.app.review.PlayReviewFlowLauncher
import com.elmtrackr.app.review.ReviewPromptCoordinator
import com.elmtrackr.app.security.AppLockController
import com.elmtrackr.app.security.BiometricCapability
import com.elmtrackr.app.ui.security.AppLockGate
import com.elmtrackr.app.ui.design.LocalReduceMotion
import com.elmtrackr.app.ui.seasonal.LocalSeason
import com.elmtrackr.app.ui.seasonal.LocalSeasonInProgress
import com.elmtrackr.app.ui.seasonal.rememberDeviceToday
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import com.elmtrackr.app.ui.whatsnew.WhatsNewSession
import com.elmtrackr.app.update.InAppUpdateHost
import com.elmtrackr.app.update.InAppUpdateManager
import com.elmtrackr.app.update.InAppUpdatePrompt
import com.elmtrackr.app.update.openPlayStoreListing
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

// AppCompatActivity (a FragmentActivity subclass, so BiometricPrompt keeps
// working) is required for AppCompatDelegate.setApplicationLocales to apply
// and persist the in-app language on Android 12 and below.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var authRepository: Lazy<AuthRepository>
    @Inject lateinit var appPreferences: AppPreferencesRepository
    @Inject lateinit var syncTrigger: SyncTrigger
    @Inject lateinit var deepLinkRouter: DeepLinkRouter
    @Inject lateinit var reviewPromptCoordinator: ReviewPromptCoordinator
    @Inject lateinit var packBillingCoordinator: ClockFacePackBillingCoordinator
    @Inject @CalendarClock lateinit var calendarClock: Clock
    @Inject lateinit var whatsNewSession: WhatsNewSession

    val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // A grant is the moment the ongoing notification becomes postable, and
        // nothing else was posting it: the callback only resumed whatever the caller
        // had parked here, so a user who clocked in from the widget and then granted
        // the permission in-app still had no notification and no Clock Out action
        // until the next observeActiveShift emission — which for an idle running
        // shift may not come for hours.
        if (granted) {
            lifecycleScope.launch { ActiveShiftRestorer.restore(this@MainActivity) }
        }
        onNotificationPermissionResult?.invoke(granted)
        onNotificationPermissionResult = null
    }

    var onNotificationPermissionResult: ((Boolean) -> Unit)? = null

    private var updatePrompt by mutableStateOf<InAppUpdatePrompt?>(null)
    private lateinit var inAppUpdateManager: InAppUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        inAppUpdateManager = InAppUpdateManager(
            activity = this,
            // Play's update flow is drawn over the whole app. It waits while the
            // "What's new" sequence is up, and is asked for again when that closes.
            canPrompt = { !whatsNewSession.dialogVisible.value },
        ) { prompt -> updatePrompt = prompt }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                whatsNewSession.dialogVisible.collect { visible ->
                    if (!visible) inAppUpdateManager.onPromptsAllowed()
                }
            }
        }
        // Only for an activity being started, not one being rebuilt: a rotation
        // re-delivers the intent that first started it, and that launch is long over.
        if (savedInstanceState == null) {
            whatsNewSession.onLaunch(forAction = intent.launchesForAction(), fresh = true)
        }
        // Collected only while RESUMED: the Play review UI needs a visible
        // activity, and a request earned while backgrounded is simply dropped
        // (the coordinator's next milestone re-evaluates). Play itself decides
        // whether any UI actually appears — the app carries on either way.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                reviewPromptCoordinator.reviewRequests.collect {
                    PlayReviewFlowLauncher.launch(this@MainActivity)
                }
            }
        }
        intent?.data?.toString()?.let { handleDeepLink(it) }
        setContent {
            val configuration = LocalConfiguration.current
            // Nullable initial value on purpose: AppLockGate must be able to tell
            // "app lock is off" from "the preference has not loaded yet".
            val storedPreferences by appPreferences.preferences
                .collectAsStateWithLifecycle(initialValue = null)
            val preferences = storedPreferences ?: AppPreferenceValues()
            val systemDark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val darkTheme = when (preferences.selectedTheme) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            // The bare enableEdgeToEdge() above picks status- and navigation-bar icon
            // colours from the phone's night mode. With Dark chosen in the app on a phone
            // in light mode that meant dark clock and battery icons on the dark
            // background, and a white scrim behind three-button navigation; Light on a
            // dark phone did the reverse. Re-applied whenever the app's own theme
            // resolves differently, with the library's default scrims.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_NAV_SCRIM, DARK_NAV_SCRIM) { darkTheme },
                )
                onDispose {}
            }
            // Re-read on every resume, so the season ends at midnight on its last day
            // without a restart. The switch is read from the stored value rather than
            // the defaults standing in for it: "not loaded yet" must not draw a frame
            // of snow for a user who turned the touches off.
            val today = rememberDeviceToday(calendarClock)
            val seasonInProgress = SeasonalTheme.seasonInProgress(today, BuildConfig.SEASONAL_ENABLED)
            val season = SeasonalTheme.activeSeason(
                today = today,
                enabledByUser = storedPreferences?.seasonalTouchesEnabled == true,
                enabledByBuild = BuildConfig.SEASONAL_ENABLED,
            )
            ElmTrackrTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalReduceMotion provides preferences.reduceMotionEnabled,
                    LocalSeason provides season,
                    LocalSeasonInProgress provides seasonInProgress,
                ) {
                    AppLockGate(
                        activity = this,
                        lockEnabled = storedPreferences?.appLockEnabled,
                    ) {
                        // The update snackbars live in this window, under any dialog.
                        // Shown beneath the "What's new" card they would be hidden
                        // by it, and the short-lived one would expire unread — so
                        // they wait until it has closed.
                        val whatsNewVisible by whatsNewSession.dialogVisible.collectAsStateWithLifecycle()
                        InAppUpdateHost(
                            prompt = updatePrompt.takeUnless { whatsNewVisible },
                            onInstall = {
                                updatePrompt = null
                                inAppUpdateManager.completeFlexibleUpdate()
                            },
                            onDismiss = { updatePrompt = null },
                            onOpenPlayStore = {
                                updatePrompt = null
                                openPlayStoreListing(this@MainActivity)
                            },
                        ) {
                            AppNavGraph()
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            AppLockController.lock()
            // Whatever this visit was opened for is over. Coming back without a new
            // action is the ordinary launch the "What's new" sequence waits for.
            whatsNewSession.onBackgrounded()
        }
    }

    override fun onStart() {
        super.onStart()
        // Pull remote changes whenever the app returns to the foreground, so
        // edits made on another device show up without waiting for the
        // 15-minute periodic worker. No-op when Supabase isn't configured, and
        // WorkManager's KEEP policy debounces repeated foreground transitions.
        syncTrigger.schedule()
        reviewPromptCoordinator.noteAppForegrounded()
        // Ask Play what this account owns on every foreground. It is what makes a
        // "Restore purchases" button unnecessary, and it is the only moment that
        // catches a purchase the user completed in the Play app after leaving
        // ElmTrackr. A no-op while packs are free.
        packBillingCoordinator.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        // Re-read on every resume rather than once at startup: the user can enrol
        // or remove a device credential in Settings while this activity is
        // stopped, and both directions have to take effect on return.
        AppLockController.setEnforceable(BiometricCapability.canEnforceAppLock(this))
        AppEntryPoints.background(this).dynamicShortcutsRefresher().refresh()
        requestNotificationPermissionForActiveShift()
    }

    /**
     * Users who clock in from the widget, shortcut, or watch never pass the
     * in-app clock-in button — the only place the POST_NOTIFICATIONS request
     * lived — so on Android 13+ their ongoing notification and every reminder
     * stayed silently disabled. If a shift is running and the permission is
     * still missing when the app opens, ask now (once per install, mirroring
     * the educational-prompt bookkeeping).
     */
    private fun requestNotificationPermissionForActiveShift() {
        if (NotificationPermissionCoordinator.hasPermission(this)) return
        lifecycleScope.launch {
            val deps = AppEntryPoints.background(this@MainActivity)
            val userId = deps.currentUserProvider().currentUserId() ?: return@launch
            val active = deps.shiftsRepository().observeActiveShift(userId).firstOrNull() != null
            if (!active) return@launch
            if (!NotificationPermissionCoordinator.shouldShowEducationalPrompt(this@MainActivity)) return@launch
            // Deliberately NOT marked as shown: this path fires the system dialog
            // with no rationale (there is nowhere to put one mid-launch), so the
            // dashboard's educational prompt must stay available for the next
            // in-app clock-in instead of being silently consumed here.
            requestNotificationPermission()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        whatsNewSession.onLaunch(forAction = intent.launchesForAction(), fresh = false)
        intent.data?.toString()?.let { handleDeepLink(it) }
    }

    /**
     * Whether this intent opened the app to do something — a shortcut, a widget, a
     * notification, a link — as opposed to a tap on its icon. The "What's new"
     * sequence stays out of the way of the former; the rule is `isLaunchForAction`.
     */
    private fun Intent?.launchesForAction(): Boolean = this != null && isLaunchForAction(
        action = action,
        hasLauncherCategory = hasCategory(Intent.CATEGORY_LAUNCHER),
        hasData = data != null,
        fromHistory = flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0,
    )

    /**
     * Auth callbacks are consumed imperatively by [AuthRepository] and never
     * reach the nav graph. Anything else (`elmtrackr://projects` and
     * `elmtrackr://orbit`) is parked in [DeepLinkRouter] until the navigation
     * graph exists to route it — the activity can receive an intent long before
     * the shell has composed, or while the user is still on auth or onboarding.
     */
    private fun handleDeepLink(uriString: String) {
        if (PaidProjectsNavGuard.isProjectsDeepLink(uriString) || OrbitDeepLink.isOrbitDeepLink(uriString)) {
            deepLinkRouter.submit(uriString)
            return
        }
        lifecycleScope.launch {
            authRepository.get().handleDeepLink(uriString)
        }
    }

    fun requestNotificationPermission(onResult: (Boolean) -> Unit = {}) {
        if (NotificationPermissionCoordinator.hasPermission(this)) {
            onResult(true)
            return
        }
        onNotificationPermissionResult = onResult
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** androidx.activity's own default scrims for three-button navigation (`EdgeToEdge.kt`). */
private val LIGHT_NAV_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_NAV_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
