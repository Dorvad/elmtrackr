package com.elmtrackr.app.navigation

import com.elmtrackr.app.ui.design.auroraAnimationSpec
import androidx.compose.foundation.selection.selectableGroup
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.elmtrackr.app.R
import com.elmtrackr.app.ui.theme.CornerRadius
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.navDeepLink
import com.elmtrackr.app.ui.projects.ProjectsScreen
import com.elmtrackr.app.ui.auth.AuthUiState
import com.elmtrackr.app.ui.auth.AuthViewModel
import com.elmtrackr.app.ui.dashboard.DashboardScreen
import com.elmtrackr.app.ui.orbit.OrbitReportsArchive
import com.elmtrackr.app.ui.reports.ReportsScreen
import com.elmtrackr.app.ui.reports.ReportsLaunchRequest
import com.elmtrackr.app.ui.settings.SettingsLaunchRequest
import com.elmtrackr.app.ui.settings.SettingsScreen
import com.elmtrackr.app.ui.shifts.ShiftsScreen
import com.elmtrackr.app.ui.onboarding.OnboardingScreen
import com.elmtrackr.app.ui.theme.AuroraAqua
import com.elmtrackr.app.ui.theme.AuroraIndigo
import com.elmtrackr.app.ui.theme.AuroraPlum
import com.elmtrackr.app.ui.theme.auroraNavBarBackground
import com.elmtrackr.app.ui.theme.auroraNavSelectedLabel
import com.elmtrackr.app.ui.theme.auroraNavUnselectedIcon
import com.elmtrackr.app.ui.theme.auroraNavUnselectedLabel
import com.elmtrackr.app.ui.design.AuroraEaseOut
import com.elmtrackr.app.ui.design.AuroraHaptics
import com.elmtrackr.app.ui.design.AuroraMeshBackground
import com.elmtrackr.app.ui.design.AuroraMotion
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.design.auroraPressScale
import com.elmtrackr.app.ui.layout.PhoneContentMaxWidth
import com.elmtrackr.app.ui.layout.isTabletLayout
import com.elmtrackr.app.ui.navigation.ElmSideNavigation
import com.elmtrackr.app.ui.design.LocalAppSnackbarHostState

private val navGradient = Brush.linearGradient(
    colorStops = arrayOf(0f to AuroraIndigo, 0.42f to AuroraPlum, 1f to AuroraAqua),
)

/**
 * @param paidProjectsEnabled null while user settings load; see
 * [PaidProjectsNavGuard]. Defaults to false so previews and screenshot tests
 * render the four-destination bar.
 * @param pendingDeepLink an in-app deep link waiting to be routed, if any.
 */
@Composable
fun MainScaffold(
    authViewModel: AuthViewModel,
    paidProjectsEnabled: Boolean? = false,
    pendingDeepLink: String? = null,
    onDeepLinkConsumed: (String) -> Unit = {},
    /**
     * Opens ElmTrackr Orbit for a year, on a named card or — with none named —
     * wherever the viewer would resume. The viewer is a destination of the outer
     * graph — it covers this scaffold's navigation — so opening it is the caller's.
     */
    onOpenOrbit: (year: Int, startCard: Int?) -> Unit = { _, _ -> },
) {
    var replayOnboarding by rememberSaveable { mutableStateOf(false) }
    var pendingShiftEditId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSettingsLaunch by rememberSaveable { mutableStateOf<String?>(null) }
    // Held as the enum name, like the settings request: rememberSaveable puts this
    // through the saved-instance bundle, which takes a String but not an enum.
    var pendingReportsLaunch by rememberSaveable { mutableStateOf<String?>(null) }
    if (replayOnboarding) {
        BackHandler { replayOnboarding = false }
        OnboardingScreen(replay = true, onCompleted = { replayOnboarding = false })
        return
    }
    val navController     = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute      = navBackStackEntry?.destination?.route
    val authState         by authViewModel.uiState.collectAsStateWithLifecycle()
    var hideNavChrome     by rememberSaveable { mutableStateOf(false) }
    // A destination drawn edge to edge — the face store — takes the whole
    // window: no bottom bar, no rail, and none of the Scaffold's inset padding,
    // which it handles itself. Plain remember: the screen that asked for it
    // asks again after a restore, and a stale true would hide the bar for good.
    var immersive         by remember { mutableStateOf(false) }
    val isTablet          = isTabletLayout()
    // Read once: the transition factories are plain functions running outside
    // composition and cannot observe LocalReduceMotion for themselves.
    val motionEnabled     = auroraMotionEnabled()

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState    = true
        }
    }

    // One item list for both the bottom bar and the tablet rail, so the two
    // surfaces cannot disagree about which destinations exist.
    val navItems = remember(paidProjectsEnabled) {
        BottomNavItem.visibleItems(paidProjectsEnabled == true)
    }
    val highlightedRoute = PaidProjectsNavGuard.highlightedRoute(currentRoute, paidProjectsEnabled)

    // A destination appearing in the bottom bar is obvious to anyone looking at
    // it and completely silent to anyone who is not. Turning Paid Projects on in
    // Settings changes the navigation of a screen the user is not currently
    // looking at, so accessibility services are told in words.
    //
    // Only the transition is announced, never the initial state: a user who
    // already has the feature on does not want to be told about it every time
    // the scaffold composes. The guard is the previous count, so the first pass
    // records and stays quiet.
    val view = LocalView.current
    val newDestinationAnnouncement =
        stringResource(R.string.nav_destination_added, stringResource(R.string.nav_projects))
    var announcedItemCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(navItems.size) {
        val previous = announcedItemCount
        announcedItemCount = navItems.size
        if (previous != null && navItems.size > previous && !view.isInEditMode) {
            view.announceForAccessibility(newDestinationAnnouncement)
        }
    }

    // Turning the feature off while a gated destination is selected: leave the
    // destination in the graph (removing it would crash) and move the user to
    // the dashboard through the ordinary tab-navigation path, which keeps the
    // back stack and per-tab saved state intact.
    LaunchedEffect(paidProjectsEnabled, currentRoute) {
        val target = PaidProjectsNavGuard.redirectTarget(currentRoute, paidProjectsEnabled)
        if (target != null) navigateToTab(target)
    }

    // Deep links resolve only once the flag has loaded; while it is null the
    // link stays pending rather than being routed to the wrong destination.
    LaunchedEffect(pendingDeepLink, paidProjectsEnabled) {
        val uri = pendingDeepLink ?: return@LaunchedEffect
        // Orbit's "See your full year in Reports": the viewer has already closed,
        // and the tab change is made here, by the scaffold that owns the tabs.
        if (uri == OrbitDeepLink.REPORTS) {
            navigateToTab(BottomNavItem.REPORTS.route)
            onDeepLinkConsumed(uri)
            return@LaunchedEffect
        }
        if (!PaidProjectsNavGuard.isProjectsDeepLink(uri)) return@LaunchedEffect
        val target = PaidProjectsNavGuard.deepLinkTarget(uri, paidProjectsEnabled)
            ?: return@LaunchedEffect
        navigateToTab(target)
        onDeepLinkConsumed(uri)
    }

    if (isTablet) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (!hideNavChrome && !immersive) {
                ElmSideNavigation(
                    currentRoute = highlightedRoute,
                    onNavigate = navigateToTab,
                    items = navItems,
                )
            }
            NavHost(
                navController    = navController,
                startDestination = BottomNavItem.DASHBOARD.route,
                modifier         = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                enterTransition = {
                    val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                    navEnterTransition(forward, motionEnabled)
                },
                exitTransition = {
                    val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                    navExitTransition(forward, motionEnabled)
                },
                popEnterTransition = {
                    val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                    navEnterTransition(forward, motionEnabled)
                },
                popExitTransition = {
                    val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                    navExitTransition(forward, motionEnabled)
                },
            ) {
                mainNavGraph(
                    navController = navController,
                    authState = authState,
                    authViewModel = authViewModel,
                    pendingShiftEditId = pendingShiftEditId,
                    onPendingEditConsumed = { pendingShiftEditId = null },
                    onPendingEditSet = { pendingShiftEditId = it },
                    onFormVisibilityChanged = { hideNavChrome = it },
                    onImmersiveChanged = { immersive = it },
                    onReplayOnboarding = { replayOnboarding = true },
                    pendingSettingsLaunch = pendingSettingsLaunch,
                    onPendingSettingsLaunchConsumed = { pendingSettingsLaunch = null },
                    onOpenSettings = { request ->
                        pendingSettingsLaunch = request.name
                        navigateToTab(BottomNavItem.SETTINGS.route)
                    },
                    pendingReportsLaunch = pendingReportsLaunch,
                    onPendingReportsLaunchConsumed = { pendingReportsLaunch = null },
                    onOpenReportsTab = { request ->
                        pendingReportsLaunch = request.name
                        navigateToTab(BottomNavItem.REPORTS.route)
                    },
                    onOpenOrbit = onOpenOrbit,
                )
            }
        }
        return
    }

    val appSnackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // One host for the whole shell. Dashboard, Reports and Projects had none, so a
        // transient failure on the three most-used screens could only be a full-screen
        // takeover — "could not refresh" replacing a month of data the user could still
        // read. Hosting it here rather than per screen also means a message survives a
        // tab change, where a per-screen host died with the composable that posted it.
        snackbarHost = { SnackbarHost(appSnackbarHostState) },
        bottomBar = {
            if (!hideNavChrome && !immersive) {
            ElmBottomNav(
                currentRoute = highlightedRoute,
                onNavigate   = navigateToTab,
                items        = navItems,
            )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalAppSnackbarHostState provides appSnackbarHostState) {
        NavHost(
            navController    = navController,
            startDestination = BottomNavItem.DASHBOARD.route,
            // consumeWindowInsets, not padding alone: with no topBar the Scaffold's
            // innerPadding already carries the status bar, and AuroraScreen /
            // AuroraListScreen apply statusBarsPadding() again for the screens that
            // run without this shell. Padding does not consume, so every tab got the
            // status-bar gap twice, and imePadding() stacked the keyboard on top of
            // the bottom bar's height. Consuming here makes both resolve to zero
            // extra inside the shell.
            modifier         = if (immersive) Modifier else Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            enterTransition = {
                val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                navEnterTransition(forward, motionEnabled)
            },
            exitTransition = {
                val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                navExitTransition(forward, motionEnabled)
            },
            popEnterTransition = {
                val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                navEnterTransition(forward, motionEnabled)
            },
            popExitTransition = {
                val forward = routeIndex(targetState.destination.route) >= routeIndex(initialState.destination.route)
                navExitTransition(forward, motionEnabled)
            },
        ) {
            mainNavGraph(
                navController = navController,
                authState = authState,
                authViewModel = authViewModel,
                pendingShiftEditId = pendingShiftEditId,
                onPendingEditConsumed = { pendingShiftEditId = null },
                onPendingEditSet = { pendingShiftEditId = it },
                onFormVisibilityChanged = { hideNavChrome = it },
                onImmersiveChanged = { immersive = it },
                onReplayOnboarding = { replayOnboarding = true },
                pendingSettingsLaunch = pendingSettingsLaunch,
                onPendingSettingsLaunchConsumed = { pendingSettingsLaunch = null },
                onOpenSettings = { request ->
                    pendingSettingsLaunch = request.name
                    navigateToTab(BottomNavItem.SETTINGS.route)
                },
                pendingReportsLaunch = pendingReportsLaunch,
                onPendingReportsLaunchConsumed = { pendingReportsLaunch = null },
                onOpenReportsTab = { request ->
                    pendingReportsLaunch = request.name
                    navigateToTab(BottomNavItem.REPORTS.route)
                },
                onOpenOrbit = onOpenOrbit,
            )
        }
        }
    }
}

private fun NavGraphBuilder.mainNavGraph(
    navController: NavHostController,
    authState: AuthUiState,
    authViewModel: AuthViewModel,
    pendingShiftEditId: String?,
    onPendingEditConsumed: () -> Unit,
    onPendingEditSet: (String) -> Unit,
    onFormVisibilityChanged: (Boolean) -> Unit,
    onImmersiveChanged: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit,
    pendingSettingsLaunch: String?,
    onPendingSettingsLaunchConsumed: () -> Unit,
    onOpenSettings: (SettingsLaunchRequest) -> Unit,
    pendingReportsLaunch: String?,
    onPendingReportsLaunchConsumed: () -> Unit,
    onOpenReportsTab: (ReportsLaunchRequest) -> Unit,
    onOpenOrbit: (year: Int, startCard: Int?) -> Unit,
) {
    composable(BottomNavItem.DASHBOARD.route) {
        DashboardScreen(
            onOpenOrbit = onOpenOrbit,
            onNavigateToReports = {
                navController.navigate(BottomNavItem.REPORTS.route) {
                    popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            // The reminder counts unresolved claims, so it lands where they are.
            // Sending it to Hours left the user to find the tab themselves, which
            // is the work the nudge existed to save them.
            onReviewRefunds = { onOpenReportsTab(ReportsLaunchRequest.REFUNDS) },
            onNavigateToSettings = onOpenSettings,
            onNavigateToProjects = {
                navController.navigate(BottomNavItem.PROJECTS.route) {
                    popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            // The clock-out recap and the long-shift notice open the shift's form,
            // by the same pending-edit route Reports uses for a shift row.
            onOpenShift = { shiftId ->
                onPendingEditSet(shiftId)
                navController.navigate(BottomNavItem.SHIFTS.route) {
                    popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
        )
    }
    composable(BottomNavItem.SHIFTS.route) {
        ShiftsScreen(
            pendingEditShiftId = pendingShiftEditId,
            onPendingEditConsumed = onPendingEditConsumed,
            onFormVisibilityChanged = onFormVisibilityChanged,
        )
    }
    composable(BottomNavItem.REPORTS.route) {
        ReportsScreen(
            onNavigateToShift = { shiftId ->
                onPendingEditSet(shiftId)
                navController.navigate(BottomNavItem.SHIFTS.route) {
                    popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            pendingLaunch = pendingReportsLaunch?.let { name ->
                ReportsLaunchRequest.entries.firstOrNull { it.name == name }
            },
            onPendingLaunchConsumed = onPendingReportsLaunchConsumed,
            orbitArchive = { OrbitReportsArchive(onOpenYear = { year -> onOpenOrbit(year, null) }) },
        )
    }
    // Registered unconditionally, and gated by PaidProjectsNavGuard rather
    // than by presence in the graph: a NavHost whose current destination
    // disappears throws, and rebuilding the graph would reset the back stack.
    composable(
        route = BottomNavItem.PROJECTS.route,
        deepLinks = listOf(
            navDeepLink { uriPattern = PaidProjectsNavGuard.PROJECTS_DEEP_LINK_PREFIX },
        ),
    ) {
        ProjectsScreen(onFormVisibilityChanged = onFormVisibilityChanged)
    }
    composable(BottomNavItem.SETTINGS.route) {
        SettingsScreen(
            authState = authState,
            onSignOut = { authViewModel.signOut() },
            onReplayOnboarding = onReplayOnboarding,
            pendingLaunch = pendingSettingsLaunch?.let { name ->
                SettingsLaunchRequest.entries.firstOrNull { it.name == name }
            },
            onPendingLaunchConsumed = onPendingSettingsLaunchConsumed,
            onImmersiveChanged = onImmersiveChanged,
        )
    }
}

/** Internal rather than private so JVM tests can render it directly. */
@Composable
internal fun ElmBottomNav(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    items: List<BottomNavItem>,
) {
  val navShape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
  val haptic = LocalHapticFeedback.current
  // Five destinations and a large font scale cannot both fit. Rather than
  // ellipsise every label into "Proje…", or let the bar scroll sideways — which
  // hides destinations behind a gesture nobody expects in a bottom bar — the
  // labels drop out and the icons carry the bar.
  //
  // Nothing is lost to accessibility: the full name, the tab role and the
  // selected state all live on the semantics of the item below, so TalkBack
  // still announces "Projects, selected" whether or not the label is drawn.
  // Five items get less room each than four, so they give up their labels
  // sooner.
  val labelsFit = LocalDensity.current.fontScale <=
    if (items.size >= BottomNavItem.MAX_PRIMARY_DESTINATIONS) 1.3f else 1.5f
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .navigationBarsPadding(),
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .blur(24.dp),
      ) {
        AuroraMeshBackground(modifier = Modifier.matchParentSize())
      }
    }
    Surface(
      color = auroraNavBarBackground(),
      shadowElevation = 0.dp,
      modifier = Modifier
        .fillMaxWidth()
        .shadow(
          elevation = 16.dp,
          shape = navShape,
          clip = false,
          ambientColor = AuroraIndigo.copy(alpha = 0.06f),
          spotColor = AuroraIndigo.copy(alpha = 0.08f),
        ),
    ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 1.dp,
      )
      Row(
        modifier = Modifier
          .widthIn(max = PhoneContentMaxWidth)
          .fillMaxWidth()
          .align(Alignment.CenterHorizontally)
          .padding(horizontal = 8.dp)
          // The tabs as one set, so TalkBack reads "tab 2 of 5".
          .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        items.forEach { item ->
          val isSelected = currentRoute == item.route
          val interactionSource = remember { MutableInteractionSource() }
          // auroraAnimationSpec, as the side navigation already uses: the pill now
          // snaps instead of fading and scaling when motion is reduced.
          val pillAlpha by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0f,
            animationSpec = auroraAnimationSpec(if (isSelected) 250 else 150, AuroraEaseOut),
            label = "bottom-nav-pill-alpha",
          )
          val pillScale by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0.9f,
            animationSpec = auroraAnimationSpec(if (isSelected) 250 else 150, AuroraEaseOut),
            label = "bottom-nav-pill-scale",
          )
          // The label alone. `selected` below is what TalkBack announces as
          // "selected"; appending it to the description as well made it say so twice.
          val tabLabel = stringResource(item.labelRes)
          val tabContentDescription = tabLabel
          Column(
            modifier = Modifier
              .weight(1f)
              .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = tabContentDescription
              }
              .auroraPressScale(interactionSource)
              .clickable(
                interactionSource = interactionSource,
                indication = null,
              ) {
                AuroraHaptics.navigationTap(haptic)
                onNavigate(item.route)
              }
              .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier.size(width = 48.dp, height = 32.dp),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .size(width = 48.dp, height = 32.dp)
                  .graphicsLayer {
                    alpha = pillAlpha
                    scaleX = pillScale
                    scaleY = pillScale
                  }
                  .shadow(
                    elevation = 8.dp,
                    shape = RoundedCornerShape(CornerRadius.NavPill),
                    ambientColor = AuroraIndigo.copy(alpha = 0.2f),
                    spotColor = AuroraIndigo.copy(alpha = 0.6f),
                  )
                  .background(navGradient, RoundedCornerShape(CornerRadius.NavPill)),
              )
              Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else auroraNavUnselectedIcon(),
                modifier = Modifier.size(20.dp),
              )
            }
            if (labelsFit) {
              Text(
                text = tabLabel,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = if (isSelected) auroraNavSelectedLabel() else auroraNavUnselectedLabel(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
    }
  }
}

private fun navEnterTransition(forward: Boolean, motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeIn(tween(0))
    } else {
        slideInHorizontally(tween(250, easing = AuroraEaseOut)) { width ->
            if (forward) width / 5 else -width / 5
        } + fadeIn(tween(AuroraMotion.FadeMillis, easing = AuroraEaseOut))
    }

private fun navExitTransition(forward: Boolean, motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeOut(tween(0))
    } else {
        slideOutHorizontally(tween(180, easing = AuroraEaseOut)) { width ->
            if (forward) -width / 7 else width / 7
        } + fadeOut(tween(AuroraMotion.PressMillis))
    }
private fun routeIndex(route: String?): Int = BottomNavItem.entries.indexOfFirst { it.route == route }.takeIf { it >= 0 } ?: 0

