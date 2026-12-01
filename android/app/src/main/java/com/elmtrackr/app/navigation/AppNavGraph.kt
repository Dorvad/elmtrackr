package com.elmtrackr.app.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.elmtrackr.app.ui.auth.AuthScreen
import com.elmtrackr.app.ui.components.states.LoadingState
import com.elmtrackr.app.ui.auth.AuthViewModel
import com.elmtrackr.app.ui.design.AuroraEaseInOut
import com.elmtrackr.app.ui.design.AuroraEaseOut
import com.elmtrackr.app.ui.design.AuroraMotion
import com.elmtrackr.app.ui.design.auroraMotionEnabled
import com.elmtrackr.app.ui.onboarding.OnboardingScreen
import com.elmtrackr.app.ui.shell.AppNavState
import com.elmtrackr.app.ui.shell.AppShellViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.elmtrackr.app.BuildConfig
import com.elmtrackr.app.ui.orbit.OrbitViewerScreen
import kotlinx.coroutines.android.awaitFrame

@Composable
fun AppNavGraph() {
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        awaitFrame()
        ready = true
    }
    if (!ready) {
        LoadingState()
        return
    }

    val shellViewModel: AppShellViewModel = hiltViewModel()
    val authViewModel: AuthViewModel = hiltViewModel()
    val navController = rememberNavController()
    val navState by shellViewModel.navState.collectAsStateWithLifecycle()
    val paidProjectsEnabled by shellViewModel.paidProjectsEnabled.collectAsStateWithLifecycle()
    val pendingDeepLink by shellViewModel.pendingDeepLink.collectAsStateWithLifecycle()
    // Read once here: the transition factories below are plain functions that
    // run outside composition, so they cannot see LocalReduceMotion themselves.
    val motionEnabled = auroraMotionEnabled()

    LaunchedEffect(navState) {
        val route = when (navState) {
            AppNavState.Loading -> return@LaunchedEffect
            AppNavState.Auth -> AppRoute.AUTH
            AppNavState.Onboarding -> AppRoute.ONBOARDING
            AppNavState.Main -> AppRoute.MAIN
        }
        navController.navigate(route) {
            popUpTo(0) { inclusive = true }
        }
    }

    // An Orbit link opens the viewer over the main screen. Declared after the effect
    // above on purpose: on a cold start both run when the main screen becomes
    // available, and that one clears the back stack — the viewer has to be pushed
    // after it, not before. Until then the link stays parked. With Orbit switched
    // off in the build the link is consumed and opens nothing.
    LaunchedEffect(pendingDeepLink, navState) {
        val uri = pendingDeepLink ?: return@LaunchedEffect
        if (!OrbitDeepLink.isOrbitDeepLink(uri)) return@LaunchedEffect
        if (navState != AppNavState.Main) return@LaunchedEffect
        shellViewModel.consumeDeepLink(uri)
        val route = OrbitDeepLink.routeFor(uri, BuildConfig.ORBIT_ENABLED) ?: return@LaunchedEffect
        navController.navigate(route) { launchSingleTop = true }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.LOADING,
        enterTransition = { rootEnterTransition(motionEnabled) },
        exitTransition = { rootExitTransition(motionEnabled) },
        popEnterTransition = { rootPopEnterTransition(motionEnabled) },
        popExitTransition = { rootPopExitTransition(motionEnabled) },
    ) {
        composable(AppRoute.LOADING) { LoadingState() }
        composable(
            route = AppRoute.AUTH,
            // The post-login loader's exit segment, played the moment the app is
            // ready instead of waiting for the loop: the mark fades and settles
            // to 93% while the workspace comes in.
            exitTransition = { authExitTransition(motionEnabled) },
        ) {
            AuthScreen(viewModel = authViewModel)
        }
        composable(AppRoute.ONBOARDING) {
            OnboardingScreen()
        }
        composable(AppRoute.MAIN) {
            MainScaffold(
                authViewModel = authViewModel,
                paidProjectsEnabled = paidProjectsEnabled,
                pendingDeepLink = pendingDeepLink,
                onDeepLinkConsumed = shellViewModel::consumeDeepLink,
                // From the dashboard card and the Reports archive, which name no card
                // — the viewer resumes where it was left today, or starts at the top
                // — and from "What's new", which asks for the first.
                onOpenOrbit = { year, startCard ->
                    navController.navigate(AppRoute.orbit(year, startCard)) { launchSingleTop = true }
                },
            )
        }
        composable(
            route = AppRoute.ORBIT,
            arguments = listOf(
                navArgument(AppRoute.ORBIT_ARG_YEAR) { type = NavType.StringType },
                navArgument(AppRoute.ORBIT_ARG_START) {
                    type = NavType.IntType
                    defaultValue = AppRoute.ORBIT_NO_START
                },
            ),
        ) {
            OrbitViewerScreen(
                onClose = { navController.popBackStack(AppRoute.ORBIT, inclusive = true) },
                onOpenReports = {
                    // The main screen picks this up when it is back on top and
                    // switches to the Reports tab itself.
                    shellViewModel.submitDeepLink(OrbitDeepLink.REPORTS)
                    navController.popBackStack(AppRoute.ORBIT, inclusive = true)
                },
            )
        }
    }
}

private fun authExitTransition(motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeOut(tween(0))
    } else {
        fadeOut(tween(AuroraMotion.LoaderExitMillis, easing = AuroraEaseInOut)) +
            scaleOut(
                targetScale = 0.93f,
                animationSpec = tween(AuroraMotion.LoaderExitMillis, easing = AuroraEaseInOut),
            )
    }

private fun rootEnterTransition(motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeIn(tween(0))
    } else {
        fadeIn(tween(AuroraMotion.ContentCrossfadeMillis, easing = AuroraEaseOut))
    }

private fun rootExitTransition(motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeOut(tween(0))
    } else {
        fadeOut(tween(AuroraMotion.ContentCrossfadeMillis))
    }

private fun rootPopEnterTransition(motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeIn(tween(0))
    } else {
        slideInHorizontally(tween(250, easing = AuroraEaseOut)) { it / 5 } +
            fadeIn(tween(AuroraMotion.FadeMillis, easing = AuroraEaseOut))
    }

private fun rootPopExitTransition(motionEnabled: Boolean) =
    if (!motionEnabled) {
        fadeOut(tween(0))
    } else {
        slideOutHorizontally(tween(180, easing = AuroraEaseOut)) { -it / 5 } +
            fadeOut(tween(AuroraMotion.PressMillis))
    }

