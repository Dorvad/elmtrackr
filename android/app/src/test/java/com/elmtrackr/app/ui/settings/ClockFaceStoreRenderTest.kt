package com.elmtrackr.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.elmtrackr.app.ScreenshotTestApplication
import com.elmtrackr.app.billing.BillingAvailability
import com.elmtrackr.app.billing.ClockFacePackProducts
import com.elmtrackr.app.billing.ClockFacePackStorefront
import com.elmtrackr.app.domain.model.ClockStyle
import com.elmtrackr.app.domain.text.BidiText
import com.elmtrackr.app.ui.theme.ElmTrackrTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The clock face store: a library tab and a shop tab under one title.
 *
 * These are behaviour renders, not screenshots. What they pin down is the
 * store's contract: ownership is a tab, never a badge to decode; every pack
 * on the shelf shows its price at all times, in the button; every card's
 * showroom is open, a thumbnail brings its face into the hero and the hero
 * opens the full-screen look; and a purchase is confirmed by the strip on the
 * shelf, with the pack itself arriving under Your faces.
 *
 * The tall viewport is deliberate: it composes every lazy item — five open
 * showrooms and the bundle, now — so the tests
 * reach every card without having to disambiguate the list's scroll node from
 * the pagers that also scroll.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h4400dp", application = ScreenshotTestApplication::class)
class ClockFaceStoreRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun Store(
        availablePacks: Set<ClockFaceGroup>,
        storefront: ClockFacePackStorefront,
        justUnlocked: Set<ClockFaceGroup> = emptySet(),
        startInShop: Boolean = false,
        onBuyPack: (ClockFaceGroup) -> Unit = {},
        onInstallPack: (ClockFaceGroup) -> Unit = {},
        holidaySeason: Boolean = false,
    ) {
        ClockFaceStoreScreen(
            selected = ClockStyle.CLASSIC,
            availablePacks = availablePacks,
            storefront = storefront,
            justUnlocked = justUnlocked,
            appVersion = "1.2.4",
            onSelect = {},
            onInstallPack = onInstallPack,
            onBuyPack = onBuyPack,
            onBuyAllPacks = {},
            onRemovePack = {},
            onRestore = {},
            onDismissUnlocked = {},
            onBack = {},
            startInShop = startInShop,
            holidaySeason = holidaySeason,
        )
    }

    /** The featured card's button. The pack name is bidi-isolated, as on the shelf's buttons. */
    private val addHolidayLabel = "Add ${BidiText.isolate("Holiday")} pack"

    private fun freshInstallStorefront() = ClockFacePackStorefront(
        // Play prices what it sells, so a free pack has no entry here.
        prices = ClockFacePackProducts.purchasablePacks.associateWith { "₪5.00" },
        availability = BillingAvailability.AVAILABLE,
    )

    /**
     * Fresh install: the user lands on Your faces, where Essentials is a
     * picker and one quiet row admits the shop exists. Switching tabs puts
     * every pack on the shelf, priced, each showroom open on the pack's lead
     * face, and a thumbnail swaps the hero to the face it names.
     */
    @Test
    fun `the shop is a tab where every pack is priced and thumbnails drive the hero`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS),
                    storefront = freshInstallStorefront(),
                )
            }
        }

        // The library first: the bundled pack's tiles under its eyebrow.
        composeRule.onNodeWithText("Faces").assertIsDisplayed()
        composeRule.onNodeWithText("ESSENTIALS · INCLUDED").assertIsDisplayed()
        composeRule.onNodeWithText("₪5.00").assertDoesNotExist()

        composeRule.onNodeWithText("Shop").performClick()
        // Every pack that is sold is on the shelf with its price in its button. The
        // free Holiday pack is on the shelf too and carries none.
        composeRule
            .onAllNodes(hasText("₪5.00", substring = true))
            .assertCountEquals(ClockFacePackProducts.purchasablePacks.size)
        composeRule
            .onAllNodes(hasContentDescription("Payday", substring = true))
            .onFirst()
            .assertIsDisplayed()

        // The Progress card's hero leads with Aurora; tapping the Dial
        // thumbnail brings Dial into the hero instead.
        composeRule.onNodeWithContentDescription("Preview Aurora full screen").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dial").performClick()
        composeRule.onNodeWithContentDescription("Preview Dial full screen").assertIsDisplayed()
    }

    /** The hero is tappable, and what it opens can complete the purchase. */
    @Test
    fun `tapping a hero opens the full-screen look with the unlock action`() {
        var bought: ClockFaceGroup? = null
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS),
                    storefront = freshInstallStorefront(),
                    startInShop = true,
                    onBuyPack = { bought = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Dial").performClick()
        composeRule.onNodeWithContentDescription("Preview Dial full screen").performClick()
        // "Unlock %1$s · %2$s" now interpolates the pack name and the price through
        // BidiText.isolateAll, so the rendered label carries U+2068/U+2069 around each
        // and no longer equals the source string. Matched on the price substring, which
        // is contiguous inside its own isolate — rather than pasting invisible characters
        // into the test, which is how the next reader "fixes" the isolation back out.
        // Both fragments, because the price alone appears on every priced card. Each is
        // contiguous inside its own isolate, so a substring match finds them on the one
        // node that carries the whole label.
        val unlock = hasText("Progress", substring = true) and hasText("₪5.00", substring = true)
        composeRule.onNode(unlock).assertIsDisplayed()

        composeRule.onNode(unlock).performClick()
        assertEquals(ClockFaceGroup.PROGRESS, bought)
    }

    /**
     * The success strip is the purchase confirmation: inline on the shelf,
     * named, and itself the way over to the pack's new home on Your faces.
     */
    @Test
    fun `a just-unlocked pack shows the strip on the shelf and lands under your faces`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS, ClockFaceGroup.PROGRESS),
                    storefront = ClockFacePackStorefront(
                        owned = setOf(ClockFaceGroup.PROGRESS),
                        prices = ClockFacePackProducts.purchasablePacks.associateWith { "₪5.00" },
                        availability = BillingAvailability.AVAILABLE,
                    ),
                    justUnlocked = setOf(ClockFaceGroup.PROGRESS),
                    startInShop = true,
                )
            }
        }

        composeRule.onNodeWithText("Progress added").assertIsDisplayed()
        // The strip leads back to the library, where the pack is a picker now.
        composeRule.onNodeWithText("Progress added").performClick()
        composeRule
            .onAllNodes(hasContentDescription("Gradient ring", substring = true))
            .onFirst()
            .assertIsDisplayed()
    }

    /**
     * The Holiday pack with paid packs on and nothing bought: the one card on the
     * shelf says Add, shows no price, and adding it never goes near a purchase.
     *
     * Every other pack is already installed here so the shelf holds exactly one
     * card, which is what lets "Add" be found without knowing where in the list
     * it is.
     */
    @Test
    fun `the free holiday pack is added from the shelf and never bought`() {
        var added: ClockFaceGroup? = null
        var bought: ClockFaceGroup? = null
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = ClockFaceGroup.entries.toSet() - ClockFaceGroup.HOLIDAY,
                    storefront = freshInstallStorefront(),
                    startInShop = true,
                    onBuyPack = { bought = it },
                    onInstallPack = { added = it },
                )
            }
        }

        composeRule.onAllNodes(hasText("Holiday", substring = true)).onFirst().assertIsDisplayed()
        composeRule.onAllNodes(hasText("₪5.00", substring = true)).assertCountEquals(0)

        composeRule.onAllNodes(hasText("Add")).onFirst().performClick()
        assertEquals(ClockFaceGroup.HOLIDAY, added)
        assertEquals(null, bought)
    }

    /** Billing down means an explanation, never a button that can only fail. */
    @Test
    fun `an unavailable storefront explains instead of offering Buy`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS),
                    storefront = ClockFacePackStorefront(
                        availability = BillingAvailability.UNAVAILABLE,
                    ),
                    startInShop = true,
                )
            }
        }

        composeRule
            .onAllNodes(hasText("Purchases are unavailable on this device right now."))
            .onFirst()
            .assertIsDisplayed()
    }

    /**
     * December, with the Holiday pack not yet added: it leads the tab the user
     * lands on, says it is free where other packs carry prices, and its one button
     * adds it without going near a purchase.
     */
    @Test
    fun `in December the holiday pack is featured above your faces and added from there`() {
        var added: ClockFaceGroup? = null
        var bought: ClockFaceGroup? = null
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS),
                    storefront = freshInstallStorefront(),
                    onBuyPack = { bought = it },
                    onInstallPack = { added = it },
                    holidaySeason = true,
                )
            }
        }

        composeRule.onNodeWithText("ESSENTIALS · INCLUDED").assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription(
                "Holiday, A little December on the clock, Free, 4 faces · free for everyone · yours to keep",
            )
            .assertIsDisplayed()
        for (face in listOf("Snowfall", "Lights", "Evergreen", "Ribbon")) {
            composeRule.onNodeWithContentDescription(face).assertIsDisplayed()
        }

        composeRule.onNodeWithContentDescription(addHolidayLabel).performClick()
        assertEquals(ClockFaceGroup.HOLIDAY, added)
        assertEquals(null, bought)
    }

    /**
     * Where nothing is for sale, "Free" on one pack would suggest the others cost
     * money, so the featured card wears no such claim. The app version here is
     * older than the pack, so it is not "New" either.
     */
    @Test
    fun `the featured card does not say free when every pack is free`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS),
                    storefront = ClockFacePackStorefront(
                        owned = ClockFacePackProducts.purchasablePacks.toSet(),
                        availability = BillingAvailability.AVAILABLE,
                    ),
                    holidaySeason = true,
                )
            }
        }

        composeRule
            .onNodeWithContentDescription(
                "Holiday, A little December on the clock, 4 faces · free for everyone · yours to keep",
            )
            .assertIsDisplayed()
    }

    /** The featuring is seasonal and ends with the pack: no card once it is the user's, or out of season. */
    @Test
    fun `nothing is featured outside December or once the pack has been added`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = setOf(ClockFaceGroup.ESSENTIALS, ClockFaceGroup.HOLIDAY),
                    storefront = freshInstallStorefront(),
                    holidaySeason = true,
                )
            }
        }

        composeRule.onAllNodes(hasContentDescription(addHolidayLabel)).assertCountEquals(0)
        // Added, it is an ordinary section of the user's own faces.
        composeRule.onNodeWithText("HOLIDAY").assertIsDisplayed()
    }

    /**
     * A free pack on the shelf is addable without having been bought. It is
     * described to a screen reader as free, not as owned.
     */
    @Test
    fun `the free holiday pack on the shelf is described as free, not owned`() {
        composeRule.setContent {
            ElmTrackrTheme(darkTheme = false) {
                Store(
                    availablePacks = ClockFaceGroup.entries.toSet() - ClockFaceGroup.HOLIDAY,
                    storefront = freshInstallStorefront(),
                    startInShop = true,
                )
            }
        }

        composeRule
            .onNodeWithContentDescription("Holiday, A little December on the clock, 4 faces, Free")
            .assertIsDisplayed()
        composeRule.onAllNodes(hasContentDescription("Owned", substring = true)).assertCountEquals(0)
    }
}
