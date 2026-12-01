package com.elmtrackr.app.data.clockfaces

import com.elmtrackr.app.billing.ClockFacePackEntitlements
import com.elmtrackr.app.billing.FreeClockFacePackEntitlements
import com.elmtrackr.app.data.local.preferences.AppPreferenceValues
import com.elmtrackr.app.data.local.preferences.ClockFacePreferences
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.fake.FakeClockFacePreferences
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/**
 * The one path that adds or removes a pack.
 *
 * `SettingsViewModelTest` still covers the same behaviour through the view model,
 * unchanged, which is the evidence that moving the code here changed nothing for
 * the store. These are the installer's own rules, including the two the store
 * never needed a name for: an answer for every outcome, and a failed write that is
 * an answer rather than a crash.
 */
class ClockFacePackInstallerTest {

    /** Paid packs on and nothing bought: only bundled and free packs are entitled. */
    private val nothingBought = object : ClockFacePackEntitlements {
        override suspend fun isEntitled(pack: ClockFaceGroup) = pack.isBundled || pack.isFree
        override suspend fun anyPackRequiresPurchase() = true
        override fun observeOwned(): Flow<Set<ClockFaceGroup>> = flowOf(emptySet())
    }

    // ── install ───────────────────────────────────────────────────────────────

    @Test
    fun `an entitled pack is installed`() = runTest {
        val prefs = FakeClockFacePreferences()
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        assertEquals(ClockFacePackInstallResult.INSTALLED, installer.install(ClockFaceGroup.NATURE))

        assertEquals(setOf("NATURE"), prefs.installedClockFacePacks)
    }

    @Test
    fun `installing keeps the packs that were already there`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("NATURE"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        installer.install(ClockFaceGroup.HOLIDAY)

        assertEquals(setOf("NATURE", "HOLIDAY"), prefs.installedClockFacePacks)
    }

    @Test
    fun `installing a pack that is already there is still installed`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("HOLIDAY"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        assertEquals(ClockFacePackInstallResult.INSTALLED, installer.install(ClockFaceGroup.HOLIDAY))
        assertEquals(setOf("HOLIDAY"), prefs.installedClockFacePacks)
    }

    @Test
    fun `a pack that is for sale and not bought is not entitled, and nothing is written`() = runTest {
        val prefs = FakeClockFacePreferences(initialRemovedPacks = setOf("NATURE"))
        val installer = ClockFacePackInstaller(nothingBought, prefs)

        assertEquals(ClockFacePackInstallResult.NOT_ENTITLED, installer.install(ClockFaceGroup.NATURE))

        assertEquals(emptySet<String>(), prefs.installedClockFacePacks)
        // Not even the removed record: a refused add is not a decision to un-remove.
        assertEquals(setOf("NATURE"), prefs.removedClockFacePacks)
    }

    @Test
    fun `the free Holiday pack is installed with paid packs on and nothing bought`() = runTest {
        val prefs = FakeClockFacePreferences()
        val installer = ClockFacePackInstaller(nothingBought, prefs)

        assertEquals(ClockFacePackInstallResult.INSTALLED, installer.install(ClockFaceGroup.HOLIDAY))

        assertEquals(setOf("HOLIDAY"), prefs.installedClockFacePacks)
    }

    @Test
    fun `adding clears the removed record for that pack and no other`() = runTest {
        val prefs = FakeClockFacePreferences(initialRemovedPacks = setOf("HOLIDAY", "NATURE"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        installer.install(ClockFaceGroup.HOLIDAY)

        assertEquals(setOf("NATURE"), prefs.removedClockFacePacks)
    }

    @Test
    fun `adding leaves the recent faces alone`() = runTest {
        // The installer has no way to change the selected face — it is not handed the
        // settings — and it must not reach for the history either.
        val prefs = FakeClockFacePreferences(initial = listOf("VINYL", "CLASSIC"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        installer.install(ClockFaceGroup.HOLIDAY)

        assertEquals(listOf("VINYL", "CLASSIC"), prefs.recentClockFaces)
    }

    @Test
    fun `a write that fails is answered, not thrown`() = runTest {
        val installer = ClockFacePackInstaller(
            FreeClockFacePackEntitlements(),
            FailingPreferences(IOException("disk full")),
        )

        assertEquals(ClockFacePackInstallResult.FAILED, installer.install(ClockFaceGroup.HOLIDAY))
    }

    @Test
    fun `an entitlement check that fails is answered, not thrown`() = runTest {
        val broken = object : ClockFacePackEntitlements {
            override suspend fun isEntitled(pack: ClockFaceGroup): Boolean = throw IllegalStateException("billing")
            override suspend fun anyPackRequiresPurchase() = true
            override fun observeOwned(): Flow<Set<ClockFaceGroup>> = flowOf(emptySet())
        }
        val prefs = FakeClockFacePreferences()

        assertEquals(
            ClockFacePackInstallResult.FAILED,
            ClockFacePackInstaller(broken, prefs).install(ClockFaceGroup.NATURE),
        )
        assertEquals(emptySet<String>(), prefs.installedClockFacePacks)
    }

    @Test
    fun `cancellation is not turned into a failure`() = runTest {
        val installer = ClockFacePackInstaller(
            FreeClockFacePackEntitlements(),
            FailingPreferences(CancellationException("scope cancelled")),
        )

        try {
            installer.install(ClockFaceGroup.HOLIDAY)
            fail("cancellation must propagate")
        } catch (expected: CancellationException) {
            // Structured concurrency depends on it.
        }
    }

    // ── remove ────────────────────────────────────────────────────────────────

    @Test
    fun `removing takes the pack off and records that it was removed`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("NATURE", "JOURNEYS"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        val fallback = installer.remove(ClockFaceGroup.NATURE, selected = ClockStyle.CLASSIC)

        assertNull(fallback)
        assertEquals(setOf("JOURNEYS"), prefs.installedClockFacePacks)
        assertEquals(setOf("NATURE"), prefs.removedClockFacePacks)
    }

    @Test
    fun `removing the pack that holds the selected face answers with a bundled face to move to`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("JOURNEYS"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        val fallback = installer.remove(ClockFaceGroup.JOURNEYS, selected = ClockStyle.VINYL)

        assertEquals(ClockFaceGroup.ESSENTIALS.faces.first(), fallback)
        assertEquals(emptySet<String>(), prefs.installedClockFacePacks)
    }

    @Test
    fun `a bundled pack cannot be removed`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("NATURE"))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        assertNull(installer.remove(ClockFaceGroup.ESSENTIALS, selected = ClockStyle.CLASSIC))

        assertEquals(setOf("NATURE"), prefs.installedClockFacePacks)
        assertEquals(emptySet<String>(), prefs.removedClockFacePacks)
    }

    @Test
    fun `a free pack is removed like any other, and can be added back`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("HOLIDAY"))
        val installer = ClockFacePackInstaller(nothingBought, prefs)

        installer.remove(ClockFaceGroup.HOLIDAY, selected = ClockStyle.CLASSIC)
        assertEquals(setOf("HOLIDAY"), prefs.removedClockFacePacks)

        assertEquals(ClockFacePackInstallResult.INSTALLED, installer.install(ClockFaceGroup.HOLIDAY))
        assertEquals(setOf("HOLIDAY"), prefs.installedClockFacePacks)
        assertEquals(emptySet<String>(), prefs.removedClockFacePacks)
    }

    // ── what callers read ─────────────────────────────────────────────────────

    @Test
    fun `the stored packs are the stored set, with unknown names dropped`() = runTest {
        val prefs = FakeClockFacePreferences(initialPacks = setOf("HOLIDAY", "holiday", "RETIRED_PACK", " nature "))
        val installer = ClockFacePackInstaller(FreeClockFacePackEntitlements(), prefs)

        assertEquals(setOf(ClockFaceGroup.HOLIDAY, ClockFaceGroup.NATURE), installer.storedPacks.first())
    }

    @Test
    fun `whether packs are sold comes from the entitlements`() = runTest {
        assertTrue(ClockFacePackInstaller(nothingBought, FakeClockFacePreferences()).sellsPacks())
        assertFalse(
            ClockFacePackInstaller(FreeClockFacePackEntitlements(), FakeClockFacePreferences()).sellsPacks(),
        )
    }

    /** Reads normally; every write throws. */
    private class FailingPreferences(private val failure: Throwable) : ClockFacePreferences {
        override val preferences: Flow<AppPreferenceValues> = flowOf(AppPreferenceValues())
        override suspend fun setRecentClockFaces(styleNames: List<String>) = throw failure
        override suspend fun setInstalledClockFacePacks(packNames: Set<String>) = throw failure
        override suspend fun setRemovedClockFacePacks(packNames: Set<String>) = throw failure
    }
}
