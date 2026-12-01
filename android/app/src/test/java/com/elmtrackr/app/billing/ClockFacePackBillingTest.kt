package com.elmtrackr.app.billing

import com.elmtrackr.app.fake.FakePurchasePreferences
import com.elmtrackr.app.ui.settings.ClockFaceGroup
import com.elmtrackr.app.ui.settings.ClockFacePacks
import com.elmtrackr.app.domain.model.ClockStyle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules that decide who pays for what.
 *
 * All of it pure: the product catalog, the ownership union and the free-era
 * grant. Nothing here needs Play, which is the point — these are the decisions
 * that would be expensive to get wrong and impossible to check by hand once they
 * are behind a billing client.
 */
class ClockFacePackBillingTest {

    /** One pack's price in micros. The unit is arbitrary; the ratios are the test. */
    private val PACK_MICROS = 10_000_000L


    // ── Catalog ───────────────────────────────────────────────────────────────

    /**
     * The guard that matters most: a pack added to the catalog without a Play
     * product would be permanently unbuyable, and the only symptom in the app is
     * a Buy button that does nothing.
     */
    @Test
    fun `every sellable pack has a product id and every id maps back`() {
        // Every pack that is not free is sold: the guard still covers a pack added to
        // the catalogue tomorrow, which is sellable unless it says otherwise.
        assertEquals(
            ClockFaceGroup.packs.filterNot { it.isFree },
            ClockFacePackProducts.purchasablePacks,
        )
        ClockFacePackProducts.purchasablePacks.forEach { pack ->
            val id = ClockFacePackProducts.productId(pack)
            assertTrue("$pack has no product id", id != null)
            assertEquals(pack, ClockFacePackProducts.packOf(id!!))
        }
    }

    // ── Free packs ────────────────────────────────────────────────────────────

    /**
     * The Holiday pack is free in every billing mode, and "free" has to mean there
     * is nothing to charge: no id to ask Play about, no row in the price list. A
     * product that exists can be sold by a later release that forgot why it should
     * not be.
     */
    @Test
    fun `a free pack has no product and is never for sale`() {
        val free = ClockFaceGroup.entries.filter { it.isFree }
        assertEquals(listOf(ClockFaceGroup.HOLIDAY), free)

        free.forEach { pack ->
            assertNull("$pack must not have a product id", ClockFacePackProducts.productId(pack))
            assertFalse("$pack must not be purchasable", pack in ClockFacePackProducts.purchasablePacks)
            assertFalse(
                "no product id may name $pack",
                ClockFacePackProducts.all.any { it.contains(pack.name.lowercase()) },
            )
            assertNull(ClockFacePackProducts.packOf("clock_faces_" + pack.name.lowercase()))
        }
    }

    /**
     * The ids asked of Play, pinned. Adding the Holiday pack must leave this list
     * exactly as it was: seven packs and the bundle.
     */
    @Test
    fun `the product list is unchanged by a free pack`() {
        assertEquals(
            listOf(
                "clock_faces_progress",
                "clock_faces_atmosphere",
                "clock_faces_nature",
                "clock_faces_journeys",
                "clock_faces_payday",
                "clock_faces_nerds",
                "clock_faces_evolution",
                ClockFacePackProducts.ALL_PACKS,
            ),
            ClockFacePackProducts.all,
        )
    }

    /**
     * "Every pack" is a product with a price, and what it grants is what was paid
     * for. A free pack is not part of it — it was never anyone's to sell.
     */
    @Test
    fun `the everything product does not claim a free pack`() {
        val granted = ClockFacePackProducts.packsGrantedBy(ClockFacePackProducts.ALL_PACKS)

        assertFalse(ClockFaceGroup.HOLIDAY in granted)
    }

    /**
     * Paid packs on, nothing bought, nothing grandfathered: the free pack can
     * still be added, and a sold one still cannot. This is the rule
     * `PlayClockFacePackStore.isEntitled` and the gallery's Add-or-Buy both read.
     */
    @Test
    fun `a free pack may be added by someone who owns nothing`() {
        val owned = emptySet<ClockFaceGroup>()

        assertTrue(ClockFacePackOwnership.mayAdd(ClockFaceGroup.HOLIDAY, owned))
        assertTrue(ClockFacePackOwnership.mayAdd(ClockFaceGroup.ESSENTIALS, owned))
        assertFalse(ClockFacePackOwnership.mayAdd(ClockFaceGroup.PAYDAY, owned))
        assertTrue(ClockFacePackOwnership.mayAdd(ClockFaceGroup.PAYDAY, setOf(ClockFaceGroup.PAYDAY)))
    }

    /**
     * The gallery draws Add for an owned pack and Buy for the rest. With nothing
     * owned the free pack reads as owned, has no price, and is not on the list of
     * things still for sale — so there is no state in which it shows a Buy button.
     */
    @Test
    fun `the storefront never offers a free pack for sale`() {
        val nothingOwned = storefront(owned = emptySet())

        assertTrue(nothingOwned.isOwned(ClockFaceGroup.HOLIDAY))
        assertFalse(nothingOwned.isOwned(ClockFaceGroup.PAYDAY))
        assertNull(nothingOwned.priceOf(ClockFaceGroup.HOLIDAY))
        assertFalse(ClockFaceGroup.HOLIDAY in nothingOwned.unownedPacks)
    }

    /**
     * Owning every sold pack is owning everything. If the free pack counted, the
     * store would go on advertising the bundle to someone with nothing left to buy.
     */
    @Test
    fun `everything is owned without the free pack being in the owned set`() {
        val done = storefront(owned = ClockFacePackProducts.purchasablePacks.toSet())

        assertFalse(ClockFaceGroup.HOLIDAY in done.owned)
        assertTrue(done.everythingOwned)
        assertFalse(done.offerAllPacks)
    }

    /**
     * A device that had the Holiday pack when packs became paid lists it in the
     * free-era grant like any other installed pack. Harmless, and stated so that
     * nobody "fixes" it into a special case: the grant is a record of what was
     * installed, and being in it changes nothing for a pack that is free anyway.
     */
    @Test
    fun `a free pack in the free-era seed changes nothing`() {
        val seed = ClockFacePackOwnership.grandfatherSeed(setOf("HOLIDAY", "NATURE"))

        assertEquals(setOf(ClockFaceGroup.HOLIDAY, ClockFaceGroup.NATURE), seed)
        assertTrue(ClockFacePackOwnership.mayAdd(ClockFaceGroup.HOLIDAY, seed))
    }

    /** The bundled pack is not sold, and must not accidentally acquire a price. */
    @Test
    fun `the bundled pack has no product`() {
        assertNull(ClockFacePackProducts.productId(ClockFaceGroup.ESSENTIALS))
        assertFalse(ClockFaceGroup.ESSENTIALS in ClockFacePackProducts.purchasablePacks)
    }

    /**
     * Product ids are permanent the moment the product exists in Play Console:
     * a renamed enum constant would mint a *different* id that existing buyers
     * do not own. Pinning the string is what turns that mistake into a test
     * failure instead of a support queue.
     */
    @Test
    fun `the payday product id is pinned for good`() {
        assertEquals(
            "clock_faces_payday",
            ClockFacePackProducts.productId(ClockFaceGroup.PAYDAY),
        )
    }

    /**
     * Play only accepts lowercase letters, digits, underscores and periods, and
     * rejects an upload rather than the product — so a bad id is found at release
     * time, on a deadline, by someone who did not write it.
     */
    @Test
    fun `product ids are shaped the way Play requires`() {
        val allowed = Regex("^[a-z0-9][a-z0-9_.]*$")
        ClockFacePackProducts.all.forEach { id ->
            assertTrue("'$id' is not a valid Play product id", allowed.matches(id))
        }
    }

    @Test
    fun `the everything product grants every sellable pack`() {
        assertEquals(
            ClockFacePackProducts.purchasablePacks.toSet(),
            ClockFacePackProducts.packsGrantedBy(ClockFacePackProducts.ALL_PACKS),
        )
    }

    /**
     * A product retired in a later version, or one a newer build sold to the same
     * Google account, must not stop the ids beside it from being honoured.
     */
    @Test
    fun `an unknown product id grants nothing and blocks nothing`() {
        val granted = ClockFacePackProducts.packsGrantedBy(
            listOf("clock_faces_atlantis", ClockFacePackProducts.productId(ClockFaceGroup.NATURE)!!),
        )

        assertEquals(setOf(ClockFaceGroup.NATURE), granted)
    }

    // ── Ownership ─────────────────────────────────────────────────────────────

    @Test
    fun `a purchase grants its pack`() {
        val owned = ClockFacePackOwnership.owned(
            purchasedProductIds = listOf(ClockFacePackProducts.productId(ClockFaceGroup.PROGRESS)!!),
            grandfathered = emptySet(),
        )

        assertEquals(setOf(ClockFaceGroup.PROGRESS), owned)
    }

    @Test
    fun `the free-era grant is honoured with no purchase behind it`() {
        val owned = ClockFacePackOwnership.owned(
            purchasedProductIds = emptyList(),
            grandfathered = setOf(ClockFaceGroup.NATURE),
        )

        assertEquals(setOf(ClockFaceGroup.NATURE), owned)
    }

    /**
     * The bundled pack is free by being bundled, not by being owned. Letting it
     * into the owned set would give the question two answers.
     */
    @Test
    fun `the bundled pack is never reported as owned`() {
        val owned = ClockFacePackOwnership.owned(
            purchasedProductIds = emptyList(),
            grandfathered = setOf(ClockFaceGroup.ESSENTIALS, ClockFaceGroup.NATURE),
        )

        assertEquals(setOf(ClockFaceGroup.NATURE), owned)
    }

    @Test
    fun `the free-era seed takes exactly the packs the device had`() {
        val seed = ClockFacePackOwnership.grandfatherSeed(setOf("NATURE", "JOURNEYS"))

        assertEquals(setOf(ClockFaceGroup.NATURE, ClockFaceGroup.JOURNEYS), seed)
    }

    @Test
    fun `the free-era seed drops names that no longer exist`() {
        val seed = ClockFacePackOwnership.grandfatherSeed(setOf("NATURE", "FELLOWSHIP"))

        assertEquals(setOf(ClockFaceGroup.NATURE), seed)
    }

    // ── Restoring ─────────────────────────────────────────────────────────────

    /**
     * The reinstall case, and the reason this rule exists.
     *
     * `one-time-products.md` §6 promises it in as many words: *uninstall and
     * reinstall — packs come back with no restore button pressed*. A fresh
     * install knows nothing, so everything Play reports is new to it and every
     * pack is restored — which is what
     * [ClockFacePackBillingCoordinator] then installs.
     */
    @Test
    fun `a device that knows nothing restores everything Play reports`() {
        val restored = ClockFacePackOwnership.restoredBy(
            reportedProductIds = listOf(ClockFacePackProducts.productId(ClockFaceGroup.PAYDAY)!!),
            cachedProductIds = emptySet(),
        )

        assertEquals(setOf(ClockFaceGroup.PAYDAY), restored)
    }

    /**
     * The half that stops the rule becoming a nuisance.
     *
     * A refresh runs on every foreground. If it reported everything the account
     * owns rather than what is new, a pack the user deliberately removed would
     * be pushed back onto their list the next time the app started, and no
     * amount of removing it would make it stay gone.
     */
    @Test
    fun `a pack the device already knew about is not restored again`() {
        val payday = ClockFacePackProducts.productId(ClockFaceGroup.PAYDAY)!!

        val restored = ClockFacePackOwnership.restoredBy(
            reportedProductIds = listOf(payday),
            cachedProductIds = listOf(payday),
        )

        assertEquals(emptySet<ClockFaceGroup>(), restored)
    }

    /**
     * Bought one pack, then bought everything. Only the packs the bundle
     * actually adds are restored — the one already owned is not new.
     */
    @Test
    fun `the bundle restores what it adds and not what was already owned`() {
        val restored = ClockFacePackOwnership.restoredBy(
            reportedProductIds = listOf(ClockFacePackProducts.ALL_PACKS),
            cachedProductIds = listOf(ClockFacePackProducts.productId(ClockFaceGroup.NATURE)!!),
        )

        assertEquals(
            ClockFacePackProducts.purchasablePacks.toSet() - ClockFaceGroup.NATURE,
            restored,
        )
    }

    /**
     * A refund is a removal, not a restore. Play stops reporting the id, the
     * cache is replaced with Play's answer, and nothing is handed back.
     */
    @Test
    fun `a purchase Play no longer reports restores nothing`() {
        val restored = ClockFacePackOwnership.restoredBy(
            reportedProductIds = emptySet(),
            cachedProductIds = listOf(ClockFacePackProducts.productId(ClockFaceGroup.PAYDAY)!!),
        )

        assertEquals(emptySet<ClockFaceGroup>(), restored)
    }

    /** An id this build does not sell must not restore a pack, or block one. */
    @Test
    fun `an unknown reported id restores nothing and blocks nothing`() {
        val restored = ClockFacePackOwnership.restoredBy(
            reportedProductIds = listOf(
                "clock_faces_atlantis",
                ClockFacePackProducts.productId(ClockFaceGroup.PAYDAY)!!,
            ),
            cachedProductIds = emptySet(),
        )

        assertEquals(setOf(ClockFaceGroup.PAYDAY), restored)
    }

    // ── Grandfathering ────────────────────────────────────────────────────────

    @Test
    fun `grandfathering grants what was installed when packs became paid`() = runTest {
        val purchases = FakePurchasePreferences(installedPacks = setOf("NATURE"))
        val grandfathering = ClockFacePackGrandfathering(
            purchasePreferences = purchases,
        )

        grandfathering.seedIfNeeded()

        assertEquals(setOf("NATURE"), purchases.grandfatheredClockFacePacks)
        assertTrue(purchases.grandfatheringDone)
    }

    /**
     * Running twice must not re-seed. A user who grandfathered nothing, then
     * bought a pack, then reopened the app would otherwise have the second run
     * overwrite their purchase-derived state with whatever they happened to have
     * installed.
     */
    @Test
    fun `grandfathering runs once`() = runTest {
        val purchases = FakePurchasePreferences(
            grandfathered = emptySet(),
            grandfatheringDone = true,
            installedPacks = setOf("NATURE"),
        )
        val grandfathering = ClockFacePackGrandfathering(
            purchasePreferences = purchases,
        )

        grandfathering.seedIfNeeded()

        assertEquals(emptySet<String>(), purchases.grandfatheredClockFacePacks)
    }

    /**
     * Nobody is charged for a pack they never took, and granting nothing is a
     * real outcome rather than a failed migration.
     */
    @Test
    fun `a device with no packs grandfathers nothing and is still marked done`() = runTest {
        val purchases = FakePurchasePreferences()
        val grandfathering = ClockFacePackGrandfathering(
            purchasePreferences = purchases,
        )

        grandfathering.seedIfNeeded()

        assertEquals(emptySet<String>(), purchases.grandfatheredClockFacePacks)
        assertTrue(purchases.grandfatheringDone)
    }

    @Test
    fun `grandfathering does not spend the marker when entitlements cannot be read`() = runTest {
        val purchases = FakePurchasePreferences(
            installedPacks = setOf("NATURE"),
            seedSnapshotReadable = false,
        )
        val grandfathering = ClockFacePackGrandfathering(
            purchasePreferences = purchases,
        )

        grandfathering.seedIfNeeded()

        assertEquals(emptySet<String>(), purchases.grandfatheredClockFacePacks)
        assertFalse(purchases.grandfatheringDone)
    }

    // ── The invariant paid packs must not break ───────────────────────────────

    /**
     * Charging for packs must never take away the face someone is looking at.
     *
     * [ClockFacePacks.available] adds the group holding the selection regardless
     * of ownership, so a face that arrived by sync from another device stays
     * usable even though nothing on this device ever paid for it. This is the
     * test that fails if ownership is ever wired into availability.
     */
    @Test
    fun `a selected face stays available even when its pack is not owned`() {
        val available = ClockFacePacks.available(stored = emptySet(), selected = ClockStyle.VINYL)

        assertTrue(ClockFaceGroup.JOURNEYS in available)
    }

    // ── What the bundle is allowed to claim ───────────────────────────────────

    /**
     * What the packs [owned] does not cover would cost bought separately.
     *
     * The bundle badge is a comparison against this, so every boundary in these tests is
     * expressed relative to it instead of as a figure that silently encodes how many
     * packs the catalogue happens to hold.
     */
    private fun breakEvenMicros(owned: Set<ClockFaceGroup> = emptySet()): Long =
        ClockFacePackProducts.purchasablePacks.count { it !in owned } * PACK_MICROS

    private fun storefront(
        owned: Set<ClockFaceGroup> = emptySet(),
        packMicros: Long = PACK_MICROS,
        bundleMicros: Long? = 30_000_000L,
    ) = ClockFacePackStorefront(
        owned = owned,
        priceMicros = ClockFacePackProducts.purchasablePacks.associateWith { packMicros },
        allPacksPriceMicros = bundleMicros,
        availability = BillingAvailability.AVAILABLE,
    )

    /**
     * Every unowned pack at [PACK_MICROS] each, against a bundle at half the total, is
     * 50% off.
     *
     * Derived from the catalogue rather than written as a literal. The previous version
     * asserted 40 because five packs at 10 against a bundle of 30 is 40% — true, and it
     * failed the moment a sixth pack shipped. The rule under test is
     * `1 - bundle / sum(unowned)`, which has nothing to say about how many packs exist.
     */
    @Test
    fun `the saving is measured against the packs the bundle would add`() {
        val total = breakEvenMicros()
        assertEquals(50, storefront(bundleMicros = total / 2).allPacksSavingPercent)
        assertEquals(25, storefront(bundleMicros = total * 3 / 4).allPacksSavingPercent)
    }

    /**
     * Someone who already owns two packs is not saving anything on those. A badge
     * computed from the full catalogue would overstate the deal by exactly what
     * they had already paid.
     */
    @Test
    fun `owned packs are excluded from the saving`() {
        val owned = setOf(ClockFaceGroup.NATURE, ClockFaceGroup.JOURNEYS)
        // Priced exactly at what the remaining packs cost: break-even, so no claim.
        val breakEven = breakEvenMicros(owned)
        assertNull(storefront(owned = owned, bundleMicros = breakEven).allPacksSavingPercent)
        // And a bundle that ignores the two already paid for would look like a deal
        // against the full catalogue while being break-even against what is left.
        assertNull(storefront(owned = owned, bundleMicros = breakEvenMicros()).allPacksSavingPercent)
    }

    /**
     * A bundle priced at or above the sum claims nothing.
     *
     * Equal counts as not cheaper: "save 0%" is a worse thing to print than nothing at
     * all. The boundary is stated relative to the break-even total, so it stays a
     * statement about the rule as the catalogue grows.
     */
    @Test
    fun `no badge when the bundle is not actually cheaper`() {
        val breakEven = breakEvenMicros()
        assertNull("above the total", storefront(bundleMicros = breakEven + PACK_MICROS).allPacksSavingPercent)
        assertNull("exactly the total", storefront(bundleMicros = breakEven).allPacksSavingPercent)
        assertEquals(
            "a micro under the total is a real, if tiny, saving",
            0,
            storefront(bundleMicros = breakEven - 1L).allPacksSavingPercent,
        )
        assertEquals(20, storefront(bundleMicros = breakEven * 4 / 5).allPacksSavingPercent)
    }

    /** Play has not answered yet. Nothing is claimed until it does. */
    @Test
    fun `no badge before prices arrive`() {
        assertNull(storefront(bundleMicros = null).allPacksSavingPercent)
        assertNull(
            ClockFacePackStorefront(allPacksPriceMicros = 1L).allPacksSavingPercent,
        )
    }

    /**
     * One pack short, the bundle is never the right advice: it is either worse
     * value or asks the user to pay again for what they have.
     */
    @Test
    fun `the bundle is not offered when a single pack is left`() {
        val nearlyDone = storefront(
            owned = ClockFacePackProducts.purchasablePacks.drop(1).toSet(),
        )

        assertFalse(nearlyDone.offerAllPacks)
        assertNull(nearlyDone.allPacksSavingPercent)
    }

    @Test
    fun `the bundle is offered while two or more packs are unowned`() {
        assertTrue(storefront().offerAllPacks)
        assertTrue(storefront(owned = setOf(ClockFaceGroup.NATURE)).offerAllPacks)
    }

    @Test
    fun `nothing is offered once everything is owned`() {
        val done = storefront(owned = ClockFacePackProducts.purchasablePacks.toSet())

        assertTrue(done.everythingOwned)
        assertFalse(done.offerAllPacks)
    }

    /** The free storefront must keep behaving exactly as the free era did. */
    @Test
    fun `with billing off every pack reads as owned`() {
        val storefront = FreeClockFacePackStore().storefront.value

        assertTrue(storefront.everythingOwned)
        ClockFaceGroup.entries.forEach { assertTrue(storefront.isOwned(it)) }
    }
}
