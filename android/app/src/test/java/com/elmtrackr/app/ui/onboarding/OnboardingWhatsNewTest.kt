package com.elmtrackr.app.ui.onboarding

import com.elmtrackr.app.domain.model.Profile
import com.elmtrackr.app.domain.whatsnew.WHATS_NEW_RELEASE
import com.elmtrackr.app.fake.FakeAppLockPreferencesStore
import com.elmtrackr.app.fake.FakeAuthRepository
import com.elmtrackr.app.fake.FakeCompensationProfilesRepository
import com.elmtrackr.app.fake.FakeFeatureDiscoveryPreferences
import com.elmtrackr.app.fake.FakeOnboardingPreferences
import com.elmtrackr.app.fake.FakeSettingsRepository
import com.elmtrackr.app.fake.FakeSetupChecklistPreferences
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * Completing onboarding records the current release as seen, so a new install never
 * meets the "What's new" sequence (decision D6): there is nothing in the release
 * that is new to someone who has just been shown the app.
 *
 * Apart from `OnboardingViewModelTest` because that one runs under Robolectric and
 * this needs nothing from Android: completing onboarding with the app lock left as
 * it is touches only repositories and preferences.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingWhatsNewTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val onboardingPrefs = FakeOnboardingPreferences()
    private val discovery = FakeFeatureDiscoveryPreferences()
    private val auth = FakeAuthRepository().apply {
        setProfile(Profile("u1", "test@test.com", null, Instant.EPOCH, Instant.EPOCH))
    }

    private fun viewModel() = OnboardingViewModel(
        settingsRepository = settings,
        compensationProfilesRepository = FakeCompensationProfilesRepository(),
        appPreferences = onboardingPrefs,
        appLockPreferences = FakeAppLockPreferencesStore(),
        authRepository = auth,
        featureDiscoveryPreferences = discovery,
        setupChecklistPreferences = FakeSetupChecklistPreferences(),
    )

    private val valid = OnboardingInput(
        displayName = "Test User",
        dailyOvertimeHours = 8.0,
        weeklyOvertimeHours = 40.0,
    )

    @Test
    fun `completing onboarding records this release as seen`() = runTest {
        val vm = viewModel()
        assertNull(discovery.whatsNewSeenRelease)

        vm.completeOnboarding(valid)
        advanceUntilIdle()

        assertEquals(OnboardingUiState.Completed, vm.uiState.value)
        assertTrue(onboardingPrefs.onboardingCompleted)
        assertEquals(WHATS_NEW_RELEASE, discovery.whatsNewSeenRelease)
        assertEquals(1, discovery.whatsNewSeenWrites)
    }

    /** Recorded with the completion, not before it: a wizard abandoned midway has shown nothing. */
    @Test
    fun `an onboarding that is not completed records nothing`() = runTest {
        val vm = viewModel()

        vm.completeOnboarding(valid.copy(dailyOvertimeHours = 0.0))
        advanceUntilIdle()

        assertTrue(vm.uiState.value is OnboardingUiState.ValidationError)
        assertNull(discovery.whatsNewSeenRelease)
    }

    @Test
    fun `with nobody signed in nothing is completed and nothing is recorded`() = runTest {
        auth.setProfile(null)
        val vm = viewModel()

        vm.completeOnboarding(valid)
        advanceUntilIdle()

        assertTrue(vm.uiState.value is OnboardingUiState.ValidationError)
        assertNull(discovery.whatsNewSeenRelease)
    }
}
