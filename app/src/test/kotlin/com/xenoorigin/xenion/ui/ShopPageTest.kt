package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.xenoorigin.xenion.engine.AquaCoins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class ShopPageTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val wings = AquaCoins.Offer("vampire_wings", "back", "Vampire Wings", 600, 3600)

    private fun settle(until: () -> Boolean) {
        // Real time, not a count: under a busy full-suite run the IO work behind the page can take a while.
        val end = System.currentTimeMillis() + 30_000
        while (!until() && System.currentTimeMillis() < end) {
            Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
    }

    private fun show(balance: Int, state: LauncherViewModel.ShopState = LauncherViewModel.ShopState.READY): LauncherViewModel {
        val vm = apps.start()
        vm.previewShop(AquaCoins.Wallet(balance, 0, emptyList()), listOf(wings), state)
        rule.mainClock.autoAdvance = false
        rule.setContent { ShopPage(vm) }
        settle { rule.onAllNodesWithContentDescription("Show the shop, selected").fetchSemanticsNodes().isNotEmpty() }
        return vm
    }

    @Test fun shopItemsMarksOwnedAndWorn() {
        val items = shopItems(listOf(wings), listOf("vampire_gloves", "vampire_wings"), setOf("vampire_gloves"))
        assertEquals(
            listOf(
                ShopItem("vampire_wings", "back", "Vampire wings", 600, owned = true, worn = false),
                ShopItem("vampire_gloves", "hands", "Vampire gloves", null, owned = true, worn = true),
            ),
            items,
        )
        assertEquals(ShopItem("vampire_wings", "back", "Vampire wings", 600, false, false), shopItems(listOf(wings), emptyList(), emptySet()).single())
    }

    @Test fun youTryOnWhatYouTouch() {
        val vm = show(640)
        rule.mainClock.advanceTimeBy(100); assertEquals("the first one from the start", "vampire_wings", vm.trying)
        rule.onNodeWithContentDescription("Vampire wings, on you").assertExists()
        rule.onNodeWithContentDescription("Vampire gloves. Try it on").performClick(); rule.mainClock.advanceTimeBy(100)
        assertEquals("vampire_gloves", vm.trying)
        rule.onNodeWithContentDescription("Show my stuff").performClick(); rule.mainClock.advanceTimeBy(100)
        assertEquals("in the wardrobe you see what you really wear", null, vm.trying)
    }

    @Test fun tryingOnLeavesTheRestAsItIs() {
        val l = GlovesLook(on = false, aura = false, wings = false, wingsMist = true)
        assertEquals(l, l.with(null)); assertEquals(l, l.with("something_new"))
        assertEquals(l.copy(wings = true), l.with("vampire_wings")); assertEquals(l.copy(on = true), l.with("vampire_gloves"))
    }

    @Test fun buyingAsksOnceMore() {
        val vm = show(640)
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins").performClick(); rule.mainClock.advanceTimeBy(100)
        assertEquals(false, vm.buying)
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins. Touch again to buy it").assertExists()
        rule.mainClock.advanceTimeBy(3_200)
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins").assertExists()
    }

    @Test fun offlineDisablesBuy() {
        show(640, LauncherViewModel.ShopState.OFFLINE)
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins").assertIsNotEnabled()
    }

    @Test fun tooPoorDisablesBuy() {
        show(100)
        rule.onNodeWithContentDescription("You need 500 more Fenix Coins for Vampire wings").assertIsNotEnabled()
    }

    @Test fun enoughCoinsEnablesBuy() {
        show(640)
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins").assertIsEnabled()
    }

    private val gloves = AquaCoins.Offer("vampire_gloves", "hands", "Vampire Gloves", 300, 3600)

    @Test fun shopCardsAddFreeGlovesUntilOwned() {
        val cards = shopCards(listOf(wings), owned = emptyList(), worn = emptySet(), freeGloves = true)
        assertEquals(listOf("vampire_wings", "vampire_gloves"), cards.map { it.id })
        assertEquals(0, cards.last().price)
        assertEquals(listOf("vampire_wings"), shopCards(listOf(wings), listOf("vampire_gloves"), emptySet(), freeGloves = true).map { it.id })
        assertEquals(listOf("vampire_wings"), shopCards(listOf(wings), emptyList(), emptySet(), freeGloves = false).map { it.id })
    }

    @Test fun categoriesComeFromWhatIsOnSale() {
        val cards = shopCards(listOf(wings, gloves), emptyList(), emptySet(), freeGloves = false)
        assertEquals(listOf("all", "back", "hands"), shopCategories(cards))
        assertEquals(listOf("vampire_gloves"), cards.filter { inCategory(it, "hands") }.map { it.id })
        assertTrue(cards.all { inCategory(it, "all") })
    }

    @Test fun capeIsInMyStuffNotTheShop() {
        show(640)
        assertTrue(rule.onAllNodesWithText("Fenix cape").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithContentDescription("Show my stuff").performClick()
        settle { rule.onAllNodesWithText("Fenix cape").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodesWithText("Fenix cape").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Your cape").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun everythingInTheTestShopHasANameAKindAndAPicture() {
        for (o in AquaCoins.SANDBOX_OFFERS) {
            assertTrue(o.item, itemArt(o.item) != null)
            assertEquals(o.kind, shopItems(emptyList(), listOf(o.item), emptySet()).single().kind)
            assertEquals(o.title.lowercase(), itemTitle(o.item).lowercase())
        }
        assertEquals(AquaCoins.SANDBOX_OFFERS.map { it.item }.sorted(), com.xenoorigin.xenion.engine.Wear.SHARED.sorted())
        assertTrue(onBack("cape_ember")); assertTrue(onBack("vampire_wings")); assertTrue(!onBack("aura_petals"))
    }

    @Test fun whatYouOwnGoesOnAndOff() {
        val vm = apps.start()
        vm.previewShop(AquaCoins.Wallet(640, 0, listOf("cape_ember", "cape_night", "aura_petals")), listOf(wings))
        rule.mainClock.autoAdvance = false
        rule.setContent { ShopPage(vm) }
        fun on(k: String) = com.xenoorigin.xenion.engine.ClientTools.read(vm.dataDir)[k]
        rule.onNodeWithContentDescription("Show my stuff").performClick()
        settle { rule.onAllNodesWithText("Ember cape").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Ember cape").performClick(); settle { on("shop_cape") == "ember" && on("cape") == "1" }
        assertEquals("ember", on("shop_cape")); assertEquals("1", on("cape"))
        rule.onNodeWithContentDescription("Falling petals").performClick(); settle { on("shop_aura") == "petals" }
        assertEquals("petals", on("shop_aura"))
        rule.onNodeWithContentDescription("Fenix cape").performClick(); settle { on("shop_cape") == "none" && on("cape_style") == "mark" }
        assertEquals("the free cape takes its place", "none" to "1", on("shop_cape") to on("cape"))
        assertEquals("the aura stays", "petals", on("shop_aura"))
    }

    @Test fun freeGlovesAreAShopCard() {
        show(640)
        settle { rule.onAllNodesWithText("Free").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Get Vampire gloves for free").assertExists()
    }
}
