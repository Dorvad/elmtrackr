package com.elmtrackr.app.data.local.preferences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.elmtrackr.app.ScreenshotTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The store against a real DataStore file.
 *
 * `runBlocking` rather than `runTest`: DataStore writes on its own dispatcher, so a
 * virtual-time scheduler would report idle while a write is still in flight.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = ScreenshotTestApplication::class)
class DataStoreOrbitPreferencesTest {

    private lateinit var store: DataStoreOrbitPreferences

    @Before
    fun setUp() {
        store = DataStoreOrbitPreferences(ApplicationProvider.getApplicationContext<Context>())
        // The DataStore delegate is one instance per process and file, so state from
        // an earlier test in this class would otherwise leak into the next.
        runBlocking { store.clear() }
    }

    @Test
    fun `a fresh install remembers nothing`() = runBlocking {
        assertEquals(OrbitPreferenceValues(), store.snapshot())
    }

    @Test
    fun `opened years accumulate`() = runBlocking {
        store.markOpened(2026)
        store.markOpened(2027)
        store.markOpened(2026)
        assertEquals(setOf(2026, 2027), store.snapshot().openedYears)
    }

    @Test
    fun `dismissal and notification are stored per year`() = runBlocking {
        store.setDashboardDismissedYear(2026)
        store.setNotifiedYear(2026)
        val values = store.snapshot()
        assertEquals(2026, values.dashboardDismissedYear)
        assertEquals(2026, values.notifiedYear)

        store.setDashboardDismissedYear(2027)
        assertEquals(2027, store.snapshot().dashboardDismissedYear)
    }

    @Test
    fun `the resume point is saved and cleared as one`() = runBlocking {
        val resume = OrbitResume(year = 2026, cardIndex = 5, epochDay = 20_800)
        store.setResume(resume)
        assertEquals(resume, store.snapshot().resume)

        store.clearResume()
        assertNull(store.snapshot().resume)
    }

    @Test
    fun `clearing the resume point leaves the rest alone`() = runBlocking {
        store.markOpened(2026)
        store.setDashboardDismissedYear(2026)
        store.setResume(OrbitResume(year = 2026, cardIndex = 2, epochDay = 20_800))

        store.clearResume()

        val values = store.snapshot()
        assertEquals(setOf(2026), values.openedYears)
        assertEquals(2026, values.dashboardDismissedYear)
    }

    @Test
    fun `clear forgets everything, as sign-out and account deletion require`() = runBlocking {
        store.markOpened(2026)
        store.setDashboardDismissedYear(2026)
        store.setNotifiedYear(2026)
        store.setResume(OrbitResume(year = 2026, cardIndex = 2, epochDay = 20_800))

        store.clear()

        assertEquals(OrbitPreferenceValues(), store.snapshot())
    }
}
