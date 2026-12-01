package com.elmtrackr.app.ui.settings

import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.fake.FakeFeatureDiscoveryPreferences
import com.elmtrackr.app.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The "New" badge on the Seasonal touches row: shown until the row has been seen once. */
@OptIn(ExperimentalCoroutinesApi::class)
class SeasonalRowDiscoveryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `the answer is unknown until the stored value has been read`() {
        val vm = SeasonalRowDiscoveryViewModel(FakeFeatureDiscoveryPreferences())
        // Nothing is collecting yet, so nothing has been read: not "seen", not "new".
        assertNull(vm.rowSeen.value)
    }

    @Test
    fun `a device that has never shown the row reports it as not seen`() = runTest {
        val vm = SeasonalRowDiscoveryViewModel(FakeFeatureDiscoveryPreferences())
        val seen = mutableListOf<Boolean?>()
        val job = launch { vm.rowSeen.collect { seen.add(it) } }
        advanceUntilIdle()

        assertEquals(false, seen.last())
        job.cancel()
    }

    @Test
    fun `marking the row seen is stored and reported`() = runTest {
        val prefs = FakeFeatureDiscoveryPreferences()
        val vm = SeasonalRowDiscoveryViewModel(prefs)
        val seen = mutableListOf<Boolean?>()
        val job = launch { vm.rowSeen.collect { seen.add(it) } }
        advanceUntilIdle()

        vm.markRowSeen()
        advanceUntilIdle()

        assertTrue(prefs.seasonalRowSeen)
        assertEquals(true, seen.last())
        job.cancel()
    }

    @Test
    fun `a row seen on an earlier visit stays seen`() = runTest {
        val vm = SeasonalRowDiscoveryViewModel(
            FakeFeatureDiscoveryPreferences(AppPreferenceValues(seasonalRowSeen = true)),
        )
        val seen = mutableListOf<Boolean?>()
        val job = launch { vm.rowSeen.collect { seen.add(it) } }
        advanceUntilIdle()

        assertEquals(true, seen.last())
        job.cancel()
    }

    @Test
    fun `marking the row seen leaves the other one-time nudges alone`() = runTest {
        val prefs = FakeFeatureDiscoveryPreferences(
            AppPreferenceValues(projectsGuideSeen = true, refundReminderDismissedMonth = "2026-12"),
        )
        val vm = SeasonalRowDiscoveryViewModel(prefs)

        vm.markRowSeen()
        advanceUntilIdle()

        assertTrue(prefs.projectsGuideSeen)
        assertEquals("2026-12", prefs.refundReminderDismissedMonth)
        assertEquals(false, prefs.paidProjectsDiscoveryDismissed)
    }
}
